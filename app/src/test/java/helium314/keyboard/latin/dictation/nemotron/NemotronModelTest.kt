// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.dictation.nemotron

import java.io.File
import java.io.RandomAccessFile
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NemotronModelTest {
    @Test fun incompleteModelIsRejected() = withModel { root, dir ->
        NemotronModel.FILES.forEach { spec ->
            RandomAccessFile(File(dir, spec.name), "rw").use { it.setLength(spec.size - 1) }
        }
        assertFalse(NemotronModel.isInstalled(root))
    }

    @Test fun exactModelIsAccepted() = withModel { root, dir ->
        NemotronModel.FILES.forEach { spec ->
            RandomAccessFile(File(dir, spec.name), "rw").use { it.setLength(spec.size) }
        }
        assertTrue(NemotronModel.isInstalled(root))
    }

    @Test fun missingFileIsRejected() = withModel { root, dir ->
        NemotronModel.FILES.forEach { spec ->
            if (spec.name != "tokens.txt") {
                RandomAccessFile(File(dir, spec.name), "rw").use { it.setLength(spec.size) }
            }
        }
        assertFalse(NemotronModel.isInstalled(root))
    }

    @Test fun pinnedPackageHasExpectedSizeAndHashes() {
        assertEquals(40, NemotronModel.REVISION.length)
        assertEquals(682_215_356L, NemotronModel.TOTAL_BYTES)
        assertEquals(682_215_356L, NemotronModel.FILES.sumOf { it.size })
        NemotronModel.FILES.forEach { assertEquals(64, it.sha256.length) }
    }

    @Test fun hashValidationChecksContentNotOnlySize() = runBlocking {
        val root = Files.createTempDirectory("calmtype-hash").toFile()
        try {
            val file = File(root, "sample.bin")
            val spec = NemotronModel.FileSpec(
                "sample.bin",
                3L,
                "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            )
            file.writeText("abc")
            assertTrue(NemotronModel.hasExpectedHash(file, spec))
            file.writeText("abd")
            assertFalse(NemotronModel.hasExpectedHash(file, spec))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test fun parakeetFoldersAreMarkedForMigration() {
        assertTrue(NemotronModel.LEGACY_DIR_NAMES.contains("sherpa-parakeet-ultra"))
        assertTrue(NemotronModel.LEGACY_DIR_NAMES.contains("sherpa-parakeet-v3"))
    }

    private fun withModel(test: (File, File) -> Unit) {
        val root = Files.createTempDirectory("calmtype-model").toFile()
        try {
            val dir = File(root, NemotronModel.DIR_NAME)
            dir.mkdirs()
            test(root, dir)
        } finally {
            root.deleteRecursively()
        }
    }
}
