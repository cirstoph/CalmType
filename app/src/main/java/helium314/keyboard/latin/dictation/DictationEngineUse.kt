// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.dictation

object DictationEngineUse {
    private val monitor = Object()
    private var users = 0
    private var deletionInProgress = false

    fun acquire(): Boolean = synchronized(monitor) {
        if (deletionInProgress) {
            false
        } else {
            users++
            true
        }
    }

    fun release() {
        synchronized(monitor) {
            check(users > 0) { "No dictation engine use to release" }
            users--
        }
    }

    fun <T> runIfIdle(block: () -> T): T? {
        synchronized(monitor) {
            if (users > 0 || deletionInProgress) return null
            deletionInProgress = true
        }
        return try {
            block()
        } finally {
            synchronized(monitor) { deletionInProgress = false }
        }
    }
}
