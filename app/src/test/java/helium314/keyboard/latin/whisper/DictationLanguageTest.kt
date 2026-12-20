// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.whisper

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DictationLanguageTest {
    @Test fun optionsHaveUniqueValuesAndLabels() {
        val options = DictationLanguages.options
        assertEquals(options.size, options.map { it.value }.toSet().size)
        assertTrue(options.any { it.value == "de" })
        options.forEach {
            assertTrue(it.label.isNotBlank())
            assertTrue(it.shortLabel.isNotBlank())
        }
    }
}
