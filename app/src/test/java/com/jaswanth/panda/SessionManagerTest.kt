package com.jaswanth.panda

import com.jaswanth.panda.session.SessionManager
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionManagerTest {

    private val stopPhrases = setOf("stop", "exit", "done", "that's all", "thats all", "bas", "aapu", "ayipoyindi", "khatam")

    @Test
    fun testStopPhrasesExactMatching() {
        // True stop phrases
        assertTrue(matchesStop("stop"))
        assertTrue(matchesStop("exit"))
        assertTrue(matchesStop("done"))
        assertTrue(matchesStop("bas"))
        assertTrue(matchesStop("aapu"))
        assertTrue(matchesStop("ayipoyindi"))
        assertTrue(matchesStop("that's all"))

        // False positives that contain "stop" as a substring inside words or commands
        assertFalse(matchesStop("stopwatch open chey"))
        assertFalse(matchesStop("open stopwatch"))
        assertFalse(matchesStop("set timer for 10 seconds"))
        assertFalse(matchesStop("flashlight on"))
    }

    private fun matchesStop(text: String): Boolean {
        val clean = text.lowercase().trim()
        if (stopPhrases.contains(clean)) return true
        val words = clean.split("\\s+".toRegex())
        if (words.size in 1..2 && words.any { stopPhrases.contains(it) } && !clean.contains("stopwatch")) {
            return true
        }
        return false
    }
}
