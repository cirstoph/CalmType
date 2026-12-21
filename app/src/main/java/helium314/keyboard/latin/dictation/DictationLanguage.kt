// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.dictation

import androidx.annotation.StringRes
import helium314.keyboard.latin.R

data class DictationLanguageOption(
    val value: String,
    @param:StringRes val labelRes: Int,
    val shortLabel: String,
)

object DictationLanguages {
    val options = listOf(
        DictationLanguageOption("auto", R.string.dictation_language_auto, "Auto"),
        DictationLanguageOption("de", R.string.dictation_language_de, "DE"),
        DictationLanguageOption("en", R.string.dictation_language_en, "EN"),
        DictationLanguageOption("fr", R.string.dictation_language_fr, "FR"),
        DictationLanguageOption("nl", R.string.dictation_language_nl, "NL"),
    )
}
