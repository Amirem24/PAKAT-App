package com.pakat.app.notif

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.pakat.app.R

/**
 * M0 notification helper.
 *
 * One minimal channel, one basic notification — enough to prove the receive path
 * end to end. The full MessagingStyle/Person/inline-reply/channel set per spec 01 §11
 * lands with M1/M2c; the channel id below will be renamed then.
 */
object Notifications {

    private const val CHANNEL_INBOX = "pakat_m0_inbox"

    fun notifyIncomingSms(context: Context, sender: String, body: String, timestamp: Long) {
        val appContext = context.applicationContext

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            // Spec 01 §6.1: a blocked notification must never mean a lost message —
            // the Provider insert has already happened at this point.
            return
        }

        ensureChannel(appContext)

        val notification = NotificationCompat.Builder(appContext, CHANNEL_INBOX)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(sender)
            .setContentText(body)
            .setWhen(timestamp)
            .setShowWhen(true)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(appContext).notify(timestamp.toInt(), notification)
    }

    private fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_INBOX,
            context.getString(R.string.m0_notif_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        )
        manager.createNotificationChannel(channel)
    }
}
