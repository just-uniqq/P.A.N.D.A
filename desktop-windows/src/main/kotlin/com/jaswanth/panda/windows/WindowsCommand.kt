package com.jaswanth.panda.windows

sealed interface WindowsCommand {
    val commandId: String

    data class OpenApp(val appName: String) : WindowsCommand {
        override val commandId: String = "win_open_app"
    }
    data object VolumeUp : WindowsCommand {
        override val commandId: String = "win_volume_up"
    }
    data object VolumeDown : WindowsCommand {
        override val commandId: String = "win_volume_down"
    }
    data object Mute : WindowsCommand {
        override val commandId: String = "win_mute"
    }
    data object Unmute : WindowsCommand {
        override val commandId: String = "win_unmute"
    }
    data object MediaPlayPause : WindowsCommand {
        override val commandId: String = "win_media_play_pause"
    }
    data object MediaNext : WindowsCommand {
        override val commandId: String = "win_media_next"
    }
    data object MediaPrevious : WindowsCommand {
        override val commandId: String = "win_media_prev"
    }
    data object LockScreen : WindowsCommand {
        override val commandId: String = "win_lock_screen"
    }
    data object OpenSettings : WindowsCommand {
        override val commandId: String = "win_open_settings"
    }
    data object OpenTaskManager : WindowsCommand {
        override val commandId: String = "win_open_task_manager"
    }
    data object MinimizeAll : WindowsCommand {
        override val commandId: String = "win_minimize_all"
    }
    data object TakeScreenshot : WindowsCommand {
        override val commandId: String = "win_screenshot"
    }
    data object StopSession : WindowsCommand {
        override val commandId: String = "win_stop_session"
    }
    data class OpenPlace(override val commandId: String, val label: String) : WindowsCommand
    data class OpenSettingsUri(override val commandId: String, val label: String, val uri: String) : WindowsCommand
    data class SetVolume(val levelText: String) : WindowsCommand {
        override val commandId: String = "win_set_volume"
    }
    data class KeyShortcut(override val commandId: String, val label: String, val sendKeysSequence: String) : WindowsCommand
    data class BrightnessStep(override val commandId: String, val direction: String) : WindowsCommand
    data class InfoQuery(override val commandId: String) : WindowsCommand
    data class UnsupportedPlatform(override val commandId: String) : WindowsCommand
    data class NonActionable(val rawText: String) : WindowsCommand {
        override val commandId: String = "non_actionable"
    }
    data class Unknown(val rawText: String) : WindowsCommand {
        override val commandId: String = "unknown"
    }
}
