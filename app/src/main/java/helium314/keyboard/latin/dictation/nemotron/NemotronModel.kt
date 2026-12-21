// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.dictation.nemotron

import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

object NemotronModel {
    const val DISPLAY_NAME = "Nemotron 3.5 Streaming"
    const val DIR_NAME = "sherpa-onnx-nemotron-3.5-asr-streaming-0.6b-560ms-int8-2026-06-11-ab43d895"
    const val REVISION = "ab43d895f5985b1bbab8b6eac8607fcdc05343f3"

    data class FileSpec(val name: String, val size: Long, val sha256: String)

    val FILES = listOf(
        FileSpec(
            "encoder.int8.onnx",
            657_601_403L,
            "012e9321373af99021415e0b0eb3ec827b4be3153be6f30d9b448fe65e896e68",
        ),
        FileSpec(
            "decoder.int8.onnx",
            14_978_075L,
            "19f9c98fc6d0a2c33a65a43b36fdb2e914c26c0aa9764be3aebc502a1e982fb0",
        ),
        FileSpec(
            "joiner.int8.onnx",
            9_504_438L,
            "4101c7c679a0bc30483794b27a059e34e79232aa2068d78d51231a22c8b0d7ce",
        ),
        FileSpec(
            "tokens.txt",
            131_440L,
            "729cc103155bafa785f9cd45746cd41cabe97eab7182fc04d594129587958f8a",
        ),
    )

    val TOTAL_BYTES = FILES.sumOf { it.size }
    val LEGACY_DIR_NAMES = listOf("sherpa-parakeet-ultra", "sherpa-parakeet-v3")

    fun isInstalled(parentDir: File): Boolean {
        val dir = File(parentDir, DIR_NAME)
        return dir.isDirectory && FILES.all { spec ->
            val file = File(dir, spec.name)
            file.isFile && file.length() == spec.size
        }
    }

    fun requireComplete(dir: File) {
        val invalid = FILES.filter { spec ->
            val file = File(dir, spec.name)
            !file.isFile || file.length() != spec.size
        }
        require(invalid.isEmpty()) {
            "Missing or incomplete Nemotron model files: ${invalid.joinToString { it.name }}"
        }
    }

    suspend fun hasExpectedHash(file: File, spec: FileSpec): Boolean {
        if (!file.isFile || file.length() != spec.size) return false
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                currentCoroutineContext().ensureActive()
                val count = input.read(buffer)
                if (count < 0) break
                if (count > 0) digest.update(buffer, 0, count)
            }
        }
        return digest.digest().toHex() == spec.sha256
    }

    private fun ByteArray.toHex(): String {
        val digits = "0123456789abcdef"
        val result = CharArray(size * 2)
        forEachIndexed { index, byte ->
            val value = byte.toInt() and 0xff
            result[index * 2] = digits[value ushr 4]
            result[index * 2 + 1] = digits[value and 0x0f]
        }
        return String(result)
    }
}
