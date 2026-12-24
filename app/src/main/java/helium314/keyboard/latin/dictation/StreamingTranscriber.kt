// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.dictation

import android.util.Log
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred

private const val TAG = DictationLogTags.TRANSCRIBER
private const val PARTIAL_INTERVAL_MS = 250L
private const val MAX_PENDING_AUDIO_BUFFERS = 32
private const val DECODE_CHUNK_SAMPLES = 16_000 * 40 / 1_000

enum class StreamingError {
    DECODE,
    OVERLOAD,
}

class StreamingTranscriber(
    private val client: DictationEngine,
    private val livePartials: Boolean,
    private val language: String,
    postProcess: (String) -> String,
    private val onSegment: (String, String, Long) -> Unit,
    private val onPartial: (String, Long) -> Unit,
    private val onError: (StreamingError) -> Unit,
) {
    private val executor = ThreadPoolExecutor(
        1,
        1,
        0L,
        TimeUnit.MILLISECONDS,
        ArrayBlockingQueue(MAX_PENDING_AUDIO_BUFFERS),
        { runnable -> Thread(runnable, "CalmTypeDecode") },
        ThreadPoolExecutor.AbortPolicy(),
    )
    private val transcript = StreamingTranscriptState(language, postProcess)
    private val completionSignal = CompletableDeferred<Unit>()
    private var stream: DictationStream? = null
    private var appliedTextGeneration = 0L
    private var lastPartialAt = 0L
    private var lastPartialText = ""
    @Volatile private var finished = false
    @Volatile private var discarded = false
    @Volatile private var failed = false
    @Volatile private var textGeneration = 0L

    val completion: Deferred<Unit> get() = completionSignal

    @Synchronized
    fun feed(samples: FloatArray) {
        if (samples.isEmpty() || finished || discarded || failed) return
        val accepted = submit {
            if (discarded || failed) return@submit
            try {
                val current = stream ?: client.createStream(language).also { stream = it }
                resetTextIfNeeded(current)
                decode(current, samples)
            } catch (e: Exception) {
                Log.w(TAG, "Stream decode failed", e)
                if (!failed) {
                    failed = true
                    onError(StreamingError.DECODE)
                }
            }
        }
        if (!accepted && !finished && !discarded && !failed) {
            failed = true
            onError(StreamingError.OVERLOAD)
        }
    }

    private fun decode(current: DictationStream, samples: FloatArray) {
        var offset = 0
        while (offset < samples.size && !discarded && !failed) {
            resetTextIfNeeded(current)
            val generation = textGeneration
            val end = minOf(offset + DECODE_CHUNK_SAMPLES, samples.size)
            val update = client.acceptWaveform(current, samples.copyOfRange(offset, end))
            offset = end
            if (discarded || failed) return
            if (generation != textGeneration) continue
            if (update.isEndpoint) {
                try {
                    commit(update.text, generation)
                } finally {
                    client.reset(current)
                    lastPartialAt = 0L
                    lastPartialText = ""
                }
            } else if (livePartials && !finished) {
                emitPartial(update.text, generation)
            }
        }
    }

    private fun resetTextIfNeeded(current: DictationStream?) {
        val generation = textGeneration
        if (generation == appliedTextGeneration || discarded || failed) return
        transcript.reset()
        lastPartialAt = 0L
        lastPartialText = ""
        if (current != null) client.reset(current)
        appliedTextGeneration = generation
    }

    private fun emitPartial(rawText: String, generation: Long) {
        if (generation != textGeneration) return
        val fullText = transcript.partial(rawText)
        val now = System.currentTimeMillis()
        if (fullText == lastPartialText || now - lastPartialAt < PARTIAL_INTERVAL_MS) return
        lastPartialAt = now
        lastPartialText = fullText
        if (generation == textGeneration) onPartial(fullText, generation)
    }

    private fun commit(rawText: String, generation: Long) {
        if (generation != textGeneration) return
        val segment = transcript.completeSegment(rawText) ?: return
        if (generation == textGeneration) onSegment(segment.fullText, segment.delta, generation)
    }

    @Synchronized
    fun resetText() {
        if (finished || discarded || failed) return
        val generation = ++textGeneration
        val accepted = submit {
            if (generation != textGeneration || discarded || failed) return@submit
            resetTextIfNeeded(stream)
        }
        if (!accepted && !finished && !discarded && !failed) {
            failed = true
            onError(StreamingError.OVERLOAD)
        }
    }

    fun finish() {
        val accepted = synchronized(this) {
            if (finished) return
            finished = true
            submit { finishStream() }
        }
        executor.shutdown()
        if (!accepted) runAfterTermination { finishStream() }
    }

    fun discard() {
        val accepted = synchronized(this) {
            if (discarded) return
            discarded = true
            finished = true
            submit { discardStream() }
        }
        executor.shutdown()
        if (!accepted) runAfterTermination { discardStream() }
    }

    private fun finishStream() {
        try {
            if (!discarded && !failed) {
                val current = stream
                if (current != null) {
                    resetTextIfNeeded(current)
                    val rawText = client.finish(current)
                    if (!discarded && !failed) commit(rawText, textGeneration)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to finish stream", e)
            if (!failed) {
                failed = true
                onError(StreamingError.DECODE)
            }
        } finally {
            closeStream()
            completionSignal.complete(Unit)
        }
    }

    private fun discardStream() {
        closeStream()
        completionSignal.complete(Unit)
    }

    private fun runAfterTermination(task: () -> Unit) {
        Thread({
            var interrupted = false
            while (true) {
                try {
                    if (executor.awaitTermination(1, TimeUnit.DAYS)) break
                } catch (_: InterruptedException) {
                    interrupted = true
                }
            }
            try {
                task()
            } finally {
                if (interrupted) Thread.currentThread().interrupt()
            }
        }, "CalmTypeDecodeCleanup").start()
    }

    @Synchronized
    private fun closeStream() {
        val current = stream ?: return
        stream = null
        try {
            client.releaseStream(current)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to release stream", e)
        }
    }

    private fun submit(task: () -> Unit): Boolean {
        if (executor.isShutdown) return false
        return try {
            executor.execute(task)
            true
        } catch (_: RejectedExecutionException) {
            false
        }
    }
}
