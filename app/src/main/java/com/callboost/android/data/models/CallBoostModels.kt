package com.callboost.android.data.models

import android.media.AudioManager

/**
 * Source of a detected or manually triggered communication session.
 */
enum class CallSource(val displayName: String, val packageName: String?) {
    NONE("No Active Call", null),
    SIM_CELLULAR("Cellular SIM Call", "com.android.phone"),
    VOIP_WHATSAPP("WhatsApp Voice Call", "com.whatsapp"),
    VOIP_WHATSAPP_BUSINESS("WhatsApp Business Call", "com.whatsapp.w4b"),
    VOIP_TELEGRAM("Telegram Voice Call", "org.telegram.messenger"),
    VOIP_TELEGRAM_X("Telegram X Voice Call", "org.thunderdog.challegram"),
    VOIP_DISCORD("Discord Voice Channel", "com.discord"),
    VOIP_SIGNAL("Signal Secure Call", "org.thoughtcrime.securesms"),
    VOIP_MESSENGER("Messenger Audio Call", "com.facebook.orca"),
    MANUAL_OVERRIDE("Manual Call Mode Override", null);

    companion object {
        fun fromPackage(pkg: String): CallSource? =
            entries.firstOrNull { it.packageName == pkg && it != SIM_CELLULAR }
    }
}

/**
 * Hardware audio output device categories supported by CallBoost profiles.
 */
enum class DeviceCategory(
    val id: String,
    val displayName: String,
    val shortLabel: String,
    val description: String
) {
    WIRED_IEM(
        id = "wired_iem",
        displayName = "Wired IEM / Headphones",
        shortLabel = "Wired IEM",
        description = "3.5mm analog jack or USB-C DAC wired earphones and in-ear monitors"
    ),
    PHONE_SPEAKER(
        id = "phone_speaker",
        displayName = "Phone Earpiece & Speaker",
        shortLabel = "Phone Speaker",
        description = "Built-in handset receiver earpiece and hands-free speakerphone"
    ),
    BLUETOOTH(
        id = "bluetooth",
        displayName = "Bluetooth Audio (SCO / BLE)",
        shortLabel = "Bluetooth",
        description = "Wireless earbuds, headsets, and hands-free Bluetooth HFP/SCO or BLE Audio"
    )
}

/**
 * Processing modes for the CallBoost audio engine.
 */
enum class EnhancementMode(val displayName: String, val summary: String) {
    STANDARD(
        displayName = "Standard Mode (Verified)",
        summary = "Uses Android's permitted STREAM_VOICE_CALL volume steps and automatic pre-call restoration."
    ),
    EXPERIMENTAL(
        displayName = "Experimental DSP Mode",
        summary = "Applies permitted volume plus experimental LoudnessEnhancer and DynamicsProcessing voice EQ/Limiter where supported."
    ),
    DISABLED(
        displayName = "Disabled Mode",
        summary = "Monitors call sessions and diagnostics without modifying volume or attaching audio effects."
    )
}

/**
 * Honest verification status of any enhancement applied during a call or test session.
 */
enum class EnhancementStatus(
    val label: String,
    val isVerifiedSuccess: Boolean,
    val isExperimental: Boolean,
    val isError: Boolean
) {
    INACTIVE(
        label = "Standby — Monitoring",
        isVerifiedSuccess = false,
        isExperimental = false,
        isError = false
    ),
    VERIFIED_VOLUME_APPLIED(
        label = "Enhancement Available — Permitted Call Volume Applied",
        isVerifiedSuccess = true,
        isExperimental = false,
        isError = false
    ),
    EXPERIMENTAL_INTERNAL_VERIFIED(
        label = "Experimental DSP Active (Verified on Internal Test Session Only)",
        isVerifiedSuccess = false,
        isExperimental = true,
        isError = false
    ),
    EXPERIMENTAL_GLOBAL_ATTACHED_UNVERIFIED(
        label = "Experimental Global Session 0 Attached (Call Path Unverified)",
        isVerifiedSuccess = false,
        isExperimental = true,
        isError = false
    ),
    EXPERIMENTAL_REJECTED_BY_HAL(
        label = "Standard Volume Applied — Global DSP Rejected by Hardware HAL",
        isVerifiedSuccess = false,
        isExperimental = true,
        isError = false
    ),
    RESTORED(
        label = "Call Ended — Previous Audio Settings Restored",
        isVerifiedSuccess = true,
        isExperimental = false,
        isError = false
    ),
    PERMISSION_REQUIRED(
        label = "Permission Required",
        isVerifiedSuccess = false,
        isExperimental = false,
        isError = true
    ),
    UNSUPPORTED(
        label = "Unsupported on Current Audio Route",
        isVerifiedSuccess = false,
        isExperimental = false,
        isError = true
    ),
    ERROR(
        label = "Audio Engine Error",
        isVerifiedSuccess = false,
        isExperimental = false,
        isError = true
    )
}

/**
 * Compatibility state of an AudioProfile or DSP subsystem on the current device.
 */
enum class CompatibilityStatus(val label: String, val detail: String) {
    VERIFIED_VOLUME_ONLY(
        label = "Permitted Volume Verified",
        detail = "STREAM_VOICE_CALL volume control works reliably. Hardware call stream is isolated from third-party DSP."
    ),
    EXPERIMENTAL_DSP_SUPPORTED(
        label = "Experimental DSP Available",
        detail = "Device supports LoudnessEnhancer and DynamicsProcessing on app sessions; global call impact is device-dependent."
    ),
    GLOBAL_SESSION0_BLOCKED(
        label = "Session 0 Restricted (Android 10+ Standard)",
        detail = "Android HAL blocks global output mix attachment. Permitted call volume and internal DSP lab remain operational."
    ),
    UNTESTED(
        label = "Not Yet Probed",
        detail = "Run the DSP Compatibility Probe in Profiles & Lab or Diagnostics to verify hardware support."
    )
}

/**
 * High-level service badge shown on the Dashboard header.
 */
enum class DashboardStatusLabel(val displayText: String) {
    MONITORING("Monitoring"),
    CALL_DETECTED("Call Detected"),
    ACTIVE_CALL("Active Call"),
    ENHANCEMENT_AVAILABLE("Enhancement Available"),
    EXPERIMENTAL("Experimental"),
    UNSUPPORTED("Unsupported"),
    PERMISSION_REQUIRED("Permission Required"),
    SERVICE_PAUSED("Service Paused")
}

/**
 * Represents a connected physical or logical audio endpoint reported by Android AudioManager.
 */
data class ConnectedAudioDevice(
    val id: Int,
    val productName: String,
    val typeConstant: Int,
    val typeLabel: String,
    val category: DeviceCategory,
    val isCommunicationRoute: Boolean,
    val isSink: Boolean
)

/**
 * Per-device category configuration profile.
 */
data class AudioProfile(
    val profileId: String,
    val profileName: String,
    val deviceType: DeviceCategory,
    val enabled: Boolean,
    val autoMaxCallVolume: Boolean,
    val targetVolumePercent: Int,
    val enhancementMode: EnhancementMode,
    val experimentalGainMb: Int, // 0 to 1200 mB (0 to +12 dB)
    val voicePresenceEqEnabled: Boolean,
    val limiterEnabled: Boolean,
    val compatibilityStatus: CompatibilityStatus
)

/**
 * Persisted global application preferences.
 */
data class AppSettings(
    val monitoringEnabled: Boolean = true,
    val simDetectionEnabled: Boolean = true,
    val voipDetectionEnabled: Boolean = true,
    val experimentalDspEnabled: Boolean = false,
    val selectedProfile: DeviceCategory = DeviceCategory.WIRED_IEM,
    val notificationEnabled: Boolean = true,
    val onboardingDismissed: Boolean = false
)

/**
 * Privacy-safe diagnostic log entry (never stores notification body text or phone numbers).
 */
data class DiagnosticEvent(
    val id: Long,
    val timestampMs: Long,
    val formattedTime: String,
    val subsystem: String,
    val message: String,
    val isWarningOrError: Boolean = false
)

/**
 * Snapshot of Android audio mode constants in human-readable form.
 */
fun formatAudioMode(mode: Int): String = when (mode) {
    AudioManager.MODE_NORMAL -> "MODE_NORMAL (0)"
    AudioManager.MODE_RINGTONE -> "MODE_RINGTONE (1)"
    AudioManager.MODE_IN_CALL -> "MODE_IN_CALL (2)"
    AudioManager.MODE_IN_COMMUNICATION -> "MODE_IN_COMMUNICATION (3)"
    AudioManager.MODE_CALL_SCREENING -> "MODE_CALL_SCREENING (4)"
    else -> "MODE_UNKNOWN ($mode)"
}
