// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.dictation

import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Job
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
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

    @Test fun userInputPausesSessionAndDebouncesResume() {
        val manager = newManager(FakeModelProvider())
        val state = sessionState(manager)
        state.beginLoading()
        state.beginRecording()
        val states = mutableListOf<RecordingState>()
        var finished = 0
        manager.onStateChanged = { states += it }
        manager.onRecordingFinished = { finished++ }
        val oldGeneration = generation(manager)

        try {
            manager.onUserInput()

            assertEquals(oldGeneration + 1, generation(manager))
            assertFalse(manager.canEmitText())
            assertTrue(manager.isAutoPaused())
            assertEquals(1, finished)
            assertEquals(RecordingState.PAUSED, states.last())
            val firstJob = requireNotNull(autoResumeJob(manager))

            manager.onUserInput()
            val secondJob = requireNotNull(autoResumeJob(manager))
            assertTrue(firstJob !== secondJob)
            assertTrue(firstJob.isCancelled)
        } finally {
            manager.release()
        }
    }

    @Test fun userInputDuringManualFinalizingDoesNotAutoResume() {
        val manager = newManager(FakeModelProvider())
        val state = sessionState(manager)
        state.beginLoading()
        state.beginRecording()
        state.beginFinalizing()
        var finished = 0
        manager.onRecordingFinished = { finished++ }

        try {
            manager.onUserInput()

            assertFalse(manager.isAutoPaused())
            assertFalse(manager.canEmitText())
            assertNull(autoResumeJob(manager))
            assertEquals(RecordingState.IDLE, state.current)
            assertEquals(1, finished)
        } finally {
            manager.release()
        }
    }

    @Test fun cancelRecordingCancelsAutoResume() {
        val manager = newManager(FakeModelProvider())
        val state = sessionState(manager)
        state.beginLoading()
        state.beginRecording()

        try {
            manager.onUserInput()
            val job = requireNotNull(autoResumeJob(manager))
            manager.cancelRecording()

            assertTrue(job.isCancelled)
            assertFalse(manager.isAutoPaused())
            assertEquals(RecordingState.IDLE, state.current)
        } finally {
            manager.release()
        }
    }

    @Test fun manualMicStartCancelsAutoResume() {
        val manager = newManager(UnavailableModelProvider())
        val state = sessionState(manager)
        state.beginLoading()
        state.beginRecording()
        val states = mutableListOf<RecordingState>()
        manager.onStateChanged = { states += it }

        try {
            manager.onUserInput()
            val job = requireNotNull(autoResumeJob(manager))
            manager.toggleRecording()

            assertTrue(job.isCancelled)
            assertFalse(manager.isAutoPaused())
            assertTrue(states.contains(RecordingState.LOADING))
        } finally {
            manager.release()
        }
    }

    @Test fun autoResumeStartsOnlyAfter500MsWithoutInput() {
        val manager = newManager(UnavailableModelProvider())
        val state = sessionState(manager)
        state.beginLoading()
        state.beginRecording()
        val states = mutableListOf<RecordingState>()
        manager.onStateChanged = { states += it }
        val looper = shadowOf(Looper.getMainLooper())

        try {
            manager.onUserInput()
            looper.idleFor(300, TimeUnit.MILLISECONDS)
            manager.onUserInput()
            looper.idleFor(499, TimeUnit.MILLISECONDS)
            assertFalse(states.contains(RecordingState.LOADING))

            looper.idleFor(1, TimeUnit.MILLISECONDS)
            looper.idle()
            assertTrue(states.contains(RecordingState.LOADING))
        } finally {
            manager.release()
        }
    }

    @Test fun autoResumeRetriesWhileEngineLeaseIsBusy() {
        val manager = newManager(UnavailableModelProvider())
        val state = sessionState(manager)
        state.beginLoading()
        state.beginRecording()
        val states = mutableListOf<RecordingState>()
        manager.onStateChanged = { states += it }
        val looper = shadowOf(Looper.getMainLooper())

        try {
            manager.onUserInput()
            setSessionEngineUse(manager, true)
            val firstJob = requireNotNull(autoResumeJob(manager))
            looper.idleFor(501, TimeUnit.MILLISECONDS)

            assertTrue(manager.isAutoPaused())
            assertFalse(states.contains(RecordingState.LOADING))
            assertTrue(firstJob !== requireNotNull(autoResumeJob(manager)))
            assertEquals(RecordingState.PAUSED, states.last())

            setSessionEngineUse(manager, false)
            looper.idleFor(501, TimeUnit.MILLISECONDS)
            looper.idle()
            assertTrue(states.contains(RecordingState.LOADING))
        } finally {
            setSessionEngineUse(manager, false)
            manager.release()
        }
    }

    private fun sessionState(manager: DictationManager) =
        DictationManager::class.java.getDeclaredField("sessionState").apply {
            isAccessible = true
        }.get(manager) as DictationSessionState

    private fun generation(manager: DictationManager): Long =
        DictationManager::class.java.getDeclaredField("generation").apply {
            isAccessible = true
        }.getLong(manager)

    private fun setSessionEngineUse(manager: DictationManager, value: Boolean) {
        DictationManager::class.java.getDeclaredField("sessionEngineUse").apply {
            isAccessible = true
            setBoolean(manager, value)
        }
    }

    private fun autoResumeJob(manager: DictationManager): Job? =
        DictationManager::class.java.getDeclaredField("autoResumeJob").apply {
            isAccessible = true
        }.get(manager) as Job?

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

    private class UnavailableModelProvider : DictationModelProvider {
        override fun peekEngine(): DictationEngine? = null
        override fun loadEngine(): DictationEngine? = null
        override fun isInstalled(): Boolean = false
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
