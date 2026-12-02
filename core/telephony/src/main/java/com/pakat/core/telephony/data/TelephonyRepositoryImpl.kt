package com.pakat.core.telephony.data

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.provider.BaseColumns
import android.provider.Telephony
import com.pakat.core.domain.model.IncomingSms
import com.pakat.core.domain.model.IndexableMessage
import com.pakat.core.domain.model.InsertOutcome
import com.pakat.core.domain.model.ProviderMessage
import com.pakat.core.domain.model.ProviderStats
import com.pakat.core.domain.model.SimInfo
import com.pakat.core.domain.repository.TelephonyRepository
import com.pakat.core.telephony.provider.ProviderAccessAudit
import com.pakat.core.telephony.sms.DuplicateHeuristic
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * ContentResolver-backed [TelephonyRepository]. All Provider operations run
 * on [Dispatchers.IO] (spec 01 §4.3: no long work on the main thread) and
 * record into [ProviderAccessAudit] exactly once at entry — the M0
 * zero-access-before-role proof (criterion 4) counts these.
 */
@Singleton
class TelephonyRepositoryImpl @Inject constructor(
    @ApplicationContext context: Context,
) : TelephonyRepository {

    private val appContext: Context = context.applicationContext
    private val resolver: ContentResolver = context.contentResolver

    override suspend fun insertReceivedSms(sms: IncomingSms): InsertOutcome =
        insertReceivedSmsDetailed(sms).outcome

    override suspend fun insertReceivedSmsDetailed(
        sms: IncomingSms,
    ): com.pakat.core.domain.model.InsertResult =
        withContext(Dispatchers.IO) {
            ProviderAccessAudit.record("TelephonyRepository.insertReceivedSms")
            if (isLikelyDuplicate(sms)) {
                return@withContext com.pakat.core.domain.model.InsertResult(
                    InsertOutcome.DUPLICATE,
                )
            }
            val values = ContentValues().apply {
                put(Telephony.Sms.ADDRESS, sms.sender)
                put(Telephony.Sms.BODY, sms.body)
                put(Telephony.Sms.DATE, sms.timestampMillis)
                put(Telephony.Sms.READ, 0)
                put(Telephony.Sms.SEEN, 0)
                put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_INBOX)
                sms.subscriptionId?.let { put(Telephony.Sms.SUBSCRIPTION_ID, it) }
            }
            val uri = runCatching {
                resolver.insert(Telephony.Sms.Inbox.CONTENT_URI, values)
            }.getOrNull()
            if (uri != null) {
                com.pakat.core.domain.model.InsertResult(
                    InsertOutcome.INSERTED,
                    uri.lastPathSegment?.toLongOrNull(),
                )
            } else {
                com.pakat.core.domain.model.InsertResult(InsertOutcome.FAILED)
            }
        }

    override suspend fun providerStats(): ProviderStats = withContext(Dispatchers.IO) {
        try {
            ProviderAccessAudit.record("TelephonyRepository.providerStats")
            ProviderStats(
                queryOk = true,
                totalSms = count(Telephony.Sms.CONTENT_URI),
                inboxSms = count(Telephony.Sms.Inbox.CONTENT_URI),
            )
        } catch (t: Throwable) {
            ProviderStats(
                queryOk = false,
                totalSms = -1,
                inboxSms = -1,
                error = t.message ?: t.javaClass.simpleName,
            )
        }
    }

    /**
     * Conservative duplicate detection over the most recent Provider rows
     * for this sender (spec 01 §6.1.3), decided by [DuplicateHeuristic]:
     * exact sender + body + subscription + service-centre timestamp. On any
     * ambiguity the row is NOT a duplicate — an uncertain match must never
     * suppress a new message. Independent of Room by design.
     */
    private fun isLikelyDuplicate(sms: IncomingSms): Boolean {
        val selection = "${Telephony.Sms.ADDRESS}=? AND ${Telephony.Sms.TYPE}=?"
        val selectionArgs = arrayOf(sms.sender, Telephony.Sms.MESSAGE_TYPE_INBOX.toString())
        val cursor = resolver.query(
            Telephony.Sms.Inbox.CONTENT_URI,
            PROJECTION_FINGERPRINT,
            selection,
            selectionArgs,
            "${Telephony.Sms.DATE} DESC",
        ) ?: return false

        val incoming = DuplicateHeuristic.RowFingerprint(
            sender = sms.sender,
            body = sms.body,
            timestampMillis = sms.timestampMillis,
            subscriptionId = sms.subscriptionId,
        )
        cursor.use {
            var checked = 0
            while (it.moveToNext() && checked < RECENT_ROW_SCAN_LIMIT) {
                checked++
                val existing = DuplicateHeuristic.RowFingerprint(
                    sender = sms.sender,
                    body = it.getString(0) ?: continue,
                    timestampMillis = it.getLong(1),
                    subscriptionId = if (it.isNull(2)) null else it.getInt(2),
                )
                if (DuplicateHeuristic.isDuplicate(existing, incoming)) return true
            }
        }
        return false
    }

    override suspend fun listRecentMessages(limit: Int): List<ProviderMessage> =
        withContext(Dispatchers.IO) {
            ProviderAccessAudit.record("TelephonyRepository.listRecentMessages")
            val projection = arrayOf(
                BaseColumns._ID,
                Telephony.Sms.ADDRESS,
                Telephony.Sms.BODY,
                Telephony.Sms.DATE,
                Telephony.Sms.SUBSCRIPTION_ID,
            )
            val messages = mutableListOf<ProviderMessage>()
            resolver.query(
                Telephony.Sms.Inbox.CONTENT_URI,
                projection,
                null,
                null,
                "${Telephony.Sms.DATE} DESC",
            )?.use { cursor ->
                while (cursor.moveToNext() && messages.size < limit) {
                    messages += ProviderMessage(
                        providerId = cursor.getLong(0),
                        sender = cursor.getString(1) ?: "",
                        body = cursor.getString(2) ?: "",
                        timestampMillis = cursor.getLong(3),
                        subscriptionId = if (cursor.isNull(4)) null else cursor.getInt(4),
                    )
                }
            }
            messages
        }

    override suspend fun messageForFeedback(
        providerId: Long,
    ): com.pakat.core.domain.model.AnalysisCandidate? =
        withContext(Dispatchers.IO) {
            ProviderAccessAudit.record("TelephonyRepository.messageForFeedback")
            runCatching {
                resolver.query(
                    Telephony.Sms.CONTENT_URI,
                    arrayOf(
                        BaseColumns._ID,
                        Telephony.Sms.THREAD_ID,
                        Telephony.Sms.ADDRESS,
                        Telephony.Sms.BODY,
                        Telephony.Sms.DATE,
                    ),
                    "${BaseColumns._ID} = ?",
                    arrayOf(providerId.toString()),
                    null,
                )?.use { cursor ->
                    if (!cursor.moveToFirst()) return@runCatching null
                    com.pakat.core.domain.model.AnalysisCandidate(
                        providerId = cursor.getLong(0),
                        transportType = "SMS",
                        threadId = cursor.getLong(1),
                        address = cursor.getString(2) ?: "",
                        body = cursor.getString(3) ?: "",
                        timestampMillis = cursor.getLong(4),
                    )
                }
            }.getOrNull()
        }

    override suspend fun listMessagesForAnalysis(
        limit: Int,
    ): List<com.pakat.core.domain.model.AnalysisCandidate> =
        withContext(Dispatchers.IO) {
            ProviderAccessAudit.record("TelephonyRepository.listMessagesForAnalysis")
            val candidates = mutableListOf<com.pakat.core.domain.model.AnalysisCandidate>()
            // SMS: full bodies straight from the Provider.
            runCatching {
                resolver.query(
                    Telephony.Sms.CONTENT_URI,
                    arrayOf(
                        BaseColumns._ID,
                        Telephony.Sms.THREAD_ID,
                        Telephony.Sms.ADDRESS,
                        Telephony.Sms.BODY,
                        Telephony.Sms.DATE,
                    ),
                    null,
                    null,
                    "${Telephony.Sms.DATE} DESC",
                )?.use { cursor ->
                    while (cursor.moveToNext() && candidates.size < limit) {
                        candidates += com.pakat.core.domain.model.AnalysisCandidate(
                            providerId = cursor.getLong(0),
                            transportType = "SMS",
                            threadId = cursor.getLong(1),
                            address = cursor.getString(2) ?: "",
                            body = cursor.getString(3) ?: "",
                            timestampMillis = cursor.getLong(4),
                        )
                    }
                }
            }
            // MMS: subject + text parts via the preview reader
            // (labels/warnings only for MMS in v1, §8.3.7).
            runCatching {
                resolver.query(
                    Telephony.Mms.CONTENT_URI,
                    arrayOf(
                        BaseColumns._ID,
                        Telephony.Mms.THREAD_ID,
                        Telephony.Mms.DATE,
                        Telephony.Mms.SUBJECT,
                    ),
                    null,
                    null,
                    "${Telephony.Mms.DATE} DESC",
                )?.use { cursor ->
                    var scanned = 0
                    while (cursor.moveToNext() && scanned < MMS_ANALYSIS_SCAN_LIMIT) {
                        scanned++
                        val id = cursor.getLong(0)
                        val uri = android.content.ContentUris.withAppendedId(
                            Telephony.Mms.CONTENT_URI,
                            id,
                        )
                        val preview =
                            com.pakat.core.telephony.telephony.MmsPreviewReader
                                .read(appContext, uri)
                        val subject = cursor.getString(3)?.takeIf { it.isNotBlank() }
                        val text = preview?.text?.takeIf { it.isNotBlank() }
                        val body = listOfNotNull(subject, text)
                            .joinToString("\n")
                        if (body.isBlank()) continue
                        candidates += com.pakat.core.domain.model.AnalysisCandidate(
                            providerId = id,
                            transportType = "MMS",
                            threadId = cursor.getLong(1),
                            address = preview?.sender ?: "",
                            body = body,
                            timestampMillis = cursor.getLong(2) * 1000L,
                        )
                    }
                }
            }
            candidates.sortedByDescending { it.timestampMillis }.take(limit)
        }

    override suspend fun listSmsForSearchIndex(limit: Int): List<IndexableMessage> =
        withContext(Dispatchers.IO) {
            ProviderAccessAudit.record("TelephonyRepository.listSmsForSearchIndex")
            val projection = arrayOf(
                BaseColumns._ID,
                Telephony.Sms.THREAD_ID,
                Telephony.Sms.ADDRESS,
                Telephony.Sms.BODY,
                Telephony.Sms.DATE,
            )
            val messages = mutableListOf<IndexableMessage>()
            runCatching {
                resolver.query(
                    Telephony.Sms.CONTENT_URI,
                    projection,
                    null,
                    null,
                    "${Telephony.Sms.DATE} DESC",
                )?.use { cursor ->
                    while (cursor.moveToNext() && messages.size < limit) {
                        messages += IndexableMessage(
                            providerId = cursor.getLong(0),
                            threadId = cursor.getLong(1),
                            address = cursor.getString(2) ?: "",
                            body = cursor.getString(3) ?: "",
                            timestampMillis = cursor.getLong(4),
                        )
                    }
                }
            }
            messages
        }

    override suspend fun markConversationRead(sender: String): Int =
        withContext(Dispatchers.IO) {
            ProviderAccessAudit.record("TelephonyRepository.markConversationRead")
            val values = ContentValues().apply {
                put(Telephony.Sms.READ, 1)
                put(Telephony.Sms.SEEN, 1)
            }
            runCatching {
                resolver.update(
                    Telephony.Sms.Inbox.CONTENT_URI,
                    values,
                    "${Telephony.Sms.ADDRESS}=? AND ${Telephony.Sms.READ}=?",
                    arrayOf(sender, "0"),
                )
            }.getOrDefault(0)
        }

    override suspend fun listConversations(): List<com.pakat.core.domain.model.ConversationSummary> =
        listConversations(Int.MAX_VALUE)

    override suspend fun listConversations(
        limit: Int,
    ): List<com.pakat.core.domain.model.ConversationSummary> =
        withContext(Dispatchers.IO) {
            ProviderAccessAudit.record("TelephonyRepository.listConversations")
            val fromThreads = runCatching { queryThreads(limit) }.getOrDefault(emptyList())
            if (fromThreads.isNotEmpty()) return@withContext fromThreads
            // Fallback for OEM stacks whose Threads provider serves no
            // rows to a third-party SMS app (seen on device, HyperOS 3:
            // the list rendered empty while the sms table itself read
            // fine — the same table the diagnostics card reads). Derive
            // the list from recent SMS rows instead. MMS-only threads
            // are not in the sms table and are missed by the fallback.
            runCatching { deriveConversationsFromSms(limit) }.getOrDefault(emptyList())
        }

    /**
     * The whole canonical-address book in ONE query (id → address), or an
     * empty map when the stack will not serve the base URI — callers then
     * fall back to the per-id lookups [queryThreads] always did. (Was:
     * one provider query per recipient id, on every list load.)
     */
    private fun canonicalAddressBook(): Map<Long, String> = runCatching {
        val book = mutableMapOf<Long, String>()
        resolver.query(
            android.net.Uri.parse("content://mms-sms/canonical-addresses"),
            arrayOf("_id", "address"),
            null, null, null,
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                cursor.getString(1)?.takeIf { it.isNotBlank() }
                    ?.let { book[cursor.getLong(0)] = it }
            }
        }
        book
    }.getOrDefault(emptyMap())

    private fun queryThreads(limit: Int): List<com.pakat.core.domain.model.ConversationSummary> {
        val addressCache = canonicalAddressBook().toMutableMap()
        val summaries = mutableListOf<com.pakat.core.domain.model.ConversationSummary>()
        resolver.query(
            Telephony.Threads.CONTENT_URI,
            arrayOf(
                Telephony.Threads._ID,
                Telephony.Threads.DATE,
                Telephony.Threads.MESSAGE_COUNT,
                Telephony.Threads.RECIPIENT_IDS,
                Telephony.Threads.SNIPPET,
                Telephony.Threads.READ,
            ),
            null, null,
            "${Telephony.Threads.DATE} DESC",
        )?.use { cursor ->
            while (cursor.moveToNext() && summaries.size < limit) {
                val recipientIds = cursor.getString(3)
                    ?.split(' ')
                    ?.mapNotNull { it.toLongOrNull() }
                    .orEmpty()
                summaries += com.pakat.core.domain.model.ConversationSummary(
                    threadId = cursor.getLong(0),
                    addresses = recipientIds.mapNotNull { id ->
                        addressCache.getOrPut(id) { canonicalAddress(id).orEmpty() }
                            .takeIf { it.isNotBlank() }
                    },
                    snippet = cursor.getString(4).orEmpty(),
                    timestampMillis = cursor.getLong(1),
                    messageCount = cursor.getInt(2),
                    // Threads.READ is 1 only when everything is read.
                    hasUnread = cursor.getInt(5) == 0,
                )
            }
        }
        return summaries
    }

    /** Conversation list derived from the sms table (see listConversations). */
    private fun deriveConversationsFromSms(limit: Int): List<com.pakat.core.domain.model.ConversationSummary> {
        class Acc(
            val snippet: String,
            val timestampMillis: Long,
            var messageCount: Int = 0,
            var hasUnread: Boolean = false,
            val addresses: LinkedHashSet<String> = linkedSetOf(),
        )

        val byThread = LinkedHashMap<Long, Acc>()
        resolver.query(
            Telephony.Sms.CONTENT_URI,
            arrayOf(
                Telephony.Sms.THREAD_ID,
                Telephony.Sms.ADDRESS,
                Telephony.Sms.BODY,
                Telephony.Sms.DATE,
                Telephony.Sms.READ,
                Telephony.Sms.TYPE,
            ),
            null, null,
            "${Telephony.Sms.DATE} DESC",
        )?.use { cursor ->
            var scanned = 0
            while (cursor.moveToNext() && scanned < MAX_FALLBACK_SCAN_ROWS) {
                scanned++
                val threadId = cursor.getLong(0)
                if (threadId <= 0) continue
                // Issue #108: once the page holds [limit] threads,
                // later rows of NEW threads are skipped; rows of
                // already-collected threads still add counts/unread.
                if (threadId !in byThread && byThread.size >= limit) continue
                // Rows arrive newest-first: the first row of a thread is
                // its snippet/timestamp; later rows only add counts,
                // unread state and further (group) addresses.
                val acc = byThread.getOrPut(threadId) {
                    Acc(
                        snippet = cursor.getString(2).orEmpty(),
                        timestampMillis = cursor.getLong(3),
                    )
                }
                acc.messageCount++
                if (cursor.getInt(4) == 0 &&
                    cursor.getInt(5) == Telephony.Sms.MESSAGE_TYPE_INBOX
                ) {
                    acc.hasUnread = true
                }
                cursor.getString(1)?.takeIf { it.isNotBlank() }?.let { acc.addresses += it }
            }
        }
        return byThread.map { (threadId, acc) ->
            com.pakat.core.domain.model.ConversationSummary(
                threadId = threadId,
                addresses = acc.addresses.toList(),
                snippet = acc.snippet,
                timestampMillis = acc.timestampMillis,
                messageCount = acc.messageCount,
                hasUnread = acc.hasUnread,
            )
        }
    }

    override suspend fun conversationSummary(
        threadId: Long,
    ): com.pakat.core.domain.model.ConversationSummary? =
        withContext(Dispatchers.IO) {
            runCatching { queryThread(threadId) }.getOrNull()
                ?: runCatching { deriveConversationFromSms(threadId) }.getOrNull()
        }

    /** One Threads row by id (issue #108 pinned-thread lookup). */
    private fun queryThread(
        threadId: Long,
    ): com.pakat.core.domain.model.ConversationSummary? {
        val addressCache = canonicalAddressBook().toMutableMap()
        var result: com.pakat.core.domain.model.ConversationSummary? = null
        resolver.query(
            Telephony.Threads.CONTENT_URI,
            arrayOf(
                Telephony.Threads._ID,
                Telephony.Threads.DATE,
                Telephony.Threads.MESSAGE_COUNT,
                Telephony.Threads.RECIPIENT_IDS,
                Telephony.Threads.SNIPPET,
                Telephony.Threads.READ,
            ),
            "${Telephony.Threads._ID}=?",
            arrayOf(threadId.toString()),
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val recipientIds = cursor.getString(3)
                    ?.split(' ')
                    ?.mapNotNull { it.toLongOrNull() }
                    .orEmpty()
                result = com.pakat.core.domain.model.ConversationSummary(
                    threadId = cursor.getLong(0),
                    addresses = recipientIds.mapNotNull { id ->
                        addressCache.getOrPut(id) { canonicalAddress(id).orEmpty() }
                            .takeIf { it.isNotBlank() }
                    },
                    snippet = cursor.getString(4).orEmpty(),
                    timestampMillis = cursor.getLong(1),
                    messageCount = cursor.getInt(2),
                    hasUnread = cursor.getInt(5) == 0,
                )
            }
        }
        return result
    }

    /** One conversation derived from the sms table (fallback stacks). */
    private fun deriveConversationFromSms(
        threadId: Long,
    ): com.pakat.core.domain.model.ConversationSummary? {
        var snippet: String? = null
        var timestampMillis = 0L
        var messageCount = 0
        var hasUnread = false
        val addresses = linkedSetOf<String>()
        resolver.query(
            Telephony.Sms.CONTENT_URI,
            arrayOf(
                Telephony.Sms.ADDRESS,
                Telephony.Sms.BODY,
                Telephony.Sms.DATE,
                Telephony.Sms.READ,
                Telephony.Sms.TYPE,
            ),
            "${Telephony.Sms.THREAD_ID}=?",
            arrayOf(threadId.toString()),
            "${Telephony.Sms.DATE} DESC",
        )?.use { cursor ->
            var scanned = 0
            while (cursor.moveToNext() && scanned < MAX_FALLBACK_SCAN_ROWS) {
                scanned++
                if (snippet == null) {
                    snippet = cursor.getString(1).orEmpty()
                    timestampMillis = cursor.getLong(2)
                }
                messageCount++
                if (cursor.getInt(3) == 0 &&
                    cursor.getInt(4) == Telephony.Sms.MESSAGE_TYPE_INBOX
                ) {
                    hasUnread = true
                }
                cursor.getString(0)?.takeIf { it.isNotBlank() }?.let { addresses += it }
            }
        }
        if (messageCount == 0) return null
        return com.pakat.core.domain.model.ConversationSummary(
            threadId = threadId,
            addresses = addresses.toList(),
            snippet = snippet.orEmpty(),
            timestampMillis = timestampMillis,
            messageCount = messageCount,
            hasUnread = hasUnread,
        )
    }

    override suspend fun listThreadMessages(
        threadId: Long,
        limit: Int,
    ): List<com.pakat.core.domain.model.ThreadMessage> =
        withContext(Dispatchers.IO) {
            ProviderAccessAudit.record("TelephonyRepository.listThreadMessages")
            runCatching {
                val messages = mutableListOf<com.pakat.core.domain.model.ThreadMessage>()
                val threadUri = android.net.Uri.parse("content://mms-sms/conversations/$threadId")
                resolver.query(
                    threadUri,
                    arrayOf(
                        Telephony.Sms._ID,
                        "transport_type",
                        Telephony.Sms.ADDRESS,
                        Telephony.Sms.BODY,
                        Telephony.Sms.DATE,
                        Telephony.Sms.TYPE,
                        "sub_id",
                        "sub", // MMS subject column in the unified view
                        "msg_box",
                    ),
                    null, null,
                    "${Telephony.Sms.DATE} DESC",
                )?.use { cursor ->
                    while (cursor.moveToNext() && messages.size < limit) {
                        val transport = cursor.getString(1) ?: "sms"
                        val isMms = transport == "mms"
                        // The unified view carries SMS dates in millis and
                        // MMS dates in seconds — normalise on transport.
                        val rawDate = cursor.getLong(4)
                        val typeOrBox = if (isMms) cursor.getInt(8) else cursor.getInt(5)
                        messages += com.pakat.core.domain.model.ThreadMessage(
                            id = cursor.getLong(0),
                            transport = transport,
                            address = cursor.getString(2).orEmpty(),
                            body = if (isMms) {
                                cursor.getString(7)?.takeIf { it.isNotBlank() } ?: ""
                            } else {
                                cursor.getString(3).orEmpty()
                            },
                            timestampMillis = if (isMms) rawDate * 1000L else rawDate,
                            // SMS type 1 and MMS msg_box 1 both mean inbox.
                            outgoing = typeOrBox != 1,
                            subscriptionId = cursor.getInt(6).takeIf { it > 0 },
                        )
                    }
                }
                messages.reversed() // queried newest-first; UI wants oldest first
            }.getOrDefault(emptyList())
        }

    override suspend fun listThreadForSnapshot(
        threadId: Long,
    ): List<com.pakat.core.domain.model.SnapshotMessage> =
        withContext(Dispatchers.IO) {
            ProviderAccessAudit.record("TelephonyRepository.listThreadForSnapshot")
            runCatching {
                val messages = mutableListOf<com.pakat.core.domain.model.SnapshotMessage>()
                val threadUri = android.net.Uri.parse("content://mms-sms/conversations/$threadId")
                resolver.query(
                    threadUri,
                    arrayOf(
                        Telephony.Sms._ID,
                        "transport_type",
                        Telephony.Sms.ADDRESS,
                        Telephony.Sms.BODY,
                        Telephony.Sms.DATE,
                        Telephony.Sms.TYPE,
                        "sub_id",
                        "sub",
                        "msg_box",
                        Telephony.Sms.READ,
                    ),
                    null, null,
                    "${Telephony.Sms.DATE} ASC",
                )?.use { cursor ->
                    while (cursor.moveToNext()) {
                        val transport = cursor.getString(1) ?: "sms"
                        val isMms = transport == "mms"
                        val rawDate = cursor.getLong(4)
                        val typeOrBox = if (isMms) cursor.getInt(8) else cursor.getInt(5)
                        messages += com.pakat.core.domain.model.SnapshotMessage(
                            providerId = cursor.getLong(0),
                            transport = transport,
                            address = cursor.getString(2).orEmpty(),
                            body = if (isMms) {
                                cursor.getString(7)?.takeIf { it.isNotBlank() } ?: ""
                            } else {
                                cursor.getString(3).orEmpty()
                            },
                            timestampMillis = if (isMms) rawDate * 1000L else rawDate,
                            read = cursor.getInt(9) != 0,
                            outgoing = typeOrBox != 1,
                            subscriptionId = cursor.getInt(6).takeIf { it > 0 },
                        )
                    }
                }
                messages
            }.getOrDefault(emptyList())
        }

    override suspend fun deleteThread(threadId: Long): Boolean =
        withContext(Dispatchers.IO) {
            ProviderAccessAudit.record("TelephonyRepository.deleteThread")
            runCatching {
                resolver.delete(
                    Telephony.Sms.CONTENT_URI,
                    "${Telephony.Sms.THREAD_ID}=?",
                    arrayOf(threadId.toString()),
                )
                resolver.delete(
                    android.net.Uri.parse("content://mms"),
                    "thread_id=?",
                    arrayOf(threadId.toString()),
                )
                true
            }.getOrDefault(false)
        }

    override suspend fun insertRestoredSms(
        message: com.pakat.core.domain.model.SnapshotMessage,
    ): Boolean = withContext(Dispatchers.IO) {
        ProviderAccessAudit.record("TelephonyRepository.insertRestoredSms")
        runCatching {
            val values = ContentValues().apply {
                put(Telephony.Sms.ADDRESS, message.address)
                put(Telephony.Sms.BODY, message.body)
                put(Telephony.Sms.DATE, message.timestampMillis)
                put(Telephony.Sms.READ, if (message.read) 1 else 0)
                put(Telephony.Sms.SEEN, 1)
                put(
                    Telephony.Sms.TYPE,
                    if (message.outgoing) {
                        Telephony.Sms.MESSAGE_TYPE_SENT
                    } else {
                        Telephony.Sms.MESSAGE_TYPE_INBOX
                    },
                )
                message.subscriptionId?.let { put(Telephony.Sms.SUBSCRIPTION_ID, it) }
            }
            val uri = if (message.outgoing) {
                Telephony.Sms.Sent.CONTENT_URI
            } else {
                Telephony.Sms.Inbox.CONTENT_URI
            }
            resolver.insert(uri, values) != null
        }.getOrDefault(false)
    }

    override suspend fun messageExists(
        address: String,
        body: String,
        timestampMillis: Long,
    ): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            resolver.query(
                Telephony.Sms.CONTENT_URI,
                arrayOf(Telephony.Sms.BODY),
                "${Telephony.Sms.ADDRESS}=? AND ${Telephony.Sms.DATE}=?",
                arrayOf(address, timestampMillis.toString()),
                null,
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    if (cursor.getString(0).orEmpty() == body) return@withContext true
                }
                false
            } ?: false
        }.getOrDefault(false)
    }

    override suspend fun insertSentSms(
        address: String,
        body: String,
        subscriptionId: Int?,
    ): Boolean = withContext(Dispatchers.IO) {
        ProviderAccessAudit.record("TelephonyRepository.insertSentSms")
        runCatching {
            val values = ContentValues().apply {
                put(Telephony.Sms.ADDRESS, address)
                put(Telephony.Sms.BODY, body)
                put(Telephony.Sms.DATE, System.currentTimeMillis())
                put(Telephony.Sms.READ, 1)
                put(Telephony.Sms.SEEN, 1)
                put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_SENT)
                put(Telephony.Sms.STATUS, Telephony.Sms.STATUS_COMPLETE)
                subscriptionId?.let { put(Telephony.Sms.SUBSCRIPTION_ID, it) }
            }
            resolver.insert(Telephony.Sms.Sent.CONTENT_URI, values) != null
        }.getOrDefault(false)
    }

    /** One canonical-address lookup (`content://mms-sms/canonical-addresses/<id>`). */
    private fun canonicalAddress(recipientId: Long): String? = runCatching {
        resolver.query(
            android.net.Uri.parse("content://mms-sms/canonical-addresses/$recipientId"),
            arrayOf("address"),
            null, null, null,
        )?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
    }.getOrNull()

    override suspend fun activeSubscriptions(): List<SimInfo> =
        withContext(Dispatchers.IO) {
            runCatching {
                val manager = appContext.getSystemService(
                    android.telephony.SubscriptionManager::class.java,
                ) ?: return@runCatching emptyList()
                val defaultSmsId =
                    android.telephony.SubscriptionManager.getDefaultSmsSubscriptionId()
                manager.activeSubscriptionInfoList.orEmpty().map { info ->
                    SimInfo(
                        subscriptionId = info.subscriptionId,
                        slotIndex = info.simSlotIndex,
                        displayName = info.displayName?.toString().orEmpty(),
                        carrierName = info.carrierName?.toString().orEmpty(),
                        isDefaultSms = info.subscriptionId == defaultSmsId,
                    )
                }.sortedBy { it.slotIndex }
            }.getOrDefault(emptyList())
        }

    private fun count(uri: android.net.Uri): Int =
        resolver.query(uri, arrayOf(BaseColumns._ID), null, null, null)?.use { it.count } ?: -1

    private companion object {
        /** MMS rows scanned per analysis pass (preview reads are per-row). */
        const val MMS_ANALYSIS_SCAN_LIMIT = 100

        const val RECENT_ROW_SCAN_LIMIT = 25

        /** Rows scanned by the conversation-list fallback (newest first). */
        const val MAX_FALLBACK_SCAN_ROWS = 3000
        val PROJECTION_FINGERPRINT = arrayOf(
            Telephony.Sms.BODY,
            Telephony.Sms.DATE,
            Telephony.Sms.SUBSCRIPTION_ID,
        )
    }
}
