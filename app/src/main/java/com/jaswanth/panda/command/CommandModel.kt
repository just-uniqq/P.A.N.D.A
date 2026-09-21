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
    data object FlashlightOn : ParsedCommand
    data object FlashlightOff : ParsedCommand
    data object VolumeUp : ParsedCommand
    data object VolumeDown : ParsedCommand
    data class OpenApp(val appName: String) : ParsedCommand
    data class SetTimer(val seconds: Int) : ParsedCommand
    data class ClearCache(val appName: String) : ParsedCommand
    data class ReplayMacro(val macro: com.jaswanth.panda.teach.UserMacro) : ParsedCommand
    data object StartTeach : ParsedCommand
    data object StopTeach : ParsedCommand
    data class Unknown(val rawText: String) : ParsedCommand
}
