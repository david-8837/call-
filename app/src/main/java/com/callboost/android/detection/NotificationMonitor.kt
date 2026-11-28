package com.callboost.android.detection

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.callboost.android.core.logging.DiagnosticLogger

/**
 * Android NotificationListenerService implementation (Section 4.B & Section 8).
 * Monitors active notifications from supported VoIP communication applications.
 */
class NotificationMonitor : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        VoipCallDetector.onListenerConnectedStateChanged(true)
        // Inspect any already-active notifications when listener connects
        try {
            activeNotifications?.forEach { sbn ->
                VoipCallDetector.onNotificationPosted(sbn)
            }
        } catch (e: Exception) {
            DiagnosticLogger.log(
                "NOTIF_MONITOR",
                "Could not scan active notifications on connect: ${e.message}",
                isWarningOrError = true
            )
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        VoipCallDetector.onListenerConnectedStateChanged(false)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        if (sbn != null) {
            VoipCallDetector.onNotificationPosted(sbn)
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        super.onNotificationRemoved(sbn)
        if (sbn != null) {
            VoipCallDetector.onNotificationRemoved(sbn)
        }
    }
}
