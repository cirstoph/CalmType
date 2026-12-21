// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.dictation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DictationSessionStateTest {
    @Test fun completeSessionFollowsOrderedTransitions() {
        val state = DictationSessionState()
        assertEquals(RecordingState.IDLE, state.current)
        assertTrue(state.beginLoading())
        assertEquals(RecordingState.LOADING, state.current)
        assertTrue(state.beginRecording())
        assertEquals(RecordingState.RECORDING, state.current)
        assertTrue(state.beginFinalizing())
        assertEquals(RecordingState.FINALIZING, state.current)
        state.reset()
        assertEquals(RecordingState.IDLE, state.current)
    }

    @Test fun invalidTransitionsAreRejected() {
        val state = DictationSessionState()
        assertFalse(state.beginRecording())
        assertFalse(state.beginFinalizing())
        assertTrue(state.beginLoading())
        assertFalse(state.beginLoading())
        assertFalse(state.beginFinalizing())
        assertTrue(state.beginRecording())
        assertFalse(state.beginRecording())
        assertEquals(RecordingState.RECORDING, state.current)
    }

    @Test fun resetAllowsNewSessionFromEveryActiveState() {
        val state = DictationSessionState()
        state.beginLoading()
        state.reset()
        assertTrue(state.beginLoading())
        state.beginRecording()
        state.reset()
        assertTrue(state.beginLoading())
        state.beginRecording()
        state.beginFinalizing()
        state.reset()
        assertTrue(state.beginLoading())
    }
}
