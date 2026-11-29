package com.callboost.android.presentation.diagnostics

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.callboost.android.detection.SimTelephonyState
import com.callboost.android.presentation.CallBoostUiState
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
import com.callboost.android.ui.theme.CallBoostTextMuted
import com.callboost.android.ui.theme.CallBoostTextPrimary
import com.callboost.android.ui.theme.CallBoostTextSecondary
import com.callboost.android.ui.theme.CallBoostWarning
import com.callboost.android.ui.theme.CallBoostWarningContainer

/**
 * Technical Audio & Call Detection Diagnostics Screen (Section 10.D, Milestones 2, 4, 6).
 */
@Composable
fun DiagnosticsScreen(
    uiState: CallBoostUiState,
    onRefreshDiagnostics: () -> Unit,
    onRunSession0Probe: () -> Unit,
    onTriggerDiagnosticSimState: (SimTelephonyState) -> Unit,
    onClearLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
    val diag = uiState.diagnostics

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("diagnostics_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Platform & AudioManager Hardware Telemetry
        item {
            TechnicalCard(elevated = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionHeader(
                        title = "Hardware & OS Audio Telemetry",
                        subtitle = "Live AudioManager, routing & HAL readout"
                    )
                    OutlinedButton(
                        onClick = onRefreshDiagnostics,
                        border = BorderStroke(1.dp, CallBoostPrimaryAccent),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("refresh_diagnostics_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh Diagnostics",
                            tint = CallBoostPrimaryAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Refresh", style = MaterialTheme.typography.labelMedium, color = CallBoostTextPrimary)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                TelemetryKeyValueRow(
                    label = "Android Version",
                    value = diag?.androidVersionLabel ?: "Android API 29+"
                )
                TelemetryKeyValueRow(
                    label = "Device Model",
                    value = diag?.deviceModelLabel ?: "Android Device"
                )
                TelemetryKeyValueRow(
                    label = "AudioManager Mode",
                    value = diag?.audioMode ?: "MODE_NORMAL (0)",
                    valueColor = CallBoostPrimaryAccent
                )
                TelemetryKeyValueRow(
                    label = "Active Comms Route",
                    value = diag?.activeRoute ?: uiState.activeRouteDescription,
                    valueColor = CallBoostSuccess
                )
                TelemetryKeyValueRow(
                    label = "STREAM_VOICE_CALL",
                    value = "${diag?.callVolume ?: 5} / ${diag?.maximumCallVolume ?: 7} (Min: ${diag?.minCallVolume ?: 1})"
                )
                TelemetryKeyValueRow(
                    label = "STREAM_MUSIC (Isolated)",
                    value = "${diag?.musicVolume ?: 8} / ${diag?.maximumMusicVolume ?: 15} (Unmodified)",
                    valueColor = CallBoostSuccess
                )
            }
        }

        // 2. Connected Audio Output Endpoints
        item {
            TechnicalCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionHeader(
                        title = "Connected Output Endpoints",
                        subtitle = "AudioManager.getDevices(GET_DEVICES_OUTPUTS)"
                    )
                    SemanticTagBadge(
                        text = "${uiState.connectedDevices.size} ENDPOINT(S)",
                        color = CallBoostPrimaryAccent,
                        containerColor = CallBoostPrimaryContainer
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (uiState.connectedDevices.isEmpty()) {
                    Text(
                        text = "No external audio sinks enumerated. Using default built-in handset earpiece/speaker.",
                        style = MaterialTheme.typography.bodySmall,
                        color = CallBoostTextSecondary
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        uiState.connectedDevices.forEach { device ->
                            Surface(
                                color = CallBoostElevatedSurface,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (device.isCommunicationRoute) CallBoostSuccess.copy(alpha = 0.6f) else CallBoostBorder
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = iconForDeviceCategory(device.category),
                                            contentDescription = null,
                                            tint = if (device.isCommunicationRoute) CallBoostSuccess else CallBoostPrimaryAccent,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column {
                                            Text(
                                                text = "${device.productName} (#${device.id})",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = CallBoostTextPrimary
                                            )
                                            Text(
                                                text = "${device.typeLabel} • Profile: ${device.category.shortLabel}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = CallBoostTextSecondary
                                            )
                                        }
                                    }

                                    SemanticTagBadge(
                                        text = if (device.isCommunicationRoute) "ACTIVE ROUTE" else "CONNECTED",
                                        color = if (device.isCommunicationRoute) CallBoostSuccess else CallBoostTextSecondary,
                                        containerColor = if (device.isCommunicationRoute) CallBoostSuccessContainer else CallBoostBorder
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Call Detection & DSP Compatibility Matrix
        item {
            TechnicalCard {
                SectionHeader(
                    title = "Detection & DSP Compatibility Matrix",
                    subtitle = "Verification of TelephonyCallback, NotificationListener, and AudioEffect HAL"
                )
                Spacer(modifier = Modifier.height(10.dp))

                TelemetryKeyValueRow(
                    label = "SIM Call Detector State",
                    value = if (diag?.simDetectionActive == true) "REGISTERED (TelephonyCallback)" else "INACTIVE / PERMISSION NEEDED",
                    valueColor = if (diag?.simDetectionActive == true) CallBoostSuccess else CallBoostWarning
                )
                TelemetryKeyValueRow(
                    label = "VoIP Notification Listener",
                    value = if (diag?.notificationListenerConnected == true) "CONNECTED (7 VoIP Packages)" else "NOT ENABLED IN SETTINGS",
                    valueColor = if (diag?.notificationListenerConnected == true) CallBoostSuccess else CallBoostWarning
                )
                TelemetryKeyValueRow(
                    label = "Active Session Lifecycle",
                    value = "${uiState.activeSession.callState.label} (${uiState.activeSession.callSource.displayName})",
                    valueColor = CallBoostPrimaryAccent
                )
                TelemetryKeyValueRow(
                    label = "LoudnessEnhancer Descriptor",
                    value = if (diag?.loudnessEnhancerAvailable == true) "AVAILABLE IN HAL" else "NOT REPORTED",
                    valueColor = if (diag?.loudnessEnhancerAvailable == true) CallBoostSuccess else CallBoostError
                )
                TelemetryKeyValueRow(
                    label = "DynamicsProcessing Descriptor",
                    value = if (diag?.dynamicsProcessingAvailable == true) "AVAILABLE (API 28+)" else "NOT REPORTED",
                    valueColor = if (diag?.dynamicsProcessingAvailable == true) CallBoostSuccess else CallBoostError
                )
                TelemetryKeyValueRow(
                    label = "DSP Initialized State",
                    value = if (diag?.dspInitialized == true) "ACTIVE" else "STANDBY",
                    valueColor = if (diag?.dspInitialized == true) CallBoostWarning else CallBoostTextSecondary
                )
                TelemetryKeyValueRow(
                    label = "Global Session 0 Mix Probe",
                    value = when {
                        diag?.globalSession0Probed != true -> "NOT YET PROBED"
                        diag.globalSession0Supported -> "INITIALIZED (Call Impact Unverified)"
                        else -> "BLOCKED BY ANDROID HAL"
                    },
                    valueColor = CallBoostWarning
                )
                if (!diag?.lastError.isNullOrBlank()) {
                    TelemetryKeyValueRow(
                        label = "Last DSP / HAL Exception",
                        value = diag?.lastError ?: "",
                        valueColor = CallBoostError
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // State Machine Self-Test Triggers (Allows verifying RINGING -> OFFHOOK -> IDLE restoration without waiting for an external caller)
                Text(
                    text = "SESSION STATE MACHINE SELF-TEST HARNESS:",
                    style = MaterialTheme.typography.labelSmall,
                    color = CallBoostTextSecondary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onTriggerDiagnosticSimState(SimTelephonyState.RINGING) },
                        border = BorderStroke(1.dp, CallBoostWarning),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("diag_sim_ringing_btn")
                    ) {
                        Text("1. Ringing", style = MaterialTheme.typography.labelMedium, color = CallBoostWarning)
                    }
                    OutlinedButton(
                        onClick = { onTriggerDiagnosticSimState(SimTelephonyState.OFFHOOK) },
                        border = BorderStroke(1.dp, CallBoostSuccess),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("diag_sim_offhook_btn")
                    ) {
                        Text("2. Off-Hook", style = MaterialTheme.typography.labelMedium, color = CallBoostSuccess)
                    }
                    OutlinedButton(
                        onClick = { onTriggerDiagnosticSimState(SimTelephonyState.IDLE) },
                        border = BorderStroke(1.dp, CallBoostPrimaryAccent),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("diag_sim_idle_btn")
                    ) {
                        Text("3. End/Restore", style = MaterialTheme.typography.labelMedium, color = CallBoostPrimaryAccent)
                    }
                }
            }
        }

        // 4. Privacy-Safe Diagnostic Event Log Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionHeader(
                    title = "Latest Diagnostic Events (${uiState.events.size})",
                    subtitle = "Privacy-scrubbed local ring buffer (Zero personal notification text)",
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = onClearLogs,
                    border = BorderStroke(1.dp, CallBoostBorder),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("clear_logs_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteSweep,
                        contentDescription = "Clear Logs",
                        tint = CallBoostTextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Clear", style = MaterialTheme.typography.labelMedium, color = CallBoostTextSecondary)
                }
            }
        }

        // 5. Event Log Items
        items(uiState.events, key = { it.id }) { event ->
            Surface(
                color = CallBoostElevatedSurface,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(
                    1.dp,
                    if (event.isWarningOrError) CallBoostWarning.copy(alpha = 0.5f) else CallBoostBorder
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "[${event.subsystem}]",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (event.isWarningOrError) CallBoostWarning else CallBoostPrimaryAccent,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = event.formattedTime,
                            style = MaterialTheme.typography.labelSmall,
                            color = CallBoostTextMuted
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = event.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = CallBoostTextPrimary
                    )
                }
            }
        }
    }
}
