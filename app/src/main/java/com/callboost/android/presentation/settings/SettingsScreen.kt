package com.callboost.android.presentation.settings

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PhoneCallback
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SettingsSuggest
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.callboost.android.data.models.AppSettings
import com.callboost.android.data.models.AudioProfile
import com.callboost.android.data.models.CallSource
import com.callboost.android.data.models.DeviceCategory
import com.callboost.android.presentation.components.SectionHeader
import com.callboost.android.presentation.components.SemanticTagBadge
import com.callboost.android.presentation.components.TechnicalCard
import com.callboost.android.presentation.components.TelemetryKeyValueRow
import com.callboost.android.R
import com.callboost.android.ui.theme.CallBoostBorder
import com.callboost.android.ui.theme.CallBoostElevatedSurface
import com.callboost.android.ui.theme.CallBoostPrimaryAccent
import com.callboost.android.ui.theme.CallBoostPrimaryContainer
import com.callboost.android.ui.theme.CallBoostSuccess
import com.callboost.android.ui.theme.CallBoostSuccessContainer
import com.callboost.android.ui.theme.CallBoostTextPrimary
import com.callboost.android.ui.theme.CallBoostTextSecondary
import com.callboost.android.ui.theme.CallBoostWarning
import com.callboost.android.ui.theme.CallBoostWarningContainer

/**
 * CallBoost Settings, Background Operation Information & Privacy Architecture Screen (Section 10.E & Section 17).
 */
@Composable
fun SettingsScreen(
    settings: AppSettings,
    profiles: Map<DeviceCategory, AudioProfile>,
    onToggleMonitoring: (Boolean) -> Unit,
    onToggleSimDetection: (Boolean) -> Unit,
    onToggleVoipDetection: (Boolean) -> Unit,
    onToggleExperimentalDsp: (Boolean) -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onResetProfiles: () -> Unit,
    modifier: Modifier = Modifier
) {
    val voipSources = listOf(
        CallSource.VOIP_WHATSAPP,
        CallSource.VOIP_WHATSAPP_BUSINESS,
        CallSource.VOIP_TELEGRAM,
        CallSource.VOIP_TELEGRAM_X,
        CallSource.VOIP_DISCORD,
        CallSource.VOIP_SIGNAL,
        CallSource.VOIP_MESSENGER
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Core Detection & Audio Engine Switches
        item {
            TechnicalCard(elevated = true) {
                SectionHeader(
                    title = "Engine & Detection Preferences",
                    subtitle = "Persisted automatically in Jetpack DataStore"
                )
                Spacer(modifier = Modifier.height(12.dp))

                SettingsSwitchRow(
                    icon = Icons.Default.SettingsSuggest,
                    title = "Automatic Session Monitoring",
                    description = "Master switch for automatic call detection, profile switching, and post-call volume restoration.",
                    checked = settings.monitoringEnabled,
                    onCheckedChange = onToggleMonitoring,
                    testTag = "settings_monitoring_switch"
                )
                HorizontalDivider(color = CallBoostBorder, modifier = Modifier.padding(vertical = 8.dp))

                SettingsSwitchRow(
                    icon = Icons.Default.PhoneCallback,
                    title = "Cellular SIM Call Detection",
                    description = "Monitor Android TelephonyCallback for incoming, active, and terminated SIM voice calls.",
                    checked = settings.simDetectionEnabled,
                    onCheckedChange = onToggleSimDetection,
                    testTag = "settings_sim_switch"
                )
                HorizontalDivider(color = CallBoostBorder, modifier = Modifier.padding(vertical = 8.dp))

                SettingsSwitchRow(
                    icon = Icons.Default.NotificationsActive,
                    title = "VoIP Notification Call Detection",
                    description = "Best-effort NotificationListenerService monitoring for ongoing voice calls across supported VoIP packages.",
                    checked = settings.voipDetectionEnabled,
                    onCheckedChange = onToggleVoipDetection,
                    testTag = "settings_voip_switch"
                )
                HorizontalDivider(color = CallBoostBorder, modifier = Modifier.padding(vertical = 8.dp))

                SettingsSwitchRow(
                    icon = Icons.Default.Tune,
                    title = "Experimental DSP Engine Master",
                    description = "Permit Experimental DSP profiles to initialize LoudnessEnhancer and DynamicsProcessing voice EQ/Limiter.",
                    checked = settings.experimentalDspEnabled,
                    onCheckedChange = onToggleExperimentalDsp,
                    testTag = "settings_dsp_switch"
                )
                HorizontalDivider(color = CallBoostBorder, modifier = Modifier.padding(vertical = 8.dp))

                SettingsSwitchRow(
                    icon = Icons.Default.Notifications,
                    title = "Session Status Notification",
                    description = "Display low-priority status bar indicator when CallBoost background session monitor is active.",
                    checked = settings.notificationEnabled,
                    onCheckedChange = onToggleNotifications,
                    testTag = "settings_notification_switch"
                )
            }
        }

        // 2. Supported VoIP Package Matrix
        item {
            TechnicalCard {
                SectionHeader(
                    title = "Monitored VoIP Communication Packages",
                    subtitle = "Notification metadata inspection targets (Best-effort detection)"
                )
                Spacer(modifier = Modifier.height(10.dp))

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    voipSources.forEach { source ->
                        Surface(
                            color = CallBoostElevatedSurface,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, CallBoostBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = source.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = CallBoostTextPrimary
                                )
                                Text(
                                    text = source.packageName ?: "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CallBoostPrimaryAccent
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Device Profiles Summary & Factory Reset
        item {
            TechnicalCard {
                SectionHeader(
                    title = "Device Profiles Summary",
                    subtitle = "Current persisted configuration for Wired IEM, Speaker & Bluetooth"
                )
                Spacer(modifier = Modifier.height(10.dp))

                DeviceCategory.entries.forEach { cat ->
                    val p = profiles[cat]
                    if (p != null) {
                        TelemetryKeyValueRow(
                            label = p.deviceType.shortLabel,
                            value = "${p.enhancementMode.name} • Vol ${if (p.autoMaxCallVolume) "100% Max" else "${p.targetVolumePercent}%"} • +${p.experimentalGainMb}mB"
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onResetProfiles,
                    border = BorderStroke(1.dp, CallBoostWarning),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reset_profiles_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.RestartAlt,
                        contentDescription = null,
                        tint = CallBoostWarning,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Reset All Audio Profiles to Factory Defaults",
                        style = MaterialTheme.typography.titleSmall,
                        color = CallBoostTextPrimary
                    )
                }
            }
        }

        // 4. Background Operation & Manufacturer Battery Restrictions (Section 8)
        item {
            TechnicalCard(accentBorderColor = CallBoostWarning.copy(alpha = 0.45f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.BatteryAlert,
                        contentDescription = null,
                        tint = CallBoostWarning,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Background Operation & MIUI / HyperOS Notes",
                        style = MaterialTheme.typography.titleMedium,
                        color = CallBoostTextPrimary
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "• CallBoost uses Android's system-bound NotificationListenerService and registered TelephonyCallback to monitor communication sessions without claiming restricted ROLE_DIALER phoneCall foreground service privileges.\n" +
                        "• On Redmi Note 11 (MIUI / HyperOS Android 13) and similar OEM ROMs, aggressive battery savers can suspend background services. For uninterrupted call detection, set CallBoost's Battery Saver policy to 'No Restrictions' and enable 'Autostart' in App Info.",
                    style = MaterialTheme.typography.bodySmall,
                    color = CallBoostTextSecondary
                )
            }
        }

        // 5. Privacy & Security Guarantee (Section 17)
        item {
            TechnicalCard(accentBorderColor = CallBoostSuccess.copy(alpha = 0.5f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.PrivacyTip,
                        contentDescription = null,
                        tint = CallBoostSuccess,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.privacy_notice_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = CallBoostTextPrimary
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.privacy_notice_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = CallBoostTextPrimary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "• No call recording or conversation transcription\n" +
                        "• No microphone recording (RECORD_AUDIO omitted)\n" +
                        "• No contacts, call history, or SMS collection\n" +
                        "• No telemetry uploads, analytics, or advertising SDKs",
                    style = MaterialTheme.typography.bodySmall,
                    color = CallBoostTextSecondary
                )
            }
        }

        // 6. About CallBoost
        item {
            TechnicalCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = CallBoostPrimaryAccent,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "About CallBoost",
                            style = MaterialTheme.typography.titleMedium,
                            color = CallBoostTextPrimary
                        )
                    }
                    SemanticTagBadge(
                        text = "v0.1.0 PROTOTYPE",
                        color = CallBoostPrimaryAccent,
                        containerColor = CallBoostPrimaryContainer
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                TelemetryKeyValueRow(label = "Application Version", value = "0.1.0 (Build 1)")
                TelemetryKeyValueRow(label = "Target Architecture", value = "Android 10+ (API 29 – 36) • No Root")
                TelemetryKeyValueRow(label = "Primary Reference Device", value = "Redmi Note 11 (Android 13)")
                TelemetryKeyValueRow(label = "Engineering Focus", value = "Wired IEM & Voice Call Loudness")
            }
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (checked) CallBoostPrimaryAccent else CallBoostTextSecondary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = CallBoostTextPrimary,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = CallBoostTextSecondary
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = CallBoostTextPrimary,
                checkedTrackColor = CallBoostPrimaryAccent
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}
