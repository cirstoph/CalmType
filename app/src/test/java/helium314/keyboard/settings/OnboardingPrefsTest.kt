// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings

import android.content.Context
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Before
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class OnboardingPrefsTest {
    private lateinit var prefs: SharedPreferences

    @Before fun setUp() {
        prefs = ApplicationProvider.getApplicationContext<Context>()
            .getSharedPreferences("onboarding-test", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
    }

    @After fun tearDown() {
        prefs.edit().clear().commit()
    }

    @Test fun newInstallNeedsOnboarding() {
        OnboardingPrefs.migrateForUpgrade(prefs, 0)
        assertFalse(OnboardingPrefs.isCompleted(prefs))
        assertFalse(OnboardingPrefs.isLanguageConfigured(prefs))
    }

    @Test fun existingInstallSkipsIntroductoryOnboarding() {
        OnboardingPrefs.migrateForUpgrade(prefs, 10004)
        assertTrue(OnboardingPrefs.isCompleted(prefs))
        assertTrue(OnboardingPrefs.isLanguageConfigured(prefs))
    }

    @Test fun laterUpgradeDoesNotChangeOnboardingState() {
        OnboardingPrefs.migrateForUpgrade(prefs, 10005)
        assertFalse(OnboardingPrefs.isCompleted(prefs))
        assertFalse(OnboardingPrefs.isLanguageConfigured(prefs))
    }

    @Test fun closingDoesNotMarkLanguageAsConfigured() {
        OnboardingPrefs.markCompleted(prefs)
        assertTrue(OnboardingPrefs.isCompleted(prefs))
        assertFalse(OnboardingPrefs.isLanguageConfigured(prefs))
    }

    @Test fun languageConfirmationDoesNotCompleteWholeOnboarding() {
        OnboardingPrefs.markLanguageConfigured(prefs)
        assertTrue(OnboardingPrefs.isLanguageConfigured(prefs))
        assertFalse(OnboardingPrefs.isCompleted(prefs))
    }
}
