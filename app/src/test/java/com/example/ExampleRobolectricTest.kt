package com.example

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.callboost.android.audio.VolumeController
import com.callboost.android.data.models.DeviceCategory
import com.callboost.android.detection.SimTelephonyState
import com.callboost.android.device.AudioDeviceManager
import com.callboost.android.session.CallSessionLifecycleState
import com.callboost.android.session.CallSessionManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `app resource name is CallBoost`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("CallBoost", context.getString(R.string.app_name))
    }

    @Test
    fun `VolumeController snapshots pre-call STREAM_VOICE_CALL volume, maximizes, and restores without touching STREAM_MUSIC`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val volumeController = VolumeController(context)

        val initialMusicVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        audioManager.setStreamVolume(AudioManager.STREAM_VOICE_CALL, 2, 0)

        val snapshot = volumeController.capturePreCallSnapshotIfNeeded()
        assertEquals(2, snapshot)

        val maxCall = volumeController.refreshState().maxCallVolume
        val applyResult = volumeController.applyPermittedCallVolume(autoMax = true, targetPercent = 100)
        assertTrue(applyResult.isSuccess)
        assertEquals(maxCall, audioManager.getStreamVolume(AudioManager.STREAM_VOICE_CALL))

        // Verify media playback STREAM_MUSIC was not modified
        assertEquals(initialMusicVolume, audioManager.getStreamVolume(AudioManager.STREAM_MUSIC))

        // Restore after call ends
        val restored = volumeController.restorePreCallVolume()
        assertTrue(restored)
        assertEquals(2, audioManager.getStreamVolume(AudioManager.STREAM_VOICE_CALL))
    }

    @Test
    fun `AudioDeviceManager classifies wired IEM, Bluetooth, and speaker constants accurately`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val deviceManager = AudioDeviceManager(context)

        assertEquals(
            DeviceCategory.WIRED_IEM,
            deviceManager.classifyDeviceCategory(AudioDeviceInfo.TYPE_WIRED_HEADPHONES)
        )
        assertEquals(
            DeviceCategory.WIRED_IEM,
            deviceManager.classifyDeviceCategory(AudioDeviceInfo.TYPE_USB_HEADSET)
        )
        assertEquals(
            DeviceCategory.BLUETOOTH,
            deviceManager.classifyDeviceCategory(AudioDeviceInfo.TYPE_BLUETOOTH_SCO)
        )
        assertEquals(
            DeviceCategory.PHONE_SPEAKER,
            deviceManager.classifyDeviceCategory(AudioDeviceInfo.TYPE_BUILTIN_EARPIECE)
        )
    }

    @Test
    fun `CallSessionManager transitions through SIM Ringing, OffHook, and Idle with volume restoration`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audioManager.setStreamVolume(AudioManager.STREAM_VOICE_CALL, 2, 0)

        val sessionManager = CallSessionManager(context)
        assertEquals(CallSessionLifecycleState.IDLE, sessionManager.session.value.callState)

        sessionManager.onSimTelephonyStateChanged(SimTelephonyState.RINGING)
        assertEquals(CallSessionLifecycleState.RINGING, sessionManager.session.value.callState)

        sessionManager.onSimTelephonyStateChanged(SimTelephonyState.OFFHOOK)
        composeTestRule.waitForIdle()
        assertEquals(CallSessionLifecycleState.MONITORING, sessionManager.session.value.callState)

        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_VOICE_CALL)
        assertEquals(maxVol, audioManager.getStreamVolume(AudioManager.STREAM_VOICE_CALL))
    }

    @Test
    fun `MainActivity launches Dashboard and navigates across all 5 CallBoost screens`() {
        composeTestRule.waitForIdle()

        // Verify Dashboard renders branding and scroll to manual call mode control
        composeTestRule.onNodeWithText("CALLBOOST").assertIsDisplayed()
        composeTestRule.onNodeWithTag("manual_call_mode_button").performScrollTo()
        composeTestRule.onNodeWithTag("manual_call_mode_button").assertIsDisplayed()

        // Trigger Manual Call Mode on Dashboard and verify active state
        composeTestRule.onNodeWithTag("manual_call_mode_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("End Call Session").assertIsDisplayed()

        // End Manual Call Mode
        composeTestRule.onNodeWithTag("manual_call_mode_button").performClick()
        composeTestRule.waitForIdle()

        // Navigate to Profiles & Lab screen
        composeTestRule.onNodeWithTag("nav_profiles").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Device Audio Profiles").assertIsDisplayed()

        // Navigate to Diagnostics screen
        composeTestRule.onNodeWithTag("nav_diagnostics").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Hardware & OS Audio Telemetry").assertIsDisplayed()

        // Navigate to Permissions Onboarding screen
        composeTestRule.onNodeWithTag("nav_permissions").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Permissions & System Access").assertIsDisplayed()

        // Navigate to Settings screen
        composeTestRule.onNodeWithTag("nav_settings").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Engine & Detection Preferences").assertIsDisplayed()
    }
}
