package com.example.data

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

/**
 * Play-compliant foreground service (type = mediaProjection) that runs strictly
 * while the user is actively sharing their screen during a WebRTC call.
 */
class ScreenShareService : Service() {

    companion object {
        private const val NOTIF_ID = 4409
        private const val ACTION_STOP = "com.example.action.STOP_SCREEN_SHARE"

        fun start(context: Context) {
            val intent = Intent(context, ScreenShareService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            runCatching {
                context.stopService(Intent(context, ScreenShareService::class.java))
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        ChatNotificationHelper.ensureChannel(applicationContext)
        val openIntent = Intent(this, MainActivity::class.java).apply {
            this.flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPi = PendingIntent.getActivity(
            this,
            NOTIF_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(this, ChatNotificationHelper.CHANNEL_SCREEN_SHARE)
            .setSmallIcon(R.drawable.ic_stat_berry)
            .setContentTitle("Berry Chat screen sharing")
            .setContentText("Your screen is visible to the caller.")
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(openPi)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIF_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION,
            )
        } else {
            startForeground(NOTIF_ID, notification)
        }
        return START_NOT_STICKY
    }
}
