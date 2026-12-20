// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.whisper

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import android.widget.Toast
import androidx.core.content.ContextCompat
import helium314.keyboard.latin.R
import com.k2fsa.sherpa.onnx.Vad
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

private const val TAG = "CalmTypeDictation"
private const val MAX_RECORDING_MS = 3 * 60 * 1000L

class WhisperManager(private val context: Context) {
    private var sessionCount = 0
    private var generation = 0L
    private var sessionActive = false
    private val sherpaClient: SherpaClient? get() = ParakeetHolder.peek()
    private var vad: Vad? = null
    private var streaming: StreamingTranscriber? = null
    private val sherpaModelManager = SherpaModelManager(context)
    private val recorder = AudioRecorder()
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var isTranscribing = false
    private val micPress = MicPressTracker()
    private var maxDurationJob: Job? = null
    private val textAccumulator = DictationTextAccumulator()

    val isRecording: Boolean get() = recorder.isActive

    var onTranscriptionResult: ((String) -> Unit)? = null
    var onPartialResult: ((String) -> Unit)? = null
    var onCancelled: (() -> Unit)? = null
    var onRecordingFinished: (() -> Unit)? = null
    var onModelMissing: (() -> Unit)? = null
    var onMicrophonePermissionRequired: (() -> Unit)? = null
    var onModelReadyChanged: ((Boolean) -> Unit)? = null
    var onStateChanged: ((RecordingState) -> Unit)? = null

    enum class RecordingState { IDLE, RECORDING, TRANSCRIBING }

    private val dictationPrefs = DictationPrefs(context)
    private val language get() = dictationPrefs.language
    private val liveText get() = dictationPrefs.liveText
    private val micButtonMode get() = dictationPrefs.micButtonMode
    private val postProcessOptions get() = dictationPrefs.postProcessOptions

    init {
        FileLogger.init(context)
        scope.launch(Dispatchers.IO) { sherpaModelManager.deleteObsoleteModels() }
    }

    fun toggleRecording() {
        if (recorder.isActive) stopRecording() else startSession()
    }

    fun cancelRecording() {
        if (!sessionActive && !recorder.isActive && !isTranscribing) return
        generation++
        sessionActive = false
        isTranscribing = false
        maxDurationJob?.cancel()
        maxDurationJob = null
        recorder.onSamples = null
        if (recorder.isActive) recorder.stop()
        streaming?.discard()
        streaming = null
        onCancelled?.invoke()
        onStateChanged?.invoke(RecordingState.IDLE)
    }

    fun pressRecord() {
        when (micPress.onPress(recorder.isActive)) {
            MicPressTracker.Action.START -> startSession()
            MicPressTracker.Action.STOP -> stopRecording()
            MicPressTracker.Action.NONE -> Unit
        }
    }

    fun releaseRecord() {
        if (micPress.onRelease(micButtonMode, recorder.isActive) == MicPressTracker.Action.STOP) {
            stopRecording()
        }
    }

    private fun startSession() {
        if (isTranscribing) {
            Toast.makeText(context, R.string.dictation_busy, Toast.LENGTH_SHORT).show()
            return
        }
        sessionCount++
        generation++
        sessionActive = true
        textAccumulator.reset()
        FileLogger.log(TAG, "startSession #$sessionCount")
        startRecording()
    }

    fun preloadModel() {
        val loaded = sherpaClient != null
        onModelReadyChanged?.invoke(loaded)
        if (loaded || !sherpaModelManager.isInstalled()) return
        scope.launch(Dispatchers.IO) {
            val ready = try {
                loadSherpaInternal() && sherpaClient != null
            } catch (e: Exception) {
                Log.w(TAG, "Model preload failed", e)
                false
            }
            scope.launch { onModelReadyChanged?.invoke(ready) }
        }
    }

    fun refreshModelState() = preloadModel()

    private fun startRecording() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            sessionActive = false
            onStateChanged?.invoke(RecordingState.IDLE)
            Toast.makeText(context, R.string.dictation_microphone_permission, Toast.LENGTH_SHORT).show()
            onMicrophonePermissionRequired?.invoke()
            return
        }
        startLocalRecording()
    }

    private fun startLocalRecording() {
        val session = generation
        if (sherpaClient == null) {
            if (!sherpaModelManager.isInstalled()) {
                sessionActive = false
                val message = if (dictationPrefs.modelRedownloadNeeded) {
                    R.string.dictation_model_redownload_toast
                } else {
                    R.string.dictation_model_missing_toast
                }
                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                onModelMissing?.invoke()
                onStateChanged?.invoke(RecordingState.IDLE)
                return
            }
            onStateChanged?.invoke(RecordingState.TRANSCRIBING)
            if (!loadSherpaSync()) {
                sessionActive = false
                onStateChanged?.invoke(RecordingState.IDLE)
                Toast.makeText(context, R.string.dictation_model_load_failed, Toast.LENGTH_LONG).show()
                return
            }
        }

        onModelReadyChanged?.invoke(sherpaClient != null)
        val client = sherpaClient ?: run {
            sessionActive = false
            onStateChanged?.invoke(RecordingState.IDLE)
            return
        }
        if (vad == null) vad = SherpaClient.createVad(context.assets)
        val sessionLanguage = language
        val sessionPostProcessOptions = postProcessOptions
        lateinit var transcriber: StreamingTranscriber
        transcriber = StreamingTranscriber(
            client,
            vad,
            liveText,
            sessionLanguage,
            postProcess = { raw -> TranscriptPostProcessor.process(raw, sessionLanguage, sessionPostProcessOptions) },
            onSegment = { fullText, delta ->
                scope.launch {
                    if (session == generation && sessionActive) emitSegment(fullText, delta)
                }
            },
            onPartial = { fullText ->
                scope.launch {
                    if (streaming === transcriber && session == generation && sessionActive) {
                        emitPartial(fullText)
                    }
                }
            },
        )
        streaming = transcriber
        recorder.onSamples = { samples -> transcriber.feed(samples) }
        if (!recorder.start()) {
            streaming = null
            transcriber.discard()
            sessionActive = false
            onStateChanged?.invoke(RecordingState.IDLE)
            Toast.makeText(context, R.string.dictation_microphone_unavailable, Toast.LENGTH_SHORT).show()
            return
        }
        Haptics.vibrate(context, 50)
        onStateChanged?.invoke(RecordingState.RECORDING)
        armMaxDuration()
    }

    private fun armMaxDuration() {
        maxDurationJob?.cancel()
        val session = generation
        maxDurationJob = scope.launch {
            delay(MAX_RECORDING_MS)
            if (session == generation && recorder.isActive) {
                Toast.makeText(context, R.string.dictation_max_duration_reached, Toast.LENGTH_SHORT).show()
                stopRecording()
            }
        }
    }

    private fun emitSegment(fullText: String, newSegmentDelta: String) {
        val delta = textAccumulator.segment(fullText, newSegmentDelta)
        FileLogger.log(TAG, "emitSegment: ${fullText.length} -> ${delta.length} new chars")
        onTranscriptionResult?.invoke(delta)
    }

    private fun emitPartial(fullText: String) {
        onPartialResult?.invoke(textAccumulator.partial(fullText))
    }

    private fun stopRecording() {
        maxDurationJob?.cancel()
        maxDurationJob = null
        Haptics.vibrate(context, 100)
        stopLocalRecording()
    }

    private fun stopLocalRecording() {
        val session = generation
        recorder.onSamples = null
        if (recorder.isActive) recorder.stop()
        val transcriber = streaming
        streaming = null
        if (transcriber == null) {
            sessionActive = false
            onStateChanged?.invoke(RecordingState.IDLE)
            return
        }
        onStateChanged?.invoke(RecordingState.TRANSCRIBING)
        isTranscribing = true
        transcriber.finish {
            scope.launch {
                if (session != generation) return@launch
                onRecordingFinished?.invoke()
                isTranscribing = false
                sessionActive = false
                onStateChanged?.invoke(RecordingState.IDLE)
            }
        }
    }

    @Synchronized
    private fun loadSherpaSync(): Boolean = loadSherpaInternal()

    @Synchronized
    private fun loadSherpaInternal(): Boolean {
        if (sherpaClient != null) return true
        if (ParakeetHolder.get(context) == null) return false
        if (vad == null) vad = SherpaClient.createVad(context.assets)
        return true
    }

    fun release() {
        generation++
        sessionActive = false
        isTranscribing = false
        maxDurationJob?.cancel()
        recorder.onSamples = null
        if (recorder.isActive) recorder.stop()
        streaming?.discard()
        streaming = null
        scope.cancel()
        runBlocking(Dispatchers.IO) {
            vad?.release()
            vad = null
        }
    }
}
