package com.jaswanth.panda.speech

import android.content.Context
import android.content.Intent
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class GrammarResult(
    val grammarJson: String,
    val validWords: List<String>,
    val droppedWords: List<String>
)

object GrammarManager {

    private val numberWords = listOf(
        "zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten",
        "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen",
        "twenty", "thirty", "forty", "fifty", "sixty", "minute", "minutes", "second", "seconds", "hour", "hours"
    )

    private val nonWordCharRegex = Regex("[^\\p{L}\\p{M}\\p{N}]")

    fun loadVocabulary(modelDir: File): Set<String> {
        val wordsFile = File(modelDir, "graph/words.txt")
        if (!wordsFile.exists()) return emptySet()

        val vocab = HashSet<String>(150000)
        try {
            wordsFile.bufferedReader().useLines { lines ->
                for (line in lines) {
                    val word = line.substringBefore(' ').trim().lowercase()
                    if (word.isNotBlank()) {
                        vocab.add(word)
                    }
                }
            }
        } catch (_: Exception) {
        }
        return vocab
    }

    fun buildGrammar(
        context: Context,
        modelDir: File,
        includeInstalledApps: Boolean = true
    ): GrammarResult {
        val vocab = loadVocabulary(modelDir)
        val jsonSources = mutableListOf<String>()

        val assetPaths = listOf(
            "commands.json",
            "aliases.json",
            "packs/en/commands_en.json",
            "packs/hi/commands_hi.json",
            "packs/hi_hinglish/commands_hinglish.json",
            "packs/te/commands_te.json",
            "packs/te_tenglish/commands_tenglish.json",
            "packs/te-tenglish/commands_tenglish.json"
        )
        for (path in assetPaths) {
            try {
                jsonSources.add(context.assets.open(path).bufferedReader().use { it.readText() })
            } catch (_: Exception) {
            }
        }

        val appWords = LinkedHashSet<String>()
        if (includeInstalledApps) {
            try {
                val pm = context.packageManager
                val intent = Intent(Intent.ACTION_MAIN, null).apply {
                    addCategory(Intent.CATEGORY_LAUNCHER)
                }
                val activities = pm.queryIntentActivities(intent, 0)
                for (resolveInfo in activities) {
                    val label = resolveInfo.loadLabel(pm).toString()
                    extractWords(label, appWords)
                }
            } catch (_: Exception) {
            }
        }

        return buildGrammarFromSources(
            vocab = vocab,
            jsonSources = jsonSources,
            extraWords = appWords
        )
    }

    /**
     * Pure-JVM grammar builder for unit testing and cross-platform reuse.
     * Supports root commands.json objects, aliases.json objects, and pack JSON arrays,
     * preserving both ASCII and Indic Unicode letters (Devanagari, Telugu, etc.).
     */
    fun buildGrammarFromSources(
        vocab: Set<String>,
        jsonSources: List<String>,
        extraWords: Collection<String> = emptyList()
    ): GrammarResult {
        val candidateWords = LinkedHashSet<String>()

        for (raw in jsonSources) {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) continue
            try {
                if (trimmed.startsWith("[")) {
                    val arr = JSONArray(trimmed)
                    extractFromCommandArray(arr, candidateWords)
                } else if (trimmed.startsWith("{")) {
                    val root = JSONObject(trimmed)
                    val commands = root.optJSONArray("commands")
                    if (commands != null) {
                        extractFromCommandArray(commands, candidateWords)
                    } else {
                        val aliases = root.optJSONObject("aliases") ?: root
                        val keys = aliases.keys()
                        while (keys.hasNext()) {
                            val key = keys.next()
                            extractWords(key, candidateWords)
                            val value = aliases.optString(key, "")
                            if (value.isNotBlank()) extractWords(value, candidateWords)
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }

        candidateWords.addAll(numberWords)
        for (w in extraWords) {
            extractWords(w, candidateWords)
        }

        val validWords = mutableListOf<String>()
        val droppedWords = mutableListOf<String>()

        if (vocab.isEmpty()) {
            validWords.addAll(candidateWords)
        } else {
            for (w in candidateWords) {
                if (vocab.contains(w)) {
                    validWords.add(w)
                } else {
                    droppedWords.add(w)
                }
            }
        }

        if (!validWords.contains("[unk]")) {
            validWords.add("[unk]")
        }

        val jsonArray = JSONArray()
        for (w in validWords) {
            jsonArray.put(w)
        }

        return GrammarResult(
            grammarJson = jsonArray.toString(),
            validWords = validWords,
            droppedWords = droppedWords.sorted()
        )
    }

    private fun extractFromCommandArray(commands: JSONArray, out: MutableSet<String>) {
        for (i in 0 until commands.length()) {
            val cmd = commands.optJSONObject(i) ?: continue
            val phrasesObj = cmd.optJSONObject("phrases")
            if (phrasesObj != null) {
                val keys = phrasesObj.keys()
                while (keys.hasNext()) {
                    val lang = keys.next()
                    val arr = phrasesObj.optJSONArray(lang) ?: continue
                    for (j in 0 until arr.length()) {
                        extractWords(arr.optString(j, ""), out)
                    }
                }
            } else {
                val phrasesArr = cmd.optJSONArray("phrases") ?: continue
                for (j in 0 until phrasesArr.length()) {
                    val obj = phrasesArr.optJSONObject(j)
                    if (obj != null) {
                        extractWords(obj.optString("text", ""), out)
                    } else {
                        extractWords(phrasesArr.optString(j, ""), out)
                    }
                }
            }
        }
    }

    fun extractWords(text: String, out: MutableSet<String>) {
        val clean = text.lowercase()
            .replace("{arg}", " ")
            .replace(Regex("[{}]"), " ")
        val parts = clean.split(nonWordCharRegex).filter { it.isNotBlank() }
        out.addAll(parts)
    }
}
