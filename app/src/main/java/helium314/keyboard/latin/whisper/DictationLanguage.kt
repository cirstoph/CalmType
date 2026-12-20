// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.whisper

data class DictationLanguageOption(
    val value: String,
    val label: String,
    val shortLabel: String,
)

object DictationLanguages {
    val options = listOf(
        DictationLanguageOption("auto", "Auto-detect", "Auto"),
        DictationLanguageOption("de", "Deutsch", "DE"),
        DictationLanguageOption("en", "English", "EN"),
        DictationLanguageOption("fr", "Français", "FR"),
        DictationLanguageOption("nl", "Nederlands", "NL"),
    )
}
