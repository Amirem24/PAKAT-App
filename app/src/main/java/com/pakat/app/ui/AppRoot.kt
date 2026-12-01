package com.pakat.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import com.pakat.core.designsystem.theme.pakatTokens
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.pakat.app.R
import com.pakat.app.role.SmsRoleUiState
import com.pakat.core.domain.repository.ConversationOrganisationRepository
import com.pakat.core.domain.repository.ConversationRepository
import com.pakat.core.domain.repository.DraftRepository
import com.pakat.core.domain.repository.FolderRepository
import com.pakat.core.domain.repository.InboxPreferencesRepository
import com.pakat.core.domain.repository.ReactionRepository
import com.pakat.core.domain.repository.ContactProfileRepository
import com.pakat.core.domain.repository.DeviceContactsRepository
import com.pakat.core.domain.repository.NotificationPreferencesRepository
import com.pakat.core.domain.repository.ScheduledMessageRepository
import com.pakat.core.domain.repository.SearchIndexRepository
import com.pakat.core.domain.repository.SimPreferencesRepository
import com.pakat.core.domain.repository.TelephonyRepository
import com.pakat.core.domain.repository.TrashRepository

/**
 * Root switch:
 *  - no telephony feature  → unsupported-device screen
 *  - role HELD             → the home navigation (conversation list →
 * * conversation → composer)
 *  - anything else         → role gate screen (explainer only — no provider access)
 */
@Composable
fun AppRoot(
    appearance: com.pakat.app.appearance.AppearanceController,
    state: SmsRoleUiState,
    telephonySupported: Boolean,
    telephonyRepository: TelephonyRepository,
    conversationRepository: ConversationRepository,
    organisationRepository: ConversationOrganisationRepository,
    draftRepository: DraftRepository,
    simPreferencesRepository: SimPreferencesRepository,
    folderRepository: FolderRepository,
    inboxPreferencesRepository: InboxPreferencesRepository,
    trashRepository: TrashRepository,
    reactionRepository: ReactionRepository,
    searchIndexRepository: SearchIndexRepository,
    deviceContactsRepository: DeviceContactsRepository,
    contactProfileRepository: ContactProfileRepository,
    notificationPreferencesRepository: NotificationPreferencesRepository,
    scheduledMessageRepository: ScheduledMessageRepository,
    messageAnalysisRepository: com.pakat.core.data.aicore.MessageAnalysisRepository,
    rulePackRepository: com.pakat.core.data.aicore.RulePackRepository,
    aiCoreInstaller: com.pakat.core.data.aicore.AiCoreInstaller,
    aiCoreSettingsRepository: com.pakat.core.data.aicore.AiCoreSettingsRepository,
    aiCoreUpdater: com.pakat.core.data.aicore.AiCoreUpdater,
    protectionGate: com.pakat.core.data.aicore.ProtectionGate,
    systemBlockService: com.pakat.core.domain.block.SystemBlockService,
    personalProfileRepository:
        com.pakat.core.domain.repository.PersonalProfileRepository,
    openConversationSender: String? = null,
    onOpenConversationConsumed: () -> Unit = {},
    onRequestRole: () -> Unit,
    onLater: () -> Unit,
) {
    when {
        !telephonySupported -> UnsupportedDeviceScreen()
        state == SmsRoleUiState.HELD -> HomeRoot(
            appearance = appearance,
            telephonyRepository = telephonyRepository,
            conversationRepository = conversationRepository,
            organisationRepository = organisationRepository,
            draftRepository = draftRepository,
            simPreferencesRepository = simPreferencesRepository,
            folderRepository = folderRepository,
            inboxPreferencesRepository = inboxPreferencesRepository,
            trashRepository = trashRepository,
            reactionRepository = reactionRepository,
            searchIndexRepository = searchIndexRepository,
            deviceContactsRepository = deviceContactsRepository,
            contactProfileRepository = contactProfileRepository,
            notificationPreferencesRepository = notificationPreferencesRepository,
            scheduledMessageRepository = scheduledMessageRepository,
            messageAnalysisRepository = messageAnalysisRepository,
            rulePackRepository = rulePackRepository,
            aiCoreInstaller = aiCoreInstaller,
            aiCoreSettingsRepository = aiCoreSettingsRepository,
            aiCoreUpdater = aiCoreUpdater,
            protectionGate = protectionGate,
            systemBlockService = systemBlockService,
            personalProfileRepository = personalProfileRepository,
            openConversationSender = openConversationSender,
            onOpenConversationConsumed = onOpenConversationConsumed,
        )
        else -> RoleGateScreen(
            state = state,
            onRequestRole = onRequestRole,
            onLater = onLater,
        )
    }
}

private sealed interface HomeDestination {
    data object List : HomeDestination
    data class Thread(val threadId: Long) : HomeDestination
    data object Trash : HomeDestination
    data object Search : HomeDestination
    data object TestMessage : HomeDestination
    data object Privacy : HomeDestination
    data object Licenses : HomeDestination
    data object AiCore : HomeDestination
    data object Rules : HomeDestination
}

/** The three primary bottom-navigation destinations (override §5). */
private enum class HomeTab { INBOX, CONTACTS, FILTER, SETTINGS }

@Composable
private fun HomeRoot(
    appearance: com.pakat.app.appearance.AppearanceController,
    telephonyRepository: TelephonyRepository,
    conversationRepository: ConversationRepository,
    organisationRepository: ConversationOrganisationRepository,
    draftRepository: DraftRepository,
    simPreferencesRepository: SimPreferencesRepository,
    folderRepository: FolderRepository,
    inboxPreferencesRepository: InboxPreferencesRepository,
    trashRepository: TrashRepository,
    reactionRepository: ReactionRepository,
    searchIndexRepository: SearchIndexRepository,
    deviceContactsRepository: DeviceContactsRepository,
    contactProfileRepository: ContactProfileRepository,
    notificationPreferencesRepository: NotificationPreferencesRepository,
    scheduledMessageRepository: ScheduledMessageRepository,
    messageAnalysisRepository: com.pakat.core.data.aicore.MessageAnalysisRepository,
    rulePackRepository: com.pakat.core.data.aicore.RulePackRepository,
    aiCoreInstaller: com.pakat.core.data.aicore.AiCoreInstaller,
    aiCoreSettingsRepository: com.pakat.core.data.aicore.AiCoreSettingsRepository,
    aiCoreUpdater: com.pakat.core.data.aicore.AiCoreUpdater,
    protectionGate: com.pakat.core.data.aicore.ProtectionGate,
    systemBlockService: com.pakat.core.domain.block.SystemBlockService,
    personalProfileRepository:
        com.pakat.core.domain.repository.PersonalProfileRepository,
    openConversationSender: String? = null,
    onOpenConversationConsumed: () -> Unit = {},
) {
    var destination by remember { mutableStateOf<HomeDestination>(HomeDestination.List) }
    var tab by remember { mutableStateOf(HomeTab.INBOX) }

    // Notification deep link: resolve the tapped conversation's
    // sender to its thread and open it. Runs once per request —
    // the sender is consumed whether or not a match was found (a
    // stale notification must not reopen a chat on every recompose).
    androidx.compose.runtime.LaunchedEffect(openConversationSender) {
        val sender = openConversationSender ?: return@LaunchedEffect
        val match = runCatching { conversationRepository.listConversations() }
            .getOrDefault(emptyList())
            .firstOrNull { conversation ->
                conversation.summary.addresses.any { address ->
                    com.pakat.core.domain.model.AddressMatch
                        .matches(address, sender)
                }
            }
        if (match != null) {
            tab = HomeTab.INBOX
            destination = HomeDestination.Thread(match.summary.threadId)
        }
        onOpenConversationConsumed()
    }

    BackHandler(enabled = destination != HomeDestination.List) {
        destination = HomeDestination.List
    }

    when (val current = destination) {
        // Sub-destinations render full-screen above the tab shell.
        HomeDestination.Search -> Column {
            TextButton(onClick = { destination = HomeDestination.List }) {
                Text(stringResource(R.string.common_back))
            }
            SearchScreen(
                searchIndexRepository = searchIndexRepository,
                onOpenThread = { destination = HomeDestination.Thread(it) },
            )
        }
        HomeDestination.Trash -> Column {
            TextButton(onClick = { destination = HomeDestination.List }) {
                Text(stringResource(R.string.common_back))
            }
            TrashScreen(trashRepository = trashRepository)
        }
        HomeDestination.Rules -> Column {
            TextButton(onClick = { destination = HomeDestination.List }) {
                Text(stringResource(R.string.common_back))
            }
            RulesScreen(
                systemBlockService = systemBlockService,
                contactProfileRepository = contactProfileRepository,
            )
        }
        HomeDestination.AiCore -> Column {
            TextButton(onClick = { destination = HomeDestination.List }) {
                Text(stringResource(R.string.common_back))
            }
            AiCoreScreen(
                rulePackRepository = rulePackRepository,
                aiCoreInstaller = aiCoreInstaller,
                aiCoreSettingsRepository = aiCoreSettingsRepository,
                aiCoreUpdater = aiCoreUpdater,
                personalProfileRepository = personalProfileRepository,
            )
        }
        HomeDestination.TestMessage -> Column {
            TextButton(onClick = { destination = HomeDestination.List }) {
                Text(stringResource(R.string.common_back))
            }
            TestMessageScreen(
                messageAnalysisRepository = messageAnalysisRepository,
                systemBlockService = systemBlockService,
                personalProfileRepository = personalProfileRepository,
            )
        }
        HomeDestination.Privacy -> Column {
            TextButton(onClick = { destination = HomeDestination.List }) {
                Text(stringResource(R.string.common_back))
            }
            PrivacyScreen(
                onOpenLicenses = {
                    destination = HomeDestination.Licenses
                },
            )
        }
        HomeDestination.Licenses -> Column {
            TextButton(onClick = { destination = HomeDestination.Privacy }) {
                Text(stringResource(R.string.common_back))
            }
            LicensesScreen()
        }
        is HomeDestination.Thread -> ConversationScreen(
            threadId = current.threadId,
            conversationRepository = conversationRepository,
            telephonyRepository = telephonyRepository,
            draftRepository = draftRepository,
            simPreferencesRepository = simPreferencesRepository,
            reactionRepository = reactionRepository,
            scheduledMessageRepository = scheduledMessageRepository,
            messageAnalysisRepository = messageAnalysisRepository,
            contactProfileRepository = contactProfileRepository,
            systemBlockService = systemBlockService,
            onBack = { destination = HomeDestination.List },
        )
        HomeDestination.List -> Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                // UI Override v2 §4.3: surface bar, 1dp border.subtle
                // top divider, 64dp + navigation inset, filled icon +
                // brand.primaryText when active, text.secondary when
                // not, no indicator pill.
                val tokens = MaterialTheme.pakatTokens
                Column {
                    androidx.compose.material3.HorizontalDivider(
                        color = tokens.borderSubtle,
                        thickness = 1.dp,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(tokens.surface)
                            .windowInsetsPadding(
                                androidx.compose.foundation.layout.WindowInsets.navigationBars,
                            )
                            .height(64.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PakatTabItem(
                            selected = tab == HomeTab.INBOX,
                            onClick = { tab = HomeTab.INBOX },
                            filledIcon = Icons.Filled.Inbox,
                            outlinedIcon = Icons.Outlined.Inbox,
                            label = stringResource(R.string.nav_inbox),
                            tokens = tokens,
                        )
                        PakatTabItem(
                            selected = tab == HomeTab.CONTACTS,
                            onClick = { tab = HomeTab.CONTACTS },
                            filledIcon = Icons.Filled.Contacts,
                            outlinedIcon = Icons.Outlined.Contacts,
                            label = stringResource(R.string.contacts_title),
                            tokens = tokens,
                        )
                        PakatTabItem(
                            selected = tab == HomeTab.FILTER,
                            onClick = { tab = HomeTab.FILTER },
                            filledIcon = Icons.Filled.Shield,
                            outlinedIcon = Icons.Outlined.Shield,
                            label = stringResource(R.string.nav_filter),
                            tokens = tokens,
                        )
                        PakatTabItem(
                            selected = tab == HomeTab.SETTINGS,
                            onClick = { tab = HomeTab.SETTINGS },
                            filledIcon = Icons.Filled.Settings,
                            outlinedIcon = Icons.Outlined.Settings,
                            label = stringResource(R.string.settings_title),
                            tokens = tokens,
                        )
                    }
                }
            },
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            ) {
                // §4.3: tab switches crossfade at M.t.fast and each
                // tab's saveable state (scroll, drafts of state)
                // survives switching away and back.
                val stateHolder =
                    androidx.compose.runtime.saveable.rememberSaveableStateHolder()
                val reduced = com.pakat.core.designsystem.theme.LocalPakatReducedMotion.current
                androidx.compose.animation.Crossfade(
                    targetState = tab,
                    animationSpec = androidx.compose.animation.core.tween(
                        durationMillis = if (reduced) 40 else 150,
                        easing = com.pakat.core.designsystem.theme.PakatMotion.easing,
                    ),
                    label = "pakatTabCrossfade",
                ) { currentTab ->
                    stateHolder.SaveableStateProvider(currentTab) {
                        when (currentTab) {
                            HomeTab.INBOX -> ConversationListScreen(
                                conversationRepository = conversationRepository,
                                organisationRepository = organisationRepository,
                                folderRepository = folderRepository,
                                inboxPreferencesRepository = inboxPreferencesRepository,
                                trashRepository = trashRepository,
                                telephonyRepository = telephonyRepository,
                                simPreferencesRepository = simPreferencesRepository,
                                deviceContactsRepository = deviceContactsRepository,
                                onOpenThread = { destination = HomeDestination.Thread(it) },
                                onOpenTrash = { destination = HomeDestination.Trash },
                                onOpenSettings = { tab = HomeTab.SETTINGS },
                                onOpenSearch = { destination = HomeDestination.Search },
                                onOpenContacts = { tab = HomeTab.CONTACTS },
                            )
                            HomeTab.CONTACTS -> ContactsScreen(
                                deviceContactsRepository = deviceContactsRepository,
                                contactProfileRepository = contactProfileRepository,
                            )
                            HomeTab.FILTER -> SmartFilterScreen(
                                onOpenTestMessage = { destination = HomeDestination.TestMessage },
                                onOpenPrivacy = { destination = HomeDestination.Privacy },
                                onOpenAiCore = { destination = HomeDestination.AiCore },
                                onOpenRules = { destination = HomeDestination.Rules },
                                systemBlockService = systemBlockService,
                                contactProfileRepository = contactProfileRepository,
                                aiCoreInstaller = aiCoreInstaller,
                                aiCoreSettingsRepository = aiCoreSettingsRepository,
                                protectionGate = protectionGate,
                                rulePackRepository = rulePackRepository,
                            )
                            HomeTab.SETTINGS -> SettingsScreen(
                                appearance = appearance,
                                reactionRepository = reactionRepository,
                                notificationPreferencesRepository = notificationPreferencesRepository,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** One §4.3 bottom-bar item: 24dp icon over a Caption label. */
@androidx.compose.runtime.Composable
private fun androidx.compose.foundation.layout.RowScope.PakatTabItem(
    selected: Boolean,
    onClick: () -> Unit,
    filledIcon: androidx.compose.ui.graphics.vector.ImageVector,
    outlinedIcon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tokens: com.pakat.core.designsystem.theme.PakatTokens,
) {
    NavigationBarItem(
        selected = selected,
        onClick = onClick,
        icon = {
            Icon(
                imageVector = if (selected) filledIcon else outlinedIcon,
                contentDescription = label,
                modifier = Modifier.size(24.dp),
            )
        },
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
            )
        },
        colors = NavigationBarItemDefaults.colors(
            indicatorColor = androidx.compose.ui.graphics.Color.Transparent,
            selectedIconColor = tokens.brandPrimaryText,
            selectedTextColor = tokens.brandPrimaryText,
            unselectedIconColor = tokens.textSecondary,
            unselectedTextColor = tokens.textSecondary,
        ),
    )
}
