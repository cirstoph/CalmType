// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.dictation.nemotron

import android.content.Context
import android.util.Log
import helium314.keyboard.latin.dictation.DictationLogTags

private const val TAG = DictationLogTags.HOLDER

object NemotronEngineHolder {
    @Volatile private var engine: NemotronEngine? = null

    fun peek(): NemotronEngine? = engine

    @Synchronized
    fun get(context: Context): NemotronEngine? {
        engine?.let { return it }
        val manager = NemotronModelManager(context.applicationContext)
        if (!manager.isInstalled()) return null
        return try {
            NemotronEngine(manager.getModelDir()).also { engine = it }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load Nemotron", e)
            null
        }
    }

    @Synchronized
    fun release() {
        try {
            engine?.release()
        } finally {
            engine = null
        }
    }
}
