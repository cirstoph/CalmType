// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.dictation

import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DictationEngineUseTest {
    @Test
    fun deletionWaitsForEngineUsers() {
        assertTrue(DictationEngineUse.acquire())
        assertNull(DictationEngineUse.runIfIdle { "deleted" })
        DictationEngineUse.release()
        assertEquals("deleted", DictationEngineUse.runIfIdle { "deleted" })
    }

    @Test
    fun engineUseWaitsForDeletion() {
        val started = CountDownLatch(1)
        val finish = CountDownLatch(1)
        val thread = Thread {
            DictationEngineUse.runIfIdle {
                started.countDown()
                finish.await(5, TimeUnit.SECONDS)
            }
        }
        thread.start()
        assertTrue(started.await(5, TimeUnit.SECONDS))
        assertFalse(DictationEngineUse.acquire())
        finish.countDown()
        thread.join(5_000)
        assertFalse(thread.isAlive)
        assertTrue(DictationEngineUse.acquire())
        DictationEngineUse.release()
    }
}
