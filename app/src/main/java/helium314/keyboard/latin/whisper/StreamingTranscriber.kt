// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.whisper

import android.util.Log
import com.k2fsa.sherpa.onnx.OnlineStream
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException

private const val TAG = "StreamingTranscriber"
private const val PARTIAL_INTERVAL_MS = 250L

class StreamingTranscriber(
    private val client: NemotronClient,
    private val livePartials: Boolean,
    private val language: String,
    postProcess: (String) -> String,
    private val onSegment: (String, String) -> Unit,
    private val onPartial: (String) -> Unit,
) {
    private val executor: ExecutorService = Executors.newSingleThreadExecutor { Thread(it, "CalmTypeDecode") }
    private val transcript = StreamingTranscriptState(language, postProcess)
    private var stream: OnlineStream? = null
    private var lastPartialAt = 0L
    private var lastPartialText = ""
    @Volatile private var finished = false
    @Volatile private var discarded = false

    @Synchronized
    fun feed(samples: FloatArray) {
        if (samples.isEmpty() || finished || discarded) return
        submit {
            if (discarded) return@submit
            try {
                val current = stream ?: client.createStream(language).also { stream = it }
                val update = client.acceptWaveform(current, samples)
                if (discarded) return@submit
                if (update.isEndpoint) {
                    try {
                        commit(update.text)
                    } finally {
                        client.reset(current)
                        lastPartialAt = 0L
                        lastPartialText = ""
                    }
                } else if (livePartials && !finished) {
                    emitPartial(update.text)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Stream decode failed", e)
            }
        }
    }

    private fun emitPartial(rawText: String) {
        val fullText = transcript.partial(rawText)
        val now = System.currentTimeMillis()
        if (fullText == lastPartialText || now - lastPartialAt < PARTIAL_INTERVAL_MS) return
        lastPartialAt = now
        lastPartialText = fullText
        onPartial(fullText)
    }

    private fun commit(rawText: String) {
        val segment = transcript.completeSegment(rawText) ?: return
        onSegment(segment.fullText, segment.delta)
    }

    fun finish(onComplete: () -> Unit) {
        synchronized(this) {
            if (finished) return
            finished = true
            submit {
                try {
                    if (!discarded) {
                        val current = stream
                        if (current != null) {
                            val rawText = client.finish(current)
                            if (!discarded) commit(rawText)
                        }
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to finish stream", e)
                } finally {
                    closeStream()
                    if (!discarded) onComplete()
                }
            }
        }
        executor.shutdown()
    }

    fun discard() {
        synchronized(this) {
            discarded = true
            finished = true
            submit { closeStream() }
        }
        executor.shutdown()
    }

    private fun closeStream() {
        val current = stream ?: return
        stream = null
        try {
            client.releaseStream(current)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to release stream", e)
        }
    }

    private fun submit(task: () -> Unit) {
        if (executor.isShutdown) return
        try {
            executor.execute(task)
        } catch (_: RejectedExecutionException) {
        }
    }
}
