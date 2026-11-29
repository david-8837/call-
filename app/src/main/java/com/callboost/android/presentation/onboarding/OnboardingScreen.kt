package com.callboost.android.presentation.onboarding

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.callboost.android.core.logging.DiagnosticLogger
import com.callboost.android.core.permissions.PermissionStatusSnapshot
import com.callboost.android.presentation.components.SectionHeader
import com.callboost.android.presentation.components.SemanticTagBadge
import com.callboost.android.presentation.components.TechnicalCard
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

/**
 * Dedicated Permission Onboarding Screen (Section 9 & Section 10.B).
 * Explains:
 * 1. Phone-state permission (READ_PHONE_STATE)
 * 2. Notification access (NotificationListenerService)
 * 3. Notification permission (POST_NOTIFICATIONS on Android 13+)
 * 4. Audio-settings access (MODIFY_AUDIO_SETTINGS)
 *
 * Automatically re-verifies real permission state upon returning from Android system settings.
 */
@Composable
fun OnboardingScreen(
    permissions: PermissionStatusSnapshot,
    onRefreshPermissions: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Re-check permissions automatically whenever the user returns from Android system settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                onRefreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val phonePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        DiagnosticLogger.log(
            "PERMISSIONS",
            "READ_PHONE_STATE runtime prompt result: granted=$granted"
        )
        onRefreshPermissions()
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        DiagnosticLogger.log(
            "PERMISSIONS",
            "POST_NOTIFICATIONS runtime prompt result: granted=$granted"
        )
        onRefreshPermissions()
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("onboarding_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            TechnicalCard(
                elevated = true,
                accentBorderColor = if (permissions.allCoreGranted) CallBoostSuccess else CallBoostPrimaryAccent
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionHeader(
                        title = "Permissions & System Access",
                        subtitle = "Least-privilege architecture — zero microphone or contact access"
                    )
                    SemanticTagBadge(
                        text = if (permissions.allCoreGranted) "READY" else "${permissions.missingCount} PENDING",
                        color = if (permissions.allCoreGranted) CallBoostSuccess else CallBoostWarning,
                        containerColor = if (permissions.allCoreGranted) CallBoostSuccessContainer else CallBoostWarningContainer
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "CallBoost verifies each permission directly against the Android OS every time you return from System Settings. It never assumes a permission was granted just because a settings screen was opened.",
                    style = MaterialTheme.typography.bodySmall,
                    color = CallBoostTextSecondary
                )

                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onRefreshPermissions,
                    border = BorderStroke(1.dp, CallBoostBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reverify_permissions_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = null,
                        tint = CallBoostPrimaryAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Re-Verify All Android Permission States Now",
                        style = MaterialTheme.typography.titleSmall,
                        color = CallBoostTextPrimary
                    )
                }
            }
        }

        // 1. Phone-State Permission (READ_PHONE_STATE)
        item {
            PermissionOnboardingCard(
                stepNumber = "1",
                icon = Icons.Default.PhoneInTalk,
                title = "Phone-State Permission (READ_PHONE_STATE)",
                purpose = "Required to detect normal cellular SIM call state transitions (CALL_STATE_RINGING, CALL_STATE_OFFHOOK, CALL_STATE_IDLE) via TelephonyCallback so CallBoost can activate your call profile and restore volume when the call ends.",
                privacyGuarantee = "CallBoost never reads phone numbers, call logs, contacts, or SMS messages.",
                isGranted = permissions.readPhoneStateGranted,
                primaryButtonText = if (permissions.readPhoneStateGranted) "Verified Granted" else "Grant Phone-State Permission",
                secondaryButtonText = "App Info Settings",
                onPrimaryClick = {
                    if (!permissions.readPhoneStateGranted) {
                        phonePermissionLauncher.launch(Manifest.permission.READ_PHONE_STATE)
                    }
                },
                onSecondaryClick = { openAppDetailsSettings(context) },
                testTagPrefix = "perm_phone_state"
            )
        }

        // 2. Notification Listener Access (VoIP Call Detection)
        item {
            PermissionOnboardingCard(
                stepNumber = "2",
                icon = Icons.Default.NotificationsActive,
                title = "Notification Listener Access (VoIP Detection)",
                purpose = "Required to detect ongoing voice call notifications from WhatsApp, WhatsApp Business, Telegram, Telegram X, Discord, Signal, and Messenger via NotificationListenerService.",
                privacyGuarantee = "Must be toggled manually in Android Special App Access. CallBoost inspects only notification category flags (CATEGORY_CALL / FLAG_ONGOING_EVENT) and never stores private chat text.",
                isGranted = permissions.notificationListenerEnabled,
                primaryButtonText = if (permissions.notificationListenerEnabled) {
                    "Notification Access Enabled"
                } else {
                    "Open Notification Listener Settings"
                },
                secondaryButtonText = "Re-Check State",
                onPrimaryClick = { openNotificationListenerSettings(context) },
                onSecondaryClick = onRefreshPermissions,
                testTagPrefix = "perm_notification_listener"
            )
        }

        // 3. Notification Permission (POST_NOTIFICATIONS - Android 13+)
        item {
            PermissionOnboardingCard(
                stepNumber = "3",
                icon = Icons.Default.Notifications,
                title = "Status Notification Permission (Android 13+)",
                purpose = "Required on Android 13 (API 33) and newer to display CallBoost's active session monitoring banner and quick status indicator in the status bar.",
                privacyGuarantee = "Used strictly for local CallBoost service status notifications. No promotional or network push notifications.",
                isGranted = permissions.postNotificationsGranted,
                primaryButtonText = if (permissions.postNotificationsGranted) {
                    "Notification Permission Granted"
                } else {
                    "Grant Notification Permission"
                },
                secondaryButtonText = "Notification Settings",
                onPrimaryClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !permissions.postNotificationsGranted) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        openAppNotificationSettings(context)
                    }
                },
                onSecondaryClick = { openAppNotificationSettings(context) },
                testTagPrefix = "perm_post_notifications"
            )
        }

        // 4. Audio-Settings Access (MODIFY_AUDIO_SETTINGS)
        item {
            PermissionOnboardingCard(
                stepNumber = "4",
                icon = Icons.Default.VolumeUp,
                title = "Audio-Settings Access (MODIFY_AUDIO_SETTINGS)",
                purpose = "Normal install-time Android permission required to read and adjust permitted STREAM_VOICE_CALL volume steps, inspect AudioDeviceInfo routes, and initialize experimental LoudnessEnhancer / DynamicsProcessing effects.",
                privacyGuarantee = "Granted automatically by Android at install time. Does not grant microphone recording (RECORD_AUDIO is never requested).",
                isGranted = permissions.modifyAudioSettingsGranted,
                primaryButtonText = "Verified Active (Install-Time Permission)",
                secondaryButtonText = "Open Sound Settings",
                onPrimaryClick = onRefreshPermissions,
                onSecondaryClick = { openSystemSoundSettings(context) },
                testTagPrefix = "perm_modify_audio"
            )
        }

        // 5. Explicitly Prohibited Permissions Guarantee Card
        item {
            TechnicalCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Security,
                        contentDescription = null,
                        tint = CallBoostSuccess,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Permissions CallBoost Never Requests",
                        style = MaterialTheme.typography.titleMedium,
                        color = CallBoostTextPrimary
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "• No Microphone Access (RECORD_AUDIO)\n" +
                        "• No Call Log or Contacts Access (READ_CALL_LOG / READ_CONTACTS)\n" +
                        "• No SMS or Storage Access\n" +
                        "• No Accessibility Service Interception\n" +
                        "• No Root or Privileged Hidden APIs",
                    style = MaterialTheme.typography.bodySmall,
                    color = CallBoostTextSecondary
                )
            }
        }
    }
}

@Composable
private fun PermissionOnboardingCard(
    stepNumber: String,
    icon: ImageVector,
    title: String,
    purpose: String,
    privacyGuarantee: String,
    isGranted: Boolean,
    primaryButtonText: String,
    secondaryButtonText: String,
    onPrimaryClick: () -> Unit,
    onSecondaryClick: () -> Unit,
    testTagPrefix: String
) {
    TechnicalCard(
        accentBorderColor = if (isGranted) CallBoostSuccess.copy(alpha = 0.5f) else CallBoostWarning.copy(alpha = 0.6f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    color = if (isGranted) CallBoostSuccessContainer else CallBoostPrimaryContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "#$stepNumber",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isGranted) CallBoostSuccess else CallBoostPrimaryAccent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isGranted) CallBoostSuccess else CallBoostPrimaryAccent,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = CallBoostTextPrimary
                )
            }

            SemanticTagBadge(
                text = if (isGranted) "GRANTED" else "REQUIRED",
                color = if (isGranted) CallBoostSuccess else CallBoostError,
                containerColor = if (isGranted) CallBoostSuccessContainer else CallBoostErrorContainer
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = purpose,
            style = MaterialTheme.typography.bodyMedium,
            color = CallBoostTextPrimary
        )

        Spacer(modifier = Modifier.height(8.dp))
        Surface(
            color = CallBoostElevatedSurface,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, CallBoostBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (isGranted) Icons.Default.CheckCircle else Icons.Default.Lock,
                    contentDescription = null,
                    tint = if (isGranted) CallBoostSuccess else CallBoostTextSecondary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = privacyGuarantee,
                    style = MaterialTheme.typography.bodySmall,
                    color = CallBoostTextSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onPrimaryClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isGranted) CallBoostSuccessContainer else CallBoostPrimaryAccent,
                    contentColor = if (isGranted) CallBoostSuccess else CallBoostTextPrimary
                ),
                modifier = Modifier
                    .weight(1.3f)
                    .testTag("${testTagPrefix}_primary_btn")
            ) {
                Text(
                    text = primaryButtonText,
                    style = MaterialTheme.typography.labelLarge
                )
            }

            OutlinedButton(
                onClick = onSecondaryClick,
                border = BorderStroke(1.dp, CallBoostBorder),
                modifier = Modifier
                    .weight(0.9f)
                    .testTag("${testTagPrefix}_secondary_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.OpenInNew,
                    contentDescription = null,
                    tint = CallBoostTextSecondary,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = secondaryButtonText,
                    style = MaterialTheme.typography.labelMedium,
                    color = CallBoostTextPrimary
                )
            }
        }
    }
}

private fun openNotificationListenerSettings(context: Context) {
    try {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (e: Exception) {
        openAppDetailsSettings(context)
    }
}

private fun openAppDetailsSettings(context: Context) {
    try {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: Exception) {
    }
}

private fun openAppNotificationSettings(context: Context) {
    try {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: Exception) {
        openAppDetailsSettings(context)
    }
}

private fun openSystemSoundSettings(context: Context) {
    try {
        val intent = Intent(Settings.ACTION_SOUND_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: Exception) {
    }
}
