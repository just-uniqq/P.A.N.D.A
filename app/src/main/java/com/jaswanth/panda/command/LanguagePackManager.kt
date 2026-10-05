package com.jaswanth.panda.command

import android.content.Context
import org.json.JSONObject

data class LanguageInfo(
    val id: String,
    val displayName: String
)

class LanguagePackManager(private val context: Context) {

    private val politenessWords = mutableSetOf<String>()
    private val availablePacks = mutableListOf<LanguageInfo>()

    init {
        loadPolitenessList()
        scanAvailablePacks()
    }

    private fun loadPolitenessList() {
        try {
            val jsonStr = context.assets.open("politeness.json").bufferedReader().use { it.readText() }
            val root = JSONObject(jsonStr)
            val arr = root.optJSONArray("filler_and_respectful_words")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    politenessWords.add(arr.getString(i).lowercase().trim())
                }
            }
        } catch (_: Exception) {
            politenessWords.addAll(
                listOf("please", "garu", "anna", "amma", "ji", "chesi", "cheyyi", "cheyandi")
            )
        }
    }

    private fun scanAvailablePacks() {
        val knownLangs = listOf(
            LanguageInfo("en", "English"),
            LanguageInfo("te", "Telugu"),
            LanguageInfo("te_tenglish", "Tenglish"),
            LanguageInfo("te-tenglish", "Telugu (Tenglish)"),
            LanguageInfo("hi", "Hindi"),
            LanguageInfo("hi_hinglish", "Hinglish")
        )
        try {
            val packDirs = context.assets.list("packs") ?: emptyArray()
            for (dir in packDirs) {
                try {
                    val paths = listOf("packs/$dir/commands_$dir.json", "packs/$dir/commands.json")
                    var loaded = false
                    for (cmdFile in paths) {
                        try {
                            val jsonStr = context.assets.open(cmdFile).bufferedReader().use { it.readText().trim() }
                            if (jsonStr.startsWith("{")) {
                                val root = JSONObject(jsonStr)
                                val langId = root.optString("language", dir)
                                val langName = root.optString("name", dir.replaceFirstChar { it.uppercase() })
                                if (availablePacks.none { it.id == langId }) {
                                    availablePacks.add(LanguageInfo(langId, langName))
                                }
                                loaded = true
                                break
                            } else if (jsonStr.startsWith("[")) {
                                val match = knownLangs.find { it.id == dir }
                                val langName = match?.displayName ?: dir.replaceFirstChar { it.uppercase() }
                                if (availablePacks.none { it.id == dir }) {
                                    availablePacks.add(LanguageInfo(dir, langName))
                                }
                                loaded = true
                                break
                            }
                        } catch (_: Exception) {}
                    }
                } catch (_: Exception) {
                }
            }
        } catch (_: Exception) {
        }

        if (availablePacks.isEmpty()) {
            availablePacks.addAll(knownLangs)
        }
    }

    fun getAvailableLanguages(): List<LanguageInfo> = availablePacks.toList()

    /**
     * Requirement: Matcher ignores filler and respectful words
     * ("please", "garu", "anna", "amma", "ji", "chesi", "cheyyi", "cheyandi") stored in JSON.
     */
    fun stripPoliteness(input: String): String {
        if (input.isBlank()) return ""
        val words = input.lowercase().split("\\s+".toRegex())
        val filtered = words.filter { it.isNotBlank() && !politenessWords.contains(it) }
        return filtered.joinToString(" ").trim()
    }

    fun loadCommands(languageId: String): List<CommandDefinition> {
        val list = mutableListOf<CommandDefinition>()
        val pathsToTry = listOf(
            "packs/$languageId/commands_$languageId.json",
            "packs/$languageId/commands.json",
            "commands.json"
        )

        for (path in pathsToTry) {
            try {
                val jsonStr = context.assets.open(path).bufferedReader().use { it.readText().trim() }
                if (jsonStr.startsWith("[")) {
                    val rootArray = org.json.JSONArray(jsonStr)
                    for (i in 0 until rootArray.length()) {
                        val item = rootArray.getJSONObject(i)
                        val id = item.getString("id")
                        val action = id
                        val slot = if (item.has("slot") && !item.isNull("slot")) item.getString("slot") else null
                        val hasArg = slot != null
                        val phrasesMap = mutableMapOf<String, List<String>>()
                        val phrasesArr = item.optJSONArray("phrases")
                        if (phrasesArr != null) {
                            val pList = mutableListOf<String>()
                            for (j in 0 until phrasesArr.length()) {
                                val pObj = phrasesArr.optJSONObject(j)
                                if (pObj != null) {
                                    pList.add(pObj.optString("text", "").lowercase().trim())
                                } else {
                                    pList.add(phrasesArr.getString(j).lowercase().trim())
                                }
                            }
                            phrasesMap[languageId] = pList
                        }
                        list.add(
                            CommandDefinition(
                                id = id,
                                action = action,
                                hasArgument = hasArg,
                                argumentPrefix = slot,
                                phrases = phrasesMap
                            )
                        )
                    }
                    if (list.isNotEmpty()) break
                } else if (jsonStr.startsWith("{")) {
                    val root = JSONObject(jsonStr)
                    val commandsArr = root.optJSONArray("commands") ?: continue

                    for (i in 0 until commandsArr.length()) {
                        val item = commandsArr.getJSONObject(i)
                        val id = item.getString("id")
                        val action = item.optString("action", id)
                        val hasArg = item.optBoolean("has_argument", false)
                        val argPrefix = if (item.has("argument_prefix")) item.getString("argument_prefix") else null

                        val phrasesMap = mutableMapOf<String, List<String>>()
                        if (item.has("phrases")) {
                            val phrasesObj = item.optJSONObject("phrases")
                            if (phrasesObj != null) {
                                val keys = phrasesObj.keys()
                                while (keys.hasNext()) {
                                    val lang = keys.next()
                                    val arr = phrasesObj.getJSONArray(lang)
                                    val pList = mutableListOf<String>()
                                    for (j in 0 until arr.length()) {
                                        pList.add(arr.getString(j).lowercase().trim())
                                    }
                                    phrasesMap[lang] = pList
                                }
                            } else {
                                val phrasesArr = item.optJSONArray("phrases")
                                if (phrasesArr != null) {
                                    val pList = mutableListOf<String>()
                                    for (j in 0 until phrasesArr.length()) {
                                        val pObj = phrasesArr.optJSONObject(j)
                                        if (pObj != null) {
                                            pList.add(pObj.optString("text", "").lowercase().trim())
                                        } else {
                                            pList.add(phrasesArr.getString(j).lowercase().trim())
                                        }
                                    }
                                    phrasesMap[languageId] = pList
                                }
                            }
                        }

                        list.add(
                            CommandDefinition(
                                id = id,
                                action = action,
                                hasArgument = hasArg,
                                argumentPrefix = argPrefix,
                                phrases = phrasesMap
                            )
                        )
                    }
                    if (list.isNotEmpty()) break
                }
            } catch (_: Exception) {
            }
        }
        return list
    }

    fun loadAliases(languageId: String): Map<String, String> {
        val aliasesMap = mutableMapOf<String, String>()
        val pathsToTry = listOf("packs/$languageId/aliases.json", "aliases.json")

        for (path in pathsToTry) {
            try {
                val jsonStr = context.assets.open(path).bufferedReader().use { it.readText() }
                val root = JSONObject(jsonStr)
                val obj = root.optJSONObject("aliases") ?: root
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    aliasesMap[key.lowercase().trim()] = obj.getString(key).lowercase().trim()
                }
            } catch (_: Exception) {
            }
        }
        return aliasesMap
    }
}
