// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.dictation

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import helium314.keyboard.latin.settings.Settings
import java.io.File

internal object DictationPreferenceMigration {
    private const val LEGACY_LANGUAGE_KEY = "whisper_language"
    private const val LEGACY_SPOKEN_PUNCTUATION_KEY = "dictation_voice_commands"
    private val LEGACY_LOG_NAMES = listOf("whisper_debug.log", "whisper_debug.previous.log")

    fun migrate(prefs: SharedPreferences) {
        migrateString(prefs, LEGACY_LANGUAGE_KEY, Settings.PREF_DICTATION_LANGUAGE)
        migrateBoolean(prefs, LEGACY_SPOKEN_PUNCTUATION_KEY, Settings.PREF_DICTATION_SPOKEN_PUNCTUATION)
    }

    fun deleteLegacyLogs(context: Context) {
        val roots = listOf(context.filesDir, context.getExternalFilesDir(null)).filterNotNull().distinct()
        roots.forEach { root ->
            LEGACY_LOG_NAMES.forEach { name -> File(root, name).delete() }
        }
    }

    private fun migrateString(prefs: SharedPreferences, legacyKey: String, newKey: String) {
        if (!prefs.contains(legacyKey)) return
        val value = prefs.getString(legacyKey, null)
        prefs.edit {
            if (value != null && !prefs.contains(newKey)) putString(newKey, value)
            remove(legacyKey)
        }
    }

    private fun migrateBoolean(prefs: SharedPreferences, legacyKey: String, newKey: String) {
        if (!prefs.contains(legacyKey)) return
        val value = prefs.getBoolean(legacyKey, false)
        prefs.edit {
            if (!prefs.contains(newKey)) putBoolean(newKey, value)
            remove(legacyKey)
        }
    }
}
