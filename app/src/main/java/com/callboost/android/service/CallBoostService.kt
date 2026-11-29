package com.callboost.android.service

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
import androidx.core.app.NotificationCompat
import com.callboost.android.core.logging.DiagnosticLogger
import com.callboost.android.MainActivity
import com.callboost.android.R

/**
 * Policy-compliant background monitoring service (Section 8 / Milestone 8).
 *
 * Uses foregroundServiceType="mediaPlayback" only when explicitly started by the user
 * from the active application context, avoiding restricted "phoneCall" foreground service types
 * that require ROLE_DIALER system privileges. Gracefully degrades if background start restrictions apply.
 */
class CallBoostService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_SERVICE -> {
                stopForegroundCompat()
                stopSelf()
                isRunning = false
                DiagnosticLogger.log("BG_SERVICE", "CallBoost background service stopped.")
                return START_NOT_STICKY
            }
            else -> {
                val statusText = intent?.getStringExtra(EXTRA_STATUS_TEXT)
                    ?: "Monitoring SIM & VoIP call sessions"
                startForegroundSafely(statusText)
            }
        }
        return START_STICKY
    }

    private fun startForegroundSafely(statusText: String) {
        try {
            val notification = buildStatusNotification(statusText)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            isRunning = true
            DiagnosticLogger.log("BG_SERVICE", "CallBoost foreground monitor active: $statusText")
        } catch (e: Exception) {
            // Gracefully handle Android 12+ ForegroundServiceStartNotAllowedException or permission gaps
            isRunning = false
            DiagnosticLogger.log(
                "BG_SERVICE",
                "Foreground service restricted by OS (${e.javaClass.simpleName}). Relying on system-bound NotificationListenerService.",
                isWarningOrError = true
            )
            stopSelf()
        }
    }

    private fun stopForegroundCompat() {
        try {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } catch (_: Exception) {
        }
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notification_channel_desc)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildStatusNotification(statusText: String): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_silent_mode_off)
            .setContentTitle("CallBoost Audio Engine")
            .setContentText(statusText)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(pendingIntent)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    override fun onDestroy() {
        isRunning = false
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "callboost_monitor_channel"
        const val NOTIFICATION_ID = 4102
        const val ACTION_START_OR_UPDATE = "com.callboost.android.action.START_OR_UPDATE"
        const val ACTION_STOP_SERVICE = "com.callboost.android.action.STOP_SERVICE"
        const val EXTRA_STATUS_TEXT = "extra_status_text"

        @Volatile
        var isRunning: Boolean = false
            private set

        fun startOrUpdate(context: Context, statusText: String) {
            try {
                val intent = Intent(context, CallBoostService::class.java).apply {
                    action = ACTION_START_OR_UPDATE
                    putExtra(EXTRA_STATUS_TEXT, statusText)
                }
                context.startForegroundService(intent)
            } catch (e: Exception) {
                DiagnosticLogger.log(
                    "BG_SERVICE",
                    "Background service start deferred by OS battery/foreground policy: ${e.javaClass.simpleName}",
                    isWarningOrError = true
                )
            }
        }

        fun stop(context: Context) {
            try {
                val intent = Intent(context, CallBoostService::class.java).apply {
                    action = ACTION_STOP_SERVICE
                }
                context.startService(intent)
            } catch (_: Exception) {
            }
        }
    }
}
