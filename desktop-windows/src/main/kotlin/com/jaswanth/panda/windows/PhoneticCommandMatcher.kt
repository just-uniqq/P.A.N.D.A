package com.jaswanth.panda.windows

import com.jaswanth.panda.classifier.PandaPreprocessor
import com.jaswanth.panda.command.CommandDefinition
import java.io.File
import kotlin.math.max

/**
 * Discovers installed Windows app names from Start Menu shortcut (.lnk) files locally.
 * Reads filenames only; zero network behavior.
 */
object InstalledAppDiscovery {
    private val ignoredPrefixes = listOf("uninstall", "readme", "help", "documentation", "manual")

    fun defaultStartMenuDirs(): List<File> {
        val dirs = mutableListOf<File>()
        System.getenv("ProgramData")?.takeIf { it.isNotBlank() }?.let {
            dirs.add(File(it, "Microsoft\\Windows\\Start Menu\\Programs"))
        }
        System.getenv("AppData")?.takeIf { it.isNotBlank() }?.let {
            dirs.add(File(it, "Microsoft\\Windows\\Start Menu\\Programs"))
        }
        return dirs
    }

    fun discoverShortcuts(dirs: List<File> = defaultStartMenuDirs()): Map<String, File> {
        val result = linkedMapOf<String, File>()
        for (dir in dirs) {
            if (!dir.isDirectory) continue
            dir.walkTopDown()
                .filter { it.isFile && it.extension.equals("lnk", ignoreCase = true) }
                .forEach { file ->
                    val name = file.nameWithoutExtension.trim().lowercase()
                    if (name.isNotBlank() && ignoredPrefixes.none { name.startsWith(it) }) {
                        result.putIfAbsent(name, file)
                    }
                }
        }
        return result
    }

    fun discoverNames(dirs: List<File> = defaultStartMenuDirs()): List<String> {
        return discoverShortcuts(dirs).keys.toList()
    }
}

data class PhoneticMatchResult(
    val commandId: String,
    val argument: String? = null,
    val similarity: Float
)

/**
 * Matches near-miss / misheard Whisper transcripts to known pack commands
 * using PandaPreprocessor / DoubleMetaphone phonetic keys.
 * Never auto-accepts fuzzy matches for risky commands.
 */
class PhoneticCommandMatcher(
    private val similarityThreshold: Float = DEFAULT_SIMILARITY_THRESHOLD,
    private val marginThreshold: Float = DEFAULT_MARGIN_THRESHOLD,
    private val knownApps: List<String> = (DEFAULT_KNOWN_APPS + InstalledAppDiscovery.discoverNames()).distinct()
) {
    companion object {
        const val DEFAULT_SIMILARITY_THRESHOLD = 0.72f
        const val DEFAULT_MARGIN_THRESHOLD = 0.08f
        const val MIN_FUZZY_CHARS = 6
        const val MIN_FUZZY_WORDS = 2

        val RISKY_COMMAND_IDS = setOf(
            "win_lock_screen",
            "win_delete",
            "win_move",
            "win_shutdown",
            "win_restart",
            "win_sign_out"
        )

        private val RISKY_KEYWORDS = setOf("lock", "delete", "move", "shutdown", "restart", "sign out")

        val DEFAULT_KNOWN_APPS = listOf(
            "chrome",
            "edge",
            "notepad",
            "calculator",
            "calc",
            "paint",
            "explorer",
            "file explorer",
            "terminal",
            "powershell",
            "cmd",
            "settings",
            "task manager"
        )
    }

    fun isRiskyCommand(commandId: String, phrase: String = ""): Boolean {
        if (RISKY_COMMAND_IDS.contains(commandId)) return true
        val lowerId = commandId.lowercase()
        val lowerPhrase = phrase.lowercase()
        return RISKY_KEYWORDS.any { kw -> lowerId.contains(kw) || lowerPhrase.contains(kw) }
    }

    fun match(input: String, commands: List<CommandDefinition>): PhoneticMatchResult? {
        val cleanInput = input.lowercase().trim()
        if (cleanInput.isBlank()) return null

        val normalizedForSafety = cleanInput.replace(Regex("^[\\s.,!?;:'\"-]+|[\\s.,!?;:'\"-]+$"), "")
        val words = normalizedForSafety.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (normalizedForSafety.length < MIN_FUZZY_CHARS || words.size < MIN_FUZZY_WORDS) {
            return null
        }

        var best: PhoneticMatchResult? = null

        for (cmd in commands) {
            if (isRiskyCommand(cmd.id)) continue
            val phrases = cmd.phrases.values.flatten()
            for (phrase in phrases) {
                if (isRiskyCommand(cmd.id, phrase)) continue

                val candidate = if (cmd.hasArgument && phrase.contains("{arg}")) {
                    matchSlotPhrase(cleanInput, cmd.id, phrase)
                } else {
                    matchFixedPhrase(cleanInput, cmd.id, phrase)
                }

                if (candidate != null && candidate.similarity >= similarityThreshold) {
                    if (best == null || candidate.similarity > best.similarity) {
                        best = candidate
                    }
                }
            }
        }

        return best
    }

    private fun matchFixedPhrase(input: String, commandId: String, phrase: String): PhoneticMatchResult? {
        val sim = phoneticSimilarity(input, phrase)
        return if (sim >= similarityThreshold) {
            PhoneticMatchResult(commandId = commandId, argument = null, similarity = sim)
        } else {
            null
        }
    }

    private fun matchSlotPhrase(input: String, commandId: String, phrase: String): PhoneticMatchResult? {
        val words = input.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.size < 2) return null

        val parts = phrase.split("{arg}")
        if (parts.size != 2) return null
        val prefix = parts[0].trim()
        val suffix = parts[1].trim()

        val prefixWordCount = if (prefix.isEmpty()) 0 else prefix.split(Regex("\\s+")).size
        val suffixWordCount = if (suffix.isEmpty()) 0 else suffix.split(Regex("\\s+")).size
        if (words.size <= prefixWordCount + suffixWordCount) return null

        val prefixActual = words.take(prefixWordCount).joinToString(" ")
        val suffixActual = words.takeLast(suffixWordCount).joinToString(" ")
        val argActual = words.subList(prefixWordCount, words.size - suffixWordCount).joinToString(" ")

        val prefixSim = if (prefixWordCount == 0) 1.0f else phoneticSimilarity(prefixActual, prefix)
        val suffixSim = if (suffixWordCount == 0) 1.0f else phoneticSimilarity(suffixActual, suffix)
        val verbSim = minOf(prefixSim, suffixSim)
        if (verbSim < similarityThreshold) return null

        // Match the extracted argument against known app names phonetically
        val resolvedApp = resolveAppName(argActual) ?: return null
        val appSim = phoneticSimilarity(argActual, resolvedApp)
        val combined = (verbSim + appSim) / 2f
        return PhoneticMatchResult(commandId = commandId, argument = resolvedApp, similarity = combined)
    }

    fun isExactOrMergedKnownApp(arg: String): String? {
        val cleanArg = arg.lowercase().trim()
        if (cleanArg.isBlank()) return null
        val mergedArg = cleanArg.replace(Regex("\\s+"), "")
        return knownApps.firstOrNull { app ->
            val lower = app.lowercase().trim()
            lower == cleanArg || lower.replace(Regex("\\s+"), "") == mergedArg
        }
    }

    fun resolveAppName(arg: String): String? {
        val cleanArg = arg.lowercase().trim()
        if (cleanArg.isBlank()) return null

        isExactOrMergedKnownApp(cleanArg)?.let { return it }

        val mergedArg = cleanArg.replace(Regex("\\s+"), "")
        var bestApp: String? = null
        var bestSim = 0f
        var secondBestSim = 0f

        for (app in knownApps) {
            val mergedApp = app.lowercase().replace(Regex("\\s+"), "")
            val sim = max(
                phoneticSimilarity(cleanArg, app),
                phoneticSimilarity(mergedArg, mergedApp)
            )
            if (sim > bestSim) {
                secondBestSim = bestSim
                bestSim = sim
                bestApp = app
            } else if (sim > secondBestSim) {
                secondBestSim = sim
            }
        }
        return if (bestApp != null && bestSim >= similarityThreshold && (bestSim - secondBestSim) >= marginThreshold) {
            bestApp
        } else {
            null
        }
    }

    internal fun phoneticSimilarity(a: String, b: String): Float {
        val keyA = PandaPreprocessor.getPhoneticKey(a).trim()
        val keyB = PandaPreprocessor.getPhoneticKey(b).trim()
        if (keyA.isEmpty() || keyB.isEmpty()) return 0f
        if (keyA == keyB) return 1.0f

        val compactA = keyA.replace(" ", "")
        val compactB = keyB.replace(" ", "")
        if (compactA == compactB) return 1.0f

        val simSpaced = normalizedSimilarity(keyA, keyB)
        val simCompact = normalizedSimilarity(compactA, compactB)
        return max(simSpaced, simCompact)
    }

    private fun normalizedSimilarity(a: String, b: String): Float {
        val maxLen = max(a.length, b.length)
        if (maxLen == 0) return 1.0f
        val dist = levenshtein(a, b)
        return (1.0f - dist.toFloat() / maxLen.toFloat()).coerceIn(0f, 1f)
    }

    private fun levenshtein(a: String, b: String): Int {
        val dp = Array(a.length + 1) { IntArray(b.length + 1) }
        for (i in 0..a.length) dp[i][0] = i
        for (j in 0..b.length) dp[0][j] = j
        for (i in 1..a.length) {
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                dp[i][j] = minOf(dp[i - 1][j] + 1, dp[i][j - 1] + 1, dp[i - 1][j - 1] + cost)
            }
        }
        return dp[a.length][b.length]
    }
}
