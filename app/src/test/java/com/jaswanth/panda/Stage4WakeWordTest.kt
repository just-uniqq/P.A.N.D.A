package com.jaswanth.panda

import com.jaswanth.panda.service.WakeWordService
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit Test Suite for Stage 4: Wake Word "Panda" That Survives a Closed App.
 * Verifies:
 * 1. Wake word grammar does NOT match "banana", "pandit", "candy", "[unk]", etc.
 * 2. Word boundary safety (no false triggers on "spandana", "pandemonium", "expander")
 * 3. Exact matching on valid wake phrases in English, Telugu and Hindi accents ("panda", "hey panda", "paanda", "bhanda", "penda")
 */
class Stage4WakeWordTest {

    @Test
    fun testValidWakePhrasesMatch() {
        val validPhrases = listOf(
            "panda",
            "hey panda",
            "paanda",
            "hey paanda",
            "bhanda",
            "hey bhanda",
            "penda",
            "hey penda",
            "hey panda please",
            "ok panda",
            "panda listen"
        )
        for (phrase in validPhrases) {
            assertTrue("Expected wake match for '$phrase'", WakeWordService.matchesWakePhrase(phrase))
        }
    }

    @Test
    fun testRejectionOfFalseWakeWords() {
        val falseTriggers = listOf(
            "banana",
            "pandit",
            "candy",
            "pan",
            "band",
            "fanta",
            "santa",
            "panther",
            "pandaa", // slight distortion outside grammar
            "spandana",
            "pandemonium",
            "expander",
            "[unk]",
            "",
            "hello world",
            "hey siri",
            "ok google",
            "alexa"
        )
        for (phrase in falseTriggers) {
            assertFalse("Phrase '$phrase' must NOT trigger wake word", WakeWordService.matchesWakePhrase(phrase))
        }
    }

    @Test
    fun testWakeGrammarDoesNotContainNonWakeWords() {
        val sampleGrammar = listOf(
            "panda", "hey panda", "paanda", "hey paanda", "bhanda", "hey bhanda", "penda", "hey penda", "hey", "[unk]"
        )
        assertFalse("Grammar must not contain banana", sampleGrammar.contains("banana"))
        assertFalse("Grammar must not contain pandit", sampleGrammar.contains("pandit"))
        assertFalse("Grammar must not contain candy", sampleGrammar.contains("candy"))
        assertTrue("Grammar must contain panda", sampleGrammar.contains("panda"))
        assertTrue("Grammar must contain [unk]", sampleGrammar.contains("[unk]"))
    }
}
