// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.dictation

import android.content.Context
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import helium314.keyboard.latin.settings.Settings
import java.io.File
import org.junit.After
import org.junit.Before
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class DictationPreferenceMigrationTest {
    private lateinit var context: Context
    private lateinit var prefs: SharedPreferences

    @Before fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        prefs = context.getSharedPreferences("dictation-migration-test", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
    }

    @After fun tearDown() {
        prefs.edit().clear().commit()
    }

    @Test fun legacyValuesAreMigratedAndRemoved() {
        prefs.edit()
            .putString("whisper_language", "fr")
            .putBoolean("dictation_voice_commands", false)
            .commit()

        DictationPreferenceMigration.migrate(prefs)

        assertEquals("fr", prefs.getString(Settings.PREF_DICTATION_LANGUAGE, null))
        assertFalse(prefs.getBoolean(Settings.PREF_DICTATION_SPOKEN_PUNCTUATION, true))
        assertFalse(prefs.contains("whisper_language"))
        assertFalse(prefs.contains("dictation_voice_commands"))
    }

    @Test fun existingNewValuesWinAndLegacyKeysAreRemoved() {
        prefs.edit()
            .putString("whisper_language", "fr")
            .putString(Settings.PREF_DICTATION_LANGUAGE, "de")
            .putBoolean("dictation_voice_commands", false)
            .putBoolean(Settings.PREF_DICTATION_SPOKEN_PUNCTUATION, true)
            .commit()

        DictationPreferenceMigration.migrate(prefs)

        assertEquals("de", prefs.getString(Settings.PREF_DICTATION_LANGUAGE, null))
        assertTrue(prefs.getBoolean(Settings.PREF_DICTATION_SPOKEN_PUNCTUATION, false))
        assertFalse(prefs.contains("whisper_language"))
        assertFalse(prefs.contains("dictation_voice_commands"))
    }

    @Test fun legacyLogsAreDeleted() {
        val current = File(context.filesDir, "whisper_debug.log")
        val previous = File(context.filesDir, "whisper_debug.previous.log")
        current.writeText("current")
        previous.writeText("previous")

        DictationPreferenceMigration.deleteLegacyLogs(context)

        assertFalse(current.exists())
        assertFalse(previous.exists())
    }
}
