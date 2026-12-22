// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.dictation

import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

class DictationLanguageTest {
    @Test fun catalogContainsAllModelLocales() {
        val locales = DictationLanguages.options.drop(2)
        assertEquals(40, locales.size)
        assertEquals(32, locales.count { it.support == DictationLanguageSupport.READY })
        assertEquals(8, locales.count { it.support == DictationLanguageSupport.ADAPTATION_READY })
        assertEquals(locales.size, locales.map { it.value }.toSet().size)
        assertEquals(locales.size, locales.map { it.engineValue }.toSet().size)
    }

    @Test fun legacyPreferencesKeepWorking() {
        assertEquals("de-DE", DictationLanguages.resolve("de", Locale.GERMANY))
        assertEquals("en-US", DictationLanguages.resolve("en", Locale.GERMANY))
        assertEquals("fr-FR", DictationLanguages.resolve("fr", Locale.GERMANY))
        assertEquals("nl-NL", DictationLanguages.resolve("nl", Locale.GERMANY))
        assertEquals("en-GB", DictationLanguages.resolve("en-GB", Locale.GERMANY))
        assertEquals("auto", DictationLanguages.resolve("auto", Locale.GERMANY))
    }

    @Test fun keyboardLanguageUsesRegionAndReadyFallbacks() {
        assertEquals("de-DE", DictationLanguages.resolve("keyboard", Locale.GERMANY))
        assertEquals("en-GB", DictationLanguages.resolve("keyboard", Locale.UK))
        assertEquals("fr-CA", DictationLanguages.resolve("keyboard", Locale.CANADA_FRENCH))
        assertEquals("es-ES", DictationLanguages.resolve("keyboard", Locale.forLanguageTag("es-ES")))
        assertEquals("en-US", DictationLanguages.resolve("keyboard", Locale.forLanguageTag("en-AU")))
        assertEquals("nb-NO", DictationLanguages.resolve("keyboard", Locale.forLanguageTag("no-NO")))
    }

    @Test fun unavailableLanguagesFallBackToAuto() {
        assertEquals("auto", DictationLanguages.resolve("keyboard", Locale.forLanguageTag("el-GR")))
        assertEquals("auto", DictationLanguages.resolve("keyboard", Locale.forLanguageTag("xx-ZZ")))
        assertEquals("auto", DictationLanguages.resolve("el-GR", Locale.GERMANY))
        assertEquals("auto", DictationLanguages.resolve("unknown", Locale.GERMANY))
    }

    @Test fun cleanupRulesAcceptFullLocales() {
        assertEquals(DictationTextRules.forLanguage("de"), DictationTextRules.forLanguage("de-DE"))
        assertEquals(DictationTextRules.fillers("fr"), DictationTextRules.fillers("fr-CA"))
        assertEquals(
            "Das Haus",
            TranscriptPostProcessor.joinSegments("Das", "Haus", "de-DE"),
        )
    }
}
