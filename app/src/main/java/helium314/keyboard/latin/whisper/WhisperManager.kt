// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.whisper

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import android.widget.Toast
import androidx.core.content.ContextCompat
import helium314.keyboard.latin.R
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "CalmTypeDictation"
private const val MAX_RECORDING_MS = 3 * 60 * 1000L

class WhisperManager(private val context: Context) {
    private var generation = 0L
    private val nemotronClient: NemotronClient? get() = NemotronHolder.peek()
    private var streaming: StreamingTranscriber? = null
    private val nemotronModelManager = NemotronModelManager(context)
    private val recorder = AudioRecorder()
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val sessionState = DictationSessionState()
    private val micPress = MicPressTracker()
    private var maxDurationJob: Job? = null
    private val textAccumulator = DictationTextAccumulator()
    private var modelLoad: CompletableDeferred<Boolean>? = null

    val isRecording: Boolean get() = sessionState.current == RecordingState.RECORDING

    var onTranscriptionResult: ((String) -> Unit)? = null
    var onPartialResult: ((String) -> Unit)? = null
    var onCancelled: (() -> Unit)? = null
    var onRecordingFinished: (() -> Unit)? = null
    var onModelMissing: (() -> Unit)? = null
    var onMicrophonePermissionRequired: (() -> Unit)? = null
    var onModelReadyChanged: ((Boolean) -> Unit)? = null
    var onStateChanged: ((RecordingState) -> Unit)? = null

    private val dictationPrefs = DictationPrefs(context)
    private val language get() = dictationPrefs.language
    private val liveText get() = dictationPrefs.liveText
    private val micButtonMode get() = dictationPrefs.micButtonMode
    private val postProcessOptions get() = dictationPrefs.postProcessOptions

    init {
        scope.launch(Dispatchers.IO) { nemotronModelManager.deleteObsoleteModels() }
    }

    fun toggleRecording() {
        when (sessionState.current) {
            RecordingState.IDLE -> startSession()
            RecordingState.RECORDING -> stopRecording()
            else -> showBusy()
        }
    }

    fun cancelRecording() {
        if (sessionState.current == RecordingState.IDLE) return
        generation++
        maxDurationJob?.cancel()
        maxDurationJob = null
        recorder.onSamples = null
        recorder.stop()
        streaming?.discard()
        streaming = null
        onCancelled?.invoke()
        resetState()
    }

    fun pressRecord() {
        when (micPress.onPress(isRecording)) {
            MicPressTracker.Action.START -> startSession()
            MicPressTracker.Action.STOP -> stopRecording()
            MicPressTracker.Action.NONE -> Unit
        }
    }

    fun releaseRecord() {
        if (micPress.onRelease(micButtonMode, isRecording) == MicPressTracker.Action.STOP) {
            stopRecording()
        }
    }

    private fun startSession() {
        if (!sessionState.beginLoading()) {
            showBusy()
            return
        }
        generation++
        val session = generation
        textAccumulator.reset()
        onStateChanged?.invoke(RecordingState.LOADING)

        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            resetState()
            Toast.makeText(context, R.string.dictation_microphone_permission, Toast.LENGTH_SHORT).show()
            onMicrophonePermissionRequired?.invoke()
            return
        }
        if (nemotronClient == null && !nemotronModelManager.isInstalled()) {
            val message = if (dictationPrefs.modelRedownloadNeeded) {
                R.string.dictation_model_redownload_toast
            } else {
                R.string.dictation_model_missing_toast
            }
            resetState()
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            onModelMissing?.invoke()
            return
        }

        scope.launch {
            val modelReady = loadModelAsync().await()
            val recorderReady = withContext(Dispatchers.IO) { recorder.awaitStopped() }
            if (session != generation || sessionState.current != RecordingState.LOADING) return@launch
            if (!modelReady) {
                resetState()
                Toast.makeText(context, R.string.dictation_model_load_failed, Toast.LENGTH_LONG).show()
                return@launch
            }
            if (!recorderReady) {
                resetState()
                Toast.makeText(context, R.string.dictation_microphone_unavailable, Toast.LENGTH_SHORT).show()
                return@launch
            }
            startLocalRecording(session)
        }
    }

    fun preloadModel() {
        val loaded = nemotronClient != null
        onModelReadyChanged?.invoke(loaded)
        if (loaded || !nemotronModelManager.isInstalled()) return
        loadModelAsync()
    }

    fun refreshModelState() = preloadModel()

    private fun loadModelAsync(): CompletableDeferred<Boolean> {
        nemotronClient?.let { return CompletableDeferred(true) }
        modelLoad?.let { if (!it.isCompleted) return it }
        val load = CompletableDeferred<Boolean>()
        modelLoad = load
        scope.launch {
            val ready = try {
                withContext(Dispatchers.IO) { loadNemotronInternal() } && nemotronClient != null
            } catch (e: Exception) {
                Log.w(TAG, "Model preload failed", e)
                false
            }
            onModelReadyChanged?.invoke(ready)
            if (modelLoad === load) modelLoad = null
            load.complete(ready)
        }
        return load
    }

    private fun startLocalRecording(session: Long) {
        val client = nemotronClient
        if (client == null) {
            resetState()
            Toast.makeText(context, R.string.dictation_model_load_failed, Toast.LENGTH_LONG).show()
            return
        }
        onModelReadyChanged?.invoke(true)
        val sessionLanguage = language
        val sessionPostProcessOptions = postProcessOptions
        lateinit var transcriber: StreamingTranscriber
        transcriber = StreamingTranscriber(
            client,
            liveText,
            sessionLanguage,
            postProcess = { raw -> TranscriptPostProcessor.process(raw, sessionLanguage, sessionPostProcessOptions) },
            onSegment = { fullText, delta ->
                scope.launch {
                    if (session == generation &&
                        (sessionState.current == RecordingState.RECORDING || sessionState.current == RecordingState.FINALIZING)
                    ) {
                        emitSegment(fullText, delta)
                    }
                }
            },
            onPartial = { fullText ->
                scope.launch {
                    if (streaming === transcriber && session == generation && isRecording) {
                        emitPartial(fullText)
                    }
                }
            },
            onError = { error ->
                scope.launch {
                    if (session == generation && sessionState.current != RecordingState.IDLE &&
                        sessionState.current != RecordingState.LOADING
                    ) {
                        val message = if (error == StreamingError.OVERLOAD) {
                            R.string.dictation_decoder_overloaded
                        } else {
                            R.string.dictation_decode_failed
                        }
                        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                        cancelRecording()
                    }
                }
            },
        )
        streaming = transcriber
        recorder.onSamples = { samples -> transcriber.feed(samples) }
        if (!sessionState.beginRecording()) {
            streaming = null
            recorder.onSamples = null
            transcriber.discard()
            return
        }
        if (!recorder.start()) {
            streaming = null
            recorder.onSamples = null
            transcriber.discard()
            resetState()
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
            if (session == generation && isRecording) {
                Toast.makeText(context, R.string.dictation_max_duration_reached, Toast.LENGTH_SHORT).show()
                stopRecording()
            }
        }
    }

    private fun emitSegment(fullText: String, newSegmentDelta: String) {
        val delta = textAccumulator.segment(fullText, newSegmentDelta)
        onTranscriptionResult?.invoke(delta)
    }

    private fun emitPartial(fullText: String) {
        onPartialResult?.invoke(textAccumulator.partial(fullText))
    }

    private fun stopRecording() {
        if (!isRecording) return
        maxDurationJob?.cancel()
        maxDurationJob = null
        Haptics.vibrate(context, 100)
        stopLocalRecording()
    }

    private fun stopLocalRecording() {
        if (!sessionState.beginFinalizing()) return
        onStateChanged?.invoke(RecordingState.FINALIZING)
        val session = generation
        val transcriber = streaming
        streaming = null
        recorder.onSamples = null
        recorder.stop()
        transcriber?.finish()
        scope.launch {
            val recorderStopped = withContext(Dispatchers.IO) { recorder.awaitStopped() }
            transcriber?.completion?.await()
            if (session != generation || sessionState.current != RecordingState.FINALIZING) return@launch
            if (!recorderStopped) Log.w(TAG, "Audio recorder did not stop cleanly")
            onRecordingFinished?.invoke()
            resetState()
        }
    }

    @Synchronized
    private fun loadNemotronInternal(): Boolean {
        if (nemotronClient != null) return true
        return NemotronHolder.get(context) != null
    }

    private fun showBusy() {
        Toast.makeText(context, R.string.dictation_busy, Toast.LENGTH_SHORT).show()
    }

    private fun resetState() {
        val wasIdle = sessionState.current == RecordingState.IDLE
        sessionState.reset()
        if (!wasIdle) onStateChanged?.invoke(RecordingState.IDLE)
    }

    fun release() {
        generation++
        maxDurationJob?.cancel()
        recorder.onSamples = null
        recorder.stop()
        streaming?.discard()
        streaming = null
        sessionState.reset()
        scope.cancel()
    }
}
