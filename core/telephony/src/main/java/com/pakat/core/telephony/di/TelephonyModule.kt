package com.pakat.core.telephony.di

import com.pakat.core.domain.repository.TelephonyRepository
import com.pakat.core.telephony.data.TelephonyRepositoryImpl
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Hilt bindings for :core:telephony (ADR-0005). */
@Module
@InstallIn(SingletonComponent::class)
abstract class TelephonyModule {

    @Binds
    abstract fun telephonyRepository(impl: TelephonyRepositoryImpl): TelephonyRepository
}
