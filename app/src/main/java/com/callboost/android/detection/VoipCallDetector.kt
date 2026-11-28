package com.callboost.android.detection

import android.app.Notification
import android.service.notification.StatusBarNotification
import com.callboost.android.core.logging.DiagnosticLogger
import com.callboost.android.data.models.CallSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class VoipDetectionConfidence(val label: String) {
    NONE("No VoIP Session"),
    HIGH_CATEGORY_CALL("High (CATEGORY_CALL + Ongoing)"),
    MEDIUM_ONGOING_ACTIONS("Medium (Ongoing Comms Service + Call Actions)"),
    MANUAL_FALLBACK("Manual Call-Mode Override")
}

data class VoipCallEvent(
    val sessionKey: String,
    val source: CallSource,
    val isRinging: Boolean,
    val isActive: Boolean,
    val confidence: VoipDetectionConfidence
)

/**
 * Best-effort notification-based VoIP call detector (Section 4.B / Milestone 3).
 *
 * Inspects notification structural metadata (package name, CATEGORY_CALL, FLAG_ONGOING_EVENT,
 * FLAG_FOREGROUND_SERVICE, and action count) for supported VoIP packages without logging or storing
 * private chat message content.
 */
object VoipCallDetector {

    val SUPPORTED_PACKAGES: Set<String> = setOf(
        "com.whatsapp",
        "com.whatsapp.w4b",
        "org.telegram.messenger",
        "org.thunderdog.challegram",
        "com.discord",
        "org.thoughtcrime.securesms",
        "com.facebook.orca"
    )

    private val _activeVoipEvent = MutableStateFlow<VoipCallEvent?>(null)
    val activeVoipEvent: StateFlow<VoipCallEvent?> = _activeVoipEvent.asStateFlow()

    private val _listenerConnected = MutableStateFlow(false)
    val listenerConnected: StateFlow<Boolean> = _listenerConnected.asStateFlow()

    private var eventCallback: ((VoipCallEvent?) -> Unit)? = null

    fun registerSessionCallback(callback: (VoipCallEvent?) -> Unit) {
        eventCallback = callback
    }

    fun onListenerConnectedStateChanged(connected: Boolean) {
        _listenerConnected.value = connected
        DiagnosticLogger.log(
            "VOIP_DETECTOR",
            if (connected) "NotificationListenerService connected to Android system."
            else "NotificationListenerService disconnected."
        )
    }

    /**
     * Evaluates a posted or updated StatusBarNotification from a supported communication package.
     * Deduplicates repeated timer updates so CallSessionManager only reacts to actual state transitions.
     */
    fun onNotificationPosted(sbn: StatusBarNotification) {
        val pkg = sbn.packageName ?: return
        if (pkg !in SUPPORTED_PACKAGES) return

        val callSource = CallSource.fromPackage(pkg) ?: return
        val notification = sbn.notification ?: return

        val evaluation = evaluateNotificationMetadata(sbn.key, callSource, notification) ?: return

        val current = _activeVoipEvent.value
        // Deduplicate identical ongoing notification updates (e.g., elapsed call timer updates every second)
        if (current != null &&
            current.sessionKey == evaluation.sessionKey &&
            current.isRinging == evaluation.isRinging &&
            current.isActive == evaluation.isActive
        ) {
            return
        }

        _activeVoipEvent.value = evaluation
        DiagnosticLogger.log(
            "VOIP_DETECTOR",
            "Detected ${callSource.displayName} notification [${evaluation.confidence.label}] " +
                "(ringing=${evaluation.isRinging}, active=${evaluation.isActive})"
        )
        eventCallback?.invoke(evaluation)
    }

    /**
     * Evaluates removal of a StatusBarNotification. If it matches the active VoIP call session key,
     * terminates the session and triggers settings restoration.
     */
    fun onNotificationRemoved(sbn: StatusBarNotification) {
        val pkg = sbn.packageName ?: return
        if (pkg !in SUPPORTED_PACKAGES) return

        val current = _activeVoipEvent.value ?: return
        if (current.sessionKey == sbn.key || current.source.packageName == pkg) {
            _activeVoipEvent.value = null
            DiagnosticLogger.log(
                "VOIP_DETECTOR",
                "VoIP call notification removed for ${current.source.displayName}. Ending session."
            )
            eventCallback?.invoke(null)
        }
    }

    /**
     * Privacy-safe structural analysis of a notification.
     * Examines only system flags, category constants, and action count—never personal contact names or chat messages.
     */
    internal fun evaluateNotificationMetadata(
        notificationKey: String,
        source: CallSource,
        notification: Notification
    ): VoipCallEvent? {
        val flags = notification.flags
        val isOngoing = (flags and Notification.FLAG_ONGOING_EVENT) != 0 ||
            (flags and Notification.FLAG_FOREGROUND_SERVICE) != 0
        val category = notification.category
        val isCallCategory = category == Notification.CATEGORY_CALL
        val actionCount = notification.actions?.size ?: 0
        val hasFullScreenIntent = notification.fullScreenIntent != null

        // Rule 1: Explicit CATEGORY_CALL with ongoing flag (Standard Android CallStyle / VoIP notification)
        if (isCallCategory && isOngoing) {
            // Typically 2+ actions with fullScreenIntent indicates incoming ringing; 1-2 actions without fullScreenIntent indicates ongoing active call
            val isRinging = hasFullScreenIntent && actionCount >= 2
            return VoipCallEvent(
                sessionKey = notificationKey,
                source = source,
                isRinging = isRinging,
                isActive = !isRinging,
                confidence = VoipDetectionConfidence.HIGH_CATEGORY_CALL
            )
        }

        // Rule 2: Ongoing foreground service notification from a VoIP app with call control action buttons
        // (e.g., Hang Up / Mute / Speaker actions), while filtering out non-call media/backup notifications
        if (isOngoing && actionCount in 1..3 && category != Notification.CATEGORY_PROGRESS &&
            category != Notification.CATEGORY_TRANSPORT && category != Notification.CATEGORY_MESSAGE
        ) {
            return VoipCallEvent(
                sessionKey = notificationKey,
                source = source,
                isRinging = false,
                isActive = true,
                confidence = VoipDetectionConfidence.MEDIUM_ONGOING_ACTIONS
            )
        }

        return null
    }

    fun clearActiveSession() {
        _activeVoipEvent.value = null
    }
}
