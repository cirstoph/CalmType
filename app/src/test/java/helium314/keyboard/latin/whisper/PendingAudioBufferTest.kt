// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.whisper

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PendingAudioBufferTest {
    @Test fun appendGrowsCapacityAndKeepsOrder() {
        val buffer = PendingAudioBuffer(4)
        buffer.append(floatArrayOf(1f, 2f, 3f))
        buffer.append(floatArrayOf(4f, 5f, 6f, 7f, 8f))
        assertEquals(8, buffer.size)
        assertEquals(listOf(1f, 2f, 3f, 4f, 5f, 6f, 7f, 8f), buffer.snapshot().toList())
    }

    @Test fun consumeRemovesExactPrefix() {
        val buffer = PendingAudioBuffer(8)
        buffer.append(floatArrayOf(1f, 2f, 3f, 4f))
        buffer.consume(2)
        assertEquals(2, buffer.size)
        assertEquals(listOf(3f, 4f), buffer.snapshot().toList())
        buffer.append(floatArrayOf(5f))
        assertEquals(listOf(3f, 4f, 5f), buffer.snapshot().toList())
    }

    @Test fun overConsumptionEmptiesBuffer() {
        val buffer = PendingAudioBuffer(4)
        buffer.append(floatArrayOf(1f, 2f))
        buffer.consume(10)
        assertEquals(0, buffer.size)
        assertTrue(buffer.snapshot().isEmpty())
    }

    @Test fun snapshotIsIndependentOfLaterMutation() {
        val buffer = PendingAudioBuffer(4)
        buffer.append(floatArrayOf(1f, 2f))
        val snapshot = buffer.snapshot()
        buffer.append(floatArrayOf(3f))
        buffer.consume(1)
        assertEquals(listOf(1f, 2f), snapshot.toList())
        assertEquals(listOf(2f, 3f), buffer.snapshot().toList())
    }

    @Test fun clearResetsSizeButKeepsUsable() {
        val buffer = PendingAudioBuffer(2)
        buffer.append(floatArrayOf(1f, 2f, 3f))
        buffer.clear()
        assertEquals(0, buffer.size)
        assertFalse(buffer.snapshot().isNotEmpty())
        buffer.append(floatArrayOf(9f))
        assertEquals(listOf(9f), buffer.snapshot().toList())
    }
}
