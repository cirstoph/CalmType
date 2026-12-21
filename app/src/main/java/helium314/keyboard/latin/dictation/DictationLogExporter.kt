// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.dictation

internal object DictationLogExporter {
    fun command(): Array<String> = arrayOf(
        "logcat",
        "-d",
        "-b",
        "all",
        *DictationLogTags.ALL.map { "$it:W" }.toTypedArray(),
        "*:S",
    )

    fun export(): String = Runtime.getRuntime().exec(command()).inputStream.use {
        it.reader().readText()
    }
}
