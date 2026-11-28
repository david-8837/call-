package com.callboost.android.audio

import com.callboost.android.data.models.CallSource
import com.callboost.android.data.models.CompatibilityStatus
import com.callboost.android.data.models.ConnectedAudioDevice
import com.callboost.android.data.models.DeviceCategory
import com.callboost.android.data.models.DiagnosticEvent

/**
 * Comprehensive audio diagnostics model (Section 5.D & Section 13).
 */
data class AudioDiagnostics(
    val androidVersionLabel: String,
    val deviceModelLabel: String,
    val audioMode: String,
    val outputDevices: List<ConnectedAudioDevice>,
    val activeRoute: String,
    val activeCategory: DeviceCategory,
    val callVolume: Int,
    val minCallVolume: Int,
    val maximumCallVolume: Int,
    val musicVolume: Int,
    val maximumMusicVolume: Int,
    val dspAvailable: Boolean,
    val loudnessEnhancerAvailable: Boolean,
    val dynamicsProcessingAvailable: Boolean,
    val dspInitialized: Boolean,
    val globalSession0Probed: Boolean,
    val globalSession0Supported: Boolean,
    val globalSession0Report: String,
    val requestedGainMb: Int,
    val actualEffectStatus: String,
    val verifiedOnCallOutput: Boolean,
    val internalTestPlayerActive: Boolean,
    val internalTestAudioSessionId: Int,
    val simDetectionActive: Boolean,
    val notificationListenerConnected: Boolean,
    val activeCallSource: CallSource,
    val compatibilityStatus: CompatibilityStatus,
    val lastError: String?,
    val events: List<DiagnosticEvent>
)
