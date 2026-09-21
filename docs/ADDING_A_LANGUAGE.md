# Adding a New Language Pack to P.A.N.D.A

P.A.N.D.A uses a declarative, config-driven architecture for languages and cultural dialects. Adding a new language or dialect requires **configuration files only — no Kotlin code changes are needed**.

---

## 1. Directory Structure

Language packs live in `app/src/main/assets/packs/<language_id>/`.

To create a new pack (for example, Tamil `ta` or Kannada `kn`):
```text
app/src/main/assets/packs/<language_id>/
├── commands.json     # Command definitions and triggering phrases
└── aliases.json      # App name phonetic aliases and regional pronunciations
```

---

## 2. File Specifications

### A. `commands.json`
Define the pack identifier, human-readable name, and phrase templates for standard system actions:

```json
{
  "language": "ta",
  "name": "Tamil",
  "commands": [
    {
      "id": "flashlight_on",
      "action": "FLASHLIGHT_ON",
      "phrases": [
        "torch on pannu",
        "light on pannu",
        "torch on"
      ]
    },
    {
      "id": "flashlight_off",
      "action": "FLASHLIGHT_OFF",
      "phrases": [
        "torch off pannu",
        "light off pannu"
      ]
    },
    {
      "id": "volume_up",
      "action": "VOLUME_UP",
      "phrases": [
        "volume athigam pannu",
        "sound athigam pannu"
      ]
    },
    {
      "id": "volume_down",
      "action": "VOLUME_DOWN",
      "phrases": [
        "volume kuraikavum",
        "sound kuraikavum"
      ]
    },
    {
      "id": "open_app",
      "action": "OPEN_APP",
      "has_argument": true,
      "argument_prefix": "open",
      "phrases": [
        "{arg} open pannu",
        "open {arg}"
      ]
    },
    {
      "id": "clear_cache",
      "action": "CLEAR_CACHE",
      "has_argument": true,
      "argument_prefix": "clear cache",
      "phrases": [
        "{arg} cache clear pannu",
        "clear cache {arg}"
      ]
    },
    {
      "id": "set_timer",
      "action": "SET_TIMER",
      "has_argument": true,
      "argument_prefix": "timer",
      "phrases": [
        "{arg} timer vai",
        "timer {arg}"
      ]
    }
  ]
}
```

### B. `aliases.json`
Map regional phonetics, mishearings, and colloquial acronyms to canonical app names:
```json
{
  "aliases": {
    "u tube": "youtube",
    "you tube": "youtube",
    "yt": "youtube",
    "watsup": "whatsapp",
    "watsapp": "whatsapp"
  }
}
```

### C. Respectful & Filler Words (`app/src/main/assets/politeness.json`)
If your dialect contains cultural honorifics or conversational polite fillers (e.g. "anna", "garu", "bhaiya", "da", "pa"), append them to `politeness.json`:
```json
{
  "filler_and_respectful_words": [
    "please", "garu", "anna", "amma", "ji", "chesi", "cheyyi", "cheyandi",
    "karo", "kijiye", "bhaiya", "pannunga"
  ]
}
```

---

## 3. Localization of UI Strings (Optional but Recommended)

Add localized string resources in Android resource folders:
- `app/src/main/res/values-<lang>/strings.xml`

All UI text will automatically adapt to system locale while the command recognition engine handles speech and phonetic matching completely offline.
