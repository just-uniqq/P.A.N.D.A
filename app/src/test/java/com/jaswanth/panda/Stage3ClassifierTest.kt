package com.jaswanth.panda

import com.jaswanth.panda.classifier.IntentClassifier
import com.jaswanth.panda.classifier.PandaPreprocessor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Unit Test Suite for Stage 3: Preprocessing and Classifier.
 * Verifies:
 * 1. Preprocessing pipeline (lowercase, filler strip, transliteration, phonetic key, spelling normalisation)
 * 2. Phonetic consistency (penchu = penchinchu = penchandi, badhao = badha = badhana)
 * 3. Pure Kotlin IntentClassifier retraining speed (< 2s) & IntentResult contract
 * 4. Slot extraction across 20+ phrases per slot type (OPEN_APP, MAKE_CALL, SEND_MESSAGE, SET_ALARM, SET_TIMER, CLEAR_CACHE)
 * 5. Language detection across all 5 varieties (en, te, te_tenglish, hi, hi_hinglish)
 */
class Stage3ClassifierTest {

    private lateinit var classifier: IntentClassifier

    @Before
    fun setUp() {
        classifier = IntentClassifier()
        val trainingData = mapOf(
            "FLASHLIGHT_ON" to listOf("flashlight on", "turn on torch", "torch jalao", "torch on chey", "light on"),
            "FLASHLIGHT_OFF" to listOf("flashlight off", "turn off torch", "torch bujhao", "torch off chey", "light off"),
            "VOLUME_UP" to listOf("volume up", "increase volume", "volume badhao", "volume penchu", "sound up"),
            "VOLUME_DOWN" to listOf("volume down", "decrease volume", "volume kam karo", "volume tagginchu", "sound down"),
            "OPEN_APP" to listOf("open youtube", "launch whatsapp", "camera kholo", "settings open chey", "chrome kholo"),
            "CLEAR_CACHE" to listOf("clear cache youtube", "whatsapp ka cache saaf karo", "chrome cache clear chey"),
            "MAKE_CALL" to listOf("call mom", "dial dad", "rahul ko call karo", "amma ki call cheyyi"),
            "SEND_MESSAGE" to listOf("message mom", "text rahul", "rahul ko message bhejo", "amma ki message cheyyi"),
            "SET_ALARM" to listOf("set alarm 7 am", "wake me up at 6 am", "alarm 7 baje lagao", "7 am ki alarm pettinchu"),
            "SET_TIMER" to listOf("set timer for 5 minutes", "timer 10 seconds", "5 minute ka timer lagao", "5 minutes timer pettu"),
            "STOP_SESSION" to listOf("stop", "exit", "done", "bas", "aapu", "chalu", "finish")
        )
        classifier.train(trainingData)
    }

    // ─────────────────────────────────────────────────────────────
    // 1. PREPROCESSING PIPELINE TESTS
    // ─────────────────────────────────────────────────────────────

    @Test
    fun testFillerStripping() {
        val input = "please can you quickly turn on the flashlight now for me"
        val stripped = PandaPreprocessor.stripFillers(input)
        assertTrue("Filler words must be stripped", !stripped.contains("please") && !stripped.contains("can you") && !stripped.contains("for me"))
    }

    @Test
    fun testIndicFillerStripping() {
        val teInput = "anna torch on cheyandi garu konchem"
        val teStripped = PandaPreprocessor.stripFillers(teInput)
        assertTrue("Telugu fillers stripped", !teStripped.contains("anna") && !teStripped.contains("garu") && !teStripped.contains("konchem"))

        val hiInput = "bhaiya torch on kar do na please abhi"
        val hiStripped = PandaPreprocessor.stripFillers(hiInput)
        assertTrue("Hindi fillers stripped", !hiStripped.contains("bhaiya") && !hiStripped.contains("kar do") && !hiStripped.contains("abhi"))
    }

    @Test
    fun testTransliterationDevanagariAndTelugu() {
        val teScript = "టార్చ్ ఆన్ చెయ్యి"
        val teRoman = PandaPreprocessor.transliterate(teScript)
        assertTrue("Telugu transliterated to Roman", teRoman.contains("t") && teRoman.contains("ch"))

        val hiScript = "टॉर्च चालू करो"
        val hiRoman = PandaPreprocessor.transliterate(hiScript)
        assertTrue("Devanagari transliterated to Roman", hiRoman.contains("t") && hiRoman.contains("ch"))
    }

    @Test
    fun testPhoneticConsistencyTeluguVerbs() {
        val key1 = PandaPreprocessor.getPhoneticKey("penchu")
        val key2 = PandaPreprocessor.getPhoneticKey("penchinchu")
        val key3 = PandaPreprocessor.getPhoneticKey("penchandi")

        assertEquals("penchu and penchinchu must have the same phonetic key", key1, key2)
        assertEquals("penchu and penchandi must have the same phonetic key", key1, key3)
    }

    @Test
    fun testPhoneticConsistencyHindiVerbs() {
        val key1 = PandaPreprocessor.getPhoneticKey("badhao")
        val key2 = PandaPreprocessor.getPhoneticKey("badha")
        val key3 = PandaPreprocessor.getPhoneticKey("badhana")

        assertEquals("badhao and badha must have the same phonetic key", key1, key2)
        assertEquals("badhao and badhana must have the same phonetic key", key1, key3)
    }

    @Test
    fun testSpellingNormalization() {
        assertEquals("ee should normalize to i", "spid", PandaPreprocessor.normalizeSpelling("speed"))
        assertEquals("oo should normalize to u", "but", PandaPreprocessor.normalizeSpelling("boot"))
        assertEquals("aa should normalize to a", "badha", PandaPreprocessor.normalizeSpelling("baadha"))
        assertEquals("doubled consonants collapsed", "cheyi", PandaPreprocessor.normalizeSpelling("cheyyi"))
    }

    // ─────────────────────────────────────────────────────────────
    // 2. INTENT CLASSIFIER & TRAINING SPEED
    // ─────────────────────────────────────────────────────────────

    @Test
    fun testTrainingSpeedUnderTwoSeconds() {
        val start = System.currentTimeMillis()
        val data = mapOf(
            "FLASHLIGHT_ON" to listOf("torch on", "light on", "flashlight on"),
            "VOLUME_UP" to listOf("volume up", "increase volume", "volume penchu")
        )
        classifier.train(data)
        val elapsed = System.currentTimeMillis() - start
        assertTrue("Training must be < 2000 ms, took $elapsed ms", elapsed < 2000)
    }

    @Test
    fun testIntentResultContract() {
        val res = classifier.classify("flashlight on")
        assertNotNull("commandId should not be null", res.commandId)
        assertTrue("confidence should be between 0 and 1", res.confidence in 0f..1f)
        assertNotNull("matchedSlots should not be null", res.matchedSlots)
        assertNotNull("detectedLanguage should not be null", res.detectedLanguage)
        assertEquals("FLASHLIGHT_ON", res.commandId)
        assertTrue("High confidence match > 0.60", res.confidence >= 0.60f)
    }

    // ─────────────────────────────────────────────────────────────
    // 3. SLOT EXTRACTION TESTS (20+ per slot type)
    // ─────────────────────────────────────────────────────────────

    @Test
    fun testOpenAppSlotExtraction20Phrases() {
        val apps = listOf(
            "open youtube", "launch whatsapp", "start chrome", "go to maps", "show spotify",
            "take me to instagram", "switch to camera", "bring up settings", "open the telegram",
            "youtube open chey", "whatsapp open cheyyi", "chrome open karo", "camera kholo",
            "maps theruvu", "calculator start chey", "uber open chey", "swiggy open karo",
            "zomato open", "netflix open chey", "prime video launch karo", "hotstar kholo"
        )
        for (phrase in apps) {
            val slots = PandaPreprocessor.extractSlots("OPEN_APP", phrase)
            assertTrue("Expected 'app' slot extracted for '$phrase'", slots.containsKey("app") && slots["app"]!!.isNotBlank())
        }
    }

    @Test
    fun testClearCacheSlotExtraction20Phrases() {
        val phrases = listOf(
            "clear cache of youtube", "clear cache for chrome", "clear cache whatsapp", "clean cache instagram",
            "clear the cache of spotify", "youtube cache clear chey", "chrome cache saaf karo",
            "whatsapp cache delete karo", "instagram cache clear", "maps cache clean",
            "clear cache maps", "clear cache telegram", "clear cache uber", "clear cache swiggy",
            "clear cache zomato", "clear cache netflix", "clear cache amazon", "clear cache twitter",
            "clear cache facebook", "clear cache gmail"
        )
        for (phrase in phrases) {
            val slots = PandaPreprocessor.extractSlots("CLEAR_CACHE", phrase)
            assertTrue("Expected 'app' slot for clear cache in '$phrase'", slots.containsKey("app") && slots["app"]!!.isNotBlank())
        }
    }

    @Test
    fun testMakeCallSlotExtraction20Phrases() {
        val phrases = listOf(
            "call mom", "dial dad", "phone rahul", "ring sister", "make a call to john",
            "call brother please", "dial doctor now", "give alex a call", "phone police please",
            "ring sam up", "can you call david", "please call robert", "amma ki call cheyyi",
            "nanna ki call chey", "rahul ko call karo", "rohit ko call kar", "priya ki phone chey",
            "anita ko phone karo", "call priya please", "call boss"
        )
        for (phrase in phrases) {
            val slots = PandaPreprocessor.extractSlots("MAKE_CALL", phrase)
            assertTrue("Expected 'contact' slot in '$phrase'", slots.containsKey("contact") && slots["contact"]!!.isNotBlank())
        }
    }

    @Test
    fun testSendMessageSlotExtraction20Phrases() {
        val phrases = listOf(
            "message mom", "text dad", "send message to rahul", "send text to sister", "send sms to john",
            "sms brother", "whatsapp doctor", "send whatsapp to alex", "message sam please", "text david please",
            "can you message robert", "please message manager", "amma ki message cheyyi", "nanna ki text pampinchu",
            "rahul ko message karo", "rohit ko text kar", "priya ki message chey", "anita ko message bhejo",
            "message priya now", "text boss"
        )
        for (phrase in phrases) {
            val slots = PandaPreprocessor.extractSlots("SEND_MESSAGE", phrase)
            assertTrue("Expected 'contact' slot for messaging in '$phrase'", slots.containsKey("contact") && slots["contact"]!!.isNotBlank())
        }
    }

    @Test
    fun testSetAlarmSlotExtraction20Phrases() {
        val phrases = listOf(
            "set alarm 7 am", "set alarm 6:30 am", "set an alarm 8 pm", "alarm at 9:00 am",
            "wake me up at 5 am", "set alarm for 7:30 pm", "create alarm 6 am", "alarm 8 am",
            "alarm 6 baje", "alarm 7 o'clock", "set alarm 5:45 am", "wake me up at 7 am",
            "alarm 9 am please", "set an alarm for 10 pm", "put an alarm for 6 am", "alarm 5 am",
            "alarm at 7:15 am", "alarm for 8:45 pm", "alarm 6 am please", "set alarm 4 pm"
        )
        for (phrase in phrases) {
            val slots = PandaPreprocessor.extractSlots("SET_ALARM", phrase)
            assertTrue("Expected 'time' slot extracted for '$phrase'", slots.containsKey("time") && slots["time"]!!.isNotBlank())
        }
    }

    @Test
    fun testSetTimerSlotExtraction20Phrases() {
        val phrases = listOf(
            "set timer for 5 minutes", "start timer 10 seconds", "timer for 1 hour", "30 mins timer",
            "set a timer 15 minutes", "create timer 20 seconds", "countdown 2 hours", "timer 45 seconds",
            "start a timer for 10 minutes", "set timer for 25 mins", "5 min countdown", "timer 3 minutes",
            "put a timer for 40 seconds", "set a timer for 30 minutes", "timer for 8 minutes",
            "timer 12 seconds", "countdown for 15 mins", "set timer 50 seconds", "start timer 4 minutes",
            "timer for 90 seconds"
        )
        for (phrase in phrases) {
            val slots = PandaPreprocessor.extractSlots("SET_TIMER", phrase)
            assertTrue("Expected 'duration' slot extracted for '$phrase'", slots.containsKey("duration") && slots["duration"]!!.isNotBlank())
        }
    }

    // ─────────────────────────────────────────────────────────────
    // 4. LANGUAGE DETECTION TESTS
    // ─────────────────────────────────────────────────────────────

    @Test
    fun testLanguageDetectionAllVarieties() {
        assertEquals("en", PandaPreprocessor.detectLanguage("turn on the flashlight"))
        assertEquals("te", PandaPreprocessor.detectLanguage("టార్చ్ ఆన్ చెయ్యి"))
        assertEquals("te_tenglish", PandaPreprocessor.detectLanguage("torch on cheyanna volume penchu"))
        assertEquals("hi", PandaPreprocessor.detectLanguage("टॉर्च चालू करो"))
        assertEquals("hi_hinglish", PandaPreprocessor.detectLanguage("torch on karo bhai volume badhao"))
    }
}
