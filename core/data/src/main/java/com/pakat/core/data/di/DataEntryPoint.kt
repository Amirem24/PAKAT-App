package com.pakat.core.data.di

import com.pakat.core.data.db.DbSession
import com.pakat.core.data.reconcile.MetadataReconciler
import com.pakat.core.domain.repository.ScheduledMessageRepository
import com.pakat.core.domain.repository.SearchIndexRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/**
 * Access point for system-instantiated components that need the data layer
 * (the app's WorkManager reconciliation worker).
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface DataEntryPoint {
    fun dbSession(): DbSession
    fun metadataReconciler(): MetadataReconciler
    fun searchIndexRepository(): SearchIndexRepository
    fun scheduledMessageRepository(): ScheduledMessageRepository
    fun rulePackRepository(): com.pakat.core.data.aicore.RulePackRepository
    fun senderReputationRepository():
        com.pakat.core.domain.repository.SenderReputationRepository
    fun messageAnalysisRepository():
        com.pakat.core.data.aicore.MessageAnalysisRepository
    fun personalProfileRepository():
        com.pakat.core.domain.repository.PersonalProfileRepository
}
