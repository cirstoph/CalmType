// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.preferences

import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class RestorePathTest {
    @Test fun normalNestedEntryStaysInsideRoot() {
        val root = Files.createTempDirectory("calmtype-restore").toFile()
        try {
            val resolved = resolveRestoreFile(root, "layouts/custom.test.json")
            assertEquals(File(root.canonicalFile, "layouts/custom.test.json"), resolved)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test fun traversalEntryIsRejected() {
        val root = Files.createTempDirectory("calmtype-restore").toFile()
        try {
            assertNull(resolveRestoreFile(root, "blacklists/../../outside.txt"))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test fun absoluteEntryIsRejected() {
        val root = Files.createTempDirectory("calmtype-restore").toFile()
        try {
            assertNull(resolveRestoreFile(root, "/tmp/outside.txt"))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test fun siblingWithCommonPrefixIsRejected() {
        val root = Files.createTempDirectory("calmtype-restore").toFile()
        try {
            assertNull(resolveRestoreFile(root, "../${root.name}-outside/file.txt"))
        } finally {
            root.deleteRecursively()
        }
    }
}
