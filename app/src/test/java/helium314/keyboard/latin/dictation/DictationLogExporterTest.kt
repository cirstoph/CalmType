// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.dictation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DictationLogExporterTest {
    @Test fun exportIsLimitedToCalmTypeWarningsAndErrors() {
        val command = DictationLogExporter.command().toList()
        assertEquals(listOf("logcat", "-d", "-b", "all"), command.take(4))
        assertEquals("*:S", command.last())
        assertTrue(command.containsAll(DictationLogTags.ALL.map { "$it:W" }))
        assertFalse(command.contains("*:W"))
    }
}
