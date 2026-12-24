// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.dictation

internal data class SegmentTranscript(val fullText: String, val delta: String)

internal class StreamingTranscriptState(
    private val language: String,
    private val postProcess: (String) -> String,
) {
    private var committed = ""

    fun reset() {
        committed = ""
    }

    fun partial(rawText: String): String =
        TranscriptPostProcessor.joinSegments(committed, postProcess(rawText), language)

    fun completeSegment(rawText: String): SegmentTranscript? {
        val next = postProcess(rawText)
        if (next.isBlank()) return null
        val previous = committed
        val fullText = TranscriptPostProcessor.joinSegments(previous, next, language)
        val delta = if (fullText.startsWith(previous)) {
            fullText.substring(previous.length)
        } else {
            next
        }
        committed = fullText
        return SegmentTranscript(fullText, delta)
    }
}
