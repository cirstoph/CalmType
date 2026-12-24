// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.dictation

import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.runner.RunWith
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class DictationManagerTest {
    @BeforeTest fun setUp() = resetDictationEngineUse()

    @AfterTest fun tearDown() = resetDictationEngineUse()

    @Test fun modelReadyTracksCurrentProviderEngine() {
        val provider = FakeModelProvider()
        val manager = newManager(provider)
        try {
            assertTrue(manager.isModelReady)
            provider.engine = null
            assertFalse(manager.isModelReady)
            provider.engine = fakeEngine
            assertTrue(manager.isModelReady)
        } finally {
            manager.release()
        }
    }

    @Test fun releaseDoesNotWaitForModelLoadMonitor() {
        val provider = BlockingModelProvider()
        val manager = newManager(provider)
        manager.preloadModel()
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(provider.loadStarted.await(5, TimeUnit.SECONDS))

        val releaseThread = Thread { manager.release() }
        releaseThread.start()
        releaseThread.join(2_000)
        val releasedPromptly = !releaseThread.isAlive
        provider.finishLoad.countDown()
        releaseThread.join(5_000)
        shadowOf(Looper.getMainLooper()).idle()

        assertTrue(releasedPromptly)
        assertFalse(releaseThread.isAlive)
        var leaseReleased = false
        repeat(50) {
            if (!leaseReleased) {
                shadowOf(Looper.getMainLooper()).idle()
                leaseReleased = DictationEngineUse.runIfIdle { true } == true
                if (!leaseReleased) Thread.sleep(100)
            }
        }
        assertTrue(leaseReleased)
    }

    @Test fun rejectedRecordingTransitionResetsStateAndLease() {
        val manager = newManager(FakeModelProvider())
        val stateField = DictationManager::class.java.getDeclaredField("sessionState").apply { isAccessible = true }
        val state = stateField.get(manager) as DictationSessionState
        state.beginLoading()
        state.beginRecording()
        state.beginFinalizing()
        assertTrue(DictationEngineUse.acquire())
        DictationManager::class.java.getDeclaredField("sessionEngineUse").apply {
            isAccessible = true
            setBoolean(manager, true)
        }

        try {
            DictationManager::class.java.getDeclaredMethod(
                "startLocalRecording",
                Long::class.javaPrimitiveType,
            ).apply { isAccessible = true }.invoke(manager, 1L)

            assertEquals(RecordingState.IDLE, state.current)
            assertEquals(true, DictationEngineUse.runIfIdle { true })
        } finally {
            manager.release()
        }
    }

    @Test fun userEditRestartsTextGenerationAndTranscriber() {
        val manager = newManager(FakeModelProvider())
        val state = DictationManager::class.java.getDeclaredField("sessionState").apply {
            isAccessible = true
        }.get(manager) as DictationSessionState
        state.beginLoading()
        state.beginRecording()
        val streamingField = DictationManager::class.java.getDeclaredField("streaming").apply {
            isAccessible = true
        }
        val transcriber = mock(StreamingTranscriber::class.java)
        streamingField.set(manager, transcriber)
        val accumulator = DictationManager::class.java.getDeclaredField("textAccumulator").apply {
            isAccessible = true
        }.get(manager) as DictationTextAccumulator
        accumulator.segment("alt", "")

        try {
            manager.restartTextAfterUserEdit()

            verify(transcriber).resetText()
            assertEquals(1L, DictationManager::class.java.getDeclaredField("textGeneration").apply {
                isAccessible = true
            }.getLong(manager))
            assertEquals("neu", accumulator.partial("neu"))
        } finally {
            streamingField.set(manager, null)
            manager.release()
        }
    }

    private fun newManager(provider: DictationModelProvider) = DictationManager(
        ApplicationProvider.getApplicationContext(),
        provider,
        { Locale.GERMANY },
    )

    private open class FakeModelProvider : DictationModelProvider {
        @Volatile var engine: DictationEngine? = fakeEngine
        override fun peekEngine(): DictationEngine? = engine
        override fun loadEngine(): DictationEngine? = engine
        override fun isInstalled(): Boolean = true
        override fun deleteObsoleteModels() = Unit
    }

    private class BlockingModelProvider : FakeModelProvider() {
        val loadStarted = CountDownLatch(1)
        val finishLoad = CountDownLatch(1)

        init {
            engine = null
        }

        override fun loadEngine(): DictationEngine {
            loadStarted.countDown()
            finishLoad.await(10, TimeUnit.SECONDS)
            return fakeEngine.also { engine = it }
        }
    }

    companion object {
        private val fakeEngine = object : DictationEngine {
            override fun createStream(language: String): DictationStream = error("Unused")
            override fun acceptWaveform(stream: DictationStream, samples: FloatArray) = error("Unused")
            override fun finish(stream: DictationStream): String = error("Unused")
            override fun reset(stream: DictationStream) = error("Unused")
            override fun releaseStream(stream: DictationStream) = error("Unused")
        }
    }
}
