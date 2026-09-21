# P.A.N.D.A: 3-Minute Live Demo Script

**Objective**: Demonstrate complete offline privacy, hands-free wake word recognition, cultural Tenglish execution, automated HyperOS accessibility cache clearing, taught macro playback, and verifiable zero-network guarantees in under 3 minutes.

---

## Pre-Demo Setup (30 Seconds)

1. Ensure device is awake and connected:
   ```bash
   adb shell svc power stayon true
   ```
2. Enable Airplane Mode to physically guarantee zero network access:
   ```bash
   adb shell cmd connectivity airplane-mode enable
   ```
   *(Verify on device: Wi-Fi, Mobile Data, and Bluetooth icons are disabled)*.
3. Launch P.A.N.D.A:
   ```bash
   adb shell am start -n com.jaswanth.panda/.MainActivity
   ```
4. Verify Accessibility Service is active:
   ```bash
   adb shell settings get secure enabled_accessibility_services
   # Output should contain: com.jaswanth.panda/.accessibility.PandaAccessibilityService
   ```

---

## 3-Minute Demonstration Flow

### Scene 1: Zero-Network Privacy Proof (0:00 – 0:30)
1. Point to the phone status bar: **Airplane mode is on**.
2. Run the live manifest and permission verification command on the terminal:
   ```powershell
   .\gradlew.bat verifyOffline
   ```
3. Show the command output:
   - Zero network permissions (`INTERNET`, `ACCESS_NETWORK_STATE`).
   - Zero analytics or network dependencies.
4. In the app UI, tap **"View Privacy Audit & Data Storage"**:
   - Show that only sanitized actions are logged.
   - Zero audio waveforms, raw speech transcripts, or ambient audio are ever persisted to disk.

---

### Scene 2: Hands-Free Wake Word "PANDA" (0:30 – 1:00)
1. On the main screen, toggle **Wake word: ON**.
2. Notice the notification appears: *"P.A.N.D.A - Listening for 'panda'..."*.
3. With the phone on the table, speak naturally:
   > *"Hey Panda"*
4. **Observable Feedback**:
   - Phone gives a short haptic buzz + audio tone.
   - Status transitions to *"Listening for command..."*.
5. Speak command:
   > *"Turn on torch"*
6. Flashlight turns on immediately with green status confirmation.
7. Repeat:
   > *"Hey Panda ... Turn off torch"*
8. Flashlight turns off.

*(Alternative automated trigger if testing without voice)*:
```bash
adb shell am broadcast -a com.jaswanth.panda.ACTION_SIMULATE_WAKE_WORD
```

---

### Scene 3: Regional Tenglish & Politeness Tolerance (1:00 – 1:30)
1. In Settings, select language pack: **Telugu (Tenglish)**.
2. Speak conversational phrasing with cultural polite honorifics:
   > *"Panda garu, please sound penchandi"*
3. **Observable Behavior**:
   - The engine strips filler/politeness honorifics (`garu`, `please`, `cheyandi`) via `assets/politeness.json`.
   - Action `VOLUME_UP` triggers; media volume slider increases on HyperOS.
4. Speak:
   > *"Torch on chey"* -> Flashlight turns on.
   > *"Torch aapey"* -> Flashlight turns off.
5. Emphasize: No code branches; all Tenglish mappings are loaded dynamically from `assets/packs/te-tenglish/commands.json`.

---

### Scene 4: HyperOS Accessibility Cache Clearing (1:30 – 2:15)
1. Ensure YouTube (or target app) is installed.
2. Trigger:
   > *"Hey Panda ... Clear cache YouTube"*
3. **Observable Automation**:
   - P.A.N.D.A automatically opens YouTube's App Info settings screen (`Settings.ACTION_APPLICATION_DETAILS_SETTINGS`).
   - `PandaAccessibilityService` reads screen layout based on `assets/recipes/hyperos.json`.
   - Taps **"Clear data"** (`清除数据` / `Clear data`).
   - Taps **"Clear cache"** in the popup menu.
   - **Safety Check**: Inspects dialog title to confirm it says *"Clear cache"* before tapping *"OK"*.
   - Returns user to home screen or previous task.

---

### Scene 5: Teach Mode (Record & Replay Encrypted Macro) (2:15 – 3:00)
1. Tap **"Start Recording"** under Teach Mode (or say *"teach"*).
2. The overlay/notification indicates recording is active.
3. Perform touch actions:
   - Swipe down notification shade / open Settings.
   - Tap **"Wi-Fi"** or **"Display"**.
4. Return to app and tap **"Done / Save Macro"** (or say *"done"*).
5. Name macro: *"Open Wifi"*, trigger phrase: *"wifi settings"*.
6. Tap **"Save Encrypted Macro"**:
   - Show that macro steps are encrypted with hardware KeyStore AES-256-GCM.
7. Test Replay:
   - Say: *"wifi settings"* (or tap **"Replay"** in the macro list).
   - Accessibility service automatically launches Settings, locates the Wi-Fi node using fuzzy text matching and bounds, and clicks it.

---

## Post-Demo Cleanup

```bash
# Disable stay-awake
adb shell svc power stayon false

# Restore airplane mode if desired
adb shell cmd connectivity airplane-mode disable
```
