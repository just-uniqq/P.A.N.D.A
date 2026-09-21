# Limitations

## Offline Speech Recognition
- **Model Language**: Currently bundled with `vosk-model-small-en-us-0.15` (English only, ~40MB). Telugu offline Vosk model availability and real-time factor on Dimensity 8400-Ultra is unverified and pending evaluation.
- **Latency & Audio Performance**: Vosk initialization and inference latency numbers on physical POCO X7 Pro hardware under battery saver / thermal throttling conditions are unverified estimates.

## Platform & OEM Behavior (Xiaomi HyperOS / Android 14+)
- **Restricted Settings**: Sideloaded debug builds require manual user navigation to *App Info -> Three Dots -> Allow restricted settings* to enable Accessibility permissions in Stage 2 (can also be allowed via ADB `adb shell appops set com.jaswanth.panda ACCESS_RESTRICTED_SETTINGS allow`).
- **Screen Lock / Keyguard**: AccessibilityService automation requires the device display to be unlocked; Android security policies prevent UI automation across active keyguard/lockscreen windows.
- **HyperOS Storage Menu Hierarchy**: HyperOS does not display a standalone "Clear cache" button on the Storage screen; it uses an action menu button labeled "Clear data" that presents a bottom sheet containing "Manage space" and "Clear cache". Our safety filter explicitly allows opening this menu trigger while strictly prohibiting taps on destructive options ("Clear all data", "Delete", "Uninstall", "Force stop").
- **OEM Recipe Coverage**: Verified on Xiaomi HyperOS (POCO X7 Pro). Recipes for other OEMs (e.g., Vivo/iQOO OriginOS/FuntouchOS, Samsung OneUI) differ in view IDs and labels and must be recorded on corresponding test hardware before deployment.
- **Aggressive Process Termination**: HyperOS battery optimization may kill background services unless manually set to "No restrictions" in app battery settings.
- **Camera Flashlight API**: Flashlight toggle uses `CameraManager.setTorchMode()`, which requires exclusive camera hardware access; behavior when camera is in use by another app is unverified.

