package com.jaswanth.panda.windows

import com.jaswanth.panda.command.CommandDefinition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneticCommandMatcherTest {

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
}
