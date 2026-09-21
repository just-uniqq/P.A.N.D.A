# Limitations

## Offline Speech Recognition & Multilingual Scope
- **Bundled Speech Models**: 
  - `vosk-model-small-en-us-0.15` (US English, ~40MB)
  - `vosk-model-small-en-in-0.4` (Indian English, ~36MB)
  - `vosk-model-small-hi-0.22` (Hindi, ~42MB)
- **Telugu Speech Model & Tenglish Scope**:
  - `vosk-model-small-te-0.42` exists on AlphaCephei (58MB). However, P.A.N.D.A does **NOT** claim native Telugu speech recognition because an on-device native script acoustic pipeline has not been comprehensively evaluated on this hardware target.
  - Instead, **Tenglish** (Telugu spoken in Romanized phrases, e.g. "torch on chey", "volume penchu", "youtube open chey", "alarm pettu") is handled using the English acoustic models combined with dynamic vocabulary grammar and Double Metaphone phonetic key matching.
  - Limitation: Words with retroflex consonants or nuanced regional inflections may occasionally misrecognize under heavy background noise if acoustic distance to nearest English phoneme is too wide.
- **Latency & Audio Performance**: Vosk initialization and inference latency numbers on physical POCO X7 Pro hardware under battery saver / thermal throttling conditions are unverified estimates.

## Platform & OEM Behavior (Xiaomi HyperOS / Android 14+)
- **Restricted Settings**: Sideloaded debug builds require manual user navigation to *App Info -> Three Dots -> Allow restricted settings* to enable Accessibility permissions in Stage 2 (can also be allowed via ADB `adb shell appops set com.jaswanth.panda ACCESS_RESTRICTED_SETTINGS allow`).
- **Screen Lock / Keyguard**: AccessibilityService automation requires the device display to be unlocked; Android security policies prevent UI automation across active keyguard/lockscreen windows.
- **HyperOS Storage Menu Hierarchy**: HyperOS does not display a standalone "Clear cache" button on the Storage screen; it uses an action menu button labeled "Clear data" that presents a bottom sheet containing "Manage space" and "Clear cache". Our safety filter explicitly allows opening this menu trigger while strictly prohibiting taps on destructive options ("Clear all data", "Delete", "Uninstall", "Force stop").
- **OEM Recipe Coverage**: Verified on Xiaomi HyperOS (POCO X7 Pro). Recipes for other OEMs (e.g., Vivo/iQOO OriginOS/FuntouchOS, Samsung OneUI) differ in view IDs and labels and must be recorded on corresponding test hardware before deployment.
- **Aggressive Process Termination**: HyperOS battery optimization may kill background services unless manually set to "No restrictions" in app battery settings.
- **Camera Flashlight API**: Flashlight toggle uses `CameraManager.setTorchMode()`, which requires exclusive camera hardware access; behavior when camera is in use by another app is unverified.

