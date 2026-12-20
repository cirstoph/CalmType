// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.BackButton
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.latin.whisper.ModelDownloadManager
import helium314.keyboard.settings.Setting
import helium314.keyboard.settings.preferences.ListPreference

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WhisperSettingsScreen(onClickBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.whisper_settings_title)) },
                navigationIcon = { BackButton(onClickBack) }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
        ) {
            NemotronModelCard()
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            LanguageSelector()
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            MicButtonModeSelector()
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            TextCleanupSection()
        }
    }
}

@Composable
private fun LanguageSelector() {
    val prefs = LocalContext.current.prefs()
    val items = listOf("auto", "de", "en", "fr", "nl")
    val labels = listOf("Auto", "DE", "EN", "FR", "NL")
    var selected by remember {
        mutableStateOf(prefs.getString(Settings.PREF_WHISPER_LANGUAGE, Defaults.PREF_WHISPER_LANGUAGE)!!)
    }
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(
            text = stringResource(R.string.whisper_language_title),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.dictation_language_summary),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            items.forEachIndexed { index, value ->
                SegmentedButton(
                    selected = selected == value,
                    onClick = {
                        selected = value
                        prefs.edit { putString(Settings.PREF_WHISPER_LANGUAGE, value) }
                    },
                    shape = SegmentedButtonDefaults.itemShape(index, items.size)
                ) {
                    Text(labels[index], style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

fun createWhisperSettings(context: Context) = listOf(
    Setting(context, Settings.PREF_WHISPER_LANGUAGE, R.string.whisper_language_title) {
        val items = listOf(
            "Auto-detect" to "auto",
            "Deutsch" to "de",
            "English" to "en",
            "Français" to "fr",
            "Nederlands" to "nl",
        )
        ListPreference(it, items, Defaults.PREF_WHISPER_LANGUAGE)
    },
)

@Composable
private fun NemotronModelCard() {
    val context = LocalContext.current
    LaunchedEffect(Unit) { ModelDownloadManager.refresh(context) }
    val isInstalled = ModelDownloadManager.state is ModelDownloadManager.State.Installed
    val sizeMB = ModelDownloadManager.sizeMB(context)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isInstalled) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            }
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "Nemotron 3.5 Streaming", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = stringResource(R.string.dictation_model_description),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "$sizeMB MB",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (isInstalled) {
                    Text(
                        text = stringResource(R.string.whisper_active),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            ModelDownloadControls(showDelete = true)
        }
    }
}
