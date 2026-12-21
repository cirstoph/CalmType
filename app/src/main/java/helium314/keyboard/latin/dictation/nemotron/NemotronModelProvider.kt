// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.dictation.nemotron

import android.content.Context
import helium314.keyboard.latin.dictation.DictationEngine
import helium314.keyboard.latin.dictation.DictationModelProvider

class NemotronModelProvider(context: Context) : DictationModelProvider {
    private val appContext = context.applicationContext
    private val modelManager = NemotronModelManager(appContext)

    override fun peekEngine(): DictationEngine? = NemotronEngineHolder.peek()

    override fun loadEngine(): DictationEngine? = NemotronEngineHolder.get(appContext)

    override fun isInstalled(): Boolean = modelManager.isInstalled()

    override fun deleteObsoleteModels() = modelManager.deleteObsoleteModels()
}
