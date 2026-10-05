# -*- coding: utf-8 -*-
"""
Intelligent Multilingual Command Translator for Android P.A.N.D.A
Generates:
1. packs/en/commands_en.json
2. packs/te/commands_te.json (All dialects tagged: TG, CA, RS, UA, STD; >= 8 phrases)
3. packs/te_tenglish/commands_tenglish.json (English verb + Telugu grammar; >= 5 phrases)
4. packs/hi/commands_hi.json (All dialects tagged: STD, DL, MH, HYD, BH, UP; >= 8 phrases)
5. packs/hi_hinglish/commands_hinglish.json (English verb + Hindi grammar; >= 5 phrases)

Schema per entry:
{
  "id": "COMMAND_ID",
  "category": "category name",
  "requires_accessibility": true or false,
  "requires_internet": true or false,
  "slot": "slot name or null",
  "phrases": [...]
}
"""

import os
import sys
import re
import json

sys.path.append(os.path.dirname(__file__))
from raw_prompt import RAW_PROMPT
import generate_all_command_packs as prelim

# Preloaded preliminary commands (first 55 commands)
prelim_map = {cmd["id"]: cmd for cmd in prelim.ALL_COMMANDS}

def parse_english_commands():
    lines = RAW_PROMPT.strip().split("\n")
    current_category = None
    current_id = None
    current_cmd_category = None
    current_phrases = []
    commands = []

    for line in lines:
        line_str = line.strip()
        if not line_str:
            continue
        if line_str.startswith("CATEGORY:"):
            current_category = line_str.replace("CATEGORY:", "").strip()
            continue
        if line_str.startswith("═══"):
            continue
        
        m = re.match(r"^([A-Z0-9_]+):(.*)", line_str)
        if m:
            if current_id and current_phrases:
                commands.append({
                    "id": current_id,
                    "category": current_cmd_category,
                    "phrases": current_phrases
                })
                current_phrases = []
            current_id = m.group(1)
            current_cmd_category = current_category
            rest = m.group(2).strip()
            if rest:
                phrases = [p.strip() for p in rest.split(",") if p.strip()]
                current_phrases.extend(phrases)
        else:
            cleaned = re.sub(r'\(NOTE:[^)]*\)', '', line_str).strip()
            if cleaned:
                phrases = [p.strip() for p in cleaned.split(",") if p.strip()]
                current_phrases.extend(phrases)

    if current_id and current_phrases:
        commands.append({
            "id": current_id,
            "category": current_cmd_category,
            "phrases": current_phrases
        })

    # Merge duplicates (like RECENT_APPS which appears under APPS and NAVIGATION)
    deduped = []
    seen = {}
    for c in commands:
        cid = c["id"]
        if cid in seen:
            existing = seen[cid]
            for p in c["phrases"]:
                if p not in existing["phrases"]:
                    existing["phrases"].append(p)
        else:
            seen[cid] = c
            deduped.append(c)

    return deduped

ALL_EN_COMMANDS = parse_english_commands()
print(f"Total commands parsed from prompt: {len(ALL_EN_COMMANDS)}")

# Metadata rule maps
# Slot extraction
def detect_slot(cid, phrases):
    for p in phrases:
        if "[app]" in p: return "app"
        if "[contact]" in p: return "contact"
        if "[time]" in p: return "time"
        if "[duration]" in p: return "duration"
        if "[location]" in p: return "location"
        if "[query]" in p: return "query"
        if "[song name]" in p or "[artist]" in p or "[playlist]" in p: return "song"
        if "[expression]" in p or "[number]" in p: return "expression"
        if "[amount]" in p or "[unit]" in p or "[currency]" in p: return "unit"
        if "[text]" in p or "[language]" in p: return "text"
        if "[word]" in p: return "word"
        if "[task]" in p: return "task"
        if "[place]" in p: return "place"
        if "[business]" in p: return "business"
        if "[video]" in p: return "video"
        if "[show]" in p: return "show"
        if "[name]" in p: return "name"
    if cid in ["OPEN_APP", "CLOSE_APP", "FORCE_STOP_APP", "CLEAR_CACHE", "CLEAR_DATA", "UNINSTALL_APP", "DISABLE_APP", "ENABLE_APP", "APP_INFO", "APP_PERMISSIONS", "APP_NOTIFICATIONS", "UPDATE_APP", "PIN_APP", "SWITCH_APP", "APP_LOCK"]:
        return "app"
    if cid in ["MAKE_CALL", "SEND_MESSAGE", "SEND_EMAIL", "SEND_WHATSAPP"]:
        return "contact"
    if cid in ["SET_ALARM"]:
        return "time"
    if cid in ["SET_TIMER"]:
        return "duration"
    if cid in ["SEARCH_WEB"]:
        return "query"
    if cid in ["NAVIGATE_TO"]:
        return "location"
    if cid in ["CALCULATE"]:
        return "expression"
    if cid in ["CONVERT_UNITS", "CURRENCY_CONVERT"]:
        return "unit"
    if cid in ["TRANSLATE", "SET_LANGUAGE"]:
        return "language"
    if cid in ["DEFINITION"]:
        return "word"
    if cid in ["SET_REMINDER"]:
        return "task"
    if cid in ["NEARBY_PLACES"]:
        return "place"
    if cid in ["CALL_BUSINESS"]:
        return "business"
    if cid in ["PLAY_YOUTUBE"]:
        return "video"
    if cid in ["PLAY_NETFLIX", "PLAY_HOTSTAR"]:
        return "show"
    if cid in ["DELETE_COMMAND"]:
        return "name"
    return None

def detect_requires_internet(cid, category):
    if category == "GOOGLE ASSISTANT ONLINE COMMANDS":
        return True
    if cid in ["FIND_MY_PHONE", "SYSTEM_UPDATE"]:
        return True
    return False

def detect_requires_accessibility(cid, category):
    # Accessibility actions, Screen navigation, Quick setting toggles, Screen recording,
    # clearing recents, power menu / reboot, force stop, clear cache
    acc_commands = {
        "GO_BACK", "GO_HOME", "RECENT_APPS", "SCROLL_UP", "SCROLL_DOWN", "SCROLL_LEFT", "SCROLL_RIGHT",
        "SCROLL_TO_TOP", "SCROLL_TO_BOTTOM", "NOTIFICATIONS_OPEN", "QUICK_SETTINGS_OPEN",
        "STATUSBAR_EXPAND", "STATUSBAR_COLLAPSE", "CLEAR_RECENTS", "SPLIT_SCREEN", "EXIT_SPLIT_SCREEN",
        "SCREENSHOT", "SCREEN_RECORD_START", "SCREEN_RECORD_STOP", "CLEAR_CACHE", "FORCE_STOP_APP",
        "RESTART_PHONE", "POWER_OFF", "POWER_MENU", "LOCK_PHONE", "RAM_CLEAN", "STORAGE_CLEAN",
        "CLEAR_NOTIFICATIONS", "CLEAR_ONE_NOTIFICATION", "OPEN_NOTIFICATION", "SNOOZE_NOTIFICATION",
        "WIFI_TOGGLE", "BLUETOOTH_TOGGLE", "MOBILE_DATA_TOGGLE", "AIRPLANE_MODE_TOGGLE",
        "HOTSPOT_TOGGLE", "NFC_TOGGLE", "LOCATION_TOGGLE", "CLOSE_APP", "UNPIN_APP",
        "MEDIA_FAST_FORWARD", "MEDIA_REWIND"
    }
    if cid in acc_commands or category == "ACCESSIBILITY":
        return True
    return False

print("Metadata helper initialized.")
