// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.dictation.nemotron

import android.content.Context
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import helium314.keyboard.latin.dictation.DictationEngineUse
import helium314.keyboard.latin.dictation.DictationLogTags
import helium314.keyboard.latin.dictation.DictationPrefs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = DictationLogTags.MODEL_MANAGER

internal class DownloadProgressTracker {
    private var lastPercent = -1

    fun shouldPublish(progress: Float): Boolean {
        val percent = (progress.coerceIn(0f, 1f) * 100).toInt()
        if (percent == lastPercent) return false
        lastPercent = percent
        return true
    }
}

object NemotronDownloadManager {
    sealed interface State {
        data object Missing : State
        data class Downloading(val progress: Float) : State
        data object Cancelling : State
        data object Failed : State
        data object Installed : State
        data object Deleting : State
        data object DeleteBlocked : State
        data object DeleteFailed : State
    }

    var state: State by mutableStateOf(State.Missing)
        private set

    var redownloadNeeded: Boolean by mutableStateOf(false)
        private set

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var operation = 0L
    private var downloadJob: Job? = null

    fun sizeMB(context: Context): Long = NemotronModelManager(context).totalDownloadSizeBytes() / 1_000_000

    fun refresh(context: Context) {
        val app = context.applicationContext
        if (state !is State.Downloading && state !is State.Cancelling && state !is State.Deleting) {
            state = if (NemotronModelManager(app).isInstalled()) State.Installed else State.Missing
        }
        redownloadNeeded = DictationPrefs(app).modelRedownloadNeeded
    }

    fun download(context: Context) {
        if (state is State.Downloading || state is State.Cancelling || state is State.Deleting) return
        val app = context.applicationContext
        val current = ++operation
        val progressTracker = DownloadProgressTracker()
        state = State.Downloading(0f)
        downloadJob = scope.launch {
            val ok = try {
                NemotronModelManager(app).downloadModel { progress ->
                    if (progressTracker.shouldPublish(progress)) {
                        scope.launch {
                            if (current == operation && state is State.Downloading) {
                                state = State.Downloading(progress)
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Model download failed", e)
                false
            }
            if (current != operation) return@launch
            state = if (ok) State.Installed else State.Failed
            if (ok) {
                DictationPrefs(app).modelRedownloadNeeded = false
                redownloadNeeded = false
            }
            downloadJob = null
        }
    }

    fun cancel(context: Context) {
        if (state !is State.Downloading) return
        val app = context.applicationContext
        val current = ++operation
        val pending = downloadJob
        downloadJob = null
        pending?.cancel()
        state = State.Cancelling
        scope.launch {
            pending?.cancelAndJoin()
            if (current != operation) return@launch
            state = State.Missing
            refresh(app)
        }
    }

    fun delete(context: Context) {
        if (state is State.Deleting || state is State.Cancelling) return
        val app = context.applicationContext
        val current = ++operation
        val pending = downloadJob
        downloadJob = null
        pending?.cancel()
        state = State.Deleting
        scope.launch {
            pending?.cancelAndJoin()
            val deleted = withContext(Dispatchers.IO) {
                try {
                    DictationEngineUse.runIfIdle {
                        NemotronEngineHolder.release()
                        NemotronModelManager(app).deleteModel()
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Model deletion failed", e)
                    false
                }
            }
            if (current != operation) return@launch
            state = when (deleted) {
                null -> State.DeleteBlocked
                true -> State.Missing
                false -> State.DeleteFailed
            }
        }
    }
}
