package com.jaswanth.panda.windows

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WindowsStage2ATest {

    private val parser = WindowsCommandParser()

    private class RecordingRunner : WindowsActionRunner {
        val launched = mutableListOf<String>()
        val keys = mutableListOf<Pair<Int, Int>>()
        val commands = mutableListOf<List<String>>()
        val sequences = mutableListOf<String>()
        val volumes = mutableListOf<Int>()

        override fun launchApp(appName: String): Boolean {
            launched.add(appName)
            return true
        }
        override fun sendVirtualKey(keyCharCode: Int, repeat: Int): Boolean {
            keys.add(keyCharCode to repeat)
            return true
        }
        override fun runCommand(vararg command: String): Boolean {
            commands.add(command.toList())
            return true
        }
        override fun sendKeysSequence(sequence: String): Boolean {
            sequences.add(sequence)
            return true
        }
        override fun setVolumePercent(level: Int): Boolean {
            volumes.add(level)
            return true
        }
        override fun queryBatteryStatus(): String = "Battery is at 85% (charging)"
    }

    @Test
    fun `all Tier 1 safe Windows commands parse from their main phrases`() {
        val expectedIds = mapOf(
            "open downloads" to "win_open_downloads",
            "open documents" to "win_open_documents",
            "open desktop folder" to "win_open_desktop_folder",
            "open pictures" to "win_open_pictures",
            "open file explorer" to "win_open_file_explorer",
            "open control panel" to "win_open_control_panel",
            "open device manager" to "win_open_device_manager",
            "open start menu" to "win_open_start_menu",
            "open recycle bin" to "win_open_recycle_bin",
            "wifi settings" to "win_settings_wifi",
            "bluetooth settings" to "win_settings_bluetooth",
            "display settings" to "win_settings_display",
            "sound settings" to "win_settings_sound",
            "battery settings" to "win_settings_battery",
            "night light settings" to "win_settings_night_light",
            "apps settings" to "win_settings_apps",
            "windows update" to "win_settings_windows_update",
            "privacy settings" to "win_settings_privacy",
            "set volume to 40" to "win_set_volume",
            "play media" to "win_media_play_pause",
            "pause music" to "win_media_play_pause",
            "brightness up" to "win_brightness_up",
            "brightness down" to "win_brightness_down",
            "show the desktop" to "win_minimize_all",
            "maximize window" to "win_maximize_window",
            "switch window" to "win_switch_window",
            "close tab" to "win_close_tab",
            "new tab" to "win_new_tab",
            "copy" to "win_copy",
            "paste" to "win_paste",
            "cut" to "win_cut",
            "select all" to "win_select_all",
            "undo" to "win_undo",
            "redo" to "win_redo",
            "save" to "win_save",
            "refresh" to "win_refresh",
            "scroll up" to "win_scroll_up",
            "scroll down" to "win_scroll_down",
            "what time is it" to "win_time",
            "what is the date" to "win_date",
            "battery status" to "win_battery_status"
        )

        for ((phrase, expectedId) in expectedIds) {
            val cmd = parser.parse(phrase, "en")
            assertEquals("Failed for phrase '$phrase'", expectedId, cmd.commandId)
        }
    }

    @Test
    fun `set volume enforces 0 to 100 range and rejects invalid values`() {
        val runner = RecordingRunner()
        val executor = WindowsCommandExecutor(runner)

        val valid = executor.execute(parser.parse("set volume to 50", "en"))
        assertTrue(valid.success)
        assertEquals(listOf(50), runner.volumes)

        val zero = executor.execute(parser.parse("set volume to 0", "en"))
        assertTrue(zero.success)
        assertEquals(listOf(50, 0), runner.volumes)

        val tooHigh = executor.execute(parser.parse("set volume to 150", "en"))
        assertFalse(tooHigh.success)

        val negative = executor.execute(WindowsCommand.SetVolume("-5"))
        assertFalse(negative.success)

        val nonNumeric = executor.execute(parser.parse("set volume to loud", "en"))
        assertFalse(nonNumeric.success)

        assertEquals(2, runner.volumes.size)
    }

    @Test
    fun `unknown phrases still resolve to Unknown and offline info queries return answers`() {
        assertTrue(parser.parse("banana window", "en") is WindowsCommand.Unknown)
        assertTrue(parser.parse("later.", "en") is WindowsCommand.Unknown)

        val runner = RecordingRunner()
        val executor = WindowsCommandExecutor(runner)

        val timeRes = executor.execute(parser.parse("what time is it", "en"))
        assertTrue(timeRes.success)
        assertTrue(timeRes.message.startsWith("It is "))

        val dateRes = executor.execute(parser.parse("what is the date", "en"))
        assertTrue(dateRes.success)
        assertTrue(dateRes.message.startsWith("Today is "))

        val batteryRes = executor.execute(parser.parse("battery status", "en"))
        assertTrue(batteryRes.success)
        assertTrue(batteryRes.message.contains("85%"))
    }
}
