# CallBoost — Engineering Project Notes & Milestone Log

## 1. Milestone Completion Status

| Milestone | Title | Status | Key Components Delivered |
| :--- | :--- | :--- | :--- |
| **Milestone 1** | Project Foundation | Completed | MVVM architecture, Material 3 dark technical design tokens (`#0B0D12` / `#141923` / `#5B9CFF`), custom fonts (`Space Grotesk`, `Plus Jakarta Sans`, `JetBrains Mono`), Jetpack DataStore preferences, adaptive NavigationBar / NavigationRail, Permission Onboarding. |
| **Milestone 2** | SIM Call Detection | Completed | `SimCallDetector.kt` using `TelephonyCallback.CallStateListener` (API 31+) and `PhoneStateListener` fallback (API 29–30). |
| **Milestone 3** | VoIP Detection | Completed | `NotificationMonitor.kt` (`NotificationListenerService`) and `VoipCallDetector.kt` supporting WhatsApp, WhatsApp Business, Telegram, Telegram X, Discord, Signal, and Messenger with event deduplication and Manual Call-Mode Override. |
| **Milestone 4** | Audio Device Management | Completed | `AudioDeviceManager.kt` using `AudioManager.getDevices()`, `AudioDeviceCallback`, and `OnCommunicationDeviceChangedListener` (API 31+) separating physical connection from active communication route. |
| **Milestone 5** | Volume Controller | Completed | `VolumeController.kt` reading/controlling `AudioManager.STREAM_VOICE_CALL`, pre-call volume snapshot capture, deterministic post-call restoration, and `STREAM_MUSIC` media isolation verification. |
| **Milestone 6** | DSP Experimentation | Completed | `DspProcessor.kt` with `LoudnessEnhancer`, `DynamicsProcessing` (5-band speech presence EQ + `-0.6 dBFS` brickwall limiter), Global Session 0 HAL probe, and internal Synthetic Voice Frequency Test Player. |
| **Milestone 7** | Automatic Session Management | Completed | `CallSessionManager.kt` implementing the `IDLE -> RINGING -> DETECTED -> ACTIVE -> ROUTING -> ENHANCING -> MONITORING -> RESTORING -> IDLE` state machine with mid-call route switching. |
| **Milestone 8** | Background Reliability | Completed | `CallBoostService.kt` + system-bound `NotificationMonitor` with graceful handling of Android 12–15 foreground service restrictions. |
| **Milestone 9** | UI Completion | Completed | Complete 5-screen Compose UI (`DashboardScreen`, `ProfilesScreen`, `DiagnosticsScreen`, `OnboardingScreen`, `SettingsScreen`) with spring animations and honest verification badges. |
| **Milestone 10** | Testing & Release | Completed | Automated JUnit + Robolectric test suite (`ExampleUnitTest.kt`, `ExampleRobolectricTest.kt`) and compiled APK verification. |

---

## 2. Known Android Audio Architecture Limitations (Non-Root)

1. **Cellular Baseband Audio Isolation**:
   - On standard Android devices (including Redmi Note 11 / Qualcomm Snapdragon 680 audio HAL), cellular voice call audio (`MODE_IN_CALL`) is routed directly between the cellular modem DSP and the audio codec hardware path.
   - Standard user-space `AudioEffect` instances (`LoudnessEnhancer`, `DynamicsProcessing`) cannot intercept hardware cellular voice streams without root or privileged system audio HAL modifications.
   - **CallBoost Mitigation**: CallBoost guarantees maximum permitted `STREAM_VOICE_CALL` hardware volume during calls and clearly marks any experimental Session 0 DSP attachment as **Unverified on Call Output**.

2. **Third-Party VoIP Audio Session Ownership**:
   - VoIP apps (WhatsApp, Telegram, Discord, Signal, Messenger) open their own private `AudioTrack` or Oboe/AAudio voice communication sessions (`MODE_IN_COMMUNICATION`) and do not broadcast their internal `audioSessionId` to third-party apps.
   - Attaching `LoudnessEnhancer(0)` to global session `0` is deprecated on modern Android and either throws an `UnsupportedOperationException` / `RuntimeException` or applies only to legacy `STREAM_MUSIC` output mixes depending on OEM firmware.
   - **CallBoost Mitigation**: `DspProcessor.runGlobalSession0CompatibilityProbe()` tests Session 0 safely on the target device, captures any HAL exception, and logs the exact result in Diagnostics.

3. **Wired IEM Asymmetric Channel & Mono Distortion Issue**:
   - When a wired IEM has an intermittent or high-impedance fault in one channel or ground return wire, enabling system-wide Mono Audio can cause phase cancellation or overloading if low-frequency sub-bass energy (`<200 Hz`) drives the transducer past linear excursion.
   - **CallBoost Mitigation**: In CallBoost's experimental `DynamicsProcessing` profile for **Wired IEM**, Band 0 (`<200 Hz`) applies a `-2.5 dB` high-pass rumble cut while boosting vocal presence (`600 Hz – 3.4 kHz` by `+3.5 dB` to `+5.0 dB`) under a `-0.6 dBFS` brickwall limiter.

4. **Notification-Based VoIP Detection Nuances**:
   - Notification structures vary across app versions and OEM skins. If a user disables notifications for WhatsApp or Telegram inside system settings, `NotificationListenerService` will not receive call events.
   - **CallBoost Mitigation**: CallBoost provides a one-tap **Manual Call Mode** button on the Dashboard so users can force active call enhancement at any time.
