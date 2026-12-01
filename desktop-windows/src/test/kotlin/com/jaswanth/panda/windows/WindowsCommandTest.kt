package com.jaswanth.panda.windows

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WindowsCommandTest {

    private class FakeWindowsRunner : WindowsActionRunner {
        val launchedApps = mutableListOf<String>()
        val sentKeys = mutableListOf<Pair<Int, Int>>()
        val commands = mutableListOf<List<String>>()

        override fun launchApp(appName: String): Boolean {
            launchedApps.add(appName)
            return true
        }

        override fun sendVirtualKey(keyCharCode: Int, repeat: Int): Boolean {
            sentKeys.add(keyCharCode to repeat)
            return true
        }

        override fun runCommand(vararg command: String): Boolean {
            commands.add(command.toList())
            return true
        }
    }

    @Test
    fun `parses english and hinglish and tenglish windows commands`() {
        val parser = WindowsCommandParser()

        assertEquals(WindowsCommand.OpenApp("notepad"), parser.parse("please open notepad", "en"))
        assertEquals(WindowsCommand.VolumeUp, parser.parse("volume badhao", "hi_hinglish"))
        assertEquals(WindowsCommand.LockScreen, parser.parse("pc lock chey", "te_tenglish"))
        assertEquals(WindowsCommand.MinimizeAll, parser.parse("show desktop", "en"))
        assertEquals(WindowsCommand.MediaNext, parser.parse("next track", "en"))
    }

    @Test
    fun `executes windows commands via action runner`() {
        val runner = FakeWindowsRunner()
        val executor = WindowsCommandExecutor(runner)

        val openRes = executor.execute(WindowsCommand.OpenApp("calculator"))
        assertTrue(openRes.success)
        assertEquals(listOf("calculator"), runner.launchedApps)

        val volRes = executor.execute(WindowsCommand.VolumeUp)
        assertTrue(volRes.success)
        assertEquals(listOf(175 to 2), runner.sentKeys)

        val lockRes = executor.execute(WindowsCommand.LockScreen)
        assertTrue(lockRes.success)
        assertEquals(listOf(listOf("rundll32.exe", "user32.dll,LockWorkStation")), runner.commands)

        val unknownRes = executor.execute(WindowsCommand.Unknown("gibberish"))
        assertFalse(unknownRes.success)
    }

    @Test
    fun `audio capture computes bounded rms from pcm bytes`() {
        val silence = ByteArray(320)
        assertEquals(0f, WindowsAudioCapture.computeRms(silence), 0.0001f)

        val tone = ByteArray(4) { i -> if (i % 2 == 0) 0x00 else 0x40 }
        val rms = WindowsAudioCapture.computeRms(tone)
        assertTrue(rms > 0.1f && rms <= 1.0f)
    }

    @Test
    fun `flashlight-on phrases resolve to FLASHLIGHT_ON and report unsupported on Windows without running OS commands`() {
        val parser = WindowsCommandParser()
        val runner = FakeWindowsRunner()
        val executor = WindowsCommandExecutor(runner)

        val phrases = listOf(
            "turn on flashlight",
            "flashlight on",
            "light on",
            "turn the light on",
            "switch on the torch"
        )
        for (phrase in phrases) {
            val req = parser.resolveAction(phrase, "en")
            assertEquals("FLASHLIGHT_ON", req.operationId)

            val cmd = parser.parse(phrase, "en")
            assertEquals(WindowsCommand.UnsupportedPlatform("FLASHLIGHT_ON"), cmd)

            val res = executor.execute(cmd)
            assertFalse(res.success)
            assertTrue(res.message.contains("not supported on Windows"))
        }

        val question = parser.parse("is the flashlight on?", "en")
        assertTrue(question is WindowsCommand.NonActionable)
        assertFalse(executor.execute(question).success)

        val negation = parser.parse("don't turn on the flashlight", "en")
        assertTrue(negation is WindowsCommand.NonActionable)
        assertFalse(executor.execute(negation).success)

        assertTrue(runner.launchedApps.isEmpty())
        assertTrue(runner.sentKeys.isEmpty())
        assertTrue(runner.commands.isEmpty())
    }

    @Test
    fun `jarvis wake matcher detects hey panda, oye panda, and panda with remainder`() {
        assertEquals(true to "", JarvisWakeMatcher.detectWakeAndRemainder("hey panda"))
        assertEquals(true to "", JarvisWakeMatcher.detectWakeAndRemainder("oye panda"))
        assertEquals(true to "", JarvisWakeMatcher.detectWakeAndRemainder("panda"))
        assertEquals(true to "open notepad", JarvisWakeMatcher.detectWakeAndRemainder("oye panda open notepad"))
        assertEquals(true to "volume up", JarvisWakeMatcher.detectWakeAndRemainder("hey panda volume up"))
        assertEquals(false to "", JarvisWakeMatcher.detectWakeAndRemainder("open chrome"))

        assertTrue(JarvisWakeMatcher.isStopConversation("stop"))
        assertTrue(JarvisWakeMatcher.isStopConversation("bye panda"))
        assertFalse(JarvisWakeMatcher.isStopConversation("open notepad"))
    }
}
