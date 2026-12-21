// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.dictation

interface DictationStream {
    fun release()
}

data class DictationStreamUpdate(val text: String, val isEndpoint: Boolean)

interface DictationEngine {
    fun createStream(language: String): DictationStream
    fun acceptWaveform(stream: DictationStream, samples: FloatArray): DictationStreamUpdate
    fun finish(stream: DictationStream): String
    fun reset(stream: DictationStream)
    fun releaseStream(stream: DictationStream)
}
