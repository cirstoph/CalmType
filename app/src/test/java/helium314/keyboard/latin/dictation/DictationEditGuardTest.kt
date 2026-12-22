// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.dictation

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DictationEditGuardTest {
    @Test fun manualCompositionWithoutPartialIsUserEdit() {
        val guard = DictationEditGuard()
        assertFalse(guard.isUserEdit(""))
        assertTrue(guard.isUserEdit("typed"))
    }

    @Test fun unchangedPartialIsNotUserEdit() {
        val guard = DictationEditGuard()
        guard.onPartial(" dictated")
        assertFalse(guard.isUserEdit(" dictated"))
    }

    @Test fun changedPartialIsLatchedAsUserEdit() {
        val guard = DictationEditGuard()
        guard.onPartial(" dictated")
        assertTrue(guard.checkAndLatchUserEdit(" typed"))
        assertTrue(guard.checkAndLatchUserEdit(" dictated"))
    }

    @Test fun queryDoesNotLatchUserEdit() {
        val guard = DictationEditGuard()
        guard.onPartial(" dictated")
        assertTrue(guard.isUserEdit(" typed"))
        assertFalse(guard.isUserEdit(" dictated"))
    }

    @Test fun cancellationKeepsManualCompositionWhenNoPartialExists() {
        val guard = DictationEditGuard()
        assertFalse(guard.shouldClearProvisionalText("typed"))
    }

    @Test fun cancellationClearsOnlyUnmodifiedPartial() {
        val guard = DictationEditGuard()
        guard.onPartial(" dictated")
        assertTrue(guard.shouldClearProvisionalText(" dictated"))
        guard.reset()
        guard.onPartial(" dictated")
        assertFalse(guard.shouldClearProvisionalText(" typed"))
    }

    @Test fun cancellationWithNoTextDoesNothing() {
        val guard = DictationEditGuard()
        assertFalse(guard.shouldClearProvisionalText(""))
    }

    @Test fun resetAllowsNewPhraseAfterUserEdit() {
        val guard = DictationEditGuard()
        guard.onPartial(" old")
        assertTrue(guard.checkAndLatchUserEdit(" manual"))
        guard.reset()
        assertFalse(guard.isUserEdit(""))
        guard.onPartial(" new")
        assertFalse(guard.isUserEdit(" new"))
    }

    @Test fun clearedComposingCacheDoesNotBlockPartials() {
        val guard = DictationEditGuard()
        guard.onPartial(" dictated")
        assertFalse(guard.isUserEdit(""))
        guard.onPartial(" next")
        assertFalse(guard.isUserEdit(" next"))
    }

    @Test fun explicitUserEditSurvivesClearedCache() {
        val guard = DictationEditGuard()
        guard.onPartial(" dictated")
        guard.onUserEdit()
        assertTrue(guard.isUserEdit(""))
        assertFalse(guard.shouldClearProvisionalText(""))
    }
}
