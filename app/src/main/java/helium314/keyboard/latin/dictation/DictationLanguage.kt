// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.dictation

import android.content.Context
import helium314.keyboard.compat.locale
import helium314.keyboard.latin.R
import java.util.Locale

private const val AUTO = "auto"
private const val KEYBOARD = "keyboard"

enum class DictationLanguageSupport {
    READY,
    ADAPTATION_READY,
}

data class DictationLanguageOption(
    val value: String,
    val engineValue: String = value,
    val support: DictationLanguageSupport = DictationLanguageSupport.READY,
)

object DictationLanguages {
    private fun locale(
        value: String,
        engineValue: String = value,
        support: DictationLanguageSupport = DictationLanguageSupport.READY,
    ) = DictationLanguageOption(value, engineValue, support)

    private val localeOptions = listOf(
        locale("en", "en-US"),
        locale("en-GB"),
        locale("es-US"),
        locale("es-ES"),
        locale("fr", "fr-FR"),
        locale("fr-CA"),
        locale("it-IT"),
        locale("pt-BR"),
        locale("pt-PT"),
        locale("nl", "nl-NL"),
        locale("de", "de-DE"),
        locale("tr-TR"),
        locale("ru-RU"),
        locale("ar-AR"),
        locale("hi-IN"),
        locale("ja-JP"),
        locale("ko-KR"),
        locale("vi-VN"),
        locale("uk-UA"),
        locale("pl-PL"),
        locale("sv-SE"),
        locale("cs-CZ"),
        locale("nb-NO"),
        locale("da-DK"),
        locale("bg-BG"),
        locale("fi-FI"),
        locale("hr-HR"),
        locale("sk-SK"),
        locale("zh-CN"),
        locale("hu-HU"),
        locale("ro-RO"),
        locale("et-EE"),
        locale("el-GR", support = DictationLanguageSupport.ADAPTATION_READY),
        locale("lt-LT", support = DictationLanguageSupport.ADAPTATION_READY),
        locale("lv-LV", support = DictationLanguageSupport.ADAPTATION_READY),
        locale("mt-MT", support = DictationLanguageSupport.ADAPTATION_READY),
        locale("sl-SI", support = DictationLanguageSupport.ADAPTATION_READY),
        locale("he-IL", support = DictationLanguageSupport.ADAPTATION_READY),
        locale("th-TH", support = DictationLanguageSupport.ADAPTATION_READY),
        locale("nn-NO", support = DictationLanguageSupport.ADAPTATION_READY),
    )

    val options = listOf(
        DictationLanguageOption(AUTO),
        DictationLanguageOption(KEYBOARD),
    ) + localeOptions

    private val defaultEngineLocales = mapOf(
        "en" to "en-US",
        "es" to "es-US",
        "fr" to "fr-FR",
        "it" to "it-IT",
        "pt" to "pt-BR",
        "nl" to "nl-NL",
        "de" to "de-DE",
        "tr" to "tr-TR",
        "ru" to "ru-RU",
        "ar" to "ar-AR",
        "hi" to "hi-IN",
        "ja" to "ja-JP",
        "ko" to "ko-KR",
        "vi" to "vi-VN",
        "uk" to "uk-UA",
        "pl" to "pl-PL",
        "sv" to "sv-SE",
        "cs" to "cs-CZ",
        "nb" to "nb-NO",
        "da" to "da-DK",
        "bg" to "bg-BG",
        "fi" to "fi-FI",
        "hr" to "hr-HR",
        "sk" to "sk-SK",
        "zh" to "zh-CN",
        "hu" to "hu-HU",
        "ro" to "ro-RO",
        "et" to "et-EE",
    )

    fun resolve(preference: String, keyboardLocale: Locale): String = when (preference) {
        AUTO -> AUTO
        KEYBOARD -> forKeyboard(keyboardLocale)
        else -> localeOptions.firstOrNull {
            it.value.equals(preference, ignoreCase = true) ||
                it.engineValue.equals(preference, ignoreCase = true)
        }?.takeIf { it.support == DictationLanguageSupport.READY }?.engineValue ?: AUTO
    }

    private fun forKeyboard(keyboardLocale: Locale): String {
        val tag = keyboardLocale.toLanguageTag()
        localeOptions.firstOrNull {
            it.support == DictationLanguageSupport.READY &&
                (it.value.equals(tag, ignoreCase = true) || it.engineValue.equals(tag, ignoreCase = true))
        }?.let { return it.engineValue }
        val language = keyboardLocale.language.lowercase().let { if (it == "no") "nb" else it }
        return defaultEngineLocales[language] ?: AUTO
    }

    fun label(context: Context, option: DictationLanguageOption, keyboardLocale: Locale): String {
        val displayLocale = context.resources.configuration.locale()
        return when (option.value) {
            AUTO -> context.getString(R.string.dictation_language_auto)
            KEYBOARD -> context.getString(
                R.string.dictation_language_keyboard,
                keyboardLocale.getDisplayName(displayLocale),
            )
            else -> {
                val name = Locale.forLanguageTag(option.engineValue).getDisplayName(displayLocale)
                val base = "$name (${option.engineValue})"
                if (option.support == DictationLanguageSupport.ADAPTATION_READY) {
                    "$base — ${context.getString(R.string.dictation_language_adaptation)}"
                } else {
                    base
                }
            }
        }
    }
}
