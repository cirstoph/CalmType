// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.dictation

interface DictationModelProvider {
    fun peekEngine(): DictationEngine?
    fun loadEngine(): DictationEngine?
    fun isInstalled(): Boolean
    fun deleteObsoleteModels()
}
