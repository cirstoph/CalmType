// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.whisper

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.prefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

object ModelDownloadManager {
    sealed interface State {
        data object Missing : State
        data class Downloading(val progress: Float) : State
        data object Failed : State
        data object Installed : State
    }

    var state: State by mutableStateOf(State.Missing)
        private set

    var redownloadNeeded: Boolean by mutableStateOf(false)
        private set

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    fun sizeMB(context: Context): Long = NemotronModelManager(context).totalDownloadSizeBytes() / 1_000_000

    fun refresh(context: Context) {
        val app = context.applicationContext
        if (state !is State.Downloading) {
            state = if (NemotronModelManager(app).isInstalled()) State.Installed else State.Missing
        }
        redownloadNeeded = DictationPrefs(app).modelRedownloadNeeded
    }

    fun download(context: Context) {
        if (state is State.Downloading) return
        val app = context.applicationContext
        state = State.Downloading(0f)
        scope.launch {
            val ok = NemotronModelManager(app).downloadModel { progress -> state = State.Downloading(progress) }
            state = if (ok) State.Installed else State.Failed
            if (ok) {
                app.prefs().edit { putBoolean(Settings.PREF_MODEL_REDOWNLOAD, false) }
                redownloadNeeded = false
            }
        }
    }

    fun delete(context: Context) {
        val app = context.applicationContext
        NemotronHolder.release()
        NemotronModelManager(app).deleteModel()
        state = State.Missing
    }
}
