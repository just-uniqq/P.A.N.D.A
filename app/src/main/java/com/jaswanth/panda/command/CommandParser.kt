package com.jaswanth.panda.command

import android.content.Context
import org.json.JSONObject

class CommandParser {

    private val languagePackManager: LanguagePackManager?
    private val commandConfig: CommandConfig
    private val loadedPackCommands = mutableMapOf<String, List<CommandDefinition>>()
    val classifier: com.jaswanth.panda.classifier.IntentClassifier

    constructor(context: Context) {
        val lpm = LanguagePackManager(context)
        this.languagePackManager = lpm
        this.classifier = com.jaswanth.panda.classifier.IntentClassifier(context)
        this.commandConfig = try {
            val jsonString = context.assets.open("commands.json").bufferedReader().use { it.readText() }
            parseConfigJson(jsonString)
        } catch (_: Exception) {
            CommandConfig(1, "en", emptyList())
        }

        // Cache commands for each available language pack
        for (lang in lpm.getAvailableLanguages()) {
            loadedPackCommands[lang.id] = lpm.loadCommands(lang.id)
        }
        retrainClassifier()
    }

    constructor(jsonContent: String) {
        this.languagePackManager = null
        this.classifier = com.jaswanth.panda.classifier.IntentClassifier()
        this.commandConfig = parseConfigJson(jsonContent)
        retrainClassifier()
    }

    private fun parseConfigJson(jsonString: String): CommandConfig {
        return try {
            val root = JSONObject(jsonString)
            val version = root.optInt("version", 1)
            val defaultLang = root.optString("default_language", "en")
            val commandsArray = root.getJSONArray("commands")
            val commandList = mutableListOf<CommandDefinition>()

            for (i in 0 until commandsArray.length()) {
                val item = commandsArray.getJSONObject(i)
                val id = item.getString("id")
                val action = item.getString("action")
                val hasArg = item.optBoolean("has_argument", false)
                val argPrefix = if (item.has("argument_prefix")) item.getString("argument_prefix") else null
                val phrasesObj = item.getJSONObject("phrases")
                val phrasesMap = mutableMapOf<String, List<String>>()

                val keys = phrasesObj.keys()
                while (keys.hasNext()) {
                    val lang = keys.next()
                    val arr = phrasesObj.getJSONArray(lang)
                    val phrases = mutableListOf<String>()
                    for (j in 0 until arr.length()) {
                        phrases.add(arr.getString(j).lowercase().trim())
                    }
                    phrasesMap[lang] = phrases
                }

                commandList.add(
                    CommandDefinition(
                        id = id,
                        action = action,
                        hasArgument = hasArg,
                        argumentPrefix = argPrefix,
                        phrases = phrasesMap
                    )
                )
            }
            CommandConfig(version, defaultLang, commandList)
        } catch (_: Exception) {
            CommandConfig(1, "en", emptyList())
        }
    }

    var userMacros: List<com.jaswanth.panda.teach.UserMacro> = emptyList()
    var enableClassifierFallback: Boolean = true

    fun parse(text: String, language: String = "en"): ParsedCommand {
        // Step 1: Strip politeness / filler words ("please", "garu", "anna", "amma", "ji", "chesi", "cheyyi", "cheyandi")
        val stripped = languagePackManager?.stripPoliteness(text) ?: text.lowercase().trim()
        val clean = stripped.ifBlank { text.lowercase().trim() }
        if (clean.isBlank()) return ParsedCommand.Unknown(text)

        // Step 1.2: Check Teach Mode voice commands ("teach", "done")
        if (clean == "teach" || clean == "start teach") {
            return ParsedCommand.StartTeach
        }
        if (clean == "done" || clean == "stop teach") {
            return ParsedCommand.StopTeach
        }

        // Step 1.5: Check User Taught Macros
        for (macro in userMacros) {
            val trigger = macro.triggerPhrase.lowercase().trim()
            if (clean == trigger || clean.contains(trigger)) {
                return ParsedCommand.ReplayMacro(macro)
            }
        }

        // Step 2: Check language pack commands first
        val packCommands = loadedPackCommands[language] ?: commandConfig.commands
        for (cmd in packCommands) {
            val phrases = cmd.phrases[language] ?: cmd.phrases[commandConfig.defaultLanguage] ?: emptyList()
            for (phrase in phrases) {
                if (cmd.hasArgument) {
                    val regexPattern = "^" + Regex.escape(phrase).replace("\\{arg\\}", "(.+)") + "$"
                    val match = regexPattern.toRegex().matchEntire(clean)
                    if (match != null && match.groupValues.size > 1) {
                        val arg = match.groupValues[1].trim()
                        return mapAction(cmd.action, arg, clean)
                    }
                } else {
                    if (clean == phrase || clean.contains(phrase)) {
                        return mapAction(cmd.action, null, clean)
                    }
                }
            }
        }

        // Also check default commands config
        for (cmd in commandConfig.commands) {
            val phrases = cmd.phrases[language] ?: cmd.phrases[commandConfig.defaultLanguage] ?: emptyList()
            for (phrase in phrases) {
                if (cmd.hasArgument) {
                    val regexPattern = "^" + Regex.escape(phrase).replace("\\{arg\\}", "(.+)") + "$"
                    val match = regexPattern.toRegex().matchEntire(clean)
                    if (match != null && match.groupValues.size > 1) {
                        val arg = match.groupValues[1].trim()
                        return mapAction(cmd.action, arg, clean)
                    }
                } else {
                    if (clean == phrase || clean.contains(phrase)) {
                        return mapAction(cmd.action, null, clean)
                    }
                }
            }
        }

        // Step 3: Robust fallbacks (English, Tenglish & Hindi)
        // Flashlight ON
        if (clean.contains("flashlight on") || clean.contains("torch on") || clean.contains("light on") || clean.contains("torch jalao")) {
            return ParsedCommand.FlashlightOn
        }
        // Flashlight OFF
        if (clean.contains("flashlight off") || clean.contains("torch off") || clean.contains("light off") || clean.contains("torch band") || clean.contains("light aapey") || clean.contains("torch aapey")) {
            return ParsedCommand.FlashlightOff
        }
        // Volume UP
        if (clean.contains("volume up") || clean.contains("increase volume") || clean.contains("volume penchu") || clean.contains("sound penchu") || clean.contains("volume badhao") || clean.contains("aawaz badhao")) {
            return ParsedCommand.VolumeUp
        }
        // Volume DOWN
        if (clean.contains("volume down") || clean.contains("decrease volume") || clean.contains("volume tagginchu") || clean.contains("sound tagginchu") || clean.contains("volume kam") || clean.contains("aawaz kam")) {
            return ParsedCommand.VolumeDown
        }

        // Tenglish Open App: "{arg} open chey", "{arg} open cheyyi"
        if (clean.endsWith(" open chey") || clean.endsWith(" open cheyyi") || clean.endsWith(" start chey")) {
            val app = clean.removeSuffix(" open chey").removeSuffix(" open cheyyi").removeSuffix(" start chey").trim()
            if (app.isNotBlank()) return ParsedCommand.OpenApp(app)
        }
        // Hindi Open App: "{arg} kholo", "{arg} open karo"
        if (clean.endsWith(" kholo") || clean.endsWith(" open karo") || clean.endsWith(" chalao")) {
            val app = clean.removeSuffix(" kholo").removeSuffix(" open karo").removeSuffix(" chalao").trim()
            if (app.isNotBlank()) return ParsedCommand.OpenApp(app)
        }
        // English Open App: "open {arg}"
        if (clean.startsWith("open ") || clean.startsWith("launch ")) {
            val app = clean.substringAfter(" ").trim()
            if (app.isNotBlank()) return ParsedCommand.OpenApp(app)
        }

        // Timers & Alarms
        if (clean.contains("timer") || clean.contains("alarm")) {
            val seconds = parseTimerSeconds(clean)
            if (seconds > 0) return ParsedCommand.SetTimer(seconds)
        }

        // Clear Cache
        if (clean.contains("cache")) {
            if (clean.endsWith(" cache clear chey") || clean.endsWith(" cache clean chey")) {
                val app = clean.removeSuffix(" cache clear chey").removeSuffix(" cache clean chey").trim()
                if (app.isNotBlank()) return ParsedCommand.ClearCache(app)
            }
            if (clean.endsWith(" cache clear karo") || clean.endsWith(" cache saaf karo")) {
                val app = clean.removeSuffix(" cache clear karo").removeSuffix(" cache saaf karo").trim()
                if (app.isNotBlank()) return ParsedCommand.ClearCache(app)
            }
            if (clean.startsWith("clear cache ")) {
                val app = clean.removePrefix("clear cache ").removePrefix("of ").trim()
                if (app.isNotBlank()) return ParsedCommand.ClearCache(app)
            } else if (clean.startsWith("clear ") && clean.endsWith(" cache")) {
                val app = clean.removePrefix("clear ").removeSuffix(" cache").trim()
                if (app.isNotBlank()) return ParsedCommand.ClearCache(app)
            }
        }

        // Step 4: Small On-Device ML Intent Classifier Fallback
        // Triggered only when fuzzy/exact confidence is low
        if (enableClassifierFallback) {
            val classification = classifier.classify(clean)
            if (classification.confidence >= 0.35) {
                if (classification.intentId.startsWith("MACRO:")) {
                    val mId = classification.intentId.removePrefix("MACRO:")
                    val macro = userMacros.find { it.id == mId }
                    if (macro != null) return ParsedCommand.ReplayMacro(macro)
                }
                when (classification.intentId) {
                    "FLASHLIGHT_ON" -> return ParsedCommand.FlashlightOn
                    "FLASHLIGHT_OFF" -> return ParsedCommand.FlashlightOff
                    "VOLUME_UP" -> return ParsedCommand.VolumeUp
                    "VOLUME_DOWN" -> return ParsedCommand.VolumeDown
                    "SET_TIMER" -> {
                        val s = parseTimerSeconds(clean)
                        return ParsedCommand.SetTimer(if (s > 0) s else 300)
                    }
                    "OPEN_APP" -> {
                        val words = clean.split("\\s+".toRegex()).filter { it !in listOf("open", "launch", "chey", "cheyyi", "kholo", "karo", "start", "app") }
                        val target = words.joinToString(" ").trim()
                        if (target.isNotBlank()) return ParsedCommand.OpenApp(target)
                    }
                    "CLEAR_CACHE" -> {
                        val words = clean.split("\\s+".toRegex()).filter { it !in listOf("clear", "cache", "clean", "saaf", "chey", "karo", "of") }
                        val target = words.joinToString(" ").trim()
                        if (target.isNotBlank()) return ParsedCommand.ClearCache(target)
                    }
                }
            }
        }

        return ParsedCommand.Unknown(text)
    }

    fun retrainClassifier() {
        val trainingData = mutableMapOf<String, MutableList<String>>()

        // 1. From loaded language packs
        for ((_, commands) in loadedPackCommands) {
            for (cmd in commands) {
                val list = trainingData.getOrPut(cmd.action) { mutableListOf() }
                for ((_, phrases) in cmd.phrases) {
                    for (p in phrases) {
                        list.add(p.replace("{arg}", "app").trim())
                    }
                }
            }
        }

        // 2. From default config commands
        for (cmd in commandConfig.commands) {
            val list = trainingData.getOrPut(cmd.action) { mutableListOf() }
            for ((_, phrases) in cmd.phrases) {
                for (p in phrases) {
                    list.add(p.replace("{arg}", "app").trim())
                }
            }
        }

        // 3. Common variants and acoustic mishearings
        trainingData.getOrPut("FLASHLIGHT_ON") { mutableListOf() }.addAll(
            listOf("torch on", "light on", "flash light on", "torchon", "torch on chey", "torch jalao", "turn on flashlight")
        )
        trainingData.getOrPut("FLASHLIGHT_OFF") { mutableListOf() }.addAll(
            listOf("torch off", "light off", "flash light off", "torchoff", "torch off chey", "torch band karo", "turn off torch")
        )
        trainingData.getOrPut("VOLUME_UP") { mutableListOf() }.addAll(
            listOf("volume up", "increase volume", "volume penchu", "sound penchu", "volume badhao", "valume up", "bolume up")
        )
        trainingData.getOrPut("VOLUME_DOWN") { mutableListOf() }.addAll(
            listOf("volume down", "decrease volume", "volume tagginchu", "volume kam karo", "volum down", "bolume down")
        )

        // 4. From user taught macros
        for (macro in userMacros) {
            trainingData.getOrPut("MACRO:${macro.id}") { mutableListOf() }.add(macro.triggerPhrase)
        }

        classifier.train(trainingData)
    }

    private fun mapAction(action: String, arg: String?, raw: String): ParsedCommand {
        return when (action) {
            "FLASHLIGHT_ON" -> ParsedCommand.FlashlightOn
            "FLASHLIGHT_OFF" -> ParsedCommand.FlashlightOff
            "VOLUME_UP" -> ParsedCommand.VolumeUp
            "VOLUME_DOWN" -> ParsedCommand.VolumeDown
            "OPEN_APP" -> if (!arg.isNullOrBlank()) ParsedCommand.OpenApp(arg) else ParsedCommand.Unknown(raw)
            "CLEAR_CACHE" -> if (!arg.isNullOrBlank()) ParsedCommand.ClearCache(arg) else ParsedCommand.Unknown(raw)
            "SET_TIMER" -> {
                val seconds = arg?.let { parseTimerSeconds(it) } ?: parseTimerSeconds(raw)
                if (seconds > 0) ParsedCommand.SetTimer(seconds) else ParsedCommand.Unknown(raw)
            }
            else -> ParsedCommand.Unknown(raw)
        }
    }

    private fun parseTimerSeconds(text: String): Int {
        val numberRegex = "(\\d+)".toRegex()
        val match = numberRegex.find(text)
        val value = match?.groupValues?.get(1)?.toIntOrNull() ?: return 0
        return when {
            text.contains("minute") || text.contains("nimisham") || text.contains("minute") -> value * 60
            text.contains("hour") || text.contains("ganta") || text.contains("ghanta") -> value * 3600
            else -> value
        }
    }
}
