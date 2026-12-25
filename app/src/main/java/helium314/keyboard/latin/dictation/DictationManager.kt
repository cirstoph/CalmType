// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.dictation

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import android.widget.Toast
import androidx.core.content.ContextCompat
import helium314.keyboard.latin.AudioAndHapticFeedbackManager
import helium314.keyboard.latin.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private const val TAG = DictationLogTags.MANAGER
private const val MAX_RECORDING_MS = 3 * 60 * 1000L
private const val AUTO_RESUME_DELAY_MS = 500L

class DictationManager(
    private val context: Context,
    private val modelProvider: DictationModelProvider,
    private val keyboardLocale: () -> Locale,
) {
    private var generation = 0L
    private val engine: DictationEngine? get() = modelProvider.peekEngine()
    private var streaming: StreamingTranscriber? = null
    private val recorder = AudioRecorder()
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val sessionState = DictationSessionState()
    private val micPress = MicPressTracker()
    private var maxDurationJob: Job? = null
    private var autoResumeJob: Job? = null
    private var autoPaused = false
    private val textAccumulator = DictationTextAccumulator()
    @Volatile private var modelLoad: CompletableDeferred<Boolean>? = null
    private var sessionEngineUse = false
    private var sessionEngineReleasePending = false

    val isRecording: Boolean get() = sessionState.current == RecordingState.RECORDING
    val isModelReady: Boolean get() = engine != null

    fun hasActiveSession(): Boolean = sessionState.current != RecordingState.IDLE
    fun canEmitText(): Boolean = sessionState.current == RecordingState.RECORDING ||
        sessionState.current == RecordingState.FINALIZING
    fun isAutoPaused(): Boolean = autoPaused

    var onTranscriptionResult: ((String) -> Unit)? = null
    var onPartialResult: ((String) -> Unit)? = null
    var onCancelled: (() -> Unit)? = null
    var onRecordingFinished: (() -> Unit)? = null
    var onModelMissing: (() -> Unit)? = null
    var onMicrophonePermissionRequired: (() -> Unit)? = null
    var onModelReadyChanged: ((Boolean) -> Unit)? = null
    var onStateChanged: ((RecordingState) -> Unit)? = null

    private val dictationPrefs = DictationPrefs(context)
    private val liveText get() = dictationPrefs.liveText
    private val micButtonMode get() = dictationPrefs.micButtonMode
    private val postProcessOptions get() = dictationPrefs.postProcessOptions

    init {
        scope.launch(Dispatchers.IO) { modelProvider.deleteObsoleteModels() }
    }

    fun toggleRecording() {
        when (sessionState.current) {
            RecordingState.IDLE -> startSession()
            RecordingState.RECORDING -> stopRecording()
            else -> showBusy()
        }
    }

    fun cancelRecording() {
        if (sessionState.current == RecordingState.IDLE && !autoPaused) return
        val wasIdle = sessionState.current == RecordingState.IDLE
        cancelAutoResume()
        autoPaused = false
        if (!wasIdle) stopCurrentSession()
        onCancelled?.invoke()
        if (wasIdle) {
            onStateChanged?.invoke(RecordingState.IDLE)
        } else {
            resetState(releaseEngine = false)
        }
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

    private fun startSession(fromAutoResume: Boolean = false) {
        if (!sessionState.beginLoading()) {
            showBusy()
            return
        }
        if (!fromAutoResume) {
            cancelAutoResume()
            autoPaused = false
        }
        if (!acquireSessionEngine()) {
            if (fromAutoResume && autoPaused) {
                sessionState.reset()
                onStateChanged?.invoke(RecordingState.PAUSED)
                scheduleAutoResume()
            } else {
                resetState(releaseEngine = false)
                showBusy()
            }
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
        if (engine == null && !modelProvider.isInstalled()) {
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
        val loaded = engine != null
        onModelReadyChanged?.invoke(loaded)
        if (loaded || !modelProvider.isInstalled()) return
        if (!DictationEngineUse.acquire()) return
        loadModelAsync().invokeOnCompletion { DictationEngineUse.release() }
    }

    fun refreshModelState() = preloadModel()

    fun onUserInput() {
        val state = sessionState.current
        if (state == RecordingState.IDLE) {
            if (autoPaused) scheduleAutoResume()
            return
        }
        val resumeAutomatically = state == RecordingState.RECORDING || autoPaused
        stopCurrentSession()
        sessionState.reset()
        if (state == RecordingState.RECORDING || state == RecordingState.FINALIZING) {
            onRecordingFinished?.invoke()
        }
        if (resumeAutomatically) {
            autoPaused = true
            onStateChanged?.invoke(RecordingState.PAUSED)
            scheduleAutoResume()
        } else {
            autoPaused = false
            onStateChanged?.invoke(RecordingState.IDLE)
        }
    }

    private fun scheduleAutoResume() {
        autoResumeJob?.cancel()
        autoResumeJob = scope.launch {
            delay(AUTO_RESUME_DELAY_MS)
            if (!autoPaused || sessionState.current != RecordingState.IDLE) return@launch
            startSession(fromAutoResume = true)
        }
    }

    @Synchronized
    private fun loadModelAsync(): CompletableDeferred<Boolean> {
        engine?.let { return CompletableDeferred(true) }
        modelLoad?.let { if (!it.isCompleted) return it }
        val load = CompletableDeferred<Boolean>()
        modelLoad = load
        val job = scope.launch {
            val ready = try {
                withContext(Dispatchers.IO) { loadEngineInternal() } && engine != null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Model preload failed", e)
                false
            }
            onModelReadyChanged?.invoke(ready)
            load.complete(ready)
        }
        job.invokeOnCompletion {
            if (modelLoad === load) modelLoad = null
            load.complete(false)
        }
        return load
    }

    private fun startLocalRecording(session: Long) {
        val client = engine
        if (client == null) {
            resetState()
            Toast.makeText(context, R.string.dictation_model_load_failed, Toast.LENGTH_LONG).show()
            return
        }
        onModelReadyChanged?.invoke(true)
        val sessionLanguage = DictationLanguages.resolve(dictationPrefs.language, keyboardLocale())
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
            resetState()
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
        AudioAndHapticFeedbackManager.getInstance().vibrateIfEnabled(50)
        autoPaused = false
        autoResumeJob = null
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
        AudioAndHapticFeedbackManager.getInstance().vibrateIfEnabled(100)
        stopLocalRecording()
    }

    private fun stopLocalRecording() {
        if (!sessionState.beginFinalizing()) return
        onStateChanged?.invoke(RecordingState.FINALIZING)
        val session = generation
        val transcriber = streaming
        recorder.onSamples = null
        recorder.stop()
        transcriber?.finish()
        scope.launch {
            val recorderStopped = withContext(Dispatchers.IO) { recorder.awaitStopped() }
            transcriber?.completion?.await()
            if (session != generation || sessionState.current != RecordingState.FINALIZING) return@launch
            streaming = null
            if (!recorderStopped) Log.w(TAG, "Audio recorder did not stop cleanly")
            onRecordingFinished?.invoke()
            resetState()
        }
    }

    private fun loadEngineInternal(): Boolean {
        if (engine != null) return true
        return modelProvider.loadEngine() != null
    }

    private fun showBusy() {
        Toast.makeText(context, R.string.dictation_busy, Toast.LENGTH_SHORT).show()
    }

    @Synchronized
    private fun acquireSessionEngine(): Boolean {
        if (sessionEngineUse) return false
        sessionEngineUse = DictationEngineUse.acquire()
        return sessionEngineUse
    }

    @Synchronized
    private fun releaseSessionEngineAfter(transcriber: StreamingTranscriber?) {
        if (sessionEngineReleasePending) return
        if (transcriber == null) {
            releaseSessionEngine()
            return
        }
        sessionEngineReleasePending = true
        transcriber.completion.invokeOnCompletion {
            synchronized(this@DictationManager) { sessionEngineReleasePending = false }
            releaseSessionEngine()
        }
    }

    @Synchronized
    private fun releaseSessionEngine() {
        if (!sessionEngineUse) return
        sessionEngineUse = false
        DictationEngineUse.release()
    }

    private fun cancelAutoResume() {
        autoResumeJob?.cancel()
        autoResumeJob = null
    }

    private fun stopCurrentSession() {
        generation++
        maxDurationJob?.cancel()
        maxDurationJob = null
        recorder.onSamples = null
        recorder.stop()
        val transcriber = streaming
        transcriber?.discard()
        streaming = null
        releaseSessionEngineAfter(transcriber)
    }

    private fun resetState(releaseEngine: Boolean = true) {
        cancelAutoResume()
        autoPaused = false
        val wasIdle = sessionState.current == RecordingState.IDLE
        sessionState.reset()
        if (releaseEngine) releaseSessionEngine()
        if (!wasIdle) onStateChanged?.invoke(RecordingState.IDLE)
    }

    fun release() {
        cancelAutoResume()
        autoPaused = false
        stopCurrentSession()
        sessionState.reset()
        scope.cancel()
    }
}
