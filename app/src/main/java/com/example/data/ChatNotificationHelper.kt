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
    const val CHANNEL_CALLS = "berry_calls_v1"
    const val CHANNEL_SCREEN_SHARE = "berry_screen_share_v1"

    // Legacy channel ID retained only so we can clean it up on Android 8+
    private const val LEGACY_CHANNEL_MESSAGES = "berry_messages"

    const val EXTRA_PARTNER_UID = "extra_berry_partner_uid"
    const val EXTRA_GROUP_ID = "extra_berry_group_id"
    const val EXTRA_CALL_ID = "extra_berry_call_id"
    const val EXTRA_CALL_ACTION = "extra_berry_call_action"
    const val CALL_ACTION_ANSWER = "ANSWER"
    const val CALL_ACTION_DECLINE = "DECLINE"

    fun messageSoundUri(context: Context): Uri =
        Uri.parse("android.resource://${context.packageName}/${R.raw.berry_notification}")

    fun ringtoneSoundUri(context: Context): Uri =
        Uri.parse("android.resource://${context.packageName}/${R.raw.berry_ringtone}")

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

            val msgAudio = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val msgChannel = NotificationChannel(
                CHANNEL_MESSAGES,
                "Berry Chat Messages",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Alerts for new incoming private and group messages."
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 180, 90, 180)
                setSound(messageSoundUri(context), msgAudio)
            }
            nm.createNotificationChannel(msgChannel)

            val callAudio = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val callChannel = NotificationChannel(
                CHANNEL_CALLS,
                "Berry Chat Incoming Calls",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Ringtones and alerts for incoming voice and video calls."
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 600, 400, 600)
                lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
                setSound(ringtoneSoundUri(context), callAudio)
            }
            nm.createNotificationChannel(callChannel)

            val shareChannel = NotificationChannel(
                CHANNEL_SCREEN_SHARE,
                "Screen Sharing",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Shows while you are sharing your screen during a Berry Chat call."
                setSound(null, null)
            }
            nm.createNotificationChannel(shareChannel)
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

    fun showIncomingCallNotification(
        context: Context,
        callId: String,
        callerName: String,
        isVideo: Boolean,
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        ensureChannel(context)
        val notifId = ("call_$callId").hashCode()

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_CALL_ID, callId)
        }
        val answerIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_CALL_ID, callId)
            putExtra(EXTRA_CALL_ACTION, CALL_ACTION_ANSWER)
        }
        val declineIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_CALL_ID, callId)
            putExtra(EXTRA_CALL_ACTION, CALL_ACTION_DECLINE)
        }

        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val openPi = PendingIntent.getActivity(context, notifId, openIntent, flags)
        val answerPi = PendingIntent.getActivity(context, notifId + 1, answerIntent, flags)
        val declinePi = PendingIntent.getActivity(context, notifId + 2, declineIntent, flags)

        val notification = NotificationCompat.Builder(context, CHANNEL_CALLS)
            .setSmallIcon(R.drawable.ic_stat_berry)
            .setContentTitle(callerName.ifBlank { "Berry Chat" })
            .setContentText(if (isVideo) "Incoming video call…" else "Incoming voice call…")
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setSound(ringtoneSoundUri(context))
            .setOngoing(true)
            .setAutoCancel(true)
            .setFullScreenIntent(openPi, true)
            .setContentIntent(openPi)
            .addAction(R.drawable.ic_stat_berry, "Decline", declinePi)
            .addAction(R.drawable.ic_stat_berry, "Answer", answerPi)
            .build()

        return runCatching {
            NotificationManagerCompat.from(context).notify(notifId, notification)
            true
        }.getOrDefault(false)
    }

    fun cancelCallNotification(context: Context, callId: String) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(("call_$callId").hashCode())
        }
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
