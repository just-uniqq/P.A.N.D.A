package com.jaswanth.panda.matcher

/**
 * Cross-script phonetic transliterator and normalizer for Indic scripts (Telugu & Devanagari) to Roman form.
 * Enables queries like "యూట్యూబ్ ఓపెన్ చెయ్యి", "यूट्यूब खोलो", and "youtube open cheyyi" to produce
 * a common phonetic representation for matching.
 * Also normalizes common phonetic spelling variations (ee->i, oo->u, aa->a, doubled consonants, etc.).
 */
object IndicTransliterator {

    private val devanagariMap = mapOf(
        'अ' to "a", 'आ' to "aa", 'इ' to "i", 'ई' to "ee", 'उ' to "u", 'ऊ' to "oo",
        'ए' to "e", 'ऐ' to "ai", 'ओ' to "o", 'औ' to "au", 'क' to "k", 'ख' to "kh",
        'ग' to "g", 'घ' to "gh", 'च' to "ch", 'छ' to "chh", 'ज' to "j", 'झ' to "jh",
        'ट' to "t", 'ठ' to "th", 'ड' to "d", 'ढ' to "dh", 'ण' to "n", 'त' to "t",
        'थ' to "th", 'द' to "d", 'ध' to "dh", 'न' to "n", 'प' to "p", 'फ' to "f",
        'ब' to "b", 'भ' to "bh", 'म' to "m", 'य' to "y", 'र' to "r", 'ल' to "l",
        'व' to "v", 'श' to "sh", 'ष' to "sh", 'स' to "s", 'ह' to "h",
        // Matras
        'ा' to "a", 'ि' to "i", 'ी' to "ee", 'ु' to "u", 'ू' to "oo", 'े' to "e",
        'ै' to "ai", 'ो' to "o", 'ौ' to "au", '्' to "", 'ं' to "m"
    )

    private val teluguMap = mapOf(
        'అ' to "a", 'ఆ' to "aa", 'ఇ' to "i", 'ఈ' to "ee", 'ఉ' to "u", 'ఊ' to "oo",
        'ఎ' to "e", 'ఏ' to "e", 'ఐ' to "ai", 'ఒ' to "o", 'ఓ' to "o", 'ఔ' to "au",
        'క' to "k", 'ఖ' to "kh", 'గ' to "g", 'ఘ' to "gh", 'చ' to "ch", 'ఛ' to "ch",
        'జ' to "j", 'ఝ' to "jh", 'ట' to "t", 'ఠ' to "th", 'డ' to "d", 'ఢ' to "dh",
        'ణ' to "n", 'త' to "t", 'థ' to "th", 'ద' to "d", 'ధ' to "dh", 'న' to "n",
        'ప' to "p", 'ఫ' to "f", 'బ' to "b", 'భ' to "bh", 'మ' to "m", 'య' to "y",
        'ర' to "r", 'ల' to "l", 'వ' to "v", 'శ' to "sh", 'ష' to "sh", 'స' to "s",
        'హ' to "h", 'ళ' to "l",
        // Matras
        'ా' to "a", 'ి' to "i", 'ీ' to "ee", 'ు' to "u", 'ూ' to "oo", 'ె' to "e",
        'ే' to "e", 'ై' to "ai", 'ొ' to "o", 'ో' to "o", 'ౌ' to "au", '్' to "", 'ం' to "m"
    )

    /**
     * Transliterates any Devanagari or Telugu Unicode characters into Roman representation.
     */
    fun toRoman(input: String): String {
        val sb = StringBuilder()
        for (ch in input) {
            when {
                devanagariMap.containsKey(ch) -> sb.append(devanagariMap[ch])
                teluguMap.containsKey(ch) -> sb.append(teluguMap[ch])
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    /**
     * Normalizes spelling variations across Romanized Indian languages:
     * - ee/i -> i
     * - oo/u -> u
     * - aa/a -> a
     * - chh -> ch
     * - collapses doubled letters (cheyyi -> cheyi)
     */
    fun normalizePhonetics(input: String): String {
        val roman = toRoman(input).lowercase()
        var text = roman.replace(Regex("[^a-z0-9\\s]"), " ")

        // Common phonetic substitutes
        text = text.replace("ee", "i")
        text = text.replace("oo", "u")
        text = text.replace("aa", "a")
        text = text.replace("chh", "ch")
        text = text.replace("ph", "f")
        text = text.replace("kh", "k")
        text = text.replace("gh", "g")
        text = text.replace("dh", "d")
        text = text.replace("bh", "b")
        text = text.replace("th", "t")

        // Collapse duplicate adjacent consonants (e.g. yy -> y, tt -> t, pp -> p)
        val collapsed = StringBuilder()
        var prev = ' '
        for (c in text) {
            if (c == prev && c.isLetter()) {
                continue
            }
            collapsed.append(c)
            prev = c
        }

        return collapsed.toString().trim().replace(Regex("\\s+"), " ")
    }
}
