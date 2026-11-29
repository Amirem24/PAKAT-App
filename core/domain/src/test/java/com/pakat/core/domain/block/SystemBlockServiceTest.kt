package com.pakat.core.domain.block

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SystemBlockServiceTest {

    private class FakeGateway : BlockedNumbersGateway {
        val blocked = linkedMapOf<String, String?>()
        var blockCalls = 0
        override suspend fun listBlocked(): List<ContractBlockedNumber> =
            blocked.map { (number, e164) -> ContractBlockedNumber(number, e164) }

        override suspend fun block(number: String): String? {
            blockCalls++
            return blocked.getOrPut(number) { "+98$number" }
        }

        override suspend fun unblock(number: String): Boolean = blocked.remove(number) != null
    }

    private class FakeRecords : BlockRecordStore {
        val byNumber = linkedMapOf<String, BlockRecord>()
        override suspend fun records(): List<BlockRecord> = byNumber.values.toList()
        override suspend fun put(record: BlockRecord) {
            byNumber[record.number] = record
        }

        override suspend fun remove(number: String) {
            byNumber.remove(number)
        }
    }

    private var role = true
    private val gateway = FakeGateway()
    private val records = FakeRecords()
    private val service = SystemBlockService(
        gateway = gateway,
        records = records,
        roleHeld = { role },
        nowMillis = { 42_000L },
    )

    @Test
    fun `no confirmation means no block and the gateway is untouched`() = runBlocking {
        assertEquals(
            BlockOutcome.NotConfirmed,
            service.block("09120000000", "spam", userConfirmed = false),
        )
        assertEquals(0, gateway.blockCalls)
        assertTrue(gateway.blocked.isEmpty())
    }

    @Test
    fun `confirmed block applies and records reason and date`() = runBlocking {
        assertEquals(
            BlockOutcome.Applied,
            service.block("09120000000", "تبلیغات", userConfirmed = true),
        )
        val list = service.blockedSenders()
        assertEquals(1, list.size)
        assertEquals("تبلیغات", list[0].reason)
        assertEquals(42_000L, list[0].blockedAtMillis)
        assertEquals("+9809120000000", list[0].e164Number)
    }

    @Test
    fun `blocking twice is idempotent`() = runBlocking {
        service.block("09120000000", null, userConfirmed = true)
        assertEquals(
            BlockOutcome.AlreadyBlocked,
            service.block("09120000000", null, userConfirmed = true),
        )
        assertEquals(1, gateway.blockCalls)
    }

    @Test
    fun `unblock removes the block and the record, and is idempotent`() = runBlocking {
        service.block("09120000000", "spam", userConfirmed = true)
        assertEquals(BlockOutcome.Removed, service.unblock("09120000000"))
        assertTrue(service.blockedSenders().isEmpty())
        assertTrue(records.byNumber.isEmpty())
        assertEquals(BlockOutcome.NotBlocked, service.unblock("09120000000"))
    }

    @Test
    fun `role lost disables block and unblock`() = runBlocking {
        service.block("09120000000", null, userConfirmed = true)
        role = false
        assertEquals(
            BlockOutcome.RoleNotHeld,
            service.block("09350000000", null, userConfirmed = true),
        )
        assertEquals(BlockOutcome.RoleNotHeld, service.unblock("09120000000"))
        assertTrue(service.blockedSenders().isEmpty())
    }

    @Test
    fun `numbers blocked outside the app list without reason or date`() = runBlocking {
        gateway.blocked["1000"] = "+981000"
        val list = service.blockedSenders()
        assertEquals(1, list.size)
        assertEquals(null, list[0].reason)
        assertEquals(null, list[0].blockedAtMillis)
    }

    @Test
    fun `a stale local record alone never lists a sender`() = runBlocking {
        records.put(BlockRecord("09120000000", "spam", 1L))
        assertTrue(service.blockedSenders().isEmpty())
    }
}
