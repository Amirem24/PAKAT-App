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
}
