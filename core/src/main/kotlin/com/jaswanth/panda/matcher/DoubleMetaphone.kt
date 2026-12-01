package com.jaswanth.panda.matcher

/**
 * Clean, zero-dependency implementation of the Double Metaphone phonetic encoding algorithm
 * in plain Kotlin.
 *
 * Produces a primary and optional secondary phonetic key for fuzzy speech matching.
 */
class DoubleMetaphone(private val maxCodeLen: Int = 8) {

    data class Result(val primary: String, val alternate: String)

    fun encode(input: String?): Result {
        if (input.isNullOrBlank()) return Result("", "")
        val inStr = cleanInput(input)
        if (inStr.isEmpty()) return Result("", "")

        val primary = StringBuilder()
        val alternate = StringBuilder()
        var current = 0
        val length = inStr.length

        // Handle initial exceptions
        if (startsWithAny(inStr, 0, "GN", "KN", "PN", "WR", "PS")) {
            current++
        }

        if (inStr.startsWith('X')) {
            primary.append('S')
            alternate.append('S')
            current++
        }

        while ((primary.length < maxCodeLen || alternate.length < maxCodeLen) && current < length) {
            val ch = inStr[current]

            when (ch) {
                'A', 'E', 'I', 'O', 'U', 'Y' -> {
                    if (current == 0) {
                        primary.append('A')
                        alternate.append('A')
                    }
                    current++
                }

                'B' -> {
                    primary.append('P')
                    alternate.append('P')
                    current = if (charAt(inStr, current + 1) == 'B') current + 2 else current + 1
                }

                'C' -> {
                    if (current > 1 && !isVowel(inStr, current - 2) && inStr.regionMatches(current - 1, "ACH", 0, 3) &&
                        charAt(inStr, current + 2) != 'I' && (charAt(inStr, current + 2) != 'E' || inStr.regionMatches(current - 2, "BACHER", 0, 6) || inStr.regionMatches(current - 2, "MACHER", 0, 6))
                    ) {
                        primary.append('K')
                        alternate.append('K')
                        current += 2
                    } else if (current == 0 && inStr.startsWith("CAESAR")) {
                        primary.append('S')
                        alternate.append('S')
                        current += 2
                    } else if (inStr.regionMatches(current, "CHIA", 0, 4)) {
                        primary.append('K')
                        alternate.append('K')
                        current += 2
                    } else if (inStr.regionMatches(current, "CH", 0, 2)) {
                        if (current > 0 && inStr.regionMatches(current, "CHAE", 0, 4)) {
                            primary.append('K')
                            alternate.append('X')
                            current += 2
                        } else if (current == 0 && (inStr.regionMatches(current + 1, "HARAC", 0, 5) || inStr.regionMatches(current + 1, "HARIS", 0, 5) ||
                                    inStr.regionMatches(current + 1, "HOR", 0, 3) || inStr.regionMatches(current + 1, "HYM", 0, 3) ||
                                    inStr.regionMatches(current + 1, "HIA", 0, 3) || inStr.regionMatches(current + 1, "HEM", 0, 3)) &&
                            !inStr.regionMatches(0, "CHORE", 0, 5)
                        ) {
                            primary.append('K')
                            alternate.append('K')
                            current += 2
                        } else {
                            if (current == 0) {
                                primary.append('X')
                                alternate.append('X')
                            } else {
                                primary.append('X')
                                alternate.append('K')
                            }
                            current += 2
                        }
                    } else if (inStr.regionMatches(current, "CZ", 0, 2)) {
                        primary.append('S')
                        alternate.append('X')
                        current += 2
                    } else if (inStr.regionMatches(current + 1, "IA", 0, 2)) {
                        primary.append('X')
                        alternate.append('X')
                        current += 3
                    } else if (inStr.regionMatches(current, "CC", 0, 2)) {
                        if (startsWithAny(inStr, current + 2, "I", "E", "H") && !inStr.regionMatches(current + 2, "HU", 0, 2)) {
                            primary.append('X')
                            alternate.append('X')
                            current += 3
                        } else {
                            primary.append('K')
                            alternate.append('K')
                            current += 2
                        }
                    } else if (startsWithAny(inStr, current, "CK", "CG", "CQ")) {
                        primary.append('K')
                        alternate.append('K')
                        current += 2
                    } else if (startsWithAny(inStr, current, "CI", "CE", "CY")) {
                        primary.append('S')
                        alternate.append('S')
                        current += 2
                    } else {
                        primary.append('K')
                        alternate.append('K')
                        current = if (startsWithAny(inStr, current + 1, " C", " Q", " G")) current + 2 else current + 1
                    }
                }

                'D' -> {
                    if (inStr.regionMatches(current, "DG", 0, 2)) {
                        if (startsWithAny(inStr, current + 2, "I", "E", "Y")) {
                            primary.append('J')
                            alternate.append('J')
                            current += 3
                        } else {
                            primary.append("TK")
                            alternate.append("TK")
                            current += 2
                        }
                    } else if (startsWithAny(inStr, current, "DT", "DD")) {
                        primary.append('T')
                        alternate.append('T')
                        current += 2
                    } else {
                        primary.append('T')
                        alternate.append('T')
                        current++
                    }
                }

                'F' -> {
                    primary.append('F')
                    alternate.append('F')
                    current = if (charAt(inStr, current + 1) == 'F') current + 2 else current + 1
                }

                'G' -> {
                    if (charAt(inStr, current + 1) == 'H') {
                        if (current > 0 && !isVowel(inStr, current - 1)) {
                            primary.append('K')
                            alternate.append('K')
                            current += 2
                        } else if (current == 0) {
                            if (charAt(inStr, current + 2) == 'I') {
                                primary.append('J')
                                alternate.append('J')
                            } else {
                                primary.append('K')
                                alternate.append('K')
                            }
                            current += 2
                        } else {
                            current += 2
                        }
                    } else if (charAt(inStr, current + 1) == 'N') {
                        if (current == 1 && isVowel(inStr, 0) && !isSlavoGermanic(inStr)) {
                            primary.append("KN")
                            alternate.append('N')
                        } else if (!inStr.regionMatches(current + 2, "EY", 0, 2) && charAt(inStr, current + 1) != 'Y' && !isSlavoGermanic(inStr)) {
                            primary.append('N')
                            alternate.append("KN")
                        } else {
                            primary.append("KN")
                            alternate.append("KN")
                        }
                        current += 2
                    } else if (inStr.regionMatches(current + 1, "LI", 0, 2) && !isSlavoGermanic(inStr)) {
                        primary.append("KL")
                        alternate.append('L')
                        current += 2
                    } else if (current == 0 && (charAt(inStr, current + 1) == 'Y' || startsWithAny(inStr, current + 1, "ES", "EP", "EB", "EL", "EY", "IB", "IL", "IN", "IE", "EI", "ER"))) {
                        primary.append('K')
                        alternate.append('J')
                        current += 2
                    } else {
                        primary.append('K')
                        alternate.append('K')
                        current = if (charAt(inStr, current + 1) == 'G') current + 2 else current + 1
                    }
                }

                'H' -> {
                    if ((current == 0 || isVowel(inStr, current - 1)) && isVowel(inStr, current + 1)) {
                        primary.append('H')
                        alternate.append('H')
                        current += 2
                    } else {
                        current++
                    }
                }

                'J' -> {
                    if (inStr.regionMatches(current, "JOSE", 0, 4) || inStr.regionMatches(0, "SAN ", 0, 4)) {
                        if ((current == 0 && charAt(inStr, current + 4) == ' ') || inStr.regionMatches(0, "SAN ", 0, 4)) {
                            primary.append('H')
                            alternate.append('H')
                        } else {
                            primary.append('J')
                            alternate.append('H')
                        }
                        current++
                    } else {
                        if (current == 0 && !inStr.regionMatches(current, "JOSE", 0, 4)) {
                            primary.append('J')
                            alternate.append('A')
                        } else if (isVowel(inStr, current - 1) && !isSlavoGermanic(inStr) && (charAt(inStr, current + 1) == 'A' || charAt(inStr, current + 1) == 'O')) {
                            primary.append('J')
                            alternate.append('H')
                        } else if (current == length - 1) {
                            primary.append('J')
                        } else {
                            primary.append('J')
                            alternate.append('J')
                        }
                        current = if (charAt(inStr, current + 1) == 'J') current + 2 else current + 1
                    }
                }

                'K' -> {
                    primary.append('K')
                    alternate.append('K')
                    current = if (charAt(inStr, current + 1) == 'K') current + 2 else current + 1
                }

                'L' -> {
                    if (charAt(inStr, current + 1) == 'L') {
                        if (current == length - 3 && startsWithAny(inStr, current - 1, "ILLO", "ILLA", "ALLE")) {
                            primary.append('L')
                            current += 2
                        } else {
                            primary.append('L')
                            alternate.append('L')
                            current += 2
                        }
                    } else {
                        primary.append('L')
                        alternate.append('L')
                        current++
                    }
                }

                'M' -> {
                    primary.append('M')
                    alternate.append('M')
                    current = if (charAt(inStr, current + 1) == 'M' || (inStr.regionMatches(current - 1, "UMB", 0, 3) && (current + 1 == length - 1 || inStr.regionMatches(current + 2, "ER", 0, 2)))) current + 2 else current + 1
                }

                'N' -> {
                    primary.append('N')
                    alternate.append('N')
                    current = if (charAt(inStr, current + 1) == 'N') current + 2 else current + 1
                }

                'P' -> {
                    if (charAt(inStr, current + 1) == 'H') {
                        primary.append('F')
                        alternate.append('F')
                        current += 2
                    } else {
                        primary.append('P')
                        alternate.append('P')
                        current = if (startsWithAny(inStr, current + 1, "P", "B")) current + 2 else current + 1
                    }
                }

                'Q' -> {
                    primary.append('K')
                    alternate.append('K')
                    current = if (charAt(inStr, current + 1) == 'Q') current + 2 else current + 1
                }

                'R' -> {
                    primary.append('R')
                    alternate.append('R')
                    current = if (charAt(inStr, current + 1) == 'R') current + 2 else current + 1
                }

                'S' -> {
                    if (inStr.regionMatches(current, "SH", 0, 2)) {
                        primary.append('X')
                        alternate.append('X')
                        current += 2
                    } else if (inStr.regionMatches(current, "SIO", 0, 3) || inStr.regionMatches(current, "SIA", 0, 3)) {
                        primary.append('S')
                        alternate.append('X')
                        current += 3
                    } else if (startsWithAny(inStr, current, "SC", "SCH")) {
                        if (charAt(inStr, current + 2) == 'H') {
                            primary.append('X')
                            alternate.append('X')
                            current += 3
                        } else if (startsWithAny(inStr, current + 2, "I", "E", "Y")) {
                            primary.append('S')
                            alternate.append('S')
                            current += 3
                        } else {
                            primary.append("SK")
                            alternate.append("SK")
                            current += 3
                        }
                    } else {
                        primary.append('S')
                        alternate.append('S')
                        current = if (startsWithAny(inStr, current + 1, "S", "Z")) current + 2 else current + 1
                    }
                }

                'T' -> {
                    if (inStr.regionMatches(current, "TION", 0, 4) || inStr.regionMatches(current, "TIA", 0, 3)) {
                        primary.append('X')
                        alternate.append('X')
                        current += 3
                    } else if (inStr.regionMatches(current, "TH", 0, 2)) {
                        primary.append('0') // theta sound
                        alternate.append('T')
                        current += 2
                    } else {
                        primary.append('T')
                        alternate.append('T')
                        current = if (startsWithAny(inStr, current + 1, "T", "D")) current + 2 else current + 1
                    }
                }

                'V' -> {
                    primary.append('F')
                    alternate.append('F')
                    current = if (charAt(inStr, current + 1) == 'V') current + 2 else current + 1
                }

                'W' -> {
                    if (inStr.regionMatches(current, "WR", 0, 2)) {
                        primary.append('R')
                        alternate.append('R')
                        current += 2
                    } else if (current == 0 && (isVowel(inStr, current + 1) || inStr.regionMatches(current, "WH", 0, 2))) {
                        primary.append('A')
                        alternate.append('F')
                        current++
                    } else {
                        current++
                    }
                }

                'X' -> {
                    if (!(current == length - 1 && (inStr.regionMatches(current - 3, "IAU", 0, 3) || inStr.regionMatches(current - 2, "AU", 0, 2) || inStr.regionMatches(current - 2, "OU", 0, 2)))) {
                        primary.append("KS")
                        alternate.append("KS")
                    }
                    current = if (startsWithAny(inStr, current + 1, "C", "X")) current + 2 else current + 1
                }

                'Z' -> {
                    if (charAt(inStr, current + 1) == 'H') {
                        primary.append('J')
                        alternate.append('J')
                        current += 2
                    } else {
                        primary.append('S')
                        alternate.append('S')
                        current = if (charAt(inStr, current + 1) == 'Z') current + 2 else current + 1
                    }
                }

                else -> current++
            }
        }

        return Result(
            primary.take(maxCodeLen).toString(),
            alternate.take(maxCodeLen).toString()
        )
    }

    private fun cleanInput(input: String): String {
        return input.uppercase().trim().filter { it in 'A'..'Z' }
    }

    private fun charAt(str: String, index: Int): Char = if (index in str.indices) str[index] else ' '

    private fun isVowel(str: String, index: Int): Boolean {
        if (index !in str.indices) return false
        return str[index] in "AEIOUY"
    }

    private fun startsWithAny(str: String, start: Int, vararg prefixes: String): Boolean {
        for (p in prefixes) {
            if (str.regionMatches(start, p, 0, p.length, ignoreCase = true)) return true
        }
        return false
    }

    private fun isSlavoGermanic(str: String): Boolean {
        return str.contains("W") || str.contains("K") || str.contains("CZ") || str.contains("WITZ")
    }
}
