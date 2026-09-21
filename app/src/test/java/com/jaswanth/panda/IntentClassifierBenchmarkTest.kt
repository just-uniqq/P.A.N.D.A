package com.jaswanth.panda

import com.jaswanth.panda.classifier.IntentClassifier
import com.jaswanth.panda.command.CommandParser
import com.jaswanth.panda.command.ParsedCommand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Benchmark test for Stage F: Small On-Device Intent Classifier.
 * Evaluates a dataset of 160 phrases covering English, Tenglish, Hindi,
 * and realistic Vosk mishearings across 3 modes:
 * 1. Fuzzy Matcher alone
 * 2. Classifier alone
 * 3. Combined (Fuzzy + Classifier fallback)
 */
class IntentClassifierBenchmarkTest {

    private lateinit var parser: CommandParser
    private lateinit var classifier: IntentClassifier

    private val sampleJson = """
        {
          "version": 1,
          "default_language": "en",
          "commands": [
            {
              "id": "flashlight_on",
              "action": "FLASHLIGHT_ON",
              "phrases": {
                "en": ["flashlight on", "turn on flashlight", "turn on torch"],
                "te-tenglish": ["torch on chey", "light on chey", "torch on cheyyi"],
                "hi": ["torch jalao", "light on karo", "flashlight on karo"]
              }
            },
            {
              "id": "flashlight_off",
              "action": "FLASHLIGHT_OFF",
              "phrases": {
                "en": ["flashlight off", "turn off flashlight", "turn off torch"],
                "te-tenglish": ["torch off chey", "light off chey", "torch aapey"],
                "hi": ["torch band karo", "light off karo", "flashlight band karo"]
              }
            },
            {
              "id": "volume_up",
              "action": "VOLUME_UP",
              "phrases": {
                "en": ["volume up", "increase volume"],
                "te-tenglish": ["volume penchu", "sound penchu"],
                "hi": ["volume badhao", "aawaz badhao"]
              }
            },
            {
              "id": "volume_down",
              "action": "VOLUME_DOWN",
              "phrases": {
                "en": ["volume down", "decrease volume"],
                "te-tenglish": ["volume tagginchu", "sound tagginchu"],
                "hi": ["volume kam karo", "aawaz kam karo"]
              }
            },
            {
              "id": "open_app",
              "action": "OPEN_APP",
              "has_argument": true,
              "phrases": {
                "en": ["open {arg}", "launch {arg}"],
                "te-tenglish": ["{arg} open chey", "{arg} theruvu"],
                "hi": ["{arg} kholo", "{arg} chalu karo"]
              }
            },
            {
              "id": "set_timer",
              "action": "SET_TIMER",
              "has_argument": true,
              "phrases": {
                "en": ["set timer for {arg}", "timer {arg}"],
                "te-tenglish": ["{arg} timer pettu", "timer pettu {arg}"],
                "hi": ["{arg} ka timer lagao", "timer lagao {arg}"]
              }
            },
            {
              "id": "clear_cache",
              "action": "CLEAR_CACHE",
              "has_argument": true,
              "phrases": {
                "en": ["clear cache {arg}", "clear {arg} cache", "clear cache of {arg}"],
                "te-tenglish": ["{arg} cache clear chey", "cache saaf chey {arg}"],
                "hi": ["{arg} ka cache saaf karo", "cache clear karo {arg}"]
              }
            }
          ]
        }
    """.trimIndent()

    data class BenchmarkSample(
        val phrase: String,
        val expectedAction: String,
        val category: String // "English", "Tenglish", "Hindi", "Mishearing"
    )

    // Dataset of 160 realistic phrases
    private val testDataset = listOf(
        // --- 1. English Standard & Variations (40 phrases) ---
        BenchmarkSample("turn on flashlight", "FLASHLIGHT_ON", "English"),
        BenchmarkSample("flashlight on", "FLASHLIGHT_ON", "English"),
        BenchmarkSample("turn on torch", "FLASHLIGHT_ON", "English"),
        BenchmarkSample("torch on", "FLASHLIGHT_ON", "English"),
        BenchmarkSample("light on", "FLASHLIGHT_ON", "English"),
        BenchmarkSample("turn off flashlight", "FLASHLIGHT_OFF", "English"),
        BenchmarkSample("flashlight off", "FLASHLIGHT_OFF", "English"),
        BenchmarkSample("turn off torch", "FLASHLIGHT_OFF", "English"),
        BenchmarkSample("torch off", "FLASHLIGHT_OFF", "English"),
        BenchmarkSample("light off", "FLASHLIGHT_OFF", "English"),
        BenchmarkSample("volume up", "VOLUME_UP", "English"),
        BenchmarkSample("increase volume", "VOLUME_UP", "English"),
        BenchmarkSample("louder volume", "VOLUME_UP", "English"),
        BenchmarkSample("raise volume", "VOLUME_UP", "English"),
        BenchmarkSample("volume down", "VOLUME_DOWN", "English"),
        BenchmarkSample("decrease volume", "VOLUME_DOWN", "English"),
        BenchmarkSample("lower volume", "VOLUME_DOWN", "English"),
        BenchmarkSample("quieter sound", "VOLUME_DOWN", "English"),
        BenchmarkSample("open youtube", "OPEN_APP", "English"),
        BenchmarkSample("launch whatsapp", "OPEN_APP", "English"),
        BenchmarkSample("open camera", "OPEN_APP", "English"),
        BenchmarkSample("launch settings", "OPEN_APP", "English"),
        BenchmarkSample("open chrome", "OPEN_APP", "English"),
        BenchmarkSample("open maps", "OPEN_APP", "English"),
        BenchmarkSample("launch calculator", "OPEN_APP", "English"),
        BenchmarkSample("open gallery", "OPEN_APP", "English"),
        BenchmarkSample("clear cache youtube", "CLEAR_CACHE", "English"),
        BenchmarkSample("clear youtube cache", "CLEAR_CACHE", "English"),
        BenchmarkSample("clear cache of whatsapp", "CLEAR_CACHE", "English"),
        BenchmarkSample("clear chrome cache", "CLEAR_CACHE", "English"),
        BenchmarkSample("clear cache instagram", "CLEAR_CACHE", "English"),
        BenchmarkSample("clean cache of spotify", "CLEAR_CACHE", "English"),
        BenchmarkSample("wipe cache of youtube", "CLEAR_CACHE", "English"),
        BenchmarkSample("set timer for 5 minutes", "SET_TIMER", "English"),
        BenchmarkSample("timer 5 minutes", "SET_TIMER", "English"),
        BenchmarkSample("set timer for 10 seconds", "SET_TIMER", "English"),
        BenchmarkSample("timer 2 minutes", "SET_TIMER", "English"),
        BenchmarkSample("set timer for 1 hour", "SET_TIMER", "English"),
        BenchmarkSample("timer 30 seconds", "SET_TIMER", "English"),
        BenchmarkSample("set timer for 15 minutes", "SET_TIMER", "English"),

        // --- 2. Tenglish (Telugu in Roman script) (40 phrases) ---
        BenchmarkSample("torch on chey", "FLASHLIGHT_ON", "Tenglish"),
        BenchmarkSample("light on chey", "FLASHLIGHT_ON", "Tenglish"),
        BenchmarkSample("torch on cheyyi", "FLASHLIGHT_ON", "Tenglish"),
        BenchmarkSample("flashlight on chey", "FLASHLIGHT_ON", "Tenglish"),
        BenchmarkSample("torch on cheyandi", "FLASHLIGHT_ON", "Tenglish"),
        BenchmarkSample("torch off chey", "FLASHLIGHT_OFF", "Tenglish"),
        BenchmarkSample("light off chey", "FLASHLIGHT_OFF", "Tenglish"),
        BenchmarkSample("torch aapey", "FLASHLIGHT_OFF", "Tenglish"),
        BenchmarkSample("light aapey", "FLASHLIGHT_OFF", "Tenglish"),
        BenchmarkSample("flashlight off chey", "FLASHLIGHT_OFF", "Tenglish"),
        BenchmarkSample("volume penchu", "VOLUME_UP", "Tenglish"),
        BenchmarkSample("sound penchu", "VOLUME_UP", "Tenglish"),
        BenchmarkSample("sound penchandi", "VOLUME_UP", "Tenglish"),
        BenchmarkSample("volume ekkuva chey", "VOLUME_UP", "Tenglish"),
        BenchmarkSample("volume tagginchu", "VOLUME_DOWN", "Tenglish"),
        BenchmarkSample("sound tagginchu", "VOLUME_DOWN", "Tenglish"),
        BenchmarkSample("sound tagginchandi", "VOLUME_DOWN", "Tenglish"),
        BenchmarkSample("volume thakkuva chey", "VOLUME_DOWN", "Tenglish"),
        BenchmarkSample("youtube open chey", "OPEN_APP", "Tenglish"),
        BenchmarkSample("whatsapp open chey", "OPEN_APP", "Tenglish"),
        BenchmarkSample("camera open chey", "OPEN_APP", "Tenglish"),
        BenchmarkSample("chrome open chey", "OPEN_APP", "Tenglish"),
        BenchmarkSample("settings open chey", "OPEN_APP", "Tenglish"),
        BenchmarkSample("youtube theruvu", "OPEN_APP", "Tenglish"),
        BenchmarkSample("whatsapp open cheyyi", "OPEN_APP", "Tenglish"),
        BenchmarkSample("maps open cheyandi", "OPEN_APP", "Tenglish"),
        BenchmarkSample("youtube cache clear chey", "CLEAR_CACHE", "Tenglish"),
        BenchmarkSample("whatsapp cache clear chey", "CLEAR_CACHE", "Tenglish"),
        BenchmarkSample("cache saaf chey youtube", "CLEAR_CACHE", "Tenglish"),
        BenchmarkSample("chrome cache clear chey", "CLEAR_CACHE", "Tenglish"),
        BenchmarkSample("instagram cache teeyandi", "CLEAR_CACHE", "Tenglish"),
        BenchmarkSample("cache clear chey whatsapp", "CLEAR_CACHE", "Tenglish"),
        BenchmarkSample("5 minutes timer pettu", "SET_TIMER", "Tenglish"),
        BenchmarkSample("timer pettu 5 minutes", "SET_TIMER", "Tenglish"),
        BenchmarkSample("10 nimisham timer pettu", "SET_TIMER", "Tenglish"),
        BenchmarkSample("2 minutes timer pettu", "SET_TIMER", "Tenglish"),
        BenchmarkSample("1 ganta timer pettu", "SET_TIMER", "Tenglish"),
        BenchmarkSample("timer pettu 10 seconds", "SET_TIMER", "Tenglish"),
        BenchmarkSample("30 seconds timer pettu", "SET_TIMER", "Tenglish"),
        BenchmarkSample("oka nimisham timer pettu", "SET_TIMER", "Tenglish"),

        // --- 3. Hindi (40 phrases) ---
        BenchmarkSample("torch jalao", "FLASHLIGHT_ON", "Hindi"),
        BenchmarkSample("light on karo", "FLASHLIGHT_ON", "Hindi"),
        BenchmarkSample("flashlight chalu karo", "FLASHLIGHT_ON", "Hindi"),
        BenchmarkSample("torch on karo", "FLASHLIGHT_ON", "Hindi"),
        BenchmarkSample("light jala do", "FLASHLIGHT_ON", "Hindi"),
        BenchmarkSample("torch band karo", "FLASHLIGHT_OFF", "Hindi"),
        BenchmarkSample("light off karo", "FLASHLIGHT_OFF", "Hindi"),
        BenchmarkSample("flashlight band karo", "FLASHLIGHT_OFF", "Hindi"),
        BenchmarkSample("torch bujha do", "FLASHLIGHT_OFF", "Hindi"),
        BenchmarkSample("light band kar do", "FLASHLIGHT_OFF", "Hindi"),
        BenchmarkSample("volume badhao", "VOLUME_UP", "Hindi"),
        BenchmarkSample("aawaz badhao", "VOLUME_UP", "Hindi"),
        BenchmarkSample("sound badhao", "VOLUME_UP", "Hindi"),
        BenchmarkSample("aawaz unchi karo", "VOLUME_UP", "Hindi"),
        BenchmarkSample("volume kam karo", "VOLUME_DOWN", "Hindi"),
        BenchmarkSample("aawaz kam karo", "VOLUME_DOWN", "Hindi"),
        BenchmarkSample("sound kam karo", "VOLUME_DOWN", "Hindi"),
        BenchmarkSample("aawaz dheemi karo", "VOLUME_DOWN", "Hindi"),
        BenchmarkSample("youtube kholo", "OPEN_APP", "Hindi"),
        BenchmarkSample("whatsapp kholo", "OPEN_APP", "Hindi"),
        BenchmarkSample("camera chalu karo", "OPEN_APP", "Hindi"),
        BenchmarkSample("chrome kholo", "OPEN_APP", "Hindi"),
        BenchmarkSample("settings kholo", "OPEN_APP", "Hindi"),
        BenchmarkSample("maps chalu karo", "OPEN_APP", "Hindi"),
        BenchmarkSample("whatsapp start karo", "OPEN_APP", "Hindi"),
        BenchmarkSample("youtube shuru karo", "OPEN_APP", "Hindi"),
        BenchmarkSample("youtube ka cache saaf karo", "CLEAR_CACHE", "Hindi"),
        BenchmarkSample("whatsapp cache clear karo", "CLEAR_CACHE", "Hindi"),
        BenchmarkSample("cache clear karo youtube", "CLEAR_CACHE", "Hindi"),
        BenchmarkSample("chrome ka cache saaf karo", "CLEAR_CACHE", "Hindi"),
        BenchmarkSample("cache saaf karo whatsapp", "CLEAR_CACHE", "Hindi"),
        BenchmarkSample("instagram ka cache hatao", "CLEAR_CACHE", "Hindi"),
        BenchmarkSample("5 minute ka timer lagao", "SET_TIMER", "Hindi"),
        BenchmarkSample("timer lagao 5 minute", "SET_TIMER", "Hindi"),
        BenchmarkSample("10 second ka timer lagao", "SET_TIMER", "Hindi"),
        BenchmarkSample("2 minute ka timer lagao", "SET_TIMER", "Hindi"),
        BenchmarkSample("1 ghanta ka timer lagao", "SET_TIMER", "Hindi"),
        BenchmarkSample("timer lagao 30 second", "SET_TIMER", "Hindi"),
        BenchmarkSample("ek minute ka timer chalu karo", "SET_TIMER", "Hindi"),
        BenchmarkSample("timer lagao 15 minute", "SET_TIMER", "Hindi"),

        // --- 4. Vosk Acoustic Mishearings & Sub-token Distortions (40 phrases) ---
        BenchmarkSample("flush light on", "FLASHLIGHT_ON", "Mishearing"),
        BenchmarkSample("torchon", "FLASHLIGHT_ON", "Mishearing"),
        BenchmarkSample("turch on", "FLASHLIGHT_ON", "Mishearing"),
        BenchmarkSample("tourch on", "FLASHLIGHT_ON", "Mishearing"),
        BenchmarkSample("turn of torch", "FLASHLIGHT_OFF", "Mishearing"),
        BenchmarkSample("torchoff", "FLASHLIGHT_OFF", "Mishearing"),
        BenchmarkSample("turch off", "FLASHLIGHT_OFF", "Mishearing"),
        BenchmarkSample("flashlight of", "FLASHLIGHT_OFF", "Mishearing"),
        BenchmarkSample("valume up", "VOLUME_UP", "Mishearing"),
        BenchmarkSample("bolume up", "VOLUME_UP", "Mishearing"),
        BenchmarkSample("volum up", "VOLUME_UP", "Mishearing"),
        BenchmarkSample("volum ap", "VOLUME_UP", "Mishearing"),
        BenchmarkSample("valume down", "VOLUME_DOWN", "Mishearing"),
        BenchmarkSample("bolume down", "VOLUME_DOWN", "Mishearing"),
        BenchmarkSample("volum down", "VOLUME_DOWN", "Mishearing"),
        BenchmarkSample("valum down", "VOLUME_DOWN", "Mishearing"),
        BenchmarkSample("open u tube", "OPEN_APP", "Mishearing"),
        BenchmarkSample("launch wat sap", "OPEN_APP", "Mishearing"),
        BenchmarkSample("open you toob", "OPEN_APP", "Mishearing"),
        BenchmarkSample("lanch setting", "OPEN_APP", "Mishearing"),
        BenchmarkSample("open crome", "OPEN_APP", "Mishearing"),
        BenchmarkSample("open kamra", "OPEN_APP", "Mishearing"),
        BenchmarkSample("open what sap", "OPEN_APP", "Mishearing"),
        BenchmarkSample("open mapz", "OPEN_APP", "Mishearing"),
        BenchmarkSample("clear cash youtube", "CLEAR_CACHE", "Mishearing"),
        BenchmarkSample("cler cach whatsapp", "CLEAR_CACHE", "Mishearing"),
        BenchmarkSample("clear kache youtube", "CLEAR_CACHE", "Mishearing"),
        BenchmarkSample("clear cash of chrome", "CLEAR_CACHE", "Mishearing"),
        BenchmarkSample("clean kash youtube", "CLEAR_CACHE", "Mishearing"),
        BenchmarkSample("cler cash instagram", "CLEAR_CACHE", "Mishearing"),
        BenchmarkSample("set time or five minutes", "SET_TIMER", "Mishearing"),
        BenchmarkSample("time er 5 minutes", "SET_TIMER", "Mishearing"),
        BenchmarkSample("set timr for two minutes", "SET_TIMER", "Mishearing"),
        BenchmarkSample("timr 10 second", "SET_TIMER", "Mishearing"),
        BenchmarkSample("torch on chay", "FLASHLIGHT_ON", "Mishearing"),
        BenchmarkSample("torch aape", "FLASHLIGHT_OFF", "Mishearing"),
        BenchmarkSample("volume pinch", "VOLUME_UP", "Mishearing"),
        BenchmarkSample("volume taginchu", "VOLUME_DOWN", "Mishearing"),
        BenchmarkSample("youtube khol", "OPEN_APP", "Mishearing"),
        BenchmarkSample("aawaz bdao", "VOLUME_UP", "Mishearing")
    )

    @Before
    fun setUp() {
        parser = CommandParser(sampleJson)
        classifier = parser.classifier
    }

    @Test
    fun testRetrainSpeedUnderTwoSeconds() {
        val startTime = System.currentTimeMillis()
        parser.retrainClassifier()
        val duration = System.currentTimeMillis() - startTime
        println("On-device retraining duration: ${duration}ms")
        assertTrue("Classifier retraining must take < 2000ms, took ${duration}ms", duration < 2000)
    }

    @Test
    fun testEvaluationBenchmark() {
        assertEquals("Benchmark dataset must contain at least 150 phrases", 160, testDataset.size)

        var fuzzyCorrect = 0
        var classifierCorrect = 0
        var combinedCorrect = 0

        val categoryCounts = mutableMapOf<String, Int>()
        val fuzzyCategoryCorrect = mutableMapOf<String, Int>()
        val classifierCategoryCorrect = mutableMapOf<String, Int>()
        val combinedCategoryCorrect = mutableMapOf<String, Int>()

        var totalInferenceTimeMs = 0L

        for (sample in testDataset) {
            val cat = sample.category
            categoryCounts[cat] = (categoryCounts[cat] ?: 0) + 1

            // 1. Fuzzy Matcher Alone
            parser.enableClassifierFallback = false
            val fuzzyRes = parser.parse(sample.phrase)
            val fuzzyAction = mapParsedToAction(fuzzyRes)
            if (fuzzyAction == sample.expectedAction) {
                fuzzyCorrect++
                fuzzyCategoryCorrect[cat] = (fuzzyCategoryCorrect[cat] ?: 0) + 1
            }

            // 2. Classifier Alone
            val startInfer = System.nanoTime()
            val classRes = classifier.classify(sample.phrase)
            val inferTime = (System.nanoTime() - startInfer) / 1_000_000L
            totalInferenceTimeMs += inferTime
            if (classRes.intentId == sample.expectedAction) {
                classifierCorrect++
                classifierCategoryCorrect[cat] = (classifierCategoryCorrect[cat] ?: 0) + 1
            }

            // 3. Combined (Fuzzy + Classifier Fallback)
            parser.enableClassifierFallback = true
            val combinedRes = parser.parse(sample.phrase)
            val combinedAction = mapParsedToAction(combinedRes)
            if (combinedAction == sample.expectedAction) {
                combinedCorrect++
                combinedCategoryCorrect[cat] = (combinedCategoryCorrect[cat] ?: 0) + 1
            }
        }

        val total = testDataset.size
        val fuzzyAcc = (fuzzyCorrect * 100.0) / total
        val classAcc = (classifierCorrect * 100.0) / total
        val combinedAcc = (combinedCorrect * 100.0) / total
        val avgInferMs = totalInferenceTimeMs.toDouble() / total

        println("\n=== P.A.N.D.A INTENT CLASSIFIER BENCHMARK (N=$total) ===")
        println(String.format("Overall Accuracy: Fuzzy Alone = %.1f%% | Classifier Alone = %.1f%% | Combined = %.1f%%", fuzzyAcc, classAcc, combinedAcc))
        println(String.format("Average Inference Latency: %.3f ms per phrase", avgInferMs))
        println("--------------------------------------------------------------------------------")
        println(String.format("%-15s | %-6s | %-12s | %-16s | %-12s", "Category", "Count", "Fuzzy Alone", "Classifier Alone", "Combined"))
        println("--------------------------------------------------------------------------------")

        for ((cat, count) in categoryCounts) {
            val f = (fuzzyCategoryCorrect[cat] ?: 0) * 100.0 / count
            val c = (classifierCategoryCorrect[cat] ?: 0) * 100.0 / count
            val comb = (combinedCategoryCorrect[cat] ?: 0) * 100.0 / count
            println(String.format("%-15s | %-6d | %5.1f%%       | %5.1f%%           | %5.1f%%", cat, count, f, c, comb))
        }
        println("--------------------------------------------------------------------------------\n")

        // Assert accuracy targets
        assertTrue("Combined accuracy should be >= 85%", combinedAcc >= 85.0)
        assertTrue("Combined accuracy should improve or match fuzzy alone", combinedAcc >= fuzzyAcc)
    }

    private fun mapParsedToAction(parsed: ParsedCommand): String {
        return when (parsed) {
            is ParsedCommand.FlashlightOn -> "FLASHLIGHT_ON"
            is ParsedCommand.FlashlightOff -> "FLASHLIGHT_OFF"
            is ParsedCommand.VolumeUp -> "VOLUME_UP"
            is ParsedCommand.VolumeDown -> "VOLUME_DOWN"
            is ParsedCommand.OpenApp -> "OPEN_APP"
            is ParsedCommand.ClearCache -> "CLEAR_CACHE"
            is ParsedCommand.SetTimer -> "SET_TIMER"
            else -> "UNKNOWN"
        }
    }
}
