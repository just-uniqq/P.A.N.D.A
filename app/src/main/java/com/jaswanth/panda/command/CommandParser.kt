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
        this.classifier = com.jaswanth.panda.classifier.IntentClassifier(context.filesDir)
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
        set(value) {
            field = value
            retrainClassifier()
        }
    var enableClassifierFallback: Boolean = true

    fun resolveAction(text: String, language: String = "en"): ActionRequest {
        val detectedLang = com.jaswanth.panda.classifier.PandaPreprocessor.detectLanguage(text)
        if (OperationGuard.isNonActionableUtterance(text)) {
            return ActionRequest(
                operationId = "NON_ACTIONABLE",
                confidence = 1.0f,
                sourceLanguage = detectedLang,
                status = ResolutionStatus.NON_ACTIONABLE,
                rawText = text
            )
        }
        val cleanLower = text.lowercase().trim()
        when (cleanLower) {
            "open", "launch", "start" -> return ActionRequest("OPEN_APP", emptyMap(), 1.0f, detectedLang, ResolutionStatus.MISSING_ARGUMENT, text)
            "set timer", "timer" -> return ActionRequest("SET_TIMER", emptyMap(), 1.0f, detectedLang, ResolutionStatus.MISSING_ARGUMENT, text)
            "clear cache" -> return ActionRequest("CLEAR_CACHE", emptyMap(), 1.0f, detectedLang, ResolutionStatus.MISSING_ARGUMENT, text)
        }
        val parsed = parse(text, language)
        return when (parsed) {
            is ParsedCommand.NonActionable -> ActionRequest("NON_ACTIONABLE", emptyMap(), 1.0f, detectedLang, ResolutionStatus.NON_ACTIONABLE, text)
            is ParsedCommand.Ambiguous -> ActionRequest("AMBIGUOUS", emptyMap(), 0.0f, detectedLang, ResolutionStatus.AMBIGUOUS, text)
            is ParsedCommand.LowConfidence -> ActionRequest("LOW_CONFIDENCE", emptyMap(), parsed.confidence, detectedLang, ResolutionStatus.LOW_CONFIDENCE, text)
            is ParsedCommand.Unknown -> ActionRequest("UNKNOWN", emptyMap(), 0.0f, detectedLang, ResolutionStatus.UNKNOWN, text)
            is ParsedCommand.FlashlightOn -> ActionRequest("FLASHLIGHT_ON", emptyMap(), 1.0f, detectedLang, ResolutionStatus.RESOLVED, text)
            is ParsedCommand.FlashlightOff -> ActionRequest("FLASHLIGHT_OFF", emptyMap(), 1.0f, detectedLang, ResolutionStatus.RESOLVED, text)
            is ParsedCommand.OpenApp -> ActionRequest("OPEN_APP", mapOf("app" to parsed.appName), 1.0f, detectedLang, ResolutionStatus.RESOLVED, text)
            is ParsedCommand.ClearCache -> ActionRequest("CLEAR_CACHE", mapOf("app" to parsed.appName), 1.0f, detectedLang, ResolutionStatus.RESOLVED, text)
            is ParsedCommand.SetTimer -> ActionRequest("SET_TIMER", mapOf("seconds" to parsed.seconds.toString()), 1.0f, detectedLang, ResolutionStatus.RESOLVED, text)
            else -> {
                val opId = parsed.commandId.uppercase()
                val status = if (OperationGuard.isAllowListed(opId)) ResolutionStatus.RESOLVED else ResolutionStatus.UNKNOWN
                ActionRequest(opId, emptyMap(), 1.0f, detectedLang, status, text)
            }
        }
    }

    fun parse(text: String, language: String = "en"): ParsedCommand {
        // Step 0: Reject questions, negations, and quoted utterances before any action matching
        if (OperationGuard.isNonActionableUtterance(text)) {
            return ParsedCommand.Unknown(text)
        }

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

        // Step 1.6: Check Cross-Script Phonetic Normalization (Telugu / Devanagari)
        val phoneticClean = com.jaswanth.panda.matcher.IndicTransliterator.normalizePhonetics(clean)

        // Step 2: Check language pack commands first
        val packCommands = loadedPackCommands[language] ?: commandConfig.commands
        for (cmd in packCommands) {
            val phrases = mutableListOf<String>()
            cmd.phrases[language]?.let { phrases.addAll(it) }
            cmd.phrases.values.forEach { list ->
                for (p in list) {
                    if (!phrases.contains(p)) phrases.add(p)
                }
            }
            for (phrase in phrases) {
                val phrasePhonetic = com.jaswanth.panda.matcher.IndicTransliterator.normalizePhonetics(phrase)
                if (cmd.hasArgument) {
                    val parts = phrase.split("{arg}")
                    val regexPattern = "^" + parts.joinToString("(.+)") { Regex.escape(it) } + "$"
                    val match = regexPattern.toRegex().matchEntire(clean)
                    if (match != null && match.groupValues.size > 1) {
                        val arg = match.groupValues[1].trim()
                        return mapAction(cmd.action, arg, clean)
                    }
                    // Try with phonetic version
                    val phoneticParts = phrasePhonetic.split("{arg}")
                    val phoneticPattern = "^" + phoneticParts.joinToString("(.+)") { Regex.escape(it) } + "$"
                    val pMatch = phoneticPattern.toRegex().matchEntire(phoneticClean)
                    if (pMatch != null && pMatch.groupValues.size > 1) {
                        val arg = pMatch.groupValues[1].trim()
                        return mapAction(cmd.action, arg, clean)
                    }
                } else {
                    val isMatch = if (phrase.length <= 4) {
                        clean == phrase || phoneticClean == phrasePhonetic
                    } else {
                        clean == phrase || clean.contains(phrase) || phoneticClean == phrasePhonetic || phoneticClean.contains(phrasePhonetic)
                    }
                    if (isMatch) {
                        return mapAction(cmd.action, null, clean)
                    }
                }
            }
        }

        // Also check default commands config
        for (cmd in commandConfig.commands) {
            val phrases = mutableListOf<String>()
            cmd.phrases[language]?.let { phrases.addAll(it) }
            cmd.phrases.values.forEach { list ->
                for (p in list) {
                    if (!phrases.contains(p)) phrases.add(p)
                }
            }
            for (phrase in phrases) {
                val phrasePhonetic = com.jaswanth.panda.matcher.IndicTransliterator.normalizePhonetics(phrase)
                if (cmd.hasArgument) {
                    val parts = phrase.split("{arg}")
                    val regexPattern = "^" + parts.joinToString("(.+)") { Regex.escape(it) } + "$"
                    val match = regexPattern.toRegex().matchEntire(clean)
                    if (match != null && match.groupValues.size > 1) {
                        val arg = match.groupValues[1].trim()
                        return mapAction(cmd.action, arg, clean)
                    }
                    val phoneticParts = phrasePhonetic.split("{arg}")
                    val phoneticPattern = "^" + phoneticParts.joinToString("(.+)") { Regex.escape(it) } + "$"
                    val pMatch = phoneticPattern.toRegex().matchEntire(phoneticClean)
                    if (pMatch != null && pMatch.groupValues.size > 1) {
                        val arg = pMatch.groupValues[1].trim()
                        return mapAction(cmd.action, arg, clean)
                    }
                } else {
                    val isMatch = if (phrase.length <= 4) {
                        clean == phrase || phoneticClean == phrasePhonetic
                    } else {
                        clean == phrase || clean.contains(phrase) || phoneticClean == phrasePhonetic || phoneticClean.contains(phrasePhonetic)
                    }
                    if (isMatch) {
                        return mapAction(cmd.action, null, clean)
                    }
                }
            }
        }

        // Step 3: Robust fallbacks (English, Tenglish & Hindi)
        // Flashlight ON
        if (clean.contains("flashlight on") || clean.contains("torch on") || clean.contains("light on") || clean.contains("torch jalao") || phoneticClean.contains("veliginchu") || phoneticClean.contains("chalu chey")) {
            return ParsedCommand.FlashlightOn
        }
        // Flashlight OFF
        if (clean.contains("flashlight off") || clean.contains("torch off") || clean.contains("light off") || clean.contains("torch band") || clean.contains("light aapey") || clean.contains("torch aapey") || clean.contains("aarpu") || phoneticClean.contains("arpu") || phoneticClean.contains("band karo")) {
            return ParsedCommand.FlashlightOff
        }
        // Volume UP
        if (clean.contains("volume up") || clean.contains("increase volume") || clean.contains("volume penchu") || clean.contains("sound penchu") || clean.contains("volume badhao") || clean.contains("aawaz badhao") || clean.contains("penchu") || phoneticClean.contains("penchu") || clean.contains("valume up") || clean.contains("bolume up") || clean.contains("volum up") || clean.contains("volum ap")) {
            return ParsedCommand.VolumeUp
        }
        // Volume DOWN
        if (clean.contains("volume down") || clean.contains("decrease volume") || clean.contains("volume tagginchu") || clean.contains("sound tagginchu") || clean.contains("volume kam") || clean.contains("aawaz kam") || clean.contains("tagginchu") || phoneticClean.contains("taginchu") || clean.contains("thagginchu") || clean.contains("valume down") || clean.contains("bolume down") || clean.contains("valum down") || clean.contains("volum down")) {
            return ParsedCommand.VolumeDown
        }

        // Navigation Global Actions
        if (clean == "back" || clean == "go back" || clean == "venakki" || clean == "peechhe" || clean == "peeche") {
            return ParsedCommand.GoBack
        }
        if (clean == "home" || clean == "go home") {
            return ParsedCommand.GoHome
        }
        if (clean == "recents" || clean == "open recents" || clean == "recent apps") {
            return ParsedCommand.OpenRecents
        }
        if (clean == "notifications" || clean == "open notifications" || clean == "show notifications") {
            return ParsedCommand.OpenNotifications
        }
        if (clean == "quick settings" || clean == "open quick settings") {
            return ParsedCommand.OpenQuickSettings
        }
        if (clean.contains("scroll down") || clean.contains("kinda scroll") || clean.contains("neeche scroll")) {
            return ParsedCommand.ScrollDown
        }
        if (clean.contains("scroll up") || clean.contains("paina scroll") || clean.contains("upar scroll")) {
            return ParsedCommand.ScrollUp
        }
        if (clean.contains("scroll to top") || clean.contains("go to top")) {
            return ParsedCommand.ScrollToTop
        }

        // Settings Shortcuts
        if (clean == "settings" || clean == "open settings" || clean == "settings open chey" || clean == "settings kholo") {
            return ParsedCommand.OpenSettingsShortcut("settings")
        }
        if (clean.contains("about phone") || clean.contains("device info")) {
            return ParsedCommand.OpenSettingsShortcut("about phone")
        }
        if (clean.contains("wifi") || clean.contains("wi-fi")) {
            return ParsedCommand.OpenSettingsShortcut("wifi")
        }
        if (clean.contains("bluetooth")) {
            return ParsedCommand.OpenSettingsShortcut("bluetooth")
        }

        // Actionable screen reader commands
        if (clean.startsWith("scroll to ")) {
            val label = clean.removePrefix("scroll to ").trim()
            if (label.isNotBlank()) return ParsedCommand.ScrollToLabel(label)
        }
        if (clean.startsWith("turn on ") || clean.startsWith("enable ")) {
            val label = clean.removePrefix("turn on ").removePrefix("enable ").trim()
            if (label.isNotBlank() && label != "flashlight" && label != "torch") return ParsedCommand.ToggleSwitch(label, true)
        }
        if (clean.startsWith("turn off ") || clean.startsWith("disable ")) {
            val label = clean.removePrefix("turn off ").removePrefix("disable ").trim()
            if (label.isNotBlank() && label != "flashlight" && label != "torch") return ParsedCommand.ToggleSwitch(label, false)
        }
        if (clean.startsWith("tap ") || clean.startsWith("click ") || clean.startsWith("select ") || clean.startsWith("go to ")) {
            val label = clean.removePrefix("tap ").removePrefix("click ").removePrefix("select ").removePrefix("go to ").trim()
            if (label.isNotBlank()) return ParsedCommand.TapLabel(label)
        }

        // Multilingual Open App (English, Telugu, Tenglish, Hindi)
        val openSuffixes = listOf(
            " open chey", " open cheyyi", " open cheyi", " start chey",
            " teruvu", " teeyi", " teyi", " kholo", " kolo", " open karo", " chalao", " open"
        )
        for (suffix in openSuffixes) {
            if (clean.endsWith(suffix)) {
                val app = clean.removeSuffix(suffix).trim()
                if (app.isNotBlank()) return ParsedCommand.OpenApp(app)
            }
            if (phoneticClean.endsWith(suffix)) {
                val app = phoneticClean.removeSuffix(suffix).trim()
                if (app.isNotBlank()) return ParsedCommand.OpenApp(app)
            }
        }

        val openPrefixes = listOf("open ", "launch ", "teruvu ", "teeyi ")
        for (prefix in openPrefixes) {
            if (clean.startsWith(prefix)) {
                val app = clean.removePrefix(prefix).trim()
                if (app.isNotBlank()) return ParsedCommand.OpenApp(app)
            }
            if (phoneticClean.startsWith(prefix)) {
                val app = phoneticClean.removePrefix(prefix).trim()
                if (app.isNotBlank()) return ParsedCommand.OpenApp(app)
            }
        }

        // Timers & Alarms
        if (clean.contains("timer") || clean.contains("alarm") || clean.contains("timr") || clean.contains("time er") || clean.contains("time or")) {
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
                    "GO_BACK" -> return ParsedCommand.GoBack
                    "GO_HOME" -> return ParsedCommand.GoHome
                    "OPEN_RECENTS" -> return ParsedCommand.OpenRecents
                    "OPEN_NOTIFICATIONS" -> return ParsedCommand.OpenNotifications
                    "OPEN_QUICK_SETTINGS" -> return ParsedCommand.OpenQuickSettings
                    "SCROLL_DOWN" -> return ParsedCommand.ScrollDown
                    "SCROLL_UP" -> return ParsedCommand.ScrollUp
                    "SCROLL_TO_TOP" -> return ParsedCommand.ScrollToTop
                    "MUTE" -> return ParsedCommand.Mute
                    "UNMUTE" -> return ParsedCommand.Unmute
                    "OPEN_CAMERA" -> return ParsedCommand.OpenCamera
                    "OPEN_GALLERY" -> return ParsedCommand.OpenGallery
                    "TAKE_SCREENSHOT" -> return ParsedCommand.TakeScreenshot
                    "STOP_SESSION" -> return ParsedCommand.StopSession
                    "MAKE_CALL" -> {
                        val contact = classification.matchedSlots["contact"] ?: "contact"
                        return ParsedCommand.MakeCall(contact)
                    }
                    "SEND_MESSAGE" -> {
                        val contact = classification.matchedSlots["contact"] ?: "contact"
                        return ParsedCommand.SendMessage(contact)
                    }
                    "SET_ALARM" -> {
                        val timeStr = classification.matchedSlots["time"] ?: "7:00 AM"
                        return ParsedCommand.SetAlarm(timeStr)
                    }
                    "SET_TIMER" -> {
                        val s = parseTimerSeconds(clean)
                        return ParsedCommand.SetTimer(if (s > 0) s else 300)
                    }
                    "OPEN_APP" -> {
                        val app = classification.matchedSlots["app"] ?: run {
                            val words = clean.split("\\s+".toRegex()).filter { it !in listOf("open", "launch", "chey", "cheyyi", "kholo", "karo", "start", "app") }
                            words.joinToString(" ").trim()
                        }
                        if (app.isNotBlank()) return ParsedCommand.OpenApp(app)
                    }
                    "CLEAR_CACHE" -> {
                        val app = classification.matchedSlots["app"] ?: run {
                            val words = clean.split("\\s+".toRegex()).filter { it !in listOf("clear", "cache", "clean", "saaf", "chey", "karo", "of") }
                            words.joinToString(" ").trim()
                        }
                        if (app.isNotBlank()) return ParsedCommand.ClearCache(app)
                    }
                    else -> return mapAction(classification.commandId, classification.matchedSlots.values.firstOrNull(), clean)
                }
            }
        }

        return ParsedCommand.Unknown(text)
    }

    fun retrainClassifier() {
        val trainingData = mutableMapOf<String, MutableList<String>>()

        // 1. From loaded language packs (take top 2 representative phrases per language per command)
        for ((_, commands) in loadedPackCommands) {
            for (cmd in commands) {
                val list = trainingData.getOrPut(cmd.action) { mutableListOf() }
                for ((_, phrases) in cmd.phrases) {
                    for (p in phrases.take(2)) {
                        val cleaned = p.replace("{arg}", "app").trim()
                        if (!list.contains(cleaned)) {
                            list.add(cleaned)
                        }
                    }
                }
            }
        }

        // 2. From default config commands
        for (cmd in commandConfig.commands) {
            val list = trainingData.getOrPut(cmd.action) { mutableListOf() }
            for ((_, phrases) in cmd.phrases) {
                for (p in phrases.take(2)) {
                    val cleaned = p.replace("{arg}", "app").trim()
                    if (!list.contains(cleaned)) {
                        list.add(cleaned)
                    }
                }
            }
        }

        // 3. Common variants and acoustic mishearings
        trainingData.getOrPut("FLASHLIGHT_ON") { mutableListOf() }.addAll(
            listOf("torch on", "light on", "flash light on", "flush light on", "torchon", "turch on", "torch on chey", "torch jalao", "turn on flashlight", "turn the light on", "switch on the torch")
        )
        trainingData.getOrPut("FLASHLIGHT_OFF") { mutableListOf() }.addAll(
            listOf("torch off", "light off", "flash light off", "torchoff", "turch off", "torch off chey", "torch aape", "torch aapey", "torch band karo", "turn off torch")
        )
        trainingData.getOrPut("VOLUME_UP") { mutableListOf() }.addAll(
            listOf("volume up", "increase volume", "volume penchu", "sound penchu", "volume badhao", "valume up", "bolume up", "volum up", "volum ap")
        )
        trainingData.getOrPut("VOLUME_DOWN") { mutableListOf() }.addAll(
            listOf("volume down", "decrease volume", "volume tagginchu", "volume kam karo", "volum down", "bolume down", "valum down", "valume down")
        )
        trainingData.getOrPut("CLEAR_CACHE") { mutableListOf() }.addAll(
            listOf("clear cash app", "clean kash app", "cler cach app", "clear kache app")
        )
        trainingData.getOrPut("SET_TIMER") { mutableListOf() }.addAll(
            listOf("timr 10 second", "time er 5 minutes", "set time or five minutes")
        )
        trainingData.getOrPut("GO_BACK") { mutableListOf() }.addAll(
            listOf("back", "go back", "venakki", "peeche")
        )
        trainingData.getOrPut("GO_HOME") { mutableListOf() }.addAll(
            listOf("home", "go home", "home screen")
        )
        trainingData.getOrPut("SCROLL_DOWN") { mutableListOf() }.addAll(
            listOf("scroll down", "down", "neeche scroll", "kindhiki")
        )
        trainingData.getOrPut("SCROLL_UP") { mutableListOf() }.addAll(
            listOf("scroll up", "up", "upar scroll", "paiki")
        )
        trainingData.getOrPut("MUTE") { mutableListOf() }.addAll(
            listOf("mute", "silent mode", "phone silent karo", "mute cheyyi", "sound off", "silent the phone")
        )
        trainingData.getOrPut("UNMUTE") { mutableListOf() }.addAll(
            listOf("unmute", "sound on", "awaaz chalu karo", "unmute cheyyi", "unsilence")
        )
        trainingData.getOrPut("OPEN_CAMERA") { mutableListOf() }.addAll(
            listOf("camera", "open camera", "camera kholo", "camera open chey", "photo teeyyi", "take picture")
        )
        trainingData.getOrPut("OPEN_GALLERY") { mutableListOf() }.addAll(
            listOf("gallery", "open gallery", "gallery kholo", "gallery open chey", "photos dikhao", "my photos")
        )
        trainingData.getOrPut("TAKE_SCREENSHOT") { mutableListOf() }.addAll(
            listOf("screenshot", "take screenshot", "screenshot lo", "screenshot teyyi", "screen capture")
        )
        trainingData.getOrPut("MAKE_CALL") { mutableListOf() }.addAll(
            listOf("call mom", "call dad", "dial john", "phone rahul", "rahul ko call karo", "amma ki call cheyyi")
        )
        trainingData.getOrPut("SEND_MESSAGE") { mutableListOf() }.addAll(
            listOf("message mom", "text rahul", "send message to rahul", "rahul ko message karo", "amma ki message cheyyi")
        )
        trainingData.getOrPut("SET_ALARM") { mutableListOf() }.addAll(
            listOf("set alarm 7 am", "set alarm for 6 am", "alarm 7 baje", "alarm lagao", "alarm set chey")
        )
        trainingData.getOrPut("STOP_SESSION") { mutableListOf() }.addAll(
            listOf("stop", "exit", "done", "bas", "aapu", "chalu", "finish", "end session")
        )


        // 4. From user taught macros
        val taughtData = mutableMapOf<String, MutableList<String>>()
        for (macro in userMacros) {
            taughtData.getOrPut("MACRO:${macro.id}") { mutableListOf() }.add(macro.triggerPhrase)
        }

        classifier.trainWithTaught(trainingData, taughtData)
    }

    private fun mapAction(action: String, arg: String?, raw: String): ParsedCommand {
        return when (action) {
            "FLASHLIGHT_ON" -> ParsedCommand.FlashlightOn
            "FLASHLIGHT_OFF" -> ParsedCommand.FlashlightOff
            "VOLUME_UP" -> ParsedCommand.VolumeUp
            "VOLUME_DOWN" -> ParsedCommand.VolumeDown
            "GO_BACK" -> ParsedCommand.GoBack
            "GO_HOME" -> ParsedCommand.GoHome
            "OPEN_RECENTS" -> ParsedCommand.OpenRecents
            "OPEN_NOTIFICATIONS" -> ParsedCommand.OpenNotifications
            "OPEN_QUICK_SETTINGS" -> ParsedCommand.OpenQuickSettings
            "SCROLL_DOWN" -> ParsedCommand.ScrollDown
            "SCROLL_UP" -> ParsedCommand.ScrollUp
            "SCROLL_TO_TOP" -> ParsedCommand.ScrollToTop
            "OPEN_APP" -> if (!arg.isNullOrBlank()) ParsedCommand.OpenApp(arg) else ParsedCommand.Unknown(raw)
            "CLEAR_CACHE" -> {
                val cleanArg = arg?.removePrefix("of ")?.removeSuffix(" ka")?.trim()
                if (!cleanArg.isNullOrBlank()) ParsedCommand.ClearCache(cleanArg) else ParsedCommand.Unknown(raw)
            }
            "SET_TIMER" -> {
                val seconds = arg?.let { parseTimerSeconds(it) } ?: parseTimerSeconds(raw)
                if (seconds > 0) ParsedCommand.SetTimer(seconds) else ParsedCommand.Unknown(raw)
            }
            "MAKE_CALL" -> if (!arg.isNullOrBlank()) ParsedCommand.MakeCall(arg) else ParsedCommand.GenericCommand(action, arg, raw)
            "SEND_MESSAGE" -> if (!arg.isNullOrBlank()) ParsedCommand.SendMessage(arg) else ParsedCommand.GenericCommand(action, arg, raw)
            "SET_ALARM" -> if (!arg.isNullOrBlank()) ParsedCommand.SetAlarm(arg) else ParsedCommand.GenericCommand(action, arg, raw)
            "STOP_SESSION" -> ParsedCommand.StopSession
            "MUTE" -> ParsedCommand.Mute
            "UNMUTE" -> ParsedCommand.Unmute
            "OPEN_CAMERA" -> ParsedCommand.OpenCamera
            "OPEN_GALLERY" -> ParsedCommand.OpenGallery
            "TAKE_SCREENSHOT", "SCREENSHOT" -> ParsedCommand.TakeScreenshot
            else -> ParsedCommand.GenericCommand(action, arg, raw)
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

    /**
     * Splits code-mixed sequential sentences (e.g. "panda, youtube open chesi volume penchu")
     * into up to 3 individual commands and parses them in order.
     */
    fun parseMultiple(text: String, language: String = "en"): List<ParsedCommand> {
        var clean = text.lowercase().trim()
        if (clean.startsWith("panda")) {
            clean = clean.removePrefix("panda").trim().removePrefix(",").trim()
        } else if (clean.startsWith("hey panda")) {
            clean = clean.removePrefix("hey panda").trim().removePrefix(",").trim()
        }

        if (clean.isBlank()) return emptyList()

        val splitRegex = Regex("\\s+(?:chesi|tarvata|mariyu|inka|aur|phir|and|then)\\s+|,\\s*")
        val parts = clean.split(splitRegex)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .take(3)

        if (parts.isEmpty()) return emptyList()

        return parts.map { parse(it, language) }
    }
}
