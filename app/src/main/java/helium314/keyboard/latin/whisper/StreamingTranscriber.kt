// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.whisper

import android.util.Log
import com.k2fsa.sherpa.onnx.Vad
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

private const val TAG = "StreamingTranscriber"
private const val SAMPLE_RATE = 16000
private const val PARTIAL_INTERVAL_MS = 750L
private const val MIN_PARTIAL_SAMPLES = SAMPLE_RATE

class StreamingTranscriber(
    private val sherpa: SherpaClient,
    private val vad: Vad?,
    private val livePartials: Boolean,
    private val language: String,
    private val postProcess: (String) -> String,
    private val onSegment: (String, String) -> Unit,
    private val onPartial: (String) -> Unit,
) {
    private val executor: ExecutorService = Executors.newSingleThreadExecutor { Thread(it, "CalmTypeDecode") }
    private val committed = StringBuilder()
    private val pending = PendingAudioBuffer(SAMPLE_RATE * 20)
    private var lastPartialAt = 0L
    @Volatile private var partialRunning = false
    @Volatile private var finished = false
    @Volatile private var discarded = false

    @Synchronized
    fun feed(samples: FloatArray) {
        if (finished) return
        pending.append(samples)
        val currentVad = vad
        if (currentVad != null) {
            currentVad.acceptWaveform(samples)
            if (drainSegments(currentVad)) return
        }
        maybeDecodePartial()
    }

    private fun drainSegments(vad: Vad): Boolean {
        var any = false
        while (!vad.empty()) {
            val segment = vad.front()
            val audio = segment.samples
            pending.consumeSegment(segment.start, audio.size)
            vad.pop()
            any = true
            executor.execute { commitSegment(audio) }
        }
        return any
    }

    private fun maybeDecodePartial() {
        if (!livePartials) return
        if (pending.size < MIN_PARTIAL_SAMPLES || partialRunning) return
        val now = System.currentTimeMillis()
        if (now - lastPartialAt < PARTIAL_INTERVAL_MS) return
        lastPartialAt = now
        partialRunning = true
        val audio = pending.snapshot()
        executor.execute {
            try {
                if (finished || discarded) return@execute
                val live = postProcess(sherpa.transcribe(audio))
                if (live.isNotBlank() && !finished && !discarded) {
                    onPartial(join(committedText(), live))
                }
            } catch (e: Exception) {
                Log.w(TAG, "Partial decode failed", e)
            } finally {
                partialRunning = false
            }
        }
    }

    private fun commitSegment(audio: FloatArray) {
        if (discarded) return
        val text = try {
            postProcess(sherpa.transcribe(audio))
        } catch (e: Exception) {
            Log.w(TAG, "Segment decode failed", e)
            ""
        }
        if (text.isBlank() || discarded) return
        val (fullText, delta) = synchronized(committed) {
            val previous = committed.toString()
            val joined = TranscriptPostProcessor.joinSegments(previous, text, language)
            val newDelta = if (joined.startsWith(previous)) joined.substring(previous.length) else text
            committed.setLength(0)
            committed.append(joined)
            joined to newDelta
        }
        onSegment(fullText, delta)
    }

    fun finish(onComplete: () -> Unit) {
        synchronized(this) {
            finished = true
            pending.clear()
            vad?.let { it.clear(); it.reset() }
        }
        executor.execute {
            if (!discarded) onComplete()
        }
        executor.shutdown()
    }

    fun discard() {
        synchronized(this) {
            discarded = true
            finished = true
            pending.clear()
            vad?.let { it.clear(); it.reset() }
        }
        executor.shutdownNow()
    }

    private fun committedText(): String = synchronized(committed) { committed.toString() }

    private fun join(done: String, live: String): String =
        TranscriptPostProcessor.joinSegments(done, live, language)
}
