// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.dictation.nemotron

import java.io.File
import java.io.RandomAccessFile
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NemotronModelTest {
    @Test fun incompleteModelIsRejected() {
        val root = Files.createTempDirectory("calmtype-incomplete").toFile()
        try {
            val dir = File(root, NemotronModel.DIR_NAME)
            dir.mkdirs()
            NemotronModel.FILE_SIZES.forEach { (name, size) ->
                RandomAccessFile(File(dir, name), "rw").use { it.setLength(size - 1) }
            }
            assertFalse(NemotronModel.isInstalled(root))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test fun exactModelIsAccepted() {
        val root = Files.createTempDirectory("calmtype-complete").toFile()
        try {
            val dir = File(root, NemotronModel.DIR_NAME)
            dir.mkdirs()
            NemotronModel.FILE_SIZES.forEach { (name, size) ->
                RandomAccessFile(File(dir, name), "rw").use { it.setLength(size) }
            }
            assertTrue(NemotronModel.isInstalled(root))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test fun missingFileIsRejected() {
        val root = Files.createTempDirectory("calmtype-missing").toFile()
        try {
            val dir = File(root, NemotronModel.DIR_NAME)
            dir.mkdirs()
            NemotronModel.FILE_SIZES.forEach { (name, size) ->
                if (name != "tokens.txt") {
                    RandomAccessFile(File(dir, name), "rw").use { it.setLength(size) }
                }
            }
            assertFalse(NemotronModel.isInstalled(root))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test fun pinnedPackageHasExpectedDownloadSize() {
        assertEquals(40, NemotronModel.REVISION.length)
        assertEquals(682_215_356L, NemotronModel.FILE_SIZES.values.sum())
    }

    @Test fun parakeetFoldersAreMarkedForMigration() {
        assertTrue(NemotronModel.LEGACY_DIR_NAMES.contains("sherpa-parakeet-ultra"))
        assertTrue(NemotronModel.LEGACY_DIR_NAMES.contains("sherpa-parakeet-v3"))
    }
}
