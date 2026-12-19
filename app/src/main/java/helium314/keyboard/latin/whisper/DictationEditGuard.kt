// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.whisper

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

    fun isUserEdit(currentComposing: String): Boolean {
        if (userEdit) return true
        if (currentComposing == lastPartial) return false
        userEdit = true
        return true
    }

    fun shouldClearProvisionalText(currentComposing: String): Boolean =
        !isUserEdit(currentComposing) && lastPartial.isNotEmpty()
}
