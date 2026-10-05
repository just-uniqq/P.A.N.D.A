package com.jaswanth.panda.classifier

import com.jaswanth.panda.matcher.DoubleMetaphone
import com.jaswanth.panda.matcher.IndicTransliterator

object PandaPreprocessor {

    private val doubleMetaphone = DoubleMetaphone()

    val allFillers = listOf(
        // English
        "please", "can you", "could you", "hey", "ok", "okay", "just", "quickly",
        "now", "panda", "thanks", "thank you", "for me", "right now", "go ahead", "actually",
        // Telugu
        "garu", "anna", "akka", "amma", "babu", "bhai", "macha", "yaar", "ra", "rey",
        "andi", "cheyyi", "cheyandi", "chey", "chesi", "cheskorey", "cheskovavoy",
        "na kosam", "ippudu", "konchum", "ee", "aa", "oka sariki", "oka pani", "konchem", "arey",
        // Hindi
        "na", "do", "de", "kar", "karo", "lao", "lo", "ji", "bhaiya", "haan",
        "thoda", "woh", "isko", "usko", "abhi", "jaldi", "ek baar", "ek dam",
        "seedha", "bilkul", "zaroor", "pakka", "suno", "dekho", "arre", "oye",
        "jara", "zara", "dobara", "phir se", "wapas", "again", "re"
    ).sortedByDescending { it.length }

    private val fillerPatterns = allFillers.map { filler ->
        Regex("(^|\\s+)${Regex.escape(filler)}(\\s+|$)", RegexOption.IGNORE_CASE)
    }
    private val whitespaceRegex = Regex("\\s+")

    /**
     * Step 1.a & 1.b: Lowercase and strip filler words from all 3 filler sets combined.
     */
    fun stripFillers(input: String): String {
        var clean = input.lowercase().trim()
        for (pattern in fillerPatterns) {
            clean = clean.replace(pattern, " ")
        }
        return clean.trim().replace(whitespaceRegex, " ")
    }

    /**
     * Step 1.c & 1.d: Transliterate Telugu script and Devanagari using lookup logic.
     */
    fun transliterate(input: String): String {
        return IndicTransliterator.toRoman(input)
    }

    /**
     * Step 1.f: Spelling normalization:
     * - ee -> i
     * - aa -> a
     * - oo -> u
     * - chh -> ch
     * - collapses doubled consonants (yy->y, tt->t, etc.)
     * - anusvara handled (m/n before consonant)
     */
    fun normalizeSpelling(input: String): String {
        var text = input.lowercase().trim()

        // Vowel and digraph normalization
        text = text.replace("ee", "i")
        text = text.replace("oo", "u")
        text = text.replace("aa", "a")
        text = text.replace("chh", "ch")


        // Collapse doubled consonants
        val sb = StringBuilder()
        var prev = ' '
        for (ch in text) {
            if (ch == prev && ch.isLetter() && ch !in "aeiou") {
                continue
            }
            sb.append(ch)
            prev = ch
        }
        return sb.toString().trim().replace(Regex("\\s+"), " ")
    }

    /**
     * Suffix / stem normalizer for Indic verbs so:
     * - "penchu", "penchinchu", "penchandi" produce the same root "penchu"
     * - "badhao", "badha", "badhana" produce the same root "badha"
     */
    private val teluguStemRegex = Regex("(inchu|andi|avoy|ara)$")
    private val hindiStemRegex = Regex("(ao|ana|iye|enge|oge)$")

    fun normalizeStem(word: String): String {
        var w = word.lowercase().trim()
        // Telugu verb inflections
        if (w.endsWith("inchu") || w.endsWith("andi") || w.endsWith("avoy") || w.endsWith("ara")) {
            w = w.replace(teluguStemRegex, "u")
        }
        // Hindi verb inflections
        if (w.endsWith("ao") || w.endsWith("ana") || w.endsWith("iye") || w.endsWith("enge") || w.endsWith("oge")) {
            w = w.replace(hindiStemRegex, "a")
        }
        return w
    }

    /**
     * Step 1.e: Double Metaphone-style phonetic key in pure Kotlin.
     */
    fun getPhoneticKey(text: String): String {
        val clean = transliterate(text).lowercase()
        val words = clean.split(whitespaceRegex).filter { it.isNotBlank() }
        val keys = words.map { word ->
            val stemmed = normalizeStem(normalizeSpelling(word))
            doubleMetaphone.encode(stemmed).primary
        }
        return keys.joinToString(" ")
    }

    /**
     * Full Preprocessing Pipeline for all 5 language varieties.
     */
    fun preprocess(input: String): String {
        // a. Lowercase
        val lower = input.lowercase().trim()
        // c & d. Transliterate Telugu / Devanagari
        val roman = transliterate(lower)
        // b. Strip filler words
        val stripped = stripFillers(roman)
        val text = stripped.ifBlank { roman }
        // f. Spelling normalisation
        val normalized = normalizeSpelling(text)
        return normalized
    }

    /**
     * Language detector for: en, te, te_tenglish, hi, hi_hinglish.
     */
    fun detectLanguage(input: String): String {
        val lower = input.lowercase()
        // Telugu script range \u0C00-\u0C7F
        if (lower.any { it in '\u0C00'..'\u0C7F' }) return "te"
        // Devanagari script range \u0900-\u097F
        if (lower.any { it in '\u0900'..'\u097F' }) return "hi"

        // Tenglish markers
        val teMarkers = listOf("chey", "cheyyi", "penchu", "tagginchu", "pettu", "aarpu", "vellu", "macha", "anna", "garu", "theruvu")
        if (teMarkers.any { lower.contains(it) }) return "te_tenglish"

        // Hinglish markers
        val hiMarkers = listOf("karo", "kar", "badhao", "kam", "kholo", "chalu", "bhai", "yaar", "lagao", "bhejo", "saaf")
        if (hiMarkers.any { lower.contains(it) }) return "hi_hinglish"

        return "en"
    }

    /**
     * Slot extraction after classification.
     */
    fun extractSlots(commandId: String, text: String): Map<String, String> {
        val slots = mutableMapOf<String, String>()
        val clean = text.lowercase().trim()

        when (commandId) {
            "OPEN_APP" -> {
                var app = clean
                val verbs = listOf(
                    "open ", "launch ", "start ", "go to ", "show ", "take me to ", "switch to ",
                    "open the ", "bring up ", "hey open ", "please open ", "can you open "
                )
                for (v in verbs) {
                    if (app.startsWith(v)) {
                        app = app.removePrefix(v)
                        break
                    }
                }
                val suffixes = listOf(
                    " app", " open chey", " open cheyyi", " open karo", " kholo", " theruvu",
                    " teyyi", " launch karo", " start chey", " open", " chalu karo"
                )
                for (s in suffixes) {
                    if (app.endsWith(s)) {
                        app = app.removeSuffix(s)
                        break
                    }
                }
                app = app.trim().replace(Regex("^the\\s+"), "").replace(Regex("\\s+app$"), "")
                if (app.isNotBlank()) {
                    slots["app"] = app
                }
            }

            "CLEAR_CACHE" -> {
                var target = clean
                val prefixes = listOf("clear cache of ", "clear cache for ", "clear cache ", "clean cache ", "clear the cache of ")
                for (p in prefixes) {
                    if (target.startsWith(p)) {
                        target = target.removePrefix(p)
                        break
                    }
                }
                val suffixes = listOf(" cache clear chey", " cache saaf karo", " cache delete karo", " cache clear", " cache clean", " cache")
                for (s in suffixes) {
                    if (target.endsWith(s)) {
                        target = target.removeSuffix(s)
                        break
                    }
                }
                target = target.replace("cache", "").trim()
                if (target.isNotBlank()) {
                    slots["app"] = target
                }
            }

            "MAKE_CALL", "SEND_MESSAGE" -> {
                var contact = clean
                val callVerbs = listOf(
                    "call ", "dial ", "phone ", "ring ", "make a call to ", "give ", "give a call to ",
                    "message ", "text ", "send message to ", "send text to ", "send sms to ", "whatsapp "
                )
                for (v in callVerbs) {
                    if (contact.startsWith(v)) {
                        contact = contact.removePrefix(v)
                        break
                    }
                }
                val callSuffixes = listOf(
                    " ki call cheyyi", " ki call chey", " ko call karo", " ko call kar",
                    " ki phone chey", " ko phone karo", " ki message chey", " ko message karo",
                    " please", " now", " up", " ki ring chey"
                )
                for (s in callSuffixes) {
                    if (contact.endsWith(s)) {
                        contact = contact.removeSuffix(s)
                        break
                    }
                }
                contact = contact.replace(Regex("(\\s+ki$|\\s+ko$|\\s+ni$)"), "").trim()
                if (contact.isNotBlank()) {
                    slots["contact"] = contact
                }
            }

            "SET_ALARM" -> {
                // Extracts time like "7 am", "8:30 pm", "6:00", "7:30", "6 baje", "7 o'clock"
                val timeRegex = Regex("(\\d{1,2}(?::\\d{2})?\\s*(?:am|pm|baje|o'clock|hours)?|\\d{1,2}\\s*(?:am|pm))", RegexOption.IGNORE_CASE)
                val match = timeRegex.find(clean)
                if (match != null) {
                    slots["time"] = match.value.trim()
                }
            }

            "SET_TIMER" -> {
                // Extracts duration like "5 minutes", "10 seconds", "1 hour", "30 mins", "5 min"
                val durationRegex = Regex("(\\d+\\s*(?:seconds?|secs?|minutes?|mins?|hours?|hrs?))", RegexOption.IGNORE_CASE)
                val match = durationRegex.find(clean)
                if (match != null) {
                    slots["duration"] = match.value.trim()
                }
            }
        }

        return slots
    }
}
