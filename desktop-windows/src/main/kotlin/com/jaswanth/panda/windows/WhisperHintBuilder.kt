package com.jaswanth.panda.windows

import com.jaswanth.panda.command.CommandPackSource
import org.json.JSONArray

/**
 * Builds a concise (<220 char) Whisper --prompt hint from the active Windows command pack JSON.
 * Prioritizes core desktop commands and skips duplicates.
 */
class WhisperHintBuilder(
    private val packSource: CommandPackSource = ClasspathPackSource(),
    private val maxChars: Int = DEFAULT_MAX_CHARS,
    private val knownApps: List<String> = (MOST_USED_APPS + PhoneticCommandMatcher.DEFAULT_KNOWN_APPS + InstalledAppDiscovery.discoverNames()).distinct()
) {
    companion object {
        const val DEFAULT_MAX_CHARS = 220
        const val DEFAULT_HINT = "open app, notepad, chrome, volume up, volume down, mute, lock screen, screenshot, stop"

        private val MOST_USED_APPS = listOf(
            "notepad",
            "chrome",
            "calculator",
            "edge",
            "file explorer",
            "settings",
            "task manager",
            "terminal"
        )

        private val PACK_FILES = mapOf(
            "en" to "windows_packs/en/commands_en.json",
            "hi_hinglish" to "windows_packs/hi_hinglish/commands_hinglish.json",
            "te_tenglish" to "windows_packs/te_tenglish/commands_tenglish.json"
        )

        private val GUARANTEED_PHRASES = listOf(
            "open notepad",
            "open chrome",
            "open calculator",
            "volume up",
            "volume down",
            "mute",
            "lock screen",
            "screenshot"
        )

        private val PRIORITY_ORDER = listOf(
            "win_open_app",
            "win_volume_up",
            "win_volume_down",
            "win_set_volume",
            "win_mute",
            "win_unmute",
            "win_lock_screen",
            "win_screenshot"
        )
    }

    fun buildHint(packName: String = "en"): String {
        val path = PACK_FILES[packName] ?: return DEFAULT_HINT.take(maxChars)
        val json = packSource.readText(path) ?: return DEFAULT_HINT.take(maxChars)

        val phrasesById = linkedMapOf<String, List<String>>()
        try {
            val arr = JSONArray(json.trim())
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val id = obj.optString("id")
                val phrasesArr = obj.optJSONArray("phrases") ?: continue
                val list = mutableListOf<String>()
                for (j in 0 until phrasesArr.length()) {
                    val cleaned = phrasesArr.optString(j)
                        .replace("{arg}", "app")
                        .replace(Regex("\\s+"), " ")
                        .trim()
                    if (cleaned.isNotEmpty()) {
                        list.add(cleaned)
                    }
                }
                if (id.isNotBlank() && list.isNotEmpty()) {
                    phrasesById[id] = list
                }
            }
        } catch (_: Exception) {
            return DEFAULT_HINT.take(maxChars)
        }

        if (phrasesById.isEmpty()) return DEFAULT_HINT.take(maxChars)

        val seen = HashSet<String>()
        val result = StringBuilder()

        fun appendPhrase(phrase: String): Boolean {
            val key = phrase.lowercase()
            if (!seen.add(key)) return true
            val separator = if (result.isEmpty()) "" else ", "
            if (result.length + separator.length + phrase.length > maxChars) {
                return false
            }
            result.append(separator).append(phrase)
            return true
        }

        // 1. Active pack's open-app phrase first (keeps pack language anchor like "open app" / "app kholo" / "app open chey")
        phrasesById["win_open_app"]?.firstOrNull()?.let { openPhrase ->
            if (!appendPhrase(openPhrase)) return result.toString().ifBlank { DEFAULT_HINT.take(maxChars) }
        }

        // 2. Guaranteed core phrases in explicit, stable order
        for (phrase in GUARANTEED_PHRASES) {
            if (!appendPhrase(phrase)) return result.toString().ifBlank { DEFAULT_HINT.take(maxChars) }
        }

        // 3. Remaining priority commands + other pack phrases (shortest and most common first, deterministic)
        val remaining = LinkedHashSet<String>()
        for (id in PRIORITY_ORDER) {
            phrasesById[id]?.forEach { remaining.add(it) }
        }
        val otherPhrases = phrasesById
            .filterKeys { it !in PRIORITY_ORDER }
            .values
            .flatten()
            .sortedWith(compareBy<String> { it.length }.thenBy { it.lowercase() })
        remaining.addAll(otherPhrases)
        for (app in knownApps) {
            remaining.add(app)
        }

        for (phrase in remaining) {
            if (!appendPhrase(phrase)) return result.toString().ifBlank { DEFAULT_HINT.take(maxChars) }
        }

        return result.toString().ifBlank { DEFAULT_HINT.take(maxChars) }
    }
}
