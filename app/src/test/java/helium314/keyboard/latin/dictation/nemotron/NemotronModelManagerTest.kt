package helium314.keyboard.latin.dictation.nemotron

import android.content.Context
import java.io.File
import java.nio.file.Files
import org.mockito.Mockito
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NemotronModelManagerTest {
    @Test fun lookupAndDeleteDoNotCreateMissingDirectory() {
        val root = Files.createTempDirectory("calmtype-model-manager").toFile()
        try {
            val manager = manager(root)
            val dir = File(root, NemotronModel.DIR_NAME)

            assertEquals(dir, manager.getModelDir())
            assertFalse(dir.exists())
            assertTrue(manager.deleteModel())
            assertFalse(dir.exists())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test fun deleteRemovesExistingDirectory() {
        val root = Files.createTempDirectory("calmtype-model-manager").toFile()
        try {
            val manager = manager(root)
            val dir = File(root, NemotronModel.DIR_NAME)
            assertTrue(dir.mkdirs())
            File(dir, "model.bin").writeText("model")

            assertTrue(manager.deleteModel())
            assertFalse(dir.exists())
        } finally {
            root.deleteRecursively()
        }
    }

    private fun manager(root: File): NemotronModelManager {
        val context = Mockito.mock(Context::class.java)
        Mockito.`when`(context.getExternalFilesDir(null)).thenReturn(root)
        return NemotronModelManager(context)
    }
}
