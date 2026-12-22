package helium314.keyboard.latin.dictation

import android.media.AudioRecord
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.runner.RunWith
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import org.robolectric.RobolectricTestRunner
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class AudioRecorderTest {
    @Test fun timeoutCleanupInterruptsWithoutReleasingRecorder() {
        val recorder = AudioRecorder()
        val audioRecord = mock(AudioRecord::class.java)
        val started = CountDownLatch(1)
        val interrupted = CountDownLatch(1)
        val finish = CountDownLatch(1)
        val thread = Thread {
            started.countDown()
            try {
                finish.await()
            } catch (_: InterruptedException) {
                interrupted.countDown()
            }
        }
        setField(recorder, "audioRecord", audioRecord)
        setField(recorder, "recordingThread", thread)
        thread.start()
        assertTrue(started.await(5, TimeUnit.SECONDS))
        try {
            AudioRecorder::class.java.getDeclaredMethod("interruptRecordingThread").apply {
                isAccessible = true
            }.invoke(recorder)

            assertTrue(interrupted.await(5, TimeUnit.SECONDS))
            verify(audioRecord, never()).stop()
            verify(audioRecord, never()).release()
            assertSame(audioRecord, getField(recorder, "audioRecord"))
        } finally {
            finish.countDown()
            thread.join(5_000)
        }
        assertFalse(thread.isAlive)
    }

    @Test fun recordLoopOwnsRecorderRelease() {
        val recorder = AudioRecorder()
        val audioRecord = mock(AudioRecord::class.java)
        setField(recorder, "audioRecord", audioRecord)
        setField(recorder, "recordingThread", Thread.currentThread())

        AudioRecorder::class.java.getDeclaredMethod(
            "recordLoop",
            AudioRecord::class.java,
            Int::class.javaPrimitiveType,
        ).apply { isAccessible = true }.invoke(recorder, audioRecord, 2)

        verify(audioRecord).release()
        verify(audioRecord, never()).stop()
        assertNull(getField(recorder, "audioRecord"))
        assertNull(getField(recorder, "recordingThread"))
    }

    private fun setField(target: AudioRecorder, name: String, value: Any?) {
        AudioRecorder::class.java.getDeclaredField(name).apply { isAccessible = true }.set(target, value)
    }

    private fun getField(target: AudioRecorder, name: String): Any? =
        AudioRecorder::class.java.getDeclaredField(name).apply { isAccessible = true }.get(target)
}
