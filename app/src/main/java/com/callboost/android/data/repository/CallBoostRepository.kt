package com.callboost.android.data.repository

import com.callboost.android.data.models.AppSettings
import com.callboost.android.data.models.AudioProfile
import com.callboost.android.data.models.DeviceCategory
import com.callboost.android.data.preferences.CallBoostPreferences
import kotlinx.coroutines.flow.Flow

class CallBoostRepository(
    private val preferences: CallBoostPreferences
) {
    val appSettings: Flow<AppSettings> = preferences.appSettingsFlow
    val profiles: Flow<Map<DeviceCategory, AudioProfile>> = preferences.profilesFlow

    suspend fun updateSettings(transform: (AppSettings) -> AppSettings) {
        preferences.updateAppSettings(transform)
    }

    suspend fun saveProfile(profile: AudioProfile) {
        preferences.updateProfile(profile)
    }

    suspend fun resetProfiles() {
        preferences.resetAllProfilesToDefault()
    }
}
