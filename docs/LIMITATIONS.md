# Limitations

## Offline Speech Recognition
- **Model Language**: Currently bundled with `vosk-model-small-en-us-0.15` (English only, ~40MB). Telugu offline Vosk model availability and real-time factor on Dimensity 8400-Ultra is unverified and pending evaluation.
- **Latency & Audio Performance**: Vosk initialization and inference latency numbers on physical POCO X7 Pro hardware under battery saver / thermal throttling conditions are unverified estimates.

## Platform & OEM Behavior (Xiaomi HyperOS / Android 14)
- **Restricted Settings**: Sideloaded debug builds require manual user navigation to *App Info -> Three Dots -> Allow restricted settings* to enable Accessibility permissions in Stage 2.
- **Aggressive Process Termination**: HyperOS battery optimization may kill background services unless manually set to "No restrictions" in app battery settings.
- **Camera Flashlight API**: Flashlight toggle uses `CameraManager.setTorchMode()`, which requires exclusive camera hardware access; behavior when camera is in use by another app is unverified.
