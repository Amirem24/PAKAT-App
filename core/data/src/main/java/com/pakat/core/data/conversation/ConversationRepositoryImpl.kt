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
) : ConversationRepository {

    override suspend fun listConversations(): List<Conversation> =
        coroutineScope {
            // The Provider scan and the DB open + overlay read are
            // independent; running them one after another made the cold
            // list wait for both in series (owner report, 2026-11-29).
            val summariesDeferred = async {
                telephonyRepository.listConversations()
            }
            val overlaysDeferred = async {
                session.awaitDatabase()?.threadMetadataDao()?.getAll()
                    ?.associateBy { it.threadId }
                    .orEmpty()
            }
            val summaries = summariesDeferred.await()
            val overlays = overlaysDeferred.await()
            summaries.map { summary ->
                val overlay = overlays[summary.threadId]
                Conversation(
                    summary = summary,
                    pinned = overlay?.pinned ?: false,
                    archived = overlay?.archived ?: false,
                    muted = overlay?.muted ?: false,
                    folderId = overlay?.folderId,
                    customTitle = overlay?.customTitle,
                    simSubscriptionId = overlay?.simSubscriptionId,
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
