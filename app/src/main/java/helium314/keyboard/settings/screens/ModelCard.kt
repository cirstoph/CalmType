// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import helium314.keyboard.latin.R
import helium314.keyboard.latin.dictation.nemotron.NemotronDownloadManager
import helium314.keyboard.latin.dictation.nemotron.NemotronDownloadManager.State

/** Progress, error and buttons of the local model download, shared by every screen that offers it. */
@Composable
fun ModelDownloadControls(showDelete: Boolean, trailingAction: (@Composable () -> Unit)? = null) {
    val context = LocalContext.current
    val state = NemotronDownloadManager.state
    val sizeMB = NemotronDownloadManager.sizeMB(context).toInt()

    if (state is State.Downloading) {
        Spacer(Modifier.height(8.dp))
        LinearProgressIndicator(progress = { state.progress }, modifier = Modifier.fillMaxWidth())
        Text(
            text = "${(state.progress * 100).toInt()}%",
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.fillMaxWidth(),
            textAlign = androidx.compose.ui.text.style.TextAlign.End,
        )
    }
    if (state is State.Cancelling || state is State.Deleting) {
        Spacer(Modifier.height(8.dp))
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        Text(
            text = stringResource(
                if (state is State.Cancelling) R.string.dictation_model_cancelling
                else R.string.dictation_model_deleting
            ),
            style = MaterialTheme.typography.bodySmall,
        )
    }
    if (state is State.Failed || state is State.DeleteBlocked || state is State.DeleteFailed) {
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(
                when (state) {
                    State.Failed -> R.string.dictation_download_failed
                    State.DeleteBlocked -> R.string.dictation_delete_active
                    else -> R.string.dictation_delete_failed
                }
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
    }
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (state is State.Missing || state is State.Failed) {
            OutlinedButton(onClick = { NemotronDownloadManager.download(context) }) {
                Text(stringResource(R.string.dictation_model_download_size, sizeMB))
            }
        }
        if (state is State.Downloading) {
            TextButton(onClick = { NemotronDownloadManager.cancel(context) }) {
                Text(stringResource(R.string.dictation_model_download_cancel))
            }
        }
        if (showDelete && (state is State.Installed || state is State.Failed ||
                state is State.DeleteBlocked || state is State.DeleteFailed)
        ) {
            TextButton(onClick = { NemotronDownloadManager.delete(context) }) {
                Text(stringResource(R.string.dictation_delete), color = MaterialTheme.colorScheme.error)
            }
        }
        trailingAction?.invoke()
    }
}

/**
 * Banner at the top of the settings when offline dictation has no model: either never downloaded,
 * or removed by an update that switched models (then it says so, see NemotronModelManager).
 */
@Composable
fun ModelCard() {
    val context = LocalContext.current
    LaunchedEffect(Unit) { NemotronDownloadManager.refresh(context) }
    val state = NemotronDownloadManager.state
    if (state is State.Installed) return
    val redownload = NemotronDownloadManager.redownloadNeeded
    val sizeMB = NemotronDownloadManager.sizeMB(context).toInt()

    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                text = stringResource(
                    if (redownload) R.string.dictation_model_card_redownload_title
                    else R.string.dictation_model_card_missing_title
                ),
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(
                    if (redownload) R.string.dictation_model_card_redownload_summary
                    else R.string.dictation_model_card_missing_summary,
                    sizeMB,
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
            ModelDownloadControls(showDelete = false)
        }
    }
}
