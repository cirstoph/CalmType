// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings

import helium314.keyboard.latin.common.Constants.Subtype.ExtraValue
import helium314.keyboard.latin.settings.SettingsSubtype
import helium314.keyboard.latin.utils.LayoutType
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class OnboardingSubtypeTest {
    private val fallback = SettingsSubtype(Locale.GERMAN, "")

    @Test fun resourceSubtypeKeepsLayoutAndAddsSecondaryLocale() {
        val resource = fallback.withLayout(LayoutType.MAIN, "qwertz")
        val result = buildOnboardingSubtype(resource, fallback, "qwertz", Locale.ENGLISH)
        assertEquals(resource.with(ExtraValue.SECONDARY_LOCALES, "en"), result)
    }

    @Test fun missingResourceUsesFallbackLayout() {
        val result = buildOnboardingSubtype(null, fallback, "qwerty", null)
        assertEquals(Locale.GERMAN, result.locale)
        assertEquals("qwerty", result.mainLayoutName())
        assertFalse(result.hasExtraValueOf(ExtraValue.SECONDARY_LOCALES))
    }

    @Test fun noSecondaryLocaleRemovesOldValue() {
        val resource = fallback
            .withLayout(LayoutType.MAIN, "qwertz")
            .with(ExtraValue.SECONDARY_LOCALES, "en")
        val result = buildOnboardingSubtype(resource, fallback, "qwertz", null)
        assertFalse(result.hasExtraValueOf(ExtraValue.SECONDARY_LOCALES))
    }

    @Test fun primaryLanguageIsNotDuplicatedAsSecondary() {
        val resource = fallback.withLayout(LayoutType.MAIN, "qwertz")
        val result = buildOnboardingSubtype(resource, fallback, "qwertz", Locale.GERMAN)
        assertFalse(result.hasExtraValueOf(ExtraValue.SECONDARY_LOCALES))
    }
}
