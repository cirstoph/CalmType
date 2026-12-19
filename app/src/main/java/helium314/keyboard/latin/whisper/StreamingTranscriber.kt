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
    private val onSegment: (String) -> Unit,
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
            val audio = vad.front().samples
            vad.pop()
            pending.consume(audio.size)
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
                val live = sherpa.transcribe(audio)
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
            sherpa.transcribe(audio)
        } catch (e: Exception) {
            Log.w(TAG, "Segment decode failed", e)
            ""
        }
        if (text.isBlank() || discarded) return
        val fullText = synchronized(committed) {
            val joined = TranscriptPostProcessor.joinSegments(committed.toString(), text, language)
            committed.setLength(0)
            committed.append(joined)
            committed.toString()
        }
        onSegment(fullText)
    }

    fun finish(onComplete: () -> Unit) {
        val tail: FloatArray
        synchronized(this) {
            finished = true
            if (vad != null) {
                vad.flush()
                drainSegments(vad)
                vad.reset()
            }
            tail = pending.snapshot()
            pending.clear()
        }
        executor.execute {
            if (tail.isNotEmpty()) commitSegment(tail)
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
