package com.jaswanth.panda.windows

data class WindowsExecutionResult(
    val success: Boolean,
    val message: String
)

interface WindowsActionRunner {
    fun launchApp(appName: String): Boolean
    fun sendVirtualKey(keyCharCode: Int, repeat: Int = 1): Boolean
    fun runCommand(vararg command: String): Boolean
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
}
