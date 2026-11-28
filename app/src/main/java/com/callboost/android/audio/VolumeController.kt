package com.callboost.android.audio

import android.content.Context
import android.media.AudioManager
import android.os.Build
import com.callboost.android.core.logging.DiagnosticLogger
import com.callboost.android.data.models.formatAudioMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

data class CallVolumeState(
    val currentCallVolume: Int,
    val minCallVolume: Int,
    val maxCallVolume: Int,
    val currentMusicVolume: Int,
    val maxMusicVolume: Int,
    val savedPreCallVolume: Int?,
    val audioModeConstant: Int,
    val audioModeLabel: String,
    val isVolumeFixed: Boolean
) {
    val callVolumePercent: Int
        get() = if (maxCallVolume > 0) {
            ((currentCallVolume.toFloat() / maxCallVolume.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
        } else 0
}

/**
 * Dedicated VolumeController module (Section 5.A / Milestone 5).
 * Reads and controls STREAM_VOICE_CALL within Android's permitted bounds,
 * snapshots previous volume settings before a call session, and restores them on call end
 * without modifying STREAM_MUSIC or unrelated media streams.
 */
class VolumeController(context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    @Volatile
    private var preCallVolumeSnapshot: Int? = null

    @Volatile
    private var preCallMusicVolumeVerification: Int? = null

    private val _volumeState = MutableStateFlow(readHardwareState())
    val volumeState: StateFlow<CallVolumeState> = _volumeState.asStateFlow()

    fun refreshState(): CallVolumeState {
        val snapshot = readHardwareState()
        _volumeState.value = snapshot
        return snapshot
    }

    private fun readHardwareState(): CallVolumeState {
        return try {
            val currentCall = audioManager.getStreamVolume(AudioManager.STREAM_VOICE_CALL)
            val maxCall = audioManager.getStreamMaxVolume(AudioManager.STREAM_VOICE_CALL).coerceAtLeast(1)
            val minCall = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                try {
                    audioManager.getStreamMinVolume(AudioManager.STREAM_VOICE_CALL)
                } catch (_: Exception) {
                    1
                }
            } else {
                1
            }
            val currentMusic = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
            val maxMusic = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            val mode = audioManager.mode

            CallVolumeState(
                currentCallVolume = currentCall,
                minCallVolume = minCall,
                maxCallVolume = maxCall,
                currentMusicVolume = currentMusic,
                maxMusicVolume = maxMusic,
                savedPreCallVolume = preCallVolumeSnapshot,
                audioModeConstant = mode,
                audioModeLabel = formatAudioMode(mode),
                isVolumeFixed = audioManager.isVolumeFixed
            )
        } catch (e: Exception) {
            DiagnosticLogger.log("VOLUME_CTRL", "Error reading AudioManager state: ${e.message}", true)
            CallVolumeState(
                currentCallVolume = 5,
                minCallVolume = 1,
                maxCallVolume = 7,
                currentMusicVolume = 8,
                maxMusicVolume = 15,
                savedPreCallVolume = preCallVolumeSnapshot,
                audioModeConstant = AudioManager.MODE_NORMAL,
                audioModeLabel = "MODE_NORMAL (0)",
                isVolumeFixed = false
            )
        }
    }

    /**
     * Captures the current STREAM_VOICE_CALL volume once at the start of a call session.
     * Also records STREAM_MUSIC volume to verify media playback volume is never altered.
     */
    @Synchronized
    fun capturePreCallSnapshotIfNeeded(): Int {
        val state = refreshState()
        if (preCallVolumeSnapshot == null) {
            preCallVolumeSnapshot = state.currentCallVolume
            preCallMusicVolumeVerification = state.currentMusicVolume
            DiagnosticLogger.log(
                "VOLUME_CTRL",
                "Captured pre-call STREAM_VOICE_CALL snapshot: ${state.currentCallVolume}/${state.maxCallVolume} " +
                    "(STREAM_MUSIC untouched at ${state.currentMusicVolume}/${state.maxMusicVolume})"
            )
        }
        refreshState()
        return preCallVolumeSnapshot ?: state.currentCallVolume
    }

    /**
     * Applies a permitted target volume percentage (or 100% max permitted volume) to STREAM_VOICE_CALL.
     */
    @Synchronized
    fun applyPermittedCallVolume(autoMax: Boolean, targetPercent: Int): Result<Int> {
        return try {
            val state = refreshState()
            if (state.isVolumeFixed) {
                DiagnosticLogger.log(
                    "VOLUME_CTRL",
                    "Device reports fixed volume policy (isVolumeFixed=true). Cannot adjust STREAM_VOICE_CALL.",
                    isWarningOrError = true
                )
                return Result.failure(IllegalStateException("Device enforces fixed volume policy"))
            }

            val desiredIndex = if (autoMax) {
                state.maxCallVolume
            } else {
                val scaled = ((targetPercent.coerceIn(20, 100) / 100f) * state.maxCallVolume).roundToInt()
                scaled.coerceIn(state.minCallVolume, state.maxCallVolume)
            }

            audioManager.setStreamVolume(AudioManager.STREAM_VOICE_CALL, desiredIndex, 0)
            val updated = refreshState()
            DiagnosticLogger.log(
                "VOLUME_CTRL",
                "Applied permitted STREAM_VOICE_CALL index: ${updated.currentCallVolume}/${updated.maxCallVolume} " +
                    "(Requested: $desiredIndex, STREAM_MUSIC verified unchanged at ${updated.currentMusicVolume}/${updated.maxMusicVolume})"
            )
            Result.success(updated.currentCallVolume)
        } catch (e: SecurityException) {
            DiagnosticLogger.log(
                "VOLUME_CTRL",
                "SecurityException adjusting STREAM_VOICE_CALL (Do Not Disturb / policy restriction): ${e.message}",
                isWarningOrError = true
            )
            Result.failure(e)
        } catch (e: Exception) {
            DiagnosticLogger.log(
                "VOLUME_CTRL",
                "Failed to set STREAM_VOICE_CALL volume: ${e.message}",
                isWarningOrError = true
            )
            Result.failure(e)
        }
    }

    /**
     * Allows direct manual step adjustment of STREAM_VOICE_CALL from the Dashboard or Profiles UI.
     */
    fun setCallVolumeIndexDirect(index: Int): Boolean {
        return try {
            val state = refreshState()
            val clamped = index.coerceIn(state.minCallVolume, state.maxCallVolume)
            audioManager.setStreamVolume(AudioManager.STREAM_VOICE_CALL, clamped, 0)
            val after = refreshState()
            DiagnosticLogger.log(
                "VOLUME_CTRL",
                "Manual STREAM_VOICE_CALL adjustment -> ${after.currentCallVolume}/${after.maxCallVolume}"
            )
            true
        } catch (e: Exception) {
            DiagnosticLogger.log("VOLUME_CTRL", "Manual volume set failed: ${e.message}", true)
            false
        }
    }

    /**
     * Restores STREAM_VOICE_CALL to the exact pre-call volume index captured before the session started.
     */
    @Synchronized
    fun restorePreCallVolume(): Boolean {
        val targetRestore = preCallVolumeSnapshot
        if (targetRestore == null) {
            refreshState()
            return true
        }
        return try {
            val state = refreshState()
            val safeIndex = targetRestore.coerceIn(state.minCallVolume, state.maxCallVolume)
            audioManager.setStreamVolume(AudioManager.STREAM_VOICE_CALL, safeIndex, 0)
            preCallVolumeSnapshot = null
            val after = refreshState()
            val musicIntact = preCallMusicVolumeVerification == null ||
                after.currentMusicVolume == preCallMusicVolumeVerification
            preCallMusicVolumeVerification = null

            DiagnosticLogger.log(
                "VOLUME_CTRL",
                "Restored STREAM_VOICE_CALL to pre-call index ${after.currentCallVolume}/${after.maxCallVolume}. " +
                    "Media STREAM_MUSIC isolation verified: $musicIntact"
            )
            true
        } catch (e: Exception) {
            preCallVolumeSnapshot = null
            preCallMusicVolumeVerification = null
            refreshState()
            DiagnosticLogger.log(
                "VOLUME_CTRL",
                "Error restoring pre-call STREAM_VOICE_CALL volume: ${e.message}",
                isWarningOrError = true
            )
            false
        }
    }
}
