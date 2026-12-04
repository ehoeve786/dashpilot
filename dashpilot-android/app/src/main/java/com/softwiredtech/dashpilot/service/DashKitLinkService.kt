package com.softwiredtech.dashpilot.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.softwiredtech.dashpilot.MainActivity
import com.softwiredtech.dashpilot.R

/**
 * Keeps DashPilot running while a DashKit session is open and the app is not on screen, so the BLE link, its
 * keepalive and the Sport trip / park records (SportRecords) carry on. It holds no connection of its own: the
 * ConnectionViewModel starts it with a DashKit session and stops it when the session ends. Swiping DashPilot away
 * from Recents ends it too.
 */
class DashKitLinkService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            ServiceCompat.startForeground(
                this, NOTIFICATION_ID, notification(),
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE else 0,
            )
        } catch (e: Exception) {
            // No Bluetooth permission, or Android refused a foreground service right now.
            Log.w(TAG, "could not start in the foreground: ${e.javaClass.simpleName}")
            stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        stopSelf()
    }

    private fun notification(): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, getString(R.string.link_service_channel), NotificationManager.IMPORTANCE_LOW)
                    .apply { setShowBadge(false) }
            )
        }
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_car)
            .setContentTitle(getString(R.string.link_service_title))
            .setContentText(getString(R.string.link_service_text))
            .setContentIntent(open)
            .setOngoing(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    companion object {
        private const val TAG = "DashKitLinkService"
        private const val CHANNEL_ID = "dashkit_link"
        private const val NOTIFICATION_ID = 7101

        fun start(context: Context) {
            try {
                ContextCompat.startForegroundService(context, Intent(context, DashKitLinkService::class.java))
            } catch (e: Exception) {
                // Started from the background (a reconnect while the app is closed) is refused on Android 12+.
                Log.w(TAG, "start refused: ${e.javaClass.simpleName}")
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, DashKitLinkService::class.java))
        }
    }
}
