# P.A.N.D.A Manual Hardware & Field Test Checklists

This document provides numbered checklists and empty verification tables for on-device manual validation on the target test device (POCO X7 Pro / HyperOS).

---

## Checklist (a): Wake Word Reliability & False Trigger Testing

### 1. True Wake Triggers (20 trials each)
Trigger phrase: `"panda"` or `"hey panda"`. Normal speaking volume at 1 meter distance.

| Condition | Trial Count | Successful Triggers | Missed / Ignored | Detection Rate (%) | Notes |
| :--- | :---: | :---: | :---: | :---: | :--- |
| **App in Foreground (Open)** | 20 | [  ] / 20 | [  ] | [    ]% | |
| **App in Background (Closed / Home Screen)** | 20 | [  ] / 20 | [  ] | [    ]% | |
| **Device Screen OFF (Locked)** | 20 | [  ] / 20 | [  ] | [    ]% | Partial wake lock active |

### 2. False Trigger Immunity (10 similar-sounding words, 3 trials each = 30 trials)
Verify that phonetic near-misses do NOT trigger the wake detector.

| Test Utterance | Trials | False Triggers | Correctly Ignored | Pass / Fail | Notes |
| :--- | :---: | :---: | :---: | :---: | :--- |
| `"pan"` | 3 | [  ] | [  ] / 3 | | |
| `"banda"` | 3 | [  ] | [  ] / 3 | | |
| `"fanta"` | 3 | [  ] | [  ] / 3 | | |
| `"santa"` | 3 | [  ] | [  ] / 3 | | |
| `"pantry"` | 3 | [  ] | [  ] / 3 | | |
| `"panther"` | 3 | [  ] | [  ] / 3 | | |
| `"bando"` | 3 | [  ] | [  ] / 3 | | |
| `"honda"` | 3 | [  ] | [  ] / 3 | | |
| `"manda"` | 3 | [  ] | [  ] / 3 | | |
| `"kanda"` | 3 | [  ] | [  ] / 3 | | |

---

## Checklist (b): Full Command Flow Across Languages (10 times each)

Flow sequence:
1. `"panda"` -> popup appears, vibration + tone
2. `"open settings"` -> Settings opens; session remains active
3. `"go to about phone"` -> About phone opens; session remains active
4. `"back"` -> Returns to main settings; session remains active
5. `"stop"` -> Double buzz haptic; popup disappears; session ends

| Language / Mode | Trials | Flow Completed (5/5 steps) | Step of Any Failure | Success Rate (%) | Notes |
| :--- | :---: | :---: | :---: | :---: | :--- |
| **English** | 10 | [  ] / 10 | | [    ]% | |
| **Hindi** | 10 | [  ] / 10 | | [    ]% | `"panda, settings kholo, about phone jao, back, bas"` |
| **Telugu (Native Script)** | 10 | [  ] / 10 | | [    ]% | `"పాండా, సెట్టింగ్స్ ఓపెన్ చెయ్యి, అబౌట్ ఫోన్, వెనక్కి, ఆపు"` |
| **Tenglish (Roman Script)** | 10 | [  ] / 10 | | [    ]% | `"panda, settings open chey, about phone teruvu, venakki po, aapu"` |

---

## Checklist (c): Full Flow Under Ambient Noise Conditions

Repeat the 5-step flow under diverse acoustic environments (5 trials each):

| Environment | Noise Level (approx.) | Trials | Successful Completions | Primary Failure Mode (if any) | Notes |
| :--- | :--- | :---: | :---: | :--- | :--- |
| **Quiet Room** | ~35 dB SPL | 5 | [  ] / 5 | | Baseline |
| **Fan / AC Running** | ~50 dB SPL | 5 | [  ] / 5 | | Continuous white noise |
| **Traffic / Street Noise** | ~65 dB SPL | 5 | [  ] / 5 | | Dynamic non-stationary noise |
| **TV / Music in Background** | ~60 dB SPL | 5 | [  ] / 5 | | Competing human voices |

---

## Checklist (d): Panda Popup Overlay & Non-Blocking Touches

Verify that the interactive Panda overlay follows voice dynamics and touch events pass straight through to underlying apps.

| Verification Item | Expected Behavior | Observed Result | Pass / Fail | Notes |
| :--- | :--- | :--- | :---: | :--- |
| **Voice Loudness Tracking** | Face scales smoothly 1.0x to 1.6x with speech loudness; ring pulses | [  ] Dynamic scale [  ] Static fallback | | |
| **Touch Transparency** | Tapping directly over the panda face taps the underlying UI element beneath | [  ] Touches pass through [  ] Touches blocked | | `FLAG_NOT_TOUCHABLE` |
| **Non-Focusable Overlay** | Soft keyboard remains visible and functional while panda is showing | [  ] Keyboard works [  ] Keyboard dismissed | | `FLAG_NOT_FOCUSABLE` |
| **Matched Command Display** | Recognized command name shown below panda (ambient speech NEVER shown) | [  ] Command shown [  ] Speech leaked | | Privacy guarantee |
| **Success Animation** | Green checkmark renders for 600 ms upon command dispatch | [  ] Shows 600ms [  ] Missing | | |
| **Failure Shake** | Red shake animation renders for 600 ms with short reason text | [  ] Shows shake [  ] Missing | | |
| **Session End Dismissal** | Overlay disappears completely when session reaches Idle state | [  ] Disappears [  ] Stays open | | Window removed |

---

## Checklist (e): Idle Timeout & False-Stop Resilience

### 1. Idle Timeout (Configured to 10 seconds default)
| Test Scenario | Action | Expected Behavior | Observed Result | Pass / Fail |
| :--- | :--- | :--- | :--- | :---: |
| **10s Silence Timeout** | Trigger wake, remain silent for 10 s | Double buzz, popup dismissed, session ends | [  ] Ends at ~10s [  ] Hangs | |
| **Activity Resets Timer** | Trigger wake, speak command at 8 s | Command executes, session timer resets to 0 | [  ] Timer resets [  ] Timed out | |

### 2. False-Stop Rejection (Sentences containing "stop" inside longer phrases)
Sentences containing "stop" inside larger intent phrases must NOT terminate the session prematurely.

| Test Phrase | Intended Meaning | Expected Behavior | Observed Result | Pass / Fail |
| :--- | :--- | :--- | :--- | :---: |
| `"open stopwatch"` | Open clock/stopwatch | Launches Stopwatch; session stays open | [  ] Kept open [  ] False stop | |
| `"stopwatch open chey"` | Open stopwatch in Tenglish | Launches Stopwatch; session stays open | [  ] Kept open [  ] False stop | |
| `"stopwatch kholo"` | Open stopwatch in Hindi | Launches Stopwatch; session stays open | [  ] Kept open [  ] False stop | |
| `"dont stop music"` | Ambient utterance | Ignored/unknown command; session stays open | [  ] Kept open [  ] False stop | |
| `"please dont stop"` | Ambient utterance | Ignored/unknown command; session stays open | [  ] Kept open [  ] False stop | |
| `"stop"` (alone) | Stop command | Session ends with double buzz | [  ] Session ended | |

---

## Checklist (f): Regional Slang & Dialect Robustness

Have native speakers or testers evaluate region-tagged colloquial vocabulary from `assets/slang_dialect.json`.

| Region / Dialect | Test Utterance | Configured Meaning | Executed Correctly? | Reviewer Name / Initials | Pass / Fail |
| :--- | :--- | :--- | :---: | :--- | :---: |
| **Telangana** | `"sound penchu"` | Volume Up | [  ] Yes [  ] No | | |
| **Telangana** | `"bandh cheyyi"` | Turn off | [  ] Yes [  ] No | | |
| **Coastal Andhra** | `"light veliginchu"` | Flashlight On | [  ] Yes [  ] No | | |
| **Coastal Andhra** | `"light aarpu"` | Flashlight Off | [  ] Yes [  ] No | | |
| **Rayalaseema** | `"sound tagginchu"` | Volume Down | [  ] Yes [  ] No | | |
| **Rayalaseema** | `"torch aapey"` | Flashlight Off | [  ] Yes [  ] No | | |
| **Uttarandhra** | `"youtube theruvu"` | Open YouTube | [  ] Yes [  ] No | | |
| **Uttarandhra** | `"5 nimisham timer pettu"` | Set 5m timer | [  ] Yes [  ] No | | |
| **Hindi-Urdu** | `"torch jalao"` | Flashlight On | [  ] Yes [  ] No | | |
| **Hindi-Urdu** | `"aawaz kam karo"` | Volume Down | [  ] Yes [  ] No | | |

---

## Checklist (g): 1-Hour Continuous Battery & Thermal Test

**Protocol**:
1. Charge phone to 100%. Disconnect charger.
2. Enable Wake Word Service (`WakeWordService` running in foreground with persistent notification).
3. Turn off screen. Leave phone undisturbed on desk for 60 minutes.
4. Record metrics via `adb shell dumpsys battery` or Battery Settings.

| Metric | Starting Value (T = 0 min) | Final Value (T = 60 min) | Net Change (Delta) | Target Limit | Pass / Fail |
| :--- | :---: | :---: | :---: | :---: | :---: |
| **Battery Level (%)** | 100% | [    ]% | -[  ]% | < 4.0% / hour | |
| **Battery Temperature (°C)** | [    ]°C | [    ]°C | +[  ]°C | < +4.0°C rise | |
| **Service Status** | Running | [  ] Still Running | No crashes | Must survive | |
| **Wakelock Count** | Active | Active | Continuity kept | No dropped frames | |

---

## Test Execution Sign-Off

- **Device Model & OS**: POCO X7 Pro (Xiaomi HyperOS / Android 14)
- **Tester Name**: __________________________
- **Date Tested**: __________________________
- **Overall Verdict**: [  ] PASSED ALL CRITERIA    [  ] DEFECTS RECORDED
