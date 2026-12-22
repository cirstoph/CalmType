package helium314.keyboard.latin.dictation.nemotron

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DownloadProgressTrackerTest {
    @Test fun publishesOnlyWhenDisplayedPercentChanges() {
        val tracker = DownloadProgressTracker()

        assertTrue(tracker.shouldPublish(0f))
        assertFalse(tracker.shouldPublish(0.009f))
        assertTrue(tracker.shouldPublish(0.01f))
        assertFalse(tracker.shouldPublish(0.019f))
        assertTrue(tracker.shouldPublish(0.02f))
    }

    @Test fun publishesFinalCompletionAfterFractionalProgress() {
        val tracker = DownloadProgressTracker()

        assertTrue(tracker.shouldPublish(0.991f))
        assertFalse(tracker.shouldPublish(0.999f))
        assertTrue(tracker.shouldPublish(1f))
    }
}
