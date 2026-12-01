package com.pakat.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Rule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.pakat.app.R
import com.pakat.core.designsystem.BidiUtils
import com.pakat.core.designsystem.components.PakatButton
import com.pakat.core.designsystem.components.PakatButtonVariant
import com.pakat.core.designsystem.components.PakatCenteredColumn
import com.pakat.core.designsystem.components.PakatChip
import com.pakat.core.designsystem.components.PakatEmptyState
import com.pakat.core.designsystem.components.PakatIconTile
import com.pakat.core.designsystem.components.PakatPageHeader
import com.pakat.core.designsystem.components.PakatRowDivider
import com.pakat.core.designsystem.components.PakatSecondaryButton
import com.pakat.core.designsystem.components.PakatSegmentedControl
import com.pakat.core.designsystem.components.PakatSheet
import com.pakat.core.designsystem.components.PakatSheetDetent
import com.pakat.core.designsystem.components.PakatSnackbar
import com.pakat.core.designsystem.components.PakatSurfaceCard
import com.pakat.core.designsystem.components.PakatTextField
import com.pakat.core.designsystem.theme.PakatGradientLevel
import com.pakat.core.designsystem.theme.pakatCanvas
import com.pakat.core.designsystem.theme.pakatPagePadding
import com.pakat.core.designsystem.theme.pakatTokens
import com.pakat.core.domain.block.BlockOutcome
import com.pakat.core.domain.block.BlockedSender
import com.pakat.core.domain.block.SystemBlockService
import com.pakat.core.domain.model.ContactProfile
import com.pakat.core.domain.repository.ContactProfileRepository
import kotlinx.coroutines.launch

/** One sender rule as the page shows it (§5.2). */
private sealed interface RuleItem {
    val key: String

    data class Allow(val profile: ContactProfile) : RuleItem {
        override val key: String = "allow:" + profile.address
    }

    data class Block(val sender: BlockedSender) : RuleItem {
        override val key: String = "block:" + sender.number
    }
}

/**
 * Rules (UI Override v2 §5.2, Tier A) — the page the baseline
 * carried unbuilt since M2a (§7.5's blocked-senders screen). Allow
 * rules are the contact profiles' trusted flag (the M3c §8.3.5
 * exemption); Block rules are the system block list, whose only
 * write path stays SystemBlockService with the user's explicit
 * action as its confirmation (§7.5). Neutral semantics per §2.3:
 * Allow = primarySoft/check, Block = surfaceSubtle/block icon —
 * never category colours, never red except the delete action.
 */
@Composable
fun RulesScreen(
    systemBlockService: SystemBlockService,
    contactProfileRepository: ContactProfileRepository,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val tokens = MaterialTheme.pakatTokens
    val snackbarHostState = remember { SnackbarHostState() }

    var filter by remember { mutableStateOf(0) } // 0 All, 1 Allow, 2 Block
    var blocked by remember { mutableStateOf<List<BlockedSender>>(emptyList()) }
    var allowed by remember { mutableStateOf<List<ContactProfile>>(emptyList()) }
    var loaded by remember { mutableStateOf(false) }
    var detail by remember { mutableStateOf<RuleItem?>(null) }
    var showAdd by remember { mutableStateOf(false) }

    suspend fun reload() {
        blocked = runCatching { systemBlockService.blockedSenders() }
            .getOrDefault(emptyList())
        allowed = runCatching { contactProfileRepository.profiles() }
            .getOrDefault(emptyList())
            .filter { it.trusted }
        loaded = true
    }

    LaunchedEffect(Unit) { reload() }

    suspend fun applyRemoval(item: RuleItem) {
        when (item) {
            is RuleItem.Allow -> {
                val p = item.profile
                val bare = p.alias == null && !p.favorite &&
                    p.category == null &&
                    p.notifyPreference ==
                    com.pakat.core.domain.model.ContactNotifyPreference.DEFAULT
                if (bare) {
                    contactProfileRepository.delete(p.address)
                } else {
                    contactProfileRepository.save(p.copy(trusted = false))
                }
            }
            is RuleItem.Block -> systemBlockService.unblock(item.sender.number)
        }
    }

    suspend fun applyRestore(item: RuleItem) {
        when (item) {
            is RuleItem.Allow ->
                contactProfileRepository.save(item.profile)
            is RuleItem.Block -> systemBlockService.block(
                item.sender.number,
                reason = item.sender.reason,
                userConfirmed = true,
            )
        }
    }

    fun removeWithUndo(item: RuleItem) {
        scope.launch {
            applyRemoval(item)
            reload()
            val result = snackbarHostState.showSnackbar(
                message = context.getString(R.string.rules_deleted),
                actionLabel = context.getString(R.string.common_undo),
                duration = SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) {
                applyRestore(item)
                reload()
            }
        }
    }

    val items: List<RuleItem> = buildList {
        if (filter != 2) allowed.forEach { add(RuleItem.Allow(it)) }
        if (filter != 1) blocked.forEach { add(RuleItem.Block(it)) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pakatCanvas(PakatGradientLevel.Aurora),
    ) {
        PakatCenteredColumn(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = pakatPagePadding(), vertical = 12.dp),
        ) {
            PakatPageHeader(title = stringResource(R.string.rules_title))

            // Filter chips (§5.2).
            Spacer(Modifier.height(12.dp))
            Row {
                PakatChip(
                    label = stringResource(R.string.rules_filter_all),
                    selected = filter == 0,
                    onClick = { filter = 0 },
                )
                Spacer(Modifier.width(8.dp))
                PakatChip(
                    label = stringResource(R.string.rules_allow),
                    selected = filter == 1,
                    onClick = { filter = 1 },
                )
                Spacer(Modifier.width(8.dp))
                PakatChip(
                    label = stringResource(R.string.rules_block),
                    selected = filter == 2,
                    onClick = { filter = 2 },
                )
            }

            // Add rule (§5.2: Tinted button at the top of the group).
            Spacer(Modifier.height(16.dp))
            PakatSecondaryButton(
                text = stringResource(R.string.rules_add),
                onClick = { showAdd = true },
            )

            Spacer(Modifier.height(16.dp))
            if (loaded && items.isEmpty()) {
                PakatEmptyState(
                    icon = Icons.Filled.Rule,
                    iconContainerColor = tokens.brandPrimarySoft,
                    iconContentColor = tokens.brandPrimaryText,
                    title = stringResource(
                        when (filter) {
                            1 -> R.string.rules_empty_allow
                            2 -> R.string.rules_empty_block
                            else -> R.string.rules_empty_all
                        },
                    ),
                    description = stringResource(R.string.rules_empty_desc),
                    actionText = stringResource(R.string.rules_add),
                    onAction = { showAdd = true },
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                PakatSurfaceCard(contentPadding = androidx.compose.foundation.layout.PaddingValues(8.dp)) {
                    items.forEachIndexed { index, item ->
                        if (index > 0) PakatRowDivider()
                        RuleRow(
                            item = item,
                            onClick = { detail = item },
                            onRemove = { removeWithUndo(item) },
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp),
        ) { data -> PakatSnackbar(data) }
    }

    // --- Detail sheet (§5.2): value, provenance, delete.
    detail?.let { item ->
        PakatSheet(
            onDismissRequest = { detail = null },
            title = when (item) {
                is RuleItem.Allow ->
                    item.profile.alias ?: item.profile.address
                is RuleItem.Block ->
                    BidiUtils.isolateLtr(
                        item.sender.e164Number ?: item.sender.number,
                    )
            },
            detent = PakatSheetDetent.Full,
        ) {
            Text(
                text = stringResource(
                    if (item is RuleItem.Allow) {
                        R.string.rules_allow_desc
                    } else {
                        R.string.rules_block_desc
                    },
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.textSecondary,
            )
            if (item is RuleItem.Block) {
                item.sender.blockedAtMillis?.let { at ->
                    Text(
                        text = stringResource(
                            R.string.rules_blocked_on,
                            PakatDates.dateTime(at),
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textSecondary,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                item.sender.reason?.let { reason ->
                    Text(
                        text = reason,
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
            PakatButton(
                text = stringResource(R.string.rules_delete),
                onClick = {
                    val target = item
                    detail = null
                    removeWithUndo(target)
                },
                variant = PakatButtonVariant.Danger,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    // --- Add sheet (§5.2): segmented Allow/Block + value + Save.
    if (showAdd) {
        var kind by remember { mutableStateOf(0) } // 0 Allow, 1 Block
        var value by remember { mutableStateOf("") }
        var error by remember { mutableStateOf<String?>(null) }
        PakatSheet(
            onDismissRequest = { showAdd = false },
            title = stringResource(R.string.rules_add),
            detent = PakatSheetDetent.Full,
        ) {
            PakatSegmentedControl(
                options = listOf(
                    stringResource(R.string.rules_allow),
                    stringResource(R.string.rules_block),
                ),
                selectedIndex = kind,
                onSelected = { kind = it },
            )
            Spacer(Modifier.height(16.dp))
            PakatTextField(
                value = value,
                onValueChange = { value = it; error = null },
                label = stringResource(R.string.rules_value_label),
                errorText = error,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Phone,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(20.dp))
            PakatButton(
                text = stringResource(R.string.common_save),
                enabled = value.isNotBlank(),
                onClick = {
                    val target = value.trim()
                    scope.launch {
                        if (kind == 0) {
                            val existing =
                                contactProfileRepository.profileFor(target)
                            contactProfileRepository.save(
                                (existing ?: ContactProfile(address = target))
                                    .copy(trusted = true),
                            )
                            showAdd = false
                            reload()
                        } else {
                            when (
                                val outcome = systemBlockService.block(
                                    target,
                                    reason = null,
                                    userConfirmed = true,
                                )
                            ) {
                                BlockOutcome.Applied,
                                BlockOutcome.AlreadyBlocked -> {
                                    showAdd = false
                                    reload()
                                }
                                BlockOutcome.RoleNotHeld -> error =
                                    context.getString(R.string.rules_role_needed)
                                is BlockOutcome.Failed -> error = outcome.reason
                                else -> error =
                                    context.getString(R.string.rules_role_needed)
                            }
                        }
                    }
                },
                variant = PakatButtonVariant.Filled,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** One rule row with swipe-to-delete (§5.2). */
@Composable
private fun RuleRow(
    item: RuleItem,
    onClick: () -> Unit,
    onRemove: () -> Unit,
) {
    val tokens = MaterialTheme.pakatTokens
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                onRemove()
                true
            } else {
                false
            }
        },
    )
    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(tokens.surfaceSubtle)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = null,
                    tint = tokens.dangerText,
                )
            }
        },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .clickable { onClick() }
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            when (item) {
                is RuleItem.Allow -> {
                    PakatIconTile(
                        icon = Icons.Filled.CheckCircle,
                        containerColor = tokens.brandPrimarySoft,
                        contentColor = tokens.brandPrimaryText,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.profile.alias
                                ?: item.profile.address,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = stringResource(R.string.rules_allow_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textSecondary,
                        )
                    }
                }
                is RuleItem.Block -> {
                    PakatIconTile(
                        icon = Icons.Filled.Block,
                        containerColor = tokens.surfaceSubtle,
                        contentColor = tokens.textPrimary,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = BidiUtils.isolateLtr(
                                item.sender.e164Number
                                    ?: item.sender.number,
                            ),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = stringResource(R.string.rules_block_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textSecondary,
                        )
                    }
                }
            }
        }
    }
}
