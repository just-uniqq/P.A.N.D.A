# P.A.N.D.A Limitations & Technical Boundaries

## 1. Offline Speech Recognition & Multilingual Scope
- **Bundled Speech Models**: 
  - `vosk-model-small-en-us-0.15` (US English, ~40 MB)
  - `vosk-model-small-en-in-0.4` (Indian English, ~40 MB)
  - `vosk-model-small-hi-0.22` (Hindi, ~42 MB)
- **Telugu Speech Model & Tenglish Scope**:
  - `vosk-model-small-te-0.42` exists on AlphaCephei (58 MB). However, P.A.N.D.A does **NOT** claim native Telugu speech recognition because native Telugu script acoustic decoding on mobile CPUs with fast wake-word response times requires extensive phonetic dictionary training.
  - Instead, **Tenglish** (Telugu spoken in Romanized phrases, e.g. "torch on chey", "volume penchu", "youtube open chey", "alarm pettu") is handled using the English acoustic models combined with dynamic vocabulary grammar, Double Metaphone phonetic matching, and the character n-gram intent classifier fallback.
  - *Limitation*: Subtle regional retroflex consonants or dialect inflections under heavy ambient noise (>65 dB SPL) may misrecognize if the acoustic distance to nearest English phonemes is too wide.
- **Vosk Acoustic Initialization**: Loading an acoustic model from uncompressed asset streams into native memory takes ~600 – 900 ms on first start; kept in memory for instant subsequent recognition.

---

## 2. On-Device Intent Classifier Scope
- **Architecture**: Lightweight character n-gram (2..3-grams) + word TF-IDF with nearest-centroid cosine similarity in pure Kotlin.
- **Accuracy**: 95.6% standalone accuracy across 160 benchmark test utterances; rescues acoustic mishearings from 22.5% up to 80%+.
- **Slot Extraction Boundary**: When the classifier identifies the intent for parameterized actions (`OPEN_APP`, `CLEAR_CACHE`, `SET_TIMER`), extracting variable argument tokens (e.g. app name) relies on regex token splitting. If a user speaks an unfamiliar word order where the entity is embedded between irregular filler words, the entity may need manual phonetic disambiguation.
- **Very Short Phrases**: Utterances shorter than 3 characters (e.g. "on", "up") produce sparse character n-gram vectors with low cosine separation. The 0.35 confidence threshold safely rejects these as unrecognized to prevent false triggering.

---

## 3. Platform & OEM Behavior (Xiaomi HyperOS / Android 14+)
- **Restricted Settings**: Sideloaded debug builds require manual user navigation to *App Info -> Three Dots -> Allow restricted settings* to enable Accessibility permissions (or via ADB: `adb shell appops set com.jaswanth.panda ACCESS_RESTRICTED_SETTINGS allow`).
- **Screen Lock / Keyguard**: AccessibilityService automation requires the device display to be unlocked; Android security policies prevent UI automation across active keyguard/lockscreen windows.
- **HyperOS Storage Menu Hierarchy**: HyperOS does not display a standalone "Clear cache" button on the Storage screen; it uses an action menu button labeled "Clear data" that presents a bottom sheet containing "Manage space" and "Clear cache". Our safety filter explicitly allows opening this menu trigger while strictly prohibiting taps on destructive options ("Clear all data", "Delete", "Uninstall", "Force stop").
- **OEM Recipe Coverage**: Verified on Xiaomi HyperOS (POCO X7 Pro). Recipes for other OEMs (e.g., Vivo/iQOO OriginOS/FuntouchOS, Samsung OneUI) differ in view IDs and labels and must be recorded on corresponding test hardware before deployment.
- **Aggressive Process Termination**: HyperOS battery optimization may kill background services unless manually set to "No restrictions" in app battery settings. Onboarding cards guide users directly to this configuration.
- **Camera Flashlight API**: Flashlight toggle uses `CameraManager.setTorchMode()`, which requires exclusive camera hardware access; behavior when camera is in use by another app is unverified.

---

## 4. Teach Mode Boundaries
- **Accessibility Bounds vs Raw Touch**: Accessibility events do not provide raw digitizer touch coordinates; nodes are recorded by identity (resource ID, text, content description, class name, package name) and layout bounds.
- **Dynamic Content & WebViews**: Apps rendering via custom OpenGL/Vulkan canvas (games) or opaque WebViews without exposed accessibility node trees cannot be reliably automated via node identity.
- **Security & Password Fields**: Nodes marked as password fields or containing deny-listed keywords (PIN, password, CVV, OTP) are rejected at recording time.
- **Banking App Blocklist**: Recording is prohibited inside banking and payment apps listed in `teach_blocklist.json`.

---

## 5. Automated ADB Verification & Hardware Connection
- **Physical USB Disconnection**: The automated end-to-end ADB test script (`scripts/test_full_flow.ps1`) requires an active device connection (`adb devices`). If the physical test device is unplugged or goes into deep sleep during extended background execution, reconnect the device via USB and run `.\scripts\test_full_flow.ps1` to execute the live verification flow.
- **Display Stay-On Command**: When testing is complete, restore normal phone power behavior using:
  ```bash
  adb shell svc power stayon false
  ```

---

## 6. Tier 5 Action Stubs (Android API Restrictions)
The following actions cannot be executed directly or silently via third-party application code due to Android platform security architecture:
1. **`UNPIN_APP`**:
   - *Limitation Reason*: Screen pinning (Task Locking) is an Android OS security sandbox feature designed to prevent users from escaping a pinned task. Android strictly reserves unpinning to physical hardware gesture/button combinations (simultaneously pressing *Back* and *Overview/Recents* or *Power*). Android APIs explicitly forbid third-party applications, accessibility services, and non-Device-Owner apps from programmatically unpinning the screen (`Activity.stopLockTask()` only works if the app itself called `startLockTask()`).
   - *Status*: Labelled stub `TODO_IMPL` in `CommandExecutor.kt`.
2. **`FACTORY_RESET_CONFIRM`**:
   - *Limitation Reason*: Triggering an automated factory wipe without explicit user navigation requires `android.permission.MASTER_CLEAR`, which is signature/system-only and protected by SELinux. Third-party apps are prohibited from wiping storage or factory resetting the device. P.A.N.D.A safely opens `SETTINGS_RESET` (`Settings.ACTION_PRIVACY_SETTINGS` / Reset settings screen) and blocks automated wipe taps through the Accessibility safety deny-list.
   - *Status*: Labelled stub `TODO_IMPL` in `CommandExecutor.kt`.

---

## 7. Windows Desktop Module (`:desktop-windows`) Boundaries
- **Whisper.cpp Local CLI (`WhisperSpeechBackend`, CPU-Only)**:
  - **English-Only Decoding Scope**: `whisper-cli.exe` runs with `-l en`; Telugu and Hindi are not supported.
  - **Accent & Speed Unverified**: Accent-specific WER/CER and real-time CPU speed on Indian English (`en-in`) across `small` / `base.en` are **unverified**.
  - **Large Model Unsupported (`ggml-large-v3-turbo-q5_0.bin`)**: Failed on a TTS test (produced garbage output and took 31 s on CPU); marked experimental and **unsupported** until proven.
  - **Clip-Based Latency**: Because `WhisperSpeechBackend` segments speech via energy VAD (450 ms trailing silence) and runs `whisper-cli.exe` per clip, end-to-end turn latency is ~1–3 seconds after speech ends (no streaming partials from `whisper-cli.exe`).
- **Offline Audio Capture vs. Desktop Vosk ASR**: `WindowsAudioCapture` captures live 16 kHz 16-bit mono PCM microphone input via standard JDK `javax.sound.sampled` and computes real RMS levels. Live desktop Vosk JNI (`com.alphacephei:vosk`) is not added to avoid unapproved dependencies.
- **Windows Action Execution**: `DefaultWindowsActionRunner` executes Windows operations via `cmd.exe`, `powershell.exe`, and `rundll32.exe` (`LockWorkStation`, `ms-settings:`, `taskmgr`, `ms-screenclip:`, `Shell.Application.MinimizeAll()`, and `WScript.Shell` virtual media/volume keys). Unit tests use `FakeWindowsRunner` to verify command dispatch without mutating the host PC.
  - **Toggle-Only Keys**: `win_mute` / `win_unmute` (`VK_VOLUME_MUTE = 173`) and `win_media_play` / `win_media_pause` (`VK_MEDIA_PLAY_PAUSE = 179`) use Windows toggle virtual keys because pure JDK/`WScript.Shell` cannot read current mute or playback state without COM P/Invoke or native dependencies.
  - **Brightness (`win_brightness_up` / `win_brightness_down`)**: Opens `ms-settings:display` instead of mutating hardware brightness, as direct brightness APIs (e.g., WMI) do not work across external desktop monitors without native dependencies.
  - **Set Volume (`win_set_volume`)**: Approximates `0–100%` by sending `VK_VOLUME_DOWN` x50 followed by `VK_VOLUME_UP` x`(level / 2)` (2% Windows step granularity); exact percentage without COM CoreAudio interop is unverified.
  - **Live Stage 2A Desktop Verification**: End-to-end execution of all new Stage 2A shortcuts, places, and `ms-settings:` URIs on a live Windows desktop is **unverified**.
