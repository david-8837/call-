package com.callboost.android.presentation.profiles

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.callboost.android.audio.DspTelemetryState
import com.callboost.android.data.models.AudioProfile
import com.callboost.android.data.models.CompatibilityStatus
import com.callboost.android.data.models.DeviceCategory
import com.callboost.android.data.models.EnhancementMode
import com.callboost.android.device.DeviceProfileDefaults
import com.callboost.android.presentation.components.GainBarIndicator
import com.callboost.android.presentation.components.SectionHeader
import com.callboost.android.presentation.components.SemanticTagBadge
import com.callboost.android.presentation.components.TechnicalCard
import com.callboost.android.presentation.components.TelemetryKeyValueRow
import com.callboost.android.presentation.components.iconForDeviceCategory
import com.callboost.android.ui.theme.CallBoostBorder
import com.callboost.android.ui.theme.CallBoostElevatedSurface
import com.callboost.android.ui.theme.CallBoostError
import com.callboost.android.ui.theme.CallBoostErrorContainer
import com.callboost.android.ui.theme.CallBoostPrimaryAccent
import com.callboost.android.ui.theme.CallBoostPrimaryContainer
import com.callboost.android.ui.theme.CallBoostSuccess
import com.callboost.android.ui.theme.CallBoostSuccessContainer
import com.callboost.android.ui.theme.CallBoostTextPrimary
import com.callboost.android.ui.theme.CallBoostTextSecondary
import com.callboost.android.ui.theme.CallBoostWarning
import com.callboost.android.ui.theme.CallBoostWarningContainer
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Audio Profiles & Experimental DSP Verification Lab Screen (Section 5.B/C/D, Section 10.C, Milestone 6).
 */
@Composable
fun ProfilesScreen(
    selectedCategory: DeviceCategory,
    activeRouteCategory: DeviceCategory,
    profiles: Map<DeviceCategory, AudioProfile>,
    experimentalDspMasterEnabled: Boolean,
    dspState: DspTelemetryState,
    onSelectCategory: (DeviceCategory) -> Unit,
    onUpdateProfile: (AudioProfile) -> Unit,
    onSetExperimentalDspMaster: (Boolean) -> Unit,
    onRunSession0Probe: () -> Unit,
    onToggleVoiceTestPlayer: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val currentProfile = profiles[selectedCategory]
        ?: DeviceProfileDefaults.defaultProfileFor(selectedCategory)

    var testVoiceStreamMode by remember { mutableStateOf(true) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("profiles_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Device Category Selector Tabs (Wired IEM, Phone Speaker, Bluetooth)
        item {
            TechnicalCard(elevated = true) {
                SectionHeader(
                    title = "Device Audio Profiles",
                    subtitle = "Independent call enhancement settings per hardware output category"
                )
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DeviceCategory.entries.forEach { category ->
                        val isSelected = category == selectedCategory
                        val isActiveRoute = category == activeRouteCategory

                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onSelectCategory(category) }
                                .testTag("tab_profile_${category.id}"),
                            color = if (isSelected) CallBoostPrimaryContainer else CallBoostElevatedSurface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) CallBoostPrimaryAccent else CallBoostBorder
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = iconForDeviceCategory(category),
                                    contentDescription = category.displayName,
                                    tint = if (isSelected) CallBoostPrimaryAccent else CallBoostTextSecondary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = category.shortLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = CallBoostTextPrimary
                                )
                                Text(
                                    text = if (isActiveRoute) "ACTIVE ROUTE" else "CONFIG",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isActiveRoute) CallBoostSuccess else CallBoostTextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Selected Profile Configuration Card
        item {
            TechnicalCard(
                accentBorderColor = if (currentProfile.enabled) {
                    CallBoostPrimaryAccent.copy(alpha = 0.5f)
                } else {
                    CallBoostBorder
                }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentProfile.profileName,
                            style = MaterialTheme.typography.titleLarge,
                            color = CallBoostTextPrimary
                        )
                        Text(
                            text = currentProfile.deviceType.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = CallBoostTextSecondary
                        )
                    }
                    Switch(
                        checked = currentProfile.enabled,
                        onCheckedChange = { enabled ->
                            onUpdateProfile(currentProfile.copy(enabled = enabled))
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = CallBoostTextPrimary,
                            checkedTrackColor = CallBoostPrimaryAccent
                        ),
                        modifier = Modifier.testTag("profile_enabled_switch")
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Compatibility Status Pill
                val (compatColor, compatBg) = when (currentProfile.compatibilityStatus) {
                    CompatibilityStatus.VERIFIED_VOLUME_ONLY -> CallBoostSuccess to CallBoostSuccessContainer
                    CompatibilityStatus.EXPERIMENTAL_DSP_SUPPORTED -> CallBoostWarning to CallBoostWarningContainer
                    CompatibilityStatus.GLOBAL_SESSION0_BLOCKED -> CallBoostWarning to CallBoostWarningContainer
                    CompatibilityStatus.UNTESTED -> CallBoostPrimaryAccent to CallBoostPrimaryContainer
                }
                Surface(
                    color = compatBg,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, compatColor.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "COMPATIBILITY: ${currentProfile.compatibilityStatus.label.uppercase()}",
                            style = MaterialTheme.typography.labelMedium,
                            color = compatColor,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = currentProfile.compatibilityStatus.detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = CallBoostTextPrimary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = CallBoostBorder)
                Spacer(modifier = Modifier.height(12.dp))

                // Permitted Call Volume Configuration
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Auto-Maximize Permitted Call Volume (100%)",
                            style = MaterialTheme.typography.titleSmall,
                            color = CallBoostTextPrimary
                        )
                        Text(
                            text = "Automatically sets STREAM_VOICE_CALL to maximum permitted step during active calls",
                            style = MaterialTheme.typography.bodySmall,
                            color = CallBoostTextSecondary
                        )
                    }
                    Switch(
                        checked = currentProfile.autoMaxCallVolume,
                        onCheckedChange = { autoMax ->
                            onUpdateProfile(
                                currentProfile.copy(
                                    autoMaxCallVolume = autoMax,
                                    targetVolumePercent = if (autoMax) 100 else currentProfile.targetVolumePercent
                                )
                            )
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = CallBoostTextPrimary,
                            checkedTrackColor = CallBoostSuccess
                        ),
                        modifier = Modifier.testTag("profile_automax_switch")
                    )
                }

                if (!currentProfile.autoMaxCallVolume) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Permitted Call Volume Target",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CallBoostTextSecondary
                        )
                        Text(
                            text = "${currentProfile.targetVolumePercent}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = CallBoostPrimaryAccent
                        )
                    }
                    Slider(
                        value = currentProfile.targetVolumePercent.toFloat(),
                        onValueChange = { pct ->
                            onUpdateProfile(currentProfile.copy(targetVolumePercent = pct.roundToInt()))
                        },
                        valueRange = 20f..100f,
                        steps = 7,
                        colors = SliderDefaults.colors(
                            thumbColor = CallBoostPrimaryAccent,
                            activeTrackColor = CallBoostPrimaryAccent
                        )
                    )
                }
            }
        }

        // 3. DSP Experiment Modes (Standard, Experimental, Disabled - Section 5.C)
        item {
            TechnicalCard {
                SectionHeader(
                    title = "DSP Processing Mode",
                    subtitle = "Choose between verified Android volume control and experimental DSP gain"
                )
                Spacer(modifier = Modifier.height(12.dp))

                EnhancementMode.entries.forEach { mode ->
                    val isSelected = currentProfile.enhancementMode == mode
                    val accent = when (mode) {
                        EnhancementMode.STANDARD -> CallBoostSuccess
                        EnhancementMode.EXPERIMENTAL -> CallBoostWarning
                        EnhancementMode.DISABLED -> CallBoostTextSecondary
                    }

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clickable {
                                onUpdateProfile(currentProfile.copy(enhancementMode = mode))
                                if (mode == EnhancementMode.EXPERIMENTAL && !experimentalDspMasterEnabled) {
                                    onSetExperimentalDspMaster(true)
                                }
                            }
                            .testTag("mode_option_${mode.name.lowercase()}"),
                        color = if (isSelected) CallBoostElevatedSurface else CallBoostElevatedSurface.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) accent else CallBoostBorder
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = {
                                    onUpdateProfile(currentProfile.copy(enhancementMode = mode))
                                    if (mode == EnhancementMode.EXPERIMENTAL && !experimentalDspMasterEnabled) {
                                        onSetExperimentalDspMaster(true)
                                    }
                                },
                                colors = RadioButtonDefaults.colors(selectedColor = accent)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = mode.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = CallBoostTextPrimary
                                )
                                Text(
                                    text = mode.summary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CallBoostTextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. Experimental Digital Gain & Voice Intelligibility DSP Parameters
        item {
            val gainDb = currentProfile.experimentalGainMb / 100f
            val formattedDb = String.format(Locale.US, "+%.1f dB (%d mB)", gainDb, currentProfile.experimentalGainMb)

            TechnicalCard(
                accentBorderColor = CallBoostWarning.copy(alpha = 0.5f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionHeader(
                        title = "Experimental DSP Parameters",
                        subtitle = "LoudnessEnhancer target gain & DynamicsProcessing voice EQ",
                        accentColor = CallBoostWarning
                    )
                    SemanticTagBadge(
                        text = "EXPERIMENTAL",
                        color = CallBoostWarning,
                        containerColor = CallBoostWarningContainer
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "LoudnessEnhancer Target Gain",
                        style = MaterialTheme.typography.titleSmall,
                        color = CallBoostTextPrimary
                    )
                    Text(
                        text = formattedDb,
                        style = MaterialTheme.typography.labelLarge,
                        color = CallBoostWarning
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                GainBarIndicator(
                    fraction = currentProfile.experimentalGainMb / 1200f,
                    color = if (currentProfile.experimentalGainMb > 800) CallBoostError else CallBoostWarning
                )

                Slider(
                    value = currentProfile.experimentalGainMb.toFloat(),
                    onValueChange = { newMb ->
                        val snapped = ((newMb / 50f).roundToInt() * 50).coerceIn(0, 1200)
                        onUpdateProfile(currentProfile.copy(experimentalGainMb = snapped))
                    },
                    valueRange = 0f..1200f,
                    steps = 23,
                    colors = SliderDefaults.colors(
                        thumbColor = CallBoostWarning,
                        activeTrackColor = CallBoostWarning,
                        inactiveTrackColor = CallBoostBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("experimental_gain_slider")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("0 mB (0 dB)", style = MaterialTheme.typography.labelSmall, color = CallBoostTextSecondary)
                    Text("600 mB (+6.0 dB Spec Ref)", style = MaterialTheme.typography.labelSmall, color = CallBoostWarning)
                    Text("1200 mB (+12.0 dB Max)", style = MaterialTheme.typography.labelSmall, color = CallBoostError)
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = CallBoostBorder)
                Spacer(modifier = Modifier.height(10.dp))

                // DynamicsProcessing Voice Presence EQ (1 kHz - 3.4 kHz boost + <200 Hz cut)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Voice Intelligibility Presence EQ (1.0 – 3.4 kHz)",
                            style = MaterialTheme.typography.titleSmall,
                            color = CallBoostTextPrimary
                        )
                        Text(
                            text = "Boosts vocal consonant frequencies (+5.0 dB) and attenuates <200 Hz sub-bass (-2.5 dB) to reduce wired IEM driver rattle",
                            style = MaterialTheme.typography.bodySmall,
                            color = CallBoostTextSecondary
                        )
                    }
                    Switch(
                        checked = currentProfile.voicePresenceEqEnabled,
                        onCheckedChange = { enabled ->
                            onUpdateProfile(currentProfile.copy(voicePresenceEqEnabled = enabled))
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = CallBoostTextPrimary,
                            checkedTrackColor = CallBoostWarning
                        ),
                        modifier = Modifier.testTag("voice_eq_switch")
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Brickwall Post-Limiter (-0.6 dBFS)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Brickwall Anti-Clipping Limiter (-0.6 dBFS)",
                            style = MaterialTheme.typography.titleSmall,
                            color = CallBoostTextPrimary
                        )
                        Text(
                            text = "Prevents digital clipping and protects delicate wired IEM balanced armatures/dynamic drivers when +6 dB to +12 dB gain is active",
                            style = MaterialTheme.typography.bodySmall,
                            color = CallBoostTextSecondary
                        )
                    }
                    Switch(
                        checked = currentProfile.limiterEnabled,
                        onCheckedChange = { enabled ->
                            onUpdateProfile(currentProfile.copy(limiterEnabled = enabled))
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = CallBoostTextPrimary,
                            checkedTrackColor = CallBoostSuccess
                        ),
                        modifier = Modifier.testTag("limiter_switch")
                    )
                }
            }
        }

        // 5. Internal Synthetic Voice DSP Verification Bench & Global Session 0 Probe (Milestone 6)
        item {
            TechnicalCard(
                elevated = true,
                accentBorderColor = if (dspState.internalTestPlayerRunning) CallBoostSuccess else CallBoostPrimaryAccent
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionHeader(
                        title = "DSP Verification & Voice Test Bench",
                        subtitle = "Test LoudnessEnhancer & DynamicsProcessing on synthetic speech formants"
                    )
                    Icon(
                        imageVector = Icons.Default.Science,
                        contentDescription = null,
                        tint = CallBoostPrimaryAccent,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Honest Scientific Notice (Section 5.D)
                Surface(
                    color = CallBoostWarningContainer.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, CallBoostWarning.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Default.WarningAmber,
                            contentDescription = null,
                            tint = CallBoostWarning,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Engineering Integrity Rule: The test player below verifies LoudnessEnhancer and DynamicsProcessing on CallBoost's internal audio session. Because Android isolates cellular baseband and third-party VoIP sessions, internal test success does NOT prove external calls are boosted beyond system max.",
                            style = MaterialTheme.typography.bodySmall,
                            color = CallBoostTextPrimary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                TelemetryKeyValueRow(
                    label = "LoudnessEnhancer HAL Support",
                    value = if (dspState.loudnessEnhancerSupportedByDescriptor) "SUPPORTED" else "UNAVAILABLE",
                    valueColor = if (dspState.loudnessEnhancerSupportedByDescriptor) CallBoostSuccess else CallBoostError
                )
                TelemetryKeyValueRow(
                    label = "DynamicsProcessing HAL Support",
                    value = if (dspState.dynamicsProcessingSupportedByDescriptor) "SUPPORTED (5-Band EQ + Limiter)" else "UNAVAILABLE",
                    valueColor = if (dspState.dynamicsProcessingSupportedByDescriptor) CallBoostSuccess else CallBoostError
                )
                TelemetryKeyValueRow(
                    label = "Active Effect Telemetry",
                    value = dspState.actualEffectStatus,
                    valueColor = if (dspState.internalTestPlayerRunning) CallBoostSuccess else CallBoostWarning
                )
                TelemetryKeyValueRow(
                    label = "Verified on Cellular Call Output",
                    value = "FALSE (Non-Root Android Hardware Isolation)",
                    valueColor = CallBoostWarning
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Stream usage selector for internal test bench
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Test Stream: ${if (testVoiceStreamMode) "USAGE_VOICE_COMMUNICATION" else "USAGE_MEDIA"}",
                        style = MaterialTheme.typography.labelMedium,
                        color = CallBoostPrimaryAccent
                    )
                    Switch(
                        checked = testVoiceStreamMode,
                        onCheckedChange = { isVoice ->
                            testVoiceStreamMode = isVoice
                            if (dspState.internalTestPlayerRunning) {
                                onToggleVoiceTestPlayer(isVoice)
                            }
                        }
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { onToggleVoiceTestPlayer(testVoiceStreamMode) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (dspState.internalTestPlayerRunning) CallBoostError else CallBoostSuccess,
                            contentColor = CallBoostTextPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dsp_test_player_button")
                    ) {
                        Icon(
                            imageVector = if (dspState.internalTestPlayerRunning) Icons.Default.Stop else Icons.Default.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (dspState.internalTestPlayerRunning) "Stop Voice Test" else "Play Voice Test Tone",
                            style = MaterialTheme.typography.titleSmall
                        )
                    }

                    OutlinedButton(
                        onClick = onRunSession0Probe,
                        border = BorderStroke(1.dp, CallBoostWarning),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("probe_session0_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.GraphicEq,
                            contentDescription = null,
                            tint = CallBoostWarning,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Probe Session 0",
                            style = MaterialTheme.typography.titleSmall,
                            color = CallBoostTextPrimary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Surface(
                    color = CallBoostElevatedSurface,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, CallBoostBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "GLOBAL SESSION 0 PROBE REPORT:",
                            style = MaterialTheme.typography.labelSmall,
                            color = CallBoostWarning
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = dspState.globalSession0Report,
                            style = MaterialTheme.typography.bodySmall,
                            color = CallBoostTextSecondary
                        )
                    }
                }
            }
        }
    }
}
