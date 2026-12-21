// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings

import android.content.SharedPreferences
import androidx.core.content.edit

object OnboardingPrefs {
    private const val COMPLETED_VERSION = "calmtype_onboarding_completed_version"
    private const val LANGUAGE_CONFIGURED = "calmtype_onboarding_language_configured"
    private const val CURRENT_VERSION = 1
    private const val LAST_VERSION_WITHOUT_ONBOARDING = 10004

    fun isCompleted(prefs: SharedPreferences): Boolean =
        prefs.getInt(COMPLETED_VERSION, 0) >= CURRENT_VERSION

    fun isLanguageConfigured(prefs: SharedPreferences): Boolean =
        prefs.getBoolean(LANGUAGE_CONFIGURED, false)

    fun markLanguageConfigured(prefs: SharedPreferences) {
        prefs.edit { putBoolean(LANGUAGE_CONFIGURED, true) }
    }

    fun markCompleted(prefs: SharedPreferences) {
        prefs.edit { putInt(COMPLETED_VERSION, CURRENT_VERSION) }
    }

    fun migrateForUpgrade(prefs: SharedPreferences, oldVersion: Int) {
        if (oldVersion <= 0 || oldVersion > LAST_VERSION_WITHOUT_ONBOARDING) return
        prefs.edit {
            putBoolean(LANGUAGE_CONFIGURED, true)
            if (!isCompleted(prefs)) putInt(COMPLETED_VERSION, CURRENT_VERSION)
        }
    }
}
