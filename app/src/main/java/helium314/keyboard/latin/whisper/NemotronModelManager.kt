// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.whisper

import android.content.Context
import android.util.Log
import androidx.core.content.edit
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.prefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

private const val TAG = "NemotronModelManager"
private val HF_BASE =
    "https://huggingface.co/csukuangfj2/sherpa-onnx-nemotron-3.5-asr-streaming-0.6b-560ms-int8-2026-06-11/resolve/${NemotronModel.REVISION}"
private const val MAX_REDIRECTS = 5
private const val MAX_DOWNLOAD_ATTEMPTS = 3

private data class NemotronFile(val name: String, val expectedSize: Long) {
    val url: String get() = "$HF_BASE/$name"
}

private val NEMOTRON_FILES = NemotronClient.MODEL_FILE_SIZES.map { (name, size) ->
    NemotronFile(name, size)
}
private val TOTAL_BYTES = NEMOTRON_FILES.sumOf { it.expectedSize }

class NemotronModelManager(private val context: Context) {
    private fun modelRoot(): File = context.getExternalFilesDir(null) ?: context.filesDir

    fun getModelDir(): File {
        val dir = File(modelRoot(), NemotronClient.MODEL_DIR_NAME)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun isInstalled(): Boolean = NemotronClient.isModelInstalled(modelRoot())

    fun totalDownloadSizeBytes(): Long = TOTAL_BYTES

    fun deleteModel(): Boolean = getModelDir().deleteRecursively()

    fun deleteObsoleteModels() {
        var foundLegacy = false
        for (name in NemotronClient.LEGACY_MODEL_DIR_NAMES) {
            val dir = File(modelRoot(), name)
            if (!dir.exists()) continue
            foundLegacy = true
            if (dir.deleteRecursively()) Log.i(TAG, "Removed obsolete model folder $name")
        }
        if (foundLegacy && !isInstalled()) {
            context.prefs().edit { putBoolean(Settings.PREF_MODEL_REDOWNLOAD, true) }
        }
    }

    suspend fun downloadModel(onProgress: (Float) -> Unit): Boolean =
        withContext(Dispatchers.IO) {
            val dir = getModelDir()
            var cumulative = 0L
            onProgress(0f)
            for (file in NEMOTRON_FILES) {
                val target = File(dir, file.name)
                if (target.isFile && target.length() == file.expectedSize) {
                    cumulative += target.length()
                    onProgress((cumulative.toFloat() / TOTAL_BYTES).coerceIn(0f, 0.99f))
                    continue
                }
                if (target.exists()) target.delete()
                val temp = File(dir, "${file.name}.tmp")
                val base = cumulative
                val ok = downloadFile(file, temp) { fileBytes ->
                    onProgress(((base + fileBytes).toFloat() / TOTAL_BYTES).coerceIn(0f, 0.99f))
                }
                if (!ok) return@withContext false
                if (target.exists()) target.delete()
                if (!temp.renameTo(target)) {
                    Log.e(TAG, "Rename failed: ${temp.name} -> ${target.name}")
                    return@withContext false
                }
                cumulative += target.length()
            }
            onProgress(1f)
            Log.d(TAG, "Nemotron installed in ${dir.absolutePath}")
            true
        }

    private fun downloadFile(file: NemotronFile, target: File, onBytes: (Long) -> Unit): Boolean {
        repeat(MAX_DOWNLOAD_ATTEMPTS) { attempt ->
            val offset = if (target.isFile) target.length() else 0L
            if (offset == file.expectedSize) return true
            if (offset > file.expectedSize) {
                target.delete()
                return@repeat
            }
            var connection: HttpURLConnection? = null
            try {
                val current = openConnectionFollowRedirects(file.url, offset)
                connection = current
                val code = current.responseCode
                if (offset > 0L && code == HttpURLConnection.HTTP_OK) {
                    target.delete()
                    return@repeat
                }
                if (code != HttpURLConnection.HTTP_OK && code != HttpURLConnection.HTTP_PARTIAL) {
                    Log.w(TAG, "HTTP $code for ${file.name}")
                    return@repeat
                }
                val append = offset > 0L && code == HttpURLConnection.HTTP_PARTIAL
                current.inputStream.use { input ->
                    FileOutputStream(target, append).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val count = input.read(buffer)
                            if (count == -1) break
                            output.write(buffer, 0, count)
                            onBytes(target.length())
                        }
                    }
                }
                if (target.length() == file.expectedSize) return true
                Log.w(TAG, "Incomplete ${file.name}: ${target.length()} / ${file.expectedSize} bytes")
            } catch (e: Exception) {
                Log.w(TAG, "Download attempt ${attempt + 1} failed for ${file.name}", e)
            } finally {
                connection?.disconnect()
            }
            if (attempt < MAX_DOWNLOAD_ATTEMPTS - 1) Thread.sleep(500L * (attempt + 1))
        }
        return target.isFile && target.length() == file.expectedSize
    }

    private fun openConnectionFollowRedirects(urlString: String, rangeStart: Long): HttpURLConnection {
        var currentUrl = urlString
        repeat(MAX_REDIRECTS) {
            require(currentUrl.startsWith("https://")) { "Only HTTPS model downloads are allowed" }
            val connection = URL(currentUrl).openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = 30_000
                connection.readTimeout = 60_000
                connection.instanceFollowRedirects = false
                connection.setRequestProperty("User-Agent", "CalmType/1.0")
                if (rangeStart > 0L) connection.setRequestProperty("Range", "bytes=$rangeStart-")
                connection.connect()
                val code = connection.responseCode
                if (code !in 300..399) return connection
                val location = connection.getHeaderField("Location")
                    ?: throw Exception("Redirect without Location header")
                connection.disconnect()
                currentUrl = URL(URL(currentUrl), location).toString()
            } catch (e: Exception) {
                connection.disconnect()
                throw e
            }
        }
        throw Exception("Too many redirects ($MAX_REDIRECTS)")
    }
}
