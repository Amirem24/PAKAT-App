package com.pakat.core.telephony.telephony

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** One received SMS as observed by the receive path. */
data class ReceivedSms(
    val sender: String,
    val body: String,
    val timestamp: Long,
    val subscriptionId: Int,
    val providerInserted: com.pakat.core.domain.model.InsertOutcome,
    /** Masked broadcast diagnostics (PDU count, UDHI bits, UDH parse) — no content. */
    val detail: String? = null,
)

/**
 * M0-only, process-lifetime receive log feeding the diagnostics screen.
 *
 * This is a validation aid, not product state: M1 replaces it with the real
 * architecture (repositories + Room metadata + reconciliation). Nothing here
 * survives process death by design, and nothing here is persisted anywhere.
 */
object ReceivedSmsLog {

    private const val MAX_ENTRIES = 50

    private val _entries = MutableStateFlow<List<ReceivedSms>>(emptyList())
    val entries: StateFlow<List<ReceivedSms>> = _entries.asStateFlow()

    fun record(entry: ReceivedSms) = _entries.update { current ->
        (listOf(entry) + current).take(MAX_ENTRIES)
    }
}
