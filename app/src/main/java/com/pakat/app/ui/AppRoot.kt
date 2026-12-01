package com.pakat.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
 *                            conversation → composer; diagnostics one tap away)
 *  - anything else         → role gate screen (explainer only — no provider access)
 */
@Composable
fun AppRoot(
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
    data object Diagnostics : HomeDestination
    data object Trash : HomeDestination
    data object Settings : HomeDestination
    data object Search : HomeDestination
    data object Contacts : HomeDestination
}

@Composable
private fun HomeRoot(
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
    personalProfileRepository:
        com.pakat.core.domain.repository.PersonalProfileRepository,
    openConversationSender: String? = null,
    onOpenConversationConsumed: () -> Unit = {},
) {
    var destination by remember { mutableStateOf<HomeDestination>(HomeDestination.List) }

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
            destination = HomeDestination.Thread(match.summary.threadId)
        }
        onOpenConversationConsumed()
    }

    BackHandler(enabled = destination != HomeDestination.List) {
        destination = HomeDestination.List
    }

    when (val current = destination) {
        HomeDestination.List -> ConversationListScreen(
            conversationRepository = conversationRepository,
            organisationRepository = organisationRepository,
            folderRepository = folderRepository,
            inboxPreferencesRepository = inboxPreferencesRepository,
            trashRepository = trashRepository,
            onOpenThread = { destination = HomeDestination.Thread(it) },
            onOpenDiagnostics = { destination = HomeDestination.Diagnostics },
            onOpenTrash = { destination = HomeDestination.Trash },
            onOpenSettings = { destination = HomeDestination.Settings },
            onOpenSearch = { destination = HomeDestination.Search },
            onOpenContacts = { destination = HomeDestination.Contacts },
        )
        HomeDestination.Contacts -> Column {
            TextButton(onClick = { destination = HomeDestination.List }) {
                Text(stringResource(R.string.common_back))
            }
            ContactsScreen(
                deviceContactsRepository = deviceContactsRepository,
                contactProfileRepository = contactProfileRepository,
            )
        }
        HomeDestination.Search -> Column {
            TextButton(onClick = { destination = HomeDestination.List }) {
                Text(stringResource(R.string.common_back))
            }
            SearchScreen(
                searchIndexRepository = searchIndexRepository,
                onOpenThread = { destination = HomeDestination.Thread(it) },
            )
        }
        HomeDestination.Settings -> Column {
            TextButton(onClick = { destination = HomeDestination.List }) {
                Text(stringResource(R.string.common_back))
            }
            SettingsScreen(
                reactionRepository = reactionRepository,
                notificationPreferencesRepository = notificationPreferencesRepository,
                rulePackRepository = rulePackRepository,
                aiCoreInstaller = aiCoreInstaller,
                aiCoreSettingsRepository = aiCoreSettingsRepository,
                aiCoreUpdater = aiCoreUpdater,
                protectionGate = protectionGate,
                personalProfileRepository = personalProfileRepository,
            )
        }
        HomeDestination.Trash -> Column {
            TextButton(onClick = { destination = HomeDestination.List }) {
                Text(stringResource(R.string.common_back))
            }
            TrashScreen(trashRepository = trashRepository)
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
            onBack = { destination = HomeDestination.List },
        )
        HomeDestination.Diagnostics -> Column {
            TextButton(onClick = { destination = HomeDestination.List }) {
                Text(stringResource(R.string.common_back))
            }
            DiagnosticsScreen(telephonyRepository = telephonyRepository)
        }
    }
}
