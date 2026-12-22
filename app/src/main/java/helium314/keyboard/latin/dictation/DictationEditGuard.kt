// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.dictation

class DictationEditGuard {
    private var lastPartial = ""
    private var userEdit = false

    fun reset() {
        lastPartial = ""
        userEdit = false
    }

    fun onPartial(text: String) {
        lastPartial = text
    }

    fun hasPartial(): Boolean = lastPartial.isNotEmpty()

    fun onUserEdit() {
        userEdit = true
    }

    fun isUserEdit(currentComposing: String): Boolean {
        if (userEdit) return true
        if (currentComposing == lastPartial) return false
        if (lastPartial.isNotEmpty() && currentComposing.isEmpty()) return false
        return true
    }

    fun checkAndLatchUserEdit(currentComposing: String): Boolean {
        val result = isUserEdit(currentComposing)
        if (result) userEdit = true
        return result
    }

    fun shouldClearProvisionalText(currentComposing: String): Boolean =
        !isUserEdit(currentComposing) && lastPartial.isNotEmpty()
}
