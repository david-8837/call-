package com.callboost.android.session

import android.content.Context
import com.callboost.android.audio.AudioEngine
import com.callboost.android.core.logging.DiagnosticLogger
import com.callboost.android.data.models.AppSettings
import com.callboost.android.data.models.AudioProfile
import com.callboost.android.data.models.CallSource
import com.callboost.android.data.models.DeviceCategory
import com.callboost.android.data.models.EnhancementMode
import com.callboost.android.data.models.EnhancementStatus
import com.callboost.android.detection.SimCallDetector
import com.callboost.android.detection.SimTelephonyState
import com.callboost.android.detection.VoipCallDetector
import com.callboost.android.detection.VoipCallEvent
import com.callboost.android.device.DeviceProfileDefaults
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Central Automatic Call Session Manager (Section 7 / Milestone 7).
 * Coordinates SIM call detection, VoIP notification detection, manual call-mode fallback,
 * audio routing detection, profile selection, volume control, experimental DSP activation,
 * and deterministic restoration of previous settings.
 */
class CallSessionManager(
    context: Context,
    val audioEngine: AudioEngine = AudioEngine(context),
    dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate
) {

    private val scope = CoroutineScope(SupervisorJob() + dispatcher)

    @Volatile
    private var currentSettings: AppSettings = AppSettings()

    @Volatile
    private var currentProfiles: Map<DeviceCategory, AudioProfile> = DeviceProfileDefaults.allDefaults()

    private val _session = MutableStateFlow(
        CallSession.idle(
            activeDevice = audioEngine.deviceManager.activeCommunicationCategory.value,
            activeDeviceName = audioEngine.deviceManager.activeRouteDescription.value,
            currentVolume = audioEngine.volumeController.volumeState.value.currentCallVolume,
            maxVolume = audioEngine.volumeController.volumeState.value.maxCallVolume
        )
    )
    val session: StateFlow<CallSession> = _session.asStateFlow()

    @Volatile
    private var activeDeduplicationKey: String? = null

    val simCallDetector = SimCallDetector(context) { simState ->
        onSimTelephonyStateChanged(simState)
    }

    init {
        audioEngine.deviceManager.startMonitoring()

        VoipCallDetector.registerSessionCallback { voipEvent ->
            onVoipCallEventChanged(voipEvent)
        }

        // Observe mid-call audio device route changes (e.g. user plugs in Wired IEM during an active call)
        scope.launch {
            audioEngine.deviceManager.activeCommunicationCategory.collectLatest { newCategory ->
                val current = _session.value
                if (current.callState.isCallInProgress && current.outputDevice != newCategory) {
                    DiagnosticLogger.log(
                        "SESSION_MGR",
                        "Mid-call audio device change detected (${current.outputDevice.shortLabel} -> ${newCategory.shortLabel}). Re-applying profile."
                    )
                    transitionThroughRoutingAndEnhancement(
                        sessionId = current.sessionId,
                        source = current.callSource,
                        startedAt = current.startedAt,
                        detectedAt = current.detectedAt
                    )
                } else if (!current.callState.isCallInProgress) {
                    val vol = audioEngine.volumeController.refreshState()
                    _session.value = current.copy(
                        outputDevice = newCategory,
                        outputDeviceName = audioEngine.deviceManager.activeRouteDescription.value,
                        appliedProfileName = (currentProfiles[newCategory] ?: DeviceProfileDefaults.defaultProfileFor(newCategory)).profileName,
                        appliedCallVolume = vol.currentCallVolume,
                        maxCallVolume = vol.maxCallVolume
                    )
                }
            }
        }
    }

    fun syncPreferences(
        settings: AppSettings,
        profiles: Map<DeviceCategory, AudioProfile>
    ) {
        val wasMonitoring = currentSettings.monitoringEnabled
        val wasSimEnabled = currentSettings.simDetectionEnabled
        currentSettings = settings
        currentProfiles = profiles

        if (settings.monitoringEnabled && settings.simDetectionEnabled) {
            simCallDetector.startListening()
        } else if (!settings.monitoringEnabled || !settings.simDetectionEnabled) {
            if (wasMonitoring || wasSimEnabled) {
                simCallDetector.stopListening()
            }
        }

        // If monitoring was turned off while a session was active, restore immediately
        if (!settings.monitoringEnabled && _session.value.callState.isCallInProgress) {
            DiagnosticLogger.log("SESSION_MGR", "Monitoring disabled during active session. Restoring settings.")
            terminateAndRestoreSession("Monitoring paused by user.")
        }
    }

    fun refreshDetectorsAndAudioState() {
        audioEngine.deviceManager.refreshDevices(logChanges = false)
        audioEngine.volumeController.refreshState()
        if (currentSettings.monitoringEnabled && currentSettings.simDetectionEnabled) {
            simCallDetector.startListening()
        }
    }

    /**
     * Handles SIM telephony state transitions (CALL_STATE_RINGING, CALL_STATE_OFFHOOK, CALL_STATE_IDLE).
     */
    internal fun onSimTelephonyStateChanged(simState: SimTelephonyState) {
        if (!currentSettings.monitoringEnabled || !currentSettings.simDetectionEnabled) {
            return
        }

        when (simState) {
            SimTelephonyState.RINGING -> {
                val dedupKey = "SIM_RINGING"
                if (activeDeduplicationKey == dedupKey || activeDeduplicationKey == "SIM_ACTIVE") return
                activeDeduplicationKey = dedupKey

                val now = System.currentTimeMillis()
                val vol = audioEngine.volumeController.refreshState()
                val routeCat = audioEngine.deviceManager.activeCommunicationCategory.value
                val routeDesc = audioEngine.deviceManager.activeRouteDescription.value

                _session.value = CallSession(
                    sessionId = "sim-${UUID.randomUUID().toString().take(8)}",
                    callSource = CallSource.SIM_CELLULAR,
                    callState = CallSessionLifecycleState.RINGING,
                    startedAt = now,
                    detectedAt = now,
                    outputDevice = routeCat,
                    outputDeviceName = routeDesc,
                    appliedProfileName = (currentProfiles[routeCat] ?: DeviceProfileDefaults.defaultProfileFor(routeCat)).profileName,
                    appliedEnhancementMode = EnhancementMode.STANDARD,
                    previousCallVolume = vol.currentCallVolume,
                    appliedCallVolume = vol.currentCallVolume,
                    maxCallVolume = vol.maxCallVolume,
                    requestedExperimentalGainMb = 0,
                    enhancementStatus = EnhancementStatus.INACTIVE,
                    statusNote = "Incoming cellular call ringing. Waiting for off-hook active state before applying call profile."
                )
            }

            SimTelephonyState.OFFHOOK -> {
                val dedupKey = "SIM_ACTIVE"
                if (activeDeduplicationKey == dedupKey) return
                activeDeduplicationKey = dedupKey

                val now = System.currentTimeMillis()
                val existingId = _session.value.sessionId.takeIf { it.startsWith("sim-") }
                    ?: "sim-${UUID.randomUUID().toString().take(8)}"

                scope.launch {
                    transitionThroughRoutingAndEnhancement(
                        sessionId = existingId,
                        source = CallSource.SIM_CELLULAR,
                        startedAt = now,
                        detectedAt = _session.value.detectedAt.takeIf { it > 0L } ?: now
                    )
                }
            }

            SimTelephonyState.IDLE -> {
                if (_session.value.callSource == CallSource.SIM_CELLULAR &&
                    _session.value.callState != CallSessionLifecycleState.IDLE
                ) {
                    terminateAndRestoreSession("Cellular SIM call ended. Pre-call audio settings restored.")
                }
            }
        }
    }

    /**
     * Handles VoIP notification call detector events (WhatsApp, Telegram, Discord, Signal, Messenger).
     */
    internal fun onVoipCallEventChanged(event: VoipCallEvent?) {
        if (!currentSettings.monitoringEnabled || !currentSettings.voipDetectionEnabled) {
            return
        }

        // Do not override an active SIM cellular call
        if (_session.value.callSource == CallSource.SIM_CELLULAR &&
            _session.value.callState.isCallInProgress
        ) {
            return
        }

        if (event == null) {
            if (_session.value.callSource != CallSource.NONE &&
                _session.value.callSource != CallSource.SIM_CELLULAR &&
                _session.value.callSource != CallSource.MANUAL_OVERRIDE
            ) {
                terminateAndRestoreSession("VoIP call session ended. Pre-call audio settings restored.")
            }
            return
        }

        val stateTag = if (event.isRinging) "RINGING" else "ACTIVE"
        val dedupKey = "VOIP_${event.sessionKey}_$stateTag"
        if (activeDeduplicationKey == dedupKey) {
            return
        }
        activeDeduplicationKey = dedupKey

        val now = System.currentTimeMillis()
        val sessionId = "voip-${UUID.randomUUID().toString().take(8)}"

        if (event.isRinging && !event.isActive) {
            val vol = audioEngine.volumeController.refreshState()
            val routeCat = audioEngine.deviceManager.activeCommunicationCategory.value
            _session.value = CallSession(
                sessionId = sessionId,
                callSource = event.source,
                callState = CallSessionLifecycleState.DETECTED,
                startedAt = now,
                detectedAt = now,
                outputDevice = routeCat,
                outputDeviceName = audioEngine.deviceManager.activeRouteDescription.value,
                appliedProfileName = (currentProfiles[routeCat] ?: DeviceProfileDefaults.defaultProfileFor(routeCat)).profileName,
                appliedEnhancementMode = EnhancementMode.STANDARD,
                previousCallVolume = vol.currentCallVolume,
                appliedCallVolume = vol.currentCallVolume,
                maxCallVolume = vol.maxCallVolume,
                requestedExperimentalGainMb = 0,
                enhancementStatus = EnhancementStatus.INACTIVE,
                statusNote = "Incoming ${event.source.displayName} detected (${event.confidence.label})."
            )
        } else {
            scope.launch {
                transitionThroughRoutingAndEnhancement(
                    sessionId = sessionId,
                    source = event.source,
                    startedAt = now,
                    detectedAt = now
                )
            }
        }
    }

    /**
     * Manual Call-Mode Fallback (Section 4.B / Milestone 3).
     * Allows user to manually activate or stop a CallBoost session when a VoIP app's notification is hidden.
     */
    fun toggleManualCallSession() {
        val current = _session.value
        if (current.callState.isCallInProgress) {
            terminateAndRestoreSession("Manual call session ended by user. Pre-call settings restored.")
        } else {
            val now = System.currentTimeMillis()
            val sessionId = "manual-${UUID.randomUUID().toString().take(8)}"
            activeDeduplicationKey = "MANUAL_$sessionId"
            DiagnosticLogger.log("SESSION_MGR", "User triggered Manual Call-Mode Override session ($sessionId).")
            scope.launch {
                transitionThroughRoutingAndEnhancement(
                    sessionId = sessionId,
                    source = CallSource.MANUAL_OVERRIDE,
                    startedAt = now,
                    detectedAt = now
                )
            }
        }
    }

    /**
     * Executes the explicit CallBoost state machine progression:
     * ACTIVE -> ROUTING -> ENHANCING -> MONITORING
     */
    private suspend fun transitionThroughRoutingAndEnhancement(
        sessionId: String,
        source: CallSource,
        startedAt: Long,
        detectedAt: Long
    ) {
        try {
            // 1. ACTIVE state
            audioEngine.deviceManager.refreshDevices(logChanges = false)
            val routeCat = audioEngine.deviceManager.activeCommunicationCategory.value
            val routeName = audioEngine.deviceManager.activeRouteDescription.value
            val profile = currentProfiles[routeCat] ?: DeviceProfileDefaults.defaultProfileFor(routeCat)
            val volSnapshot = audioEngine.volumeController.refreshState()

            _session.value = CallSession(
                sessionId = sessionId,
                callSource = source,
                callState = CallSessionLifecycleState.ACTIVE,
                startedAt = startedAt,
                detectedAt = detectedAt,
                outputDevice = routeCat,
                outputDeviceName = routeName,
                appliedProfileName = profile.profileName,
                appliedEnhancementMode = profile.enhancementMode,
                previousCallVolume = volSnapshot.savedPreCallVolume ?: volSnapshot.currentCallVolume,
                appliedCallVolume = volSnapshot.currentCallVolume,
                maxCallVolume = volSnapshot.maxCallVolume,
                requestedExperimentalGainMb = profile.experimentalGainMb,
                enhancementStatus = EnhancementStatus.INACTIVE,
                statusNote = "Call active (${source.displayName}). Inspecting communication audio route..."
            )

            // 2. AUDIO ROUTING DETECTION state
            _session.value = _session.value.copy(
                callState = CallSessionLifecycleState.ROUTING,
                statusNote = "Resolved route: $routeName -> Selected profile [${profile.profileName}]"
            )

            // 3. PERMITTED ENHANCEMENT state
            _session.value = _session.value.copy(
                callState = CallSessionLifecycleState.ENHANCING,
                statusNote = "Applying [${profile.enhancementMode.displayName}] for ${routeCat.shortLabel}..."
            )

            val result = audioEngine.applyProfileForCallSession(
                profile = profile,
                globalExperimentalDspEnabled = currentSettings.experimentalDspEnabled
            )

            // 4. MONITORING state
            _session.value = _session.value.copy(
                callState = CallSessionLifecycleState.MONITORING,
                previousCallVolume = result.previousVolume,
                appliedCallVolume = result.appliedVolume,
                maxCallVolume = result.maxVolume,
                enhancementStatus = result.enhancementStatus,
                statusNote = result.statusNote
            )

            DiagnosticLogger.log(
                "SESSION_MGR",
                "Session [$sessionId] in MONITORING state: source=${source.displayName}, " +
                    "route=${routeCat.shortLabel}, volume=${result.appliedVolume}/${result.maxVolume}, " +
                    "status=${result.enhancementStatus.label}"
            )
        } catch (e: Exception) {
            DiagnosticLogger.log(
                "SESSION_MGR",
                "Error during session enhancement transition: ${e.message}",
                isWarningOrError = true
            )
            _session.value = _session.value.copy(
                callState = CallSessionLifecycleState.ERROR,
                enhancementStatus = EnhancementStatus.ERROR,
                statusNote = "Session error: ${e.message}"
            )
        }
    }

    /**
     * Transitions through RESTORING -> IDLE and restores previous volume settings.
     */
    fun terminateAndRestoreSession(reason: String) {
        activeDeduplicationKey = null
        VoipCallDetector.clearActiveSession()

        scope.launch {
            val beforeRestore = _session.value
            _session.value = beforeRestore.copy(
                callState = CallSessionLifecycleState.RESTORING,
                statusNote = "Call ended. Restoring pre-call volume (${beforeRestore.previousCallVolume}/${beforeRestore.maxCallVolume})..."
            )

            val restoredOk = audioEngine.restoreAfterCallSession()
            val afterVol = audioEngine.volumeController.refreshState()
            delay(180)

            _session.value = CallSession.idle(
                activeDevice = audioEngine.deviceManager.activeCommunicationCategory.value,
                activeDeviceName = audioEngine.deviceManager.activeRouteDescription.value,
                currentVolume = afterVol.currentCallVolume,
                maxVolume = afterVol.maxCallVolume
            ).copy(
                enhancementStatus = if (restoredOk) EnhancementStatus.RESTORED else EnhancementStatus.ERROR,
                statusNote = reason
            )
        }
    }

    /**
     * Stops detectors, releases audio/DSP resources, and cancels the session coroutine scope.
     */
    fun release() {
        simCallDetector.stopListening()
        audioEngine.deviceManager.stopMonitoring()
        audioEngine.dspProcessor.release()
        scope.cancel()
    }
}
