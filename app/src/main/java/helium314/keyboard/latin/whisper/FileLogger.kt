// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.whisper

import android.content.Context
import java.io.File
import java.io.FileWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object FileLogger {
    private const val MAX_LOG_BYTES = 256 * 1024
    private var writer: FileWriter? = null
    private var logFile: File? = null
    private val dateFormat = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)
    private var startTime = 0L

    @Synchronized
    fun init(context: Context) {
        try {
            close()
            val directory = context.getExternalFilesDir(null) ?: context.filesDir
            val file = File(directory, "whisper_debug.log")
            logFile = file
            rotateIfNeeded()
            writer = FileWriter(file, true)
            startTime = System.currentTimeMillis()
            log("FileLogger", "=== Keyboard started ===")
        } catch (e: Exception) {
            android.util.Log.e("FileLogger", "Failed to init file logger", e)
        }
    }

    @Synchronized
    fun log(tag: String, msg: String) {
        try {
            val file = logFile ?: return
            rotateIfNeeded()
            if (writer == null) writer = FileWriter(file, true)
            val elapsed = System.currentTimeMillis() - startTime
            val time = dateFormat.format(Date())
            val line = "$time [+${elapsed}ms] $tag: $msg\n"
            writer?.write(line)
            writer?.flush()
        } catch (_: Exception) {
        }
    }

    private fun rotateIfNeeded() {
        val file = logFile ?: return
        if (file.length() <= MAX_LOG_BYTES) return
        try {
            writer?.close()
        } catch (_: Exception) {
        }
        writer = null
        val previous = File(file.parentFile, "whisper_debug.previous.log")
        if (previous.exists()) previous.delete()
        if (!file.renameTo(previous)) file.delete()
    }

    @Synchronized
    fun close() {
        try {
            writer?.close()
        } catch (_: Exception) {
        } finally {
            writer = null
            logFile = null
        }
    }
}
