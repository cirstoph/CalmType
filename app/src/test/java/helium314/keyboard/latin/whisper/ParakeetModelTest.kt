// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.whisper

import java.io.File
import java.io.RandomAccessFile
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ParakeetModelTest {
    @Test fun incompleteModelIsRejected() {
        val root = Files.createTempDirectory("calmtype-incomplete").toFile()
        try {
            val dir = File(root, ParakeetModel.DIR_NAME)
            dir.mkdirs()
            ParakeetModel.FILE_SIZES.forEach { (name, size) ->
                RandomAccessFile(File(dir, name), "rw").use { it.setLength(size - 1) }
            }
            assertFalse(ParakeetModel.isInstalled(root))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test fun exactModelIsAccepted() {
        val root = Files.createTempDirectory("calmtype-complete").toFile()
        try {
            val dir = File(root, ParakeetModel.DIR_NAME)
            dir.mkdirs()
            ParakeetModel.FILE_SIZES.forEach { (name, size) ->
                RandomAccessFile(File(dir, name), "rw").use { it.setLength(size) }
            }
            assertTrue(ParakeetModel.isInstalled(root))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test fun missingFileIsRejected() {
        val root = Files.createTempDirectory("calmtype-missing").toFile()
        try {
            val dir = File(root, ParakeetModel.DIR_NAME)
            dir.mkdirs()
            ParakeetModel.FILE_SIZES.forEach { (name, size) ->
                if (name != "tokens.txt") {
                    RandomAccessFile(File(dir, name), "rw").use { it.setLength(size) }
                }
            }
            assertFalse(ParakeetModel.isInstalled(root))
        } finally {
            root.deleteRecursively()
        }
    }
}
