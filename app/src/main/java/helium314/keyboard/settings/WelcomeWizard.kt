// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings

import android.Manifest
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.LocaleUtils.constructLocale
import helium314.keyboard.latin.common.LocaleUtils.localizedDisplayName
import helium314.keyboard.latin.dictation.nemotron.NemotronDownloadManager
import helium314.keyboard.latin.dictation.nemotron.NemotronModelManager
import helium314.keyboard.latin.permissions.PermissionsUtil
import helium314.keyboard.latin.settings.SettingsSubtype.Companion.toSettingsSubtype
import helium314.keyboard.latin.utils.LayoutType
import helium314.keyboard.latin.utils.LayoutUtils
import helium314.keyboard.latin.utils.LayoutUtilsCustom
import helium314.keyboard.latin.utils.ScriptUtils.script
import helium314.keyboard.latin.utils.SubtypeLocaleUtils
import helium314.keyboard.latin.utils.SubtypeSettings
import helium314.keyboard.latin.utils.SubtypeUtilsAdditional
import helium314.keyboard.latin.utils.Theme
import helium314.keyboard.latin.utils.UncachedInputMethodManagerUtils
import helium314.keyboard.latin.utils.getDictionaryLocales
import helium314.keyboard.latin.utils.getSecondaryLocales
import helium314.keyboard.latin.utils.mainLayoutNameOrQwerty
import helium314.keyboard.latin.utils.previewDark
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.settings.screens.ModelDownloadControls
import helium314.keyboard.settings.dialogs.ListPickerDialog
import java.util.Locale
import kotlinx.coroutines.delay

private const val LAST_SETUP_STEP = 6

@Composable
fun WelcomeWizard(
    close: () -> Unit,
    finish: () -> Unit,
) {
    val ctx = LocalContext.current
    val prefs = ctx.prefs()
    val imm = ctx.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
    fun determineStep(): Int = when {
        !UncachedInputMethodManagerUtils.isThisImeEnabled(ctx, imm) -> 1
        !UncachedInputMethodManagerUtils.isThisImeCurrent(ctx, imm) -> 2
        !OnboardingPrefs.isLanguageConfigured(prefs) -> 3
        !PermissionsUtil.checkAllPermissionsGranted(ctx, Manifest.permission.RECORD_AUDIO) -> 4
        !NemotronModelManager(ctx).isInstalled() -> 5
        else -> LAST_SETUP_STEP
    }
    var step by rememberSaveable {
        mutableIntStateOf(if (!OnboardingPrefs.isCompleted(prefs) &&
                !UncachedInputMethodManagerUtils.isThisImeEnabled(ctx, imm)) 0 else determineStep())
    }
    var microphoneDenied by rememberSaveable { mutableStateOf(false) }
    val modelState = NemotronDownloadManager.state
    val activityLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        step = determineStep()
    }
    val microphoneLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        microphoneDenied = !granted
        if (granted) step = 5
    }

    LaunchedEffect(Unit) { NemotronDownloadManager.refresh(ctx) }
    LaunchedEffect(step) {
        if (step == 2) {
            while (step == 2 && !UncachedInputMethodManagerUtils.isThisImeCurrent(ctx, imm)) delay(250)
            step = determineStep()
        } else if (step == 4) {
            microphoneDenied = false
            if (PermissionsUtil.checkAllPermissionsGranted(ctx, Manifest.permission.RECORD_AUDIO)) step = 5
        }
    }
    LaunchedEffect(modelState) {
        if (step == 5 && modelState is NemotronDownloadManager.State.Installed) step = LAST_SETUP_STEP
    }

    fun closeOnboarding() {
        OnboardingPrefs.markCompleted(prefs)
        close()
    }
    fun finishOnboarding() {
        OnboardingPrefs.markCompleted(prefs)
        finish()
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Column(modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp)) {
                if (step > 0) {
                    LinearProgressIndicator(
                        progress = { (step / LAST_SETUP_STEP.toFloat()).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.setup_progress, step, LAST_SETUP_STEP),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(24.dp))
                }
                when (step) {
                    0 -> SetupPage(
                        title = stringResource(R.string.setup_welcome_title, stringResource(ctx.applicationInfo.labelRes)),
                        instruction = stringResource(R.string.setup_private_instruction),
                        showLogo = true,
                    ) {
                        Button(onClick = { step = 1 }, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.setup_start_action))
                        }
                    }
                    1 -> SetupPage(
                        title = stringResource(R.string.setup_step1_title, stringResource(ctx.applicationInfo.labelRes)),
                        instruction = stringResource(R.string.setup_step1_instruction, stringResource(ctx.applicationInfo.labelRes)),
                    ) {
                        Button(
                            onClick = {
                                activityLauncher.launch(
                                    Intent(Settings.ACTION_INPUT_METHOD_SETTINGS).addCategory(Intent.CATEGORY_DEFAULT)
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.setup_step1_action))
                        }
                    }
                    2 -> SetupPage(
                        title = stringResource(R.string.setup_step2_title, stringResource(ctx.applicationInfo.labelRes)),
                        instruction = stringResource(R.string.setup_step2_instruction, stringResource(ctx.applicationInfo.labelRes)),
                    ) {
                        Button(onClick = imm::showInputMethodPicker, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.setup_step2_action))
                        }
                    }
                    3 -> LanguageSetupStep(onConfigured = { step = determineStep() })
                    4 -> SetupPage(
                        title = stringResource(R.string.setup_mic_title),
                        instruction = stringResource(R.string.setup_mic_instruction),
                    ) {
                        Button(
                            onClick = { microphoneLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.setup_mic_action))
                        }
                        if (microphoneDenied) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = stringResource(R.string.setup_mic_denied),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        TextButton(onClick = { step = 5 }, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.setup_continue_without_dictation))
                        }
                    }
                    5 -> SetupPage(
                        title = stringResource(R.string.setup_step_model_title),
                        instruction = stringResource(
                            R.string.setup_step_model_instruction,
                            NemotronDownloadManager.sizeMB(ctx).toInt(),
                        ),
                    ) {
                        ModelDownloadControls(showDelete = false) {
                            TextButton(onClick = { step = LAST_SETUP_STEP }) {
                                Text(stringResource(R.string.dictation_model_later))
                            }
                        }
                    }
                    else -> SetupPage(
                        title = stringResource(R.string.setup_step3_title),
                        instruction = stringResource(
                            R.string.setup_step3_instruction,
                            stringResource(ctx.applicationInfo.labelRes),
                        ),
                    ) {
                        Button(onClick = ::closeOnboarding, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.setup_step3_action))
                        }
                        TextButton(onClick = ::finishOnboarding, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.setup_finish_action))
                        }
                    }
                }
                if (step in 1 until LAST_SETUP_STEP) {
                    Spacer(Modifier.height(16.dp))
                    TextButton(onClick = ::closeOnboarding, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.dialog_close))
                    }
                }
            }
        }
    }
}

@Composable
private fun SetupPage(
    title: String,
    instruction: String,
    showLogo: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        if (showLogo) {
            CalmTypeLogo(Modifier.size(96.dp), title)
            Spacer(Modifier.height(24.dp))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = instruction,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(24.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                content = content,
            )
        }
    }
}

private data class SecondaryLocaleChoice(val locale: Locale?)

@Composable
private fun LanguageSetupStep(onConfigured: () -> Unit) {
    val ctx = LocalContext.current
    val resources = LocalResources.current
    val prefs = ctx.prefs()
    val initialSubtype = remember { SubtypeSettings.getSelectedSubtype(prefs).toSettingsSubtype() }
    var primaryTag by rememberSaveable { mutableStateOf(initialSubtype.locale.toLanguageTag()) }
    var layout by rememberSaveable { mutableStateOf(initialSubtype.mainLayoutName() ?: SubtypeLocaleUtils.QWERTY) }
    var secondaryTag by rememberSaveable {
        mutableStateOf(getSecondaryLocales(initialSubtype.extraValues).firstOrNull()?.toLanguageTag().orEmpty())
    }
    var showPrimaryPicker by remember { mutableStateOf(false) }
    var showLayoutPicker by remember { mutableStateOf(false) }
    var showSecondaryPicker by remember { mutableStateOf(false) }
    val primaryLocale = remember(primaryTag) { primaryTag.constructLocale() }
    val secondaryLocale = remember(secondaryTag) {
        secondaryTag.takeIf { it.isNotEmpty() }?.constructLocale()
    }
    val locales = remember {
        (SubtypeSettings.getAvailableSubtypeLocales() + initialSubtype.locale)
            .filter { it.toLanguageTag() != SubtypeLocaleUtils.NO_LANGUAGE }
            .distinctBy { it.toLanguageTag() }
            .sortedBy { it.localizedDisplayName(resources) }
    }
    val layouts = remember(primaryLocale) {
        (LayoutUtils.getAvailableLayouts(LayoutType.MAIN, ctx, primaryLocale) +
                LayoutUtilsCustom.getLayoutFiles(LayoutType.MAIN, ctx, primaryLocale).map { it.name })
            .distinct()
            .sortedBy { SubtypeLocaleUtils.getLayoutDisplayNameInSystemLocale(it, primaryLocale) }
    }
    val secondaryChoices = remember(primaryLocale) {
        listOf(SecondaryLocaleChoice(null)) + getDictionaryLocales(ctx)
            .filter { it != primaryLocale && it.script() == primaryLocale.script() }
            .sortedBy { it.localizedDisplayName(resources) }
            .map { SecondaryLocaleChoice(it) }
    }

    SetupPage(
        title = stringResource(R.string.setup_language_title),
        instruction = stringResource(R.string.setup_language_instruction),
    ) {
        OnboardingPickerField(
            label = stringResource(R.string.setup_primary_language),
            value = primaryLocale.localizedDisplayName(resources),
            onClick = { showPrimaryPicker = true },
        )
        OnboardingPickerField(
            label = stringResource(R.string.setup_keyboard_layout),
            value = SubtypeLocaleUtils.getLayoutDisplayNameInSystemLocale(layout, primaryLocale),
            onClick = { showLayoutPicker = true },
        )
        OnboardingPickerField(
            label = stringResource(R.string.setup_secondary_language),
            value = secondaryLocale?.localizedDisplayName(resources)
                ?: stringResource(R.string.action_none),
            onClick = { showSecondaryPicker = true },
        )
        Text(
            text = stringResource(R.string.setup_secondary_language_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(
            onClick = {
                val resourceSubtype = SubtypeSettings.getResourceSubtypesForLocale(primaryLocale)
                    .firstOrNull { it.mainLayoutNameOrQwerty() == layout }
                    ?.toSettingsSubtype()
                val fallbackSubtype = SubtypeUtilsAdditional.createDefaultSubtype(primaryLocale).toSettingsSubtype()
                val configuredSubtype = buildOnboardingSubtype(
                    resourceSubtype,
                    fallbackSubtype,
                    layout,
                    secondaryLocale,
                )
                SubtypeUtilsAdditional.changeAdditionalSubtype(initialSubtype, configuredSubtype, ctx)
                OnboardingPrefs.markLanguageConfigured(prefs)
                onConfigured()
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.setup_language_continue))
        }
    }

    if (showPrimaryPicker) {
        ListPickerDialog(
            onDismissRequest = { showPrimaryPicker = false },
            items = locales,
            selectedItem = primaryLocale,
            onItemSelected = {
                primaryTag = it.toLanguageTag()
                layout = SubtypeSettings.getMatchingMainLayoutNameForLocale(it)
                secondaryTag = ""
            },
            title = { Text(stringResource(R.string.setup_primary_language)) },
            getItemName = { it.localizedDisplayName(resources) },
        )
    }
    if (showLayoutPicker) {
        ListPickerDialog(
            onDismissRequest = { showLayoutPicker = false },
            items = layouts,
            selectedItem = layout,
            onItemSelected = { layout = it },
            title = { Text(stringResource(R.string.setup_keyboard_layout)) },
            getItemName = { SubtypeLocaleUtils.getLayoutDisplayNameInSystemLocale(it, primaryLocale) },
        )
    }
    if (showSecondaryPicker) {
        ListPickerDialog(
            onDismissRequest = { showSecondaryPicker = false },
            items = secondaryChoices,
            selectedItem = SecondaryLocaleChoice(secondaryLocale),
            onItemSelected = { secondaryTag = it.locale?.toLanguageTag().orEmpty() },
            title = { Text(stringResource(R.string.setup_secondary_language)) },
            getItemName = {
                it.locale?.localizedDisplayName(resources) ?: stringResource(R.string.action_none)
            },
        )
    }
}

@Composable
private fun OnboardingPickerField(label: String, value: String, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(vertical = 4.dp)) {
            Text(text = label, style = MaterialTheme.typography.labelLarge)
            Text(text = value, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Preview
@Composable
private fun Preview() {
    initPreview(LocalContext.current)
    Theme(previewDark) {
        Surface {
            WelcomeWizard({}) { }
        }
    }
}
