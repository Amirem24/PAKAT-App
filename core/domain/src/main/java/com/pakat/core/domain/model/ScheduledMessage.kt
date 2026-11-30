package com.pakat.core.domain.model

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/** Lifecycle of a scheduled send (§9). */
enum class ScheduledMessageState {
    /** Waiting for its time; a WorkManager job is (or will be) queued. */
    PENDING,

    /** Fire time came while PAKAT did not hold the SMS role: stays unsent until the role returns and the requeue fires it. Never sent by another app. */
    BLOCKED_ROLE,

    /** The stored SIM is gone: blocked behind an explicit user pick, the same rule as the composer. The user cancels and re-schedules. */
    BLOCKED_SIM,

    /** The send itself failed at fire time; kept visible so the user can cancel or re-schedule. No silent retry. */
    FAILED,
}

/**
 * A scheduled SMS (§9). The durable intent is the **wall-clock** time
 * ([wallTimeIso], a `LocalDateTime` ISO string) in [zoneId];
 * [sendAtMillis] is the derived instant, recomputed on requeue so a
 * timezone change preserves the wall-clock intent.
 */
data class ScheduledMessage(
    val id: Long = 0,
    val threadId: Long,
    val recipients: List<String>,
    val body: String,
    val subscriptionId: Int?,
    val sendAtMillis: Long,
    val wallTimeIso: String,
    val zoneId: String,
    val state: ScheduledMessageState = ScheduledMessageState.PENDING,
    val failureReason: String? = null,
)

/** Pure wall-time ↔ instant conversions for scheduled sends (§9). */
object ScheduledSendTime {

    fun toEpochMillis(wallTimeIso: String, zoneId: String): Long =
        LocalDateTime.parse(wallTimeIso)
            .atZone(ZoneId.of(zoneId))
            .toInstant()
            .toEpochMilli()

    fun wallTimeIso(epochMillis: Long, zoneId: String): String =
        LocalDateTime.ofInstant(Instant.ofEpochMilli(epochMillis), ZoneId.of(zoneId))
            .toString()

    /** Same local wall time, different zone: the instant moves with the zone. */
    fun recomputeInZone(wallTimeIso: String, newZoneId: String): Long =
        toEpochMillis(wallTimeIso, newZoneId)
}
