package com.callboost.android.session

import com.callboost.android.data.models.CallSource
import com.callboost.android.data.models.DeviceCategory
import com.callboost.android.data.models.EnhancementMode
import com.callboost.android.data.models.EnhancementStatus

/**
 * Explicit communication session lifecycle states as defined in Section 7 of the specification:
 * IDLE -> RINGING -> DETECTED -> ACTIVE -> ROUTING -> ENHANCING -> MONITORING -> RESTORING -> IDLE
 */
enum class CallSessionLifecycleState(val label: String, val stepIndex: Int) {
    IDLE("Idle", 0),
    RINGING("Ringing", 1),
    DETECTED("Detected", 2),
    ACTIVE("Active", 3),
    ROUTING("Audio Routing Detection", 4),
    ENHANCING("Permitted Enhancement", 5),
    MONITORING("Monitoring Active Session", 6),
    RESTORING("Restoring Previous Settings", 7),
    ERROR("Session Error", -1),
    UNSUPPORTED("Unsupported Route / State", -2);

    val isCallInProgress: Boolean
        get() = this == RINGING || this == DETECTED || this == ACTIVE ||
            this == ROUTING || this == ENHANCING || this == MONITORING
}

/**
 * Immutable representation of an active or most-recent communication session.
 */
data class CallSession(
    val sessionId: String,
    val callSource: CallSource,
    val callState: CallSessionLifecycleState,
    val startedAt: Long,
    val detectedAt: Long,
    val outputDevice: DeviceCategory,
    val outputDeviceName: String,
    val appliedProfileName: String,
    val appliedEnhancementMode: EnhancementMode,
    val previousCallVolume: Int,
    val appliedCallVolume: Int,
    val maxCallVolume: Int,
    val requestedExperimentalGainMb: Int,
    val enhancementStatus: EnhancementStatus,
    val statusNote: String
) {
    companion object {
        fun idle(
            activeDevice: DeviceCategory = DeviceCategory.PHONE_SPEAKER,
            activeDeviceName: String = "Handset Earpiece / Speaker",
            currentVolume: Int = 5,
            maxVolume: Int = 7
        ): CallSession = CallSession(
            sessionId = "none",
            callSource = CallSource.NONE,
            callState = CallSessionLifecycleState.IDLE,
            startedAt = 0L,
            detectedAt = 0L,
            outputDevice = activeDevice,
            outputDeviceName = activeDeviceName,
            appliedProfileName = activeDevice.displayName,
            appliedEnhancementMode = EnhancementMode.STANDARD,
            previousCallVolume = currentVolume,
            appliedCallVolume = currentVolume,
            maxCallVolume = maxVolume,
            requestedExperimentalGainMb = 0,
            enhancementStatus = EnhancementStatus.INACTIVE,
            statusNote = "Waiting for SIM cellular or VoIP communication session."
        )
    }
}
