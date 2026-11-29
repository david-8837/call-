package com.callboost.android.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.audiofx.AudioEffect
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.LoudnessEnhancer
import com.callboost.android.core.logging.DiagnosticLogger
import com.callboost.android.data.models.CompatibilityStatus
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

data class DspTelemetryState(
    val loudnessEnhancerSupportedByDescriptor: Boolean = false,
    val dynamicsProcessingSupportedByDescriptor: Boolean = false,
    val dspInitialized: Boolean = false,
    val activeSessionId: Int? = null,
    val requestedGainMb: Int = 600,
    val voicePresenceEqEnabled: Boolean = true,
    val limiterEnabled: Boolean = true,
    val actualEffectStatus: String = "Standby (No Effect Attached)",
    val globalSession0Probed: Boolean = false,
    val globalSession0Supported: Boolean = false,
    val globalSession0Report: String = "Not yet probed. Run Compatibility Probe to test global output mix (Session 0).",
    val verifiedOnCallOutput: Boolean = false, // Strictly false on non-root Android as hardware baseband call paths cannot be verified by third-party AudioEffect
    val internalTestPlayerRunning: Boolean = false,
    val internalTestVoiceStreamMode: Boolean = true, // true = USAGE_VOICE_COMMUNICATION, false = USAGE_MEDIA
    val internalTestSessionId: Int = 0,
    val syntheticSignalPeakDb: Float = -18f,
    val lastError: String? = null
)

/**
 * Experimental Digital Signal Processing Engine (Section 5.B, 5.C, 5.D & Milestone 6).
 *
 * Implements:
 * 1. Hardware descriptor query for LoudnessEnhancer & DynamicsProcessing.
 * 2. Synthetic Voice Frequency Test Player (300 Hz - 3.4 kHz speech-formant generator) so users
 *    can verify LoudnessEnhancer (+0 to +1200 mB) and DynamicsProcessing Voice Presence EQ + Brickwall Limiter
 *    on their wired IEMs in real time.
 * 3. Global Session 0 Output Mix compatibility probe with full exception capture and transparent reporting.
 */
class DspProcessor(
    dispatcher: CoroutineDispatcher = Dispatchers.Default
) {

    private val scope = CoroutineScope(SupervisorJob() + dispatcher)

    private val _state = MutableStateFlow(DspTelemetryState())
    val state: StateFlow<DspTelemetryState> = _state.asStateFlow()

    private var activeLoudnessEnhancer: LoudnessEnhancer? = null
    private var activeDynamicsProcessing: DynamicsProcessing? = null

    private var testPlayerJob: Job? = null
    private var testAudioTrack: AudioTrack? = null
    private var testLoudnessEnhancer: LoudnessEnhancer? = null
    private var testDynamicsProcessing: DynamicsProcessing? = null

    init {
        queryHardwareEffectDescriptors()
    }

    /**
     * Inspects AudioEffect.queryEffects() descriptors registered by the device's audio HAL.
     */
    fun queryHardwareEffectDescriptors() {
        try {
            val descriptors = AudioEffect.queryEffects() ?: emptyArray()
            val hasLoudness = descriptors.any { it.type == AudioEffect.EFFECT_TYPE_LOUDNESS_ENHANCER }
            val hasDynamics = descriptors.any { it.type == AudioEffect.EFFECT_TYPE_DYNAMICS_PROCESSING }

            _state.update {
                it.copy(
                    loudnessEnhancerSupportedByDescriptor = hasLoudness,
                    dynamicsProcessingSupportedByDescriptor = hasDynamics
                )
            }
            DiagnosticLogger.log(
                "DSP_ENGINE",
                "HAL AudioEffect descriptors queried: LoudnessEnhancer=$hasLoudness, DynamicsProcessing=$hasDynamics (Total descriptors=${descriptors.size})"
            )
        } catch (e: Exception) {
            DiagnosticLogger.log(
                "DSP_ENGINE",
                "Unable to query AudioEffect descriptors: ${e.message}",
                isWarningOrError = true
            )
        }
    }

    /**
     * Probes whether the device's audio HAL allows attaching LoudnessEnhancer to Global Output Mix (Session 0).
     * Note: On Android 10+, Session 0 is deprecated/restricted on most devices, and even when it initializes
     * without throwing an exception, cellular voice calls (routed via baseband DSP) are typically bypassed.
     */
    @Synchronized
    fun runGlobalSession0CompatibilityProbe(testGainMb: Int = 600): CompatibilityStatus {
        DiagnosticLogger.log("DSP_ENGINE", "Starting Global Output Mix (audioSessionId=0) compatibility probe...")
        var tempEnhancer: LoudnessEnhancer? = null
        return try {
            tempEnhancer = LoudnessEnhancer(0)
            tempEnhancer.setTargetGain(testGainMb.coerceIn(0, 1200))
            val enabledStatus = tempEnhancer.setEnabled(true)
            val isEnabled = tempEnhancer.enabled

            val report = if (enabledStatus == AudioEffect.SUCCESS && isEnabled) {
                "Session 0 LoudnessEnhancer initialized (status=SUCCESS, target=${testGainMb}mB). " +
                    "IMPORTANT: Cellular baseband and VoIP communication streams are isolated by Android HAL; " +
                    "call stream impact remains UNVERIFIED without root."
            } else {
                "Session 0 LoudnessEnhancer created but setEnabled returned $enabledStatus (enabled=$isEnabled)."
            }

            _state.update {
                it.copy(
                    globalSession0Probed = true,
                    globalSession0Supported = isEnabled,
                    globalSession0Report = report,
                    verifiedOnCallOutput = false,
                    lastError = null
                )
            }
            DiagnosticLogger.log("DSP_ENGINE", report)
            if (isEnabled) CompatibilityStatus.EXPERIMENTAL_DSP_SUPPORTED else CompatibilityStatus.GLOBAL_SESSION0_BLOCKED
        } catch (e: Throwable) {
            val errorMsg = "${e.javaClass.simpleName}: ${e.message ?: "Session 0 rejected by Android audio policy"}"
            val report = "Global Session 0 rejected by HAL ($errorMsg). Standard permitted call volume control remains fully supported."
            _state.update {
                it.copy(
                    globalSession0Probed = true,
                    globalSession0Supported = false,
                    globalSession0Report = report,
                    verifiedOnCallOutput = false,
                    lastError = errorMsg
                )
            }
            DiagnosticLogger.log("DSP_ENGINE", report, isWarningOrError = true)
            CompatibilityStatus.GLOBAL_SESSION0_BLOCKED
        } finally {
            try {
                tempEnhancer?.setEnabled(false)
                tempEnhancer?.release()
            } catch (_: Exception) {
            }
        }
    }

    /**
     * Attempts to activate experimental DSP during an active call session if experimental mode is enabled.
     * Transparently reports that Session 0 attachment is unverified on cellular/third-party VoIP streams.
     */
    @Synchronized
    fun activateCallSessionExperimentalDsp(
        gainMb: Int,
        enableVoiceEq: Boolean,
        enableLimiter: Boolean
    ): Boolean {
        releaseCallSessionDsp()
        val clampedGain = gainMb.coerceIn(0, 1200)
        return try {
            val enhancer = LoudnessEnhancer(0)
            enhancer.setTargetGain(clampedGain)
            val status = enhancer.setEnabled(true)
            activeLoudnessEnhancer = enhancer

            if (enableVoiceEq || enableLimiter) {
                activeDynamicsProcessing = createDynamicsProcessingForSession(
                    audioSessionId = 0,
                    enableVoiceEq = enableVoiceEq,
                    enableLimiter = enableLimiter
                )
            }

            val active = status == AudioEffect.SUCCESS && enhancer.enabled
            _state.update {
                it.copy(
                    dspInitialized = active,
                    activeSessionId = 0,
                    requestedGainMb = clampedGain,
                    voicePresenceEqEnabled = enableVoiceEq,
                    limiterEnabled = enableLimiter,
                    globalSession0Probed = true,
                    globalSession0Supported = active,
                    actualEffectStatus = if (active) {
                        "Experimental Session 0 Attached (+${clampedGain} mB / +${clampedGain / 100f} dB) — Call Stream Impact Unverified"
                    } else {
                        "Session 0 Effect Disabled by HAL (Code $status)"
                    },
                    verifiedOnCallOutput = false,
                    lastError = null
                )
            }
            DiagnosticLogger.log(
                "DSP_ENGINE",
                "Experimental Session 0 DSP attached: gain=${clampedGain}mB, active=$active (Call path unverified)"
            )
            active
        } catch (e: Throwable) {
            val err = "${e.javaClass.simpleName}: ${e.message ?: "Session 0 attach rejected"}"
            _state.update {
                it.copy(
                    dspInitialized = false,
                    activeSessionId = null,
                    requestedGainMb = clampedGain,
                    globalSession0Probed = true,
                    globalSession0Supported = false,
                    actualEffectStatus = "Global DSP Rejected by Android HAL — Using Permitted Call Volume Only",
                    verifiedOnCallOutput = false,
                    lastError = err
                )
            }
            DiagnosticLogger.log(
                "DSP_ENGINE",
                "Experimental Session 0 attach rejected ($err). Falling back to standard permitted call volume.",
                isWarningOrError = true
            )
            false
        }
    }

    @Synchronized
    fun releaseCallSessionDsp() {
        try {
            activeLoudnessEnhancer?.setEnabled(false)
            activeLoudnessEnhancer?.release()
        } catch (_: Exception) {
        }
        activeLoudnessEnhancer = null

        try {
            activeDynamicsProcessing?.setEnabled(false)
            activeDynamicsProcessing?.release()
        } catch (_: Exception) {
        }
        activeDynamicsProcessing = null

        if (!_state.value.internalTestPlayerRunning) {
            _state.update {
                it.copy(
                    dspInitialized = false,
                    activeSessionId = null,
                    actualEffectStatus = "Standby (No Effect Attached)"
                )
            }
        }
    }

    /**
     * Starts the internal Synthetic Voice Frequency Test Player (Milestone 6).
     * Synthesizes a speech-band harmonic signal (300 Hz - 3.4 kHz formant envelope) on an app-owned
     * AudioTrack session and attaches real LoudnessEnhancer and DynamicsProcessing effects.
     *
     * Note per Section 5.D: A successful test with CallBoost's own test player is clearly labeled
     * as an internal session verification and NOT proof that cellular or third-party VoIP calls are affected.
     */
    @Synchronized
    fun startInternalVoiceTestPlayer(
        gainMb: Int,
        enableVoiceEq: Boolean,
        enableLimiter: Boolean,
        useVoiceCommunicationStream: Boolean
    ) {
        stopInternalVoiceTestPlayer()

        val clampedGain = gainMb.coerceIn(0, 1200)
        val sampleRate = 24000
        val minBufSize = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(2048)

        try {
            val usage = if (useVoiceCommunicationStream) {
                AudioAttributes.USAGE_VOICE_COMMUNICATION
            } else {
                AudioAttributes.USAGE_MEDIA
            }
            val contentType = if (useVoiceCommunicationStream) {
                AudioAttributes.CONTENT_TYPE_SPEECH
            } else {
                AudioAttributes.CONTENT_TYPE_MUSIC
            }

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(usage)
                        .setContentType(contentType)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBufSize * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            val sessionId = track.audioSessionId
            testAudioTrack = track

            var enhancerInitialized = false
            try {
                val enhancer = LoudnessEnhancer(sessionId)
                enhancer.setTargetGain(clampedGain)
                enhancer.setEnabled(true)
                testLoudnessEnhancer = enhancer
                enhancerInitialized = enhancer.enabled
            } catch (e: Throwable) {
                DiagnosticLogger.log("DSP_LAB", "LoudnessEnhancer failed on test session $sessionId: ${e.message}", true)
            }

            var dynamicsInitialized = false
            if (enableVoiceEq || enableLimiter) {
                val dp = createDynamicsProcessingForSession(
                    audioSessionId = sessionId,
                    enableVoiceEq = enableVoiceEq,
                    enableLimiter = enableLimiter
                )
                testDynamicsProcessing = dp
                dynamicsInitialized = dp?.enabled == true
            }

            track.play()

            val streamLabel = if (useVoiceCommunicationStream) "USAGE_VOICE_COMMUNICATION" else "USAGE_MEDIA"
            _state.update {
                it.copy(
                    dspInitialized = enhancerInitialized || dynamicsInitialized,
                    activeSessionId = sessionId,
                    requestedGainMb = clampedGain,
                    voicePresenceEqEnabled = enableVoiceEq,
                    limiterEnabled = enableLimiter,
                    internalTestPlayerRunning = true,
                    internalTestVoiceStreamMode = useVoiceCommunicationStream,
                    internalTestSessionId = sessionId,
                    actualEffectStatus = "Verified on Internal Test Session #$sessionId ($streamLabel): " +
                        "LoudnessEnhancer=${if (enhancerInitialized) "+${clampedGain}mB" else "OFF"}, " +
                        "DynamicsEQ=${if (dynamicsInitialized) "ON" else "OFF"} (Does not prove cellular call boost)",
                    verifiedOnCallOutput = false,
                    lastError = null
                )
            }

            DiagnosticLogger.log(
                "DSP_LAB",
                "Started Synthetic Voice Test Bench on Session #$sessionId ($streamLabel) with gain=+${clampedGain}mB, VoiceEQ=$enableVoiceEq, Limiter=$enableLimiter"
            )

            testPlayerJob = scope.launch {
                val frameCount = 1200 // 50ms chunks at 24kHz
                val pcmBuffer = ShortArray(frameCount)
                var sampleIndex = 0L

                while (isActive) {
                    var peakSample = 0f
                    for (i in 0 until frameCount) {
                        val t = sampleIndex.toDouble() / sampleRate.toDouble()
                        // Syllable cadence modulation (3.2 Hz conversational speech envelope)
                        val syllableEnvelope = (0.45 + 0.55 * sin(2.0 * PI * 3.2 * t).coerceAtLeast(0.0))
                        // Speech formant harmonics: 190 Hz fundamental + 720 Hz (F1) + 1450 Hz (F2) + 2550 Hz (F3 voice presence)
                        val f0 = 0.20 * sin(2.0 * PI * 190.0 * t)
                        val f1 = 0.35 * sin(2.0 * PI * 720.0 * t)
                        val f2 = 0.30 * sin(2.0 * PI * 1450.0 * t)
                        val f3 = 0.15 * sin(2.0 * PI * 2550.0 * t)
                        // Deliberately quiet baseline (-16 dBFS) to simulate quiet incoming call voice
                        val normalized = ((f0 + f1 + f2 + f3) * syllableEnvelope * 0.24).coerceIn(-0.95, 0.95)
                        val sampleShort = (normalized * Short.MAX_VALUE).toInt().toShort()
                        pcmBuffer[i] = sampleShort
                        val absVal = kotlin.math.abs(normalized).toFloat()
                        if (absVal > peakSample) peakSample = absVal
                        sampleIndex++
                    }

                    try {
                        track.write(pcmBuffer, 0, frameCount)
                    } catch (_: Exception) {
                        break
                    }

                    val gainDb = clampedGain / 100f
                    val estimatedPeakDb = (-16f + gainDb).coerceAtMost(-0.5f)
                    _state.update { it.copy(syntheticSignalPeakDb = estimatedPeakDb) }
                }
            }
        } catch (e: Throwable) {
            val err = "${e.javaClass.simpleName}: ${e.message}"
            _state.update {
                it.copy(
                    internalTestPlayerRunning = false,
                    lastError = err,
                    actualEffectStatus = "Internal Test Player Error: $err"
                )
            }
            DiagnosticLogger.log("DSP_LAB", "Failed to start synthetic voice test player: $err", true)
        }
    }

    /**
     * Live-updates experimental gain and EQ parameters while the internal test player or session is active.
     */
    @Synchronized
    fun updateLiveDspParameters(
        gainMb: Int,
        enableVoiceEq: Boolean,
        enableLimiter: Boolean
    ) {
        val clampedGain = gainMb.coerceIn(0, 1200)
        try {
            testLoudnessEnhancer?.setTargetGain(clampedGain)
            activeLoudnessEnhancer?.setTargetGain(clampedGain)

            testDynamicsProcessing?.let { dp ->
                configureVoiceBandsAndLimiter(dp, enableVoiceEq, enableLimiter)
            }
            activeDynamicsProcessing?.let { dp ->
                configureVoiceBandsAndLimiter(dp, enableVoiceEq, enableLimiter)
            }

            _state.update { current ->
                val updatedStatus = if (current.internalTestPlayerRunning) {
                    "Verified on Internal Test Session #${current.internalTestSessionId}: " +
                        "+${clampedGain} mB (+${clampedGain / 100f} dB), VoiceEQ=${if (enableVoiceEq) "ON" else "OFF"}, Limiter=${if (enableLimiter) "ON" else "OFF"}"
                } else if (current.dspInitialized) {
                    "Experimental Session 0 Attached (+${clampedGain} mB) — Call Path Unverified"
                } else {
                    current.actualEffectStatus
                }
                current.copy(
                    requestedGainMb = clampedGain,
                    voicePresenceEqEnabled = enableVoiceEq,
                    limiterEnabled = enableLimiter,
                    actualEffectStatus = updatedStatus
                )
            }
        } catch (e: Throwable) {
            DiagnosticLogger.log("DSP_ENGINE", "Failed updating live DSP parameters: ${e.message}", true)
        }
    }

    @Synchronized
    fun stopInternalVoiceTestPlayer() {
        testPlayerJob?.cancel()
        testPlayerJob = null

        try {
            testLoudnessEnhancer?.setEnabled(false)
            testLoudnessEnhancer?.release()
        } catch (_: Exception) {
        }
        testLoudnessEnhancer = null

        try {
            testDynamicsProcessing?.setEnabled(false)
            testDynamicsProcessing?.release()
        } catch (_: Exception) {
        }
        testDynamicsProcessing = null

        try {
            testAudioTrack?.pause()
            testAudioTrack?.flush()
            testAudioTrack?.release()
        } catch (_: Exception) {
        }
        testAudioTrack = null

        val wasRunning = _state.value.internalTestPlayerRunning
        _state.update {
            it.copy(
                internalTestPlayerRunning = false,
                internalTestSessionId = 0,
                dspInitialized = activeLoudnessEnhancer != null,
                actualEffectStatus = if (activeLoudnessEnhancer != null) {
                    "Experimental Session 0 Attached (+${it.requestedGainMb} mB)"
                } else {
                    "Standby (Internal Test Bench Stopped)"
                }
            )
        }
        if (wasRunning) {
            DiagnosticLogger.log("DSP_LAB", "Stopped Synthetic Voice Test Bench and released AudioEffect instances.")
        }
    }

    private fun createDynamicsProcessingForSession(
        audioSessionId: Int,
        enableVoiceEq: Boolean,
        enableLimiter: Boolean
    ): DynamicsProcessing? {
        return try {
            val bandCount = 5
            val config = DynamicsProcessing.Config.Builder(
                DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                1, // 1 channel config applied across output channels
                true, // preEqInUse
                bandCount,
                false, // mbcInUse
                0,
                true, // postEqInUse
                bandCount,
                true // limiterInUse
            ).build()

            val dp = DynamicsProcessing(0, audioSessionId, config)
            configureVoiceBandsAndLimiter(dp, enableVoiceEq, enableLimiter)
            dp.setEnabled(true)
            dp
        } catch (e: Throwable) {
            DiagnosticLogger.log(
                "DSP_ENGINE",
                "DynamicsProcessing unavailable on session $audioSessionId: ${e.javaClass.simpleName}",
                isWarningOrError = true
            )
            null
        }
    }

    private fun configureVoiceBandsAndLimiter(
        dp: DynamicsProcessing,
        enableVoiceEq: Boolean,
        enableLimiter: Boolean
    ) {
        try {
            // 5-band speech intelligibility curve:
            // Band 0 (<200 Hz): -2.5 dB rumble cut to reduce IEM driver excursion/distortion
            // Band 1 (200 - 600 Hz): +1.0 dB vocal body
            // Band 2 (600 - 1500 Hz): +3.5 dB core vowel clarity
            // Band 3 (1500 - 3400 Hz): +5.0 dB consonant & voice presence boost
            // Band 4 (>3400 Hz): 0.0 dB air
            val cutoffs = floatArrayOf(200f, 600f, 1500f, 3400f, 12000f)
            val gainsDb = if (enableVoiceEq) {
                floatArrayOf(-2.5f, 1.0f, 3.5f, 5.0f, 0.0f)
            } else {
                floatArrayOf(0f, 0f, 0f, 0f, 0f)
            }

            val eq = DynamicsProcessing.Eq(true, true, 5)
            for (i in 0 until 5) {
                val band = DynamicsProcessing.EqBand(true, cutoffs[i], gainsDb[i])
                eq.setBand(i, band)
            }
            dp.setPreEqAllChannelsTo(eq)
            dp.setPostEqAllChannelsTo(eq)

            // Brickwall limiter at -0.6 dBFS to prevent harsh clipping on damaged wired IEMs
            val limiter = DynamicsProcessing.Limiter(
                true, // inUse
                enableLimiter, // enabled
                0, // linkGroup
                2f, // attackTimeMs
                45f, // releaseTimeMs
                10f, // ratio
                -0.6f, // thresholdDb
                0f // postGainDb
            )
            dp.setLimiterAllChannelsTo(limiter)
        } catch (_: Throwable) {
        }
    }

    /**
     * Releases active DSP effects, stops any running test player, and cancels the internal scope.
     */
    fun release() {
        stopInternalVoiceTestPlayer()
        releaseCallSessionDsp()
        scope.cancel()
    }
}
