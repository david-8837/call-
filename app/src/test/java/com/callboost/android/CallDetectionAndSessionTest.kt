package com.callboost.android

import android.app.Notification
import android.media.AudioDeviceInfo
import com.callboost.android.core.logging.DiagnosticLogger
import com.callboost.android.data.models.CallSource
import com.callboost.android.data.models.DeviceCategory
import com.callboost.android.data.models.EnhancementMode
import com.callboost.android.detection.VoipCallDetector
import com.callboost.android.detection.VoipDetectionConfidence
import com.callboost.android.device.DeviceProfileDefaults
import com.callboost.android.session.CallSession
import com.callboost.android.session.CallSessionLifecycleState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CallDetectionAndSessionTest {

    @Test
    fun `CallSource maps all 7 supported VoIP packages accurately`() {
        assertEquals(CallSource.VOIP_WHATSAPP, CallSource.fromPackage("com.whatsapp"))
        assertEquals(CallSource.VOIP_WHATSAPP_BUSINESS, CallSource.fromPackage("com.whatsapp.w4b"))
        assertEquals(CallSource.VOIP_TELEGRAM, CallSource.fromPackage("org.telegram.messenger"))
        assertEquals(CallSource.VOIP_TELEGRAM_X, CallSource.fromPackage("org.thunderdog.challegram"))
        assertEquals(CallSource.VOIP_DISCORD, CallSource.fromPackage("com.discord"))
        assertEquals(CallSource.VOIP_SIGNAL, CallSource.fromPackage("org.thoughtcrime.securesms"))
        assertEquals(CallSource.VOIP_MESSENGER, CallSource.fromPackage("com.facebook.orca"))
        assertNull(CallSource.fromPackage("com.spotify.music"))
    }

    @Test
    fun `DeviceProfileDefaults provides distinct configurations for Wired IEM, Speaker, and Bluetooth`() {
        val all = DeviceProfileDefaults.allDefaults()
        assertEquals(3, all.size)

        val wired = all[DeviceCategory.WIRED_IEM]
        assertNotNull(wired)
        assertEquals(600, wired!!.experimentalGainMb)
        assertTrue(wired.voicePresenceEqEnabled)
        assertTrue(wired.limiterEnabled)
        assertEquals(EnhancementMode.STANDARD, wired.enhancementMode)

        val bt = all[DeviceCategory.BLUETOOTH]
        assertNotNull(bt)
        assertEquals(300, bt!!.experimentalGainMb)
    }

    @Test
    fun `CallSession idle factory and lifecycle states behave deterministically`() {
        val idleSession = CallSession.idle(
            activeDevice = DeviceCategory.WIRED_IEM,
            activeDeviceName = "3.5mm Wired IEM",
            currentVolume = 4,
            maxVolume = 7
        )
        assertEquals(CallSessionLifecycleState.IDLE, idleSession.callState)
        assertFalse(idleSession.callState.isCallInProgress)
        assertTrue(CallSessionLifecycleState.MONITORING.isCallInProgress)
        assertTrue(CallSessionLifecycleState.ENHANCING.isCallInProgress)
        assertFalse(CallSessionLifecycleState.RESTORING.isCallInProgress)
    }

    @Test
    fun `DiagnosticLogger ring buffer stores privacy-safe events in reverse chronological order`() {
        DiagnosticLogger.clear()
        DiagnosticLogger.log("TEST_SUBSYSTEM", "First diagnostic event")
        DiagnosticLogger.log("TEST_SUBSYSTEM", "Second diagnostic warning", isWarningOrError = true)

        val events = DiagnosticLogger.events.value
        assertTrue(events.size >= 2)
        assertEquals("Second diagnostic warning", events[0].message)
        assertTrue(events[0].isWarningOrError)
        assertEquals("First diagnostic event", events[1].message)
    }

    @Test
    fun `VoipCallDetector recognizes ongoing CATEGORY_CALL notification and ignores non-ongoing messages`() {
        val callNotification = Notification().apply {
            category = Notification.CATEGORY_CALL
            flags = Notification.FLAG_ONGOING_EVENT
        }
        val detected = VoipCallDetector.evaluateNotificationMetadata(
            notificationKey = "whatsapp_call_1",
            source = CallSource.VOIP_WHATSAPP,
            notification = callNotification
        )
        assertNotNull(detected)
        assertEquals(CallSource.VOIP_WHATSAPP, detected!!.source)
        assertTrue(detected.isActive)
        assertEquals(VoipDetectionConfidence.HIGH_CATEGORY_CALL, detected.confidence)

        val chatNotification = Notification().apply {
            category = Notification.CATEGORY_MESSAGE
            flags = 0
        }
        val ignored = VoipCallDetector.evaluateNotificationMetadata(
            notificationKey = "whatsapp_msg_1",
            source = CallSource.VOIP_WHATSAPP,
            notification = chatNotification
        )
        assertNull(ignored)
    }
}
