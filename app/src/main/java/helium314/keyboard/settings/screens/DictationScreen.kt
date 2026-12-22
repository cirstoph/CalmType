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
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import helium314.keyboard.latin.R
import helium314.keyboard.latin.dictation.DictationLanguageSupport
import helium314.keyboard.latin.dictation.DictationLanguages
import helium314.keyboard.latin.dictation.DictationPrefs
import helium314.keyboard.latin.dictation.nemotron.NemotronDownloadManager
import helium314.keyboard.latin.dictation.nemotron.NemotronModel
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.BackButton
import helium314.keyboard.latin.utils.SubtypeSettings
import helium314.keyboard.latin.utils.locale
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.settings.Setting
import helium314.keyboard.settings.preferences.ListPreference

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DictationSettingsScreen(onClickBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.dictation_settings_title)) },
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LanguageSelector() {
    val context = LocalContext.current
    val prefs = DictationPrefs(context)
    val keyboardLocale = remember { SubtypeSettings.getSelectedSubtype(context.prefs()).locale() }
    val items = DictationLanguages.options
    var selected by remember { mutableStateOf(prefs.language) }
    var expanded by remember { mutableStateOf(false) }
    val selectedOption = items.firstOrNull { it.value == selected } ?: items.first()
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(
            text = stringResource(R.string.dictation_language_title),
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
        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { expanded = it },
            modifier = Modifier.fillMaxWidth(),
        ) {
            OutlinedTextField(
                value = DictationLanguages.label(context, selectedOption, keyboardLocale),
                onValueChange = {},
                readOnly = true,
                singleLine = true,
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
            )
            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
            ) {
                items.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(DictationLanguages.label(context, option, keyboardLocale)) },
                        enabled = option.support != DictationLanguageSupport.ADAPTATION_READY,
                        onClick = {
                            selected = option.value
                            prefs.language = option.value
                            expanded = false
                        },
                    )
                }
            }
        }
    }
}

fun createDictationSettings(context: Context) = listOf(
    Setting(context, Settings.PREF_DICTATION_LANGUAGE, R.string.dictation_language_title) {
        val keyboardLocale = SubtypeSettings.getSelectedSubtype(context.prefs()).locale()
        val items = DictationLanguages.options
            .filter { it.support != DictationLanguageSupport.ADAPTATION_READY }
            .map { DictationLanguages.label(context, it, keyboardLocale) to it.value }
        ListPreference(it, items, Defaults.PREF_DICTATION_LANGUAGE)
    },
)

@Composable
private fun NemotronModelCard() {
    val context = LocalContext.current
    LaunchedEffect(Unit) { NemotronDownloadManager.refresh(context) }
    val isInstalled = NemotronDownloadManager.state is NemotronDownloadManager.State.Installed
    val sizeMB = NemotronDownloadManager.sizeMB(context)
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
                    Text(text = NemotronModel.DISPLAY_NAME, style = MaterialTheme.typography.titleMedium)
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
                        text = stringResource(R.string.dictation_installed),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            ModelDownloadControls(showDelete = true)
        }
    }
}
