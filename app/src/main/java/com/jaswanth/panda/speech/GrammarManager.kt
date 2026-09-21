package com.jaswanth.panda.speech

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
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
        val candidateWords = LinkedHashSet<String>()

        // 1. Words from commands.json
        try {
            val jsonStr = context.assets.open("commands.json").bufferedReader().use { it.readText() }
            val root = JSONObject(jsonStr)
            val commands = root.optJSONArray("commands") ?: JSONArray()
            for (i in 0 until commands.length()) {
                val cmd = commands.getJSONObject(i)
                val phrasesObj = cmd.optJSONObject("phrases") ?: JSONObject()
                val keys = phrasesObj.keys()
                while (keys.hasNext()) {
                    val lang = keys.next()
                    val arr = phrasesObj.getJSONArray(lang)
                    for (j in 0 until arr.length()) {
                        val phrase = arr.getString(j)
                        extractWords(phrase, candidateWords)
                    }
                }
            }
        } catch (_: Exception) {
        }

        // 2. Numbers & time units
        candidateWords.addAll(numberWords)

        // 3. Words from aliases.json
        try {
            val jsonStr = context.assets.open("aliases.json").bufferedReader().use { it.readText() }
            val root = JSONObject(jsonStr)
            val aliases = root.optJSONObject("aliases") ?: root
            val keys = aliases.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                extractWords(key, candidateWords)
                extractWords(aliases.getString(key), candidateWords)
            }
        } catch (_: Exception) {
        }

        // 4. Installed launcher app labels
        if (includeInstalledApps) {
            try {
                val pm = context.packageManager
                val intent = Intent(Intent.ACTION_MAIN, null).apply {
                    addCategory(Intent.CATEGORY_LAUNCHER)
                }
                val activities = pm.queryIntentActivities(intent, 0)
                for (resolveInfo in activities) {
                    val label = resolveInfo.loadLabel(pm).toString()
                    extractWords(label, candidateWords)
                }
            } catch (_: Exception) {
            }
        }

        val validWords = mutableListOf<String>()
        val droppedWords = mutableListOf<String>()

        if (vocab.isEmpty()) {
            // If words.txt could not be read, include all candidates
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

        // Add "[unk]" token for out-of-vocabulary handling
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

    private fun extractWords(text: String, out: MutableSet<String>) {
        val clean = text.lowercase().replace(Regex("[{}]"), " ")
        val parts = clean.split(Regex("[^a-z0-9]")).filter { it.isNotBlank() }
        out.addAll(parts)
    }
}
