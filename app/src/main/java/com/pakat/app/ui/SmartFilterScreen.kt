package com.pakat.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Rule
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.pakat.app.R
import com.pakat.core.designsystem.LocalPakatHaptics
import com.pakat.core.designsystem.components.PakatCenteredColumn
import com.pakat.core.designsystem.components.PakatIconTile
import com.pakat.core.designsystem.components.PakatPageHeader
import com.pakat.core.designsystem.components.PakatRowDivider
import com.pakat.core.designsystem.components.PakatSectionTitle
import com.pakat.core.designsystem.components.PakatSettingRow
import com.pakat.core.designsystem.components.PakatSheet
import com.pakat.core.designsystem.components.PakatSheetDetent
import com.pakat.core.designsystem.components.PakatSurfaceCard
import com.pakat.core.designsystem.theme.PakatGradientLevel
import com.pakat.core.designsystem.theme.pakatCanvas
import com.pakat.core.designsystem.theme.pakatPagePadding
import com.pakat.core.designsystem.theme.pakatTokens
import com.pakat.core.designsystem.uiNumber
import com.pakat.core.domain.model.ProtectionMode
import kotlinx.coroutines.launch

/**
 * Smart Filter (UI Override v2 §5.1, Tier A): hero status card with
 * the Protection Mode value chip + mode sheet, the M3c counters as
 * a stats card, and the Tools / Privacy groups. The AI Core and
 * Personal Profile surfaces moved to their own page (AiCoreScreen)
 * behind the Tools row.
 *
 * Named deviation from §5.1: the hero carries no on/off switch —
 * the baseline has no master filter-off state (Advisory is the
 * floor; v1's honesty rule, carried by v2 §1 precedence, forbids a
 * switch that controls nothing). The mode row + sheet is the real
 * control.
 */
@Composable
fun SmartFilterScreen(
    onOpenTestMessage: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenAiCore: () -> Unit,
    onOpenRules: () -> Unit,
    systemBlockService: com.pakat.core.domain.block.SystemBlockService,
    contactProfileRepository:
        com.pakat.core.domain.repository.ContactProfileRepository,
    aiCoreInstaller: com.pakat.core.data.aicore.AiCoreInstaller,
    aiCoreSettingsRepository: com.pakat.core.data.aicore.AiCoreSettingsRepository,
    protectionGate: com.pakat.core.data.aicore.ProtectionGate,
    rulePackRepository: com.pakat.core.data.aicore.RulePackRepository,
) {
    val scope = rememberCoroutineScope()
    val haptics = LocalPakatHaptics.current
    val tokens = MaterialTheme.pakatTokens

    var protectionMode by remember { mutableStateOf(ProtectionMode.ADVISORY) }
    var packEligible by remember { mutableStateOf(false) }
    var protectionStats by remember { mutableStateOf<Triple<Long, Long, Long>?>(null) }
    var showModeSheet by remember { mutableStateOf(false) }
    var aiPackId by remember { mutableStateOf("") }
    var aiPackVersion by remember { mutableStateOf(0) }
    var aiInstalledLabel by remember { mutableStateOf<String?>(null) }
    var ruleCount by remember { mutableStateOf<Int?>(null) }

    suspend fun refreshProtection() {
        protectionMode = protectionGate.mode()
        packEligible = protectionGate.activePackEligible()
        protectionStats = Triple(
            aiCoreSettingsRepository.protectionStat(
                com.pakat.core.data.aicore.AiCoreSettingsRepository
                    .KEY_STAT_AUTO_QUARANTINED,
            ),
            aiCoreSettingsRepository.protectionStat(
                com.pakat.core.data.aicore.AiCoreSettingsRepository
                    .KEY_STAT_AUTO_RELEASED,
            ),
            aiCoreSettingsRepository.protectionStat(
                com.pakat.core.data.aicore.AiCoreSettingsRepository
                    .KEY_STAT_AUTO_FP,
            ),
        )
    }

    LaunchedEffect(Unit) {
        refreshProtection()
        val pack = rulePackRepository.activePack()
        aiPackId = pack.packId
        aiPackVersion = pack.version
        aiInstalledLabel = aiCoreInstaller.installedManifest()?.version
        ruleCount = runCatching {
            systemBlockService.blockedSenders().size +
                contactProfileRepository.profiles().count { it.trusted }
        }.getOrNull()
    }

    val protective = protectionMode == ProtectionMode.PROTECTIVE

    PakatCenteredColumn(
        modifier = Modifier
            .pakatCanvas(PakatGradientLevel.Aurora)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = pakatPagePadding(), vertical = 12.dp),
    ) {
        PakatPageHeader(
            title = stringResource(R.string.smart_title),
            subtitle = stringResource(R.string.smart_explainer),
        )

        // --- Hero status card (§5.1): state tile + label + the
        // Protection Mode row with its §2.3 value chip.
        Spacer(Modifier.height(16.dp))
        PakatSurfaceCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PakatIconTile(
                    icon = Icons.Filled.Shield,
                    containerColor = if (protective) {
                        tokens.brandPrimary
                    } else {
                        tokens.brandPrimarySoft
                    },
                    contentColor = if (protective) {
                        tokens.brandOnPrimary
                    } else {
                        tokens.brandPrimaryText
                    },
                    large = true,
                )
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = stringResource(
                            if (protective) {
                                R.string.protection_protective
                            } else {
                                R.string.protection_advisory
                            },
                        ),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = stringResource(
                            if (protective) {
                                R.string.smart_status_protective
                            } else {
                                R.string.smart_status_advisory
                            },
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary,
                    )
                }
            }
            PakatRowDivider()
            PakatSettingRow(
                title = stringResource(R.string.protection_mode_label),
                icon = Icons.Filled.Tune,
                onClick = { showModeSheet = true },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(
                                if (protective) {
                                    tokens.brandPrimary
                                } else {
                                    tokens.brandPrimarySoft
                                },
                            )
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (protective) {
                                    Icons.Filled.Shield
                                } else {
                                    Icons.Filled.Visibility
                                },
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = if (protective) {
                                    tokens.brandOnPrimary
                                } else {
                                    tokens.brandPrimaryText
                                },
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = stringResource(
                                    if (protective) {
                                        R.string.protection_protective_short
                                    } else {
                                        R.string.protection_advisory_short
                                    },
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (protective) {
                                    tokens.brandOnPrimary
                                } else {
                                    tokens.brandPrimaryText
                                },
                            )
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = tokens.textSecondary,
                    )
                }
            }
            if (!packEligible) {
                Text(
                    text = stringResource(R.string.protection_not_eligible),
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary,
                )
            }
        }

        // --- Stats card: the M3c counters as tiles (§5.1, from the
        // existing counters only — no invented metrics).
        protectionStats?.let { (auto, released, fp) ->
            Spacer(Modifier.height(20.dp))
            PakatSectionTitle(
                text = stringResource(R.string.protection_title),
                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
            )
            PakatSurfaceCard {
                Row(modifier = Modifier.fillMaxWidth()) {
                    StatTile(
                        value = auto,
                        label = stringResource(R.string.stats_quarantined_auto),
                        modifier = Modifier.weight(1f),
                    )
                    StatTile(
                        value = released,
                        label = stringResource(R.string.stats_released),
                        modifier = Modifier.weight(1f),
                    )
                    StatTile(
                        value = fp,
                        label = stringResource(R.string.stats_not_spam),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // --- Filtering group (§5.1): the Rules page.
        Spacer(Modifier.height(20.dp))
        PakatSectionTitle(
            text = stringResource(R.string.smart_group_filtering),
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        )
        PakatSurfaceCard {
            PakatSettingRow(
                title = stringResource(R.string.rules_title),
                description = stringResource(R.string.rules_row_desc),
                icon = Icons.Filled.Rule,
                onClick = onOpenRules,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ruleCount?.takeIf { it > 0 }?.let { count ->
                        com.pakat.core.designsystem.components.PakatCountBadge(
                            count = count,
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = tokens.textSecondary,
                    )
                }
            }
        }

        // --- Tools group (§5.1).
        Spacer(Modifier.height(20.dp))
        PakatSectionTitle(
            text = stringResource(R.string.smart_group_tools),
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        )
        PakatSurfaceCard {
            PakatSettingRow(
                title = stringResource(R.string.test_title),
                description = stringResource(R.string.smart_test_desc),
                icon = Icons.Filled.Science,
                onClick = onOpenTestMessage,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = tokens.textSecondary,
                )
            }
            PakatRowDivider()
            PakatSettingRow(
                title = stringResource(R.string.aicore_title),
                description = aiInstalledLabel?.let { version ->
                    stringResource(R.string.aicore_installed_version, version)
                } ?: stringResource(
                    R.string.aicore_active_pack,
                    aiPackId,
                    aiPackVersion,
                ),
                icon = Icons.Filled.Memory,
                onClick = onOpenAiCore,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = tokens.textSecondary,
                )
            }
        }

        // --- Privacy group (§5.1).
        Spacer(Modifier.height(20.dp))
        PakatSectionTitle(
            text = stringResource(R.string.privacy_title),
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        )
        PakatSurfaceCard {
            PakatSettingRow(
                title = stringResource(R.string.privacy_title),
                description = stringResource(R.string.smart_privacy_desc),
                icon = Icons.Filled.Lock,
                onClick = onOpenPrivacy,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = tokens.textSecondary,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
    }

    if (showModeSheet) {
        PakatSheet(
            onDismissRequest = { showModeSheet = false },
            title = stringResource(R.string.protection_mode_label),
            detent = PakatSheetDetent.Half,
        ) {
            ModeOptionRow(
                icon = Icons.Filled.Visibility,
                title = stringResource(R.string.protection_advisory),
                description = stringResource(R.string.protection_advisory_desc),
                selected = !protective,
                enabled = true,
                onClick = {
                    haptics.tick()
                    showModeSheet = false
                    scope.launch {
                        protectionGate.setMode(ProtectionMode.ADVISORY)
                        refreshProtection()
                    }
                },
            )
            ModeOptionRow(
                icon = Icons.Filled.Shield,
                title = stringResource(R.string.protection_protective),
                description = stringResource(R.string.protection_protective_desc),
                selected = protective,
                enabled = packEligible,
                onClick = {
                    haptics.tick()
                    showModeSheet = false
                    scope.launch {
                        protectionGate.setMode(ProtectionMode.PROTECTIVE)
                        refreshProtection()
                    }
                },
            )
            if (!packEligible) {
                Text(
                    text = stringResource(R.string.protection_not_eligible),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.pakatTokens.textSecondary,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}

/** One option row in the Protection Mode sheet (§5.1): 36dp tile,
 * title, description, check on the current mode. */
@Composable
private fun ModeOptionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    description: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val tokens = MaterialTheme.pakatTokens
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(com.pakat.core.designsystem.theme.squircle(16.dp))
            .clickable(
                enabled = enabled,
                role = Role.RadioButton,
            ) { onClick() }
            .alpha(if (enabled) 1f else 0.5f)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PakatIconTile(
            icon = icon,
            containerColor = tokens.brandPrimarySoft,
            contentColor = tokens.brandPrimaryText,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textSecondary,
            )
        }
        if (selected) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                tint = tokens.brandPrimaryText,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/** One stats tile: the counter in UI digits over its caption. */
@Composable
private fun StatTile(
    value: Long,
    label: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = uiNumber(value.toString()),
            style = MaterialTheme.typography.titleLarge,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.pakatTokens.textSecondary,
            textAlign = TextAlign.Center,
        )
    }
}
