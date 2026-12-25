// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.dictation

import helium314.keyboard.latin.dictation.MicPressTracker.Action
import kotlin.test.Test
import kotlin.test.assertEquals

class MicPressTrackerTest {
    private var now = 1_000L
    private val tracker = MicPressTracker(tapThresholdMs = 400) { now }

    @Test fun autoTapStartsAndSecondTapStops() {
        assertEquals(Action.START, tracker.onPress(recording = false))
        now += 100
        assertEquals(Action.NONE, tracker.onRelease(MicButtonMode.AUTO, recording = true))
        now += 3000
        assertEquals(Action.STOP, tracker.onPress(recording = true))
        assertEquals(Action.NONE, tracker.onRelease(MicButtonMode.AUTO, recording = false))
    }

    @Test fun autoLongPressIsPushToTalk() {
        assertEquals(Action.START, tracker.onPress(recording = false))
        now += 1500
        assertEquals(Action.STOP, tracker.onRelease(MicButtonMode.AUTO, recording = true))
    }

    @Test fun holdModeStopsOnEveryRelease() {
        assertEquals(Action.START, tracker.onPress(recording = false))
        now += 50
        assertEquals(Action.STOP, tracker.onRelease(MicButtonMode.HOLD, recording = true))
    }

    @Test fun toggleModeIgnoresRelease() {
        assertEquals(Action.START, tracker.onPress(recording = false))
        now += 5000
        assertEquals(Action.NONE, tracker.onRelease(MicButtonMode.TOGGLE, recording = true))
        assertEquals(Action.STOP, tracker.onPress(recording = true))
    }

    @Test fun releaseWithoutRecordingDoesNothing() {
        assertEquals(Action.NONE, tracker.onRelease(MicButtonMode.HOLD, recording = false))
    }
}

class TranscriptPostProcessorTest {
    private val defaults = PostProcessOptions()
    private fun fr(s: String, o: PostProcessOptions = defaults) = TranscriptPostProcessor.process(s, "fr", o)
    private fun en(s: String, o: PostProcessOptions = defaults) = TranscriptPostProcessor.process(s, "en", o)
    private fun de(s: String, o: PostProcessOptions = defaults) = TranscriptPostProcessor.process(s, "de", o)

    @Test fun frenchSpokenPunctuation() {
        assertEquals("Bonjour à tous ?", fr("bonjour à tous point d'interrogation"))
        assertEquals("C'est fini. Ensuite on verra", fr("c'est fini point Ensuite on verra"))
        assertEquals("C'est fini.", fr("c'est fini point."))
        assertEquals("Oui, bien sûr.", fr("oui virgule bien sûr point"))
    }

    @Test fun frenchAmbiguousWordsAreKept() {
        assertEquals("Le point de vue est clair", fr("le point de vue est clair"))
        assertEquals("3 virgule 5", fr("3 virgule 5"))
    }

    @Test fun germanSpokenPunctuationAndFillers() {
        assertEquals("Das ist gut.", de("das ist gut punkt"))
        assertEquals("Ja, nein.", de("ja komma nein punkt"))
        assertEquals("Das ist gut", de("ähm das ist gut"))
        assertEquals("Erste Zeile\nZweite Zeile", de("erste Zeile neue Zeile zweite Zeile"))
    }

    @Test fun germanAmbiguousWordsAreKept() {
        assertEquals("Der punkt ist klar", de("der punkt ist klar"))
        assertEquals("3 komma 5", de("3 komma 5"))
    }

    @Test fun lineBreaks() {
        assertEquals("Première ligne\nDeuxième ligne", fr("première ligne à la ligne deuxième ligne"))
        assertEquals("One\n\nTwo", en("one new paragraph two"))
    }

    @Test fun englishCommandsAndFillers() {
        assertEquals("Hello. How are you?", en("hello full stop how are you question mark"))
        assertEquals("I think that works", en("um I think uh that works"))
        assertEquals("Yes.", en("yes period"))
        assertEquals("The period of time", en("the period of time"))
    }

    @Test fun userReplacementsComeFirst() {
        val options = PostProcessOptions(replacements = listOf("calmtype" to "CalmType"))
        assertEquals("Bienvenue chez CalmType.", fr("bienvenue chez calmtype point", options))
    }

    @Test fun typographyPerLanguage() {
        assertEquals("Ça va ?", fr("ça va?"))
        assertEquals("Ok?", en("ok ?"))
        assertEquals("Oui, non", fr("oui ,non"))
    }

    @Test fun noDuplicatePunctuation() {
        assertEquals("C'est fini.", fr("C'est fini. point"))
    }

    @Test fun switchesOff() {
        val off = PostProcessOptions(spokenPunctuation = false, removeFillers = false)
        assertEquals("Euh bonjour point", fr("euh bonjour point", off))
    }

    @Test fun parsesReplacementRules() {
        val rules = PostProcessOptions.parseReplacements("a => b\n# comment\n c = d \nbad line\n => x")
        assertEquals(listOf("a" to "b", "c" to "d"), rules)
    }
}

class DictationTextAccumulatorTest {
    @Test fun continuousSegmentsEmitOnlyNewText() {
        val accumulator = DictationTextAccumulator()
        assertEquals("Hello", accumulator.segment("Hello", ""))
        assertEquals(" world", accumulator.segment("Hello world", ""))
        assertEquals(" again", accumulator.partial("Hello world again"))
        assertEquals(" again", accumulator.segment("Hello world again", ""))
    }

    @Test fun partialDoesNotChangeCommittedText() {
        val accumulator = DictationTextAccumulator()
        accumulator.segment("Hallo", "")
        assertEquals(" Welt", accumulator.partial("Hallo Welt"))
        assertEquals(" Welt!", accumulator.partial("Hallo Welt!"))
        assertEquals(" Welt!", accumulator.segment("Hallo Welt!", ""))
    }

    @Test fun changedContextDoesNotDuplicateEmittedText() {
        val accumulator = DictationTextAccumulator()
        accumulator.segment("Hello world", "")
        assertEquals("", accumulator.segment("Goodbye", ""))
        assertEquals("", accumulator.partial("Goodbye"))
    }

    @Test fun revisedContextKeepsLastPartialUntilTheNextSegment() {
        val accumulator = DictationTextAccumulator()
        accumulator.segment("Hello world", "")
        assertEquals(" again", accumulator.partial("Hello world again"))
        assertEquals(" again", accumulator.partial("Goodbye"))
        assertEquals(" Goodbye", accumulator.segment("Goodbye", " Goodbye"))
        assertEquals("", accumulator.partial("Goodbye"))
    }

    @Test fun changedContextUsesOnlyTheNewSegmentDelta() {
        val accumulator = DictationTextAccumulator()
        accumulator.segment("Hello world", "")
        assertEquals(" Goodbye", accumulator.segment("Goodbye", " Goodbye"))
        assertEquals("", accumulator.partial("Goodbye"))
    }

    @Test fun processedSegmentsKeepAStablePrefix() {
        val accumulator = DictationTextAccumulator()
        val options = PostProcessOptions()
        val first = TranscriptPostProcessor.process("Dies ist ein Beispiel", "de", options)
        val second = TranscriptPostProcessor.process("Text 1, 2, 3", "de", options)
        val fullText = TranscriptPostProcessor.joinSegments(first, second, "de")
        assertEquals(first, accumulator.segment(first, ""))
        assertEquals(" $second", accumulator.segment(fullText, ""))
        assertEquals("", accumulator.partial(fullText))
    }

    @Test fun resetStartsANewDictation() {
        val accumulator = DictationTextAccumulator()
        accumulator.segment("Hello world", "")
        accumulator.reset()
        assertEquals("Hallo", accumulator.partial("Hallo"))
        assertEquals("Hallo", accumulator.segment("Hallo", ""))
    }
}

class SegmentJoinTest {
    @Test fun midSentenceSegmentLosesItsCapital() {
        assertEquals("le nouveau modèle avec", TranscriptPostProcessor.joinSegments("le nouveau modèle", "Avec"))
        assertEquals("C'est fini. Avec", TranscriptPostProcessor.joinSegments("C'est fini.", "Avec"))
        assertEquals("ligne\nAvec", TranscriptPostProcessor.joinSegments("ligne\n", "Avec"))
        assertEquals("Avec", TranscriptPostProcessor.joinSegments("", "Avec"))
    }

    @Test fun capitalizedNamesAndAcronymsAreKept() {
        assertEquals("chez NVIDIA", TranscriptPostProcessor.joinSegments("chez", "NVIDIA"))
        assertEquals("déjà 3 fois", TranscriptPostProcessor.joinSegments("déjà", "3 fois"))
    }

    @Test fun leadingPunctuationStaysAttachedToPreviousSegment() {
        assertEquals("Erster Satz. Zweiter Satz",
            TranscriptPostProcessor.joinSegments("Erster Satz", ". Zweiter Satz", "de"))
        assertEquals("Ja, nein", TranscriptPostProcessor.joinSegments("Ja", ", nein", "de"))
        assertEquals("Was? Ja", TranscriptPostProcessor.joinSegments("Was", "? Ja", "de"))
    }

    @Test fun germanNounsKeepTheirCapital() {
        assertEquals("das Haus ist alt", TranscriptPostProcessor.joinSegments("das", "Haus ist alt", "de"))
        assertEquals("Das Haus", TranscriptPostProcessor.joinSegments("Das", "Haus", "de"))
    }
}
