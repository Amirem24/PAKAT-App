package com.pakat.core.telephony.block

import android.content.ContentValues
import android.content.Context
import android.provider.BlockedNumberContract
import com.pakat.core.domain.block.BlockedNumbersGateway
import com.pakat.core.domain.block.ContractBlockedNumber
import com.pakat.core.telephony.provider.ProviderAccessAudit
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * [BlockedNumbersGateway] over the platform `BlockedNumberContract`
 * (spec 01 §7.5). Only the Default SMS app may read/write this contract;
 * without the role the platform throws SecurityException, which
 * [com.pakat.core.domain.block.SystemBlockService] maps to RoleNotHeld.
 */
@Singleton
class BlockedNumbersGatewayImpl @Inject constructor(
    @ApplicationContext context: Context,
) : BlockedNumbersGateway {

    private val appContext = context.applicationContext
    private val resolver get() = appContext.contentResolver

    override suspend fun listBlocked(): List<ContractBlockedNumber> = withContext(Dispatchers.IO) {
        ProviderAccessAudit.record("BlockedNumbersGateway.listBlocked")
        val result = mutableListOf<ContractBlockedNumber>()
        resolver.query(
            BlockedNumberContract.BlockedNumbers.CONTENT_URI,
            arrayOf(
                BlockedNumberContract.BlockedNumbers.COLUMN_ORIGINAL_NUMBER,
                BlockedNumberContract.BlockedNumbers.COLUMN_E164_NUMBER,
            ),
            null,
            null,
            null,
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                val number = cursor.getString(0) ?: continue
                result += ContractBlockedNumber(number, cursor.getString(1))
            }
        }
        result
    }

    override suspend fun block(number: String): String? = withContext(Dispatchers.IO) {
        ProviderAccessAudit.record("BlockedNumbersGateway.block")
        val values = ContentValues().apply {
            put(BlockedNumberContract.BlockedNumbers.COLUMN_ORIGINAL_NUMBER, number)
        }
        resolver.insert(BlockedNumberContract.BlockedNumbers.CONTENT_URI, values)
        // Read back the provider-computed E164 form.
        listBlocked().firstOrNull { it.number == number }?.e164Number
    }

    override suspend fun unblock(number: String): Boolean = withContext(Dispatchers.IO) {
        ProviderAccessAudit.record("BlockedNumbersGateway.unblock")
        // The platform API returns the number of rows removed, not a boolean.
        BlockedNumberContract.unblock(appContext, number) > 0
    }
}
