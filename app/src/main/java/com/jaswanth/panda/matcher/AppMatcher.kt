package com.jaswanth.panda.matcher

import android.content.Context
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.min

data class InstalledApp(
    val label: String,
    val packageName: String
)

sealed class AppMatchResult {
    data class Success(val app: InstalledApp, val score: Double) : AppMatchResult()
    data class Ambiguous(val candidate1: InstalledApp, val candidate2: InstalledApp, val diff: Double) : AppMatchResult()
    data class NoMatch(val query: String, val bestScore: Double) : AppMatchResult()
}

class AppMatcher(
    private val aliases: Map<String, String> = emptyMap(),
    private val similarityThreshold: Double = 0.60,
    private val ambiguityDelta: Double = 0.08
) {
    private val doubleMetaphone = DoubleMetaphone()

    companion object {
        fun fromAssets(context: Context): AppMatcher {
            val aliasesMap = mutableMapOf<String, String>()
            try {
                val jsonStr = context.assets.open("aliases.json").bufferedReader().use { it.readText() }
                val root = JSONObject(jsonStr)
                val obj = root.optJSONObject("aliases") ?: root
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    aliasesMap[key.lowercase().trim()] = obj.getString(key).lowercase().trim()
                }
            } catch (_: Exception) {
            }
            return AppMatcher(aliasesMap)
        }
    }

    fun match(query: String, installedApps: List<InstalledApp>): AppMatchResult {
        val cleanQuery = query.lowercase().trim().replace(Regex("[^a-z0-9 ]"), "")
        if (cleanQuery.isBlank() || installedApps.isEmpty()) {
            return AppMatchResult.NoMatch(query, 0.0)
        }

        // Check alias mapping
        val resolvedQuery = aliases[cleanQuery] ?: cleanQuery

        // Exact match check first
        val exact = installedApps.firstOrNull { it.label.equals(resolvedQuery, ignoreCase = true) }
        if (exact != null) {
            return AppMatchResult.Success(exact, 1.0)
        }

        val queryMeta = doubleMetaphone.encode(resolvedQuery)
        val queryWords = resolvedQuery.split("\\s+".toRegex()).filter { it.isNotBlank() }

        val scored = installedApps.map { app ->
            val appLabel = app.label.lowercase().trim().replace(Regex("[^a-z0-9 ]"), "")
            val score = computeSimilarity(resolvedQuery, queryWords, queryMeta, appLabel)
            ScoredApp(app, score)
        }.sortedByDescending { it.score }

        val best = scored.firstOrNull() ?: return AppMatchResult.NoMatch(query, 0.0)

        if (best.score < similarityThreshold) {
            return AppMatchResult.NoMatch(query, best.score)
        }

        // Ambiguity check
        if (scored.size > 1) {
            val second = scored[1]
            val diff = best.score - second.score
            if (diff < ambiguityDelta && second.score >= similarityThreshold) {
                return AppMatchResult.Ambiguous(best.app, second.app, diff)
            }
        }

        return AppMatchResult.Success(best.app, best.score)
    }

    fun scoreSimilarity(query: String, label: String): Double {
        val cleanQuery = query.lowercase().trim().replace(Regex("[^a-z0-9 ]"), "")
        val cleanLabel = label.lowercase().trim().replace(Regex("[^a-z0-9 ]"), "")
        if (cleanQuery.isBlank() || cleanLabel.isBlank()) return 0.0
        val queryWords = cleanQuery.split("\\s+".toRegex()).filter { it.isNotBlank() }
        val queryMeta = doubleMetaphone.encode(cleanQuery)
        return computeSimilarity(cleanQuery, queryWords, queryMeta, cleanLabel)
    }

    private fun computeSimilarity(
        query: String,
        queryWords: List<String>,
        queryMeta: DoubleMetaphone.Result,
        appLabel: String
    ): Double {
        if (appLabel == query) return 1.0
        if (appLabel.startsWith(query) || query.startsWith(appLabel)) {
            val ratio = min(query.length, appLabel.length).toDouble() / max(query.length, appLabel.length)
            return 0.85 + (0.15 * ratio)
        }

        // Levenshtein normalized similarity
        val levDist = levenshteinDistance(query, appLabel)
        val maxLen = max(query.length, appLabel.length)
        val editSim = if (maxLen == 0) 1.0 else 1.0 - (levDist.toDouble() / maxLen)

        // Phonetic matching
        val appMeta = doubleMetaphone.encode(appLabel)
        var phoneticSim = 0.0
        if (queryMeta.primary.isNotEmpty() && appMeta.primary.isNotEmpty()) {
            if (queryMeta.primary == appMeta.primary) {
                phoneticSim = 0.95
            } else if (queryMeta.alternate == appMeta.primary || queryMeta.primary == appMeta.alternate ||
                (queryMeta.alternate.isNotEmpty() && queryMeta.alternate == appMeta.alternate)
            ) {
                phoneticSim = 0.85
            }
        }

        // Sub-word phonetic matching for multi-word labels
        val appWords = appLabel.split("\\s+".toRegex()).filter { it.isNotBlank() }
        for (w in appWords) {
            val wMeta = doubleMetaphone.encode(w)
            if (queryMeta.primary.isNotEmpty() && queryMeta.primary == wMeta.primary) {
                phoneticSim = max(phoneticSim, 0.88)
            }
            // If query consists of words, test per-word match
            for (qw in queryWords) {
                val qwMeta = doubleMetaphone.encode(qw)
                if (qwMeta.primary.isNotEmpty() && qwMeta.primary == wMeta.primary) {
                    phoneticSim = max(phoneticSim, 0.80)
                }
            }
        }

        return max(editSim, phoneticSim * 0.85 + editSim * 0.15)
    }

    private fun levenshteinDistance(s1: String, s2: String): Int {
        val dp = Array(s1.length + 1) { IntArray(s2.length + 1) }
        for (i in 0..s1.length) dp[i][0] = i
        for (j in 0..s2.length) dp[0][j] = j

        for (i in 1..s1.length) {
            for (j in 1..s2.length) {
                val cost = if (s1[i - 1] == s2[j - 1]) 0 else 1
                dp[i][j] = min(
                    min(dp[i - 1][j] + 1, dp[i][j - 1] + 1),
                    dp[i - 1][j - 1] + cost
                )
            }
        }
        return dp[s1.length][s2.length]
    }

    private data class ScoredApp(val app: InstalledApp, val score: Double)
}
