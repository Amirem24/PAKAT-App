package com.pakat.app.notif

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import com.pakat.app.MainActivity
import com.pakat.app.R
import com.pakat.core.domain.model.ContactNotifyPreference
import com.pakat.core.domain.model.LockScreenPrivacy
import java.util.concurrent.ConcurrentHashMap

/**
 * Conversation notifications (spec 01 §11.2), replacing the M0 helper:
 *
 * - `NotificationCompat.MessagingStyle` + `Person` per conversation;
 * - channels: messages (high), promotions (low/silent-but-visible, §11.1),
 *   service (low) — category routing lands with the M3a classifier; every
 *   incoming SMS uses the messages channel until then;
 * - grouping: all conversation notifications share one group with a summary
 *   notification (§11.2);
 * - a long-lived conversation shortcut is pushed lazily on a sender's first
 *   notification (never eagerly for all conversations) and linked via
 *   `setShortcutId`, so the notification is eligible for the Conversations
 *   space / Auto / Wear presentation;
 * - actions: **Mark as read** (Provider update through the repository) and
 *   **Reply** (RemoteInput → the standard SmsSender path) — both handled by
 *   [NotificationActionReceiver];
 * - Room-independent by construction (in-memory style history only), so the
 *   DB-unhealthy receive path (§6.1) notifies identically.
 *
 * A blocked notification (permission denied) never means a lost message:
 * the Provider insert has already happened before this is called (§6.1).
 */
object Notifications {

    const val CHANNEL_MESSAGES = "pakat_messages"
    const val CHANNEL_MESSAGES_SILENT = "pakat_messages_silent"
    const val CHANNEL_PROMOTIONS = "pakat_promotions_silent"
    const val CHANNEL_SERVICE = "pakat_service"

    const val ACTION_MARK_READ = "com.pakat.app.notif.MARK_READ"
    const val ACTION_REPLY = "com.pakat.app.notif.REPLY"
    const val ACTION_COPY_CODE = "com.pakat.app.notif.COPY_CODE"
    const val ACTION_OPEN_CONVERSATION = "com.pakat.app.OPEN_CONVERSATION"
    const val EXTRA_SENDER = "sender"
    const val EXTRA_CODE = "code"
    const val REMOTE_INPUT_REPLY = "pakat_reply_text"

    private const val GROUP_CONVERSATIONS = "pakat_conversations"
    private const val SUMMARY_NOTIFICATION_ID = 424_242
    private const val MAX_HISTORY_PER_CONVERSATION = 5

    /** Process-lifetime MessagingStyle history per sender (newest last). */
    private val history = ConcurrentHashMap<String, MutableList<NotificationCompat.MessagingStyle.Message>>()

    /** Last known §11 routing per sender (set on each incoming message). */
    private val preferences = ConcurrentHashMap<String, ContactNotifyPreference>()

    /** Latest detected OTP code per sender (M2c step 6), for the copy action. */
    private val otpCodes = ConcurrentHashMap<String, String>()

    @Volatile
    private var privacy: LockScreenPrivacy = LockScreenPrivacy.FULL

    fun notifyIncomingSms(
        context: Context,
        sender: String,
        body: String,
        timestamp: Long,
        preference: ContactNotifyPreference = ContactNotifyPreference.DEFAULT,
        lockScreenPrivacy: LockScreenPrivacy = LockScreenPrivacy.FULL,
        otpCode: String? = null,
    ) {
        val appContext = context.applicationContext
        if (!canPost(appContext)) return
        ensureChannels(appContext)
        preferences[sender] = preference
        privacy = lockScreenPrivacy
        if (otpCode != null) otpCodes[sender] = otpCode else otpCodes.remove(sender)

        val person = Person.Builder().setName(sender).build()
        val messages = history.computeIfAbsent(sender) { mutableListOf() }
        synchronized(messages) {
            messages += NotificationCompat.MessagingStyle.Message(body, timestamp, person)
            while (messages.size > MAX_HISTORY_PER_CONVERSATION) messages.removeAt(0)
        }
        postConversation(appContext, sender)
        postSummary(appContext)
    }

    /** Appends the user's own reply to the style history and re-posts. */
    fun notifyReplySent(context: Context, sender: String, body: String, timestamp: Long) {
        val appContext = context.applicationContext
        if (!canPost(appContext)) return
        val messages = history.computeIfAbsent(sender) { mutableListOf() }
        synchronized(messages) {
            messages += NotificationCompat.MessagingStyle.Message(
                body,
                timestamp,
                Person.Builder().setName(appContext.getString(R.string.notif_you)).build(),
            )
            while (messages.size > MAX_HISTORY_PER_CONVERSATION) messages.removeAt(0)
        }
        postConversation(appContext, sender)
    }

    fun cancelConversation(context: Context, sender: String) {
        NotificationManagerCompat.from(context.applicationContext)
            .cancel(conversationId(sender))
        history.remove(sender)
        otpCodes.remove(sender)
    }

    private fun postConversation(appContext: Context, sender: String) {
        val messages = history[sender].orEmpty()
        val style = NotificationCompat.MessagingStyle(
            Person.Builder().setName(appContext.getString(R.string.notif_you)).build(),
        ).setConversationTitle(sender)
        synchronized(messages) { messages.forEach { style.addMessage(it) } }

        val shortcutId = ensureConversationShortcut(appContext, sender)

        // §11 routing: a SILENT profile preference posts on the low
        // channel; everything else on the high messages channel.
        val silent = preferences[sender] == ContactNotifyPreference.SILENT
        val channel = if (silent) CHANNEL_MESSAGES_SILENT else CHANNEL_MESSAGES

        val notification = NotificationCompat.Builder(appContext, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setStyle(style)
            .setWhen(messages.lastOrNull()?.timestamp ?: System.currentTimeMillis())
            .setShowWhen(true)
            .setAutoCancel(true)
            .setGroup(GROUP_CONVERSATIONS)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(
                if (silent) NotificationCompat.PRIORITY_LOW else NotificationCompat.PRIORITY_HIGH,
            )
            .setContentIntent(conversationIntent(appContext, sender))
            .addAction(markReadAction(appContext, sender))
            .addAction(replyAction(appContext, sender))
            .apply {
                // M2c step 6: a detected one-time code gets a copy action.
                otpCodes[sender]?.let { code -> addAction(copyCodeAction(appContext, sender, code)) }
            }
            .apply { if (shortcutId != null) setShortcutId(shortcutId) }
            .apply { applyPrivacy(appContext, sender) }
            .build()

        NotificationManagerCompat.from(appContext).notify(conversationId(sender), notification)
    }

    /**
     * Lock-screen privacy (§11): the platform shows the public version
     * on a secure lock screen. FULL needs none; SENDER_ONLY keeps the
     * sender but hides the text; HIDDEN hides both.
     */
    private fun NotificationCompat.Builder.applyPrivacy(appContext: Context, sender: String) {
        when (privacy) {
            LockScreenPrivacy.FULL -> setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            LockScreenPrivacy.SENDER_ONLY -> {
                setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                setPublicVersion(
                    NotificationCompat.Builder(appContext, CHANNEL_MESSAGES)
                        .setSmallIcon(R.drawable.ic_notification)
                        .setContentTitle(sender)
                        .setContentText(appContext.getString(R.string.notif_generic_new_message))
                        .build(),
                )
            }
            LockScreenPrivacy.HIDDEN -> {
                setVisibility(NotificationCompat.VISIBILITY_SECRET)
                setPublicVersion(
                    NotificationCompat.Builder(appContext, CHANNEL_MESSAGES)
                        .setSmallIcon(R.drawable.ic_notification)
                        .setContentTitle(appContext.getString(R.string.app_name))
                        .setContentText(appContext.getString(R.string.notif_generic_new_message))
                        .build(),
                )
            }
        }
    }

    private fun postSummary(appContext: Context) {
        val active = history.keys.toList()
        if (active.isEmpty()) return
        val style = NotificationCompat.InboxStyle()
            .setBigContentTitle(
                appContext.getString(R.string.notif_summary_title, active.size),
            )
            .setSummaryText(appContext.getString(R.string.notif_summary_text))
        active.take(5).forEach { style.addLine(it) }

        val summary = NotificationCompat.Builder(appContext, CHANNEL_MESSAGES)
            .setSmallIcon(R.drawable.ic_notification)
            .setStyle(style)
            .setGroup(GROUP_CONVERSATIONS)
            .setGroupSummary(true)
            .setAutoCancel(true)
            .setContentIntent(contentIntent(appContext))
            .apply {
                // The summary lists sender names — under HIDDEN privacy
                // it must not leak them on the lock screen either.
                if (privacy == LockScreenPrivacy.HIDDEN) {
                    setVisibility(NotificationCompat.VISIBILITY_SECRET)
                    setPublicVersion(
                        NotificationCompat.Builder(appContext, CHANNEL_MESSAGES)
                            .setSmallIcon(R.drawable.ic_notification)
                            .setContentTitle(appContext.getString(R.string.app_name))
                            .setContentText(
                                appContext.getString(R.string.notif_generic_new_message),
                            )
                            .build(),
                    )
                }
            }
            .build()
        NotificationManagerCompat.from(appContext).notify(SUMMARY_NOTIFICATION_ID, summary)
    }

    /** Lazily creates the long-lived conversation shortcut (§11.2 lifecycle). */
    private fun ensureConversationShortcut(appContext: Context, sender: String): String? {
        val shortcutId = shortcutId(sender)
        return runCatching {
            val intent = Intent(appContext, MainActivity::class.java).apply {
                action = ACTION_OPEN_CONVERSATION
                putExtra(EXTRA_SENDER, sender)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val shortcut = ShortcutInfoCompat.Builder(appContext, shortcutId)
                .setShortLabel(sender)
                .setLongLived(true)
                .setIntent(intent)
                .setPerson(Person.Builder().setName(sender).build())
                .build()
            ShortcutManagerCompat.pushDynamicShortcut(appContext, shortcut)
            shortcutId
        }.getOrNull()
    }

    private fun copyCodeAction(
        appContext: Context,
        sender: String,
        code: String,
    ): NotificationCompat.Action {
        val intent = Intent(appContext, NotificationActionReceiver::class.java).apply {
            action = ACTION_COPY_CODE
            putExtra(EXTRA_SENDER, sender)
            putExtra(EXTRA_CODE, code)
        }
        val pending = PendingIntent.getBroadcast(
            appContext,
            conversationId(sender) * 4 + 2,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Action.Builder(
            0,
            appContext.getString(R.string.notif_action_copy_code, code),
            pending,
        ).build()
    }

    private fun markReadAction(appContext: Context, sender: String): NotificationCompat.Action {
        val intent = Intent(appContext, NotificationActionReceiver::class.java).apply {
            action = ACTION_MARK_READ
            putExtra(EXTRA_SENDER, sender)
        }
        val pending = PendingIntent.getBroadcast(
            appContext,
            conversationId(sender) * 2,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Action.Builder(
            0,
            appContext.getString(R.string.notif_action_mark_read),
            pending,
        ).build()
    }

    private fun replyAction(appContext: Context, sender: String): NotificationCompat.Action {
        val remoteInput = RemoteInput.Builder(REMOTE_INPUT_REPLY)
            .setLabel(appContext.getString(R.string.notif_action_reply))
            .build()
        val intent = Intent(appContext, NotificationActionReceiver::class.java).apply {
            action = ACTION_REPLY
            putExtra(EXTRA_SENDER, sender)
        }
        // RemoteInput results are filled in by the system: must be mutable.
        val pending = PendingIntent.getBroadcast(
            appContext,
            conversationId(sender) * 2 + 1,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
        )
        return NotificationCompat.Action.Builder(
            0,
            appContext.getString(R.string.notif_action_reply),
            pending,
        ).addRemoteInput(remoteInput).build()
    }

    /** The summary notification's intent: opens the app at the list. */
    private fun contentIntent(appContext: Context): PendingIntent {
        val intent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            appContext,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /**
     * A conversation notification's intent: deep-links into that
     * conversation. Each sender gets its own PendingIntent (request
     * code = the conversation's notification id) carrying the
     * sender as an extra; MainActivity resolves it to the thread.
     * (Previously every notification shared the bare list intent —
     * tapping a message opened the app but never the chat.)
     */
    private fun conversationIntent(
        appContext: Context,
        sender: String,
    ): PendingIntent {
        val intent = Intent(appContext, MainActivity::class.java).apply {
            action = ACTION_OPEN_CONVERSATION
            putExtra(EXTRA_SENDER, sender)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            appContext,
            conversationId(sender),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or
                PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun canPost(appContext: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED

    private fun ensureChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_MESSAGES,
                context.getString(R.string.notif_channel_messages),
                NotificationManager.IMPORTANCE_HIGH,
            ),
        )
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_MESSAGES_SILENT,
                context.getString(R.string.notif_channel_messages_silent),
                // §11: conversations the user set to Silent — visible, no sound.
                NotificationManager.IMPORTANCE_LOW,
            ),
        )
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_PROMOTIONS,
                context.getString(R.string.notif_channel_promotions),
                // §11.1: promotions are silent-but-visible by default, never off.
                NotificationManager.IMPORTANCE_LOW,
            ),
        )
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_SERVICE,
                context.getString(R.string.notif_channel_service),
                NotificationManager.IMPORTANCE_LOW,
            ),
        )
    }

    private fun conversationId(sender: String): Int = (sender.hashCode() and 0x3FFF_FFFF) + 1

    private fun shortcutId(sender: String): String = "conv_${sender.hashCode().toUInt()}"
}
