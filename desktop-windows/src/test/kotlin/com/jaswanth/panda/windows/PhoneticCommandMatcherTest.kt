package com.jaswanth.panda.windows

import com.jaswanth.panda.command.CommandDefinition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class PhoneticCommandMatcherTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val parser = WindowsCommandParser()

    @Test
    fun `open node bed resolves to open notepad`() {
        val cmd = parser.parse("open node bed", "en")
        assertTrue("Expected OpenApp, got $cmd", cmd is WindowsCommand.OpenApp)
        assertEquals("notepad", (cmd as WindowsCommand.OpenApp).appName)
    }

    @Test
    fun `banana window resolves to no command`() {
        val cmd = parser.parse("banana window", "en")
        assertTrue("Expected Unknown, got $cmd", cmd is WindowsCommand.Unknown)
    }

    @Test
    fun `lock screen near miss does not auto-run`() {
        val matcher = PhoneticCommandMatcher()
        val lockDef = CommandDefinition(
            id = "win_lock_screen",
            action = "win_lock_screen",
            hasArgument = false,
            phrases = mapOf("en" to listOf("lock screen", "lock pc"))
        )
        assertNull(matcher.match("log screen", listOf(lockDef)))
        assertNull(matcher.match("luck screen", listOf(lockDef)))

        val parsedNearMiss = parser.parse("log screen", "en")
        assertTrue("Near-miss for lock screen must not resolve to LockScreen, got $parsedNearMiss", parsedNearMiss is WindowsCommand.Unknown)
    }

    @Test
    fun `exact phrases still resolve exactly as before`() {
        assertEquals(WindowsCommand.OpenApp("notepad"), parser.parse("open notepad", "en"))
        assertEquals(WindowsCommand.VolumeUp, parser.parse("volume up", "en"))
        assertEquals(WindowsCommand.LockScreen, parser.parse("lock screen", "en"))
    }

    @Test
    fun `raw text exact phrase matches te_tenglish lock command and unknown app keeps original argument`() {
        assertEquals(WindowsCommand.LockScreen, parser.parse("pc lock chey", "te_tenglish"))
        assertEquals(WindowsCommand.OpenApp("zzqx"), parser.parse("open zzqx", "en"))
    }

    @Test
    fun `single word and short fuzzy input never match while exact volume up still matches`() {
        val later = parser.parse("later.", "en")
        assertTrue("Expected Unknown for 'later.', got $later", later is WindowsCommand.Unknown)
        assertEquals(WindowsCommand.VolumeUp, parser.parse("volume up", "en"))
    }

    @Test
    fun `word-merged note pad resolves to notepad and unknown apps never launch`() {
        assertEquals(WindowsCommand.OpenApp("notepad"), parser.parse("open note pad", "en"))

        val launched = mutableListOf<String>()
        val fakeRunner = object : WindowsActionRunner {
            override fun launchApp(appName: String): Boolean {
                launched.add(appName)
                return true
            }
            override fun sendVirtualKey(keyCharCode: Int, repeat: Int): Boolean = true
            override fun runCommand(vararg command: String): Boolean = true
        }
        val executor = WindowsCommandExecutor(fakeRunner)

        // "open zzqx" must NOT launch raw text and must reply "I don't know an app called zzqx"
        val zzqxCmd = parser.parse("open zzqx", "en")
        val zzqxRes = executor.execute(zzqxCmd)
        assertFalse(zzqxRes.success)
        assertEquals("I don't know an app called zzqx", zzqxRes.message)
        assertTrue(launched.isEmpty())

        // "open mode bag" resolves to notepad OR "I don't know an app called mode bag", never launches "mode bag"
        val modeBagCmd = parser.parse("open mode bag", "en")
        val modeBagRes = executor.execute(modeBagCmd)
        assertFalse(launched.contains("mode bag"))
        if (modeBagCmd == WindowsCommand.OpenApp("notepad")) {
            assertTrue(modeBagRes.success)
            assertEquals(listOf("notepad"), launched)
        } else {
            assertFalse(modeBagRes.success)
            assertTrue(modeBagRes.message.startsWith("I don't know an app called"))
        }
    }

    @Test
    fun `start menu discovery adds installed apps and margin rejects near ties`() {
        val menuDir = tempFolder.newFolder("Programs")
        File(menuDir, "Spotify.lnk").writeText("lnk")
        File(menuDir, "Uninstall Spotify.lnk").writeText("lnk")

        val discovered = InstalledAppDiscovery.discoverNames(listOf(menuDir))
        assertEquals(listOf("spotify"), discovered)

        val matcher = PhoneticCommandMatcher(knownApps = PhoneticCommandMatcher.DEFAULT_KNOWN_APPS + discovered)
        assertEquals("spotify", matcher.resolveAppName("spotify"))

        // Near tie within margin (two apps with identical phonetic key) must be rejected
        val tieMatcher = PhoneticCommandMatcher(
            similarityThreshold = 0.72f,
            marginThreshold = 0.08f,
            knownApps = listOf("app one", "app onn")
        )
        assertNull(tieMatcher.resolveAppName("app om"))

        // Whisper hint includes known apps within 220 chars
        val hint = WhisperHintBuilder().buildHint("en")
        assertTrue(hint.length <= 220)
        assertTrue(hint.contains("notepad"))
        assertTrue(hint.contains("chrome"))
    }
}
