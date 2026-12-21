// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings

import helium314.keyboard.latin.common.Constants.Subtype.ExtraValue
import helium314.keyboard.latin.settings.SettingsSubtype
import helium314.keyboard.latin.utils.LayoutType
import java.util.Locale

internal fun buildOnboardingSubtype(
    resourceSubtype: SettingsSubtype?,
    fallbackSubtype: SettingsSubtype,
    layout: String,
    secondaryLocale: Locale?,
): SettingsSubtype {
    val base = resourceSubtype ?: fallbackSubtype.withLayout(LayoutType.MAIN, layout)
    return if (secondaryLocale == null || secondaryLocale == base.locale) {
        base.without(ExtraValue.SECONDARY_LOCALES)
    } else {
        base.with(ExtraValue.SECONDARY_LOCALES, secondaryLocale.toLanguageTag())
    }
}
