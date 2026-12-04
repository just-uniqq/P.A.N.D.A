package com.jaswanth.panda.command

enum class ResolutionStatus {
    RESOLVED,
    NON_ACTIONABLE,
    AMBIGUOUS,
    LOW_CONFIDENCE,
    MISSING_ARGUMENT,
    UNKNOWN
}

data class ActionRequest(
    val operationId: String,
    val arguments: Map<String, String> = emptyMap(),
    val confidence: Float = 1.0f,
    val sourceLanguage: String = "en",
    val status: ResolutionStatus = ResolutionStatus.RESOLVED,
    val rawText: String = ""
) {
    val isExecutable: Boolean
        get() = status == ResolutionStatus.RESOLVED && OperationGuard.isAllowListed(operationId)
}

/**
 * Deterministic safety & utterance guard applied before execution.
 * Rejects questions, negations, quoted text, and unregistered operations.
 */
object OperationGuard {

    val ALLOW_LISTED_OPERATIONS: Set<String> = setOf(
        "FLASHLIGHT_ON",
        "FLASHLIGHT_OFF",
        "VOLUME_UP",
        "VOLUME_DOWN",
        "OPEN_APP",
        "SET_TIMER",
        "CLEAR_CACHE",
        "REPLAY_MACRO",
        "START_TEACH",
        "STOP_TEACH",
        "GO_BACK",
        "GO_HOME",
        "OPEN_RECENTS",
        "OPEN_NOTIFICATIONS",
        "OPEN_QUICK_SETTINGS",
        "SCROLL_DOWN",
        "SCROLL_UP",
        "SCROLL_TO_TOP",
        "OPEN_SETTINGS_SHORTCUT",
        "TAP_LABEL",
        "TOGGLE_SWITCH",
        "SCROLL_TO_LABEL",
        "MUTE",
        "UNMUTE",
        "OPEN_CAMERA",
        "OPEN_GALLERY",
        "TAKE_SCREENSHOT",
        "MAKE_CALL",
        "SEND_MESSAGE",
        "SET_ALARM",
        "STOP_SESSION",
        // Windows desktop operations
        "win_open_app",
        "win_volume_up",
        "win_volume_down",
        "win_mute",
        "win_unmute",
        "win_media_play_pause",
        "win_media_next",
        "win_media_prev",
        "win_lock_screen",
        "win_open_settings",
        "win_open_task_manager",
        "win_minimize_all",
        "win_screenshot",
        "win_stop_session",
        "win_open_downloads",
        "win_open_documents",
        "win_open_desktop_folder",
        "win_open_pictures",
        "win_open_file_explorer",
        "win_open_control_panel",
        "win_open_device_manager",
        "win_open_start_menu",
        "win_open_recycle_bin",
        "win_settings_wifi",
        "win_settings_bluetooth",
        "win_settings_display",
        "win_settings_sound",
        "win_settings_battery",
        "win_settings_night_light",
        "win_settings_apps",
        "win_settings_windows_update",
        "win_settings_privacy",
        "win_set_volume",
        "win_media_play",
        "win_media_pause",
        "win_brightness_up",
        "win_brightness_down",
        "win_show_desktop",
        "win_maximize_window",
        "win_switch_window",
        "win_close_tab",
        "win_new_tab",
        "win_copy",
        "win_paste",
        "win_cut",
        "win_select_all",
        "win_undo",
        "win_redo",
        "win_save",
        "win_refresh",
        "win_scroll_up",
        "win_scroll_down",
        "win_time",
        "win_date",
        "win_battery_status"
    )

    private val negationRegex = Regex(
        "\\b(don't|dont|do not|didn't|did not|never|avoid|mat|nahi|nahin|vaddu|oddu|kadu|kaadu)\\b|" +
            "\\bnot\\s+(turn|switch|open|set|enable|disable|call|send|clear|toggle|start|launch)\\b",
        RegexOption.IGNORE_CASE
    )

    private val questionPrefixRegex = Regex(
        "^(is|are|was|were|do|does|did|have|has|what|why|when|where|how|whether|kya|enti)\\b|" +
            "^(can|could)\\s+you\\s+(tell|check|verify)\\b",
        RegexOption.IGNORE_CASE
    )

    private val quotedRegex = Regex("[\"“”'].+[\"“”']|^(he|she|they)\\s+said\\b|\\bquote\\b", RegexOption.IGNORE_CASE)

    fun isAllowListed(operationId: String): Boolean = ALLOW_LISTED_OPERATIONS.contains(operationId)

    fun isNonActionableUtterance(rawText: String): Boolean {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return true
        if (trimmed.endsWith("?")) return true
        if (questionPrefixRegex.containsMatchIn(trimmed)) return true
        if (negationRegex.containsMatchIn(trimmed)) return true
        if (quotedRegex.containsMatchIn(trimmed)) return true
        return false
    }
}
