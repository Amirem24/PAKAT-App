package com.pakat.core.domain.model

/**
 * One received SMS handed to the Telephony Provider layer for insertion
 * (spec 01 §6.1). [subscriptionId] is null when the delivering broadcast did
 * not carry one.
 */
data class IncomingSms(
    val sender: String,
    val body: String,
    val timestampMillis: Long,
    val subscriptionId: Int?,
)

/** Outcome of a Provider insert attempt (spec 01 §6.1 delivery rules). */
enum class InsertOutcome { INSERTED, DUPLICATE, FAILED }

/**
 * An insert outcome plus the new Provider row id when the outcome
 * is INSERTED (M3c: the notification path needs the id to run the
 * pre-notification Protective analysis on exactly this message).
 */
data class InsertResult(
    val outcome: InsertOutcome,
    val providerId: Long? = null,
)

/** Read-capability snapshot of the Telephony Provider (diagnostics + reconciliation). */
data class ProviderStats(
    val queryOk: Boolean,
    val totalSms: Int,
    val inboxSms: Int,
    val error: String? = null,
)

/** One live message row read back from the Telephony Provider (source of truth). */
data class ProviderMessage(
    val providerId: Long,
    val sender: String,
    val body: String,
    val timestampMillis: Long,
    val subscriptionId: Int?,
)

/** One active SIM subscription (spec 01 §6.5 multi-SIM foundation). */
data class SimInfo(
    val subscriptionId: Int,
    val slotIndex: Int,
    val displayName: String,
    val carrierName: String,
    val isDefaultSms: Boolean,
)
