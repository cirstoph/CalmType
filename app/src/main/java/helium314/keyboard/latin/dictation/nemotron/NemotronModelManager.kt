// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.dictation.nemotron

import android.content.Context
import android.util.Log
import helium314.keyboard.latin.dictation.DictationLogTags
import helium314.keyboard.latin.dictation.DictationPrefs
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

private const val TAG = DictationLogTags.MODEL_MANAGER
private val HF_BASE =
    "https://huggingface.co/csukuangfj2/sherpa-onnx-nemotron-3.5-asr-streaming-0.6b-560ms-int8-2026-06-11/resolve/${NemotronModel.REVISION}"
private const val MAX_REDIRECTS = 5
private const val MAX_DOWNLOAD_ATTEMPTS = 3

class NemotronModelManager(private val context: Context) {
    private fun modelRoot(): File = context.getExternalFilesDir(null) ?: context.filesDir

    fun getModelDir(): File = File(modelRoot(), NemotronModel.DIR_NAME)

    fun isInstalled(): Boolean = NemotronModel.isInstalled(modelRoot())

    fun totalDownloadSizeBytes(): Long = NemotronModel.TOTAL_BYTES

    fun deleteModel(): Boolean {
        val dir = getModelDir()
        return !dir.exists() || dir.deleteRecursively()
    }

    fun deleteObsoleteModels() {
        var foundLegacy = false
        for (name in NemotronModel.LEGACY_DIR_NAMES) {
            val dir = File(modelRoot(), name)
            if (!dir.exists()) continue
            foundLegacy = true
            if (dir.deleteRecursively()) Log.i(TAG, "Removed obsolete model folder $name")
        }
        if (foundLegacy && !isInstalled()) {
            DictationPrefs(context).modelRedownloadNeeded = true
        }
    }

    suspend fun downloadModel(onProgress: (Float) -> Unit): Boolean =
        withContext(Dispatchers.IO) {
            val dir = getModelDir()
            if (!dir.exists()) dir.mkdirs()
            val validFiles = mutableSetOf<String>()
            var cumulative = 0L
            var requiredBytes = 0L
            for (spec in NemotronModel.FILES) {
                ensureActive()
                val target = File(dir, spec.name)
                if (target.isFile && NemotronModel.hasExpectedHash(target, spec)) {
                    validFiles += spec.name
                    cumulative += spec.size
                } else {
                    if (target.exists()) target.delete()
                    val temp = File(dir, "${spec.name}.tmp")
                    if (temp.isFile && temp.length() > spec.size) temp.delete()
                    val resumable = if (temp.isFile) temp.length() else 0L
                    requiredBytes += spec.size - resumable
                }
            }
            if (requiredBytes > dir.usableSpace) {
                Log.w(TAG, "Insufficient storage: $requiredBytes bytes required")
                return@withContext false
            }

            onProgress((cumulative.toFloat() / NemotronModel.TOTAL_BYTES).coerceIn(0f, 0.99f))
            for (spec in NemotronModel.FILES) {
                ensureActive()
                if (spec.name in validFiles) {
                    onProgress((cumulative.toFloat() / NemotronModel.TOTAL_BYTES).coerceIn(0f, 0.99f))
                    continue
                }
                val target = File(dir, spec.name)
                val temp = File(dir, "${spec.name}.tmp")
                val base = cumulative
                val ok = downloadFile(spec, temp) { fileBytes ->
                    onProgress(
                        ((base + fileBytes).toFloat() / NemotronModel.TOTAL_BYTES).coerceIn(0f, 0.99f)
                    )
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

    private suspend fun downloadFile(
        spec: NemotronModel.FileSpec,
        target: File,
        onBytes: (Long) -> Unit,
    ): Boolean {
        repeat(MAX_DOWNLOAD_ATTEMPTS) { attempt ->
            currentCoroutineContext().ensureActive()
            var offset = if (target.isFile) target.length() else 0L
            if (offset == spec.size) {
                if (NemotronModel.hasExpectedHash(target, spec)) return true
                target.delete()
                offset = 0L
            }
            if (offset > spec.size) {
                target.delete()
                offset = 0L
            }
            var connection: HttpURLConnection? = null
            try {
                val current = openConnectionFollowRedirects(urlFor(spec), offset)
                connection = current
                val code = current.responseCode
                if (offset > 0L && code == HttpURLConnection.HTTP_OK) {
                    target.delete()
                    return@repeat
                }
                if (code != HttpURLConnection.HTTP_OK && code != HttpURLConnection.HTTP_PARTIAL) {
                    Log.w(TAG, "HTTP $code for ${spec.name}")
                    return@repeat
                }
                val append = offset > 0L && code == HttpURLConnection.HTTP_PARTIAL
                current.inputStream.use { input ->
                    FileOutputStream(target, append).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val count = input.read(buffer)
                            if (count == -1) break
                            output.write(buffer, 0, count)
                            onBytes(target.length())
                        }
                    }
                }
                if (target.length() == spec.size) {
                    if (NemotronModel.hasExpectedHash(target, spec)) return true
                    Log.w(TAG, "Checksum mismatch for ${spec.name}")
                    target.delete()
                } else {
                    Log.w(TAG, "Incomplete ${spec.name}: ${target.length()} / ${spec.size} bytes")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Download attempt ${attempt + 1} failed for ${spec.name}", e)
            } finally {
                connection?.disconnect()
            }
            if (attempt < MAX_DOWNLOAD_ATTEMPTS - 1) delay(500L * (attempt + 1))
        }
        return target.isFile && NemotronModel.hasExpectedHash(target, spec)
    }

    private fun urlFor(spec: NemotronModel.FileSpec): String = "$HF_BASE/${spec.name}"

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
                    ?: throw Exception("Redirect without Location")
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
