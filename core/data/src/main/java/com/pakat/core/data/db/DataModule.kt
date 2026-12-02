package com.pakat.core.data.db

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Hilt bindings for :core:data (ADR-0005). */
@Module
@InstallIn(SingletonComponent::class)
object DataModule {

    @Provides
    @Singleton
    fun databaseKeyManager(@ApplicationContext context: Context): DatabaseKeyManager =
        DatabaseKeyManager(context)

    @Provides
    @Singleton
    fun dbHealthMonitor(): DbHealthMonitor = DbHealthMonitor()

    @Provides
    @Singleton
    fun simPreferencesRepository(session: DbSession): com.pakat.core.domain.repository.SimPreferencesRepository =
        com.pakat.core.data.sim.SimPreferencesRepositoryImpl(session)

    @Provides
    @Singleton
    fun blockRecordStore(session: DbSession): com.pakat.core.domain.block.BlockRecordStore =
        com.pakat.core.data.block.BlockRecordStoreImpl(session)

    @Provides
    @Singleton
    fun draftRepository(session: DbSession): com.pakat.core.domain.repository.DraftRepository =
        com.pakat.core.data.draft.DraftRepositoryImpl(session)

    @Provides
    @Singleton
    fun aiCoreInstaller(
        @ApplicationContext context: Context,
    ): com.pakat.core.data.aicore.AiCoreInstaller {
        val appVersionCode = runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode.toInt()
        }.getOrDefault(1)
        return com.pakat.core.data.aicore.AiCoreInstaller(
            context,
            com.pakat.core.data.aicore.AiCoreInstaller.productionKeys(),
            appVersionCode,
        )
    }

    @Provides
    @Singleton
    fun aiCoreSettingsRepository(
        session: DbSession,
    ): com.pakat.core.data.aicore.AiCoreSettingsRepository =
        com.pakat.core.data.aicore.AiCoreSettingsRepository(session)

    @Provides
    @Singleton
    fun aiCoreUpdater(
        @ApplicationContext context: Context,
        installer: com.pakat.core.data.aicore.AiCoreInstaller,
        settings: com.pakat.core.data.aicore.AiCoreSettingsRepository,
        rulePackRepository: com.pakat.core.data.aicore.RulePackRepository,
        modelRepository: com.pakat.core.data.aicore.ModelRepository,
    ): com.pakat.core.data.aicore.AiCoreUpdater =
        com.pakat.core.data.aicore.AiCoreUpdater(
            context,
            installer,
            settings,
            rulePackRepository,
            modelRepository,
        )

    @Provides
    @Singleton
    fun protectionGate(
        settings: com.pakat.core.data.aicore.AiCoreSettingsRepository,
        installer: com.pakat.core.data.aicore.AiCoreInstaller,
    ): com.pakat.core.data.aicore.ProtectionGate =
        com.pakat.core.data.aicore.ProtectionGate(settings, installer)

    @Provides
    @Singleton
    fun messageAnalysisRepository(
        session: DbSession,
        telephonyRepository: com.pakat.core.domain.repository.TelephonyRepository,
        rulePackRepository: com.pakat.core.data.aicore.RulePackRepository,
        reputationRepository:
            com.pakat.core.domain.repository.SenderReputationRepository,
        modelRepository: com.pakat.core.data.aicore.ModelRepository,
        personalProfileRepository:
            com.pakat.core.domain.repository.PersonalProfileRepository,
        protectionGate: com.pakat.core.data.aicore.ProtectionGate,
        contactProfileRepository:
            com.pakat.core.domain.repository.ContactProfileRepository,
        aiCoreSettingsRepository:
            com.pakat.core.data.aicore.AiCoreSettingsRepository,
    ): com.pakat.core.data.aicore.MessageAnalysisRepository =
        com.pakat.core.data.aicore.MessageAnalysisRepository(
            session,
            telephonyRepository,
            rulePackRepository,
            reputationRepository,
            modelRepository,
            personalProfileRepository,
            protectionGate,
            contactProfileRepository,
            aiCoreSettingsRepository,
        )

    /**
     * Issue #111: the conversation feature depends on the narrow
     * domain verdict interface, not the concrete analysis pipeline.
     */
    @Provides
    @Singleton
    fun messageVerdictRepository(
        analysis: com.pakat.core.data.aicore.MessageAnalysisRepository,
    ): com.pakat.core.domain.repository.MessageVerdictRepository =
        object : com.pakat.core.domain.repository.MessageVerdictRepository {
            override suspend fun verdictsFor(
                keys: List<Pair<Long, String>>,
            ) = analysis.verdictsFor(keys)

            override suspend fun setQuarantined(
                providerId: Long,
                transportType: String,
                quarantined: Boolean,
                threadId: Long?,
            ) = analysis.setQuarantined(providerId, transportType, quarantined, threadId)

            override suspend fun recordNotSpam(providerId: Long, transportType: String) =
                analysis.recordNotSpam(providerId, transportType)
        }

    @Provides
    @Singleton
    fun personalProfileRepository(
        session: DbSession,
        modelRepository: com.pakat.core.data.aicore.ModelRepository,
    ): com.pakat.core.domain.repository.PersonalProfileRepository =
        com.pakat.core.data.personal.PersonalProfileRepositoryImpl(
            session,
            modelRepository,
        )

    @Provides
    @Singleton
    fun modelRepository(
        @ApplicationContext context: Context,
    ): com.pakat.core.data.aicore.ModelRepository =
        com.pakat.core.data.aicore.ModelRepository(context)

    @Provides
    @Singleton
    fun rulePackRepository(
        @ApplicationContext context: Context,
    ): com.pakat.core.data.aicore.RulePackRepository =
        com.pakat.core.data.aicore.RulePackRepository(context)

    @Provides
    @Singleton
    fun scheduledMessageRepository(
        session: DbSession,
    ): com.pakat.core.domain.repository.ScheduledMessageRepository =
        com.pakat.core.data.scheduled.ScheduledMessageRepositoryImpl(session)

    @Provides
    @Singleton
    fun senderReputationRepository(
        session: DbSession,
    ): com.pakat.core.domain.repository.SenderReputationRepository =
        com.pakat.core.data.reputation.SenderReputationRepositoryImpl(session)

    @Provides
    @Singleton
    fun deviceContactsRepository(
        @ApplicationContext context: Context,
    ): com.pakat.core.domain.repository.DeviceContactsRepository =
        com.pakat.core.data.contacts.DeviceContactsRepositoryImpl(context)

    @Provides
    @Singleton
    fun contactProfileRepository(
        session: DbSession,
    ): com.pakat.core.domain.repository.ContactProfileRepository =
        com.pakat.core.data.contacts.ContactProfileRepositoryImpl(session)

    @Provides
    @Singleton
    fun conversationRepository(
        telephonyRepository: com.pakat.core.domain.repository.TelephonyRepository,
        session: DbSession,
        deviceContactsRepository: com.pakat.core.domain.repository.DeviceContactsRepository,
    ): com.pakat.core.domain.repository.ConversationRepository =
        com.pakat.core.data.conversation.ConversationRepositoryImpl(
            telephonyRepository,
            session,
            deviceContactsRepository,
        )

    @Provides
    @Singleton
    fun conversationOrganisationRepository(
        session: DbSession,
    ): com.pakat.core.domain.repository.ConversationOrganisationRepository =
        com.pakat.core.data.conversation.ConversationOrganisationRepositoryImpl(session)

    @Provides
    @Singleton
    fun folderRepository(
        session: DbSession,
    ): com.pakat.core.domain.repository.FolderRepository =
        com.pakat.core.data.conversation.FolderRepositoryImpl(session)

    @Provides
    @Singleton
    fun inboxPreferencesRepository(
        session: DbSession,
    ): com.pakat.core.domain.repository.InboxPreferencesRepository =
        com.pakat.core.data.conversation.InboxPreferencesRepositoryImpl(session)

    @Provides
    @Singleton
    fun trashRepository(
        session: DbSession,
        telephonyRepository: com.pakat.core.domain.repository.TelephonyRepository,
    ): com.pakat.core.domain.repository.TrashRepository =
        com.pakat.core.data.conversation.TrashRepositoryImpl(session, telephonyRepository)

    @Provides
    @Singleton
    fun reactionRepository(
        session: DbSession,
    ): com.pakat.core.domain.repository.ReactionRepository =
        com.pakat.core.data.conversation.ReactionRepositoryImpl(session)

    @Provides
    @Singleton
    fun notificationPreferencesRepository(
        session: DbSession,
    ): com.pakat.core.domain.repository.NotificationPreferencesRepository =
        com.pakat.core.data.notifications.NotificationPreferencesRepositoryImpl(session)

    @Provides
    @Singleton
    fun searchIndexRepository(
        session: DbSession,
        telephonyRepository: com.pakat.core.domain.repository.TelephonyRepository,
    ): com.pakat.core.domain.repository.SearchIndexRepository =
        com.pakat.core.data.repository.SearchIndexRepositoryImpl(session, telephonyRepository)

    // DbSession and MetadataReconciler bind via their @Inject constructors.
}
