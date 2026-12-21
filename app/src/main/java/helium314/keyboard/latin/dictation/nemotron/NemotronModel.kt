// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.dictation.nemotron

import java.io.File

object NemotronModel {
    const val DISPLAY_NAME = "Nemotron 3.5 Streaming"
    const val DIR_NAME = "sherpa-onnx-nemotron-3.5-asr-streaming-0.6b-560ms-int8-2026-06-11-ab43d895"
    const val REVISION = "ab43d895f5985b1bbab8b6eac8607fcdc05343f3"

    val FILE_SIZES = linkedMapOf(
        "encoder.int8.onnx" to 657_601_403L,
        "decoder.int8.onnx" to 14_978_075L,
        "joiner.int8.onnx" to 9_504_438L,
        "tokens.txt" to 131_440L,
    )

    val LEGACY_DIR_NAMES = listOf("sherpa-parakeet-ultra", "sherpa-parakeet-v3")

    fun isInstalled(parentDir: File): Boolean {
        val dir = File(parentDir, DIR_NAME)
        return dir.isDirectory && FILE_SIZES.all { (name, size) ->
            val file = File(dir, name)
            file.isFile && file.length() == size
        }
    }

    fun requireComplete(dir: File) {
        val invalid = FILE_SIZES.filter { (name, size) ->
            val file = File(dir, name)
            !file.isFile || file.length() != size
        }
        require(invalid.isEmpty()) {
            "Missing or incomplete Nemotron model files: ${invalid.keys.joinToString()}"
        }
    }
}
