// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.dictation

import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class StreamingTranscriberTest {
    @Test fun endpointCommitsAndResetsStream() = runBlocking {
        val engine = FakeEngine()
        val segment = CompletableDeferred<Pair<String, String>>()
        engine.acceptImpl = { DictationStreamUpdate("hallo", true) }
        val transcriber = transcriber(engine, onSegment = { full, delta -> segment.complete(full to delta) })

        transcriber.feed(FloatArray(16))
        withTimeout(5_000) { segment.await() }
        transcriber.finish()
        withTimeout(5_000) { transcriber.completion.await() }

        assertEquals("hallo" to "hallo", segment.await())
        assertEquals(1, engine.resetCount)
        assertTrue(engine.stream.released)
    }

    @Test fun audioAfterEndpointInSameBufferIsDecoded() = runBlocking {
        val engine = FakeEngine()
        val chunkSizes = mutableListOf<Int>()
        var samplesAfterReset = 0
        val segments = mutableListOf<Pair<String, String>>()
        engine.acceptImpl = { samples ->
            chunkSizes += samples.size
            if (engine.resetCount == 0) {
                DictationStreamUpdate("eins", true)
            } else {
                samplesAfterReset += samples.size
                DictationStreamUpdate("", false)
            }
        }
        engine.finishImpl = { if (samplesAfterReset > 0) "zwei" else "" }
        val transcriber = transcriber(
            engine,
            livePartials = false,
            onSegment = { full, delta -> segments += full to delta },
        )

        transcriber.feed(FloatArray(1280))
        transcriber.finish()
        withTimeout(5_000) { transcriber.completion.await() }

        assertEquals(listOf(640, 640), chunkSizes)
        assertEquals(640, samplesAfterReset)
        assertEquals(listOf("eins" to "eins", "eins zwei" to " zwei"), segments)
    }

    @Test fun resetTextDuringBufferKeepsRemainingAudioInFreshGeneration() = runBlocking {
        val engine = FakeEngine()
        val started = CountDownLatch(1)
        val unblock = CountDownLatch(1)
        val chunkSizes = mutableListOf<Int>()
        var samplesAfterReset = 0
        val segments = mutableListOf<Pair<String, String>>()
        engine.acceptImpl = { samples ->
            chunkSizes += samples.size
            if (chunkSizes.size == 1) {
                started.countDown()
                unblock.await(5, TimeUnit.SECONDS)
                DictationStreamUpdate("alt", true)
            } else {
                samplesAfterReset += samples.size
                DictationStreamUpdate("neu", false)
            }
        }
        engine.finishImpl = { "neu" }
        val transcriber = transcriber(
            engine,
            livePartials = false,
            onSegment = { full, delta -> segments += full to delta },
        )

        transcriber.feed(FloatArray(1280))
        assertTrue(started.await(5, TimeUnit.SECONDS))
        transcriber.resetText()
        unblock.countDown()
        transcriber.finish()
        withTimeout(5_000) { transcriber.completion.await() }

        assertEquals(listOf(640, 640), chunkSizes)
        assertEquals(1, engine.resetCount)
        assertEquals(640, samplesAfterReset)
        assertEquals(listOf("neu" to "neu"), segments)
    }

    @Test fun finishCommitsRemainingTextAndReleasesStream() = runBlocking {
        val engine = FakeEngine()
        val segment = CompletableDeferred<Pair<String, String>>()
        engine.acceptImpl = { DictationStreamUpdate("hallo", false) }
        engine.finishImpl = { "hallo welt" }
        val transcriber = transcriber(
            engine,
            livePartials = false,
            onSegment = { full, delta -> segment.complete(full to delta) },
        )

        transcriber.feed(FloatArray(16))
        transcriber.finish()
        withTimeout(5_000) { transcriber.completion.await() }

        assertEquals("hallo welt" to "hallo welt", segment.await())
        assertTrue(engine.stream.released)
    }

    @Test fun decodeFailureIsReportedAndStreamIsReleased() = runBlocking {
        val engine = FakeEngine()
        val error = CompletableDeferred<StreamingError>()
        engine.acceptImpl = { throw IllegalStateException("failure") }
        val transcriber = transcriber(engine, onError = { error.complete(it) })

        transcriber.feed(FloatArray(16))
        assertEquals(StreamingError.DECODE, withTimeout(5_000) { error.await() })
        transcriber.finish()
        withTimeout(5_000) { transcriber.completion.await() }

        assertTrue(engine.stream.released)
    }

    @Test fun overloadIsReportedAndDiscardReleasesStream() = runBlocking {
        val engine = FakeEngine()
        val started = CountDownLatch(1)
        val unblock = CountDownLatch(1)
        val error = CompletableDeferred<StreamingError>()
        engine.acceptImpl = {
            started.countDown()
            unblock.await(5, TimeUnit.SECONDS)
            DictationStreamUpdate("", false)
        }
        val transcriber = transcriber(engine, onError = { error.complete(it) })

        transcriber.feed(FloatArray(16))
        assertTrue(started.await(5, TimeUnit.SECONDS))
        repeat(33) { transcriber.feed(FloatArray(16)) }
        assertEquals(StreamingError.OVERLOAD, withTimeout(5_000) { error.await() })

        transcriber.discard()
        unblock.countDown()
        withTimeout(5_000) { transcriber.completion.await() }

        assertTrue(engine.stream.released)
    }

    @Test fun discardDuringBlockedDecodeCompletesAfterCleanup() = runBlocking {
        val engine = FakeEngine()
        val started = CountDownLatch(1)
        val unblock = CountDownLatch(1)
        engine.acceptImpl = {
            started.countDown()
            unblock.await(5, TimeUnit.SECONDS)
            DictationStreamUpdate("", false)
        }
        val transcriber = transcriber(engine)

        transcriber.feed(FloatArray(16))
        assertTrue(started.await(5, TimeUnit.SECONDS))
        transcriber.discard()
        unblock.countDown()
        withTimeout(5_000) { transcriber.completion.await() }

        assertTrue(engine.stream.released)
    }

    @Test fun resetTextStartsFreshTranscript() = runBlocking {
        val engine = FakeEngine()
        val firstSegment = CompletableDeferred<Unit>()
        val segments = mutableListOf<Pair<String, String>>()
        engine.acceptImpl = { DictationStreamUpdate("alt", true) }
        val transcriber = transcriber(
            engine,
            livePartials = false,
            onSegment = { full, delta ->
                segments += full to delta
                if (full == "alt") firstSegment.complete(Unit)
            },
        )
        transcriber.feed(FloatArray(16))
        withTimeout(5_000) { firstSegment.await() }

        engine.acceptImpl = { DictationStreamUpdate("neu", false) }
        engine.finishImpl = { "neu" }
        transcriber.resetText()
        transcriber.feed(FloatArray(16))
        transcriber.finish()
        withTimeout(5_000) { transcriber.completion.await() }

        assertEquals(listOf("alt" to "alt", "neu" to "neu"), segments)
    }

    @Test fun resetTextRejectsCallbacksFromPreviousGeneration() = runBlocking {
        val engine = FakeEngine()
        val started = CountDownLatch(1)
        val unblock = CountDownLatch(1)
        val segments = mutableListOf<Pair<String, String>>()
        var acceptCalls = 0
        engine.acceptImpl = {
            acceptCalls++
            if (acceptCalls == 1) {
                started.countDown()
                unblock.await(5, TimeUnit.SECONDS)
                DictationStreamUpdate("alt", true)
            } else {
                DictationStreamUpdate("neu", false)
            }
        }
        engine.finishImpl = { "neu" }
        val transcriber = transcriber(
            engine,
            livePartials = false,
            onSegment = { full, delta -> segments += full to delta },
        )
        transcriber.feed(FloatArray(16))
        assertTrue(started.await(5, TimeUnit.SECONDS))

        transcriber.resetText()
        transcriber.feed(FloatArray(16))
        unblock.countDown()
        transcriber.finish()
        withTimeout(5_000) { transcriber.completion.await() }

        assertEquals(listOf("neu" to "neu"), segments)
    }

    private fun transcriber(
        engine: FakeEngine,
        livePartials: Boolean = true,
        onSegment: (String, String) -> Unit = { _, _ -> },
        onPartial: (String) -> Unit = {},
        onError: (StreamingError) -> Unit = {},
    ) = StreamingTranscriber(
        client = engine,
        livePartials = livePartials,
        language = "de",
        postProcess = { it },
        onSegment = { full, delta, _ -> onSegment(full, delta) },
        onPartial = { text, _ -> onPartial(text) },
        onError = onError,
    )

    private class FakeStream : DictationStream {
        @Volatile var released = false

        override fun release() {
            released = true
        }
    }

    private class FakeEngine : DictationEngine {
        val stream = FakeStream()
        @Volatile var acceptImpl: (FloatArray) -> DictationStreamUpdate = { DictationStreamUpdate("", false) }
        @Volatile var finishImpl: () -> String = { "" }
        @Volatile var resetCount = 0

        override fun createStream(language: String): DictationStream = stream

        override fun acceptWaveform(stream: DictationStream, samples: FloatArray): DictationStreamUpdate =
            acceptImpl(samples)

        override fun finish(stream: DictationStream): String = finishImpl()

        override fun reset(stream: DictationStream) {
            resetCount++
        }

        override fun releaseStream(stream: DictationStream) = stream.release()
    }
}
