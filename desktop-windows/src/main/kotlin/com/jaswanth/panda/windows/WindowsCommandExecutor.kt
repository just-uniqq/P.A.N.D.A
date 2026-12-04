package com.jaswanth.panda.windows

data class WindowsExecutionResult(
    val success: Boolean,
    val message: String
)

interface WindowsActionRunner {
    fun launchApp(appName: String): Boolean
    fun sendVirtualKey(keyCharCode: Int, repeat: Int = 1): Boolean
    fun runCommand(vararg command: String): Boolean
    fun sendKeysSequence(sequence: String): Boolean = true
    fun setVolumePercent(level: Int): Boolean = true
    fun queryBatteryStatus(): String = "Battery status unavailable"
}

class DefaultWindowsActionRunner : WindowsActionRunner {
    private val knownAppAliases = mapOf(
        "chrome" to "chrome",
        "edge" to "msedge",
        "notepad" to "notepad",
        "calculator" to "calc",
        "calc" to "calc",
        "paint" to "mspaint",
        "explorer" to "explorer",
        "file explorer" to "explorer",  
        
        "terminal" to "wt",
        "powershell" to "powershell",
        "cmd" to "cmd",
        "settings" to "ms-settings:",
        "task manager" to "taskmgr"
    )

    private val installedShortcuts: Map<String, java.io.File> by lazy {
        InstalledAppDiscovery.discoverShortcuts()
    }

    override fun launchApp(appName: String): Boolean {
        val clean = appName.lowercase().trim()
        val alias = knownAppAliases[clean]
        if (alias != null) {
            return runCommand("cmd.exe", "/c", "start", "", alias)
        }
        val shortcut = installedShortcuts[clean]
        if (shortcut != null && shortcut.isFile) {
            return runCommand("cmd.exe", "/c", "start", "", shortcut.absolutePath)
        }
        return false
    }

    override fun sendVirtualKey(keyCharCode: Int, repeat: Int): Boolean {
        val script = buildString {
            append("\$ws = New-Object -ComObject WScript.Shell; ")
            repeat(repeat.coerceAtLeast(1)) {
                append("\$ws.SendKeys([char]$keyCharCode); ")
            }
        }
        return runCommand("powershell.exe", "-NoProfile", "-NonInteractive", "-Command", script)
    }

    override fun runCommand(vararg command: String): Boolean {
        return try {
            val process = ProcessBuilder(*command)
                .redirectErrorStream(true)
                .start()
            val exitCode = process.waitFor()
            exitCode == 0
        } catch (_: Exception) {
            false
        }
    }

    override fun sendKeysSequence(sequence: String): Boolean {
        val safeSeq = sequence.replace("'", "")
        val script = "\$ws = New-Object -ComObject WScript.Shell; \$ws.SendKeys('$safeSeq')"
        return runCommand("powershell.exe", "-NoProfile", "-NonInteractive", "-Command", script)
    }

    override fun setVolumePercent(level: Int): Boolean {
        val clamped = level.coerceIn(0, 100)
        val upSteps = clamped / 2
        val script = "\$ws = New-Object -ComObject WScript.Shell; " +
            "1..50 | ForEach-Object { \$ws.SendKeys([char]174) }; " +
            "if ($upSteps -gt 0) { 1..$upSteps | ForEach-Object { \$ws.SendKeys([char]175) } }"
        return runCommand("powershell.exe", "-NoProfile", "-NonInteractive", "-Command", script)
    }

    override fun queryBatteryStatus(): String {
        return try {
            val proc = ProcessBuilder(
                "powershell.exe", "-NoProfile", "-NonInteractive", "-Command",
                "\$b = Get-CimInstance Win32_Battery | Select-Object -First 1; " +
                    "if (\$null -eq \$b) { 'AC_ONLY' } else { \"\$(\$b.EstimatedChargeRemaining)|\$(\$b.BatteryStatus)\" }"
            ).redirectErrorStream(true).start()
            val out = proc.inputStream.bufferedReader().use { it.readText().trim() }
            if (out == "AC_ONLY" || out.isBlank()) {
                "No battery detected (desktop AC power)"
            } else {
                val parts = out.split("|")
                val pct = parts.getOrNull(0)?.toIntOrNull()
                val charging = parts.getOrNull(1) == "2"
                if (pct != null) {
                    "Battery is at $pct% (${if (charging) "charging" else "on battery"})"
                } else {
                    "Battery status unavailable"
                }
            }
        } catch (_: Exception) {
            "Battery status unavailable"
        }
    }
}

class WindowsCommandExecutor(
    private val runner: WindowsActionRunner = DefaultWindowsActionRunner(),
    private val appMatcher: PhoneticCommandMatcher = PhoneticCommandMatcher()
) {
    companion object {
        private const val VK_VOLUME_MUTE = 173
        private const val VK_VOLUME_DOWN = 174
        private const val VK_VOLUME_UP = 175
        private const val VK_MEDIA_NEXT = 176
        private const val VK_MEDIA_PREV = 177
        private const val VK_MEDIA_PLAY_PAUSE = 179

        private val PLACE_COMMANDS: Map<String, Array<String>> = mapOf(
            "win_open_downloads" to arrayOf("explorer.exe", "shell:Downloads"),
            "win_open_documents" to arrayOf("explorer.exe", "shell:Personal"),
            "win_open_desktop_folder" to arrayOf("explorer.exe", "shell:Desktop"),
            "win_open_pictures" to arrayOf("explorer.exe", "shell:My Pictures"),
            "win_open_file_explorer" to arrayOf("explorer.exe"),
            "win_open_control_panel" to arrayOf("cmd.exe", "/c", "start", "", "control"),
            "win_open_device_manager" to arrayOf("cmd.exe", "/c", "start", "", "devmgmt.msc"),
            "win_open_recycle_bin" to arrayOf("explorer.exe", "shell:RecycleBinFolder")
        )
    }

    fun execute(command: WindowsCommand): WindowsExecutionResult {
        return when (command) {
            is WindowsCommand.OpenApp -> {
                val resolved = appMatcher.isExactOrMergedKnownApp(command.appName)
                if (resolved == null) {
                    WindowsExecutionResult(false, "I don't know an app called ${command.appName}")
                } else {
                    val ok = runner.launchApp(resolved)
                    if (ok) WindowsExecutionResult(true, "Opened $resolved")
                    else WindowsExecutionResult(false, "Could not open $resolved")
                }
            }
            WindowsCommand.VolumeUp -> {
                val ok = runner.sendVirtualKey(VK_VOLUME_UP, repeat = 2)
                WindowsExecutionResult(ok, if (ok) "Volume increased" else "Failed to increase volume")
            }
            WindowsCommand.VolumeDown -> {
                val ok = runner.sendVirtualKey(VK_VOLUME_DOWN, repeat = 2)
                WindowsExecutionResult(ok, if (ok) "Volume decreased" else "Failed to decrease volume")
            }
            WindowsCommand.Mute -> {
                val ok = runner.sendVirtualKey(VK_VOLUME_MUTE)
                WindowsExecutionResult(ok, if (ok) "Audio muted/toggled" else "Failed to mute audio")
            }
            WindowsCommand.Unmute -> {
                val ok = runner.sendVirtualKey(VK_VOLUME_MUTE)
                WindowsExecutionResult(ok, if (ok) "Audio unmuted/toggled" else "Failed to unmute audio")
            }
            WindowsCommand.MediaPlayPause -> {
                val ok = runner.sendVirtualKey(VK_MEDIA_PLAY_PAUSE)
                WindowsExecutionResult(ok, if (ok) "Toggled media playback" else "Failed to toggle playback")
            }
            WindowsCommand.MediaNext -> {
                val ok = runner.sendVirtualKey(VK_MEDIA_NEXT)
                WindowsExecutionResult(ok, if (ok) "Skipped to next track" else "Failed to skip track")
            }
            WindowsCommand.MediaPrevious -> {
                val ok = runner.sendVirtualKey(VK_MEDIA_PREV)
                WindowsExecutionResult(ok, if (ok) "Returned to previous track" else "Failed to go back")
            }
            WindowsCommand.LockScreen -> {
                val ok = runner.runCommand("rundll32.exe", "user32.dll,LockWorkStation")
                WindowsExecutionResult(ok, if (ok) "Locked Windows workstation" else "Failed to lock screen")
            }
            WindowsCommand.OpenSettings -> {
                val ok = runner.runCommand("cmd.exe", "/c", "start", "", "ms-settings:")
                WindowsExecutionResult(ok, if (ok) "Opened Windows Settings" else "Failed to open Settings")
            }
            WindowsCommand.OpenTaskManager -> {
                val ok = runner.runCommand("cmd.exe", "/c", "start", "", "taskmgr")
                WindowsExecutionResult(ok, if (ok) "Opened Task Manager" else "Failed to open Task Manager")
            }
            WindowsCommand.MinimizeAll -> {
                val ok = runner.runCommand(
                    "powershell.exe", "-NoProfile", "-NonInteractive", "-Command",
                    "(New-Object -ComObject Shell.Application).MinimizeAll()"
                )
                WindowsExecutionResult(ok, if (ok) "Minimized all windows" else "Failed to minimize windows")
            }
            WindowsCommand.TakeScreenshot -> {
                val ok = runner.runCommand("cmd.exe", "/c", "start", "", "ms-screenclip:")
                WindowsExecutionResult(ok, if (ok) "Opened Snipping Tool" else "Failed to open Snipping Tool")
            }
            WindowsCommand.StopSession -> {
                WindowsExecutionResult(true, "Session stopped")
            }
            is WindowsCommand.OpenPlace -> {
                if (command.commandId == "win_open_start_menu") {
                    val ok = runner.sendKeysSequence("^{ESC}")
                    WindowsExecutionResult(ok, if (ok) "Opened Start Menu" else "Failed to open Start Menu")
                } else {
                    val osCmd = PLACE_COMMANDS[command.commandId]
                    val ok = osCmd != null && runner.runCommand(*osCmd)
                    WindowsExecutionResult(ok, if (ok) "Opened ${command.label}" else "Failed to open ${command.label}")
                }
            }
            is WindowsCommand.OpenSettingsUri -> {
                val ok = runner.runCommand("cmd.exe", "/c", "start", "", command.uri)
                WindowsExecutionResult(ok, if (ok) "Opened ${command.label}" else "Failed to open ${command.label}")
            }
            is WindowsCommand.SetVolume -> {
                val parsed = parseVolumeLevel(command.levelText)
                if (parsed == null) {
                    WindowsExecutionResult(false, "Volume must be a number between 0 and 100")
                } else {
                    val ok = runner.setVolumePercent(parsed)
                    WindowsExecutionResult(ok, if (ok) "Set volume to about $parsed%" else "Failed to set volume")
                }
            }
            is WindowsCommand.KeyShortcut -> {
                val ok = runner.sendKeysSequence(command.sendKeysSequence)
                WindowsExecutionResult(ok, if (ok) command.label else "Failed: ${command.label}")
            }
            is WindowsCommand.BrightnessStep -> {
                val ok = runner.runCommand("cmd.exe", "/c", "start", "", "ms-settings:display")
                WindowsExecutionResult(
                    ok,
                    if (ok) "Opened Display settings (direct brightness control is not supported across all desktop monitors)"
                    else "Failed to open Display settings"
                )
            }
            is WindowsCommand.InfoQuery -> executeInfoQuery(command.commandId)
            is WindowsCommand.UnsupportedPlatform -> {
                WindowsExecutionResult(false, "${command.commandId} is not supported on Windows")
            }
            is WindowsCommand.NonActionable -> {
                WindowsExecutionResult(false, "No action taken for question, negation, or quote")
            }
            is WindowsCommand.Unknown -> {
                WindowsExecutionResult(false, "Unrecognized Windows command: ${command.rawText}")
            }
        }
    }

    private fun parseVolumeLevel(raw: String): Int? {
        val cleaned = raw.lowercase().replace("%", "").replace("percent", "").trim()
        val number = cleaned.toIntOrNull() ?: return null
        return if (number in 0..100) number else null
    }

    private fun executeInfoQuery(commandId: String): WindowsExecutionResult {
        return when (commandId) {
            "win_time" -> {
                val now = java.time.LocalTime.now()
                    .format(java.time.format.DateTimeFormatter.ofPattern("h:mm a"))
                WindowsExecutionResult(true, "It is $now")
            }
            "win_date" -> {
                val today = java.time.LocalDate.now()
                    .format(java.time.format.DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy"))
                WindowsExecutionResult(true, "Today is $today")
            }
            "win_battery_status" -> WindowsExecutionResult(true, runner.queryBatteryStatus())
            else -> WindowsExecutionResult(false, "Unknown info query: $commandId")
        }
    }
}
