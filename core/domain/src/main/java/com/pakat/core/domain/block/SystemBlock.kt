package com.pakat.core.domain.block

/**
 * System Block (spec 01 §7.5): blocking a sender at the Android level via
 * `BlockedNumberContract`. The contract is the system truth for the effect;
 * PAKAT additionally keeps the reason and date of each block locally so the
 * in-app blocked list can show them (§7.5).
 *
 * The hard rule of §7.5 is encoded in [SystemBlockService.block]: without an
 * explicit user confirmation it does nothing. No rule engine, reputation
 * flag or setting anywhere in the app gets a path around that — this
 * service is the only caller of the gateway's block operation.
 */

/** One blocked sender as shown in the in-app list. */
data class BlockedSender(
    val number: String,
    val e164Number: String?,
    /** Null when the number was blocked outside PAKAT (e.g. system settings). */
    val reason: String?,
    /** Null when the number was blocked outside PAKAT. */
    val blockedAtMillis: Long?,
)

data class ContractBlockedNumber(val number: String, val e164Number: String?)

data class BlockRecord(val number: String, val reason: String?, val blockedAtMillis: Long)

/** The platform contract (BlockedNumberContract), abstracted for tests. */
interface BlockedNumbersGateway {
    suspend fun listBlocked(): List<ContractBlockedNumber>

    /** Idempotent at the provider level; returns the blocked row's E164 form. */
    suspend fun block(number: String): String?

    /** Returns true when a block was actually removed. */
    suspend fun unblock(number: String): Boolean
}

/** Local reason/date records, abstracted for tests. */
interface BlockRecordStore {
    suspend fun records(): List<BlockRecord>
    suspend fun put(record: BlockRecord)
    suspend fun remove(number: String)
}

sealed interface BlockOutcome {
    data object Applied : BlockOutcome
    data object AlreadyBlocked : BlockOutcome
    data object Removed : BlockOutcome
    data object NotBlocked : BlockOutcome

    /** §7.5: no explicit user confirmation — nothing was done. */
    data object NotConfirmed : BlockOutcome

    /** The Default SMS role is not held: the feature is disabled (§7.5). */
    data object RoleNotHeld : BlockOutcome

    data class Failed(val reason: String) : BlockOutcome
}

class SystemBlockService(
    private val gateway: BlockedNumbersGateway,
    private val records: BlockRecordStore,
    private val roleHeld: () -> Boolean,
    private val nowMillis: () -> Long = { System.currentTimeMillis() },
) {

    /** The blocked list: contract truth, enriched with local reason/date. */
    suspend fun blockedSenders(): List<BlockedSender> {
        if (!roleHeld()) return emptyList()
        val byNumber = records.records().associateBy { it.number }
        return gateway.listBlocked().map { contract ->
            val record = byNumber[contract.number]
            BlockedSender(
                number = contract.number,
                e164Number = contract.e164Number,
                reason = record?.reason,
                blockedAtMillis = record?.blockedAtMillis,
            )
        }
    }

    suspend fun isBlocked(number: String): Boolean =
        roleHeld() && gateway.listBlocked().any { it.number == number }

    /**
     * Block [number] at the system level. [userConfirmed] must be true —
     * it represents the separate confirmation dialog of §7.5 (labelled
     * "block at the Android level"), never a bundled or implicit consent.
     * Idempotent: blocking an already-blocked number changes nothing.
     */
    suspend fun block(number: String, reason: String?, userConfirmed: Boolean): BlockOutcome {
        if (!userConfirmed) return BlockOutcome.NotConfirmed
        if (!roleHeld()) return BlockOutcome.RoleNotHeld
        return try {
            if (isBlocked(number)) {
                BlockOutcome.AlreadyBlocked
            } else {
                gateway.block(number)
                records.put(BlockRecord(number, reason, nowMillis()))
                BlockOutcome.Applied
            }
        } catch (e: SecurityException) {
            if (roleHeld()) BlockOutcome.Failed(e.message ?: "security") else BlockOutcome.RoleNotHeld
        } catch (e: Exception) {
            BlockOutcome.Failed(e.message ?: e.javaClass.simpleName)
        }
    }

    /** Remove a system block. Idempotent; also drops the local record. */
    suspend fun unblock(number: String): BlockOutcome {
        if (!roleHeld()) return BlockOutcome.RoleNotHeld
        return try {
            val removed = gateway.unblock(number)
            records.remove(number)
            if (removed) BlockOutcome.Removed else BlockOutcome.NotBlocked
        } catch (e: SecurityException) {
            if (roleHeld()) BlockOutcome.Failed(e.message ?: "security") else BlockOutcome.RoleNotHeld
        } catch (e: Exception) {
            BlockOutcome.Failed(e.message ?: e.javaClass.simpleName)
        }
    }
}
