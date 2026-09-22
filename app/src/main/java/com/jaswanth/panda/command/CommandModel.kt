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
    data class Unknown(val rawText: String) : ParsedCommand {
        override val commandId: String = "unknown"
    }
}
