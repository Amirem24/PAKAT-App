package com.pakat.core.telephony.di

import com.pakat.core.domain.repository.ReactionRepository
import com.pakat.core.domain.repository.TelephonyRepository
import com.pakat.core.telephony.notify.IncomingSmsNotifier
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/**
 * Access point for system-instantiated components (manifest BroadcastReceivers
 * cannot use field injection). Resolved via `EntryPointAccessors` in
 * [com.pakat.core.telephony.telephony.SmsReceiver].
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface TelephonyEntryPoint {
    fun telephonyRepository(): TelephonyRepository
    fun reactionRepository(): ReactionRepository
    fun incomingSmsNotifier(): IncomingSmsNotifier
    fun smsRoleManager(): com.pakat.core.telephony.role.SmsRoleManager
    fun systemBlockService(): com.pakat.core.domain.block.SystemBlockService
}
