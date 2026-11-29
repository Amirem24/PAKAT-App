package com.pakat.app.di

import com.pakat.app.notif.AppIncomingSmsNotifier
import com.pakat.core.telephony.notify.IncomingSmsNotifier
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** App-level Hilt bindings (ADR-0005). */
@Module
@InstallIn(SingletonComponent::class)
abstract class AppModule {

    @Binds
    abstract fun incomingSmsNotifier(impl: AppIncomingSmsNotifier): IncomingSmsNotifier

    companion object {

        /** System Block spans :core:telephony (contract) and :core:data (records). */
        @dagger.Provides
        @javax.inject.Singleton
        fun systemBlockService(
            gateway: com.pakat.core.domain.block.BlockedNumbersGateway,
            records: com.pakat.core.domain.block.BlockRecordStore,
            smsRoleManager: com.pakat.core.telephony.role.SmsRoleManager,
        ): com.pakat.core.domain.block.SystemBlockService =
            com.pakat.core.domain.block.SystemBlockService(
                gateway = gateway,
                records = records,
                roleHeld = { smsRoleManager.isSmsRoleHeld },
            )
    }
}
