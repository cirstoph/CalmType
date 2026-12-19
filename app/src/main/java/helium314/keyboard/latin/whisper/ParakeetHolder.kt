// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.whisper

import android.content.Context
import android.util.Log

private const val TAG = "ParakeetHolder"

object ParakeetHolder {
    @Volatile private var client: SherpaClient? = null

    fun peek(): SherpaClient? = client

    @Synchronized
    fun get(context: Context): SherpaClient? {
        client?.let { return it }
        val manager = SherpaModelManager(context.applicationContext)
        if (!manager.isInstalled()) return null
        return try {
            SherpaClient(manager.getModelDir()).also { client = it }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load Parakeet", e)
            null
        }
    }

    @Synchronized
    fun release() {
        client?.release()
        client = null
    }
}
