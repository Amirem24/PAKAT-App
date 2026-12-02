package com.pakat.core.data.conversation

import com.pakat.core.data.db.DbSession
import com.pakat.core.domain.model.Conversation
import com.pakat.core.domain.repository.ConversationRepository
import com.pakat.core.domain.repository.TelephonyRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/**
 * [ConversationRepository]: Provider conversation summaries merged with
 * the ThreadMetadata overlay. The overlay read goes through [DbSession]
 * and fails soft — with the DB unhealthy the list still renders, with
 * default overlays (the Provider is the truth, §7.1).
 */
class ConversationRepositoryImpl(
    private val telephonyRepository: TelephonyRepository,
    private val session: DbSession,
    private val deviceContactsRepository:
        com.pakat.core.domain.repository.DeviceContactsRepository? = null,
) : ConversationRepository {

    override suspend fun listConversations(): List<Conversation> =
        listConversations(Int.MAX_VALUE)

    override suspend fun listConversations(limit: Int): List<Conversation> =
        coroutineScope {
            // The Provider scan and the DB open + overlay read are
            // independent; running them one after another made the cold
            // list wait for both in series (owner report, 2026-11-29).
            val summariesDeferred = async {
                telephonyRepository.listConversations(limit)
            }
            val overlaysDeferred = async {
                session.awaitDatabase()?.threadMetadataDao()?.getAll()
                    ?.associateBy { it.threadId }
                    .orEmpty()
            }
            // §10 name sources, also concurrent and fail-soft: PAKAT
            // profile aliases (DB) win over device contact names.
            val profilesDeferred = async {
                runCatching {
                    session.awaitDatabase()?.contactProfileDao()?.getAll()
                }.getOrNull().orEmpty()
            }
            val deviceContactsDeferred = async {
                runCatching {
                    deviceContactsRepository?.listContacts()
                }.getOrNull().orEmpty()
            }
            // Threads with a manually quarantined message (§7.2) —
            // feeds the Categorized inbox's quarantine section for real.
            val quarantinedThreadsDeferred = async {
                runCatching {
                    session.awaitDatabase()?.messageMetadataDao()
                        ?.quarantinedThreadIds()?.toSet()
                }.getOrNull().orEmpty()
            }
            var summaries = summariesDeferred.await()
            val overlays = overlaysDeferred.await()
            // Issue #108: a pinned thread older than the loaded page
            // must not vanish from the Inbox — fetch its summary
            // directly and merge it in. Pinned counts are small, so
            // the per-thread lookups stay bounded.
            val missingPinned = overlays.values
                .filter { it.pinned }
                .map { it.threadId }
                .filter { pinnedId -> summaries.none { it.threadId == pinnedId } }
            if (missingPinned.isNotEmpty()) {
                val extra = missingPinned.mapNotNull { pinnedId ->
                    runCatching {
                        telephonyRepository.conversationSummary(pinnedId)
                    }.getOrNull()
                }
                if (extra.isNotEmpty()) summaries = summaries + extra
            }
            // Strongest stored verdict per thread (Advisory badges) —
            // one batched query over the visible thread ids.
            val threadVerdicts = runCatching {
                val ids = summaries.map { it.threadId }
                if (ids.isEmpty()) {
                    emptyMap()
                } else {
                    session.awaitDatabase()?.messageMetadataDao()
                        ?.verdictRowsForThreads(ids)
                        ?.groupBy { it.threadId }
                        ?.mapValues { (_, rows) ->
                            rows.maxByOrNull { it.riskScore ?: 0.0 }
                        }
                        ?: emptyMap()
                }
            }.getOrNull().orEmpty()
            val profiles = profilesDeferred.await()
            val deviceContacts = deviceContactsDeferred.await()
            val quarantinedThreads = quarantinedThreadsDeferred.await()
            summaries.map { summary ->
                val overlay = overlays[summary.threadId]
                val contactName = if (
                    overlay?.customTitle.isNullOrBlank() && summary.addresses.size == 1
                ) {
                    val address = summary.addresses.single()
                    val alias = profiles.firstOrNull { profile ->
                        com.pakat.core.domain.model.AddressMatch
                            .matches(profile.address, address)
                    }?.alias?.takeIf { it.isNotBlank() }
                    alias ?: deviceContacts.firstOrNull { contact ->
                        contact.numbers.any { number ->
                            com.pakat.core.domain.model.AddressMatch
                                .matches(number, address)
                        }
                    }?.displayName?.takeIf { it.isNotBlank() }
                } else {
                    null
                }
                Conversation(
                    summary = summary,
                    pinned = overlay?.pinned ?: false,
                    archived = overlay?.archived ?: false,
                    muted = overlay?.muted ?: false,
                    folderId = overlay?.folderId,
                    customTitle = overlay?.customTitle,
                    simSubscriptionId = overlay?.simSubscriptionId,
                    contactName = contactName,
                    hasQuarantinedMessages = summary.threadId in quarantinedThreads,
                    verdictCategory = threadVerdicts[summary.threadId]
                        ?.aiCategory?.let {
                            runCatching {
                                com.pakat.core.domain.model.MessageCategory.valueOf(it)
                            }.getOrNull()
                        },
                    verdictRisk = threadVerdicts[summary.threadId]
                        ?.riskScore ?: 0.0,
                )
            }
        }

    override suspend fun quarantinedMessageCount(): Int =
        runCatching {
            session.awaitDatabase()?.messageMetadataDao()?.countQuarantined() ?: 0
        }.getOrDefault(0)

    override suspend fun isMutedForAddress(address: String): Boolean =
        listConversations().firstOrNull { conversation ->
            conversation.summary.addresses.any {
                com.pakat.core.domain.model.AddressMatch.matches(it, address)
            }
        }?.muted ?: false
}
