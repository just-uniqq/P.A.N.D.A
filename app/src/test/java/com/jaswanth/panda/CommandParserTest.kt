package com.jaswanth.panda

import com.jaswanth.panda.command.CommandParser
import com.jaswanth.panda.command.ParsedCommand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class CommandParserTest {

    private lateinit var parser: CommandParser

    private val sampleJson = """
        {
          "version": 1,
          "default_language": "en",
          "commands": [
            {
              "id": "flashlight_on",
              "action": "FLASHLIGHT_ON",
              "phrases": {
                "en": ["flashlight on", "turn on flashlight", "turn on torch"]
              }
            },
            {
              "id": "flashlight_off",
              "action": "FLASHLIGHT_OFF",
              "phrases": {
                "en": ["flashlight off", "turn off flashlight"]
              }
            },
            {
              "id": "volume_up",
              "action": "VOLUME_UP",
              "phrases": {
                "en": ["volume up", "increase volume"]
              }
            },
            {
              "id": "volume_down",
              "action": "VOLUME_DOWN",
              "phrases": {
                "en": ["volume down", "decrease volume"]
              }
            },
            {
              "id": "open_app",
              "action": "OPEN_APP",
              "has_argument": true,
              "phrases": {
                "en": ["open {arg}", "launch {arg}"]
              }
            },
            {
              "id": "set_timer",
              "action": "SET_TIMER",
              "has_argument": true,
              "phrases": {
                "en": ["set timer for {arg}", "timer {arg}"]
              }
            },
            {
              "id": "clear_cache",
              "action": "CLEAR_CACHE",
              "has_argument": true,
              "phrases": {
                "en": ["clear cache {arg}", "clear {arg} cache", "clear cache of {arg}"]
              }
            }
          ]
        }
    """.trimIndent()

    @Before
    fun setUp() {
        parser = CommandParser(sampleJson)
    }

    @Test
    fun testFlashlightCommands() {
        assertEquals(ParsedCommand.FlashlightOn, parser.parse("turn on flashlight"))
        assertEquals(ParsedCommand.FlashlightOn, parser.parse("flashlight on"))
        assertEquals(ParsedCommand.FlashlightOff, parser.parse("turn off flashlight"))
    }

    @Test
    fun testVolumeCommands() {
        assertEquals(ParsedCommand.VolumeUp, parser.parse("volume up"))
        assertEquals(ParsedCommand.VolumeUp, parser.parse("increase volume"))
        assertEquals(ParsedCommand.VolumeDown, parser.parse("volume down"))
    }

    @Test
    fun testOpenAppCommand() {
        val result = parser.parse("open youtube")
        assertTrue(result is ParsedCommand.OpenApp)
        assertEquals("youtube", (result as ParsedCommand.OpenApp).appName)

        val result2 = parser.parse("launch whatsapp")
        assertTrue(result2 is ParsedCommand.OpenApp)
        assertEquals("whatsapp", (result2 as ParsedCommand.OpenApp).appName)
    }

    @Test
    fun testSetTimerCommand() {
        val result = parser.parse("set timer for 5 minutes")
        assertTrue(result is ParsedCommand.SetTimer)
        assertEquals(300, (result as ParsedCommand.SetTimer).seconds)

        val resultSec = parser.parse("timer 45 seconds")
        assertTrue(resultSec is ParsedCommand.SetTimer)
        assertEquals(45, (resultSec as ParsedCommand.SetTimer).seconds)
    }

    @Test
    fun testClearCacheCommand() {
        val result1 = parser.parse("clear cache chrome")
        assertTrue(result1 is ParsedCommand.ClearCache)
        assertEquals("chrome", (result1 as ParsedCommand.ClearCache).appName)

        val result2 = parser.parse("clear youtube cache")
        assertTrue(result2 is ParsedCommand.ClearCache)
        assertEquals("youtube", (result2 as ParsedCommand.ClearCache).appName)

        val result3 = parser.parse("clear cache of instagram")
        assertTrue(result3 is ParsedCommand.ClearCache)
        assertEquals("instagram", (result3 as ParsedCommand.ClearCache).appName)
    }

    @Test
    fun testUnknownCommand() {
        val result = parser.parse("what is the weather today")
        assertTrue(result is ParsedCommand.Unknown)
    }
}
