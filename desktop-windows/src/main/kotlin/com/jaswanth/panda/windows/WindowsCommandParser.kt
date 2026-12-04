package com.jaswanth.panda.windows

import com.jaswanth.panda.classifier.IntentClassifier
import com.jaswanth.panda.classifier.PandaPreprocessor
import com.jaswanth.panda.command.ActionRequest
import com.jaswanth.panda.command.CommandDefinition
import com.jaswanth.panda.command.CommandPackSource
import com.jaswanth.panda.command.OperationGuard
import com.jaswanth.panda.command.ResolutionStatus
import com.jaswanth.panda.matcher.IndicTransliterator
import org.json.JSONArray
import java.io.File

class ClasspathPackSource(
    private val classLoader: ClassLoader = ClasspathPackSource::class.java.classLoader
) : CommandPackSource {
    override fun readText(relativePath: String): String? {
        return classLoader.getResourceAsStream(relativePath)
            ?.bufferedReader(Charsets.UTF_8)
            ?.use { it.readText() }
    }

    override fun listDirs(relativePath: String): List<String> = emptyList()
}

class WindowsCommandParser(
    private val packSource: CommandPackSource = ClasspathPackSource(),
    modelStorageDir: File? = null,
    private val phoneticMatcher: PhoneticCommandMatcher = PhoneticCommandMatcher()
) {
    private val loadedPacks = mutableMapOf<String, List<CommandDefinition>>()
    val classifier = IntentClassifier(modelStorageDir)

    init {
        val packFiles = mapOf(
            "en" to "windows_packs/en/commands_en.json",
            "hi_hinglish" to "windows_packs/hi_hinglish/commands_hinglish.json",
            "te_tenglish" to "windows_packs/te_tenglish/commands_tenglish.json"
        )
        for ((lang, path) in packFiles) {
            val json = packSource.readText(path)
            if (json != null) {
                loadedPacks[lang] = parsePackArray(json, lang)
            }
        }
        retrainClassifier()
    }

    private fun parsePackArray(jsonStr: String, lang: String): List<CommandDefinition> {
        val arr = JSONArray(jsonStr.trim())
        val list = mutableListOf<CommandDefinition>()
        for (i in 0 until arr.length()) {
            val item = arr.getJSONObject(i)
            val id = item.getString("id")
            val slot = if (item.has("slot") && !item.isNull("slot")) item.getString("slot") else null
            val phrasesArr = item.getJSONArray("phrases")
            val phrases = mutableListOf<String>()
            for (j in 0 until phrasesArr.length()) {
                phrases.add(phrasesArr.getString(j).lowercase().trim())
            }
            list.add(
                CommandDefinition(
                    id = id,
                    action = id,
                    hasArgument = slot != null,
                    phrases = mapOf(lang to phrases)
                )
            )
        }
        return list
    }

    private fun retrainClassifier() {
        val trainingData = mutableMapOf<String, MutableList<String>>()
        loadedPacks.values.flatten().forEach { def ->
            val list = trainingData.getOrPut(def.id) { mutableListOf() }
            def.phrases.values.flatten().forEach { phrase ->
                if (!phrase.contains("{arg}")) {
                    list.add(phrase)
                }
            }
        }
        if (trainingData.isNotEmpty()) {
            classifier.train(trainingData)
        }
    }

    fun resolveAction(text: String, language: String = "en"): ActionRequest {
        val detectedLang = PandaPreprocessor.detectLanguage(text)
        if (OperationGuard.isNonActionableUtterance(text)) {
            return ActionRequest("NON_ACTIONABLE", emptyMap(), 1.0f, detectedLang, ResolutionStatus.NON_ACTIONABLE, text)
        }
        return when (val cmd = parse(text, language)) {
            is WindowsCommand.NonActionable -> ActionRequest("NON_ACTIONABLE", emptyMap(), 1.0f, detectedLang, ResolutionStatus.NON_ACTIONABLE, text)
            is WindowsCommand.Unknown -> ActionRequest("UNKNOWN", emptyMap(), 0.0f, detectedLang, ResolutionStatus.UNKNOWN, text)
            is WindowsCommand.OpenApp -> ActionRequest(cmd.commandId, mapOf("app" to cmd.appName), 1.0f, detectedLang, ResolutionStatus.RESOLVED, text)
            else -> ActionRequest(cmd.commandId, emptyMap(), 1.0f, detectedLang, ResolutionStatus.RESOLVED, text)
        }
    }

    fun parse(text: String, language: String = "en"): WindowsCommand {
        if (OperationGuard.isNonActionableUtterance(text)) {
            return WindowsCommand.NonActionable(text)
        }
        val rawLower = text.lowercase().trim()
        val stripped = PandaPreprocessor.stripFillers(text)
        val clean = stripped.ifBlank { rawLower }
        if (clean.isBlank()) return WindowsCommand.Unknown(text)

        val phoneticClean = IndicTransliterator.normalizePhonetics(clean)
        val rawPhonetic = IndicTransliterator.normalizePhonetics(rawLower)

        val orderedCommands = buildList {
            loadedPacks[language]?.let { addAll(it) }
            loadedPacks.forEach { (lang, cmds) ->
                if (lang != language) addAll(cmds)
            }
        }

        for (cmd in orderedCommands) {
            val phrases = cmd.phrases.values.flatten()
            for (phrase in phrases) {
                val phrasePhonetic = IndicTransliterator.normalizePhonetics(phrase)
                if (cmd.hasArgument) {
                    val parts = phrase.split("{arg}")
                    val regexPattern = "^" + parts.joinToString("(.+)") { Regex.escape(it) } + "$"
                    val match = regexPattern.toRegex().matchEntire(clean)
                    if (match != null && match.groupValues.size > 1) {
                        val captured = match.groupValues[1].trim()
                        val resolved = phoneticMatcher.resolveAppName(captured) ?: captured
                        return mapAction(cmd.action, resolved, text)
                    }
                    val phoneticParts = phrasePhonetic.split("{arg}")
                    val phoneticPattern = "^" + phoneticParts.joinToString("(.+)") { Regex.escape(it) } + "$"
                    val pMatch = phoneticPattern.toRegex().matchEntire(phoneticClean)
                    if (pMatch != null && pMatch.groupValues.size > 1) {
                        val captured = pMatch.groupValues[1].trim()
                        val resolved = phoneticMatcher.resolveAppName(captured) ?: captured
                        return mapAction(cmd.action, resolved, text)
                    }
                } else {
                    val isMatch = if (phrase.length <= 4) {
                        clean == phrase || phoneticClean == phrasePhonetic ||
                            rawLower == phrase || rawPhonetic == phrasePhonetic
                    } else {
                        clean == phrase || clean.contains(phrase) ||
                            phoneticClean == phrasePhonetic || phoneticClean.contains(phrasePhonetic) ||
                            rawLower == phrase || rawLower.contains(phrase) ||
                            rawPhonetic == phrasePhonetic || rawPhonetic.contains(phrasePhonetic)
                    }
                    if (isMatch) {
                        return mapAction(cmd.action, null, text)
                    }
                }
            }
        }

        // Phonetic matching fallback against the active pack (never auto-accepts risky commands)
        val activeCommands = loadedPacks[language] ?: orderedCommands
        val phoneticMatch = phoneticMatcher.match(clean, activeCommands)
        if (phoneticMatch != null) {
            return mapAction(phoneticMatch.commandId, phoneticMatch.argument, text)
        }

        // Offline TF-IDF classifier fallback
        val result = classifier.classify(clean)
        if (result.confidence >= 0.45f &&
            result.commandId != "unknown" &&
            !phoneticMatcher.isRiskyCommand(result.commandId)
        ) {
            return mapAction(result.commandId, result.matchedSlots["app"], text)
        }

        return WindowsCommand.Unknown(text)
    }

    private fun mapAction(actionId: String, arg: String?, rawText: String): WindowsCommand {
        return when (actionId) {
            "win_open_app" -> if (!arg.isNullOrBlank()) WindowsCommand.OpenApp(arg) else WindowsCommand.Unknown(rawText)
            "win_volume_up" -> WindowsCommand.VolumeUp
            "win_volume_down" -> WindowsCommand.VolumeDown
            "win_mute" -> WindowsCommand.Mute
            "win_unmute" -> WindowsCommand.Unmute
            "win_media_play_pause" -> WindowsCommand.MediaPlayPause
            "win_media_next" -> WindowsCommand.MediaNext
            "win_media_prev" -> WindowsCommand.MediaPrevious
            "win_lock_screen" -> WindowsCommand.LockScreen
            "win_open_settings" -> WindowsCommand.OpenSettings
            "win_open_task_manager" -> WindowsCommand.OpenTaskManager
            "win_minimize_all" -> WindowsCommand.MinimizeAll
            "win_screenshot" -> WindowsCommand.TakeScreenshot
            "win_stop_session" -> WindowsCommand.StopSession
            "FLASHLIGHT_ON" -> WindowsCommand.UnsupportedPlatform("FLASHLIGHT_ON")
            else -> WindowsCommand.Unknown(rawText)
        }
    }
}
