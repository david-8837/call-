package com.callboost.android.presentation

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.callboost.android.audio.AudioDiagnostics
import com.callboost.android.audio.CallVolumeState
import com.callboost.android.audio.DspTelemetryState
import com.callboost.android.core.logging.DiagnosticLogger
import com.callboost.android.core.permissions.PermissionChecker
import com.callboost.android.core.permissions.PermissionStatusSnapshot
import com.callboost.android.data.models.AppSettings
import com.callboost.android.data.models.AudioProfile
import com.callboost.android.data.models.CompatibilityStatus
import com.callboost.android.data.models.ConnectedAudioDevice
import com.callboost.android.data.models.DashboardStatusLabel
import com.callboost.android.data.models.DeviceCategory
import com.callboost.android.data.models.DiagnosticEvent
import com.callboost.android.data.models.EnhancementMode
import com.callboost.android.data.preferences.CallBoostPreferences
import com.callboost.android.data.preferences.callBoostDataStore
import com.callboost.android.data.repository.CallBoostRepository
import com.callboost.android.detection.SimTelephonyState
import com.callboost.android.detection.VoipCallDetector
import com.callboost.android.device.DeviceProfileDefaults
import com.callboost.android.service.CallBoostService
import com.callboost.android.session.CallSession
import com.callboost.android.session.CallSessionLifecycleState
import com.callboost.android.session.CallSessionManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class CallBoostDestination(val route: String, val label: String) {
    DASHBOARD("dashboard", "Dashboard"),
    PROFILES("profiles", "Profiles & Lab"),
    DIAGNOSTICS("diagnostics", "Diagnostics"),
    PERMISSIONS("permissions", "Permissions"),
    SETTINGS("settings", "Settings")
}

data class CallBoostUiState(
    val settings: AppSettings = AppSettings(),
    val profiles: Map<DeviceCategory, AudioProfile> = DeviceProfileDefaults.allDefaults(),
    val activeSession: CallSession = CallSession.idle(),
    val volumeState: CallVolumeState? = null,
    val dspState: DspTelemetryState = DspTelemetryState(),
    val connectedDevices: List<ConnectedAudioDevice> = emptyList(),
    val activeDeviceCategory: DeviceCategory = DeviceCategory.PHONE_SPEAKER,
    val activeRouteDescription: String = "Handset Earpiece / Speaker",
    val permissions: PermissionStatusSnapshot = PermissionStatusSnapshot(
        readPhoneStateGranted = false,
        notificationListenerEnabled = false,
        postNotificationsGranted = true,
        modifyAudioSettingsGranted = true
    ),
    val dashboardStatusLabel: DashboardStatusLabel = DashboardStatusLabel.MONITORING,
    val diagnostics: AudioDiagnostics? = null,
    val events: List<DiagnosticEvent> = emptyList(),
    val backgroundServiceActive: Boolean = false
)

class CallBoostViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext: Context = application.applicationContext
    private val repository = CallBoostRepository(
        CallBoostPreferences(appContext.callBoostDataStore)
    )
    val sessionManager = CallSessionManager(appContext)

    private val _permissions = MutableStateFlow(PermissionChecker.checkPermissions(appContext))
    private val _settings = MutableStateFlow(AppSettings())
    private val _profiles = MutableStateFlow(DeviceProfileDefaults.allDefaults())

    val uiState: StateFlow<CallBoostUiState> = combine(
        _settings,
        _profiles,
        sessionManager.session,
        sessionManager.audioEngine.volumeController.volumeState,
        sessionManager.audioEngine.dspProcessor.state,
        sessionManager.audioEngine.deviceManager.connectedDevices,
        sessionManager.audioEngine.deviceManager.activeCommunicationCategory,
        sessionManager.audioEngine.deviceManager.activeRouteDescription,
        _permissions,
        DiagnosticLogger.events
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val settings = values[0] as AppSettings
        @Suppress("UNCHECKED_CAST")
        val profiles = values[1] as Map<DeviceCategory, AudioProfile>
        val session = values[2] as CallSession
        val volume = values[3] as CallVolumeState
        val dsp = values[4] as DspTelemetryState
        @Suppress("UNCHECKED_CAST")
        val devices = values[5] as List<ConnectedAudioDevice>
        val activeCategory = values[6] as DeviceCategory
        val activeRouteDesc = values[7] as String
        val perms = values[8] as PermissionStatusSnapshot
        @Suppress("UNCHECKED_CAST")
        val events = values[9] as List<DiagnosticEvent>

        val statusLabel = computeDashboardStatusLabel(
            settings = settings,
            session = session,
            perms = perms,
            dsp = dsp
        )

        val currentProfile = profiles[activeCategory]
            ?: DeviceProfileDefaults.defaultProfileFor(activeCategory)

        val diag = sessionManager.audioEngine.buildDiagnosticsSnapshot(
            simDetectionActive = sessionManager.simCallDetector.isRegistered.value,
            notificationListenerConnected = VoipCallDetector.listenerConnected.value || perms.notificationListenerEnabled,
            activeCallSource = session.callSource,
            compatibilityStatus = currentProfile.compatibilityStatus
        )

        CallBoostUiState(
            settings = settings,
            profiles = profiles,
            activeSession = session,
            volumeState = volume,
            dspState = dsp,
            connectedDevices = devices,
            activeDeviceCategory = activeCategory,
            activeRouteDescription = activeRouteDesc,
            permissions = perms,
            dashboardStatusLabel = statusLabel,
            diagnostics = diag,
            events = events,
            backgroundServiceActive = CallBoostService.isRunning
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = CallBoostUiState(
            permissions = PermissionChecker.checkPermissions(appContext)
        )
    )

    init {
        DiagnosticLogger.log("SYSTEM", "CallBoost v0.1.0 Audio Engineering Engine initialized.")

        viewModelScope.launch {
            repository.appSettings.collect { loadedSettings ->
                _settings.value = loadedSettings
                sessionManager.syncPreferences(loadedSettings, _profiles.value)
                syncBackgroundService(loadedSettings)
            }
        }

        viewModelScope.launch {
            repository.profiles.collect { loadedProfiles ->
                _profiles.value = loadedProfiles
                sessionManager.syncPreferences(_settings.value, loadedProfiles)
            }
        }

        refreshPermissionsAndHardwareState()
    }

    private fun computeDashboardStatusLabel(
        settings: AppSettings,
        session: CallSession,
        perms: PermissionStatusSnapshot,
        dsp: DspTelemetryState
    ): DashboardStatusLabel {
        return when {
            !settings.monitoringEnabled -> DashboardStatusLabel.SERVICE_PAUSED
            session.callState == CallSessionLifecycleState.UNSUPPORTED -> DashboardStatusLabel.UNSUPPORTED
            session.callState == CallSessionLifecycleState.RINGING ||
                session.callState == CallSessionLifecycleState.DETECTED -> DashboardStatusLabel.CALL_DETECTED
            session.callState == CallSessionLifecycleState.ACTIVE ||
                session.callState == CallSessionLifecycleState.ROUTING ||
                session.callState == CallSessionLifecycleState.ENHANCING ||
                session.callState == CallSessionLifecycleState.MONITORING -> {
                if (settings.experimentalDspEnabled || dsp.internalTestPlayerRunning) {
                    DashboardStatusLabel.EXPERIMENTAL
                } else {
                    DashboardStatusLabel.ACTIVE_CALL
                }
            }
            dsp.internalTestPlayerRunning -> DashboardStatusLabel.EXPERIMENTAL
            !perms.readPhoneStateGranted && !perms.notificationListenerEnabled -> DashboardStatusLabel.PERMISSION_REQUIRED
            settings.experimentalDspEnabled -> DashboardStatusLabel.EXPERIMENTAL
            perms.readPhoneStateGranted || perms.notificationListenerEnabled -> DashboardStatusLabel.MONITORING
            else -> DashboardStatusLabel.ENHANCEMENT_AVAILABLE
        }
    }

    fun refreshPermissionsAndHardwareState() {
        val checked = PermissionChecker.checkPermissions(appContext)
        _permissions.value = checked
        sessionManager.refreshDetectorsAndAudioState()
    }

    private fun syncBackgroundService(settings: AppSettings) {
        if (settings.monitoringEnabled && settings.notificationEnabled && _permissions.value.postNotificationsGranted) {
            CallBoostService.startOrUpdate(
                appContext,
                "Active Profile: ${settings.selectedProfile.shortLabel} • Monitoring Calls"
            )
        } else {
            CallBoostService.stop(appContext)
        }
    }

    // --- Settings Actions ---

    fun setMonitoringEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(monitoringEnabled = enabled) }
            DiagnosticLogger.log("SETTINGS", "Automatic session monitoring set to $enabled")
        }
    }

    fun setSimDetectionEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(simDetectionEnabled = enabled) }
            DiagnosticLogger.log("SETTINGS", "Cellular SIM call detection set to $enabled")
        }
    }

    fun setVoipDetectionEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(voipDetectionEnabled = enabled) }
            DiagnosticLogger.log("SETTINGS", "VoIP notification call detection set to $enabled")
        }
    }

    fun setExperimentalDspEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(experimentalDspEnabled = enabled) }
            DiagnosticLogger.log("SETTINGS", "Experimental DSP master toggle set to $enabled")
            if (!enabled) {
                sessionManager.audioEngine.dspProcessor.releaseCallSessionDsp()
            }
        }
    }

    fun setNotificationEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(notificationEnabled = enabled) }
        }
    }

    fun selectActiveProfileTab(category: DeviceCategory) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(selectedProfile = category) }
        }
    }

    // --- Profile & DSP Actions ---

    fun updateProfile(updated: AudioProfile) {
        viewModelScope.launch {
            repository.saveProfile(updated)
            sessionManager.audioEngine.dspProcessor.updateLiveDspParameters(
                gainMb = updated.experimentalGainMb,
                enableVoiceEq = updated.voicePresenceEqEnabled,
                enableLimiter = updated.limiterEnabled
            )
            DiagnosticLogger.log(
                "PROFILES",
                "Saved profile [${updated.deviceType.shortLabel}]: mode=${updated.enhancementMode.name}, " +
                    "autoMax=${updated.autoMaxCallVolume}, targetVol=${updated.targetVolumePercent}%, " +
                    "gain=${updated.experimentalGainMb}mB, voiceEQ=${updated.voicePresenceEqEnabled}, limiter=${updated.limiterEnabled}"
            )
        }
    }

    fun resetAllProfilesToDefault() {
        viewModelScope.launch {
            repository.resetProfiles()
            DiagnosticLogger.log("PROFILES", "Reset all device audio profiles to factory engineering defaults.")
        }
    }

    // --- Volume & Session Control Actions ---

    fun setCallVolumeIndexDirect(index: Int) {
        sessionManager.audioEngine.volumeController.setCallVolumeIndexDirect(index)
    }

    fun maximizePermittedCallVolumeNow() {
        sessionManager.audioEngine.volumeController.capturePreCallSnapshotIfNeeded()
        sessionManager.audioEngine.volumeController.applyPermittedCallVolume(
            autoMax = true,
            targetPercent = 100
        )
    }

    fun restorePreCallVolumeNow() {
        sessionManager.terminateAndRestoreSession("User triggered immediate audio settings restoration.")
    }

    fun toggleManualCallSession() {
        sessionManager.toggleManualCallSession()
    }

    /**
     * Allows testing the SIM call state machine lifecycle directly from Diagnostics or automated tests.
     */
    fun triggerDiagnosticSimStateTransition(state: SimTelephonyState) {
        DiagnosticLogger.log("DIAGNOSTICS", "Triggered diagnostic SIM state transition -> $state")
        sessionManager.onSimTelephonyStateChanged(state)
    }

    // --- DSP Lab & Compatibility Probe Actions ---

    fun runGlobalSession0CompatibilityProbe() {
        val currentCat = _settings.value.selectedProfile
        val currentProfile = _profiles.value[currentCat]
            ?: DeviceProfileDefaults.defaultProfileFor(currentCat)

        val compatResult = sessionManager.audioEngine.dspProcessor
            .runGlobalSession0CompatibilityProbe(currentProfile.experimentalGainMb)

        viewModelScope.launch {
            repository.saveProfile(currentProfile.copy(compatibilityStatus = compatResult))
        }
    }

    fun toggleInternalVoiceTestPlayer(useVoiceCommunicationStream: Boolean = true) {
        val dsp = sessionManager.audioEngine.dspProcessor
        if (dsp.state.value.internalTestPlayerRunning) {
            dsp.stopInternalVoiceTestPlayer()
        } else {
            val currentCat = _settings.value.selectedProfile
            val profile = _profiles.value[currentCat]
                ?: DeviceProfileDefaults.defaultProfileFor(currentCat)
            dsp.startInternalVoiceTestPlayer(
                gainMb = profile.experimentalGainMb,
                enableVoiceEq = profile.voicePresenceEqEnabled,
                enableLimiter = profile.limiterEnabled,
                useVoiceCommunicationStream = useVoiceCommunicationStream
            )
        }
    }

    fun stopInternalVoiceTestPlayer() {
        sessionManager.audioEngine.dspProcessor.stopInternalVoiceTestPlayer()
    }

    fun clearDiagnosticLogs() {
        DiagnosticLogger.clear()
    }

    override fun onCleared() {
        sessionManager.audioEngine.dspProcessor.stopInternalVoiceTestPlayer()
        sessionManager.audioEngine.deviceManager.stopMonitoring()
        sessionManager.simCallDetector.stopListening()
        super.onCleared()
    }
}
