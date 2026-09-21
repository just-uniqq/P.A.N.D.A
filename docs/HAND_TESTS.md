# P.A.N.D.A Manual Hardware Test Checklist

This checklist covers hardware tests that require physical human interaction, live vocal acoustic evaluation, physical movement, background ambient noise, or long-duration battery drain on the target device (POCO X7 Pro / HyperOS).

---

## Test 1: Real-World Speech Accuracy Across Ambient Noise Conditions

**Objective**: Verify Vosk acoustic models (US English, Indian English, Hindi) and restricted grammar accuracy under diverse physical acoustic environments.

### Protocol
1. Select language pack and model in Settings.
2. Speak 10 commands at normal conversational volume (1 meter distance from phone):
   - Quiet Room (approx. 35 dB SPL)
   - Fan / AC Running (approx. 50 dB SPL)
   - Outdoor / Traffic Street Noise (approx. 65 dB SPL)
   - Media playback in background (TV / Music at 60 dB SPL)

### Results Table
| Environment | Acoustic Model Selected | Commands Uttered | Correctly Executed | Misrecognitions | Accuracy (%) | Notes / Observations |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **Quiet Room** | Indian English (`model-en-in`) | 10 | | | | |
| **Quiet Room** | US English (`model-en-us`) | 10 | | | | |
| **AC / Fan Noise** | Indian English (`model-en-in`) | 10 | | | | |
| **Outdoor Noise** | Indian English (`model-en-in`) | 10 | | | | |
| **Media Background** | Indian English (`model-en-in`) | 10 | | | | |

---

## Test 2: Wake Word False Positive / False Rejection Rate

**Objective**: Evaluate false trigger rate of `"panda"` / `"hey panda"` during normal conversation and background media, and false rejection rate when intentionally triggered.

### Protocol
1. Turn on Wake Word Service.
2. Place phone on desk. Conduct normal conversation / play an English/Telugu podcast or movie for 30 minutes without saying the wake word. Count false activations.
3. Intentionally utter `"hey panda"` 20 times from various angles (direct, 45°, 90°) and distances (0.5m, 1.5m, 3.0m). Count successful triggers.

### Results Table
| Test Condition | Duration / Attempts | Expected Behavior | Actual Triggers | False Activations / Misses | Pass / Fail | Notes |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **Ambient Conversation (No Wake Word)** | 30 mins | 0 triggers | | | | |
| **TV / Movie Audio (No Wake Word)** | 30 mins | 0 triggers | | | | |
| **Direct Wake Trigger (0.5m)** | 10 attempts | 10 triggers | | | | |
| **Mid-distance Wake Trigger (1.5m)** | 10 attempts | 10 triggers | | | | |
| **Far-distance Wake Trigger (3.0m)** | 10 attempts | >= 8 triggers | | | | |

---

## Test 3: 1-Hour Background Battery Drain & Thermals

**Objective**: Measure battery drain percentage and thermal delta over 1 hour of continuous foreground wake word monitoring.

### Protocol
1. Charge phone to 100%. Unplug charger.
2. Enable Wake Word: ON (Foreground service running with microphone type).
3. Turn off screen. Leave device idle on desk for 60 minutes.
4. Record battery percentage drop and temperature via battery settings or `adb shell dumpsys battery`.

### Results Table
| Timestamp | Battery % Start | Battery % End | Delta (%) | Battery Temp Start (°C) | Battery Temp End (°C) | Thermal Delta |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **1-Hour Idle Wake Listening** | | | | | | |

*Acceptance Criteria*: Battery drain < 4% per hour on POCO X7 Pro (5000 mAh battery).

---

## Test 4: Regional Accent & Dialect Robustness

**Objective**: Assess comprehension of Telugu-accented English, native Tenglish, and Hindi accents.

### Protocol
1. Test with at least 2 distinct speakers (e.g. native Telugu speaker, native Hindi speaker).
2. Have each speaker utter 10 standard commands:
   - 5 English commands (e.g., "turn on flashlight", "increase volume", "open youtube")
   - 5 Regional/Tenglish commands (e.g., "torch on chey", "volume penchu", "youtube open chey")

### Results Table
| Speaker ID | Native Language / Accent | Utterance | Modeled Language | Recognized Command | Correct Action Dispatched? | Notes |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **Speaker 1** | Telugu / Rayalaseema | "torch on chey" | te-tenglish | | | |
| **Speaker 1** | Telugu / Coastal | "volume penchu" | te-tenglish | | | |
| **Speaker 1** | Telugu / English | "open youtube" | en (Indian) | | | |
| **Speaker 2** | Hindi / Urban | "torch jalao" | hi | | | |
| **Speaker 2** | Hindi / English | "increase volume" | en (Indian) | | | |

---

## Test 5: HyperOS Accessibility Service Survival & Permission Onboarding

**Objective**: Verify that `PandaAccessibilityService` and `WakeWordService` survive HyperOS background restrictions, app switching, and memory optimization.

### Protocol
1. Follow the onboarding cards in P.A.N.D.A:
   - Enable Autostart in HyperOS Security app.
   - Set Battery Saver to **"No restrictions"**.
2. Lock device screen for 15 minutes.
3. Wake device, unlock, and immediately utter `"Hey Panda"`.
4. Run task switcher: clear all recent apps from HyperOS recents screen.
5. Verify if `PandaAccessibilityService` remains bound and active.

### Results Table
| Test Step | Expected Result | Actual Result | HyperOS Warning / Dialog Observed | Pass / Fail |
| :--- | :--- | :--- | :--- | :--- |
| **Autostart Toggle Navigation** | Navigates directly to HyperOS Autostart page | | | |
| **Battery Saver Navigation** | Navigates to App battery details page | | | |
| **15-Min Screen Off Survival** | Wake word responds immediately upon wake | | | |
| **Recents Clear All Survival** | Service restarts or remains running in foreground | | | |
| **Accessibility Node Detection** | "Clear cache" recipe successfully finds nodes | | | |
