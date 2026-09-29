package com.jaswanth.panda

import com.jaswanth.panda.matcher.IndicTransliterator
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class TransliterationTablesTest {

    private fun findAssetFile(relativePath: String): File {
        val candidates = listOf(
            File("src/main/assets/$relativePath"),
            File("app/src/main/assets/$relativePath"),
            File(relativePath)
        )
        return candidates.firstOrNull { it.exists() }
            ?: throw IllegalStateException("Could not find asset file: $relativePath in $candidates")
    }

    @Test
    fun testDevanagariRomanTableCompleteAndNonEmpty() {
        val file = findAssetFile("packs/te/devanagari_roman.json")
        assertTrue("Devanagari table file must exist", file.exists())

        val jsonStr = file.readText(Charsets.UTF_8)
        val json = JSONObject(jsonStr)
        assertTrue("Devanagari table must have entries", json.length() > 0)

        // Required vowels and matras
        val requiredVowels = listOf("अ", "आ", "इ", "ई", "उ", "ऊ", "ए", "ऐ", "ओ", "औ")
        val requiredMatras = listOf("ा", "ि", "ी", "ु", "ू", "े", "ै", "ो", "ौ")
        for (v in requiredVowels) {
            assertTrue("Vowel '$v' must be in Devanagari table", json.has(v))
            assertTrue("Vowel '$v' must produce non-empty Roman output", json.getString(v).isNotEmpty())
        }
        for (m in requiredMatras) {
            assertTrue("Matra '$m' must be in Devanagari table", json.has(m))
            assertTrue("Matra '$m' must produce non-empty Roman output", json.getString(m).isNotEmpty())
        }

        // Required consonants
        val requiredConsonants = listOf(
            "क", "ख", "ग", "घ", "च", "छ", "ज", "झ", "ट", "ठ",
            "ड", "ढ", "ण", "त", "थ", "द", "ध", "न", "प", "फ",
            "ब", "भ", "म", "य", "र", "ल", "व", "श", "ष", "स", "ह"
        )
        for (c in requiredConsonants) {
            assertTrue("Consonant '$c' must be in Devanagari table", json.has(c))
            assertTrue("Consonant '$c' must produce non-empty Roman output", json.getString(c).isNotEmpty())
        }

        // Required conjuncts
        val requiredConjuncts = listOf("क्ष", "त्र", "ज्ञ")
        for (cj in requiredConjuncts) {
            assertTrue("Conjunct '$cj' must be in Devanagari table", json.has(cj))
            assertTrue("Conjunct '$cj' must produce non-empty Roman output", json.getString(cj).isNotEmpty())
        }

        // Anusvara and Visarga
        assertTrue("Anusvara 'ं' must be in Devanagari table", json.has("ं"))
        assertTrue("Anusvara must produce non-empty output (n or m)", json.getString("ं") in listOf("n", "m"))
        assertTrue("Visarga 'ः' must be in Devanagari table", json.has("ः"))
        assertEquals("h", json.getString("ः"))

        // Halant presence
        assertTrue("Halant '्' must be in Devanagari table", json.has("्"))

        // Every entry in table check
        val keys = json.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val roman = json.getString(key)
            if (key == "्") {
                // Halant represents consonant-only marker
                assertNotNull("Halant entry must be present", roman)
            } else {
                assertFalse("Entry '$key' must produce non-empty Roman output", roman.isEmpty())
            }
        }
    }

    @Test
    fun testTeluguRomanTableCompleteAndNonEmpty() {
        val file = findAssetFile("packs/te/telugu_roman.json")
        assertTrue("Telugu table file must exist", file.exists())

        val jsonStr = file.readText(Charsets.UTF_8)
        val json = JSONObject(jsonStr)
        assertTrue("Telugu table must have entries", json.length() > 0)

        // Required Telugu vowels
        val requiredVowels = listOf("అ", "ఆ", "ఇ", "ఈ", "ఉ", "ఊ", "ఎ", "ఏ", "ఐ", "ఒ", "ఓ", "ఔ")
        for (v in requiredVowels) {
            assertTrue("Vowel '$v' must be in Telugu table", json.has(v))
            assertTrue("Vowel '$v' must produce non-empty Roman output", json.getString(v).isNotEmpty())
        }

        // Required Telugu consonants (including aspirated & unaspirated)
        val requiredConsonants = listOf(
            "క", "ఖ", "గ", "ఘ", "చ", "ఛ", "జ", "ఝ", "ట", "ఠ",
            "డ", "ఢ", "ణ", "త", "థ", "ద", "ధ", "న", "ప", "ఫ",
            "బ", "భ", "మ", "య", "ర", "ల", "వ", "శ", "ష", "స", "హ"
        )
        for (c in requiredConsonants) {
            assertTrue("Consonant '$c' must be in Telugu table", json.has(c))
            assertTrue("Consonant '$c' must produce non-empty Roman output", json.getString(c).isNotEmpty())
        }

        // Common conjuncts and chillu / special letters
        val conjuncts = listOf("క్ష", "జ్ఞ")
        for (cj in conjuncts) {
            assertTrue("Conjunct '$cj' must be in Telugu table", json.has(cj))
            assertTrue("Conjunct '$cj' must produce non-empty Roman output", json.getString(cj).isNotEmpty())
        }

        // Sunna (anusvara) and Visarga
        assertTrue("Sunna 'ం' must be in Telugu table", json.has("ం"))
        assertTrue("Sunna must produce non-empty output", json.getString("ం").isNotEmpty())
        assertTrue("Visarga 'ః' must be in Telugu table", json.has("ః"))
        assertEquals("h", json.getString("ః"))

        // Halant presence
        assertTrue("Halant '్' must be in Telugu table", json.has("్"))

        // Every entry in table check
        val keys = json.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val roman = json.getString(key)
            if (key == "్") {
                // Halant represents consonant-only marker
                assertNotNull("Halant entry must be present", roman)
            } else {
                assertFalse("Entry '$key' must produce non-empty Roman output", roman.isEmpty())
            }
        }
    }

    @Test
    fun testIndicTransliteratorUsesTablesToProduceNonEmptyRoman() {
        // Transliterate Telugu phrases
        val teluguResult = IndicTransliterator.toRoman("టార్చ్ ఆన్ చెయ్యి")
        assertTrue("Telugu to Roman output must not be empty", teluguResult.isNotBlank())
        assertTrue("Telugu to Roman output should contain 'taarch' or 'aan'", teluguResult.lowercase().contains("aan") || teluguResult.lowercase().contains("tarch"))

        // Transliterate Devanagari phrases
        val devanagariResult = IndicTransliterator.toRoman("टॉर्च ऑन करो")
        assertTrue("Devanagari to Roman output must not be empty", devanagariResult.isNotBlank())
    }
}
