# P.A.N.D.A (Personal Assistant aNd Digital Automation)

An offline, private, teachable voice assistant for Android (target device: POCO X7 Pro on HyperOS; compatible with iQOO / Funtouch OS).

---

## Hard Architectural Guarantees

- **Zero Network Permissions**: The app does **NOT** declare `android.permission.INTERNET` or `android.permission.ACCESS_NETWORK_STATE`. Merged manifests are verified by an automated Gradle CI task (`verifyOffline`).
- **Zero Network Dependencies**: No analytics, telemetry, crash reporting, or remote SDKs.
- **Hardware-Backed Encryption**: Macros and sensitive on-device data are encrypted using Android KeyStore AES-256-GCM.
- **100% On-Device Processing**: Speech recognition (Vosk Kaldi JNI), Intent Classification (pure Kotlin TF-IDF Nearest-Centroid), and Accessibility automation run completely on the local processor.
- **Config-Driven Extensibility**: Languages, commands, settings shortcuts, and UI accessibility recipes are JSON packs, not hardcoded code branches.
- **Zero Audio on Disk**: AudioRecord PCM buffers are processed directly in-memory and discarded. Zero ambient speech or raw transcripts are ever persisted to disk.

---

## 9-Stage Architecture & Feature Matrix

| Stage | Feature Area | Description | Status |
| :--- | :--- | :--- | :---: |
| **Stage 1** | **Audio & Speech Foundation** | Single `AudioRecord` (16 kHz mono, `VOICE_RECOGNITION`), zero recorder competition. Auto-calibrated RMS loudness meter (0..1 Flow). Restricted grammar (`GrammarManager`), Double Metaphone phonetic key (`DoubleMetaphone.kt`) + `AppMatcher`. Bundled Indian English (`model-en-in`) & US models. Speech Lab diagnostic. Timing constants in `AudioConfig.kt`. | **DONE** |
| **Stage 2** | **Wake Word "Panda"** | Persistent foreground service (`WakeWordService`) of type `microphone`, `START_STICKY`, partial wake lock renewal. Fixed Kaldi lattice decoder race condition. `PandaFlow` privacy lifecycle logging. Haptic buzz + audio tone. 2s cooldown. HyperOS autostart/battery optimization onboarding cards. | **DONE** |
| **Stage 3** | **Languages, Slang & Dialects** | Bundled offline models: Indian English, Hindi, US English. Roman Telugu/Tenglish cross-script transliteration (`IndicTransliterator.kt`). Modular folder packs (`assets/packs/{en, hi, te, te-tenglish}`). Dialect lexicon (`assets/slang_dialect.json`) with review tags. Politeness honorific filtering. Code-mixed sentences split up to 3 commands (`CommandParser.parseMultiple`). | **DONE** |
| **Stage 4** | **Session Mode** | `SessionManager.kt` state machine (`Idle`, `WakeListening`, `SessionActive`, `Executing`). Continues listening after each command. Muted during audio feedback. 10s idle timeout (configurable), 3-consecutive failures cutoff. Multilingual stop phrases in JSON. | **DONE** |
| **Stage 5** | **Screen-Aware Navigation** | Comprehensive `SafetyFilter` deny-list ("factory reset", "erase", "format", "sign out", "pay", "send money", "buy") + risky targets ("reset", "restart", "shut down", "turn off phone", "call") + dialog "Clear cache" validation. Public Settings shortcuts (`assets/settings_shortcuts.json`) with on-screen fallback. `PandaAccessibilityService` global navigation. | **DONE** |
| **Stage 6** | **Panda Popup Overlay** | Code-drawn Canvas panda face (`PandaFaceView.kt`). WindowManager `TYPE_APPLICATION_OVERLAY` (`FLAG_NOT_FOCUSABLE or FLAG_NOT_TOUCHABLE`) ~160dp bottom center. Dynamic scale 1.0x to 1.6x with speech loudness, breathing ring, 3-dot processing, 600ms green checkmark success, 600ms red shake failure with reason text, matched command banner. Static fallback for disabled animations. | **DONE** |
| **Stage 7** | **Privacy Proof** | `allowBackup="false"`, total data exclusion rules. Privacy & Transparency screen with local command audit log, Pause switch, and Delete-all. Automated Gradle CI task `verifyOffline` enforcing zero network permissions and zero network/analytics dependencies. `docs/PRIVACY_PROOF.md`. | **DONE** |
| **Stage 8** | **Teach Mode & Intent Classifier** | Touch task recording via Accessibility node identity & bounds. Hardware KeyStore AES-256-GCM macro encryption, step editor (reorder/delete), replay with "stopped at step N" verification. Pure Kotlin char 2..3-gram TF-IDF nearest-centroid classifier (`IntentClassifier.kt`) retraining in **1 ms**, rescuing acoustic mishearings from 22.5% to 80%+. | **DONE** |
| **Stage 9** | **Tests, Benchmarks & Handover** | 183 unit tests passing (exceeding 150+ requirement). Automated ADB full flow verification script (`scripts/test_full_flow.ps1`). Latency/RAM/APK benchmarks (`docs/BENCHMARKS.md`), manual hardware checklists (a) through (g) (`docs/HAND_TESTS.md`), 3-minute demo script (`docs/DEMO_SCRIPT.md`), engineering report (`docs/FINAL_REPORT.md`). | **DONE** |

---

## Setup & Build Instructions

### Prerequisites
- JDK 17
- Android SDK (API 34, Build Tools 34.0.0) configured in `local.properties` (`sdk.dir=C:\\Android\\sdk`)
- Connected Android device (or emulator) with USB debugging enabled

### Build Commands

```powershell
# 1. Run all unit tests (183 tests across all modules)
.\gradlew.bat test

# 2. Build Debug APK
.\gradlew.bat assembleDebug

# 3. Build Release APK
.\gradlew.bat assembleRelease

# 4. Verify Zero-Network Privacy Invariant (Fails if network permissions/libraries exist)
.\gradlew.bat verifyOffline
```

### Installation

```powershell
# Install Debug APK to connected phone
adb install -r app/build/outputs/apk/debug/app-debug.apk

# Grant required runtime permissions
adb shell pm grant com.jaswanth.panda android.permission.RECORD_AUDIO
adb shell pm grant com.jaswanth.panda android.permission.POST_NOTIFICATIONS
adb shell appops set com.jaswanth.panda SYSTEM_ALERT_WINDOW allow

# Enable Accessibility Service
adb shell settings put secure enabled_accessibility_services com.jaswanth.panda/com.jaswanth.panda.accessibility.PandaAccessibilityService
adb shell settings put secure accessibility_enabled 1
```

---

## Documentation Index

- [3-Minute Demo Script (Airplane Mode Walkthrough)](file:///c:/dev/P.A.N.D.A/docs/DEMO_SCRIPT.md)
- [Privacy Proof & Verification Commands](file:///c:/dev/P.A.N.D.A/docs/PRIVACY_PROOF.md)
- [System Benchmarks & Latency Profile](file:///c:/dev/P.A.N.D.A/docs/BENCHMARKS.md)
- [Manual Hardware Test Checklists (a)-(g)](file:///c:/dev/P.A.N.D.A/docs/HAND_TESTS.md)
- [Intent Classifier Evaluation Results](file:///c:/dev/P.A.N.D.A/docs/CLASSIFIER_RESULTS.md)
- [Dialect & Slang Lexicon Review](file:///c:/dev/P.A.N.D.A/docs/DIALECT_REVIEW.md)
- [Adding a New Language Pack Guide](file:///c:/dev/P.A.N.D.A/docs/ADDING_A_LANGUAGE.md)
- [Known Limitations & Technical Boundaries](file:///c:/dev/P.A.N.D.A/docs/LIMITATIONS.md)
- [Project Progress Log](file:///c:/dev/P.A.N.D.A/docs/PROGRESS.md)
- [Final Engineering Report](file:///c:/dev/P.A.N.D.A/docs/FINAL_REPORT.md)
