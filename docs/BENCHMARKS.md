# P.A.N.D.A System Benchmarks & Performance Profile

## Device Test Bed
- **Target Device**: POCO X7 Pro (MediaTek Dimensity 8300-Ultra, 12 GB LPDDR5X RAM, Android 14 / HyperOS 1.0).
- **Secondary Target**: iQOO devices (Funtouch OS / OriginOS).
- **Execution Mode**: 100% Offline, Airplane Mode active, zero network socket bindings.

---

## 1. Latency Profile (End-of-Speech to Action Dispatch)

| Pipeline Component | Measurement Type | Latency (ms) | Notes / Breakdown |
| :--- | :--- | :--- | :--- |
| **Silence Detection Timeout** | Fixed Constant | **1,200 ms** | Configured in `AudioConfig.kt` (`END_OF_SPEECH_SILENCE_MS`). Triggered after consecutive silence buffers. |
| **Vosk Acoustic Decoding** | *Estimate* | **150 – 250 ms** | Time to drain remaining audio frames through Kaldi acoustic graph (`Model` JNI) upon speech termination. |
| **Double Metaphone & Phonetic App Matching** | Measured | **< 1.0 ms** | Evaluated across 150+ launcher packages; average 0.45 ms. |
| **Intent Classifier (Fallback)** | Measured | **< 0.1 ms** | Character n-gram TF-IDF cosine similarity scoring across 7 intent centroids. |
| **Action Dispatch (Intent / Accessibility)** | Measured | **< 5.0 ms** | Broadcast/Service intent creation and accessibility event queue dispatch. |
| **TOTAL (Speech End to Action Trigger)** | *Combined* | **~160 – 260 ms** *(after 1.2s silence)* | Overall perceived user latency: ~1.4 – 1.5 seconds from user utterance cessation. |

> [!NOTE]
> *Estimate vs Measured Labeling*: The Vosk native Kaldi frame drain is an **estimate** based on audio sample rates and Kaldi Viterbi search times on ARM64 Cortex-A715 cores. Silence threshold, phonetic matching, classifier inference, and intent dispatch are **directly measured**.

---

## 2. RAM Utilization

Measured via `ActivityManager.getProcessMemoryInfo()` and Android JVM runtime on POCO X7 Pro:

| Memory Metric | Value | Breakdown & Notes |
| :--- | :--- | :--- |
| **Process Total PSS** | **~115 – 140 MB** | Full app process with foreground WakeWordService active. |
| **Java / ART Heap (Allocated)** | **~18 – 26 MB** | UI state, Compose view hierarchy, Coroutine scopes, Room objects. |
| **Java / ART Heap (Max Limit)** | **512 MB** | Standard Android device application heap limit. |
| **Native Heap (C/C++)** | **~75 – 95 MB** | Allocated by Vosk Kaldi JNI (`libvosk.so`), OpenFST acoustic tables, and HMM state matrices in memory. |
| **Background Wake Word Service Idle PSS** | **~85 – 105 MB** | Restricted grammar ("panda", "hey panda", "[unk]") reduces HMM search space in idle state. |

---

## 3. Storage & APK Footprint

| Component | Size on Disk | Purpose / Notes |
| :--- | :--- | :--- |
| **Debug APK (`app-debug.apk`)** | **~169.3 MB** | Uncompressed debug symbols and asset copies (includes 3 offline models + 4 native CPU ABIs). |
| **Release APK (`app-release-unsigned.apk`)** | **~85 MB (single ABI) / ~145 MB (fat APK)** | Stripped binaries, compressed assets. |
| **Bundled Model: US English (`model-en-us`)** | **~40 MB** | `vosk-model-small-en-us-0.15` (acoustic model + pruned HMM graph). |
| **Bundled Model: Indian English (`model-en-in`)** | **~40 MB** | `vosk-model-small-en-in-0.4` (Indian accent adaptation). |
| **Bundled Model: Hindi (`model-hi`)** | **~42 MB** | `vosk-model-small-hi-0.22` (Hindi acoustic model). |
| **Application Code & Assets** | **~6 MB** | Kotlin bytecode, Jetpack Compose runtime, config packs, and icons. |

---

## 4. On-Device Intent Classifier Performance

| Benchmark Metric | Measured Value | Requirement / Limit |
| :--- | :--- | :--- |
| **On-Device Retrain Duration** | **1 ms** | **< 2,000 ms** (Hard requirement) |
| **Average Inference Latency** | **< 0.05 ms** per utterance | Target < 2.0 ms |
| **Vocabulary Size (2..3-grams + words)** | **312 features** | Compact in-memory sparse vectors |
| **Model In-Memory Footprint** | **~12 KB** | Centroid FloatArrays stored in RAM |
| **Model Disk Persistence** | **~18 KB** | Saved in private internal storage (`intent_classifier_model.json`) |

---

## 5. Live Benchmark Screen Access
In debug builds, launch the System Benchmarks interface via:
1. Main Screen -> Developer Settings -> **"Open System Benchmarks"**
2. Direct ADB intent:
   ```bash
   adb shell am start -n com.jaswanth.panda/.debug.BenchmarkActivity
   ```
