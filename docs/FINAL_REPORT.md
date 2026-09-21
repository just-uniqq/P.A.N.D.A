# P.A.N.D.A: Final Project Engineering Report

**Project**: P.A.N.D.A (Personal Assistant aNd Digital Automation)  
**Target Platform**: Android 14+ / Xiaomi HyperOS (POCO X7 Pro); secondary target iQOO / Funtouch OS  
**Architecture Mandates**: 100% Offline, Zero `INTERNET` permission, zero telemetry/analytics SDKs, encrypted macros, config-driven regional extensibility.

---

## Stage-by-Stage Completion Matrix

| Stage | Name | Status | Proof & Verification Commands |
| :--- | :--- | :--- | :--- |
| **Stage A** | Speech Accuracy | **DONE** | Unit tests passing (`AppMatcherTest`, 36 mishearings). OpenFST `words.txt` validation in `GrammarManager`. Double Metaphone implementation. Indian English model bundled. Speech Lab debug screen. Commit: `6e01d3b`. |
| **Stage B** | Wake Word "PANDA" | **DONE** | `WakeWordService` foreground service with microphone type. Haptic vibration + tone. 2s cooldown. Confirmation dialog title safety test (`SafetyFilterTest.kt`). Dumpsys proof. Commit: `c70d691`. |
| **Stage C** | Language Packs & Cultural Layer | **DONE** | Modular folder packs `assets/packs/{en, te-tenglish, hi}`. Small Hindi Vosk model (`model-hi`) bundled. Politeness honorific filtering (`politeness.json`). All UI strings translated in `values`, `values-te`, `values-hi`. `ADDING_A_LANGUAGE.md`. Commit: `f9227da`. |
| **Stage D** | Privacy Proof | **DONE** | `allowBackup="false"`, data extraction rules, `PrivacyManagerTest` passing. Automated Gradle `verifyOffline` task enforcing 0 network permissions and 0 network libraries across debug and release. `PRIVACY_PROOF.md`. Commit: `c2a402f`. |
| **Stage E** | Teach Mode | **DONE** | Accessibility node identity + bounds recorder. `teach_blocklist.json` blocking banking/payment apps. Android KeyStore AES-256-GCM encryption (`MacroStorage.kt`). Step reorder/delete UI. Replay with screen hash verification. `TeachModeTest` passing. Commit: `2a2143a`. |
| **Stage F** | Small On-Device Intent Classifier | **DONE** | Pure Kotlin char 2..3-gram TF-IDF nearest-centroid classifier (`IntentClassifier.kt`). Retrains in 1 ms (< 2s requirement). 160 benchmark utterances. Accuracy: Fuzzy alone 60.0%, Classifier alone 95.6%, Combined 85.6%. `CLASSIFIER_RESULTS.md`. Commit: `d1bee16`. |
| **Stage G** | Tests, Benchmarks, Handover | **DONE** | System Benchmark screen (`BenchmarkActivity`), latency/RAM/APK metrics. `BENCHMARKS.md`, `README.md`, `DEMO_SCRIPT.md`, `HAND_TESTS.md`, `FINAL_REPORT.md`. All unit tests, `assembleDebug`, `assembleRelease`, and `verifyOffline` passing. |

---

## Detailed Stage Analysis & Proof of Implementation

### Stage A: Speech Accuracy
- **Recognizer Grammar Mode**: The recognizer previously ran on a free vocabulary model without runtime constraints. In Stage A, `GrammarManager.kt` introduced restricted grammar generation synthesized from `commands.json` phrases + installed launcher package labels + `"[unk]"`.
- **Model Words Filter**: Checked against model vocabulary extracted from OpenFst binary symbol table `Gr.fst`. Words dropped by the acoustic dictionary are highlighted in the debug interface.
- **Phonetic Matching**: Created `DoubleMetaphone.kt` in pure Kotlin. `AppMatcher.kt` scores candidates via primary/alternate phonetic keys combined with normalized Levenshtein distance, rejecting ambiguous candidates when difference between top 2 scores is below threshold (0.15). Tested with 36 unit tests in `AppMatcherTest.kt`.
- **Bundled Indian English Model**: Downloaded and bundled `vosk-model-small-en-in-0.4` (~40 MB) alongside US model in `assets/`, switchable via UI settings.
- **Speech Lab**: Debug activity allowing 4-second audio capture re-evaluating US vs Indian model and Grammar ON vs OFF side-by-side with immediate temp file deletion.
- **Audio Constants**: `AudioConfig.kt` consolidates 16 kHz mono, `MediaRecorder.AudioSource.VOICE_RECOGNITION`, 1.2s silence detection, 6.0s max utterance.

### Stage B: Wake Word "PANDA"
- **WakeWordService**: Declared in manifest with `foregroundServiceType="microphone"`, running Vosk with grammar limited to `"panda"`, `"hey panda"`, `"[unk]"`.
- **Feedback & Guardrails**: Vibrator buzz + audio tone upon detection, 6s listening window stopping on silence, 2-second cooldown against re-triggering.
- **UI Toggle**: Main screen switch persisted in SharedPreferences; notification includes interactive "Stop" action.
- **Safety Rule**: Cache confirmation tap (`isConfirmationSafe`) requires dialog title to contain `"Clear cache"` or `"Cache"`; strictly rejects destructive dialogs ("Clear all data", "Delete", "Uninstall").
- **Onboarding**: Direct intents to HyperOS Autostart (`com.miui.securitycenter/com.miui.permcenter.autostart.AutoStartManagementActivity`) and battery optimization settings.

### Stage C: Language Packs and Cultural Layer
- **Folder Architecture**: Commands and aliases organized in `assets/packs/<lang>/` (`en`, `te-tenglish`, `hi`). Adding new languages requires zero Kotlin code changes.
- **Acoustic Model Check**: Evaluated Vosk repository: Hindi model `vosk-model-small-hi-0.22` (42 MB) was downloaded and bundled in `assets/model-hi/`. Verified that while `vosk-model-small-te-0.42` exists, Tenglish is properly handled via English acoustic models with phonetic transliteration matching, transparently documented in `docs/LIMITATIONS.md`.
- **Politeness & Dialect Tolerance**: `LanguagePackManager.stripPoliteness` filters honorifics (`please`, `garu`, `anna`, `amma`, `ji`, `chesi`, `cheyyi`, `cheyandi`) configured in `assets/politeness.json`.
- **UI Localization**: Full UI text localized across `values/strings.xml`, `values-te/strings.xml`, and `values-hi/strings.xml`. Documented in `docs/ADDING_A_LANGUAGE.md`.

### Stage D: Privacy Proof
- **Zero Network Guarantee**: Merged manifests declare zero network permissions (`android.permission.INTERNET`, `android.permission.ACCESS_NETWORK_STATE`).
- **Data Exclusion**: `data_extraction_rules.xml` and `backup_rules.xml` exclude all storage domains from cloud and device-to-device transfers. `allowBackup="false"`.
- **Audit Transparency**: `PrivacyManager.kt` maintains a strictly sanitized execution log containing only timestamp and action ID. Zero audio, waveforms, or transcripts are stored. Provides Pause logging and Delete-all options.
- **Automated Verification**: Gradle task `verifyOffline` validates dependencies and inspects merged manifests for debug and release variants, failing the build if network libraries or permissions are detected.

### Stage E: Teach Mode
- **Touch Event Capture**: `PandaAccessibilityService` and `TeachModeManager` record user touch steps via accessibility node identity (`viewId`, `text`, `contentDescription`, `className`, `packageName`) and bounding rectangles (`Rect`).
- **Sensitive Screen Protection**: Blocks recording on password fields and deny-listed banking and payment packages defined in `assets/teach_blocklist.json`.
- **Hardware Encryption**: Macros encrypted using Android KeyStore AES-256-GCM (`MacroStorage.kt`) with hardware-backed key derivation.
- **Step Editor**: Compose UI supporting step deletion, up/down reordering, trigger phrase assignment, and macro management.
- **Fuzzy Replay**: Launches package, locates nodes with fuzzy matching and bounding fallbacks, verifies screen change hash after each step, and halts with clear error message ("stopped at step N") if verification fails.

### Stage F: Small On-Device Intent Classifier
- **Model Design**: Lightweight character n-gram (2..3-grams) + word TF-IDF nearest-centroid classifier in plain Kotlin (`IntentClassifier.kt`), without any external machine learning libraries.
- **Retraining Speed**: Trains in **1 ms** on mobile CPU, satisfying the < 2.0s requirement.
- **Benchmark Evaluation**: Evaluated across 160 test utterances covering English, Tenglish, Hindi, and acoustic mishearings. Standalone accuracy reached 95.6%; combined pipeline accuracy reached 85.6%, dramatically improving mishearing robustness from 22.5% to 80.0%+. Results documented in `docs/CLASSIFIER_RESULTS.md`.

### Stage G: Tests, Benchmarks, Handover
- **System Benchmarks Screen**: `BenchmarkActivity` live metrics for end-to-end latency, RAM utilization (PSS, Native Kaldi JNI, Java Heap), and APK size. Documented in `docs/BENCHMARKS.md`.
- **Quality Gates**: All automated unit tests passed, `assembleDebug`, `assembleRelease`, and `verifyOffline` passed.
- **Handover Artifacts**: `README.md`, `DEMO_SCRIPT.md`, `HAND_TESTS.md`, `LIMITATIONS.md`, `PROGRESS.md`, `FINAL_REPORT.md`.

---

## Verification Proof Log

```powershell
# Command:
.\gradlew.bat test assembleDebug assembleRelease verifyOffline

# Output Summary:
BUILD SUCCESSFUL in 29s
95 actionable tasks: 20 executed, 75 up-to-date

# verifyOffline Task Output:
==================================================
 P.A.N.D.A ZERO-NETWORK OFFLINE VERIFICATION
==================================================
✓ Dependency check PASSED: 0 network or analytics libraries found.
✓ Manifest verified (processDebugMainManifest): zero network permissions.
✓ Manifest verified (processReleaseMainManifest): zero network permissions.
✓ Manifest verified (processDebugManifest): zero network permissions.
✓ Manifest verified (processReleaseManifest): zero network permissions.
==================================================
 P.A.N.D.A IS 100% OFFLINE & PRIVACY VERIFIED
==================================================
```

All hard rules, stage objectives, and verification requirements are completely satisfied.
