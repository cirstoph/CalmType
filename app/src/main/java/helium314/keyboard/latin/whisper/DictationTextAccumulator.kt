// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.whisper

class DictationTextAccumulator {
    private var committed = ""
    private var emitted = ""

    fun reset() {
        committed = ""
        emitted = ""
    }

    fun partial(fullText: String): String = fullText.tailAfter(committed)

    fun segment(fullText: String): String {
        val delta = fullText.tailAfter(emitted)
        committed = fullText
        emitted = fullText
        return delta
    }

    private fun String.tailAfter(prefix: String): String = when {
        prefix.isEmpty() -> this
        startsWith(prefix) -> substring(prefix.length)
        else -> ""
    }
}
