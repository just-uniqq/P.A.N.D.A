# P.A.N.D.A (Personal Assistant aNd Digital Automation)

An offline, private, teachable voice assistant for Android (target device: POCO X7 Pro on HyperOS; compatible with iQOO / Funtouch OS).

---

## Hard Architectural Guarantees

- **Zero Network Permissions**: The app does **NOT** declare `android.permission.INTERNET` or `android.permission.ACCESS_NETWORK_STATE`. Merged manifests are verified by an automated Gradle CI task (`verifyOffline`).
- **Zero Network Dependencies**: No analytics, telemetry, crash reporting, or remote SDKs.
- **Hardware-Backed Encryption**: Macros and sensitive on-device data are encrypted using Android KeyStore AES-256-GCM.
- **100% On-Device Processing**: Speech recognition (Vosk Kaldi JNI), Intent Classification (pure Kotlin TF-IDF Nearest-Centroid), and Accessibility automation run completely on the local processor.
- **Config-Driven Extensibility**: Languages, commands, and UI accessibility recipes are JSON packs, not hardcoded code branches.

---

## Feature Matrix

| Feature | Description | Status |
| :--- | :--- | :--- |
| **Speech Accuracy (Stage A)** | Restricted grammar (`GrammarManager`), Double Metaphone phonetic matching (`AppMatcher`), US (`model-en-us`) and Indian (`model-en-in`) English models, Speech Lab diagnostic comparison. | **DONE** |
| **Wake Word "PANDA" (Stage B)** | Low-power foreground service listening for `"panda"` and `"hey panda"` with restricted grammar, haptic vibration + audio tone, 2s cooldown, HyperOS autostart/battery guides. | **DONE** |
| **Language Packs (Stage C)** | Modular folder packs (`assets/packs/<lang>/`) for English (`en`), Tenglish (`te-tenglish`), and Hindi (`hi`). Politeness & dialect filtering (`politeness.json`), full multilingual UI. | **DONE** |
| **Privacy Proof (Stage D)** | `allowBackup="false"`, data extraction rules excluding all storage, permission transparency audit, sanitized execution log (zero audio/transcripts), automated `verifyOffline` build task. | **DONE** |
| **Teach Mode (Stage E)** | Record UI tasks via `AccessibilityService` node identity & bounds. Hardware KeyStore AES-GCM macro encryption, step editor (reorder/delete), fuzzy replay with safety abort. | **DONE** |
| **On-Device Intent Classifier (Stage F)** | Zero-dependency character n-gram TF-IDF nearest-centroid classifier in plain Kotlin. Retrains in **1 ms**, resolves phonetic mishearings, evaluated on 160 test utterances. | **DONE** |
| **Diagnostics & Benchmarks (Stage G)** | Live latency, RAM (PSS/Heap), and APK size monitor (`BenchmarkActivity`). Automated regression suite, verification script, demo guides. | **DONE** |

---

## Setup & Build Instructions

### Prerequisites
- JDK 17
- Android SDK (API 34, Build Tools 34.0.0) configured in `local.properties` (`sdk.dir=C:\\Android\\sdk`)
- Connected Android device (or emulator) with USB debugging enabled

### Build Commands

```powershell
# 1. Run all unit tests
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

# Open Accessibility Settings to enable PandaAccessibilityService
adb shell am start -a android.settings.ACCESSIBILITY_SETTINGS
```

---

## Documentation Index

- [Demo Script (3-Minute Airplane Mode Walkthrough)](file:///c:/dev/P.A.N.D.A/docs/DEMO_SCRIPT.md)
- [Privacy Proof & Verification Commands](file:///c:/dev/P.A.N.D.A/docs/PRIVACY_PROOF.md)
- [System Benchmarks & Latency Profile](file:///c:/dev/P.A.N.D.A/docs/BENCHMARKS.md)
- [Intent Classifier Evaluation Results](file:///c:/dev/P.A.N.D.A/docs/CLASSIFIER_RESULTS.md)
- [Adding a New Language Pack Guide](file:///c:/dev/P.A.N.D.A/docs/ADDING_A_LANGUAGE.md)
- [Manual Hardware Test Checklist](file:///c:/dev/P.A.N.D.A/docs/HAND_TESTS.md)
- [Known Limitations](file:///c:/dev/P.A.N.D.A/docs/LIMITATIONS.md)
- [Final Project Report](file:///c:/dev/P.A.N.D.A/docs/FINAL_REPORT.md)
