// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.whisper

import android.content.Context
import android.util.Log

private const val TAG = "NemotronHolder"

object NemotronHolder {
    @Volatile private var client: NemotronClient? = null

    fun peek(): NemotronClient? = client

    @Synchronized
    fun get(context: Context): NemotronClient? {
        client?.let { return it }
        val manager = NemotronModelManager(context.applicationContext)
        if (!manager.isInstalled()) return null
        return try {
            NemotronClient(manager.getModelDir()).also { client = it }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load Nemotron", e)
            null
        }
    }

    @Synchronized
    fun release() {
        try {
            client?.release()
        } finally {
            client = null
        }
    }
}
