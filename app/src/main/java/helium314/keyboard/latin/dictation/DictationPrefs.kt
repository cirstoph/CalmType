// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.dictation

import android.content.Context
import androidx.core.content.edit
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.prefs

class DictationPrefs(context: Context) {
    private val prefs = context.applicationContext.prefs()

    var language: String
        get() = prefs.getString(Settings.PREF_DICTATION_LANGUAGE, Defaults.PREF_DICTATION_LANGUAGE)!!
        set(value) = prefs.edit { putString(Settings.PREF_DICTATION_LANGUAGE, value) }

    var liveText: Boolean
        get() = prefs.getBoolean(Settings.PREF_DICTATION_LIVE_TEXT, Defaults.PREF_DICTATION_LIVE_TEXT)
        set(value) = prefs.edit { putBoolean(Settings.PREF_DICTATION_LIVE_TEXT, value) }

    var micButtonMode: MicButtonMode
        get() = MicButtonMode.fromPref(prefs.getString(Settings.PREF_MIC_BUTTON_MODE, Defaults.PREF_MIC_BUTTON_MODE))
        set(value) = prefs.edit { putString(Settings.PREF_MIC_BUTTON_MODE, value.name.lowercase()) }

    var modelRedownloadNeeded: Boolean
        get() = prefs.getBoolean(Settings.PREF_MODEL_REDOWNLOAD, Defaults.PREF_MODEL_REDOWNLOAD)
        set(value) = prefs.edit { putBoolean(Settings.PREF_MODEL_REDOWNLOAD, value) }

    var spokenPunctuation: Boolean
        get() = prefs.getBoolean(
            Settings.PREF_DICTATION_SPOKEN_PUNCTUATION,
            Defaults.PREF_DICTATION_SPOKEN_PUNCTUATION,
        )
        set(value) = prefs.edit { putBoolean(Settings.PREF_DICTATION_SPOKEN_PUNCTUATION, value) }

    var removeFillers: Boolean
        get() = prefs.getBoolean(Settings.PREF_DICTATION_REMOVE_FILLERS, Defaults.PREF_DICTATION_REMOVE_FILLERS)
        set(value) = prefs.edit { putBoolean(Settings.PREF_DICTATION_REMOVE_FILLERS, value) }

    var replacements: String
        get() = prefs.getString(Settings.PREF_DICTATION_REPLACEMENTS, "") ?: ""
        set(value) = prefs.edit { putString(Settings.PREF_DICTATION_REPLACEMENTS, value) }

    val postProcessOptions: PostProcessOptions
        get() = PostProcessOptions(
            spokenPunctuation = spokenPunctuation,
            removeFillers = removeFillers,
            replacements = PostProcessOptions.parseReplacements(replacements),
        )
}
