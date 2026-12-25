// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.dictation.nemotron

import kotlin.test.Test
import kotlin.test.assertEquals

class NemotronEngineTest {
    @Test fun streamConfigurationKeepsLeadingPunctuation() {
        val options = mutableMapOf<String, String>()

        configureNemotron("de") { key, value -> options[key] = value }

        assertEquals("de", options["language"])
        assertEquals("1", options["keep_leading_punct"])
    }
}
