# CallBoost — Android Call Audio Enhancement & DSP Diagnostics Engine

**Version:** `0.1.0`  
**Platform:** Android 10+ (API 29 – 36) • Kotlin • Jetpack Compose (Material Design 3)  
**Primary Reference Device:** Redmi Note 11 (Android 13 / MIUI / HyperOS)  
**Root Requirement:** None (Non-Root User-Space Audio Engineering Architecture)

---

## 1. Overview

**CallBoost** is an Android audio-engineering utility designed to investigate, diagnose, and optimize incoming voice-call loudness and clarity across **wired IEMs / earphones**, **Bluetooth headsets**, and **phone speakers**—without modifying or distorting ordinary media playback (`STREAM_MUSIC`).

The project specifically addresses real-world wired IEM voice-call loudness disparities where incoming voice calls (`STREAM_VOICE_CALL`) remain quiet even when media playback (`STREAM_MUSIC`) is loud and usable.

---

## 2. Core Features

1. **Cellular SIM Call Detection (`SimCallDetector`)**
   - Monitors `CALL_STATE_RINGING`, `CALL_STATE_OFFHOOK`, and `CALL_STATE_IDLE` via `TelephonyCallback.CallStateListener` (API 31+) with `PhoneStateListener` fallback (API 29–30).
2. **Privacy-Preserving VoIP Call Detection (`NotificationMonitor` + `VoipCallDetector`)**
   - Monitors ongoing call notifications (`CATEGORY_CALL`, `FLAG_ONGOING_EVENT`, `FLAG_FOREGROUND_SERVICE`, and call action metadata) for:
     - **WhatsApp** (`com.whatsapp`)
     - **WhatsApp Business** (`com.whatsapp.w4b`)
     - **Telegram** (`org.telegram.messenger`)
     - **Telegram X** (`org.thunderdog.challegram`)
     - **Discord** (`com.discord`)
     - **Signal** (`org.thoughtcrime.securesms`)
     - **Messenger** (`com.facebook.orca`)
   - Deduplicates repeated elapsed-timer updates and includes a **Manual Call-Mode Override** fallback on the Dashboard.
3. **Audio Device Routing Manager (`AudioDeviceManager`)**
   - Distinguishes physical device connection (`AudioManager.getDevices(GET_DEVICES_OUTPUTS)`) from the active communication route (`getCommunicationDevice()` on API 31+ and SCO/Speaker/Wired routing heuristics on API 29–30).
   - Automatically switches between **Wired IEM**, **Phone Speaker**, and **Bluetooth** profiles even if headphones are plugged/unplugged mid-call.
4. **Permitted Volume Controller (`VolumeController`)**
   - Reads and controls `AudioManager.STREAM_VOICE_CALL` within Android's permitted step bounds.
   - Captures a single pre-call volume snapshot at session start and deterministically restores it on call end.
   - Verifies that `AudioManager.STREAM_MUSIC` remains completely untouched.
5. **Experimental DSP Engine & Voice Test Bench (`DspProcessor`)**
   - Supports **Standard Mode**, **Experimental DSP Mode** (`LoudnessEnhancer` `0..1200 mB` + `DynamicsProcessing` 5-band speech presence EQ `1.0–3.4 kHz` + `-0.6 dBFS` brickwall limiter), and **Disabled Mode**.
   - Includes a built-in **Synthetic Voice Frequency Test Player** (`300 Hz – 3.4 kHz` speech formant generator) for safe A/B testing on wired IEMs, plus a **Global Session 0 Compatibility Probe**.

---

## 3. Installation & Configuration

### Step 1: Build & Install
- Open the project in Android Studio or build via Gradle:
  ```bash
  gradle :app:assembleDebug
  ```
- Install the generated APK on an Android 10+ (API 29+) device.

### Step 2: Grant Required Permissions (Permissions Screen)
Open the **Permissions** tab in CallBoost:
1. **Phone-State Permission (`READ_PHONE_STATE`)**: Tap *Grant Phone-State Permission* to allow SIM call state detection.
2. **Notification Listener Access**: Tap *Open Notification Listener Settings* and enable **CallBoost** in Android's *Notification Access* list to allow VoIP call detection.
3. **Status Notification Permission (`POST_NOTIFICATIONS`)**: Required on Android 13+ to show the active session monitor status notification.
4. **MIUI / HyperOS Battery Saver Note (Redmi Note 11)**: In Android *App Info -> Battery Saver*, set CallBoost to **No Restrictions** so the OS does not suspend background call monitoring.

---

## 4. Testing Guide

1. **Verify Permitted Call Volume & Media Isolation**:
   - On the **Dashboard**, note your current `STREAM_MUSIC` value.
   - Tap **Manual Call Mode** (or use the **Session State Machine Self-Test Harness** in the **Diagnostics** screen: `1. Ringing` -> `2. Off-Hook` -> `3. End/Restore`).
   - Verify that `STREAM_VOICE_CALL` rises to maximum permitted steps during the active session and restores to your exact pre-call index when ended, while `STREAM_MUSIC` remains unchanged.
2. **Test Wired IEM Voice EQ & LoudnessEnhancer**:
   - Connect your wired IEMs and open **Profiles & Lab**.
   - Select **Wired IEM**, set mode to **Experimental DSP Mode**, adjust target gain (e.g., `+600 mB` / `+6.0 dB`), enable **Voice Intelligibility Presence EQ** and **Brickwall Anti-Clipping Limiter**, and tap **Play Voice Test Tone**.
   - Tap **Probe Session 0** to inspect whether your device's audio HAL allows or blocks global output mix attachment.
3. **Run Automated Unit & Robolectric Tests**:
   ```bash
   gradle :app:testDebugUnitTest
   ```
