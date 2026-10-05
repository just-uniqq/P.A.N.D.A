# -*- coding: utf-8 -*-
"""
P.A.N.D.A Complete Command Pack Generator
Generates:
  - packs/en/commands_en.json
  - packs/te/commands_te.json
  - packs/te_tenglish/commands_tenglish.json
  - packs/hi/commands_hi.json
  - packs/hi_hinglish/commands_hinglish.json

Schema per entry:
{
  "id": "COMMAND_ID",
  "category": "category name",
  "requires_accessibility": bool,
  "requires_internet": bool,
  "slot": str or None,
  "phrases": [str, ...]
}
"""

import json
import os
import re

COMMAND_DEFINITIONS = [
    # FLASHLIGHT
    {
        "id": "FLASHLIGHT_ON",
        "category": "FLASHLIGHT",
        "requires_accessibility": False,
        "requires_internet": False,
        "slot": None,
        "en": [
            "flashlight on", "turn on flashlight", "torch on", "turn on torch",
            "flash on", "light on", "switch on torch", "switch on flashlight",
            "open flashlight", "flashlight please", "torch please",
            "put the flashlight on", "can you turn on the torch",
            "switch the light on", "torch on please", "lights on",
            "turn the flashlight on", "turn the torch on",
            "hey turn on the torch", "enable flashlight", "enable torch"
        ],
        "te": [
            "టార్చ్ ఆన్ చెయ్యి (STD)", "లైట్ ఆన్ చెయ్యి (STD)", "టార్చ్ వెలిగించు (CA)",
            "లైట్ వెలిగించు (CA)", "టార్చ్ పెట్టవయ్యా (RS)", "లైట్ ఏయి రా (TG)",
            "టార్చ్ పెట్టు రా (TG)", "టార్చ్ ఆన్ చేసి చూపు (UA)", "వెలుగు పెట్టు (CA)",
            "లైట్ ఆన్ చేయ్ (STD)"
        ],
        "te_tenglish": [
            "torch on cheyyi", "flashlight on cheskorey", "torch on cheyyavoy",
            "light on chesi chupu", "torch switch on cheyyi bhai", "flashlight on chey"
        ],
        "hi": [
            "टॉर्च ऑन करो (STD)", "फ्लैशलाइट जलाओ (STD)", "टॉर्च चालू करो (DL)",
            "लाइट ऑन कर दे (DL)", "टॉर्च लगाओ जी (UP)", "टॉर्च चालू करा (MH)",
            "बत्ती जलाओ (BH)", "टॉर्च ऑन कर बीडू (MH)", "टॉर्च जला (HYD)", "लाइट चालू करो (STD)"
        ],
        "hi_hinglish": [
            "torch on kar", "flashlight on kar do bhai", "torch on karo yaar",
            "light switch on kar na", "flashlight on kar de"
        ]
    },
    {
        "id": "FLASHLIGHT_OFF",
        "category": "FLASHLIGHT",
        "requires_accessibility": False,
        "requires_internet": False,
        "slot": None,
        "en": [
            "flashlight off", "turn off flashlight", "torch off", "turn off torch",
            "flash off", "light off", "switch off torch", "switch off flashlight",
            "close flashlight", "torch off please", "put the flashlight off",
            "turn the torch off", "switch the light off", "lights off",
            "turn the flashlight off", "disable flashlight", "disable torch",
            "hey turn off the torch"
        ],
        "te": [
            "టార్చ్ ఆఫ్ చెయ్యి (STD)", "లైట్ ఆఫ్ చెయ్యి (STD)", "టార్చ్ ఆపేయి (CA)",
            "లైట్ ఆర్పేయి (CA)", "టార్చ్ బంద్ చెయ్ (TG)", "లైట్ బంద్ చెయ్యి (TG)",
            "టార్చ్ తీసేయి (RS)", "లైట్ ఆఫ్ చేసి చూపు (UA)", "టార్చ్ ముగించు (RS)"
        ],
        "te_tenglish": [
            "torch off cheyyi", "flashlight off cheskorey", "torch off cheyyavoy",
            "light off chesi chupu", "torch switch off cheyyi bhai", "flashlight close chey"
        ],
        "hi": [
            "टॉर्च बंद करो (STD)", "फ्लैशलाइट बुझाओ (STD)", "टॉर्च ऑफ करो (DL)",
            "लाइट बंद कर दे (DL)", "टॉर्च बुझा दो जी (UP)", "टॉर्च बंद करा (MH)",
            "बत्ती बुझाओ (BH)", "टॉर्च ऑफ कर बीडू (MH)", "टॉर्च बंद कर ना (HYD)"
        ],
        "hi_hinglish": [
            "torch off kar", "flashlight off kar do bhai", "torch off karo yaar",
            "light switch off kar na", "flashlight close kar de"
        ]
    },
    {
        "id": "FLASHLIGHT_TOGGLE",
        "category": "FLASHLIGHT",
        "requires_accessibility": False,
        "requires_internet": False,
        "slot": None,
        "en": [
            "toggle flashlight", "toggle torch", "flashlight toggle",
            "switch flashlight", "flip the flashlight", "flip the torch"
        ],
        "te": [
            "టార్చ్ మార్చు (STD)", "లైట్ మార్చు (CA)", "టార్చ్ తిప్పు (TG)",
            "టార్చ్ అటు ఇటు చెయ్ (RS)", "లైట్ టోగుల్ చెయ్యి (UA)", "టార్చ్ స్విచ్ చెయ్యి (STD)",
            "లైట్ మార్చి పెట్టు (TG)", "టార్చ్ ఫ్లిప్ చెయ్ (CA)"
        ],
        "te_tenglish": [
            "flashlight toggle cheyyi", "torch toggle cheskorey", "torch flip cheyyavoy",
            "flashlight switch chesi chupu", "torch toggle cheyyi bhai"
        ],
        "hi": [
            "टॉर्च टॉगल करो (STD)", "फ्लैशलाइट बदलो (STD)", "टॉर्च स्विच करो (DL)",
            "लाइट पलटो (UP)", "टॉर्च फ्लिप करा (MH)", "बत्ती बदलो (BH)",
            "टॉर्च टॉगल कर बीडू (MH)", "टॉर्च उल्टा सीधा करो (DL)"
        ],
        "hi_hinglish": [
            "torch toggle kar", "flashlight toggle kar do bhai", "torch switch karo yaar",
            "torch flip kar na", "flashlight toggle kar de"
        ]
    },

    # VOLUME
    {
        "id": "VOLUME_UP",
        "category": "VOLUME",
        "requires_accessibility": False,
        "requires_internet": False,
        "slot": None,
        "en": [
            "volume up", "increase volume", "raise volume", "louder", "turn it up",
            "volume high", "sound up", "make it louder", "volume increase",
            "turn up the volume", "increase the sound", "raise the sound",
            "volume up please", "sound louder", "make the volume higher",
            "turn the volume up", "more volume", "higher volume",
            "can you raise the volume", "crank up the volume"
        ],
        "te": [
            "వాల్యూమ్ పెంచు (STD)", "సౌండ్ పెంచు (STD)", "వాల్యూమ్ ఎక్కువా చెయ్యి (CA)",
            "సౌండ్ పెద్దగా చెయ్ (TG)", "వాల్యూమ్ పైన చెయ్యి (RS)", "ఆవాజ్ పెంచు (TG)",
            "సౌండ్ ఎక్కువ పెట్టు (UA)", "వాల్యూమ్ పైకి అను (RS)", "ధ్వని పెంచు (STD)"
        ],
        "te_tenglish": [
            "volume up cheyyi", "sound increase cheskorey", "volume raise cheyyavoy",
            "sound louder chesi chupu", "volume penchu bhai", "volume turn up chey"
        ],
        "hi": [
            "वॉल्यूम बढ़ाओ (STD)", "आवाज बढ़ाओ (STD)", "साउंड तेज करो (DL)",
            "वॉल्यूम ऊपर करो (UP)", "आवाज जोर से करा (MH)", "आवाज तेज करा (MH)",
            "आवाज बढ़ाई दो (BH)", "साउंड बढ़ा बीडू (MH)", "आवाज ऊंची करो (HYD)", "वॉल्यूम तेज कर (DL)"
        ],
        "hi_hinglish": [
            "volume up kar", "sound increase kar do bhai", "volume badhao yaar",
            "volume louder kar na", "sound up kar de"
        ]
    },
    {
        "id": "VOLUME_DOWN",
        "category": "VOLUME",
        "requires_accessibility": False,
        "requires_internet": False,
        "slot": None,
        "en": [
            "volume down", "decrease volume", "lower volume", "quieter", "turn it down",
            "volume low", "sound down", "make it quieter", "volume decrease",
            "turn down the volume", "decrease the sound", "lower the sound",
            "volume down please", "sound softer", "make the volume lower",
            "turn the volume down", "less volume", "lower the volume"
        ],
        "te": [
            "వాల్యూమ్ తగ్గించు (STD)", "సౌండ్ తగ్గించు (STD)", "వాల్యూమ్ తక్కువ చెయ్యి (CA)",
            "సౌండ్ చిన్నగా చెయ్ (TG)", "వాల్యూమ్ కింద చెయ్యి (RS)", "ఆవాజ్ దించు (TG)",
            "సౌండ్ తక్కువ పెట్టు (UA)", "వాల్యూమ్ కిందకి అను (RS)", "ధ్వని తగ్గించు (STD)"
        ],
        "te_tenglish": [
            "volume down cheyyi", "sound decrease cheskorey", "volume lower cheyyavoy",
            "sound quieter chesi chupu", "volume tagginchu bhai", "volume turn down chey"
        ],
        "hi": [
            "वॉल्यूम कम करो (STD)", "आवाज कम करो (STD)", "साउंड धीमा करो (DL)",
            "वॉल्यूम नीचे करो (UP)", "आवाज कमी करा (MH)", "आवाज धीमी करा (MH)",
            "आवाज घटाई दो (BH)", "साउंड कम कर बीडू (MH)", "आवाज धीमी कर ना (HYD)", "वॉल्यूम घटाओ (STD)"
        ],
        "hi_hinglish": [
            "volume down kar", "sound decrease kar do bhai", "volume kam karo yaar",
            "volume quieter kar na", "sound down kar de"
        ]
    },
    {
        "id": "VOLUME_MAX",
        "category": "VOLUME",
        "requires_accessibility": False,
        "requires_internet": False,
        "slot": None,
        "en": [
            "max volume", "maximum volume", "full volume", "volume full",
            "volume to max", "turn volume to maximum", "loudest volume",
            "volume hundred percent", "blast the volume"
        ],
        "te": [
            "పూర్తి వాల్యూమ్ పెట్టు (STD)", "ఫుల్ సౌండ్ పెట్టు (STD)", "వాల్యూమ్ మాక్స్ చెయ్యి (CA)",
            "సౌండ్ మొత్తం పెంచు (TG)", "ఫుల్ వాల్యూమ్ ఇయ్యి (RS)", "గరిష్ట ధ్వని పెట్టు (STD)",
            "సౌండ్ బ్లాస్ట్ చెయ్యి (TG)", "వాల్యూమ్ అంతా పెట్టు (UA)"
        ],
        "te_tenglish": [
            "max volume cheyyi", "full sound cheskorey", "volume max cheyyavoy",
            "blast volume chesi chupu", "volume full cheyyi bhai"
        ],
        "hi": [
            "पूरी आवाज करो (STD)", "फुल वॉल्यूम करो (STD)", "मैक्सिमम वॉल्यूम करो (DL)",
            "आवाज पूरी तेज करो (UP)", "पूर्ण आवाज करा (MH)", "आवाज पूरा बढ़ाओ (BH)",
            "फुल साउंड कर बीडू (MH)", "वॉल्यूम एकदम फुल कर (HYD)"
        ],
        "hi_hinglish": [
            "max volume kar", "volume full kar do bhai", "full volume karo yaar",
            "volume blast kar na", "sound full kar de"
        ]
    },
    {
        "id": "VOLUME_MIN",
        "category": "VOLUME",
        "requires_accessibility": False,
        "requires_internet": False,
        "slot": None,
        "en": [
            "minimum volume", "volume zero", "volume to minimum",
            "lowest volume", "volume to zero", "no volume"
        ],
        "te": [
            "కనిష్ట వాల్యూమ్ పెట్టు (STD)", "వాల్యూమ్ జీరో చెయ్యి (STD)", "సౌండ్ మొత్తం దించు (TG)",
            "వాల్యూమ్ కనిష్టంగా ఉంచు (CA)", "సౌండ్ తీసేయి (RS)", "వాల్యూమ్ సున్నా చెయ్ (UA)",
            "ఆవాజ్ బంద్ పెట్టు (TG)", "అతి తక్కువ ధ్వని పెట్టు (STD)"
        ],
        "te_tenglish": [
            "minimum volume cheyyi", "volume zero cheskorey", "volume min cheyyavoy",
            "lowest volume chesi chupu", "volume zero cheyyi bhai"
        ],
        "hi": [
            "न्यूनतम वॉल्यूम करो (STD)", "वॉल्यूम जीरो करो (STD)", "आवाज एकदम कम करो (DL)",
            "वॉल्यूम शून्य कर दो (UP)", "कमीतकमी आवाज करा (MH)", "आवाज सुन्ना करा (BH)",
            "आवाज जीरो कर बीडू (MH)", "वॉल्यूम मिनिमम कर ना (HYD)"
        ],
        "hi_hinglish": [
            "minimum volume kar", "volume zero kar do bhai", "volume min karo yaar",
            "sound zero kar na", "lowest volume kar de"
        ]
    },
    {
        "id": "VOLUME_MEDIA_UP",
        "category": "VOLUME",
        "requires_accessibility": False,
        "requires_internet": False,
        "slot": None,
        "en": [
            "media volume up", "increase media volume", "music louder",
            "raise media volume", "music volume up"
        ],
        "te": [
            "మీడియా వాల్యూమ్ పెంచు (STD)", "పాటల సౌండ్ పెంచు (STD)", "మ్యూజిక్ సౌండ్ ఎక్కువా చెయ్యి (CA)",
            "మీడియా సౌండ్ పెద్దగా చెయ్ (TG)", "సాంగ్స్ వాల్యూమ్ పెంచు (RS)", "సంగీతం ధ్వని పెంచు (STD)",
            "మ్యూజిక్ వాల్యూమ్ పైన చెయ్యి (UA)", "పాటల ఆవాజ్ పెంచు (TG)"
        ],
        "te_tenglish": [
            "media volume up cheyyi", "music louder cheskorey", "media volume raise cheyyavoy",
            "music volume up chesi chupu", "media sound penchu bhai"
        ],
        "hi": [
            "मीडिया वॉल्यूम बढ़ाओ (STD)", "गानों की आवाज बढ़ाओ (STD)", "म्यूजिक तेज करो (DL)",
            "मीडिया आवाज तेज करा (MH)", "गाने की आवाज बढ़ाओ (UP)", "म्यूजिक साउंड तेज कर (BH)",
            "मीडिया आवाज बढ़ा बीडू (MH)", "म्यूजिक वॉल्यूम तेज कर ना (HYD)"
        ],
        "hi_hinglish": [
            "media volume up kar", "music louder kar do bhai", "media sound badhao yaar",
            "music volume increase kar na", "media sound up kar de"
        ]
    },
    {
        "id": "VOLUME_MEDIA_DOWN",
        "category": "VOLUME",
        "requires_accessibility": False,
        "requires_internet": False,
        "slot": None,
        "en": [
            "media volume down", "decrease media volume", "music quieter",
            "lower media volume", "music volume down"
        ],
        "te": [
            "మీడియా వాల్యూమ్ తగ్గించు (STD)", "పాటల సౌండ్ తగ్గించు (STD)", "మ్యూజిక్ సౌండ్ తక్కువ చెయ్యి (CA)",
            "మీడియా సౌండ్ చిన్నగా చెయ్ (TG)", "సాంగ్స్ వాల్యూమ్ దించు (RS)", "సంగీతం ధ్వని తగ్గించు (STD)",
            "మ్యూజిక్ వాల్యూమ్ కింద చెయ్యి (UA)", "పాటల ఆవాజ్ తగ్గించు (TG)"
        ],
        "te_tenglish": [
            "media volume down cheyyi", "music quieter cheskorey", "media volume lower cheyyavoy",
            "music volume down chesi chupu", "media sound tagginchu bhai"
        ],
        "hi": [
            "मीडिया वॉल्यूम कम करो (STD)", "गानों की आवाज कम करो (STD)", "म्यूजिक धीमा करो (DL)",
            "मीडिया आवाज कमी करा (MH)", "गाने की आवाज घटाओ (UP)", "म्यूजिक साउंड कम कर (BH)",
            "मीडिया आवाज घटा बीडू (MH)", "म्यूजिक वॉल्यूम धीमा कर ना (HYD)"
        ],
        "hi_hinglish": [
            "media volume down kar", "music quieter kar do bhai", "media sound kam karo yaar",
            "music volume decrease kar na", "media sound down kar de"
        ]
    },
    {
        "id": "VOLUME_RING_UP",
        "category": "VOLUME",
        "requires_accessibility": False,
        "requires_internet": False,
        "slot": None,
        "en": [
            "ringtone louder", "ring volume up", "increase ring volume",
            "raise ringtone volume", "ringer louder"
        ],
        "te": [
            "రింగ్‌టోన్ సౌండ్ పెంచు (STD)", "రింగ్ వాల్యూమ్ పెంచు (STD)", "ఫోన్ రింగ్ పెద్దగా చెయ్ (TG)",
            "రింగ్ వాల్యూమ్ ఎక్కువా చెయ్యి (CA)", "రింగ్‌టోన్ పైకి చెయ్యి (RS)", "రింగర్ సౌండ్ పెంచు (UA)",
            "ఫోన్ సౌండ్ పెంచు (TG)", "రింగ్ శబ్దం పెంచు (STD)"
        ],
        "te_tenglish": [
            "ring volume up cheyyi", "ringtone louder cheskorey", "ring volume increase cheyyavoy",
            "ringer louder chesi chupu", "ringtone penchu bhai"
        ],
        "hi": [
            "रिंगटोन वॉल्यूम बढ़ाओ (STD)", "रिंगटोन की आवाज बढ़ाओ (STD)", "रिंगर तेज करो (DL)",
            "फोन की घंटी तेज करो (UP)", "रिंगटोन आवाज वाढवा (MH)", "घंटी के आवाज बढ़ाओ (BH)",
            "रिंगटोन साउंड बढ़ा बीडू (MH)", "रिंग वॉल्यूम तेज कर ना (HYD)"
        ],
        "hi_hinglish": [
            "ring volume up kar", "ringtone louder kar do bhai", "ringtone volume badhao yaar",
            "ring volume increase kar na", "ringer sound up kar de"
        ]
    },
    {
        "id": "VOLUME_RING_DOWN",
        "category": "VOLUME",
        "requires_accessibility": False,
        "requires_internet": False,
        "slot": None,
        "en": [
            "ringtone quieter", "ring volume down", "decrease ring volume",
            "lower ringtone volume", "ringer quieter"
        ],
        "te": [
            "రింగ్‌టోన్ సౌండ్ తగ్గించు (STD)", "రింగ్ వాల్యూమ్ తగ్గించు (STD)", "ఫోన్ రింగ్ చిన్నగా చెయ్ (TG)",
            "రింగ్ వాల్యూమ్ తక్కువ చెయ్యి (CA)", "రింగ్‌టోన్ దించు (RS)", "రింగర్ సౌండ్ దించు (UA)",
            "ఫోన్ సౌండ్ తగ్గించు (TG)", "రింగ్ శబ్దం తగ్గించు (STD)"
        ],
        "te_tenglish": [
            "ring volume down cheyyi", "ringtone quieter cheskorey", "ring volume decrease cheyyavoy",
            "ringer lower chesi chupu", "ringtone tagginchu bhai"
        ],
        "hi": [
            "रिंगटोन वॉल्यूम कम करो (STD)", "रिंगटोन की आवाज कम करो (STD)", "रिंगर धीमा करो (DL)",
            "फोन की घंटी धीमी करो (UP)", "रिंगटोन आवाज कमी करा (MH)", "घंटी के आवाज घटाओ (BH)",
            "रिंगटोन साउंड घटा बीडू (MH)", "रिंग वॉल्यूम धीमा कर ना (HYD)"
        ],
        "hi_hinglish": [
            "ring volume down kar", "ringtone quieter kar do bhai", "ringtone volume kam karo yaar",
            "ring volume decrease kar na", "ringer sound down kar de"
        ]
    },
    {
        "id": "VOLUME_ALARM_UP",
        "category": "VOLUME",
        "requires_accessibility": False,
        "requires_internet": False,
        "slot": None,
        "en": [
            "alarm louder", "alarm volume up", "increase alarm volume",
            "raise alarm volume", "alarm volume higher"
        ],
        "te": [
            "అలారం వాల్యూమ్ పెంచు (STD)", "అలారం సౌండ్ పెంచు (STD)", "అలారం పెద్దగా చెయ్ (TG)",
            "అలారం సౌండ్ ఎక్కువా చెయ్యి (CA)", "అలారం పైకి పెట్టు (RS)", "అలారం ఆవాజ్ పెంచు (TG)",
            "అలారం ధ్వని పెంచు (STD)", "అలారం సౌండ్ పైన చెయ్యి (UA)"
        ],
        "te_tenglish": [
            "alarm volume up cheyyi", "alarm louder cheskorey", "alarm volume increase cheyyavoy",
            "alarm volume higher chesi chupu", "alarm penchu bhai"
        ],
        "hi": [
            "अलार्म वॉल्यूम बढ़ाओ (STD)", "अलार्म की आवाज बढ़ाओ (STD)", "अलार्म तेज करो (DL)",
            "अलार्म आवाज तेज करा (MH)", "अलार्म के आवाज बढ़ाओ (BH)", "अलार्म तेज कर दो (UP)",
            "अलार्म साउंड बढ़ा बीडू (MH)", "अलार्म वॉल्यूम तेज कर ना (HYD)"
        ],
        "hi_hinglish": [
            "alarm volume up kar", "alarm louder kar do bhai", "alarm volume badhao yaar",
            "alarm sound increase kar na", "alarm sound up kar de"
        ]
    },
    {
        "id": "VOLUME_ALARM_DOWN",
        "category": "VOLUME",
        "requires_accessibility": False,
        "requires_internet": False,
        "slot": None,
        "en": [
            "alarm quieter", "alarm volume down", "decrease alarm volume",
            "lower alarm volume", "alarm volume lower"
        ],
        "te": [
            "అలారం వాల్యూమ్ తగ్గించు (STD)", "అలారం సౌండ్ తగ్గించు (STD)", "అలారం చిన్నగా చెయ్ (TG)",
            "అలారం సౌండ్ తక్కువ చెయ్యి (CA)", "అలారం దించు (RS)", "అలారం ఆవాజ్ తగ్గించు (TG)",
            "అలారం ధ్వని తగ్గించు (STD)", "అలారం సౌండ్ కింద చెయ్యి (UA)"
        ],
        "te_tenglish": [
            "alarm volume down cheyyi", "alarm quieter cheskorey", "alarm volume decrease cheyyavoy",
            "alarm volume lower chesi chupu", "alarm tagginchu bhai"
        ],
        "hi": [
            "अलार्म वॉल्यूम कम करो (STD)", "अलार्म की आवाज कम करो (STD)", "अलार्म धीमा करो (DL)",
            "अलार्म आवाज कमी करा (MH)", "अलार्म के आवाज घटाओ (BH)", "अलार्म धीमा कर दो (UP)",
            "अलार्म साउंड घटा बीडू (MH)", "अलार्म वॉल्यूम धीमा कर ना (HYD)"
        ],
        "hi_hinglish": [
            "alarm volume down kar", "alarm quieter kar do bhai", "alarm volume kam karo yaar",
            "alarm sound decrease kar na", "alarm sound down kar de"
        ]
    },
    {
        "id": "VOLUME_NOTIFICATION_UP",
        "category": "VOLUME",
        "requires_accessibility": False,
        "requires_internet": False,
        "slot": None,
        "en": [
            "notification volume up", "increase notification volume",
            "notification louder", "raise notification volume"
        ],
        "te": [
            "నోటిఫికేషన్ వాల్యూమ్ పెంచు (STD)", "నోటిఫికేషన్ సౌండ్ పెంచు (STD)", "మెసేజ్ సౌండ్ పెద్దగా చెయ్ (TG)",
            "నోటిఫికేషన్ సౌండ్ ఎక్కువా చెయ్యి (CA)", "నోటిఫికేషన్ పైకి పెట్టు (RS)", "నోటిఫికేషన్ ఆవాజ్ పెంచు (TG)",
            "నోటిఫికేషన్ ధ్వని పెంచు (STD)", "నోటిఫికేషన్ సౌండ్ పైన చెయ్యి (UA)"
        ],
        "te_tenglish": [
            "notification volume up cheyyi", "notification louder cheskorey", "notification volume increase cheyyavoy",
            "notification louder chesi chupu", "notification sound penchu bhai"
        ],
        "hi": [
            "नोटिफिकेशन वॉल्यूम बढ़ाओ (STD)", "नोटिफिकेशन की आवाज बढ़ाओ (STD)", "नोटिफिकेशन तेज करो (DL)",
            "नोटिफिकेशन आवाज वाढवा (MH)", "नोटिफिकेशन के आवाज बढ़ाओ (BH)", "नोटिफिकेशन तेज कर दो (UP)",
            "नोटिफिकेशन साउंड बढ़ा बीडू (MH)", "नोटिफिकेशन वॉल्यूम तेज कर ना (HYD)"
        ],
        "hi_hinglish": [
            "notification volume up kar", "notification louder kar do bhai", "notification volume badhao yaar",
            "notification sound increase kar na", "notification sound up kar de"
        ]
    },
    {
        "id": "VOLUME_NOTIFICATION_DOWN",
        "category": "VOLUME",
        "requires_accessibility": False,
        "requires_internet": False,
        "slot": None,
        "en": [
            "notification volume down", "decrease notification volume",
            "notification quieter", "lower notification volume"
        ],
        "te": [
            "నోటిఫికేషన్ వాల్యూమ్ తగ్గించు (STD)", "నోటిఫికేషన్ సౌండ్ తగ్గించు (STD)", "మెసేజ్ సౌండ్ చిన్నగా చెయ్ (TG)",
            "నోటిఫికేషన్ సౌండ్ తక్కువ చెయ్యి (CA)", "నోటిఫికేషన్ దించు (RS)", "నోటిఫికేషన్ ఆవాజ్ తగ్గించు (TG)",
            "నోటిఫికేషన్ ధ్వని తగ్గించు (STD)", "నోటిఫికేషన్ సౌండ్ కింద చెయ్యి (UA)"
        ],
        "te_tenglish": [
            "notification volume down cheyyi", "notification quieter cheskorey", "notification volume decrease cheyyavoy",
            "notification lower chesi chupu", "notification sound tagginchu bhai"
        ],
        "hi": [
            "नोटिफिकेशन वॉल्यूम कम करो (STD)", "नोटिफिकेशन की आवाज कम करो (STD)", "नोटिफिकेशन धीमा करो (DL)",
            "नोटिफिकेशन आवाज कमी करा (MH)", "नोटिफिकेशन के आवाज घटाओ (BH)", "नोटिफिकेशन धीमा कर दो (UP)",
            "नोटिफिकेशन साउंड घटा बीडू (MH)", "नोटिफिकेशन वॉल्यूम धीमा कर ना (HYD)"
        ],
        "hi_hinglish": [
            "notification volume down kar", "notification quieter kar do bhai", "notification volume kam karo yaar",
            "notification sound decrease kar na", "notification sound down kar de"
        ]
    },
    {
        "id": "VOLUME_CALL_UP",
        "category": "VOLUME",
        "requires_accessibility": False,
        "requires_internet": False,
        "slot": None,
        "en": [
            "call volume up", "increase call volume", "earpiece louder",
            "raise call volume", "in call volume up"
        ],
        "te": [
            "కాల్ వాల్యూమ్ పెంచు (STD)", "కాల్ సౌండ్ పెంచు (STD)", "ఫోన్ మాట్లాడే సౌండ్ పెద్దగా చెయ్ (TG)",
            "కాల్ సౌండ్ ఎక్కువా చెయ్యి (CA)", "ఇయర్ పీస్ సౌండ్ పెంచు (RS)", "కాల్ ఆవాజ్ పెంచు (TG)",
            "కాల్ ధ్వని పెంచు (STD)", "కాల్ సౌండ్ పైన చెయ్యి (UA)"
        ],
        "te_tenglish": [
            "call volume up cheyyi", "call volume increase cheskorey", "earpiece louder cheyyavoy",
            "call volume higher chesi chupu", "call sound penchu bhai"
        ],
        "hi": [
            "कॉल वॉल्यूम बढ़ाओ (STD)", "कॉल की आवाज बढ़ाओ (STD)", "कॉल आवाज तेज करो (DL)",
            "कॉल आवाज वाढवा (MH)", "कॉल के आवाज बढ़ाओ (BH)", "कॉल आवाज तेज कर दो (UP)",
            "कॉल साउंड बढ़ा बीडू (MH)", "कॉल वॉल्यूम तेज कर ना (HYD)"
        ],
        "hi_hinglish": [
            "call volume up kar", "call louder kar do bhai", "call volume badhao yaar",
            "earpiece volume increase kar na", "call sound up kar de"
        ]
    },
    {
        "id": "VOLUME_CALL_DOWN",
        "category": "VOLUME",
        "requires_accessibility": False,
        "requires_internet": False,
        "slot": None,
        "en": [
            "call volume down", "decrease call volume", "earpiece quieter",
            "lower call volume", "in call volume down"
        ],
        "te": [
            "కాల్ వాల్యూమ్ తగ్గించు (STD)", "కాల్ సౌండ్ తగ్గించు (STD)", "ఫోన్ మాట్లాడే సౌండ్ చిన్నగా చెయ్ (TG)",
            "కాల్ సౌండ్ తక్కువ చెయ్యి (CA)", "ఇయర్ పీస్ సౌండ్ దించు (RS)", "కాల్ ఆవాజ్ తగ్గించు (TG)",
            "కాల్ ధ్వని తగ్గించు (STD)", "కాల్ సౌండ్ కింద చెయ్యి (UA)"
        ],
        "te_tenglish": [
            "call volume down cheyyi", "call volume decrease cheskorey", "earpiece quieter cheyyavoy",
            "call volume lower chesi chupu", "call sound tagginchu bhai"
        ],
        "hi": [
            "कॉल वॉल्यूम कम करो (STD)", "कॉल की आवाज कम करो (STD)", "कॉल आवाज धीमी करो (DL)",
            "कॉल आवाज कमी करा (MH)", "कॉल के आवाज घटाओ (BH)", "कॉल आवाज धीमी कर दो (UP)",
            "कॉल साउंड घटा बीडू (MH)", "कॉल वॉल्यूम धीमा कर ना (HYD)"
        ],
        "hi_hinglish": [
            "call volume down kar", "call quieter kar do bhai", "call volume kam karo yaar",
            "earpiece volume decrease kar na", "call sound down kar de"
        ]
    },
    {
        "id": "MUTE",
        "category": "VOLUME",
        "requires_accessibility": False,
        "requires_internet": False,
        "slot": None,
        "en": [
            "mute", "mute the phone", "silent mode", "silence", "sound off",
            "go silent", "turn off sound", "mute please", "put it on silent",
            "silent the phone", "turn the sound off", "keep it silent",
            "enable silent mode", "phone on silent"
        ],
        "te": [
            "మ్యూట్ చెయ్యి (STD)", "ఫోన్ సైలెంట్‌లో పెట్టు (STD)", "సౌండ్ బంద్ చెయ్ (TG)",
            "సైలెంట్ మోడ్ ఆన్ చెయ్యి (CA)", "సౌండ్ తీసేయి (RS)", "నిశ్శబ్దం చెయ్యి (STD)",
            "ఆవాజ్ ఆపేయి (TG)", "ఫోన్ సైలెంట్ చెయ్ (UA)"
        ],
        "te_tenglish": [
            "mute cheyyi", "silent mode cheskorey", "phone mute cheyyavoy",
            "sound off chesi chupu", "silent pettu bhai"
        ],
        "hi": [
            "म्यूट करो (STD)", "फोन साइलेंट करो (STD)", "साइलेंट मोड ऑन करो (DL)",
            "आवाज बंद कर दो (UP)", "फोन म्यूट करा (MH)", "साइलेंट पर लगाओ (BH)",
            "म्यूट कर बीडू (MH)", "फोन साइलेंट कर ना (HYD)"
        ],
        "hi_hinglish": [
            "mute kar", "phone silent kar do bhai", "silent mode karo yaar",
            "sound off kar na", "mute pettu kar de"
        ]
    },
    {
        "id": "UNMUTE",
        "category": "VOLUME",
        "requires_accessibility": False,
        "requires_internet": False,
        "slot": None,
        "en": [
            "unmute", "unmute the phone", "sound on", "unsilence", "turn on sound",
            "unmute please", "take off silent", "disable silent mode",
            "sound back on", "turn the sound on", "remove silent mode"
        ],
        "te": [
            "అన్‌మ్యూట్ చెయ్యి (STD)", "సౌండ్ ఆన్ చెయ్యి (STD)", "సైలెంట్ తీసేయి (TG)",
            "సైలెంట్ మోడ్ ఆఫ్ చెయ్యి (CA)", "సౌండ్ మళ్ళీ పెట్టు (RS)", "శబ్దం ఆన్ చెయ్యి (STD)",
            "ఆవాజ్ తెరువు (TG)", "అన్‌మ్యూట్ చేసి చూపు (UA)"
        ],
        "te_tenglish": [
            "unmute cheyyi", "sound on cheskorey", "phone unmute cheyyavoy",
            "silent mode teeyi chesi chupu", "unmute cheyyi bhai"
        ],
        "hi": [
            "अनम्यूट करो (STD)", "साउंड ऑन करो (STD)", "साइलेंट मोड हटाओ (DL)",
            "आवाज चालू करो (UP)", "अनम्यूट करा (MH)", "साइलेंट हटाओ (BH)",
            "अनम्यूट कर बीडू (MH)", "फोन अनम्यूट कर ना (HYD)"
        ],
        "hi_hinglish": [
            "unmute kar", "sound on kar do bhai", "unmute karo yaar",
            "silent mode hatao kar na", "sound wapas chalu kar de"
        ]
    },
    {
        "id": "VIBRATE_MODE",
        "category": "VOLUME",
        "requires_accessibility": False,
        "requires_internet": False,
        "slot": None,
        "en": [
            "vibrate mode", "set to vibrate", "vibrate only",
            "enable vibrate mode", "switch to vibrate", "phone on vibrate",
            "vibrate please", "put it on vibrate"
        ],
        "te": [
            "వైబ్రేట్ మోడ్ పెట్టు (STD)", "ఫోన్ వైబ్రేషన్‌లో పెట్టు (STD)", "వైబ్రేట్ చెయ్ (TG)",
            "వైబ్రేట్ మోడ్ ఆన్ చెయ్యి (CA)", "వైబ్రేషన్ ఇయ్యి (RS)", "కంపన మోడ్ పెట్టు (STD)",
            "వైబ్రేట్ లో పెట్టు (UA)", "వైబ్రేషన్ మాత్రమే పెట్టు (CA)"
        ],
        "te_tenglish": [
            "vibrate mode cheyyi", "vibrate pettu cheskorey", "vibrate only cheyyavoy",
            "vibrate mode switch chesi chupu", "vibrate pettu bhai"
        ],
        "hi": [
            "वाइब्रेट मोड ऑन करो (STD)", "फोन वाइब्रेट पर लगाओ (STD)", "वाइब्रेशन चालू करो (DL)",
            "वाइब्रेट पर रखो (UP)", "वाइब्रेट करा (MH)", "कंपन मोड लगाओ (BH)",
            "वाइब्रेट कर बीडू (MH)", "वाइब्रेशन ऑन कर ना (HYD)"
        ],
        "hi_hinglish": [
            "vibrate mode kar", "phone vibrate par kar do bhai", "vibrate karo yaar",
            "vibrate switch kar na", "phone vibrate kar de"
        ]
    },
    {
        "id": "RING_MODE",
        "category": "VOLUME",
        "requires_accessibility": False,
        "requires_internet": False,
        "slot": None,
        "en": [
            "ring mode", "set to ring", "enable ringing", "switch to ring mode",
            "phone on ring", "ring please", "normal mode"
        ],
        "te": [
            "రింగ్ మోడ్ పెట్టు (STD)", "సాధారణ మోడ్ పెట్టు (STD)", "రింగింగ్ ఆన్ చెయ్ (TG)",
            "రింగ్ మోడ్ కి మారు (CA)", "రింగ్ మోడ్ ఇయ్యి (RS)", "నార్మల్ సౌండ్ పెట్టు (UA)",
            "ఫోన్ రింగ్ లో ఉంచు (TG)", "రింగ్ సౌండ్ పెట్టు (CA)"
        ],
        "te_tenglish": [
            "ring mode cheyyi", "normal mode cheskorey", "switch to ring cheyyavoy",
            "ring mode set chesi chupu", "ring pettu bhai"
        ],
        "hi": [
            "रिंग मोड चालू करो (STD)", "सामान्य मोड लगाओ (STD)", "रिंगिंग ऑन करो (DL)",
            "घंटी मोड पर रखो (UP)", "रिंग मोड करा (MH)", "नॉर्मल मोड लगाओ (BH)",
            "रिंग मोड कर बीडू (MH)", "फोन रिंग पर डाल ना (HYD)"
        ],
        "hi_hinglish": [
            "ring mode kar", "phone ring par kar do bhai", "normal mode karo yaar",
            "ring switch kar na", "phone ring kar de"
        ]
    },

    # DO NOT DISTURB
    {
        "id": "DND_ON",
        "category": "DO NOT DISTURB",
        "requires_accessibility": False,
        "requires_internet": False,
        "slot": None,
        "en": [
            "do not disturb", "dnd on", "enable do not disturb",
            "turn on dnd", "do not disturb mode", "quiet mode on",
            "enable quiet mode", "turn on quiet mode", "dnd please",
            "focus mode on", "no interruptions"
        ],
        "te": [
            "డూ నాట్ డిస్టర్బ్ ఆన్ చెయ్యి (STD)", "డి ఎన్ డి పెట్టు (STD)", "డిస్టర్బ్ చేయకు మోడ్ ఆన్ చెయ్ (CA)",
            "సైలెంట్ గా ఉంచు (TG)", "ఎవరూ డిస్టర్బ్ చేయొద్దు (RS)", "శాంతంగా ఉంచు (STD)",
            "డి ఎన్ డి ఆన్ చేసి చూపు (UA)", "ఫోన్ డూ నాట్ డిస్టర్బ్ లో పెట్టు (TG)"
        ],
        "te_tenglish": [
            "dnd on cheyyi", "do not disturb enable cheskorey", "dnd turn on cheyyavoy",
            "quiet mode on chesi chupu", "dnd pettu bhai"
        ],
        "hi": [
            "डू नॉट डिस्टर्ब ऑन करो (STD)", "डीएनडी चालू करो (STD)", "परेशान न करें मोड लगाओ (DL)",
            "डीएनडी लगाओ (UP)", "शांत मोड करा (MH)", "डीएनडी ऑन करा (BH)",
            "डीएनडी चालू कर बीडू (MH)", "डू नॉट डिस्टर्ब लगा ना (HYD)"
        ],
        "hi_hinglish": [
            "dnd on kar", "do not disturb turn on kar do bhai", "dnd karo yaar",
            "quiet mode on kar na", "dnd laga de"
        ]
    },
    {
        "id": "DND_OFF",
        "category": "DO NOT DISTURB",
        "requires_accessibility": False,
        "requires_internet": False,
        "slot": None,
        "en": [
            "disable do not disturb", "dnd off", "turn off dnd",
            "disable quiet mode", "turn off quiet mode", "dnd off please",
            "focus mode off", "allow interruptions", "notifications on"
        ],
        "te": [
            "డూ నాట్ డిస్టర్బ్ ఆఫ్ చెయ్యి (STD)", "డి ఎన్ డి తీసేయి (STD)", "డిస్టర్బ్ చేయకు మోడ్ ఆపేయి (CA)",
            "డి ఎన్ డి బంద్ చెయ్ (TG)", "అన్ని నోటిఫికేషన్లు ఇయ్యి (RS)", "సాధారణంగా ఉంచు (STD)",
            "డి ఎన్ డి ఆఫ్ చేసి చూపు (UA)", "డి ఎన్ డి ఆపు (TG)"
        ],
        "te_tenglish": [
            "dnd off cheyyi", "do not disturb disable cheskorey", "dnd turn off cheyyavoy",
            "quiet mode off chesi chupu", "dnd teeyi bhai"
        ],
        "hi": [
            "डू नॉट डिस्टर्ब बंद करो (STD)", "डीएनडी ऑफ करो (STD)", "शांत मोड बंद करो (DL)",
            "डीएनडी हटाओ (UP)", "डीएनडी बंद करा (MH)", "डीएनडी हटाव (BH)",
            "डीएनडी बंद कर बीडू (MH)", "डू नॉट डिस्टर्ब हटा ना (HYD)"
        ],
        "hi_hinglish": [
            "dnd off kar", "do not disturb turn off kar do bhai", "dnd off karo yaar",
            "quiet mode off kar na", "dnd hata de"
        ]
    },
    {
        "id": "DND_PRIORITY",
        "category": "DO NOT DISTURB",
        "requires_accessibility": False,
        "requires_internet": False,
        "slot": None,
        "en": [
            "do not disturb priority only", "dnd priority",
            "priority interruptions only", "allow priority only"
        ],
        "te": [
            "డి ఎన్ డి ప్రయారిటీ మాత్రమే పెట్టు (STD)", "ముఖ్యమైనవి మాత్రమే రానివ్వు (STD)", "ప్రయారిటీ డి ఎన్ డి ఆన్ చెయ్ (CA)",
            "అవసరమైనవి మాత్రమే ఇయ్యి (RS)", "ముఖ్యమైన కాల్స్ మాత్రమే ఇయ్యి (TG)", "ప్రయారిటీ మోడ్ పెట్టు (STD)",
            "డి ఎన్ డి ప్రయారిటీ మోడ్ ఇయ్యి (UA)", "ముఖ్యమైనవి అలౌ చెయ్ (TG)"
        ],
        "te_tenglish": [
            "dnd priority cheyyi", "priority only dnd cheskorey", "dnd priority enable cheyyavoy",
            "allow priority only chesi chupu", "priority dnd pettu bhai"
        ],
        "hi": [
            "डीएनडी प्रायोरिटी केवल चालू करो (STD)", "केवल जरूरी सूचनाएं आने दो (STD)", "प्रायोरिटी डीएनडी लगाओ (DL)",
            "खास कॉल आने दो (UP)", "फक्त महत्वाचे करा (MH)", "जरूरी वाला डीएनडी लगाओ (BH)",
            "प्रायोरिटी डीएनडी कर बीडू (MH)", "सिर्फ जरूरी आने दे ना (HYD)"
        ],
        "hi_hinglish": [
            "dnd priority kar", "priority only kar do bhai", "dnd priority karo yaar",
            "priority interruptions allow kar na", "priority dnd set kar de"
        ]
    },
    {
        "id": "DND_ALARMS_ONLY",
        "category": "DO NOT DISTURB",
        "requires_accessibility": False,
        "requires_internet": False,
        "slot": None,
        "en": [
            "do not disturb alarms only", "dnd alarms only",
            "alarms only mode", "only alarms please"
        ],
        "te": [
            "డి ఎన్ డి అలారాలు మాత్రమే పెట్టు (STD)", "అలారం మాత్రమే మోగనివ్వు (STD)", "అలారమ్స్ ఓన్లీ మోడ్ ఆన్ చెయ్ (CA)",
            "అలారాలు మాత్రమే ఇయ్యి (RS)", "వేరే శబ్దాలు వద్దు అలారమే రానివ్వు (TG)", "అలారమ్స్ మాత్రమే మోగించు (STD)",
            "డి ఎన్ డి అలారమ్స్ ఇయ్యి (UA)", "అలారం ఒక్కటే మోగు (TG)"
        ],
        "te_tenglish": [
            "dnd alarms only cheyyi", "alarms only mode cheskorey", "dnd alarms enable cheyyavoy",
            "only alarms please chesi chupu", "alarms only dnd pettu bhai"
        ],
        "hi": [
            "डीएनडी सिर्फ अलार्म चालू करो (STD)", "केवल अलार्म बजने दो (STD)", "अलार्म्स ओनली मोड लगाओ (DL)",
            "सिर्फ अलार्म आने दो (UP)", "फक्त गजर चालू करा (MH)", "सिर्फ अलार्म बजे दो (BH)",
            "अलार्म ओनली डीएनडी कर बीडू (MH)", "सिर्फ अलार्म बजने दे ना (HYD)"
        ],
        "hi_hinglish": [
            "dnd alarms only kar", "alarms only mode kar do bhai", "dnd alarms karo yaar",
            "only alarms allow kar na", "alarms only dnd laga de"
        ]
    },

    # DISPLAY AND BRIGHTNESS
    {
        "id": "BRIGHTNESS_UP",
        "category": "DISPLAY AND BRIGHTNESS",
        "requires_accessibility": True,
        "requires_internet": False,
        "slot": None,
        "en": [
            "brightness up", "increase brightness", "brighter",
            "turn up brightness", "make it brighter", "brightness higher",
            "more brightness", "raise brightness", "screen brighter"
        ],
        "te": [
            "బ్రైట్‌నెస్ పెంచు (STD)", "స్క్రీన్ వెలుతురు పెంచు (STD)", "లైటింగ్ ఎక్కువ చెయ్యి (CA)",
            "వెలుతురు పెద్దగా చెయ్ (TG)", "బ్రైట్‌నెస్ పైకి చెయ్యి (RS)", "కాంతి పెంచు (STD)",
            "స్క్రీన్ బ్రైట్ గా చెయ్ (UA)", "బ్రైట్‌నెస్ ఎక్కువ పెట్టు (TG)"
        ],
        "te_tenglish": [
            "brightness up cheyyi", "screen brighter cheskorey", "brightness increase cheyyavoy",
            "brightness raise chesi chupu", "brightness penchu bhai"
        ],
        "hi": [
            "ब्राइटनेस बढ़ाओ (STD)", "स्क्रीन की चमक बढ़ाओ (STD)", "ब्राइटनेस तेज करो (DL)",
            "रोशनी तेज करो (UP)", "उजेड वाढवा (MH)", "स्क्रीन के रोशनी बढ़ाओ (BH)",
            "ब्राइटनेस बढ़ा बीडू (MH)", "स्क्रीन ब्राइट कर ना (HYD)"
        ],
        "hi_hinglish": [
            "brightness up kar", "screen brighter kar do bhai", "brightness badhao yaar",
            "brightness increase kar na", "screen light up kar de"
        ]
    },
    {
        "id": "BRIGHTNESS_DOWN",
        "category": "DISPLAY AND BRIGHTNESS",
        "requires_accessibility": True,
        "requires_internet": False,
        "slot": None,
        "en": [
            "brightness down", "decrease brightness", "dimmer",
            "turn down brightness", "make it dimmer", "brightness lower",
            "less brightness", "lower brightness", "screen dimmer"
        ],
        "te": [
            "బ్రైట్‌నెస్ తగ్గించు (STD)", "స్క్రీన్ వెలుతురు తగ్గించు (STD)", "లైటింగ్ తక్కువ చెయ్యి (CA)",
            "వెలుతురు చిన్నగా చెయ్ (TG)", "బ్రైట్‌నెస్ కిందకి చెయ్యి (RS)", "కాంతి తగ్గించు (STD)",
            "స్క్రీన్ డిమ్ చెయ్ (UA)", "బ్రైట్‌నెస్ తక్కువ పెట్టు (TG)"
        ],
        "te_tenglish": [
            "brightness down cheyyi", "screen dimmer cheskorey", "brightness decrease cheyyavoy",
            "brightness lower chesi chupu", "brightness tagginchu bhai"
        ],
        "hi": [
            "ब्राइटनेस कम करो (STD)", "स्क्रीन की चमक कम करो (STD)", "ब्राइटनेस धीमी करो (DL)",
            "रोशनी धीमी करो (UP)", "उजेड कमी करा (MH)", "स्क्रीन के रोशनी घटाओ (BH)",
            "ब्राइटनेस घटा बीडू (MH)", "स्क्रीन डिम कर ना (HYD)"
        ],
        "hi_hinglish": [
            "brightness down kar", "screen dimmer kar do bhai", "brightness kam karo yaar",
            "brightness decrease kar na", "screen light down kar de"
        ]
    },
    {
        "id": "BRIGHTNESS_MAX",
        "category": "DISPLAY AND BRIGHTNESS",
        "requires_accessibility": True,
        "requires_internet": False,
        "slot": None,
        "en": [
            "max brightness", "maximum brightness", "full brightness",
            "brightness to max", "brightest screen"
        ],
        "te": [
            "పూర్తి బ్రైట్‌నెస్ పెట్టు (STD)", "ఫుల్ వెలుతురు పెట్టు (STD)", "బ్రైట్‌నెస్ మాక్స్ చెయ్యి (CA)",
            "మొత్తం వెలుగు పెంచు (TG)", "గరిష్ట కాంతి ఇయ్యి (RS)", "స్క్రీన్ ఫుల్ బ్రైట్ చెయ్ (STD)",
            "బ్రైట్‌నెస్ అంతా పెట్టు (UA)", "ఫుల్ లైటింగ్ ఇయ్యి (TG)"
        ],
        "te_tenglish": [
            "max brightness cheyyi", "full brightness cheskorey", "brightness max cheyyavoy",
            "brightest screen chesi chupu", "brightness full cheyyi bhai"
        ],
        "hi": [
            "पूरी ब्राइटनेस करो (STD)", "फुल ब्राइटनेस करो (STD)", "स्क्रीन पूरी चमकाओ (DL)",
            "पूरी रोशनी करो (UP)", "पूर्ण उजेड करा (MH)", "पूरा लाइट बढ़ाओ (BH)",
            "फुल ब्राइटनेस कर बीडू (MH)", "ब्राइटनेस एकदम फुल कर ना (HYD)"
        ],
        "hi_hinglish": [
            "max brightness kar", "brightness full kar do bhai", "full brightness karo yaar",
            "maximum brightness kar na", "screen full light kar de"
        ]
    },
    {
        "id": "BRIGHTNESS_MIN",
        "category": "DISPLAY AND BRIGHTNESS",
        "requires_accessibility": True,
        "requires_internet": False,
        "slot": None,
        "en": [
            "minimum brightness", "lowest brightness", "dim screen",
            "brightness to minimum", "darkest screen"
        ],
        "te": [
            "కనిష్ట బ్రైట్‌నెస్ పెట్టు (STD)", "అతి తక్కువ వెలుతురు పెట్టు (STD)", "బ్రైట్‌నెస్ మినిమమ్ చెయ్యి (CA)",
            "వెలుతురు మొత్తం దించు (TG)", "కనిష్ట కాంతి ఇయ్యి (RS)", "స్క్రీన్ మొత్తం డిమ్ చెయ్ (STD)",
            "బ్రైట్‌నెస్ సున్నా దగ్గర పెట్టు (UA)", "లైటింగ్ మొత్తం తగ్గించు (TG)"
        ],
        "te_tenglish": [
            "minimum brightness cheyyi", "dim screen cheskorey", "brightness min cheyyavoy",
            "darkest screen chesi chupu", "brightness zero cheyyi bhai"
        ],
        "hi": [
            "न्यूनतम ब्राइटनेस करो (STD)", "स्क्रीन पूरी डिम करो (STD)", "ब्राइटनेस एकदम कम करो (DL)",
            "पूरी रोशनी घटाओ (UP)", "कमीत कमी उजेड करा (MH)", "एकदम कम लाइट करा (BH)",
            "ब्राइटनेस मिनिमम कर बीडू (MH)", "स्क्रीन एकदम डिम कर ना (HYD)"
        ],
        "hi_hinglish": [
            "minimum brightness kar", "dim screen kar do bhai", "brightness min karo yaar",
            "lowest brightness kar na", "screen light zero kar de"
        ]
    },
    {
        "id": "AUTO_BRIGHTNESS_ON",
        "category": "DISPLAY AND BRIGHTNESS",
        "requires_accessibility": True,
        "requires_internet": False,
        "slot": None,
        "en": [
            "auto brightness on", "enable auto brightness",
            "automatic brightness", "adaptive brightness on",
            "turn on auto brightness"
        ],
        "te": [
            "ఆటో బ్రైట్‌నెస్ ఆన్ చెయ్యి (STD)", "ఆటోమేటిక్ వెలుతురు పెట్టు (STD)", "అడాప్టివ్ బ్రైట్‌నెస్ ఆన్ చెయ్ (CA)",
            "వెలుతురు ఆటోమేటిక్ గా మార్చు (TG)", "ఆటో బ్రైట్‌నెస్ ఇయ్యి (RS)", "కాంతి ఆటోమేటిక్ చెయ్యి (STD)",
            "ఆటో బ్రైట్‌నెస్ ఆన్ చేసి చూపు (UA)", "స్క్రీన్ ఆటో బ్రైట్‌నెస్ లో పెట్టు (TG)"
        ],
        "te_tenglish": [
            "auto brightness on cheyyi", "enable auto brightness cheskorey", "adaptive brightness on cheyyavoy",
            "auto brightness turn on chesi chupu", "auto brightness pettu bhai"
        ],
        "hi": [
            "ऑटो ब्राइटनेस ऑन करो (STD)", "स्वचालित ब्राइटनेस चालू करो (STD)", "अडैप्टिव ब्राइटनेस लगाओ (DL)",
            "ऑटो ब्राइटनेस ऑन कर दो (UP)", "ऑटो उजेड चालू करा (MH)", "ऑटो ब्राइटनेस चालू करा (BH)",
            "ऑटो ब्राइटनेस ऑन कर बीडू (MH)", "ऑटो ब्राइटनेस लगा ना (HYD)"
        ],
        "hi_hinglish": [
            "auto brightness on kar", "auto brightness enable kar do bhai", "auto brightness karo yaar",
            "adaptive brightness on kar na", "auto brightness laga de"
        ]
    },
    {
        "id": "AUTO_BRIGHTNESS_OFF",
        "category": "DISPLAY AND BRIGHTNESS",
        "requires_accessibility": True,
        "requires_internet": False,
        "slot": None,
        "en": [
            "auto brightness off", "disable auto brightness",
            "manual brightness", "adaptive brightness off",
            "turn off auto brightness"
        ],
        "te": [
            "ఆటో బ్రైట్‌నెస్ ఆఫ్ చెయ్యి (STD)", "ఆటోమేటిక్ వెలుతురు తీసేయి (STD)", "మ్యాన్యువల్ బ్రైట్‌నెస్ పెట్టు (CA)",
            "ఆటో బ్రైట్‌నెస్ బంద్ చెయ్ (TG)", "ఆటో కాంతి ఆపేయి (RS)", "సొంతంగా పెట్టుకునే బ్రైట్‌నెస్ ఇయ్యి (STD)",
            "ఆటో బ్రైట్‌నెస్ ఆఫ్ చేసి చూపు (UA)", "ఆటో వెలుతురు ఆపు (TG)"
        ],
        "te_tenglish": [
            "auto brightness off cheyyi", "disable auto brightness cheskorey", "manual brightness switch cheyyavoy",
            "auto brightness turn off chesi chupu", "auto brightness teeyi bhai"
        ],
        "hi": [
            "ऑटो ब्राइटनेस ऑफ करो (STD)", "स्वचालित ब्राइटनेस बंद करो (STD)", "मैन्युअल ब्राइटनेस लगाओ (DL)",
            "ऑटो ब्राइटनेस हटाओ (UP)", "ऑटो उजेड बंद करा (MH)", "ऑटो ब्राइटनेस बंद करा (BH)",
            "ऑटो ब्राइटनेस ऑफ कर बीडू (MH)", "ऑटो ब्राइटनेस हटा ना (HYD)"
        ],
        "hi_hinglish": [
            "auto brightness off kar", "auto brightness disable kar do bhai", "manual brightness karo yaar",
            "adaptive brightness off kar na", "auto brightness hata de"
        ]
    },
    {
        "id": "DARK_MODE_ON",
        "category": "DISPLAY AND BRIGHTNESS",
        "requires_accessibility": True,
        "requires_internet": False,
        "slot": None,
        "en": [
            "dark mode on", "enable dark mode", "switch to dark mode",
            "turn on dark mode", "night mode on", "dark theme",
            "enable dark theme", "go dark"
        ],
        "te": [
            "డార్క్ మోడ్ ఆన్ చెయ్యి (STD)", "నలుపు థీమ్ పెట్టు (STD)", "నైట్ మోడ్ ఆన్ చెయ్ (CA)",
            "డార్క్ థీమ్ మార్చు (TG)", "నల్లటి స్క్రీన్ పెట్టు (RS)", "చీకటి మోడ్ ఆన్ చెయ్యి (STD)",
            "డార్క్ మోడ్ ఆన్ చేసి చూపు (UA)", "స్క్రీన్ డార్క్ చెయ్ (TG)"
        ],
        "te_tenglish": [
            "dark mode on cheyyi", "enable dark theme cheskorey", "switch to dark mode cheyyavoy",
            "night mode on chesi chupu", "dark mode pettu bhai"
        ],
        "hi": [
            "डार्क मोड ऑन करो (STD)", "डार्क थीम लगाओ (STD)", "नाइट मोड चालू करो (DL)",
            "काला थीम लगाओ (UP)", "डार्क मोड चालू करा (MH)", "डार्क थीम करा (BH)",
            "डार्क मोड ऑन कर बीडू (MH)", "डार्क मोड लगा ना (HYD)"
        ],
        "hi_hinglish": [
            "dark mode on kar", "dark theme enable kar do bhai", "dark mode karo yaar",
            "switch to dark mode kar na", "dark mode laga de"
        ]
    },
    {
        "id": "DARK_MODE_OFF",
        "category": "DISPLAY AND BRIGHTNESS",
        "requires_accessibility": True,
        "requires_internet": False,
        "slot": None,
        "en": [
            "dark mode off", "disable dark mode", "switch to light mode",
            "turn off dark mode", "night mode off", "light theme",
            "enable light theme", "go light"
        ],
        "te": [
            "డార్క్ మోడ్ ఆఫ్ చెయ్యి (STD)", "తెలుపు థీమ్ పెట్టు (STD)", "లైట్ మోడ్ ఆన్ చెయ్ (CA)",
            "డార్క్ థీమ్ తీసేయి (TG)", "తెల్లటి స్క్రీన్ పెట్టు (RS)", "వెలుతురు మోడ్ ఆన్ చెయ్యి (STD)",
            "డార్క్ మోడ్ ఆఫ్ చేసి చూపు (UA)", "స్క్రీన్ లైట్ చెయ్ (TG)"
        ],
        "te_tenglish": [
            "dark mode off cheyyi", "enable light theme cheskorey", "switch to light mode cheyyavoy",
            "night mode off chesi chupu", "dark mode teeyi bhai"
        ],
        "hi": [
            "डार्क मोड ऑफ करो (STD)", "लाइट थीम लगाओ (STD)", "नाइट मोड बंद करो (DL)",
            "सफेद थीम लगाओ (UP)", "डार्क मोड बंद करा (MH)", "लाइट थीम करा (BH)",
            "डार्क मोड ऑफ कर बीडू (MH)", "डार्क मोड हटा ना (HYD)"
        ],
        "hi_hinglish": [
            "dark mode off kar", "light theme enable kar do bhai", "dark mode off karo yaar",
            "switch to light mode kar na", "dark mode hata de"
        ]
    },
    {
        "id": "NIGHT_LIGHT_ON",
        "category": "DISPLAY AND BRIGHTNESS",
        "requires_accessibility": True,
        "requires_internet": False,
        "slot": None,
        "en": [
            "night light on", "enable night light", "blue light filter on",
            "reading mode on", "warm display", "eye comfort on",
            "reduce blue light"
        ],
        "te": [
            "నైట్ లైట్ ఆన్ చెయ్యి (STD)", "రీడింగ్ మోడ్ ఆన్ చెయ్యి (STD)", "బ్లూ లైట్ ఫిల్టర్ ఆన్ చెయ్ (CA)",
            "కంటి రక్షణ మోడ్ పెట్టు (TG)", "స్క్రీన్ వెచ్చగా చెయ్యి (RS)", "నైట్ లైట్ పెట్టు (STD)",
            "రీడింగ్ మోడ్ ఆన్ చేసి చూపు (UA)", "కళ్లకు హాయిగా పెట్టు (TG)"
        ],
        "te_tenglish": [
            "night light on cheyyi", "reading mode enable cheskorey", "blue light filter on cheyyavoy",
            "eye comfort on chesi chupu", "night light pettu bhai"
        ],
        "hi": [
            "नाइट लाइट ऑन करो (STD)", "रीडिंग मोड चालू करो (STD)", "ब्लू लाइट फिल्टर लगाओ (DL)",
            "आंखों के आराम वाला मोड लगाओ (UP)", "नाइट लाइट चालू करा (MH)", "रीडिंग मोड लगाओ (BH)",
            "नाइट लाइट ऑन कर बीडू (MH)", "नाइट लाइट लगा ना (HYD)"
        ],
        "hi_hinglish": [
            "night light on kar", "reading mode enable kar do bhai", "blue light filter karo yaar",
            "eye comfort on kar na", "night light laga de"
        ]
    },
    {
        "id": "NIGHT_LIGHT_OFF",
        "category": "DISPLAY AND BRIGHTNESS",
        "requires_accessibility": True,
        "requires_internet": False,
        "slot": None,
        "en": [
            "night light off", "disable night light", "blue light filter off",
            "reading mode off", "eye comfort off", "normal display colors"
        ],
        "te": [
            "నైట్ లైట్ ఆఫ్ చెయ్యి (STD)", "రీడింగ్ మోడ్ ఆఫ్ చెయ్యి (STD)", "బ్లూ లైట్ ఫిల్టర్ తీసేయి (CA)",
            "కంటి రక్షణ మోడ్ తీసేయి (TG)", "సాధారణ రంగులు పెట్టు (RS)", "నైట్ లైట్ ఆపేయి (STD)",
            "రీడింగ్ మోడ్ ఆఫ్ చేసి చూపు (UA)", "నైట్ లైట్ బంద్ చెయ్ (TG)"
        ],
        "te_tenglish": [
            "night light off cheyyi", "reading mode disable cheskorey", "blue light filter off cheyyavoy",
            "eye comfort off chesi chupu", "night light teeyi bhai"
        ],
        "hi": [
            "नाइट लाइट ऑफ करो (STD)", "रीडिंग मोड बंद करो (STD)", "ब्लू लाइट फिल्टर हटाओ (DL)",
            "आंखों का आराम मोड हटाओ (UP)", "नाइट लाइट बंद करा (MH)", "रीडिंग मोड हटाओ (BH)",
            "नाइट लाइट ऑफ कर बीडू (MH)", "नाइट लाइट हटा ना (HYD)"
        ],
        "hi_hinglish": [
            "night light off kar", "reading mode disable kar do bhai", "blue light filter off karo yaar",
            "eye comfort off kar na", "night light hata de"
        ]
    },
    {
        "id": "AUTO_ROTATE_ON",
        "category": "DISPLAY AND BRIGHTNESS",
        "requires_accessibility": True,
        "requires_internet": False,
        "slot": None,
        "en": [
            "auto rotate on", "enable auto rotate", "screen rotation on",
            "allow rotation", "turn on auto rotate", "rotate screen"
        ],
        "te": [
            "ఆటో రొటేట్ ఆన్ చెయ్యి (STD)", "స్క్రీన్ తిరగడం ఆన్ చెయ్యి (STD)", "రొటేషన్ అనుమతించు (CA)",
            "స్క్రీన్ రొటేట్ చెయ్ (TG)", "ఆటో రొటేట్ ఇయ్యి (RS)", "స్క్రీన్ తిప్పు (STD)",
            "ఆటో రొటేట్ ఆన్ చేసి చూపు (UA)", "స్క్రీన్ తిరిగేలా పెట్టు (TG)"
        ],
        "te_tenglish": [
            "auto rotate on cheyyi", "screen rotation enable cheskorey", "auto rotate on cheyyavoy",
            "rotate screen chesi chupu", "auto rotate pettu bhai"
        ],
        "hi": [
            "ऑटो रोटेट ऑन करो (STD)", "स्क्रीन घुमाना चालू करो (STD)", "ऑटो रोटेशन लगाओ (DL)",
            "स्क्रीन रोटेट चालू करो (UP)", "ऑटो रोटेट चालू करा (MH)", "स्क्रीन घुमाव मोड लगाओ (BH)",
            "ऑटो रोटेट ऑन कर बीडू (MH)", "स्क्रीन रोटेट ऑन कर ना (HYD)"
        ],
        "hi_hinglish": [
            "auto rotate on kar", "screen rotation enable kar do bhai", "auto rotate karo yaar",
            "rotate screen kar na", "auto rotate laga de"
        ]
    },
    {
        "id": "AUTO_ROTATE_OFF",
        "category": "DISPLAY AND BRIGHTNESS",
        "requires_accessibility": True,
        "requires_internet": False,
        "slot": None,
        "en": [
            "auto rotate off", "disable auto rotate", "screen rotation off",
            "lock rotation", "turn off auto rotate", "lock screen rotation",
            "portrait mode", "landscape lock"
        ],
        "te": [
            "ఆటో రొటేట్ ఆఫ్ చెయ్యి (STD)", "స్క్రీన్ రొటేషన్ లాక్ చెయ్యి (STD)", "రొటేషన్ ఆపేయి (CA)",
            "పోర్ట్రెయిట్ మోడ్ లో ఉంచు (TG)", "రొటేషన్ బంద్ చెయ్ (RS)", "స్క్రీన్ తిరగకుండా లాక్ చెయ్యి (STD)",
            "ఆటో రొటేట్ ఆఫ్ చేసి చూపు (UA)", "స్క్రీన్ లాక్ చెయ్ (TG)"
        ],
        "te_tenglish": [
            "auto rotate off cheyyi", "lock rotation cheskorey", "screen rotation off cheyyavoy",
            "portrait mode set chesi chupu", "auto rotate teeyi bhai"
        ],
        "hi": [
            "ऑटो रोटेट ऑफ करो (STD)", "स्क्रीन घुमाना बंद करो (STD)", "रोटेशन लॉक करो (DL)",
            "पोर्ट्रेट मोड लगाओ (UP)", "ऑटो रोटेट बंद करा (MH)", "स्क्रीन घुमाव बंद करा (BH)",
            "ऑटो रोटेट ऑफ कर बीडू (MH)", "स्क्रीन रोटेशन लॉक कर ना (HYD)"
        ],
        "hi_hinglish": [
            "auto rotate off kar", "lock rotation kar do bhai", "auto rotate off karo yaar",
            "portrait mode kar na", "rotation lock kar de"
        ]
    },
    {
        "id": "SCREEN_TIMEOUT_15",
        "category": "DISPLAY AND BRIGHTNESS",
        "requires_accessibility": True,
        "requires_internet": False,
        "slot": None,
        "en": [
            "screen timeout 15 seconds", "set screen timeout to 15 seconds",
            "sleep after 15 seconds", "display off after 15 seconds"
        ],
        "te": [
            "స్క్రీన్ టైమౌట్ 15 సెకన్లు పెట్టు (STD)", "15 సెకన్లలో స్క్రీన్ ఆపేయి (STD)", "15 సెకన్లకు స్లీప్ చెయ్ (CA)",
            "15 సెకన్ల టైమౌట్ ఇయ్యి (RS)", "15 సెకన్లలో డిస్ప్లే ఆఫ్ చెయ్ (TG)", "స్క్రీన్ 15 సెకన్ల సమయం పెట్టు (STD)",
            "15 సెకన్లు టైమౌట్ చేసి చూపు (UA)", "15 సెకండ్ల స్లీప్ పెట్టు (TG)"
        ],
        "te_tenglish": [
            "screen timeout 15 seconds cheyyi", "sleep after 15 seconds cheskorey", "set screen timeout 15 seconds cheyyavoy",
            "display off 15 seconds chesi chupu", "15 seconds timeout pettu bhai"
        ],
        "hi": [
            "स्क्रीन टाइमआउट 15 सेकंड करो (STD)", "15 सेकंड में स्क्रीन बंद करो (STD)", "15 सेकंड का स्लीप टाइम लगाओ (DL)",
            "15 सेकंड टाइमआउट सेट करो (UP)", "15 सेकंद स्क्रीन टाइमआउट करा (MH)", "15 सेकंड में बन्द होखे (BH)",
            "स्क्रीन टाइमआउट 15 सेकंड कर बीडू (MH)", "15 सेकंड का टाइमआउट लगा ना (HYD)"
        ],
        "hi_hinglish": [
            "screen timeout 15 seconds kar", "sleep after 15 seconds kar do bhai", "timeout 15 seconds karo yaar",
            "display off 15 seconds kar na", "15 seconds timeout laga de"
        ]
    },
    {
        "id": "SCREEN_TIMEOUT_30",
        "category": "DISPLAY AND BRIGHTNESS",
        "requires_accessibility": True,
        "requires_internet": False,
        "slot": None,
        "en": [
            "screen timeout 30 seconds", "set screen timeout to 30 seconds",
            "sleep after 30 seconds", "display off after 30 seconds"
        ],
        "te": [
            "స్క్రీన్ టైమౌట్ 30 సెకన్లు పెట్టు (STD)", "30 సెకన్లలో స్క్రీన్ ఆపేయి (STD)", "30 సెకన్లకు స్లీప్ చెయ్ (CA)",
            "30 సెకన్ల టైమౌట్ ఇయ్యి (RS)", "30 సెకన్లలో డిస్ప్లే ఆఫ్ చెయ్ (TG)", "స్క్రీన్ 30 సెకన్ల సమయం పెట్టు (STD)",
            "30 సెకన్లు టైమౌట్ చేసి చూపు (UA)", "30 సెకండ్ల స్లీప్ పెట్టు (TG)"
        ],
        "te_tenglish": [
            "screen timeout 30 seconds cheyyi", "sleep after 30 seconds cheskorey", "set screen timeout 30 seconds cheyyavoy",
            "display off 30 seconds chesi chupu", "30 seconds timeout pettu bhai"
        ],
        "hi": [
            "स्क्रीन टाइमआउट 30 सेकंड करो (STD)", "30 सेकंड में स्क्रीन बंद करो (STD)", "30 सेकंड का स्लीप टाइम लगाओ (DL)",
            "30 सेकंड टाइमआउट सेट करो (UP)", "30 सेकंद स्क्रीन टाइमआउट करा (MH)", "30 सेकंड में बन्द होखे (BH)",
            "स्क्रीन टाइमआउट 30 सेकंड कर बीडू (MH)", "30 सेकंड का टाइमआउट लगा ना (HYD)"
        ],
        "hi_hinglish": [
            "screen timeout 30 seconds kar", "sleep after 30 seconds kar do bhai", "timeout 30 seconds karo yaar",
            "display off 30 seconds kar na", "30 seconds timeout laga de"
        ]
    },
    {
        "id": "SCREEN_TIMEOUT_1MIN",
        "category": "DISPLAY AND BRIGHTNESS",
        "requires_accessibility": True,
        "requires_internet": False,
        "slot": None,
        "en": [
            "screen timeout 1 minute", "set screen timeout to one minute",
            "sleep after one minute", "display off after one minute"
        ],
        "te": [
            "స్క్రీన్ టైమౌట్ ఒక నిమిషం పెట్టు (STD)", "ఒక నిమిషంలో స్క్రీన్ ఆపేయి (STD)", "ఒక నిమిషానికి స్లీప్ చెయ్ (CA)",
            "ఒక నిమిషం టైమౌట్ ఇయ్యి (RS)", "ఒక నిమిషంలో డిస్ప్లే ఆఫ్ చెయ్ (TG)", "స్క్రీన్ 1 నిమిషం సమయం పెట్టు (STD)",
            "ఒక నిమిషం టైమౌట్ చేసి చూపు (UA)", "1 నిమిషం స్లీప్ పెట్టు (TG)"
        ],
        "te_tenglish": [
            "screen timeout 1 minute cheyyi", "sleep after 1 minute cheskorey", "set screen timeout 1 minute cheyyavoy",
            "display off 1 minute chesi chupu", "1 minute timeout pettu bhai"
        ],
        "hi": [
            "स्क्रीन टाइमआउट 1 मिनट करो (STD)", "1 मिनट में स्क्रीन बंद करो (STD)", "1 मिनट का स्लीप टाइम लगाओ (DL)",
            "1 मिनट टाइमआउट सेट करो (UP)", "1 मिनिट स्क्रीन टाइमआउट करा (MH)", "1 मिनट में बन्द होखे (BH)",
            "स्क्रीन टाइमआउट 1 मिनट कर बीडू (MH)", "1 मिनट का टाइमआउट लगा ना (HYD)"
        ],
        "hi_hinglish": [
            "screen timeout 1 minute kar", "sleep after 1 minute kar do bhai", "timeout 1 minute karo yaar",
            "display off 1 minute kar na", "1 minute timeout laga de"
        ]
    },
    {
        "id": "SCREEN_TIMEOUT_2MIN",
        "category": "DISPLAY AND BRIGHTNESS",
        "requires_accessibility": True,
        "requires_internet": False,
        "slot": None,
        "en": [
            "screen timeout 2 minutes", "set screen timeout to two minutes",
            "sleep after two minutes", "display off after two minutes"
        ],
        "te": [
            "స్క్రీన్ టైమౌట్ రెండు నిమిషాలు పెట్టు (STD)", "రెండు నిమిషాల్లో స్క్రీన్ ఆపేయి (STD)", "రెండు నిమిషాలకు స్లీప్ చెయ్ (CA)",
            "రెండు నిమిషాల టైమౌట్ ఇయ్యి (RS)", "రెండు నిమిషాల్లో డిస్ప్లే ఆఫ్ చెయ్ (TG)", "స్క్రీన్ 2 నిమిషాల సమయం పెట్టు (STD)",
            "రెండు నిమిషాలు టైమౌట్ చేసి చూపు (UA)", "2 నిమిషాల స్లీప్ పెట్టు (TG)"
        ],
        "te_tenglish": [
            "screen timeout 2 minutes cheyyi", "sleep after 2 minutes cheskorey", "set screen timeout 2 minutes cheyyavoy",
            "display off 2 minutes chesi chupu", "2 minutes timeout pettu bhai"
        ],
        "hi": [
            "स्क्रीन टाइमआउट 2 मिनट करो (STD)", "2 मिनट में स्क्रीन बंद करो (STD)", "2 मिनट का स्लीप टाइम लगाओ (DL)",
            "2 मिनट टाइमआउट सेट करो (UP)", "2 मिनिट स्क्रीन टाइमआउट करा (MH)", "2 मिनट में बन्द होखे (BH)",
            "स्क्रीन टाइमआउट 2 मिनट कर बीडू (MH)", "2 मिनट का टाइमआउट लगा ना (HYD)"
        ],
        "hi_hinglish": [
            "screen timeout 2 minutes kar", "sleep after 2 minutes kar do bhai", "timeout 2 minutes karo yaar",
            "display off 2 minutes kar na", "2 minutes timeout laga de"
        ]
    },
    {
        "id": "SCREEN_TIMEOUT_5MIN",
        "category": "DISPLAY AND BRIGHTNESS",
        "requires_accessibility": True,
        "requires_internet": False,
        "slot": None,
        "en": [
            "screen timeout 5 minutes", "set screen timeout to five minutes",
            "sleep after five minutes", "display off after five minutes"
        ],
        "te": [
            "స్క్రీన్ టైమౌట్ ఐదు నిమిషాలు పెట్టు (STD)", "ఐదు నిమిషాల్లో స్క్రీన్ ఆపేయి (STD)", "ఐదు నిమిషాలకు స్లీప్ చెయ్ (CA)",
            "ఐదు నిమిషాల టైమౌట్ ఇయ్యి (RS)", "ఐదు నిమిషాల్లో డిస్ప్లే ఆఫ్ చెయ్ (TG)", "స్క్రీన్ 5 నిమిషాల సమయం పెట్టు (STD)",
            "ఐదు నిమిషాలు టైమౌట్ చేసి చూపు (UA)", "5 నిమిషాల స్లీప్ పెట్టు (TG)"
        ],
        "te_tenglish": [
            "screen timeout 5 minutes cheyyi", "sleep after 5 minutes cheskorey", "set screen timeout 5 minutes cheyyavoy",
            "display off 5 minutes chesi chupu", "5 minutes timeout pettu bhai"
        ],
        "hi": [
            "स्क्रीन टाइमआउट 5 मिनट करो (STD)", "5 मिनट में स्क्रीन बंद करो (STD)", "5 मिनट का स्लीप टाइम लगाओ (DL)",
            "5 मिनट टाइमआउट सेट करो (UP)", "5 मिनिट स्क्रीन टाइमआउट करा (MH)", "5 मिनट में बन्द होखे (BH)",
            "स्क्रीन टाइमआउट 5 मिनट कर बीडू (MH)", "5 मिनट का टाइमआउट लगा ना (HYD)"
        ],
        "hi_hinglish": [
            "screen timeout 5 minutes kar", "sleep after 5 minutes kar do bhai", "timeout 5 minutes karo yaar",
            "display off 5 minutes kar na", "5 minutes timeout laga de"
        ]
    },
    {
        "id": "SCREEN_TIMEOUT_NEVER",
        "category": "DISPLAY AND BRIGHTNESS",
        "requires_accessibility": True,
        "requires_internet": False,
        "slot": None,
        "en": [
            "screen timeout never", "keep screen on", "always on display",
            "never turn off screen", "screen always on"
        ],
        "te": [
            "స్క్రీన్ ఎప్పుడూ ఆన్ లో ఉంచు (STD)", "స్క్రీన్ ఆపొద్దు (STD)", "ఎప్పుడూ ఆన్ డిస్ప్లే పెట్టు (CA)",
            "స్క్రీన్ అస్సలు ఆఫ్ చేయకు (TG)", "ఎల్లప్పుడూ వెలిగించి ఉంచు (RS)", "స్క్రీన్ వెలుగుతూనే ఉంచు (STD)",
            "ఆల్వేస్ ఆన్ డిస్ప్లే ఇయ్యి (UA)", "స్క్రీన్ బంద్ చేయకు (TG)"
        ],
        "te_tenglish": [
            "keep screen on cheyyi", "never turn off screen cheskorey", "screen always on cheyyavoy",
            "always on display chesi chupu", "screen off cheయొద్దు bhai"
        ],
        "hi": [
            "स्क्रीन कभी बंद मत करो (STD)", "हमेशा स्क्रीन ऑन रखो (STD)", "ऑलवेज ऑन डिस्प्ले लगाओ (DL)",
            "स्क्रीन चालू ही रखो (UP)", "स्क्रीन कधीही बंद करू नका (MH)", "स्क्रीन हमेशा चालू रहे (BH)",
            "स्क्रीन कभी बंद मत कर बीडू (MH)", "स्क्रीन हमेशा ऑन रख ना (HYD)"
        ],
        "hi_hinglish": [
            "keep screen on kar", "never turn off screen kar do bhai", "screen always on karo yaar",
            "always on display kar na", "screen band mat kar de"
        ]
    },
    {
        "id": "SCREEN_ON",
        "category": "DISPLAY AND BRIGHTNESS",
        "requires_accessibility": False,
        "requires_internet": False,
        "slot": None,
        "en": [
            "turn on screen", "wake up screen", "wake screen",
            "turn on display", "light up screen"
        ],
        "te": [
            "స్క్రీన్ ఆన్ చెయ్యి (STD)", "డిస్ప్లే ఆన్ చెయ్యి (STD)", "స్క్రీన్ మేల్కొలుపు (CA)",
            "స్క్రీన్ వెలిగించు (TG)", "డిస్ప్లే లైట్ ఇయ్యి (RS)", "స్క్రీన్ ఆన్ చేసి చూపు (UA)",
            "స్క్రీన్ పైకి లేపు (TG)", "స్క్రీన్ వెలుగు పెట్టు (CA)"
        ],
        "te_tenglish": [
            "turn on screen cheyyi", "wake up screen cheskorey", "wake screen cheyyavoy",
            "light up screen chesi chupu", "screen on cheyyi bhai"
        ],
        "hi": [
            "स्क्रीन ऑन करो (STD)", "स्क्रीन चालू करो (STD)", "स्क्रीन जगाओ (DL)",
            "डिस्प्ले ऑन करो (UP)", "स्क्रीन चालू करा (MH)", "स्क्रीन ऑन करा (BH)",
            "स्क्रीन चालू कर बीडू (MH)", "स्क्रीन ऑन कर ना (HYD)"
        ],
        "hi_hinglish": [
            "turn on screen kar", "wake screen kar do bhai", "screen on karo yaar",
            "light up screen kar na", "display on kar de"
        ]
    },
    {
        "id": "SCREEN_OFF",
        "category": "DISPLAY AND BRIGHTNESS",
        "requires_accessibility": True,
        "requires_internet": False,
        "slot": None,
        "en": [
            "turn off screen", "sleep", "screen off", "lock screen",
            "turn off display", "sleep now", "screen sleep"
        ],
        "te": [
            "స్క్రీన్ ఆఫ్ చెయ్యి (STD)", "డిస్ప్లే ఆఫ్ చెయ్యి (STD)", "స్క్రీన్ నిద్రపుచ్చు (CA)",
            "స్క్రీన్ బంద్ చెయ్ (TG)", "డిస్ప్లే లైట్ ఆపేయి (RS)", "స్క్రీన్ ఆఫ్ చేసి చూపు (UA)",
            "స్క్రీన్ లాక్ చెయ్ (TG)", "స్క్రీన్ ఆర్పేయి (CA)"
        ],
        "te_tenglish": [
            "turn off screen cheyyi", "screen sleep cheskorey", "screen off cheyyavoy",
            "lock screen chesi chupu", "screen off cheyyi bhai"
        ],
        "hi": [
            "स्क्रीन ऑफ करो (STD)", "स्क्रीन बंद करो (STD)", "स्क्रीन सुलाओ (DL)",
            "डिस्प्ले बंद करो (UP)", "स्क्रीन बंद करा (MH)", "स्क्रीन ऑफ करा (BH)",
            "स्क्रीन बंद कर बीडू (MH)", "स्क्रीन ऑफ कर ना (HYD)"
        ],
        "hi_hinglish": [
            "turn off screen kar", "screen sleep kar do bhai", "screen off karo yaar",
            "lock screen kar na", "display off kar de"
        ]
    },
    {
        "id": "FONT_SIZE_SMALL",
        "category": "DISPLAY AND BRIGHTNESS",
        "requires_accessibility": True,
        "requires_internet": False,
        "slot": None,
        "en": [
            "small font", "smaller text", "decrease font size",
            "smaller font size", "font size small"
        ],
        "te": [
            "చిన్న అక్షరాలు పెట్టు (STD)", "ఫాంట్ సైజ్ తగ్గించు (STD)", "అక్షరాల సైజ్ చిన్నగా చెయ్ (CA)",
            "ఫాంట్ సైజ్ తక్కువ చెయ్యి (TG)", "అక్షరాలు చిన్నవి ఇయ్యి (RS)", "చిన్న ఫాంట్ పెట్టు (STD)",
            "ఫాంట్ సైజ్ చిన్నగా చేసి చూపు (UA)", "అక్షరాలు చిన్నగా పెట్టు (TG)"
        ],
        "te_tenglish": [
            "small font cheyyi", "decrease font size cheskorey", "smaller text cheyyavoy",
            "font size small chesi chupu", "small font pettu bhai"
        ],
        "hi": [
            "छोटे अक्षर करो (STD)", "फॉन्ट साइज कम करो (STD)", "अक्षर छोटे करो (DL)",
            "फॉन्ट छोटा करो (UP)", "फॉन्ट आकार लहान करा (MH)", "अक्षर छोटा करा (BH)",
            "फॉन्ट साइज छोटा कर बीडू (MH)", "छोटे फॉन्ट लगा ना (HYD)"
        ],
        "hi_hinglish": [
            "small font kar", "decrease font size kar do bhai", "small font karo yaar",
            "smaller text kar na", "font size small kar de"
        ]
    },
    {
        "id": "FONT_SIZE_DEFAULT",
        "category": "DISPLAY AND BRIGHTNESS",
        "requires_accessibility": True,
        "requires_internet": False,
        "slot": None,
        "en": [
            "default font size", "normal font", "reset font size",
            "medium font size", "normal text size"
        ],
        "te": [
            "సాధారణ అక్షరాలు పెట్టు (STD)", "ఫాంట్ సైజ్ రీసెట్ చెయ్యి (STD)", "మామూలు ఫాంట్ సైజ్ పెట్టు (CA)",
            "నార్మల్ ఫాంట్ సైజ్ ఇయ్యి (TG)", "సాధారణ సైజుకి మార్చు (RS)", "డిఫాల్ట్ ఫాంట్ సైజ్ పెట్టు (STD)",
            "నార్మల్ ఫాంట్ చేసి చూపు (UA)", "సాధారణ అక్షరాల సైజు ఇయ్యి (TG)"
        ],
        "te_tenglish": [
            "default font size cheyyi", "normal font cheskorey", "reset font size cheyyavoy",
            "medium font size chesi chupu", "normal font pettu bhai"
        ],
        "hi": [
            "सामान्य फॉन्ट साइज करो (STD)", "डिफ़ॉल्ट फॉन्ट साइज लगाओ (STD)", "अक्षर सामान्य करो (DL)",
            "फॉन्ट रीसेट करो (UP)", "सामान्य फॉन्ट आकार करा (MH)", "साधारण अक्षर करा (BH)",
            "डिफ़ॉल्ट फॉन्ट कर बीडू (MH)", "नॉर्मल फॉन्ट लगा ना (HYD)"
        ],
        "hi_hinglish": [
            "default font size kar", "normal font kar do bhai", "reset font size karo yaar",
            "medium font size kar na", "normal text size kar de"
        ]
    },
    {
        "id": "FONT_SIZE_LARGE",
        "category": "DISPLAY AND BRIGHTNESS",
        "requires_accessibility": True,
        "requires_internet": False,
        "slot": None,
        "en": [
            "large font", "bigger text", "increase font size",
            "larger font size", "font size large", "text bigger"
        ],
        "te": [
            "పెద్ద అక్షరాలు పెట్టు (STD)", "ఫాంట్ సైజ్ పెంచు (STD)", "అక్షరాల సైజ్ పెద్దగా చెయ్ (CA)",
            "ఫాంట్ సైజ్ ఎక్కువ చెయ్యి (TG)", "అక్షరాలు పెద్దవి ఇయ్యి (RS)", "పెద్ద ఫాంట్ పెట్టు (STD)",
            "ఫాంట్ సైజ్ పెద్దగా చేసి చూపు (UA)", "అక్షరాలు పెద్దగా పెట్టు (TG)"
        ],
        "te_tenglish": [
            "large font cheyyi", "increase font size cheskorey", "bigger text cheyyavoy",
            "font size large chesi chupu", "large font pettu bhai"
        ],
        "hi": [
            "बड़े अक्षर करो (STD)", "फॉन्ट साइज बढ़ाओ (STD)", "अक्षर बड़े करो (DL)",
            "फॉन्ट बड़ा करो (UP)", "फॉन्ट आकार मोठा करा (MH)", "अक्षर बड़ा करा (BH)",
            "फॉन्ट साइज बड़ा कर बीडू (MH)", "बड़े फॉन्ट लगा ना (HYD)"
        ],
        "hi_hinglish": [
            "large font kar", "increase font size kar do bhai", "large font karo yaar",
            "bigger text kar na", "font size large kar de"
        ]
    },
    {
        "id": "FONT_SIZE_LARGEST",
        "category": "DISPLAY AND BRIGHTNESS",
        "requires_accessibility": True,
        "requires_internet": False,
        "slot": None,
        "en": [
            "largest font", "biggest text", "maximum font size",
            "font size largest", "text biggest"
        ],
        "te": [
            "అతి పెద్ద అక్షరాలు పెట్టు (STD)", "గరిష్ట ఫాంట్ సైజ్ పెట్టు (STD)", "అక్షరాల సైజ్ చాలా పెద్దగా చెయ్ (CA)",
            "ఫాంట్ సైజ్ ఫుల్ పెంచు (TG)", "అక్షరాలు అతి పెద్దవి ఇయ్యి (RS)", "లార్జెస్ట్ ఫాంట్ పెట్టు (STD)",
            "ఫాంట్ సైజ్ మాగ్జిమమ్ చేసి చూపు (UA)", "అక్షరాలు అతి పెద్దవి పెట్టు (TG)"
        ],
        "te_tenglish": [
            "largest font cheyyi", "maximum font size cheskorey", "biggest text cheyyavoy",
            "font size largest chesi chupu", "biggest font pettu bhai"
        ],
        "hi": [
            "सबसे बड़े अक्षर करो (STD)", "अधिकतम फॉन्ट साइज लगाओ (STD)", "अक्षर एकदम बड़े करो (DL)",
            "फॉन्ट सबसे बड़ा करो (UP)", "सर्वात मोठा फॉन्ट आकार करा (MH)", "सबले बड़ा अक्षर करा (BH)",
            "फॉन्ट साइज सबसे बड़ा कर बीडू (MH)", "सबसे बड़े फॉन्ट लगा ना (HYD)"
        ],
        "hi_hinglish": [
            "largest font kar", "maximum font size kar do bhai", "biggest text karo yaar",
            "font size largest kar na", "maximum font kar de"
        ]
    },
    {
        "id": "DISPLAY_SIZE_SMALL",
        "category": "DISPLAY AND BRIGHTNESS",
        "requires_accessibility": True,
        "requires_internet": False,
        "slot": None,
        "en": [
            "small display size", "smaller icons", "decrease display size",
            "compact display", "smaller screen elements"
        ],
        "te": [
            "చిన్న డిస్ప్లే సైజ్ పెట్టు (STD)", "ఐకాన్లు చిన్నవి చెయ్యి (STD)", "స్క్రీన్ ఎలిమెంట్స్ చిన్నవి చెయ్ (CA)",
            "డిస్ప్లే సైజ్ తగ్గించు (TG)", "చిన్న డిస్ప్లే ఇయ్యి (RS)", "కాంపాక్ట్ డిస్ప్లే పెట్టు (STD)",
            "డిస్ప్లే సైజ్ చిన్నగా చేసి చూపు (UA)", "ఐకాన్లు చిన్నవి పెట్టు (TG)"
        ],
        "te_tenglish": [
            "small display size cheyyi", "smaller icons cheskorey", "decrease display size cheyyavoy",
            "compact display chesi chupu", "small display pettu bhai"
        ],
        "hi": [
            "छोटा डिस्प्ले साइज करो (STD)", "आइकन छोटे करो (STD)", "डिस्प्ले साइज कम करो (DL)",
            "स्क्रीन एलिमेंट्स छोटे करो (UP)", "लहान डिस्प्ले आकार करा (MH)", "डिस्प्ले छोटा करा (BH)",
            "डिस्प्ले साइज छोटा कर बीडू (MH)", "छोटे आइकन लगा ना (HYD)"
        ],
        "hi_hinglish": [
            "small display size kar", "smaller icons kar do bhai", "decrease display size karo yaar",
            "compact display kar na", "display size small kar de"
        ]
    },
    {
        "id": "DISPLAY_SIZE_DEFAULT",
        "category": "DISPLAY AND BRIGHTNESS",
        "requires_accessibility": True,
        "requires_internet": False,
        "slot": None,
        "en": [
            "default display size", "normal display size", "reset display size",
            "normal icon size"
        ],
        "te": [
            "సాధారణ డిస్ప్లే సైజ్ పెట్టు (STD)", "మామూలు ఐకాన్ సైజ్ పెట్టు (STD)", "డిస్ప్లే సైజ్ రీసెట్ చెయ్యి (CA)",
            "నార్మల్ డిస్ప్లే సైజ్ ఇయ్యి (TG)", "సాధారణ సైజు డిస్ప్లే పెట్టు (RS)", "డిఫాల్ట్ డిస్ప్లే సైజ్ ఇయ్యి (STD)",
            "నార్మల్ డిస్ప్లే చేసి చూపు (UA)", "సాధారణ ఐకాన్లు పెట్టు (TG)"
        ],
        "te_tenglish": [
            "default display size cheyyi", "normal display size cheskorey", "reset display size cheyyavoy",
            "normal icon size chesi chupu", "normal display pettu bhai"
        ],
        "hi": [
            "सामान्य डिस्प्ले साइज करो (STD)", "डिफ़ॉल्ट डिस्प्ले साइज लगाओ (STD)", "आइकन सामान्य करो (DL)",
            "डिस्प्ले साइज रीसेट करो (UP)", "सामान्य डिस्प्ले आकार करा (MH)", "साधारण डिस्प्ले करा (BH)",
            "डिफ़ॉल्ट डिस्प्ले साइज कर बीडू (MH)", "नॉर्मल डिस्प्ले लगा ना (HYD)"
        ],
        "hi_hinglish": [
            "default display size kar", "normal display size kar do bhai", "reset display size karo yaar",
            "normal icon size kar na", "display size normal kar de"
        ]
    },
    {
        "id": "DISPLAY_SIZE_LARGE",
        "category": "DISPLAY AND BRIGHTNESS",
        "requires_accessibility": True,
        "requires_internet": False,
        "slot": None,
        "en": [
            "large display size", "bigger icons", "increase display size",
            "larger screen elements", "bigger interface"
        ],
        "te": [
            "పెద్ద డిస్ప్లే సైజ్ పెట్టు (STD)", "ఐకాన్లు పెద్దవి చెయ్యి (STD)", "స్క్రీన్ ఎలిమెంట్స్ పెద్దవి చెయ్ (CA)",
            "డిస్ప్లే సైజ్ పెంచు (TG)", "పెద్ద డిస్ప్లే ఇయ్యి (RS)", "లార్జ్ డిస్ప్లే పెట్టు (STD)",
            "డిస్ప్లే సైజ్ పెద్దగా చేసి చూపు (UA)", "ఐకాన్లు పెద్దవి పెట్టు (TG)"
        ],
        "te_tenglish": [
            "large display size cheyyi", "bigger icons cheskorey", "increase display size cheyyavoy",
            "larger screen elements chesi chupu", "large display pettu bhai"
        ],
        "hi": [
            "बड़ा डिस्प्ले साइज करो (STD)", "आइकन बड़े करो (STD)", "डिस्प्ले साइज बढ़ाओ (DL)",
            "स्क्रीन एलिमेंट्स बड़े करो (UP)", "मोठा डिस्प्ले आकार करा (MH)", "डिस्प्ले बड़ा करा (BH)",
            "डिस्प्ले साइज बड़ा कर बीडू (MH)", "बड़े आइकन लगा ना (HYD)"
        ],
        "hi_hinglish": [
            "large display size kar", "bigger icons kar do bhai", "increase display size karo yaar",
            "larger screen elements kar na", "display size large kar de"
        ]
    },
    {
        "id": "SCREENSHOT",
        "category": "DISPLAY AND BRIGHTNESS",
        "requires_accessibility": True,
        "requires_internet": False,
        "slot": None,
        "en": [
            "screenshot", "take a screenshot", "take screenshot", "capture screen",
            "screen capture", "capture the screen", "screenshot please",
            "take a screen capture", "screenie", "snap the screen",
            "grab a screenshot", "take a snap of the screen"
        ],
        "te": [
            "స్క్రీన్‌షాట్ తీయి (STD)", "స్క్రీన్ క్యాప్చర్ చెయ్యి (STD)", "స్క్రీన్‌షాట్ ఫోటో తీయి (CA)",
            "స్క్రీన్ ని స్నాప్ చెయ్ (TG)", "స్క్రీన్ కాపీ తీయి (RS)", "స్క్రీన్‌షాట్ పట్టుకో (STD)",
            "స్క్రీన్‌షాట్ తీసి చూపు (UA)", "స్క్రీన్ ఫోటో తీయి (TG)"
        ],
        "te_tenglish": [
            "screenshot teyyi", "take screenshot cheskorey", "capture screen cheyyavoy",
            "snap screen chesi chupu", "screenshot teyyi bhai"
        ],
        "hi": [
            "स्क्रीनशॉट लो (STD)", "स्क्रीन कैप्चर करो (STD)", "स्क्रीनशॉट खींचो (DL)",
            "स्क्रीन का फोटो लो (UP)", "स्क्रीनशॉट घ्या (MH)", "स्क्रीनशॉट लेव (BH)",
            "स्क्रीनशॉट खींच बीडू (MH)", "स्क्रीनशॉट ले ना (HYD)"
        ],
        "hi_hinglish": [
            "screenshot le", "take screenshot kar do bhai", "screen capture karo yaar",
            "snap screen kar na", "screenshot kheench de"
        ]
    },
    {
        "id": "SCREEN_RECORD_START",
        "category": "DISPLAY AND BRIGHTNESS",
        "requires_accessibility": True,
        "requires_internet": False,
        "slot": None,
        "en": [
            "start screen recording", "record screen", "screen record",
            "begin screen record", "record my screen", "screen recorder on",
            "capture my screen as video"
        ],
        "te": [
            "స్క్రీన్ రికార్డింగ్ ప్రారంభించు (STD)", "స్క్రీన్ రికార్డ్ చెయ్యి (STD)", "స్క్రీన్ వీడియో తీయి (CA)",
            "స్క్రీన్ రికార్డర్ ఆన్ చెయ్ (TG)", "స్క్రీన్ వీడియో రికార్డింగ్ మొదలుపెట్టు (RS)", "స్క్రీన్ రికార్డ్ మొదలుపెట్టు (STD)",
            "స్క్రీన్ రికార్డింగ్ ఆన్ చేసి చూపు (UA)", "స్క్రీన్ వీడియో మొదలెట్టు (TG)"
        ],
        "te_tenglish": [
            "start screen recording cheyyi", "record screen cheskorey", "screen record start cheyyavoy",
            "screen recording on chesi chupu", "screen record pettu bhai"
        ],
        "hi": [
            "स्क्रीन रिकॉर्डिंग शुरू करो (STD)", "स्क्रीन रिकॉर्ड करो (STD)", "स्क्रीन रिकॉर्डर चालू करो (DL)",
            "स्क्रीन का वीडियो बनाओ (UP)", "स्क्रीन रेकॉर्डिंग सुरू करा (MH)", "स्क्रीन रिकॉर्डिंग चालू करा (BH)",
            "स्क्रीन रिकॉर्डिंग चालू कर बीडू (MH)", "स्क्रीन रिकॉर्ड कर ना (HYD)"
        ],
        "hi_hinglish": [
            "start screen recording kar", "record screen kar do bhai", "screen record karo yaar",
            "screen recorder on kar na", "screen video recording shuru kar de"
        ]
    },
    {
        "id": "SCREEN_RECORD_STOP",
        "category": "DISPLAY AND BRIGHTNESS",
        "requires_accessibility": True,
        "requires_internet": False,
        "slot": None,
        "en": [
            "stop screen recording", "stop recording screen",
            "end screen record", "screen recorder off", "stop capturing screen"
        ],
        "te": [
            "స్క్రీన్ రికార్డింగ్ ఆపు (STD)", "స్క్రీన్ రికార్డ్ ముగించు (STD)", "స్క్రీన్ వీడియో తీయడం ఆపేయి (CA)",
            "స్క్రీన్ రికార్డర్ బంద్ చెయ్ (TG)", "స్క్రీన్ వీడియో ఆపేయి (RS)", "స్క్రీన్ రికార్డ్ పూర్తి చెయ్యి (STD)",
            "స్క్రీన్ రికార్డింగ్ ఆఫ్ చేసి చూపు (UA)", "రికార్డింగ్ ఆపు (TG)"
        ],
        "te_tenglish": [
            "stop screen recording cheyyi", "screen recording stop cheskorey", "screen record end cheyyavoy",
            "screen recorder off chesi chupu", "screen record aapu bhai"
        ],
        "hi": [
            "स्क्रीन रिकॉर्डिंग बंद करो (STD)", "स्क्रीन रिकॉर्डिंग रोको (STD)", "स्क्रीन रिकॉर्डर ऑफ करो (DL)",
            "स्क्रीन का वीडियो बंद करो (UP)", "स्क्रीन रेकॉर्डिंग थांबवा (MH)", "स्क्रीन रिकॉर्डिंग रोक देब (BH)",
            "स्क्रीन रिकॉर्डिंग बंद कर बीडू (MH)", "स्क्रीन रिकॉर्डिंग रोक ना (HYD)"
        ],
        "hi_hinglish": [
            "stop screen recording kar", "record screen stop kar do bhai", "screen record band karo yaar",
            "screen recorder off kar na", "screen recording band kar de"
        ]
    }
]

print("Base definitions ready:", len(COMMAND_DEFINITIONS))
