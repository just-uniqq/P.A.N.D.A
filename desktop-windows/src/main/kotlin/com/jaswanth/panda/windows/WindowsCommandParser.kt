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

    companion object {
        private val SAFE_INFO_QUERY_PHRASES = setOf(
            "what time is it", "tell me the time", "current time",
            "what is the date", "what date is it", "today's date",
            "kya time hua hai", "aaj kya tareekh hai",
            "time entha aindi", "ee roju date enti"
        )

        private val PLACE_LABELS = mapOf(
            "win_open_downloads" to "Downloads",
            "win_open_documents" to "Documents",
            "win_open_desktop_folder" to "Desktop",
            "win_open_pictures" to "Pictures",
            "win_open_file_explorer" to "File Explorer",
            "win_open_control_panel" to "Control Panel",
            "win_open_device_manager" to "Device Manager",
            "win_open_start_menu" to "Start Menu",
            "win_open_recycle_bin" to "Recycle Bin"
        )

        private val SETTINGS_URIS = mapOf(
            "win_settings_wifi" to ("Wi-Fi Settings" to "ms-settings:network-wifi"),
            "win_settings_bluetooth" to ("Bluetooth Settings" to "ms-settings:bluetooth"),
            "win_settings_display" to ("Display Settings" to "ms-settings:display"),
            "win_settings_sound" to ("Sound Settings" to "ms-settings:sound"),
            "win_settings_battery" to ("Battery Settings" to "ms-settings:batterysaver"),
            "win_settings_night_light" to ("Night Light Settings" to "ms-settings:nightlight"),
            "win_settings_apps" to ("Apps Settings" to "ms-settings:appsfeatures"),
            "win_settings_windows_update" to ("Windows Update" to "ms-settings:windowsupdate"),
            "win_settings_privacy" to ("Privacy Settings" to "ms-settings:privacy")
        )

        private val KEY_SHORTCUTS = mapOf(
            "win_maximize_window" to ("Maximized active window" to "% x"),
            "win_switch_window" to ("Switched window" to "%{TAB}"),
            "win_close_tab" to ("Closed tab" to "^w"),
            "win_new_tab" to ("Opened new tab" to "^t"),
            "win_copy" to ("Copied selection" to "^c"),
            "win_paste" to ("Pasted from clipboard" to "^v"),
            "win_cut" to ("Cut selection" to "^x"),
            "win_select_all" to ("Selected all" to "^a"),
            "win_undo" to ("Undid last action" to "^z"),
            "win_redo" to ("Redid action" to "^y"),
            "win_save" to ("Sent Save shortcut" to "^s"),
            "win_refresh" to ("Refreshed" to "{F5}"),
            "win_scroll_up" to ("Scrolled up" to "{PGUP}"),
            "win_scroll_down" to ("Scrolled down" to "{PGDN}")
        )
    }

    fun parse(text: String, language: String = "en"): WindowsCommand {
        val rawLower = text.lowercase().trim()
        if (!SAFE_INFO_QUERY_PHRASES.contains(rawLower) && OperationGuard.isNonActionableUtterance(text)) {
            return WindowsCommand.NonActionable(text)
        }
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

        // Pass 1: non-argument exact/contains phrases first so "open downloads" doesn't match "open {arg}"
        for (cmd in orderedCommands) {
            if (cmd.hasArgument) continue
            val phrases = cmd.phrases.values.flatten()
            for (phrase in phrases) {
                val phrasePhonetic = IndicTransliterator.normalizePhonetics(phrase)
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

        // Pass 2: slot-based commands ("open {arg}", "set volume to {arg}")
        for (cmd in orderedCommands) {
            if (!cmd.hasArgument) continue
            val phrases = cmd.phrases.values.flatten()
            for (phrase in phrases) {
                val phrasePhonetic = IndicTransliterator.normalizePhonetics(phrase)
                val parts = phrase.split("{arg}")
                val regexPattern = "^" + parts.joinToString("(.+)") { Regex.escape(it) } + "$"
                val match = regexPattern.toRegex().matchEntire(clean)
                if (match != null && match.groupValues.size > 1) {
                    val captured = match.groupValues[1].trim()
                    val resolved = if (cmd.action == "win_open_app") {
                        phoneticMatcher.resolveAppName(captured) ?: captured
                    } else {
                        captured
                    }
                    return mapAction(cmd.action, resolved, text)
                }
                val phoneticParts = phrasePhonetic.split("{arg}")
                val phoneticPattern = "^" + phoneticParts.joinToString("(.+)") { Regex.escape(it) } + "$"
                val pMatch = phoneticPattern.toRegex().matchEntire(phoneticClean)
                if (pMatch != null && pMatch.groupValues.size > 1) {
                    val captured = pMatch.groupValues[1].trim()
                    val resolved = if (cmd.action == "win_open_app") {
                        phoneticMatcher.resolveAppName(captured) ?: captured
                    } else {
                        captured
                    }
                    return mapAction(cmd.action, resolved, text)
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
            "win_media_play_pause", "win_media_play", "win_media_pause" -> WindowsCommand.MediaPlayPause
            "win_media_next" -> WindowsCommand.MediaNext
            "win_media_prev" -> WindowsCommand.MediaPrevious
            "win_lock_screen" -> WindowsCommand.LockScreen
            "win_open_settings" -> WindowsCommand.OpenSettings
            "win_open_task_manager" -> WindowsCommand.OpenTaskManager
            "win_minimize_all", "win_show_desktop" -> WindowsCommand.MinimizeAll
            "win_screenshot" -> WindowsCommand.TakeScreenshot
            "win_stop_session" -> WindowsCommand.StopSession
            "win_set_volume" -> if (!arg.isNullOrBlank()) WindowsCommand.SetVolume(arg) else WindowsCommand.Unknown(rawText)
            "win_brightness_up" -> WindowsCommand.BrightnessStep("win_brightness_up", "up")
            "win_brightness_down" -> WindowsCommand.BrightnessStep("win_brightness_down", "down")
            "win_time", "win_date", "win_battery_status" -> WindowsCommand.InfoQuery(actionId)
            "FLASHLIGHT_ON" -> WindowsCommand.UnsupportedPlatform("FLASHLIGHT_ON")
            else -> {
                PLACE_LABELS[actionId]?.let { return WindowsCommand.OpenPlace(actionId, it) }
                SETTINGS_URIS[actionId]?.let { (label, uri) -> return WindowsCommand.OpenSettingsUri(actionId, label, uri) }
                KEY_SHORTCUTS[actionId]?.let { (label, seq) -> return WindowsCommand.KeyShortcut(actionId, label, seq) }
                WindowsCommand.Unknown(rawText)
            }
        }
    }
}
