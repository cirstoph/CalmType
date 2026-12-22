// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.dictation

internal class DictationSessionState {
    var current: RecordingState = RecordingState.IDLE
        private set

    fun beginLoading(): Boolean = transition(RecordingState.IDLE, RecordingState.LOADING)

    fun beginRecording(): Boolean = transition(RecordingState.LOADING, RecordingState.RECORDING)

    fun beginFinalizing(): Boolean = transition(RecordingState.RECORDING, RecordingState.FINALIZING)

    fun reset() {
        current = RecordingState.IDLE
    }

    private fun transition(expected: RecordingState, next: RecordingState): Boolean {
        if (current != expected) return false
        current = next
        return true
    }
}
