// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.dictation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class StreamingTranscriptStateTest {
    private fun state(language: String = "de") = StreamingTranscriptState(language) { raw ->
        TranscriptPostProcessor.process(raw, language, PostProcessOptions())
    }

    @Test fun partialsDoNotCommitSegment() {
        val state = state()
        assertEquals("Hallo", state.partial("hallo"))
        assertEquals("Hallo Welt", state.partial("hallo Welt"))
        val segment = state.completeSegment("hallo Welt!")
        assertEquals("Hallo Welt!", segment?.fullText)
        assertEquals("Hallo Welt!", segment?.delta)
    }

    @Test fun consecutiveSegmentsEmitOnlyNewDelta() {
        val state = state("en")
        val first = state.completeSegment("hello.")
        val second = state.completeSegment("world.")
        assertEquals("Hello.", first?.fullText)
        assertEquals("Hello.", first?.delta)
        assertEquals("Hello. World.", second?.fullText)
        assertEquals(" World.", second?.delta)
        assertEquals("Hello. World. Again", state.partial("again"))
    }

    @Test fun blankSegmentDoesNotChangeCommittedText() {
        val state = state()
        state.completeSegment("hallo.")
        assertNull(state.completeSegment(" "))
        assertEquals("Hallo.", state.partial(""))
    }

    @Test fun leadingPunctuationIsCommittedWithPreviousSegment() {
        val state = state()
        val first = state.completeSegment("erster Satz")
        val second = state.completeSegment(". zweiter Satz")

        assertEquals("Erster Satz", first?.fullText)
        assertEquals("Erster Satz. Zweiter Satz", second?.fullText)
        assertEquals(". Zweiter Satz", second?.delta)
    }

    @Test fun newPartialUsesCommittedPrefix() {
        val state = state()
        state.completeSegment("dies ist ein Test.")
        assertEquals("Dies ist ein Test. Zweiter", state.partial("zweiter"))
    }
}
