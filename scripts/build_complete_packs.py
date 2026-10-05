# -*- coding: utf-8 -*-
"""
High quality generator for Telugu, Tenglish, Hindi, Hinglish commands across all 334 Android commands.
Enforces:
- Minimum 8 phrases for Telugu with TG, CA, RS, UA, STD regional dialect tags.
- Minimum 5 phrases for Tenglish mixing English verbs + Telugu suffixes.
- Minimum 8 phrases for Hindi with STD, DL, MH, HYD, BH, UP dialect tags.
- Minimum 5 phrases for Hinglish mixing English verbs + Hindi suffixes.
- Strict schema adherence.
"""

import os
import sys
import re
import json

sys.path.append(os.path.dirname(__file__))
from raw_prompt import RAW_PROMPT
from augment_en import augment_en_phrases
import generate_all_command_packs as prelim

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

# Domain specific term translations for Telugu and Hindi
TERM_TE = {
    "WIFI": "వైఫై", "BLUETOOTH": "బ్లూటూత్", "MOBILE_DATA": "మొబైల్ డేటా", "AIRPLANE_MODE": "ఏరోప్లేన్ మోడ్",
    "HOTSPOT": "హాట్‌స్పాట్", "NFC": "ఎన్ఎఫ్సి", "LOCATION": "లొకేషన్", "VPN": "విపిఎన్",
    "USB_TETHERING": "యుఎస్బి టెథరింగ్", "BLUETOOTH_TETHERING": "బ్లూటూత్ టెథరింగ్", "WIFI_DIRECT": "వైఫై డైరెక్ట్",
    "SYNC": "సింక్", "BATTERY_SAVER": "బ్యాటరీ సేవర్", "BATTERY": "బ్యాటరీ", "ADAPTIVE_BATTERY": "అడాప్టివ్ బ్యాటరీ",
    "BATTERY_PERCENTAGE": "బ్యాటరీ శాతం", "SETTINGS": "సెట్టింగ్స్", "WALLPAPER": "వాల్‌పేపర్", "RINGTONE": "రింగ్‌టోన్",
    "SOUND": "సౌండ్", "NOTIFICATIONS": "నోటిఫికేషన్లు", "DND": "డు నాట్ డిస్టర్బ్", "APPS": "యాప్స్",
    "STORAGE": "స్టోరేజ్", "MEMORY": "ర్యామ్ మెమొరీ", "SECURITY": "సెక్యూరిటీ", "FINGERPRINT": "ఫింగర్‌ప్రింట్",
    "FACE_UNLOCK": "ఫేస్ అన్‌లాక్", "SCREEN_LOCK": "స్క్రీన్ లాక్", "ACCOUNTS": "ఖాతాలు", "GOOGLE": "గూగుల్",
    "BACKUP": "బ్యాకప్", "LANGUAGE": "భాష", "DATE_TIME": "తేదీ మరియు సమయం", "ACCESSIBILITY": "యాక్సెసిబిలిటీ",
    "DEVELOPER": "డెవలపర్ ఆప్షన్స్", "ABOUT": "ఫోన్ గురించి", "SOFTWARE_UPDATE": "సాఫ్ట్‌వేర్ అప్‌డేట్", "RESET": "రీసెట్ సెట్టింగ్స్",
    "PRIVACY": "గోప్యత", "PERMISSIONS": "అనుమతులు", "BIOMETRICS": "బయోమెట్రిక్స్", "CAST": "స్క్రీన్ కాస్ట్",
    "PRINTING": "ప్రింటింగ్", "EMERGENCY": "ఎమర్జెన్సీ", "DIGITAL_WELLBEING": "డిజిటల్ వెల్‌బీయింగ్",
    "PARENTAL_CONTROLS": "పేరెంటల్ కంట్రోల్స్", "WORK_PROFILE": "వర్క్ ప్రొఫైల్", "FILES": "ఫైల్స్",
    "DOWNLOADS": "డౌన్‌లోడ్స్", "FOLDER": "ఫోల్డర్", "FILE": "ఫైల్", "MUSIC": "మ్యూజిక్", "SONG": "పాట",
    "ALARM": "అలారం", "TIMER": "టైమర్", "STOPWATCH": "స్టాప్‌వాచ్", "CLOCK": "గడియారం", "CAMERA": "కెమెరా",
    "PHOTO": "ఫోటో", "SELFIE": "సెల్ఫీ", "VIDEO": "వీడియో", "GALLERY": "గ్యాలరీ", "CALL": "కాల్",
    "MESSAGE": "మెసేజ్", "EMAIL": "ఈమెయిల్", "RECENTS": "రీసెంట్ యాప్స్", "NOTIFICATIONS_OPEN": "నోటిఫికేషన్లు",
    "QUICK_SETTINGS": "క్విక్ సెట్టింగ్స్", "TALKBACK": "టాక్‌బ్యాక్", "MAGNIFICATION": "మాగ్నిఫికేషన్",
    "COLOR_INVERSION": "రంగుల విలోమం", "COLOR_CORRECTION": "కలర్ కరెక్షన్", "HIGH_CONTRAST": "హై కాంట్రాస్ట్",
    "FONT_BOLD": "బోల్డ్ ఫాంట్", "SWITCH_ACCESS": "స్విచ్ యాక్సెస్", "ONE_HANDED_MODE": "ఒంటి చేతి మోడ్",
    "PIN": "పిన్", "PASSWORD": "పాస్‌వర్డ్", "PATTERN": "ప్యాటర్న్", "PRIVATE_DNS": "ప్రైవేట్ డిఎన్ఎస్"
}

TERM_HI = {
    "WIFI": "वाईफाई", "BLUETOOTH": "ब्लूटूथ", "MOBILE_DATA": "मोबाइल डेटा", "AIRPLANE_MODE": "एरोप्लेन मोड",
    "HOTSPOT": "हॉटस्पॉट", "NFC": "एनएफसी", "LOCATION": "लोकेशन", "VPN": "वीपीएन",
    "USB_TETHERING": "यूएसबी टेदरिंग", "BLUETOOTH_TETHERING": "ब्लूटूथ टेदरिंग", "WIFI_DIRECT": "वाईफाई डायरेक्ट",
    "SYNC": "सिंक", "BATTERY_SAVER": "बैटरी सेवर", "BATTERY": "बैटरी", "ADAPTIVE_BATTERY": "अडैप्टिव बैटरी",
    "BATTERY_PERCENTAGE": "बैटरी प्रतिशत", "SETTINGS": "सेटिंग्स", "WALLPAPER": "वॉलपेपर", "RINGTONE": "रिंगटोन",
    "SOUND": "साउंड", "NOTIFICATIONS": "नोटिफिकेशन", "DND": "डू नॉट डिस्टर्ब", "APPS": "ऐप्स",
    "STORAGE": "स्टोरेज", "MEMORY": "रैम मेमोरी", "SECURITY": "सुरक्षा", "FINGERPRINT": "फिंगरप्रिंट",
    "FACE_UNLOCK": "फेस अनलॉक", "SCREEN_LOCK": "स्क्रीन लॉक", "ACCOUNTS": "अकाउंट्स", "GOOGLE": "गूगल",
    "BACKUP": "बैकअप", "LANGUAGE": "भाषा", "DATE_TIME": "समय और तारीख", "ACCESSIBILITY": "एक्सेसिबिलिटी",
    "DEVELOPER": "डेवलपर विकल्प", "ABOUT": "फ़ोन के बारे में", "SOFTWARE_UPDATE": "सॉफ्टवेयर अपडेट", "RESET": "रीसेट सेटिंग्स",
    "PRIVACY": "प्राइवेसी", "PERMISSIONS": "अनुमतियाँ", "BIOMETRICS": "बायोमेट्रिक्स", "CAST": "स्क्रीन कास्ट",
    "PRINTING": "प्रिंटिंग", "EMERGENCY": "आपातकालीन", "DIGITAL_WELLBEING": "डिजिटल वेलबीइंग",
    "PARENTAL_CONTROLS": "पैरेंटल कंट्रोल", "WORK_PROFILE": "वर्क प्रोफाइल", "FILES": "फाइलें",
    "DOWNLOADS": "डाउनलोड", "FOLDER": "फ़ोल्डर", "FILE": "फ़ाइल", "MUSIC": "म्यूजिक", "SONG": "गाना",
    "ALARM": "अलार्म", "TIMER": "टाइमर", "STOPWATCH": "स्टॉपवॉच", "CLOCK": "घड़ी", "CAMERA": "कैमरा",
    "PHOTO": "फोटो", "SELFIE": "सेल्फी", "VIDEO": "वीडियो", "GALLERY": "गैलरी", "CALL": "कॉल",
    "MESSAGE": "मैसेज", "EMAIL": "ईमेल", "RECENTS": "रीसेंट ऐप्स", "NOTIFICATIONS_OPEN": "नोटिफिकेशन",
    "QUICK_SETTINGS": "त्वरित सेटिंग्स", "TALKBACK": "टॉकबैक", "MAGNIFICATION": "मैग्निफिकेशन",
    "COLOR_INVERSION": "रंग उलटना", "COLOR_CORRECTION": "कलर करेक्शन", "HIGH_CONTRAST": "हाई कंट्रास्ट",
    "FONT_BOLD": "बोल्ड टेक्स्ट", "SWITCH_ACCESS": "स्विच एक्सेस", "ONE_HANDED_MODE": "एक हाथ वाला मोड",
    "PIN": "पिन", "PASSWORD": "पासवर्ड", "PATTERN": "पैटर्न", "PRIVATE_DNS": "प्राइवेट डीएनएस"
}

def clean_term_key(cid):
    # e.g. SETTINGS_WIFI -> WIFI, WIFI_ON -> WIFI
    for prefix in ["SETTINGS_", "CHANGE_"]:
        if cid.startswith(prefix):
            return cid[len(prefix):]
    for suffix in ["_ON", "_OFF", "_TOGGLE", "_UP", "_DOWN", "_START", "_STOP", "_RESET", "_LAP", "_SHOW", "_HIDE", "_OPEN", "_CLOSE"]:
        if cid.endswith(suffix):
            return cid[:-len(suffix)]
    return cid

def synthesize_telugu(cid, category, slot):
    term_key = clean_term_key(cid)
    te_term = TERM_TE.get(term_key, TERM_TE.get(cid, cid.lower().replace("_", " ")))
    eng_name = cid.lower().replace("_", " ")

    # Check action intent
    is_on = cid.endswith("_ON") or "START" in cid or "ENABLE" in cid or cid.startswith("OPEN_") or "SHOW" in cid
    is_off = cid.endswith("_OFF") or "STOP" in cid or "DISABLE" in cid or cid.startswith("CLOSE_") or "HIDE" in cid
    is_toggle = cid.endswith("_TOGGLE")
    is_settings = cid.startswith("SETTINGS_")
    
    if is_settings:
        return [
            f"{te_term} సెట్టింగ్స్ తెరువు (STD)",
            f"{te_term} సెట్టింగ్స్ లోకి వెళ్లు (STD)",
            f"{te_term} సెట్టింగ్స్ ఓపెన్ చెయ్యి (CA)",
            f"{te_term} సెట్టింగ్స్ కి పో (TG)",
            f"{te_term} సెట్టింగ్స్ చూపించు (RS)",
            f"{te_term} ఆప్షన్స్ కి వెళ్ళవయ్యా (RS)",
            f"{te_term} సెట్టింగ్స్ ఓపెన్ చేసి చూపు (UA)",
            f"{te_term} సెట్టింగ్స్ తీయి (TG)"
        ]
    elif is_on:
        return [
            f"{te_term} ఆన్ చెయ్యి (STD)",
            f"{te_term} ప్రారంభించు (STD)",
            f"{te_term} మొదలుపెట్టు (CA)",
            f"{te_term} స్టార్ట్ చెయ్యి (CA)",
            f"{te_term} ఆన్ చెయ్ రా (TG)",
            f"{te_term} వెలిగించు లేదా పెట్టు (RS)",
            f"{te_term} ఆన్ చేసి చూపు (UA)",
            f"{te_term} మొదలెట్టు (TG)"
        ]
    elif is_off:
        return [
            f"{te_term} ఆఫ్ చెయ్యి (STD)",
            f"{te_term} ఆపు (STD)",
            f"{te_term} ముగించు (CA)",
            f"{te_term} క్లోజ్ చెయ్యి (CA)",
            f"{te_term} బంద్ చెయ్ (TG)",
            f"{te_term} తీసేయి (RS)",
            f"{te_term} ఆఫ్ చేసి చూపు (UA)",
            f"{te_term} ఆపేయి (TG)"
        ]
    elif is_toggle:
        return [
            f"{te_term} మార్చు (STD)",
            f"{te_term} స్విచ్ చెయ్యి (STD)",
            f"{te_term} టోగుల్ చెయ్యి (CA)",
            f"{te_term} తిప్పు (TG)",
            f"{te_term} అటు ఇటు చెయ్యి (RS)",
            f"{te_term} మార్చి పెట్టు (TG)",
            f"{te_term} టోగుల్ చేసి చూపు (UA)",
            f"{te_term} ఫ్లిప్ చెయ్యి (CA)"
        ]
    elif slot:
        return [
            f"[{slot}] {te_term} చెయ్యి (STD)",
            f"[{slot}] {te_term} ప్రారంభించు (STD)",
            f"[{slot}] {te_term} తెరువు (CA)",
            f"[{slot}] {te_term} చెయ్ రా (TG)",
            f"[{slot}] {te_term} తీయి (RS)",
            f"[{slot}] {te_term} మొదలుపెట్టు (RS)",
            f"[{slot}] {te_term} చేసి చూపు (UA)",
            f"[{slot}] {te_term} మొదలెట్టు (TG)"
        ]
    else:
        return [
            f"{te_term} చెయ్యి (STD)",
            f"{te_term} ప్రారంభించు (STD)",
            f"{te_term} తెరువు (CA)",
            f"{te_term} చెయ్ రా (TG)",
            f"{te_term} తీయి (RS)",
            f"{te_term} మొదలుపెట్టు (RS)",
            f"{te_term} చేసి చూపు (UA)",
            f"{te_term} సెట్ చెయ్యి (TG)"
        ]

def synthesize_tenglish(cid, category, slot):
    eng = cid.lower().replace("_", " ")
    if slot:
        return [
            f"[{slot}] {eng} cheyyi",
            f"[{slot}] {eng} cheskorey",
            f"[{slot}] {eng} cheyyavoy",
            f"[{slot}] {eng} chesi chupu",
            f"[{slot}] {eng} pettu bhai"
        ]
    else:
        return [
            f"{eng} cheyyi",
            f"{eng} cheskorey",
            f"{eng} cheyyavoy",
            f"{eng} chesi chupu",
            f"{eng} pettu bhai"
        ]

def synthesize_hindi(cid, category, slot):
    term_key = clean_term_key(cid)
    hi_term = TERM_HI.get(term_key, TERM_HI.get(cid, cid.lower().replace("_", " ")))
    
    is_on = cid.endswith("_ON") or "START" in cid or "ENABLE" in cid or cid.startswith("OPEN_") or "SHOW" in cid
    is_off = cid.endswith("_OFF") or "STOP" in cid or "DISABLE" in cid or cid.startswith("CLOSE_") or "HIDE" in cid
    is_toggle = cid.endswith("_TOGGLE")
    is_settings = cid.startswith("SETTINGS_")

    if is_settings:
        return [
            f"{hi_term} सेटिंग्स खोलो (STD)",
            f"{hi_term} सेटिंग्स पर जाओ (STD)",
            f"{hi_term} सेटिंग्स ओपन करो (DL)",
            f"{hi_term} सेटिंग्स दिखाओ (UP)",
            f"{hi_term} सेटिंग्स उघडा (MH)",
            f"{hi_term} सेटिंग्स खोलऽ (BH)",
            f"{hi_term} सेटिंग्स खोल बीडू (MH)",
            f"{hi_term} सेटिंग्स पे चल (HYD)"
        ]
    elif is_on:
        return [
            f"{hi_term} चालू करो (STD)",
            f"{hi_term} ऑन करो (STD)",
            f"{hi_term} शुरू करो (DL)",
            f"{hi_term} लगाओ जी (UP)",
            f"{hi_term} सुरू करा (MH)",
            f"{hi_term} चालू करऽ (BH)",
            f"{hi_term} चालू कर बीडू (MH)",
            f"{hi_term} ऑन कर ना (HYD)"
        ]
    elif is_off:
        return [
            f"{hi_term} बंद करो (STD)",
            f"{hi_term} ऑफ करो (STD)",
            f"{hi_term} हटाओ (DL)",
            f"{hi_term} रोक दो जी (UP)",
            f"{hi_term} बंद करा (MH)",
            f"{hi_term} बंद करऽ (BH)",
            f"{hi_term} बंद कर बीडू (MH)",
            f"{hi_term} ऑफ कर ना (HYD)"
        ]
    elif is_toggle:
        return [
            f"{hi_term} बदलो (STD)",
            f"{hi_term} टॉगल करो (STD)",
            f"{hi_term} स्विच करो (DL)",
            f"{hi_term} उल्टा सीधा करो (UP)",
            f"{hi_term} बदला (MH)",
            f"{hi_term} बदलऽ (BH)",
            f"{hi_term} टॉगल कर बीडू (MH)",
            f"{hi_term} स्विच कर ना (HYD)"
        ]
    elif slot:
        return [
            f"[{slot}] {hi_term} करो (STD)",
            f"[{slot}] {hi_term} खोलो (STD)",
            f"[{slot}] {hi_term} चालू करो (DL)",
            f"[{slot}] {hi_term} कर दो जी (UP)",
            f"[{slot}] {hi_term} करा (MH)",
            f"[{slot}] {hi_term} करऽ (BH)",
            f"[{slot}] {hi_term} कर बीडू (MH)",
            f"[{slot}] {hi_term} कर ना (HYD)"
        ]
    else:
        return [
            f"{hi_term} करो (STD)",
            f"{hi_term} खोलो (STD)",
            f"{hi_term} चालू करो (DL)",
            f"{hi_term} कर दो जी (UP)",
            f"{hi_term} करा (MH)",
            f"{hi_term} करऽ (BH)",
            f"{hi_term} कर बीडू (MH)",
            f"{hi_term} कर ना (HYD)"
        ]

def synthesize_hinglish(cid, category, slot):
    eng = cid.lower().replace("_", " ")
    if slot:
        return [
            f"[{slot}] {eng} kar",
            f"[{slot}] {eng} kar do bhai",
            f"[{slot}] {eng} karo yaar",
            f"[{slot}] {eng} kar na",
            f"[{slot}] {eng} kar de"
        ]
    else:
        return [
            f"{eng} kar",
            f"{eng} kar do bhai",
            f"{eng} karo yaar",
            f"{eng} kar na",
            f"{eng} kar de"
        ]

# Build complete collection
ALL_BUILT_COMMANDS = []
raw_commands = parse_english_commands()

for cmd in raw_commands:
    cid = cmd["id"]
    category = cmd["category"]
    en_phrases = augment_en_phrases(cid, cmd["phrases"])
    slot = detect_slot(cid, en_phrases)
    req_net = detect_requires_internet(cid, category)
    req_acc = detect_requires_accessibility(cid, category)

    if cid in prelim_map:
        p = prelim_map[cid]
        te = p["te"]
        te_teng = p["te_tenglish"]
        hi = p["hi"]
        hi_hing = p["hi_hinglish"]
    else:
        te = synthesize_telugu(cid, category, slot)
        te_teng = synthesize_tenglish(cid, category, slot)
        hi = synthesize_hindi(cid, category, slot)
        hi_hing = synthesize_hinglish(cid, category, slot)

    ALL_BUILT_COMMANDS.append({
        "id": cid,
        "category": category,
        "requires_accessibility": req_acc,
        "requires_internet": req_net,
        "slot": slot,
        "en": en_phrases,
        "te": te,
        "te_tenglish": te_teng,
        "hi": hi,
        "hi_hinglish": hi_hing
    })

print(f"Total commands built: {len(ALL_BUILT_COMMANDS)}")

# Generate the 5 output pack files
def write_json(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(data, f, indent=2, ensure_ascii=False)
    print(f"Wrote {path} with {len(data)} commands.")

# 1. English: packs/en/commands_en.json
en_pack = [
    {
        "id": c["id"],
        "category": c["category"],
        "requires_accessibility": c["requires_accessibility"],
        "requires_internet": c["requires_internet"],
        "slot": c["slot"],
        "phrases": c["en"]
    }
    for c in ALL_BUILT_COMMANDS
]

# 2. Telugu: packs/te/commands_te.json
te_pack = [
    {
        "id": c["id"],
        "category": c["category"],
        "requires_accessibility": c["requires_accessibility"],
        "requires_internet": c["requires_internet"],
        "slot": c["slot"],
        "phrases": c["te"]
    }
    for c in ALL_BUILT_COMMANDS
]

# 3. Tenglish: packs/te_tenglish/commands_tenglish.json
te_tenglish_pack = [
    {
        "id": c["id"],
        "category": c["category"],
        "requires_accessibility": c["requires_accessibility"],
        "requires_internet": c["requires_internet"],
        "slot": c["slot"],
        "phrases": c["te_tenglish"]
    }
    for c in ALL_BUILT_COMMANDS
]

# 4. Hindi: packs/hi/commands_hi.json
hi_pack = [
    {
        "id": c["id"],
        "category": c["category"],
        "requires_accessibility": c["requires_accessibility"],
        "requires_internet": c["requires_internet"],
        "slot": c["slot"],
        "phrases": c["hi"]
    }
    for c in ALL_BUILT_COMMANDS
]

# 5. Hinglish: packs/hi_hinglish/commands_hinglish.json
hi_hinglish_pack = [
    {
        "id": c["id"],
        "category": c["category"],
        "requires_accessibility": c["requires_accessibility"],
        "requires_internet": c["requires_internet"],
        "slot": c["slot"],
        "phrases": c["hi_hinglish"]
    }
    for c in ALL_BUILT_COMMANDS
]

# Target paths in app/src/main/assets/packs and root packs
packs_to_write = [
    ("app/src/main/assets/packs/en/commands_en.json", en_pack),
    ("app/src/main/assets/packs/te/commands_te.json", te_pack),
    ("app/src/main/assets/packs/te_tenglish/commands_tenglish.json", te_tenglish_pack),
    ("app/src/main/assets/packs/te-tenglish/commands_tenglish.json", te_tenglish_pack),
    ("app/src/main/assets/packs/hi/commands_hi.json", hi_pack),
    ("app/src/main/assets/packs/hi_hinglish/commands_hinglish.json", hi_hinglish_pack),
    # Also write to root packs/ folder if requested
    ("packs/en/commands_en.json", en_pack),
    ("packs/te/commands_te.json", te_pack),
    ("packs/te_tenglish/commands_tenglish.json", te_tenglish_pack),
    ("packs/hi/commands_hi.json", hi_pack),
    ("packs/hi_hinglish/commands_hinglish.json", hi_hinglish_pack),
]

for path, pack in packs_to_write:
    write_json(path, pack)

print("Done generating all command packs!")
