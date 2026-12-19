// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.whisper

import java.io.File

/** Pure file-layout knowledge about the local Parakeet model, kept Android-free for unit tests. */
object ParakeetModel {
    const val DIR_NAME = "sherpa-parakeet-ultra"

    val FILE_SIZES = linkedMapOf(
        "encoder.int8.onnx" to 652_282_345L,
        "decoder.int8.onnx" to 11_845_274L,
        "joiner.int8.onnx" to 6_355_277L,
        "tokens.txt" to 93_939L,
    )

    /** Model folders of earlier releases, deleted at startup to give the 640 MB back. */
    val LEGACY_DIR_NAMES = listOf("sherpa-parakeet-v3")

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
            "Missing or incomplete Parakeet model files: ${invalid.keys.joinToString()}"
        }
    }
}
