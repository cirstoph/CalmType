// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.dictation

object DictationLogTags {
    const val MANAGER = "CalmTypeDictation"
    const val TRANSCRIBER = "StreamingTranscriber"
    const val AUDIO = "AudioRecorder"
    const val ENGINE = "NemotronEngine"
    const val HOLDER = "NemotronEngineHolder"
    const val MODEL_MANAGER = "NemotronModelManager"

    val ALL = listOf(MANAGER, TRANSCRIBER, AUDIO, ENGINE, HOLDER, MODEL_MANAGER)
}
