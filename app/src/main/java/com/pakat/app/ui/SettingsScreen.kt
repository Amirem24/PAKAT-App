package com.pakat.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.FontDownload
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.pakat.core.designsystem.components.PakatSwitch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.pakat.app.R
import com.pakat.core.designsystem.components.PakatCenteredColumn
import com.pakat.core.designsystem.components.PakatPageHeader
import com.pakat.core.designsystem.components.PakatSectionTitle
import com.pakat.core.designsystem.components.PakatRowDivider
import com.pakat.core.designsystem.components.PakatSettingRow
import com.pakat.core.designsystem.components.PakatSurfaceCard
import com.pakat.core.designsystem.theme.PakatGradientLevel
import com.pakat.core.designsystem.theme.pakatPagePadding
import com.pakat.core.designsystem.theme.pakatCanvas
import com.pakat.core.domain.model.LockScreenPrivacy
import com.pakat.core.designsystem.components.PakatDialog
import com.pakat.core.designsystem.theme.pakatTokens
import com.pakat.core.domain.repository.NotificationPreferencesRepository
import com.pakat.core.domain.repository.PersonalProfileRepository
import com.pakat.core.domain.repository.ReactionRepository
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private const val FONT_OPTION_ADD = "add"

/**
 * Settings (override §6.8 groups, UI-6/UI-7): Messaging (the
 * Tapback-SMS switch, §7.3, default OFF — the only path by which a
 * local reaction ever leaves the device), Notifications (lock-screen
 * privacy) and the entry into the Smart Filter page, which carries
 * Protection, AI Core and the Personal Profile.
 */
@Composable
fun SettingsScreen(
    appearance: com.pakat.app.appearance.AppearanceController,
    reactionRepository: ReactionRepository,
    notificationPreferencesRepository: NotificationPreferencesRepository,
    personalProfileRepository: PersonalProfileRepository,
    onOpenLicenses: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var showDeleteLearning by remember { mutableStateOf(false) }
    var learningDeleted by remember { mutableStateOf(false) }
    var tapbackEnabled by remember { mutableStateOf(false) }
    var privacy by remember { mutableStateOf(LockScreenPrivacy.FULL) }
    var loaded by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        tapbackEnabled = reactionRepository.tapbackSmsEnabled()
        privacy = notificationPreferencesRepository.lockScreenPrivacy()
        loaded = true
    }

    // Appearance (owner request, 2026-12-01).
    var showLanguageSheet by remember { mutableStateOf(false) }
    var showFontSheet by remember { mutableStateOf(false) }
    var fontImportError by remember { mutableStateOf(false) }
    val fontPicker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            fontImportError = !appearance.importCustomFont(uri)
        }
    }
    val languageOptions = listOf(
        com.pakat.app.appearance.AppearancePreferences.LANGUAGE_SYSTEM,
        com.pakat.app.appearance.AppearancePreferences.LANGUAGE_FA,
        com.pakat.app.appearance.AppearancePreferences.LANGUAGE_EN,
    )
    val languageLabels = listOf(
        stringResource(R.string.appearance_language_system),
        stringResource(R.string.appearance_language_fa),
        stringResource(R.string.appearance_language_en),
    )
    val languageIndex = languageOptions.indexOf(appearance.language).coerceAtLeast(0)
    val fontKeys = buildList {
        add(com.pakat.app.appearance.AppearancePreferences.FONT_VAZIR)
        add(com.pakat.app.appearance.AppearancePreferences.FONT_SYSTEM)
        if (appearance.customFontName != null) {
            add(com.pakat.app.appearance.AppearancePreferences.FONT_CUSTOM)
        }
        add(FONT_OPTION_ADD)
    }
    val fontLabels = buildList {
        add(stringResource(R.string.appearance_font_vazir))
        add(stringResource(R.string.appearance_font_system))
        if (appearance.customFontName != null) {
            add(stringResource(R.string.appearance_font_custom) + ": " + appearance.customFontName)
        }
        add(stringResource(R.string.appearance_font_add))
    }
    val fontIndex = fontKeys.indexOf(appearance.font).coerceAtLeast(0)
    val fontDescription = when (appearance.font) {
        com.pakat.app.appearance.AppearancePreferences.FONT_CUSTOM ->
            appearance.customFontName ?: stringResource(R.string.appearance_font_custom)
        com.pakat.app.appearance.AppearancePreferences.FONT_SYSTEM ->
            stringResource(R.string.appearance_font_system)
        else -> stringResource(R.string.appearance_font_vazir)
    }

    PakatCenteredColumn(
        modifier = Modifier
            .pakatCanvas(PakatGradientLevel.Soft)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = pakatPagePadding(), vertical = 12.dp),
    ) {
        PakatPageHeader(title = stringResource(R.string.settings_title))

        Spacer(Modifier.height(20.dp))
        PakatSectionTitle(
            text = stringResource(R.string.settings_group_appearance),
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        )
        PakatSurfaceCard {
            PakatSettingRow(
                title = stringResource(R.string.appearance_language),
                description = languageLabels[languageIndex],
                icon = Icons.Filled.Language,
                onClick = { showLanguageSheet = true },
            )
            PakatRowDivider()
            PakatSettingRow(
                title = stringResource(R.string.appearance_font),
                description = fontDescription,
                icon = Icons.Filled.FontDownload,
                onClick = { showFontSheet = true },
            )
            PakatRowDivider()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.appearance_text_size),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = com.pakat.core.designsystem.uiNumber(
                        "${(appearance.fontScale * 100).roundToInt()}%",
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            com.pakat.core.designsystem.components.PakatSlider(
                value = appearance.fontScale,
                onValueChange = { appearance.applyFontScale(it) },
                valueRange = com.pakat.app.appearance.AppearancePreferences.MIN_FONT_SCALE..
                    com.pakat.app.appearance.AppearancePreferences.MAX_FONT_SCALE,
                steps = 8,
                valueLabel = { "${(it * 100).roundToInt()}%" },
            )
            if (fontImportError) {
                Text(
                    text = stringResource(R.string.appearance_font_import_failed),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }

        Spacer(Modifier.height(20.dp))
        PakatSectionTitle(
            text = stringResource(R.string.appearance_preview),
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        )
        PakatSurfaceCard {
            Text(
                text = stringResource(R.string.appearance_preview_title),
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.appearance_preview_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Override §6.8: clear groups, each a heading + one shared
        // white container — no long list of separate cards.
        Spacer(Modifier.height(20.dp))
        PakatSectionTitle(
            text = stringResource(R.string.settings_group_messaging),
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        )
        PakatSurfaceCard {
            PakatSettingRow(
                title = stringResource(R.string.settings_tapback_title),
                description = stringResource(R.string.settings_tapback_desc),
                icon = Icons.Filled.EmojiEmotions,
            ) {
                PakatSwitch(
                    checked = tapbackEnabled,
                    enabled = loaded,
                    onCheckedChange = { checked ->
                        tapbackEnabled = checked
                        scope.launch { reactionRepository.setTapbackSmsEnabled(checked) }
                    },
                )
            }
        }

        Spacer(Modifier.height(20.dp))
        PakatSectionTitle(
            text = stringResource(R.string.settings_group_notifications),
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        )
        PakatSurfaceCard {
        Text(
            text = stringResource(R.string.settings_privacy_title),
            style = MaterialTheme.typography.bodyLarge,
        )
        Text(
            text = stringResource(R.string.settings_privacy_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LockScreenPrivacy.entries.forEach { candidate ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                androidx.compose.material3.RadioButton(
                    selected = privacy == candidate,
                    enabled = loaded,
                    onClick = {
                        privacy = candidate
                        scope.launch {
                            notificationPreferencesRepository.setLockScreenPrivacy(candidate)
                        }
                    },
                )
                Text(
                    text = stringResource(
                        when (candidate) {
                            LockScreenPrivacy.FULL -> R.string.settings_privacy_full
                            LockScreenPrivacy.SENDER_ONLY -> R.string.settings_privacy_sender
                            LockScreenPrivacy.HIDDEN -> R.string.settings_privacy_hidden
                        },
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        }

        // Data (v2 plan): the §6 deletion promise gets its control
        // here as well as on the AI Core page — same repository reset,
        // behind a destructive confirmation.
        Spacer(Modifier.height(20.dp))
        PakatSectionTitle(
            text = stringResource(R.string.settings_group_data),
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        )
        PakatSurfaceCard {
            PakatSettingRow(
                title = stringResource(R.string.settings_delete_learning),
                description = stringResource(R.string.settings_delete_learning_desc),
                icon = Icons.Filled.DeleteOutline,
                iconTint = MaterialTheme.pakatTokens.dangerText,
                onClick = { showDeleteLearning = true },
            )
            if (learningDeleted) {
                Text(
                    text = stringResource(R.string.profile_reset_done),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }

        // About (v2 plan): licenses + the theme informational row
        // (the app follows the system theme; there is no in-app theme
        // switch to offer, so the row informs instead of toggling).
        Spacer(Modifier.height(20.dp))
        PakatSectionTitle(
            text = stringResource(R.string.settings_group_about),
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        )
        PakatSurfaceCard {
            PakatSettingRow(
                title = stringResource(R.string.licenses_title),
                description = stringResource(R.string.licenses_desc),
                icon = Icons.Filled.Description,
                onClick = onOpenLicenses,
            )
            PakatRowDivider()
            PakatSettingRow(
                title = stringResource(R.string.settings_theme_title),
                description = stringResource(R.string.settings_theme_desc),
                icon = Icons.Filled.DarkMode,
            )
        }

    }
        if (showDeleteLearning) {
            PakatDialog(
                title = stringResource(R.string.settings_delete_learning),
                body = stringResource(R.string.settings_delete_learning_body),
                confirmText = stringResource(R.string.settings_delete_confirm),
                onConfirm = {
                    showDeleteLearning = false
                    scope.launch {
                        personalProfileRepository.reset()
                        learningDeleted = true
                    }
                },
                dismissText = stringResource(R.string.common_cancel),
                onDismiss = { showDeleteLearning = false },
                destructive = true,
            )
        }
        if (showLanguageSheet) {
            com.pakat.core.designsystem.components.PakatSelectSheet(
                title = stringResource(R.string.appearance_language),
                options = languageLabels,
                selectedIndex = languageIndex,
                onSelect = { index ->
                    showLanguageSheet = false
                    appearance.applyLanguage(languageOptions[index])
                },
                onDismissRequest = { showLanguageSheet = false },
            )
        }
        if (showFontSheet) {
            com.pakat.core.designsystem.components.PakatSelectSheet(
                title = stringResource(R.string.appearance_font),
                options = fontLabels,
                selectedIndex = fontIndex,
                onSelect = { index ->
                    showFontSheet = false
                    val key = fontKeys[index]
                    if (key == FONT_OPTION_ADD) {
                        fontPicker.launch(
                            arrayOf(
                                "font/ttf",
                                "font/otf",
                                "font/*",
                                "application/x-font-ttf",
                                "application/x-font-opentype",
                            ),
                        )
                    } else {
                        appearance.applyFont(key)
                    }
                },
                onDismissRequest = { showFontSheet = false },
            )
        }

}
