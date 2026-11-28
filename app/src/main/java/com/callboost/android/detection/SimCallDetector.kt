package com.callboost.android.detection

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.PhoneStateListener
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import com.callboost.android.core.logging.DiagnosticLogger
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class SimTelephonyState {
    IDLE,
    RINGING,
    OFFHOOK
}

/**
 * Normal cellular SIM call detector (Section 4.A / Milestone 2).
 * Uses TelephonyCallback.CallStateListener on Android 12+ (API 31+) with
 * backward-compatible PhoneStateListener fallback for Android 10-11 (API 29-30).
 */
class SimCallDetector(
    private val context: Context,
    private val onCallStateChanged: (SimTelephonyState) -> Unit
) {

    private val telephonyManager =
        context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager

    private val _isRegistered = MutableStateFlow(false)
    val isRegistered: StateFlow<Boolean> = _isRegistered.asStateFlow()

    private val _currentSimState = MutableStateFlow(SimTelephonyState.IDLE)
    val currentSimState: StateFlow<SimTelephonyState> = _currentSimState.asStateFlow()

    private var api31Callback: Any? = null

    @Suppress("DEPRECATION")
    private var legacyListener: PhoneStateListener? = null

    fun startListening(): Boolean {
        if (_isRegistered.value) return true

        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasPermission) {
            DiagnosticLogger.log(
                "SIM_DETECTOR",
                "Cannot register Telephony listener: READ_PHONE_STATE permission not granted.",
                isWarningOrError = true
            )
            _isRegistered.value = false
            return false
        }

        val tm = telephonyManager ?: run {
            DiagnosticLogger.log("SIM_DETECTOR", "TelephonyManager service unavailable on device.", true)
            return false
        }

        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                registerApi31Callback(tm)
            } else {
                registerLegacyListener(tm)
            }
            _isRegistered.value = true
            DiagnosticLogger.log("SIM_DETECTOR", "SIM cellular call state detector registered and active.")
            true
        } catch (e: SecurityException) {
            _isRegistered.value = false
            DiagnosticLogger.log("SIM_DETECTOR", "SecurityException registering SIM detector: ${e.message}", true)
            false
        } catch (e: Exception) {
            _isRegistered.value = false
            DiagnosticLogger.log("SIM_DETECTOR", "Failed registering SIM detector: ${e.message}", true)
            false
        }
    }

    fun stopListening() {
        val tm = telephonyManager
        if (tm != null && _isRegistered.value) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    unregisterApi31Callback(tm)
                } else {
                    unregisterLegacyListener(tm)
                }
            } catch (_: Exception) {
            }
        }
        _isRegistered.value = false
        DiagnosticLogger.log("SIM_DETECTOR", "SIM cellular call state detector unregistered.")
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun registerApi31Callback(tm: TelephonyManager) {
        val callback = object : TelephonyCallback(), TelephonyCallback.CallStateListener {
            override fun onCallStateChanged(state: Int) {
                handleRawTelephonyState(state)
            }
        }
        tm.registerTelephonyCallback(context.mainExecutor, callback)
        api31Callback = callback
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun unregisterApi31Callback(tm: TelephonyManager) {
        val cb = api31Callback as? TelephonyCallback ?: return
        tm.unregisterTelephonyCallback(cb)
        api31Callback = null
    }

    @Suppress("DEPRECATION")
    private fun registerLegacyListener(tm: TelephonyManager) {
        val listener = object : PhoneStateListener() {
            @Deprecated("Deprecated in Java")
            override fun onCallStateChanged(state: Int, phoneNumber: String?) {
                // Intentionally ignore phoneNumber to preserve strict user privacy
                handleRawTelephonyState(state)
            }
        }
        tm.listen(listener, PhoneStateListener.LISTEN_CALL_STATE)
        legacyListener = listener
    }

    @Suppress("DEPRECATION")
    private fun unregisterLegacyListener(tm: TelephonyManager) {
        val listener = legacyListener ?: return
        tm.listen(listener, PhoneStateListener.LISTEN_NONE)
        legacyListener = null
    }

    internal fun handleRawTelephonyState(state: Int) {
        val mapped = when (state) {
            TelephonyManager.CALL_STATE_RINGING -> SimTelephonyState.RINGING
            TelephonyManager.CALL_STATE_OFFHOOK -> SimTelephonyState.OFFHOOK
            else -> SimTelephonyState.IDLE
        }

        if (_currentSimState.value != mapped) {
            _currentSimState.value = mapped
            DiagnosticLogger.log("SIM_DETECTOR", "Telephony call state transition -> $mapped")
            onCallStateChanged(mapped)
        }
    }
}
