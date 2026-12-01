package com.jaswanth.panda.command

data class CommandConfig(
    val version: Int,
    val defaultLanguage: String,
    val commands: List<CommandDefinition>
)

data class CommandDefinition(
    val id: String,
    val action: String,
    val hasArgument: Boolean = false,
    val argumentPrefix: String? = null,
    val phrases: Map<String, List<String>>
)

sealed interface ParsedCommand {
    val commandId: String

    data object FlashlightOn : ParsedCommand {
        override val commandId: String = "flashlight_on"
    }
    data object FlashlightOff : ParsedCommand {
        override val commandId: String = "flashlight_off"
    }
    data object VolumeUp : ParsedCommand {
        override val commandId: String = "volume_up"
    }
    data object VolumeDown : ParsedCommand {
        override val commandId: String = "volume_down"
    }
    data class OpenApp(val appName: String) : ParsedCommand {
        override val commandId: String = "open_app"
    }
    data class SetTimer(val seconds: Int) : ParsedCommand {
        override val commandId: String = "set_timer"
    }
    data class ClearCache(val appName: String) : ParsedCommand {
        override val commandId: String = "clear_cache"
    }
    data class ReplayMacro(val macro: com.jaswanth.panda.teach.UserMacro) : ParsedCommand {
        override val commandId: String = "replay_macro"
    }
    data object StartTeach : ParsedCommand {
        override val commandId: String = "start_teach"
    }
    data object StopTeach : ParsedCommand {
        override val commandId: String = "stop_teach"
    }
    data object GoBack : ParsedCommand {
        override val commandId: String = "go_back"
    }
    data object GoHome : ParsedCommand {
        override val commandId: String = "go_home"
    }
    data object OpenRecents : ParsedCommand {
        override val commandId: String = "open_recents"
    }
    data object OpenNotifications : ParsedCommand {
        override val commandId: String = "open_notifications"
    }
    data object OpenQuickSettings : ParsedCommand {
        override val commandId: String = "open_quick_settings"
    }
    data object ScrollDown : ParsedCommand {
        override val commandId: String = "scroll_down"
    }
    data object ScrollUp : ParsedCommand {
        override val commandId: String = "scroll_up"
    }
    data object ScrollToTop : ParsedCommand {
        override val commandId: String = "scroll_to_top"
    }
    data class OpenSettingsShortcut(val shortcutName: String) : ParsedCommand {
        override val commandId: String = "open_settings_shortcut"
    }
    data class TapLabel(val label: String) : ParsedCommand {
        override val commandId: String = "tap_label"
    }
    data class ToggleSwitch(val label: String, val enable: Boolean) : ParsedCommand {
        override val commandId: String = "toggle_switch"
    }
    data class ScrollToLabel(val label: String) : ParsedCommand {
        override val commandId: String = "scroll_to_label"
    }
    data object Mute : ParsedCommand {
        override val commandId: String = "mute"
    }
    data object Unmute : ParsedCommand {
        override val commandId: String = "unmute"
    }
    data object OpenCamera : ParsedCommand {
        override val commandId: String = "open_camera"
    }
    data object OpenGallery : ParsedCommand {
        override val commandId: String = "open_gallery"
    }
    data object TakeScreenshot : ParsedCommand {
        override val commandId: String = "take_screenshot"
    }
    data class MakeCall(val contact: String) : ParsedCommand {
        override val commandId: String = "make_call"
    }
    data class SendMessage(val contact: String) : ParsedCommand {
        override val commandId: String = "send_message"
    }
    data class SetAlarm(val timeStr: String) : ParsedCommand {
        override val commandId: String = "set_alarm"
    }
    data object StopSession : ParsedCommand {
        override val commandId: String = "stop_session"
    }
    data class AskConfirmation(val command: ParsedCommand, val confidence: Float) : ParsedCommand {
        override val commandId: String = "ask_confirmation"
    }
    data class FailureFeedback(val detectedLanguage: String) : ParsedCommand {
        override val commandId: String = "failure_feedback"
    }
    data class GenericCommand(
        val actionId: String,
        val argument: String? = null,
        val rawInput: String = ""
    ) : ParsedCommand {
        override val commandId: String = actionId
    }
    data class NonActionable(val rawText: String) : ParsedCommand {
        override val commandId: String = "non_actionable"
    }
    data class Ambiguous(val rawText: String, val candidates: List<String> = emptyList()) : ParsedCommand {
        override val commandId: String = "ambiguous"
    }
    data class LowConfidence(val rawText: String, val confidence: Float = 0f) : ParsedCommand {
        override val commandId: String = "low_confidence"
    }
    data class Unknown(val rawText: String) : ParsedCommand {
        override val commandId: String = "unknown"
    }
}
