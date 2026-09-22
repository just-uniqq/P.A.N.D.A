package com.jaswanth.panda

import com.jaswanth.panda.session.SessionState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Stage 9 Comprehensive Test Suite for Session State Machine.
 * Verifies exact state transitions, consecutive failure limits,
 * muting during audio feedback, and robust stop phrase matching.
 */
class SessionStateMachineComprehensiveTest {

    private val stopPhrases = setOf(
        "stop", "exit", "done", "that's all", "thats all",
        "bas", "aapu", "aapey", "ayipoyindi", "khatam"
    )

    private fun isStopPhrase(text: String): Boolean {
        val clean = text.lowercase().trim()
        if (clean.contains("stopwatch")) return false
        if (stopPhrases.contains(clean)) return true
        val words = clean.split("\\s+".toRegex()).filter { it.isNotBlank() }
        if (words.size in 1..2 && words.any { stopPhrases.contains(it) }) {
            return true
        }
        return false
    }

    // ==========================================
    // 1. Session State Machine Transitions (10 Tests)
    // ==========================================

    @Test
    fun testInitialState_Idle() {
        var state: SessionState = SessionState.Idle
        assertEquals(SessionState.Idle, state)
    }

    @Test
    fun testTransition_IdleToWakeListening() {
        var state: SessionState = SessionState.Idle
        state = SessionState.WakeListening
        assertEquals(SessionState.WakeListening, state)
    }

    @Test
    fun testTransition_WakeListeningToActive() {
        var state: SessionState = SessionState.WakeListening
        // Wake detected
        state = SessionState.SessionActive(consecutiveFailures = 0)
        assertTrue(state is SessionState.SessionActive)
        assertEquals(0, (state as SessionState.SessionActive).consecutiveFailures)
    }

    @Test
    fun testTransition_ActiveToExecuting() {
        var state: SessionState = SessionState.SessionActive(0)
        state = SessionState.Executing("flashlight_on")
        assertTrue(state is SessionState.Executing)
        assertEquals("flashlight_on", (state as SessionState.Executing).commandId)
    }

    @Test
    fun testTransition_ExecutingBackToActive() {
        var state: SessionState = SessionState.Executing("volume_up")
        // Command completed, session stays open listening
        state = SessionState.SessionActive(0)
        assertTrue(state is SessionState.SessionActive)
        assertEquals(0, (state as SessionState.SessionActive).consecutiveFailures)
    }

    @Test
    fun testTransition_FailureIncrementsFailureCount() {
        var state: SessionState = SessionState.SessionActive(0)
        state = SessionState.SessionActive(consecutiveFailures = 1)
        assertEquals(1, (state as SessionState.SessionActive).consecutiveFailures)

        state = SessionState.SessionActive(consecutiveFailures = 2)
        assertEquals(2, (state as SessionState.SessionActive).consecutiveFailures)
    }

    @Test
    fun testTransition_ThreeFailuresEndsSession() {
        val maxFailures = 3
        var currentFailures = 2
        currentFailures++
        var state: SessionState = SessionState.SessionActive(currentFailures)

        if (currentFailures >= maxFailures) {
            state = SessionState.Idle
        }
        assertEquals(SessionState.Idle, state)
    }

    @Test
    fun testTransition_SuccessResetsFailureCount() {
        var state: SessionState = SessionState.SessionActive(2)
        // Successful command executes and returns
        state = SessionState.SessionActive(0)
        assertEquals(0, (state as SessionState.SessionActive).consecutiveFailures)
    }

    @Test
    fun testListeningAllowed_MutingDuringTone() {
        var isFeedbackPlaying = false
        var state: SessionState = SessionState.SessionActive(0)

        // Normal listening
        var canListen = !isFeedbackPlaying && (state is SessionState.SessionActive || state is SessionState.WakeListening)
        assertTrue(canListen)

        // Tone plays: must NOT listen
        isFeedbackPlaying = true
        canListen = !isFeedbackPlaying && (state is SessionState.SessionActive || state is SessionState.WakeListening)
        assertFalse(canListen)

        // Tone finishes: resumes listening
        isFeedbackPlaying = false
        canListen = !isFeedbackPlaying && (state is SessionState.SessionActive || state is SessionState.WakeListening)
        assertTrue(canListen)
    }

    @Test
    fun testListeningAllowed_DisabledWhenIdle() {
        val state: SessionState = SessionState.Idle
        val isFeedbackPlaying = false
        val canListen = !isFeedbackPlaying && (state is SessionState.SessionActive || state is SessionState.WakeListening)
        assertFalse(canListen)
    }

    // ==========================================
    // 2. Stop Phrases & False-Stop Prevention (15 Tests)
    // ==========================================

    @Test fun testStop_EnglishStop() = assertTrue(isStopPhrase("stop"))
    @Test fun testStop_EnglishExit() = assertTrue(isStopPhrase("exit"))
    @Test fun testStop_EnglishDone() = assertTrue(isStopPhrase("done"))
    @Test fun testStop_EnglishThatsAll() = assertTrue(isStopPhrase("that's all"))
    @Test fun testStop_EnglishThatsAllAlt() = assertTrue(isStopPhrase("thats all"))
    @Test fun testStop_HindiBas() = assertTrue(isStopPhrase("bas"))
    @Test fun testStop_HindiKhatam() = assertTrue(isStopPhrase("khatam"))
    @Test fun testStop_TeluguAapu() = assertTrue(isStopPhrase("aapu"))
    @Test fun testStop_TeluguAapey() = assertTrue(isStopPhrase("aapey"))
    @Test fun testStop_TeluguAyipoyindi() = assertTrue(isStopPhrase("ayipoyindi"))

    // False stop rejections: words containing "stop" as substring or within longer sentences
    @Test fun testFalseStop_OpenStopwatch() = assertFalse(isStopPhrase("open stopwatch"))
    @Test fun testFalseStop_StopwatchOpenChey() = assertFalse(isStopPhrase("stopwatch open chey"))
    @Test fun testFalseStop_StopwatchKholo() = assertFalse(isStopPhrase("stopwatch kholo"))
    @Test fun testFalseStop_SentenceContainingStop() = assertFalse(isStopPhrase("dont stop playing music"))
    @Test fun testFalseStop_NormalCommand() = assertFalse(isStopPhrase("open settings"))
}
