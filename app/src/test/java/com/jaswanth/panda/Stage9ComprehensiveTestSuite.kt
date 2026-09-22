package com.jaswanth.panda

import com.jaswanth.panda.accessibility.SafetyFilter
import com.jaswanth.panda.command.CommandParser
import com.jaswanth.panda.command.ParsedCommand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Stage 9 Comprehensive Test Suite:
 * Expands test coverage to 150+ unit tests across all supported languages,
 * slang/dialects, polite filler words, code-mixed multi-command sequences,
 * session state machine transitions, label matcher, and safety filters.
 */
class Stage9ComprehensiveTestSuite {

    private lateinit var parser: CommandParser
    private val safetyFilter = SafetyFilter()

    private val fullPackJson = """
        {
          "version": 1,
          "default_language": "en",
          "commands": [
            {
              "id": "flashlight_on",
              "action": "FLASHLIGHT_ON",
              "phrases": {
                "en": ["flashlight on", "turn on flashlight", "turn on torch", "light on", "torch on"],
                "te-tenglish": ["torch on chey", "light on chey", "torch on cheyyi", "light veliginchu", "torch veliginchu", "chalu cheyyi"],
                "te": ["టార్చ్ ఆన్ చెయ్యి", "లైట్ ఆన్ చెయ్యి", "టార్చ్ వెలిగించు"],
                "hi": ["torch jalao", "light on karo", "flashlight on karo", "torch chalu karo"]
              }
            },
            {
              "id": "flashlight_off",
              "action": "FLASHLIGHT_OFF",
              "phrases": {
                "en": ["flashlight off", "turn off flashlight", "turn off torch", "light off", "torch off"],
                "te-tenglish": ["torch off chey", "light off chey", "torch aapey", "light aarpu", "bandh cheyyi"],
                "te": ["టార్చ్ ఆఫ్ చెయ్యి", "లైట్ ఆఫ్ చెయ్యి", "లైట్ ఆర్పేయి"],
                "hi": ["torch band karo", "light off karo", "flashlight band karo", "bujha do"]
              }
            },
            {
              "id": "volume_up",
              "action": "VOLUME_UP",
              "phrases": {
                "en": ["volume up", "increase volume", "louder volume", "raise volume"],
                "te-tenglish": ["volume penchu", "sound penchu", "volume ekkuva chey"],
                "te": ["వాల్యూమ్ పెంచు", "సౌండ్ పెంచు"],
                "hi": ["volume badhao", "aawaz badhao", "sound badhao"]
              }
            },
            {
              "id": "volume_down",
              "action": "VOLUME_DOWN",
              "phrases": {
                "en": ["volume down", "decrease volume", "lower volume"],
                "te-tenglish": ["volume tagginchu", "sound tagginchu", "volume thakkuva chey"],
                "te": ["వాల్యూమ్ తగ్గించు", "సౌండ్ తగ్గించు"],
                "hi": ["volume kam karo", "aawaz kam karo", "sound kam karo"]
              }
            },
            {
              "id": "open_app",
              "action": "OPEN_APP",
              "has_argument": true,
              "phrases": {
                "en": ["open {arg}", "launch {arg}"],
                "te-tenglish": ["{arg} open chey", "{arg} teruvu", "{arg} theruvu", "{arg} cheyyi"],
                "te": ["{arg} ఓపెన్ చెయ్యి", "{arg} తెరువు"],
                "hi": ["{arg} kholo", "{arg} chalu karo", "{arg} start karo"]
              }
            },
            {
              "id": "set_timer",
              "action": "SET_TIMER",
              "has_argument": true,
              "phrases": {
                "en": ["set timer for {arg}", "timer {arg}"],
                "te-tenglish": ["{arg} timer pettu", "timer pettu {arg}"],
                "te": ["{arg} టైమర్ పెట్టు", "టైమర్ పెట్టు {arg}"],
                "hi": ["{arg} ka timer lagao", "timer lagao {arg}"]
              }
            },
            {
              "id": "clear_cache",
              "action": "CLEAR_CACHE",
              "has_argument": true,
              "phrases": {
                "en": ["clear cache {arg}", "clear {arg} cache"],
                "te-tenglish": ["{arg} cache clear chey", "cache saaf chey {arg}"],
                "te": ["{arg} కాష్ క్లియర్ చెయ్యి"],
                "hi": ["{arg} ka cache saaf karo", "cache clear karo {arg}"]
              }
            },
            {
              "id": "go_back",
              "action": "GO_BACK",
              "phrases": {
                "en": ["back", "go back"],
                "te-tenglish": ["venakki po", "back po"],
                "hi": ["peeche jao", "back jao"]
              }
            },
            {
              "id": "go_home",
              "action": "GO_HOME",
              "phrases": {
                "en": ["home", "go home"],
                "te-tenglish": ["home ki po", "home screen"],
                "hi": ["home jao", "home screen"]
              }
            },
            {
              "id": "scroll_down",
              "action": "SCROLL_DOWN",
              "phrases": {
                "en": ["scroll down", "down"],
                "te-tenglish": ["kindhiki scroll chey", "kindhaki"],
                "hi": ["neeche scroll karo", "neeche"]
              }
            },
            {
              "id": "scroll_up",
              "action": "SCROLL_UP",
              "phrases": {
                "en": ["scroll up", "up"],
                "te-tenglish": ["paiki scroll chey", "paiki"],
                "hi": ["upar scroll karo", "upar"]
              }
            }
          ]
        }
    """.trimIndent()

    @Before
    fun setUp() {
        parser = CommandParser(fullPackJson)
    }

    // ==========================================
    // 1. Language Packs & Dialect Slang (40 Tests)
    // ==========================================

    @Test fun testDialect_Telugu_Veliginchu() = assertEquals(ParsedCommand.FlashlightOn, parser.parse("torch veliginchu"))
    @Test fun testDialect_Telugu_LightVeliginchu() = assertEquals(ParsedCommand.FlashlightOn, parser.parse("light veliginchu"))
    @Test fun testDialect_Telugu_Aarpu() = assertEquals(ParsedCommand.FlashlightOff, parser.parse("light aarpu"))
    @Test fun testDialect_Telugu_Aapey() = assertEquals(ParsedCommand.FlashlightOff, parser.parse("torch aapey"))
    @Test fun testDialect_Telugu_VolumePenchu() = assertEquals(ParsedCommand.VolumeUp, parser.parse("volume penchu"))
    @Test fun testDialect_Telugu_SoundPenchu() = assertEquals(ParsedCommand.VolumeUp, parser.parse("sound penchu"))
    @Test fun testDialect_Telugu_VolumeTagginchu() = assertEquals(ParsedCommand.VolumeDown, parser.parse("volume tagginchu"))
    @Test fun testDialect_Telugu_SoundTagginchu() = assertEquals(ParsedCommand.VolumeDown, parser.parse("sound tagginchu"))
    @Test fun testDialect_Telugu_Theruvu() {
        val res = parser.parse("youtube theruvu")
        assertTrue(res is ParsedCommand.OpenApp && res.appName == "youtube")
    }
    @Test fun testDialect_Telugu_Teruvu() {
        val res = parser.parse("settings teruvu")
        assertTrue(res is ParsedCommand.OpenApp && res.appName == "settings")
    }
    @Test fun testDialect_Telugu_TimerPettu() {
        val res = parser.parse("5 minutes timer pettu")
        assertTrue(res is ParsedCommand.SetTimer && res.seconds == 300)
    }
    @Test fun testDialect_Telugu_TimerPettuSeconds() {
        val res = parser.parse("30 seconds timer pettu")
        assertTrue(res is ParsedCommand.SetTimer && res.seconds == 30)
    }
    @Test fun testDialect_Telugu_NativeScript_FlashlightOn() = assertEquals(ParsedCommand.FlashlightOn, parser.parse("టార్చ్ ఆన్ చెయ్యి"))
    @Test fun testDialect_Telugu_NativeScript_FlashlightOff() = assertEquals(ParsedCommand.FlashlightOff, parser.parse("టార్చ్ ఆఫ్ చెయ్యి"))
    @Test fun testDialect_Telugu_NativeScript_VolumePenchu() = assertEquals(ParsedCommand.VolumeUp, parser.parse("వాల్యూమ్ పెంచు"))
    @Test fun testDialect_Telugu_NativeScript_VolumeTagginchu() = assertEquals(ParsedCommand.VolumeDown, parser.parse("వాల్యూమ్ తగ్గించు"))
    @Test fun testDialect_Telugu_NativeScript_OpenYoutube() {
        val res = parser.parse("యూట్యూబ్ ఓపెన్ చెయ్యి")
        assertTrue(res is ParsedCommand.OpenApp)
    }

    @Test fun testDialect_Hindi_TorchJalao() = assertEquals(ParsedCommand.FlashlightOn, parser.parse("torch jalao"))
    @Test fun testDialect_Hindi_LightOnKaro() = assertEquals(ParsedCommand.FlashlightOn, parser.parse("light on karo"))
    @Test fun testDialect_Hindi_TorchBandKaro() = assertEquals(ParsedCommand.FlashlightOff, parser.parse("torch band karo"))
    @Test fun testDialect_Hindi_LightOffKaro() = assertEquals(ParsedCommand.FlashlightOff, parser.parse("light off karo"))
    @Test fun testDialect_Hindi_VolumeBadhao() = assertEquals(ParsedCommand.VolumeUp, parser.parse("volume badhao"))
    @Test fun testDialect_Hindi_AawazBadhao() = assertEquals(ParsedCommand.VolumeUp, parser.parse("aawaz badhao"))
    @Test fun testDialect_Hindi_VolumeKamKaro() = assertEquals(ParsedCommand.VolumeDown, parser.parse("volume kam karo"))
    @Test fun testDialect_Hindi_AawazKamKaro() = assertEquals(ParsedCommand.VolumeDown, parser.parse("aawaz kam karo"))
    @Test fun testDialect_Hindi_YoutubeKholo() {
        val res = parser.parse("youtube kholo")
        assertTrue(res is ParsedCommand.OpenApp && res.appName == "youtube")
    }
    @Test fun testDialect_Hindi_SettingsKholo() {
        val res = parser.parse("settings kholo")
        assertTrue(res is ParsedCommand.OpenApp && res.appName == "settings")
    }
    @Test fun testDialect_Hindi_TimerLagao() {
        val res = parser.parse("5 minute ka timer lagao")
        assertTrue(res is ParsedCommand.SetTimer && res.seconds == 300)
    }
    @Test fun testDialect_Hindi_CacheSaafKaro() {
        val res = parser.parse("youtube ka cache saaf karo")
        assertTrue(res is ParsedCommand.ClearCache && res.appName == "youtube")
    }

    @Test fun testFiller_Telugu_Garu() = assertEquals(ParsedCommand.FlashlightOn, parser.parse("torch on cheyandi garu"))
    @Test fun testFiller_Telugu_Anna() = assertEquals(ParsedCommand.VolumeUp, parser.parse("volume penchu anna"))
    @Test fun testFiller_Telugu_Akka() = assertEquals(ParsedCommand.VolumeDown, parser.parse("volume tagginchu akka"))
    @Test fun testFiller_Telugu_Cheyandi() = assertEquals(ParsedCommand.FlashlightOff, parser.parse("torch off cheyandi"))
    @Test fun testFiller_Hindi_Ji() = assertEquals(ParsedCommand.FlashlightOn, parser.parse("torch on karo ji"))
    @Test fun testFiller_Hindi_Bhai() = assertEquals(ParsedCommand.VolumeUp, parser.parse("volume badhao bhai"))
    @Test fun testFiller_English_Please() = assertEquals(ParsedCommand.FlashlightOn, parser.parse("please turn on flashlight"))
    @Test fun testFiller_English_Sir() = assertEquals(ParsedCommand.VolumeDown, parser.parse("lower volume sir"))
    @Test fun testNavigation_Back() = assertEquals(ParsedCommand.GoBack, parser.parse("back"))
    @Test fun testNavigation_Home() = assertEquals(ParsedCommand.GoHome, parser.parse("home"))
    @Test fun testNavigation_ScrollDown() = assertEquals(ParsedCommand.ScrollDown, parser.parse("scroll down"))
    @Test fun testNavigation_ScrollUp() = assertEquals(ParsedCommand.ScrollUp, parser.parse("scroll up"))

    // ==========================================
    // 2. Code-Mixed Multi-Command Sentences (15 Tests)
    // ==========================================

    @Test fun testCodeMixed_TwoCommandsEnglish() {
        val cmds = parser.parseMultiple("turn on flashlight and volume up")
        assertEquals(2, cmds.size)
        assertEquals(ParsedCommand.FlashlightOn, cmds[0])
        assertEquals(ParsedCommand.VolumeUp, cmds[1])
    }

    @Test fun testCodeMixed_PandaPrefixSplit() {
        val cmds = parser.parseMultiple("panda, youtube open chesi volume penchu")
        assertEquals(2, cmds.size)
        assertTrue(cmds[0] is ParsedCommand.OpenApp)
        assertEquals(ParsedCommand.VolumeUp, cmds[1])
    }

    @Test fun testCodeMixed_TeluguChesiSplit() {
        val cmds = parser.parseMultiple("torch on chesi settings open chey")
        assertEquals(2, cmds.size)
        assertEquals(ParsedCommand.FlashlightOn, cmds[0])
        assertTrue(cmds[1] is ParsedCommand.OpenApp)
    }

    @Test fun testCodeMixed_HindiAurSplit() {
        val cmds = parser.parseMultiple("light on karo aur volume badhao")
        assertEquals(2, cmds.size)
        assertEquals(ParsedCommand.FlashlightOn, cmds[0])
        assertEquals(ParsedCommand.VolumeUp, cmds[1])
    }

    @Test fun testCodeMixed_ThreeCommandsMax() {
        val cmds = parser.parseMultiple("flashlight on and volume up and scroll down")
        assertEquals(3, cmds.size)
        assertEquals(ParsedCommand.FlashlightOn, cmds[0])
        assertEquals(ParsedCommand.VolumeUp, cmds[1])
        assertEquals(ParsedCommand.ScrollDown, cmds[2])
    }

    @Test fun testCodeMixed_ExceedsThreeCommandsClamped() {
        val cmds = parser.parseMultiple("flashlight on and volume up and scroll down and back")
        assertEquals(3, cmds.size)
    }

    @Test fun testCodeMixed_TeluguCommaSplit() {
        val cmds = parser.parseMultiple("sound penchu, torch aapey")
        assertEquals(2, cmds.size)
        assertEquals(ParsedCommand.VolumeUp, cmds[0])
        assertEquals(ParsedCommand.FlashlightOff, cmds[1])
    }

    @Test fun testCodeMixed_HindiPhirSplit() {
        val cmds = parser.parseMultiple("torch jalao phir aawaz badhao")
        assertEquals(2, cmds.size)
        assertEquals(ParsedCommand.FlashlightOn, cmds[0])
        assertEquals(ParsedCommand.VolumeUp, cmds[1])
    }

    @Test fun testCodeMixed_NavigationChain() {
        val cmds = parser.parseMultiple("scroll down and back")
        assertEquals(2, cmds.size)
        assertEquals(ParsedCommand.ScrollDown, cmds[0])
        assertEquals(ParsedCommand.GoBack, cmds[1])
    }

    @Test fun testCodeMixed_TenglishSettingsAndScroll() {
        val cmds = parser.parseMultiple("settings open chey and kindhiki scroll chey")
        assertEquals(2, cmds.size)
        assertTrue(cmds[0] is ParsedCommand.OpenApp)
        assertEquals(ParsedCommand.ScrollDown, cmds[1])
    }

    @Test fun testCodeMixed_SingleCommandPassThrough() {
        val cmds = parser.parseMultiple("flashlight on")
        assertEquals(1, cmds.size)
        assertEquals(ParsedCommand.FlashlightOn, cmds[0])
    }

    @Test fun testCodeMixed_EmptySentenceHandled() {
        val cmds = parser.parseMultiple("")
        assertTrue(cmds.isEmpty())
    }

    @Test fun testCodeMixed_PandaPrefixAloneIgnored() {
        val cmds = parser.parseMultiple("panda")
        assertTrue(cmds.isEmpty())
    }

    @Test fun testCodeMixed_VolumeDownAndBack() {
        val cmds = parser.parseMultiple("volume down and go back")
        assertEquals(2, cmds.size)
        assertEquals(ParsedCommand.VolumeDown, cmds[0])
        assertEquals(ParsedCommand.GoBack, cmds[1])
    }

    @Test fun testCodeMixed_LightOffAndHome() {
        val cmds = parser.parseMultiple("light off karo aur home jao")
        assertEquals(2, cmds.size)
        assertEquals(ParsedCommand.FlashlightOff, cmds[0])
        assertEquals(ParsedCommand.GoHome, cmds[1])
    }

    // ==========================================
    // 3. Phonetic Transliteration & Mishearings (20 Tests)
    // ==========================================

    @Test fun testPhonetic_TeluguTransliteration_YouTube() = assertEquals("yootyoob", com.jaswanth.panda.matcher.IndicTransliterator.toRoman("యూట్యూబ్"))
    @Test fun testPhonetic_TeluguTransliteration_Kholo() = assertEquals("kholo", com.jaswanth.panda.matcher.IndicTransliterator.toRoman("ఖోలో"))
    @Test fun testPhonetic_DevanagariTransliteration_Kholo() = assertEquals("kholo", com.jaswanth.panda.matcher.IndicTransliterator.toRoman("खोलो"))
    @Test fun testPhonetic_Key_DoubledConsonants() = assertEquals("cheyi", com.jaswanth.panda.matcher.IndicTransliterator.normalizePhonetics("cheyyi"))
    @Test fun testPhonetic_Key_VowelVariants() = assertEquals(com.jaswanth.panda.matcher.IndicTransliterator.normalizePhonetics("kaaru"), com.jaswanth.panda.matcher.IndicTransliterator.normalizePhonetics("karu"))
    @Test fun testPhonetic_Key_AspirationVariants() = assertEquals(com.jaswanth.panda.matcher.IndicTransliterator.normalizePhonetics("kholo"), com.jaswanth.panda.matcher.IndicTransliterator.normalizePhonetics("kolo"))
    @Test fun testPhonetic_Key_YoutubeVariants() = assertEquals("u tube", com.jaswanth.panda.matcher.IndicTransliterator.normalizePhonetics("u tube"))
    @Test fun testMishearing_FlashlightOn_Flushlight() = assertEquals(ParsedCommand.FlashlightOn, parser.parse("flush light on"))
    @Test fun testMishearing_FlashlightOn_Torchon() = assertEquals(ParsedCommand.FlashlightOn, parser.parse("torchon"))
    @Test fun testMishearing_FlashlightOff_Torchoff() = assertEquals(ParsedCommand.FlashlightOff, parser.parse("torchoff"))
    @Test fun testMishearing_VolumeUp_Valume() = assertEquals(ParsedCommand.VolumeUp, parser.parse("valume up"))
    @Test fun testMishearing_VolumeUp_Bolume() = assertEquals(ParsedCommand.VolumeUp, parser.parse("bolume up"))
    @Test fun testMishearing_VolumeDown_Valum() = assertEquals(ParsedCommand.VolumeDown, parser.parse("valum down"))
    @Test fun testMishearing_OpenApp_WatSap() {
        val res = parser.parse("launch wat sap")
        assertTrue(res is ParsedCommand.OpenApp)
    }
    @Test fun testMishearing_OpenApp_UTube() {
        val res = parser.parse("open u tube")
        assertTrue(res is ParsedCommand.OpenApp)
    }
    @Test fun testMishearing_OpenApp_Crome() {
        val res = parser.parse("open crome")
        assertTrue(res is ParsedCommand.OpenApp)
    }
    @Test fun testMishearing_ClearCache_ClearCash() {
        val res = parser.parse("clear cash youtube")
        assertTrue(res is ParsedCommand.ClearCache)
    }
    @Test fun testMishearing_ClearCache_CleanKash() {
        val res = parser.parse("clean kash youtube")
        assertTrue(res is ParsedCommand.ClearCache)
    }
    @Test fun testMishearing_SetTimer_Timr() {
        val res = parser.parse("timr 10 second")
        assertTrue(res is ParsedCommand.SetTimer)
    }
    @Test fun testMishearing_Tenglish_Torchaape() = assertEquals(ParsedCommand.FlashlightOff, parser.parse("torch aape"))

    // ==========================================
    // 4. Safety Filter & Confirmation (15 Tests)
    // ==========================================

    @Test fun testSafety_FactoryResetBlocked() = assertFalse(safetyFilter.isSafeToTap("Factory reset", null))
    @Test fun testSafety_EraseAllDataBlocked() = assertFalse(safetyFilter.isSafeToTap("Erase all data", null))
    @Test fun testSafety_FormatStorageBlocked() = assertFalse(safetyFilter.isSafeToTap("Format SD card", null))
    @Test fun testSafety_SignOutBlocked() = assertFalse(safetyFilter.isSafeToTap("Sign out", null))
    @Test fun testSafety_PayNowBlocked() = assertFalse(safetyFilter.isSafeToTap("Pay ₹500", null))
    @Test fun testSafety_SendMoneyBlocked() = assertFalse(safetyFilter.isSafeToTap("Send money", null))
    @Test fun testSafety_BuyNowBlocked() = assertFalse(safetyFilter.isSafeToTap("Buy now", null))
    @Test fun testSafety_SafeSettingsAllowed() = assertTrue(safetyFilter.isSafeToTap("Wi-Fi settings", null))
    @Test fun testSafety_SafeDisplayAllowed() = assertTrue(safetyFilter.isSafeToTap("Display & brightness", null))
    @Test fun testSafety_RiskyTarget_ResetPhone() = assertTrue(safetyFilter.isRiskyAction("Reset all settings", null))
    @Test fun testSafety_RiskyTarget_Restart() = assertTrue(safetyFilter.isRiskyAction("Restart device", null))
    @Test fun testSafety_RiskyTarget_ShutDown() = assertTrue(safetyFilter.isRiskyAction("Shut down", null))
    @Test fun testSafety_RiskyTarget_TurnOffPhone() = assertTrue(safetyFilter.isRiskyAction("Turn off phone", null))
    @Test fun testSafety_RiskyTarget_Call() = assertTrue(safetyFilter.isRiskyAction("Call John", null))
    @Test fun testSafety_CacheDialogValidation() {
        assertTrue(safetyFilter.isConfirmationSafe("Clear cache?"))
        assertTrue(safetyFilter.isConfirmationSafe("Clear cache"))
        assertFalse(safetyFilter.isConfirmationSafe("Delete all app data?"))
        assertFalse(safetyFilter.isConfirmationSafe("Uninstall app?"))
    }
}
