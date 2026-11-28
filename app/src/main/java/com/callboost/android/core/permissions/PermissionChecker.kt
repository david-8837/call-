package com.callboost.android.core.permissions

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.callboost.android.detection.NotificationMonitor

data class PermissionStatusSnapshot(
    val readPhoneStateGranted: Boolean,
    val notificationListenerEnabled: Boolean,
    val postNotificationsGranted: Boolean,
    val modifyAudioSettingsGranted: Boolean
) {
    val allCoreGranted: Boolean
        get() = readPhoneStateGranted && notificationListenerEnabled && modifyAudioSettingsGranted

    val missingCount: Int
        get() = listOf(
            readPhoneStateGranted,
            notificationListenerEnabled,
            postNotificationsGranted,
            modifyAudioSettingsGranted
        ).count { !it }
}

object PermissionChecker {

    fun checkPermissions(context: Context): PermissionStatusSnapshot {
        val phoneGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED

        val modifyAudioGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.MODIFY_AUDIO_SETTINGS
        ) == PackageManager.PERMISSION_GRANTED

        val postNotifGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        val notifListenerEnabled = isNotificationListenerEnabled(context)

        return PermissionStatusSnapshot(
            readPhoneStateGranted = phoneGranted,
            notificationListenerEnabled = notifListenerEnabled,
            postNotificationsGranted = postNotifGranted,
            modifyAudioSettingsGranted = modifyAudioGranted
        )
    }

    fun isNotificationListenerEnabled(context: Context): Boolean {
        val cn = ComponentName(context, NotificationMonitor::class.java)
        val flat = try {
            Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
        } catch (e: Exception) {
            null
        }
        return flat?.split(":")?.any { componentString ->
            ComponentName.unflattenFromString(componentString) == cn
        } == true
    }
}
