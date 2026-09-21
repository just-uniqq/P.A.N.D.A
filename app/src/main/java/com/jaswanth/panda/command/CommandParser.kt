package com.jaswanth.panda.command

import android.content.Context
import org.json.JSONObject

class CommandParser {

    private val commandConfig: CommandConfig

    constructor(context: Context) {
        this.commandConfig = try {
            val jsonString = context.assets.open("commands.json").bufferedReader().use { it.readText() }
            parseConfigJson(jsonString)
        } catch (_: Exception) {
            CommandConfig(1, "en", emptyList())
        }
    }

    constructor(jsonContent: String) {
        this.commandConfig = parseConfigJson(jsonContent)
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

    fun parse(text: String, language: String = "en"): ParsedCommand {
        val clean = text.lowercase().trim()
        if (clean.isBlank()) return ParsedCommand.Unknown(text)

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

        // Robust fallbacks
        if (clean.contains("flashlight on") || clean.contains("torch on")) return ParsedCommand.FlashlightOn
        if (clean.contains("flashlight off") || clean.contains("torch off")) return ParsedCommand.FlashlightOff
        if (clean.contains("volume up") || clean.contains("increase volume")) return ParsedCommand.VolumeUp
        if (clean.contains("volume down") || clean.contains("decrease volume")) return ParsedCommand.VolumeDown
        if (clean.startsWith("open ") || clean.startsWith("launch ")) {
            val app = clean.substringAfter(" ").trim()
            if (app.isNotBlank()) return ParsedCommand.OpenApp(app)
        }
        if (clean.contains("timer")) {
            val seconds = parseTimerSeconds(clean)
            if (seconds > 0) return ParsedCommand.SetTimer(seconds)
        }
        if (clean.startsWith("clear cache ")) {
            val app = clean.removePrefix("clear cache ").removePrefix("of ").trim()
            if (app.isNotBlank()) return ParsedCommand.ClearCache(app)
        } else if (clean.startsWith("clear ") && clean.endsWith(" cache")) {
            val app = clean.removePrefix("clear ").removeSuffix(" cache").trim()
            if (app.isNotBlank()) return ParsedCommand.ClearCache(app)
        }

        return ParsedCommand.Unknown(text)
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
            text.contains("minute") -> value * 60
            text.contains("hour") -> value * 3600
            else -> value
        }
    }
}
