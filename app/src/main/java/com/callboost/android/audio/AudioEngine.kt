package com.callboost.android.audio

import android.content.Context
import android.os.Build
import com.callboost.android.core.logging.DiagnosticLogger
import com.callboost.android.data.models.AudioProfile
import com.callboost.android.data.models.CallSource
import com.callboost.android.data.models.CompatibilityStatus
import com.callboost.android.data.models.EnhancementMode
import com.callboost.android.data.models.EnhancementStatus
import com.callboost.android.device.AudioDeviceManager

data class AppliedEnhancementResult(
    val previousVolume: Int,
    val appliedVolume: Int,
    val maxVolume: Int,
    val enhancementStatus: EnhancementStatus,
    val statusNote: String
)

/**
 * Modular AudioEngine (Section 5) coordinating VolumeController, DspProcessor, and AudioDeviceManager.
 * Strictly separates verified Android STREAM_VOICE_CALL adjustments from experimental DSP processing.
 */
class AudioEngine(
    context: Context,
    val volumeController: VolumeController = VolumeController(context),
    val dspProcessor: DspProcessor = DspProcessor(),
    val deviceManager: AudioDeviceManager = AudioDeviceManager(context)
) {

    /**
     * Applies the user's selected AudioProfile for an active call session.
     */
    fun applyProfileForCallSession(
        profile: AudioProfile,
        globalExperimentalDspEnabled: Boolean
    ): AppliedEnhancementResult {
        val preCallVol = volumeController.capturePreCallSnapshotIfNeeded()
        val currentVolState = volumeController.refreshState()

        if (!profile.enabled || profile.enhancementMode == EnhancementMode.DISABLED) {
            DiagnosticLogger.log(
                "AUDIO_ENGINE",
                "Profile [${profile.profileName}] is in Disabled Mode. Monitoring call without modifying volume or DSP."
            )
            return AppliedEnhancementResult(
                previousVolume = preCallVol,
                appliedVolume = currentVolState.currentCallVolume,
                maxVolume = currentVolState.maxCallVolume,
                enhancementStatus = EnhancementStatus.INACTIVE,
                statusNote = "Profile [${profile.deviceType.shortLabel}] is set to Disabled Mode. No audio modifications applied."
            )
        }

        // Step 1: Apply permitted STREAM_VOICE_CALL volume
        val volResult = volumeController.applyPermittedCallVolume(
            autoMax = profile.autoMaxCallVolume,
            targetPercent = profile.targetVolumePercent
        )
        val afterVolState = volumeController.refreshState()
        val volumeSucceeded = volResult.isSuccess

        // Step 2: Check whether Experimental DSP Mode should also be attempted
        val wantsExperimentalDsp = globalExperimentalDspEnabled &&
            profile.enhancementMode == EnhancementMode.EXPERIMENTAL

        if (!wantsExperimentalDsp) {
            val status = if (volumeSucceeded) {
                EnhancementStatus.VERIFIED_VOLUME_APPLIED
            } else {
                EnhancementStatus.ERROR
            }
            val note = if (volumeSucceeded) {
                "Verified: STREAM_VOICE_CALL set to ${afterVolState.currentCallVolume}/${afterVolState.maxCallVolume} " +
                    "(Pre-call snapshot: $preCallVol/${afterVolState.maxCallVolume}). Media STREAM_MUSIC untouched."
            } else {
                "Could not adjust STREAM_VOICE_CALL: ${volResult.exceptionOrNull()?.message ?: "restricted"}"
            }
            return AppliedEnhancementResult(
                previousVolume = preCallVol,
                appliedVolume = afterVolState.currentCallVolume,
                maxVolume = afterVolState.maxCallVolume,
                enhancementStatus = status,
                statusNote = note
            )
        }

        // Step 3: Attempt Experimental Session 0 DSP attachment and report honestly
        val dspAttached = dspProcessor.activateCallSessionExperimentalDsp(
            gainMb = profile.experimentalGainMb,
            enableVoiceEq = profile.voicePresenceEqEnabled,
            enableLimiter = profile.limiterEnabled
        )

        return if (dspAttached) {
            AppliedEnhancementResult(
                previousVolume = preCallVol,
                appliedVolume = afterVolState.currentCallVolume,
                maxVolume = afterVolState.maxCallVolume,
                enhancementStatus = EnhancementStatus.EXPERIMENTAL_GLOBAL_ATTACHED_UNVERIFIED,
                statusNote = "Permitted call volume set to ${afterVolState.currentCallVolume}/${afterVolState.maxCallVolume}. " +
                    "Experimental Session 0 LoudnessEnhancer (+${profile.experimentalGainMb} mB) attached (hardware call path impact unverified on non-root Android)."
            )
        } else {
            AppliedEnhancementResult(
                previousVolume = preCallVol,
                appliedVolume = afterVolState.currentCallVolume,
                maxVolume = afterVolState.maxCallVolume,
                enhancementStatus = EnhancementStatus.EXPERIMENTAL_REJECTED_BY_HAL,
                statusNote = "Permitted call volume set to ${afterVolState.currentCallVolume}/${afterVolState.maxCallVolume}. " +
                    "Global Session 0 DSP was rejected by Android HAL; standard permitted volume remains active."
            )
        }
    }

    /**
     * Restores previous volume settings and releases any call-session DSP effects when a call ends.
     */
    fun restoreAfterCallSession(): Boolean {
        dspProcessor.releaseCallSessionDsp()
        return volumeController.restorePreCallVolume()
    }

    /**
     * Builds a complete, real-time AudioDiagnostics snapshot.
     */
    fun buildDiagnosticsSnapshot(
        simDetectionActive: Boolean,
        notificationListenerConnected: Boolean,
        activeCallSource: CallSource,
        compatibilityStatus: CompatibilityStatus
    ): AudioDiagnostics {
        val vol = volumeController.refreshState()
        val dsp = dspProcessor.state.value
        val devices = deviceManager.connectedDevices.value
        val activeRoute = deviceManager.activeRouteDescription.value
        val activeCategory = deviceManager.activeCommunicationCategory.value

        return AudioDiagnostics(
            androidVersionLabel = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            deviceModelLabel = "${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE})",
            audioMode = vol.audioModeLabel,
            outputDevices = devices,
            activeRoute = activeRoute,
            activeCategory = activeCategory,
            callVolume = vol.currentCallVolume,
            minCallVolume = vol.minCallVolume,
            maximumCallVolume = vol.maxCallVolume,
            musicVolume = vol.currentMusicVolume,
            maximumMusicVolume = vol.maxMusicVolume,
            dspAvailable = dsp.loudnessEnhancerSupportedByDescriptor || dsp.dynamicsProcessingSupportedByDescriptor,
            loudnessEnhancerAvailable = dsp.loudnessEnhancerSupportedByDescriptor,
            dynamicsProcessingAvailable = dsp.dynamicsProcessingSupportedByDescriptor,
            dspInitialized = dsp.dspInitialized,
            globalSession0Probed = dsp.globalSession0Probed,
            globalSession0Supported = dsp.globalSession0Supported,
            globalSession0Report = dsp.globalSession0Report,
            requestedGainMb = dsp.requestedGainMb,
            actualEffectStatus = dsp.actualEffectStatus,
            verifiedOnCallOutput = dsp.verifiedOnCallOutput,
            internalTestPlayerActive = dsp.internalTestPlayerRunning,
            internalTestAudioSessionId = dsp.internalTestSessionId,
            simDetectionActive = simDetectionActive,
            notificationListenerConnected = notificationListenerConnected,
            activeCallSource = activeCallSource,
            compatibilityStatus = compatibilityStatus,
            lastError = dsp.lastError,
            events = DiagnosticLogger.events.value
        )
    }
}
