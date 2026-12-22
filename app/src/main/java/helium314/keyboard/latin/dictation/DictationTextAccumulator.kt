// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.dictation

class DictationTextAccumulator {
    private var committed = ""
    private var emitted = ""
    private var lastPartial = ""

    fun reset() {
        committed = ""
        emitted = ""
        lastPartial = ""
    }

    fun partial(fullText: String): String {
        val tail = fullText.tailAfter(committed) ?: return lastPartial
        lastPartial = tail
        return tail
    }

    fun segment(fullText: String, newSegmentDelta: String): String {
        val delta = fullText.tailAfter(emitted) ?: newSegmentDelta
        committed = fullText
        emitted = fullText
        lastPartial = ""
        return delta
    }

    private fun String.tailAfter(prefix: String): String? = when {
        prefix.isEmpty() -> this
        startsWith(prefix) -> substring(prefix.length)
        else -> null
    }
}
