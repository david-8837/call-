package com.callboost.android.device

import com.callboost.android.data.models.AudioProfile
import com.callboost.android.data.models.CompatibilityStatus
import com.callboost.android.data.models.DeviceCategory
import com.callboost.android.data.models.EnhancementMode

object DeviceProfileDefaults {

    fun defaultProfileFor(category: DeviceCategory): AudioProfile = when (category) {
        DeviceCategory.WIRED_IEM -> AudioProfile(
            profileId = category.id,
            profileName = "Wired IEM / 3.5mm & USB-C",
            deviceType = DeviceCategory.WIRED_IEM,
            enabled = true,
            autoMaxCallVolume = true,
            targetVolumePercent = 100,
            enhancementMode = EnhancementMode.STANDARD,
            experimentalGainMb = 600, // +6.0 dB default experimental target
            voicePresenceEqEnabled = true,
            limiterEnabled = true,
            compatibilityStatus = CompatibilityStatus.VERIFIED_VOLUME_ONLY
        )
        DeviceCategory.PHONE_SPEAKER -> AudioProfile(
            profileId = category.id,
            profileName = "Phone Earpiece & Speaker",
            deviceType = DeviceCategory.PHONE_SPEAKER,
            enabled = true,
            autoMaxCallVolume = true,
            targetVolumePercent = 100,
            enhancementMode = EnhancementMode.STANDARD,
            experimentalGainMb = 450, // +4.5 dB
            voicePresenceEqEnabled = true,
            limiterEnabled = true,
            compatibilityStatus = CompatibilityStatus.VERIFIED_VOLUME_ONLY
        )
        DeviceCategory.BLUETOOTH -> AudioProfile(
            profileId = category.id,
            profileName = "Bluetooth Headset / Buds",
            deviceType = DeviceCategory.BLUETOOTH,
            enabled = true,
            autoMaxCallVolume = true,
            targetVolumePercent = 95,
            enhancementMode = EnhancementMode.STANDARD,
            experimentalGainMb = 300, // +3.0 dB
            voicePresenceEqEnabled = false,
            limiterEnabled = true,
            compatibilityStatus = CompatibilityStatus.VERIFIED_VOLUME_ONLY
        )
    }

    fun allDefaults(): Map<DeviceCategory, AudioProfile> =
        DeviceCategory.entries.associateWith { defaultProfileFor(it) }
}
