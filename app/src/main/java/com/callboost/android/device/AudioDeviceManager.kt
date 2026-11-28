package com.callboost.android.device

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.callboost.android.core.logging.DiagnosticLogger
import com.callboost.android.data.models.ConnectedAudioDevice
import com.callboost.android.data.models.DeviceCategory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Dedicated AudioDeviceManager (Milestone 4).
 * Distinguishes physical device connection from the active voice-call communication route.
 */
class AudioDeviceManager(context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _connectedDevices = MutableStateFlow<List<ConnectedAudioDevice>>(emptyList())
    val connectedDevices: StateFlow<List<ConnectedAudioDevice>> = _connectedDevices.asStateFlow()

    private val _activeCommunicationCategory = MutableStateFlow(DeviceCategory.PHONE_SPEAKER)
    val activeCommunicationCategory: StateFlow<DeviceCategory> = _activeCommunicationCategory.asStateFlow()

    private val _activeRouteDescription = MutableStateFlow("Handset Earpiece / Speaker")
    val activeRouteDescription: StateFlow<String> = _activeRouteDescription.asStateFlow()

    private var callbackRegistered = false

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            refreshDevices(logChanges = true)
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            refreshDevices(logChanges = true)
        }
    }

    private var commDeviceListener: Any? = null

    fun startMonitoring() {
        if (!callbackRegistered) {
            try {
                audioManager.registerAudioDeviceCallback(deviceCallback, mainHandler)
                callbackRegistered = true
            } catch (e: Exception) {
                DiagnosticLogger.log(
                    "DEVICE_MGR",
                    "Failed to register AudioDeviceCallback: ${e.message}",
                    isWarningOrError = true
                )
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && commDeviceListener == null) {
            try {
                val listener = AudioManager.OnCommunicationDeviceChangedListener { device ->
                    val label = device?.let { describeDeviceType(it.type) } ?: "Default Route"
                    DiagnosticLogger.log("DEVICE_MGR", "Active communication route changed to $label")
                    refreshDevices(logChanges = false)
                }
                audioManager.addOnCommunicationDeviceChangedListener(
                    { command -> mainHandler.post(command) },
                    listener
                )
                commDeviceListener = listener
            } catch (_: Exception) {
                // Ignore on customized ROMs that restrict listener registration
            }
        }
        refreshDevices(logChanges = true)
    }

    fun stopMonitoring() {
        if (callbackRegistered) {
            try {
                audioManager.unregisterAudioDeviceCallback(deviceCallback)
            } catch (_: Exception) {
            }
            callbackRegistered = false
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val listener = commDeviceListener as? AudioManager.OnCommunicationDeviceChangedListener
            if (listener != null) {
                try {
                    audioManager.removeOnCommunicationDeviceChangedListener(listener)
                } catch (_: Exception) {
                }
            }
            commDeviceListener = null
        }
    }

    /**
     * Queries physical output devices and resolves the active communication route separately.
     */
    fun refreshDevices(logChanges: Boolean = false) {
        try {
            val rawOutputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            val activeCommDeviceId: Int? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                try {
                    audioManager.communicationDevice?.id
                } catch (_: Exception) {
                    null
                }
            } else {
                null
            }

            val mapped = rawOutputs
                .filter { it.isSink }
                .map { info ->
                    val category = classifyDeviceCategory(info.type)
                    val typeLabel = describeDeviceType(info.type)
                    val productName = info.productName?.toString()?.takeIf { it.isNotBlank() } ?: typeLabel
                    val isCommRoute = if (activeCommDeviceId != null) {
                        info.id == activeCommDeviceId
                    } else {
                        isLegacyActiveCommunicationEndpoint(info.type)
                    }
                    ConnectedAudioDevice(
                        id = info.id,
                        productName = productName,
                        typeConstant = info.type,
                        typeLabel = typeLabel,
                        category = category,
                        isCommunicationRoute = isCommRoute,
                        isSink = info.isSink
                    )
                }
                .distinctBy { "${it.typeConstant}_${it.productName}" }

            _connectedDevices.value = mapped

            // Determine active route priority:
            // 1. Explicit communication device reported by Android 12+ (API 31+)
            // 2. Connected Wired IEM / Headset (primary use case of CallBoost)
            // 3. Active Bluetooth SCO / BLE headset
            // 4. Built-in earpiece / speaker
            val activeCommDevice = mapped.firstOrNull { it.isCommunicationRoute }
            val wiredDevice = mapped.firstOrNull { it.category == DeviceCategory.WIRED_IEM }
            val btDevice = mapped.firstOrNull { it.category == DeviceCategory.BLUETOOTH }
            val speakerDevice = mapped.firstOrNull { it.category == DeviceCategory.PHONE_SPEAKER }

            val resolvedDevice = when {
                activeCommDevice != null && activeCommDevice.category != DeviceCategory.PHONE_SPEAKER -> activeCommDevice
                wiredDevice != null -> wiredDevice
                btDevice != null -> btDevice
                activeCommDevice != null -> activeCommDevice
                else -> speakerDevice
            }

            val newCategory = resolvedDevice?.category ?: DeviceCategory.PHONE_SPEAKER
            val newDesc = if (resolvedDevice != null) {
                val commTag = if (resolvedDevice.isCommunicationRoute) " [Active Comms Route]" else " [Connected Endpoint]"
                "${resolvedDevice.productName} (${resolvedDevice.typeLabel})$commTag"
            } else {
                "Built-in Handset Earpiece / Speaker"
            }

            val previousDesc = _activeRouteDescription.value
            _activeCommunicationCategory.value = newCategory
            _activeRouteDescription.value = newDesc

            if (logChanges && previousDesc != newDesc) {
                DiagnosticLogger.log(
                    "DEVICE_MGR",
                    "Audio route resolved: $newDesc -> Profile [${newCategory.shortLabel}]"
                )
            }
        } catch (e: Exception) {
            DiagnosticLogger.log(
                "DEVICE_MGR",
                "Error querying audio devices: ${e.message}",
                isWarningOrError = true
            )
        }
    }

    @Suppress("DEPRECATION")
    private fun isLegacyActiveCommunicationEndpoint(type: Int): Boolean {
        return when (type) {
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_USB_DEVICE -> true
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> audioManager.isBluetoothScoOn
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> audioManager.isSpeakerphoneOn
            AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> !audioManager.isSpeakerphoneOn && !audioManager.isBluetoothScoOn
            else -> false
        }
    }

    fun classifyDeviceCategory(type: Int): DeviceCategory = when (type) {
        AudioDeviceInfo.TYPE_WIRED_HEADSET,
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
        AudioDeviceInfo.TYPE_USB_HEADSET,
        AudioDeviceInfo.TYPE_USB_DEVICE,
        AudioDeviceInfo.TYPE_USB_ACCESSORY,
        AudioDeviceInfo.TYPE_LINE_ANALOG,
        AudioDeviceInfo.TYPE_AUX_LINE -> DeviceCategory.WIRED_IEM

        AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
        AudioDeviceInfo.TYPE_BLE_HEADSET,
        AudioDeviceInfo.TYPE_BLE_SPEAKER,
        AudioDeviceInfo.TYPE_BLE_BROADCAST,
        AudioDeviceInfo.TYPE_HEARING_AID -> DeviceCategory.BLUETOOTH

        else -> DeviceCategory.PHONE_SPEAKER
    }

    fun describeDeviceType(type: Int): String = when (type) {
        AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> "Built-in Earpiece"
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Built-in Speaker"
        AudioDeviceInfo.TYPE_WIRED_HEADSET -> "3.5mm Wired Headset (Mic)"
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> "3.5mm Wired IEM / Headphones"
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "Bluetooth SCO (Voice Call)"
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "Bluetooth A2DP (Media)"
        AudioDeviceInfo.TYPE_USB_DEVICE -> "USB-C DAC Audio Device"
        AudioDeviceInfo.TYPE_USB_HEADSET -> "USB-C Wired Headset / IEM"
        AudioDeviceInfo.TYPE_BLE_HEADSET -> "BLE Audio Headset"
        AudioDeviceInfo.TYPE_BLE_SPEAKER -> "BLE Audio Speaker"
        AudioDeviceInfo.TYPE_HEARING_AID -> "Hearing Aid Profile"
        else -> "Audio Endpoint ($type)"
    }
}
