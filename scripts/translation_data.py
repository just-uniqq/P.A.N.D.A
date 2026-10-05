# -*- coding: utf-8 -*-
"""
Language Translation Rules and Dictionaries for Telugu, Tenglish, Hindi, Hinglish.
Provides rich vocabulary covering verbs, nouns, and regional dialect tags.
"""

# Telugu Verbs & Affixes
# Opening/enabling: cheyyi, on cheyyi, start cheyyi, veliginchu, pedayi, teyyi, theruvu, ki vellu
# Closing/disabling: aapu, off cheyyi, band cheyyi, close cheyyi, teeyi, muyinchu
# Increasing: penchu, ekkuva cheyyi, paina cheyyi
# Decreasing: tagginchu, takkuva cheyyi, kinda cheyyi
# Taking/capturing: teyyi, theesi chupu, snap cheyyi
# Navigating: vellu, ki po, ki vello, tirigu

# Hindi Verbs & Affixes
# Opening/enabling: karo, on karo, chalu karo, kholo, shuru karo
# Closing/disabling: band karo, off karo, hatao, bujhao, bund karo
# Increasing: badhao, upar karo, zyada karo, tez karo
# Decreasing: kam karo, neeche karo, dheema karo, ghata do
# Taking/capturing: lo, lao, kheencho, lete hain
# Navigating: jao, pe jao, ki taraf jao, chalo

SEMANTIC_MAP = {
    # CONNECTIVITY
    "WIFI_ON": {
        "te_noun": "వైఫై", "hi_noun": "वाईफाई", "teng_obj": "wifi", "hing_obj": "wifi",
        "action_type": "enable"
    },
    "WIFI_OFF": {
        "te_noun": "వైఫై", "hi_noun": "वाईफाई", "teng_obj": "wifi", "hing_obj": "wifi",
        "action_type": "disable"
    },
    "WIFI_TOGGLE": {
        "te_noun": "వైఫై", "hi_noun": "वाईफाई", "teng_obj": "wifi", "hing_obj": "wifi",
        "action_type": "toggle"
    },
    "BLUETOOTH_ON": {
        "te_noun": "బ్లూటూత్", "hi_noun": "ब्लूटूथ", "teng_obj": "bluetooth", "hing_obj": "bluetooth",
        "action_type": "enable"
    },
    "BLUETOOTH_OFF": {
        "te_noun": "బ్లూటూత్", "hi_noun": "ब्लूटूथ", "teng_obj": "bluetooth", "hing_obj": "bluetooth",
        "action_type": "disable"
    },
    "BLUETOOTH_TOGGLE": {
        "te_noun": "బ్లూటూత్", "hi_noun": "ब्लूटूथ", "teng_obj": "bluetooth", "hing_obj": "bluetooth",
        "action_type": "toggle"
    },
    "MOBILE_DATA_ON": {
        "te_noun": "మొబైల్ డేటా", "hi_noun": "मोबाइल डेटा", "teng_obj": "mobile data", "hing_obj": "mobile data",
        "action_type": "enable"
    },
    "MOBILE_DATA_OFF": {
        "te_noun": "మొబైల్ డేటా", "hi_noun": "मोबाइल डेटा", "teng_obj": "mobile data", "hing_obj": "mobile data",
        "action_type": "disable"
    },
    "MOBILE_DATA_TOGGLE": {
        "te_noun": "మొబైల్ డేటా", "hi_noun": "मोबाइल डेटा", "teng_obj": "mobile data", "hing_obj": "mobile data",
        "action_type": "toggle"
    },
    "AIRPLANE_MODE_ON": {
        "te_noun": "ఏరోప్లేన్ మోడ్", "hi_noun": "एरोप्लेन मोड", "teng_obj": "airplane mode", "hing_obj": "airplane mode",
        "action_type": "enable"
    },
    "AIRPLANE_MODE_OFF": {
        "te_noun": "ఏరోప్లేన్ మోడ్", "hi_noun": "एरोप्लेन मोड", "teng_obj": "airplane mode", "hing_obj": "airplane mode",
        "action_type": "disable"
    },
    "AIRPLANE_MODE_TOGGLE": {
        "te_noun": "ఏరోప్లేన్ మోడ్", "hi_noun": "एरोप्लेन मोड", "teng_obj": "airplane mode", "hing_obj": "airplane mode",
        "action_type": "toggle"
    },
    "HOTSPOT_ON": {
        "te_noun": "హాట్‌స్పాట్", "hi_noun": "हॉटस्पॉट", "teng_obj": "hotspot", "hing_obj": "hotspot",
        "action_type": "enable"
    },
    "HOTSPOT_OFF": {
        "te_noun": "హాట్‌స్పాట్", "hi_noun": "हॉटस्पॉट", "teng_obj": "hotspot", "hing_obj": "hotspot",
        "action_type": "disable"
    },
    "HOTSPOT_TOGGLE": {
        "te_noun": "హాట్‌స్పాట్", "hi_noun": "हॉटस्पॉट", "teng_obj": "hotspot", "hing_obj": "hotspot",
        "action_type": "toggle"
    },
    "NFC_ON": {
        "te_noun": "ఎన్ఎఫ్సి", "hi_noun": "एनएफसी", "teng_obj": "nfc", "hing_obj": "nfc",
        "action_type": "enable"
    },
    "NFC_OFF": {
        "te_noun": "ఎన్ఎఫ్సి", "hi_noun": "एनएफसी", "teng_obj": "nfc", "hing_obj": "nfc",
        "action_type": "disable"
    },
    "NFC_TOGGLE": {
        "te_noun": "ఎన్ఎఫ్సి", "hi_noun": "एनएफसी", "teng_obj": "nfc", "hing_obj": "nfc",
        "action_type": "toggle"
    },
    "LOCATION_ON": {
        "te_noun": "లొకేషన్", "hi_noun": "लोकेशन", "teng_obj": "location", "hing_obj": "location",
        "action_type": "enable"
    },
    "LOCATION_OFF": {
        "te_noun": "లొకేషన్", "hi_noun": "लोकेशन", "teng_obj": "location", "hing_obj": "location",
        "action_type": "disable"
    },
    "LOCATION_TOGGLE": {
        "te_noun": "లొకేషన్", "hi_noun": "लोकेशन", "teng_obj": "location", "hing_obj": "location",
        "action_type": "toggle"
    },
    "VPN_ON": {
        "te_noun": "విపిఎన్", "hi_noun": "वीपीएन", "teng_obj": "vpn", "hing_obj": "vpn",
        "action_type": "enable"
    },
    "VPN_OFF": {
        "te_noun": "విపిఎన్", "hi_noun": "वीपीएन", "teng_obj": "vpn", "hing_obj": "vpn",
        "action_type": "disable"
    },
    "USB_TETHERING_ON": {
        "te_noun": "యుఎస్బి టెథరింగ్", "hi_noun": "यूएसबी टेदरिंग", "teng_obj": "usb tethering", "hing_obj": "usb tethering",
        "action_type": "enable"
    },
    "USB_TETHERING_OFF": {
        "te_noun": "యుఎస్బి టెథరింగ్", "hi_noun": "यूएसबी टेदरिंग", "teng_obj": "usb tethering", "hing_obj": "usb tethering",
        "action_type": "disable"
    },
    "BLUETOOTH_TETHERING_ON": {
        "te_noun": "బ్లూటూత్ టెథరింగ్", "hi_noun": "ब्लूटूथ टेदरिंग", "teng_obj": "bluetooth tethering", "hing_obj": "bluetooth tethering",
        "action_type": "enable"
    },
    "BLUETOOTH_TETHERING_OFF": {
        "te_noun": "బ్లూటూత్ టెథరింగ్", "hi_noun": "ब्लूटूथ टेदरिंग", "teng_obj": "bluetooth tethering", "hing_obj": "bluetooth tethering",
        "action_type": "disable"
    },
    "WIFI_DIRECT_ON": {
        "te_noun": "వైఫై డైరెక్ట్", "hi_noun": "वाईफाई डायरेक्ट", "teng_obj": "wifi direct", "hing_obj": "wifi direct",
        "action_type": "enable"
    },
    "WIFI_DIRECT_OFF": {
        "te_noun": "వైఫై డైరెక్ట్", "hi_noun": "वाईफाई डायरेक्ट", "teng_obj": "wifi direct", "hing_obj": "wifi direct",
        "action_type": "disable"
    },
    "SYNC_ON": {
        "te_noun": "సింక్", "hi_noun": "सिंक", "teng_obj": "sync", "hing_obj": "sync",
        "action_type": "enable"
    },
    "SYNC_OFF": {
        "te_noun": "సింక్", "hi_noun": "सिंक", "teng_obj": "sync", "hing_obj": "sync",
        "action_type": "disable"
    }
}
