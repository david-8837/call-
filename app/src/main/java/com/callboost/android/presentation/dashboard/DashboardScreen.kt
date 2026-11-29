package com.callboost.android.presentation.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PhoneCallback
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.callboost.android.data.models.DeviceCategory
import com.callboost.android.data.models.EnhancementMode
import com.callboost.android.device.DeviceProfileDefaults
import com.callboost.android.presentation.CallBoostDestination
import com.callboost.android.presentation.CallBoostUiState
import com.callboost.android.presentation.components.SectionHeader
import com.callboost.android.presentation.components.SegmentedSignalMeter
import com.callboost.android.presentation.components.SemanticTagBadge
import com.callboost.android.presentation.components.StatusPillBadge
import com.callboost.android.presentation.components.TechnicalCard
import com.callboost.android.presentation.components.TelemetryKeyValueRow
import com.callboost.android.presentation.components.iconForDeviceCategory
import com.callboost.android.session.CallSessionLifecycleState
import com.callboost.android.ui.theme.CallBoostBorder
import com.callboost.android.ui.theme.CallBoostElevatedSurface
import com.callboost.android.ui.theme.CallBoostError
import com.callboost.android.ui.theme.CallBoostErrorContainer
import com.callboost.android.ui.theme.CallBoostPrimaryAccent
import com.callboost.android.ui.theme.CallBoostPrimaryContainer
import com.callboost.android.ui.theme.CallBoostSuccess
import com.callboost.android.ui.theme.CallBoostSuccessContainer
import com.callboost.android.ui.theme.CallBoostTextMuted
import com.callboost.android.ui.theme.CallBoostTextPrimary
import com.callboost.android.ui.theme.CallBoostTextSecondary
import com.callboost.android.ui.theme.CallBoostWarning
import com.callboost.android.ui.theme.CallBoostWarningContainer
import com.callboost.android.ui.theme.fluidPressScale
import kotlin.math.roundToInt

@Composable
fun DashboardScreen(
    uiState: CallBoostUiState,
    onNavigate: (CallBoostDestination) -> Unit,
    onToggleMonitoring: (Boolean) -> Unit,
    onToggleSimDetection: (Boolean) -> Unit,
    onToggleVoipDetection: (Boolean) -> Unit,
    onToggleExperimentalDsp: (Boolean) -> Unit,
    onToggleManualCallSession: () -> Unit,
    onSetCallVolumeIndex: (Int) -> Unit,
    onMaximizeCallVolume: () -> Unit,
    onRestorePreCallVolume: () -> Unit,
    onSelectProfileShortcut: (DeviceCategory) -> Unit,
    modifier: Modifier = Modifier
) {
    val session = uiState.activeSession
    val volume = uiState.volumeState
    val activeProfile = uiState.profiles[uiState.activeDeviceCategory]
        ?: DeviceProfileDefaults.defaultProfileFor(uiState.activeDeviceCategory)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("dashboard_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Hero Branding & Service Status Header
        item {
            TechnicalCard(
                elevated = true,
                accentBorderColor = CallBoostPrimaryAccent.copy(alpha = 0.45f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(CallBoostPrimaryAccent, CallBoostPrimaryContainer)
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.GraphicEq,
                                contentDescription = "CallBoost Audio Engine",
                                tint = CallBoostTextPrimary,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "CALLBOOST",
                                style = MaterialTheme.typography.headlineMedium,
                                color = CallBoostTextPrimary,
                                maxLines = 1
                            )
                            Text(
                                text = "Call Audio & DSP Engine v0.1.0",
                                style = MaterialTheme.typography.bodySmall,
                                color = CallBoostTextSecondary,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    StatusPillBadge(
                        statusLabel = uiState.dashboardStatusLabel,
                        modifier = Modifier.testTag("dashboard_status_badge")
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = CallBoostBorder)
                Spacer(modifier = Modifier.height(12.dp))

                // Master Service Toggle & Honest Status Banner
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (uiState.settings.monitoringEnabled) {
                                "Automatic Call Session Engine Active"
                            } else {
                                "Call Session Engine Paused"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = CallBoostTextPrimary
                        )
                        Text(
                            text = session.enhancementStatus.label,
                            style = MaterialTheme.typography.bodySmall,
                            color = when {
                                session.enhancementStatus.isVerifiedSuccess -> CallBoostSuccess
                                session.enhancementStatus.isExperimental -> CallBoostWarning
                                session.enhancementStatus.isError -> CallBoostError
                                else -> CallBoostTextSecondary
                            }
                        )
                    }
                    Switch(
                        checked = uiState.settings.monitoringEnabled,
                        onCheckedChange = onToggleMonitoring,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = CallBoostTextPrimary,
                            checkedTrackColor = CallBoostPrimaryAccent
                        ),
                        modifier = Modifier.testTag("master_monitoring_switch")
                    )
                }
            }
        }

        // 2. Permission Alert Banner (if any core permission is missing)
        if (!uiState.permissions.allCoreGranted) {
            item {
                TechnicalCard(
                    accentBorderColor = CallBoostWarning.copy(alpha = 0.7f),
                    modifier = Modifier
                        .clickable { onNavigate(CallBoostDestination.PERMISSIONS) }
                        .testTag("permission_warning_card")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.WarningAmber,
                            contentDescription = "Permissions Needed",
                            tint = CallBoostWarning,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Setup Required (${uiState.permissions.missingCount} access item(s) pending)",
                                style = MaterialTheme.typography.titleSmall,
                                color = CallBoostWarning
                            )
                            Text(
                                text = buildString {
                                    if (!uiState.permissions.readPhoneStateGranted) append("• Phone State (SIM detection) ")
                                    if (!uiState.permissions.notificationListenerEnabled) append("• Notification Access (VoIP detection)")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = CallBoostTextSecondary
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Open Permissions Setup",
                            tint = CallBoostWarning
                        )
                    }
                }
            }
        }

        // 3. Live Call Session & Manual Call-Mode Override Card
        item {
            val isCallActive = session.callState.isCallInProgress
            val borderColor = when {
                isCallActive && session.enhancementStatus.isExperimental -> CallBoostWarning
                isCallActive -> CallBoostSuccess
                else -> CallBoostBorder
            }

            TechnicalCard(accentBorderColor = borderColor) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionHeader(
                        title = "Communication Session State",
                        subtitle = "Real-time SIM, VoIP & Manual Call-Mode arbitration"
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Lifecycle State Pipeline Bar
                SessionLifecyclePipelineBar(currentState = session.callState)

                Spacer(modifier = Modifier.height(12.dp))

                TelemetryKeyValueRow(
                    label = "Current Call Status",
                    value = "${session.callState.label} (${session.callSource.displayName})",
                    valueColor = if (isCallActive) CallBoostSuccess else CallBoostTextPrimary
                )
                TelemetryKeyValueRow(
                    label = "Active Output Route",
                    value = uiState.activeRouteDescription,
                    valueColor = CallBoostPrimaryAccent
                )
                TelemetryKeyValueRow(
                    label = "Selected Audio Profile",
                    value = "${activeProfile.profileName} [${activeProfile.enhancementMode.displayName}]"
                )
                TelemetryKeyValueRow(
                    label = "Session Verification",
                    value = when {
                        session.enhancementStatus.isVerifiedSuccess -> "VERIFIED (Permitted Stream Volume)"
                        session.enhancementStatus.isExperimental -> "EXPERIMENTAL (Call Path Unverified)"
                        else -> "STANDBY (No Active Modification)"
                    },
                    valueColor = when {
                        session.enhancementStatus.isVerifiedSuccess -> CallBoostSuccess
                        session.enhancementStatus.isExperimental -> CallBoostWarning
                        else -> CallBoostTextSecondary
                    }
                )

                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    color = CallBoostElevatedSurface,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, CallBoostBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = session.statusNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = CallBoostTextSecondary,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Manual Call-Mode Fallback & Restore Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onToggleManualCallSession,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isCallActive) CallBoostError else CallBoostPrimaryAccent,
                            contentColor = CallBoostTextPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .fluidPressScale()
                            .testTag("manual_call_mode_button")
                    ) {
                        Icon(
                            imageVector = if (isCallActive) Icons.Default.Stop else Icons.Default.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isCallActive) "End Call Session" else "Manual Call Mode",
                            style = MaterialTheme.typography.titleSmall
                        )
                    }

                    OutlinedButton(
                        onClick = onRestorePreCallVolume,
                        border = BorderStroke(1.dp, CallBoostBorder),
                        modifier = Modifier
                            .fluidPressScale()
                            .testTag("restore_audio_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Restore,
                            contentDescription = "Restore Pre-Call Audio",
                            tint = CallBoostTextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Restore",
                            style = MaterialTheme.typography.titleSmall,
                            color = CallBoostTextPrimary
                        )
                    }
                }
            }
        }

        // 4. Permitted Call Volume Controller & Media Isolation Verification
        item {
            val curCallVol = volume?.currentCallVolume ?: 5
            val minCallVol = volume?.minCallVolume ?: 1
            val maxCallVol = volume?.maxCallVolume ?: 7
            val curMusicVol = volume?.currentMusicVolume ?: 8
            val maxMusicVol = volume?.maxMusicVolume ?: 15
            val savedSnapshot = volume?.savedPreCallVolume

            val expSteps = if (uiState.settings.experimentalDspEnabled &&
                activeProfile.enhancementMode == EnhancementMode.EXPERIMENTAL
            ) {
                (activeProfile.experimentalGainMb / 200).coerceIn(1, 6)
            } else 0

            TechnicalCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionHeader(
                        title = "Permitted Call Volume Control",
                        subtitle = "Android AudioManager.STREAM_VOICE_CALL (Media Isolated)"
                    )
                    SemanticTagBadge(
                        text = "$curCallVol / $maxCallVol STEPS",
                        color = CallBoostPrimaryAccent,
                        containerColor = CallBoostPrimaryContainer
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                SegmentedSignalMeter(
                    currentStep = curCallVol,
                    maxStep = maxCallVol,
                    activeColor = if (curCallVol >= maxCallVol) CallBoostSuccess else CallBoostPrimaryAccent,
                    experimentalStepCount = expSteps
                )

                Spacer(modifier = Modifier.height(8.dp))

                Slider(
                    value = curCallVol.toFloat(),
                    onValueChange = { newVal ->
                        onSetCallVolumeIndex(newVal.roundToInt())
                    },
                    valueRange = minCallVol.toFloat()..maxCallVol.toFloat(),
                    steps = (maxCallVol - minCallVol - 1).coerceAtLeast(0),
                    colors = SliderDefaults.colors(
                        thumbColor = CallBoostPrimaryAccent,
                        activeTrackColor = CallBoostPrimaryAccent,
                        inactiveTrackColor = CallBoostBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("call_volume_slider")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Pre-Call Snapshot: ${savedSnapshot?.let { "$it / $maxCallVol" } ?: "None (Idle)"}",
                        style = MaterialTheme.typography.labelMedium,
                        color = CallBoostTextSecondary
                    )
                    Text(
                        text = "Media STREAM_MUSIC: $curMusicVol / $maxMusicVol (Untouched)",
                        style = MaterialTheme.typography.labelMedium,
                        color = CallBoostSuccess
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedButton(
                    onClick = onMaximizeCallVolume,
                    border = BorderStroke(1.dp, CallBoostPrimaryAccent.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("maximize_call_volume_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = null,
                        tint = CallBoostPrimaryAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Apply Maximum Permitted Call Volume ($maxCallVol / $maxCallVol)",
                        style = MaterialTheme.typography.titleSmall,
                        color = CallBoostTextPrimary
                    )
                }
            }
        }

        // 5. Active Device Routing & Quick Profile Switcher
        item {
            TechnicalCard {
                SectionHeader(
                    title = "Audio Device Routing & Profiles",
                    subtitle = "Physical device connection vs. active call output route"
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DeviceCategory.entries.forEach { category ->
                        val isActiveRoute = uiState.activeDeviceCategory == category
                        val profile = uiState.profiles[category]
                            ?: DeviceProfileDefaults.defaultProfileFor(category)

                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    onSelectProfileShortcut(category)
                                    onNavigate(CallBoostDestination.PROFILES)
                                }
                                .testTag("profile_card_${category.id}"),
                            color = if (isActiveRoute) CallBoostPrimaryContainer else CallBoostElevatedSurface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                width = if (isActiveRoute) 1.5.dp else 1.dp,
                                color = if (isActiveRoute) CallBoostPrimaryAccent else CallBoostBorder
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                horizontalAlignment = Alignment.Start
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = iconForDeviceCategory(category),
                                        contentDescription = category.displayName,
                                        tint = if (isActiveRoute) CallBoostPrimaryAccent else CallBoostTextSecondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    if (isActiveRoute) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(CallBoostSuccess)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = category.shortLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = CallBoostTextPrimary
                                )
                                Text(
                                    text = when (profile.enhancementMode) {
                                        EnhancementMode.STANDARD -> "Standard Vol"
                                        EnhancementMode.EXPERIMENTAL -> "+${profile.experimentalGainMb / 100f}dB DSP"
                                        EnhancementMode.DISABLED -> "Disabled"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (profile.enhancementMode == EnhancementMode.EXPERIMENTAL) {
                                        CallBoostWarning
                                    } else {
                                        CallBoostTextSecondary
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // 6. Automatic Detection & DSP Compatibility Summary + Quick Toggles
        item {
            TechnicalCard {
                SectionHeader(
                    title = "Detection & DSP Telemetry",
                    subtitle = "Quick subsystem switches and hardware compatibility status"
                )

                Spacer(modifier = Modifier.height(10.dp))

                QuickToggleRow(
                    icon = Icons.Default.PhoneCallback,
                    title = "Cellular SIM Call Detection",
                    subtitle = if (uiState.permissions.readPhoneStateGranted) {
                        "TelephonyCallback active (Ringing / Off-Hook / Idle)"
                    } else {
                        "Requires READ_PHONE_STATE permission"
                    },
                    checked = uiState.settings.simDetectionEnabled,
                    onCheckedChange = onToggleSimDetection,
                    tag = "quick_toggle_sim"
                )

                HorizontalDivider(color = CallBoostBorder, modifier = Modifier.padding(vertical = 8.dp))

                QuickToggleRow(
                    icon = Icons.Default.NotificationsActive,
                    title = "VoIP Call Notification Monitor",
                    subtitle = if (uiState.permissions.notificationListenerEnabled) {
                        "Monitoring WhatsApp, Telegram, Discord, Signal & Messenger"
                    } else {
                        "Requires Notification Listener Access in Android Settings"
                    },
                    checked = uiState.settings.voipDetectionEnabled,
                    onCheckedChange = onToggleVoipDetection,
                    tag = "quick_toggle_voip"
                )

                HorizontalDivider(color = CallBoostBorder, modifier = Modifier.padding(vertical = 8.dp))

                QuickToggleRow(
                    icon = Icons.Default.Tune,
                    title = "Experimental DSP Engine (LoudnessEnhancer + EQ)",
                    subtitle = uiState.dspState.actualEffectStatus,
                    checked = uiState.settings.experimentalDspEnabled,
                    onCheckedChange = onToggleExperimentalDsp,
                    tag = "quick_toggle_dsp"
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Navigation Shortcuts to DSP Lab, Diagnostics, and Onboarding
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { onNavigate(CallBoostDestination.PROFILES) },
                        border = BorderStroke(1.dp, CallBoostWarning.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("shortcut_dsp_lab_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.GraphicEq,
                            contentDescription = null,
                            tint = CallBoostWarning,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Open DSP Lab",
                            style = MaterialTheme.typography.titleSmall,
                            color = CallBoostTextPrimary
                        )
                    }

                    OutlinedButton(
                        onClick = { onNavigate(CallBoostDestination.DIAGNOSTICS) },
                        border = BorderStroke(1.dp, CallBoostPrimaryAccent.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("shortcut_diagnostics_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Analytics,
                            contentDescription = null,
                            tint = CallBoostPrimaryAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Diagnostics",
                            style = MaterialTheme.typography.titleSmall,
                            color = CallBoostTextPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SessionLifecyclePipelineBar(currentState: CallSessionLifecycleState) {
    val stages = listOf(
        CallSessionLifecycleState.IDLE to "IDLE",
        CallSessionLifecycleState.RINGING to "DETECT",
        CallSessionLifecycleState.ROUTING to "ROUTE",
        CallSessionLifecycleState.ENHANCING to "BOOST",
        CallSessionLifecycleState.MONITORING to "ACTIVE",
        CallSessionLifecycleState.RESTORING to "RESTORE"
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        stages.forEach { (stage, shortName) ->
            val isHighlighted = when {
                currentState == stage -> true
                currentState == CallSessionLifecycleState.DETECTED && stage == CallSessionLifecycleState.RINGING -> true
                currentState == CallSessionLifecycleState.ACTIVE && stage == CallSessionLifecycleState.ROUTING -> true
                else -> false
            }
            val bgColor = when {
                isHighlighted && currentState == CallSessionLifecycleState.IDLE -> CallBoostElevatedSurface
                isHighlighted -> CallBoostPrimaryContainer
                else -> CallBoostElevatedSurface.copy(alpha = 0.5f)
            }
            val borderColor = when {
                isHighlighted && currentState != CallSessionLifecycleState.IDLE -> CallBoostPrimaryAccent
                isHighlighted -> CallBoostTextSecondary
                else -> CallBoostBorder
            }

            Surface(
                modifier = Modifier.weight(1f),
                color = bgColor,
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, borderColor)
            ) {
                Box(
                    modifier = Modifier.padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = shortName,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isHighlighted) CallBoostTextPrimary else CallBoostTextMuted,
                        fontWeight = if (isHighlighted) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickToggleRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (checked) CallBoostPrimaryAccent else CallBoostTextMuted,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = CallBoostTextPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = CallBoostTextSecondary
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = CallBoostTextPrimary,
                checkedTrackColor = CallBoostPrimaryAccent
            ),
            modifier = Modifier.testTag(tag)
        )
    }
}
