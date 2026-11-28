package com.callboost.android.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.callboost.android.data.models.AppSettings
import com.callboost.android.data.models.AudioProfile
import com.callboost.android.data.models.CompatibilityStatus
import com.callboost.android.data.models.DeviceCategory
import com.callboost.android.data.models.EnhancementMode
import com.callboost.android.device.DeviceProfileDefaults
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

val Context.callBoostDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "callboost_preferences"
)

class CallBoostPreferences(private val dataStore: DataStore<Preferences>) {

    private object Keys {
        val MONITORING_ENABLED = booleanPreferencesKey("monitoring_enabled")
        val SIM_DETECTION_ENABLED = booleanPreferencesKey("sim_detection_enabled")
        val VOIP_DETECTION_ENABLED = booleanPreferencesKey("voip_detection_enabled")
        val EXPERIMENTAL_DSP_ENABLED = booleanPreferencesKey("experimental_dsp_enabled")
        val SELECTED_PROFILE = stringPreferencesKey("selected_profile")
        val NOTIFICATION_ENABLED = booleanPreferencesKey("notification_enabled")
        val ONBOARDING_DISMISSED = booleanPreferencesKey("onboarding_dismissed")

        fun profileEnabled(cat: DeviceCategory) = booleanPreferencesKey("profile_${cat.id}_enabled")
        fun profileAutoMax(cat: DeviceCategory) = booleanPreferencesKey("profile_${cat.id}_auto_max")
        fun profileTargetVolPct(cat: DeviceCategory) = intPreferencesKey("profile_${cat.id}_vol_pct")
        fun profileMode(cat: DeviceCategory) = stringPreferencesKey("profile_${cat.id}_mode")
        fun profileGainMb(cat: DeviceCategory) = intPreferencesKey("profile_${cat.id}_gain_mb")
        fun profileVoiceEq(cat: DeviceCategory) = booleanPreferencesKey("profile_${cat.id}_voice_eq")
        fun profileLimiter(cat: DeviceCategory) = booleanPreferencesKey("profile_${cat.id}_limiter")
        fun profileCompat(cat: DeviceCategory) = stringPreferencesKey("profile_${cat.id}_compat")
    }

    val appSettingsFlow: Flow<AppSettings> = dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { prefs ->
            val selectedProfileId = prefs[Keys.SELECTED_PROFILE] ?: DeviceCategory.WIRED_IEM.id
            val category = DeviceCategory.entries.firstOrNull { it.id == selectedProfileId }
                ?: DeviceCategory.WIRED_IEM

            AppSettings(
                monitoringEnabled = prefs[Keys.MONITORING_ENABLED] ?: true,
                simDetectionEnabled = prefs[Keys.SIM_DETECTION_ENABLED] ?: true,
                voipDetectionEnabled = prefs[Keys.VOIP_DETECTION_ENABLED] ?: true,
                experimentalDspEnabled = prefs[Keys.EXPERIMENTAL_DSP_ENABLED] ?: false,
                selectedProfile = category,
                notificationEnabled = prefs[Keys.NOTIFICATION_ENABLED] ?: true,
                onboardingDismissed = prefs[Keys.ONBOARDING_DISMISSED] ?: false
            )
        }

    val profilesFlow: Flow<Map<DeviceCategory, AudioProfile>> = dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { prefs ->
            DeviceCategory.entries.associateWith { category ->
                val default = DeviceProfileDefaults.defaultProfileFor(category)
                val modeStr = prefs[Keys.profileMode(category)] ?: default.enhancementMode.name
                val mode = EnhancementMode.entries.firstOrNull { it.name == modeStr }
                    ?: default.enhancementMode
                val compatStr = prefs[Keys.profileCompat(category)] ?: default.compatibilityStatus.name
                val compat = CompatibilityStatus.entries.firstOrNull { it.name == compatStr }
                    ?: default.compatibilityStatus

                default.copy(
                    enabled = prefs[Keys.profileEnabled(category)] ?: default.enabled,
                    autoMaxCallVolume = prefs[Keys.profileAutoMax(category)] ?: default.autoMaxCallVolume,
                    targetVolumePercent = (prefs[Keys.profileTargetVolPct(category)] ?: default.targetVolumePercent).coerceIn(20, 100),
                    enhancementMode = mode,
                    experimentalGainMb = (prefs[Keys.profileGainMb(category)] ?: default.experimentalGainMb).coerceIn(0, 1200),
                    voicePresenceEqEnabled = prefs[Keys.profileVoiceEq(category)] ?: default.voicePresenceEqEnabled,
                    limiterEnabled = prefs[Keys.profileLimiter(category)] ?: default.limiterEnabled,
                    compatibilityStatus = compat
                )
            }
        }

    suspend fun updateAppSettings(transform: (AppSettings) -> AppSettings) {
        dataStore.edit { prefs ->
            val currentCategoryStr = prefs[Keys.SELECTED_PROFILE] ?: DeviceCategory.WIRED_IEM.id
            val currentCategory = DeviceCategory.entries.firstOrNull { it.id == currentCategoryStr }
                ?: DeviceCategory.WIRED_IEM
            val current = AppSettings(
                monitoringEnabled = prefs[Keys.MONITORING_ENABLED] ?: true,
                simDetectionEnabled = prefs[Keys.SIM_DETECTION_ENABLED] ?: true,
                voipDetectionEnabled = prefs[Keys.VOIP_DETECTION_ENABLED] ?: true,
                experimentalDspEnabled = prefs[Keys.EXPERIMENTAL_DSP_ENABLED] ?: false,
                selectedProfile = currentCategory,
                notificationEnabled = prefs[Keys.NOTIFICATION_ENABLED] ?: true,
                onboardingDismissed = prefs[Keys.ONBOARDING_DISMISSED] ?: false
            )
            val updated = transform(current)
            prefs[Keys.MONITORING_ENABLED] = updated.monitoringEnabled
            prefs[Keys.SIM_DETECTION_ENABLED] = updated.simDetectionEnabled
            prefs[Keys.VOIP_DETECTION_ENABLED] = updated.voipDetectionEnabled
            prefs[Keys.EXPERIMENTAL_DSP_ENABLED] = updated.experimentalDspEnabled
            prefs[Keys.SELECTED_PROFILE] = updated.selectedProfile.id
            prefs[Keys.NOTIFICATION_ENABLED] = updated.notificationEnabled
            prefs[Keys.ONBOARDING_DISMISSED] = updated.onboardingDismissed
        }
    }

    suspend fun updateProfile(profile: AudioProfile) {
        val cat = profile.deviceType
        dataStore.edit { prefs ->
            prefs[Keys.profileEnabled(cat)] = profile.enabled
            prefs[Keys.profileAutoMax(cat)] = profile.autoMaxCallVolume
            prefs[Keys.profileTargetVolPct(cat)] = profile.targetVolumePercent.coerceIn(20, 100)
            prefs[Keys.profileMode(cat)] = profile.enhancementMode.name
            prefs[Keys.profileGainMb(cat)] = profile.experimentalGainMb.coerceIn(0, 1200)
            prefs[Keys.profileVoiceEq(cat)] = profile.voicePresenceEqEnabled
            prefs[Keys.profileLimiter(cat)] = profile.limiterEnabled
            prefs[Keys.profileCompat(cat)] = profile.compatibilityStatus.name
        }
    }

    suspend fun resetAllProfilesToDefault() {
        dataStore.edit { prefs ->
            DeviceCategory.entries.forEach { cat ->
                val default = DeviceProfileDefaults.defaultProfileFor(cat)
                prefs[Keys.profileEnabled(cat)] = default.enabled
                prefs[Keys.profileAutoMax(cat)] = default.autoMaxCallVolume
                prefs[Keys.profileTargetVolPct(cat)] = default.targetVolumePercent
                prefs[Keys.profileMode(cat)] = default.enhancementMode.name
                prefs[Keys.profileGainMb(cat)] = default.experimentalGainMb
                prefs[Keys.profileVoiceEq(cat)] = default.voicePresenceEqEnabled
                prefs[Keys.profileLimiter(cat)] = default.limiterEnabled
                prefs[Keys.profileCompat(cat)] = default.compatibilityStatus.name
            }
        }
    }
}
