// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.dictation

class DictationTextAccumulator {
    private var committed = ""
    private var emitted = ""

    fun reset() {
        committed = ""
        emitted = ""
    }

    fun partial(fullText: String): String = fullText.tailAfter(committed).orEmpty()

    fun segment(fullText: String): String = segment(fullText, "")

    fun segment(fullText: String, newSegmentDelta: String): String {
        val delta = fullText.tailAfter(emitted) ?: newSegmentDelta
        committed = fullText
        emitted = fullText
        return delta
    }

    private fun String.tailAfter(prefix: String): String? = when {
        prefix.isEmpty() -> this
        startsWith(prefix) -> substring(prefix.length)
        else -> null
    }
}
