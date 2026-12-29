package com.example.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object ChatNotificationHelper {
    const val CHANNEL_MESSAGES = "berry_messages_v2"

    // Legacy channel IDs retained only so we can clean them up on Android 8+
    private const val LEGACY_CHANNEL_MESSAGES = "berry_messages"
    private const val LEGACY_CHANNEL_CALLS = "berry_calls_v1"
    private const val LEGACY_CHANNEL_SCREEN_SHARE = "berry_screen_share_v1"

    const val EXTRA_PARTNER_UID = "extra_berry_partner_uid"
    const val EXTRA_GROUP_ID = "extra_berry_group_id"

    fun messageSoundUri(context: Context): Uri =
        Uri.parse("android.resource://${context.packageName}/${R.raw.berry_notification}")

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            runCatching { nm.deleteNotificationChannel(LEGACY_CHANNEL_MESSAGES) }
            runCatching { nm.deleteNotificationChannel(LEGACY_CHANNEL_CALLS) }
            runCatching { nm.deleteNotificationChannel(LEGACY_CHANNEL_SCREEN_SHARE) }

            val msgAudio = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val msgChannel = NotificationChannel(
                CHANNEL_MESSAGES,
                "My Chat Messages",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Alerts for new incoming private and group messages."
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 180, 90, 180)
                setSound(messageSoundUri(context), msgAudio)
            }
            nm.createNotificationChannel(msgChannel)
        }
    }

    fun showMessageNotification(
        context: Context,
        conversationId: String,
        partnerUid: String,
        senderName: String,
        preview: String,
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        ensureChannel(context)
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_PARTNER_UID, partnerUid)
        }
        return postNotification(
            context = context,
            channelId = CHANNEL_MESSAGES,
            notificationId = conversationId.hashCode(),
            title = senderName,
            body = preview,
            intent = intent,
            soundUri = messageSoundUri(context),
        )
    }

    fun showGroupMessageNotification(
        context: Context,
        groupId: String,
        groupName: String,
        senderName: String,
        preview: String,
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        ensureChannel(context)
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_GROUP_ID, groupId)
        }
        val body = if (senderName.isNotBlank()) "$senderName: $preview" else preview
        return postNotification(
            context = context,
            channelId = CHANNEL_MESSAGES,
            notificationId = ("grp_$groupId").hashCode(),
            title = groupName.ifBlank { "Group Chat" },
            body = body,
            intent = intent,
            soundUri = messageSoundUri(context),
        )
    }

    private fun postNotification(
        context: Context,
        channelId: String,
        notificationId: Int,
        title: String,
        body: String,
        intent: Intent,
        soundUri: Uri,
    ): Boolean {
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_berry)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setSound(soundUri)
            .setVibrate(longArrayOf(0, 180, 90, 180))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        return runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
            true
        }.getOrDefault(false)
    }
}
