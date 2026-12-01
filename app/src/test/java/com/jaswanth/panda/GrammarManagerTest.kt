package com.jaswanth.panda

import com.jaswanth.panda.speech.GrammarManager
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GrammarManagerTest {

    @Test
    fun `extractWords preserves Indic Unicode letters and strips arg placeholder`() {
        val out = LinkedHashSet<String>()
        GrammarManager.extractWords("फ्लैशलाइट चालू {arg} మరియు టార్చ్", out)

        assertTrue(out.contains("फ्लैशलाइट"))
        assertTrue(out.contains("चालू"))
        assertTrue(out.contains("మరియు"))
        assertTrue(out.contains("టార్చ్"))
        assertFalse(out.contains("arg"))
    }

    @Test
    fun `buildGrammarFromSources parses pack arrays and filters against vocabulary`() {
        val packArrayJson = """
            [
              {"id": "flashlight_on", "phrases": ["torch on chey", "फ्लैशलाइट ऑन"]},
              {"id": "open_app", "phrases": ["open {arg}"]}
            ]
        """.trimIndent()
        val vocab = setOf("torch", "on", "open", "फ्लैशलाइट", "ऑन")

        val result = GrammarManager.buildGrammarFromSources(
            vocab = vocab,
            jsonSources = listOf(packArrayJson),
            extraWords = listOf("YouTube", "Chrome")
        )

        assertTrue(result.validWords.contains("torch"))
        assertTrue(result.validWords.contains("फ्लैशलाइट"))
        assertTrue(result.validWords.contains("[unk]"))
        assertTrue(result.droppedWords.contains("chey"))
        assertTrue(result.droppedWords.contains("youtube"))
        assertFalse(result.validWords.contains("arg"))
    }

    @Test
    fun `buildGrammarFromSources parses root commands json and aliases`() {
        val rootCommandsJson = """
            {
              "version": 1,
              "commands": [
                {"id": "vol_up", "phrases": {"en": ["volume up"], "te": ["వాల్యూమ్ పెంచు"]}}
              ]
            }
        """.trimIndent()
        val aliasesJson = """{"aliases": {"yt": "youtube"}}"""

        val result = GrammarManager.buildGrammarFromSources(
            vocab = emptySet(),
            jsonSources = listOf(rootCommandsJson, aliasesJson)
        )

        assertTrue(result.validWords.contains("volume"))
        assertTrue(result.validWords.contains("వాల్యూమ్"))
        assertTrue(result.validWords.contains("పెంచు"))
        assertTrue(result.validWords.contains("youtube"))
        assertTrue(result.validWords.contains("[unk]"))
    }

    @Test
    fun `unconstrained vocabulary preserves code-mixed words dropped by English constrained vocab`() {
        val codeMixedPack = """
            [
              {"id": "volume_up", "phrases": ["volume penchu", "volume badhao", "volume up"]}
            ]
        """.trimIndent()
        val englishOnlyVocab = setOf("volume", "up")

        val constrained = GrammarManager.buildGrammarFromSources(
            vocab = englishOnlyVocab,
            jsonSources = listOf(codeMixedPack)
        )
        val unconstrained = GrammarManager.buildGrammarFromSources(
            vocab = emptySet(),
            jsonSources = listOf(codeMixedPack)
        )

        assertTrue(constrained.droppedWords.contains("penchu"))
        assertTrue(constrained.droppedWords.contains("badhao"))
        assertTrue(unconstrained.validWords.contains("penchu"))
        assertTrue(unconstrained.validWords.contains("badhao"))
        assertTrue(unconstrained.droppedWords.isEmpty())
    }
}
