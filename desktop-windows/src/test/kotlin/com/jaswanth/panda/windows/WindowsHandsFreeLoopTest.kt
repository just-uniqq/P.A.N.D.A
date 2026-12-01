package com.jaswanth.panda.windows

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WindowsHandsFreeLoopTest {

    private class FakeSpeechBackend : WindowsSpeechBackend {
        private var callback: ((SpeechBackendEvent) -> Unit)? = null
        var paused = false
        var stopped = false

        override fun start(onEvent: (SpeechBackendEvent) -> Unit) {
            callback = onEvent
            stopped = false
            paused = false
        }

        override fun pause() { paused = true }
        override fun resume() { paused = false }
        override fun stop() { stopped = true }

        fun emit(event: SpeechBackendEvent) {
            callback?.invoke(event)
        }
    }

    private class FakeTts : WindowsTtsSpeaker {
        val spoken = mutableListOf<String>()
        override fun speak(message: String) {
            spoken.add(message)
        }
    }

    private class RecordingListener : WindowsVoiceListener {
        val states = mutableListOf<JarvisState>()
        val partials = mutableListOf<String>()
        val results = mutableListOf<Triple<String, String, Boolean>>()
        val events = mutableListOf<ConversationEvent>()

        override fun onStateChanged(state: JarvisState, statusText: String) {
            states.add(state)
        }

        override fun onMicLevel(rms: Float) {}

        override fun onPartialTranscript(text: String) {
            partials.add(text)
        }

        override fun onLastResultChanged(operationId: String, summary: String, isSuccess: Boolean) {
            results.add(Triple(operationId, summary, isSuccess))
        }

        override fun onConversationEvent(event: ConversationEvent) {
            events.add(event)
        }
    }

    private class FakeRunner(var succeed: Boolean = true) : WindowsActionRunner {
        val launchedApps = mutableListOf<String>()
        val sentKeys = mutableListOf<Pair<Int, Int>>()
        val runCmds = mutableListOf<List<String>>()

        override fun launchApp(appName: String): Boolean {
            launchedApps.add(appName)
            return succeed
        }

        override fun sendVirtualKey(keyCharCode: Int, repeat: Int): Boolean {
            sentKeys.add(keyCharCode to repeat)
            return succeed
        }

        override fun runCommand(vararg command: String): Boolean {
            runCmds.add(command.toList())
            return succeed
        }
    }

    @Test
    fun `final speech executes automatically without Send and resumes listening for multiple commands`() {
        var now = 1000L
        val backend = FakeSpeechBackend()
        val tts = FakeTts()
        val listener = RecordingListener()
        val runner = FakeRunner(succeed = true)
        val session = WindowsVoiceSession(
            parser = WindowsCommandParser(),
            executor = WindowsCommandExecutor(runner),
            listener = listener,
            speechBackend = backend,
            ttsSpeaker = tts,
            clockMs = { now }
        )

        session.startHandsFreeSession()
        backend.emit(SpeechBackendEvent.Ready("en-US"))
        assertEquals(JarvisState.LISTENING, session.currentState)

        // Partial must update UI only, never execute
        backend.emit(SpeechBackendEvent.Partial("open note"))
        assertTrue(runner.launchedApps.isEmpty())
        assertTrue(listener.partials.contains("open note"))

        // First final result executes automatically and returns to LISTENING
        backend.emit(SpeechBackendEvent.Final("open chrome", 0.95f))
        assertEquals(listOf("chrome"), runner.launchedApps)
        assertEquals("You (Voice)", listener.events.first { it.text == "open chrome" }.speaker)
        assertEquals(JarvisState.LISTENING, session.currentState)
        assertFalse(backend.paused)

        // Second successive final result in the same session
        now += 3000L
        backend.emit(SpeechBackendEvent.Final("volume up", 0.92f))
        assertEquals(1, runner.sentKeys.size)
        assertEquals(JarvisState.LISTENING, session.currentState)

        // Manual command remains labeled Manual and returns to LISTENING while hands-free is active
        session.submitManualText("open notepad")
        Thread.sleep(100)
        assertEquals(listOf("chrome", "notepad"), runner.launchedApps)
        assertEquals("You (Manual)", listener.events.first { it.text == "open notepad" }.speaker)
        assertEquals(JarvisState.LISTENING, session.currentState)
    }

    @Test
    fun `duplicate final callbacks execute only once`() {
        var now = 5000L
        val backend = FakeSpeechBackend()
        val listener = RecordingListener()
        val runner = FakeRunner(succeed = true)
        val session = WindowsVoiceSession(
            parser = WindowsCommandParser(),
            executor = WindowsCommandExecutor(runner),
            listener = listener,
            speechBackend = backend,
            ttsSpeaker = FakeTts(),
            duplicateWindowMs = 1500L,
            clockMs = { now }
        )

        session.startHandsFreeSession()
        backend.emit(SpeechBackendEvent.Ready("en-US"))

        backend.emit(SpeechBackendEvent.Final("open notepad", 0.9f))
        now += 200L
        backend.emit(SpeechBackendEvent.Final("open notepad", 0.9f))

        assertEquals(listOf("notepad"), runner.launchedApps)
    }

    @Test
    fun `empty and low confidence results ask for clarification without executing`() {
        val backend = FakeSpeechBackend()
        val listener = RecordingListener()
        val runner = FakeRunner(succeed = true)
        val session = WindowsVoiceSession(
            parser = WindowsCommandParser(),
            executor = WindowsCommandExecutor(runner),
            listener = listener,
            speechBackend = backend,
            ttsSpeaker = FakeTts(),
            minAsrConfidence = 0.45f
        )

        session.startHandsFreeSession()
        backend.emit(SpeechBackendEvent.Ready("en-US"))

        backend.emit(SpeechBackendEvent.Final("", 0.9f))
        backend.emit(SpeechBackendEvent.Final("open notepad", 0.2f))

        assertTrue(runner.launchedApps.isEmpty())
        assertEquals(2, listener.results.count { it.first == "CLARIFY" })
        assertEquals(JarvisState.LISTENING, session.currentState)
    }

    @Test
    fun `recognizer no match is ignored and hands-free keeps listening`() {
        val backend = FakeSpeechBackend()
        val listener = RecordingListener()
        val runner = FakeRunner()
        val session = WindowsVoiceSession(
            parser = WindowsCommandParser(),
            executor = WindowsCommandExecutor(runner),
            listener = listener,
            speechBackend = backend,
            ttsSpeaker = FakeTts()
        )

        session.startHandsFreeSession()
        backend.emit(SpeechBackendEvent.Ready("en-US"))
        backend.emit(SpeechBackendEvent.Partial("turn the light"))
        backend.emit(SpeechBackendEvent.NoMatch)

        assertTrue(runner.launchedApps.isEmpty())
        assertTrue(listener.results.none { it.first == "CLARIFY" })
        assertTrue(listener.events.none { it.operationId == "CLARIFY" })
        assertEquals(JarvisState.LISTENING, session.currentState)
        assertEquals("", listener.partials.last())
    }

    @Test
    fun `spoken stop phrase exits hands-free listening to wake standby`() {
        val backend = FakeSpeechBackend()
        val listener = RecordingListener()
        val session = WindowsVoiceSession(
            parser = WindowsCommandParser(),
            executor = WindowsCommandExecutor(FakeRunner()),
            listener = listener,
            speechBackend = backend,
            ttsSpeaker = FakeTts()
        )

        session.startHandsFreeSession()
        backend.emit(SpeechBackendEvent.Ready("en-US"))
        assertEquals(JarvisState.LISTENING, session.currentState)

        backend.emit(SpeechBackendEvent.Final("stop", 0.98f))
        assertEquals(JarvisState.WAKE_LISTENING, session.currentState)
    }

    @Test
    fun `confirmation required command pauses mic and executes only after confirm`() {
        val backend = FakeSpeechBackend()
        val listener = RecordingListener()
        val runner = FakeRunner(succeed = true)
        val session = WindowsVoiceSession(
            parser = WindowsCommandParser(),
            executor = WindowsCommandExecutor(runner),
            listener = listener,
            speechBackend = backend,
            ttsSpeaker = FakeTts()
        )

        session.startHandsFreeSession()
        backend.emit(SpeechBackendEvent.Ready("en-US"))

        backend.emit(SpeechBackendEvent.Final("lock pc", 0.95f))
        assertEquals(JarvisState.AWAITING_CONFIRMATION, session.currentState)
        assertTrue(backend.paused)
        assertTrue(runner.runCmds.isEmpty())

        session.confirmPendingAction()
        Thread.sleep(100)
        assertEquals(1, runner.runCmds.size)
        assertEquals(JarvisState.LISTENING, session.currentState)
    }

    @Test
    fun `executor failure and microphone error are reported honestly`() {
        val backend = FakeSpeechBackend()
        val listener = RecordingListener()
        val runner = FakeRunner(succeed = false)
        val session = WindowsVoiceSession(
            parser = WindowsCommandParser(),
            executor = WindowsCommandExecutor(runner),
            listener = listener,
            speechBackend = backend,
            ttsSpeaker = FakeTts()
        )

        session.startHandsFreeSession()
        backend.emit(SpeechBackendEvent.Ready("en-US"))
        backend.emit(SpeechBackendEvent.Final("open notepad", 0.95f))

        assertFalse(listener.results.last().third)
        assertEquals(JarvisState.LISTENING, session.currentState)

        backend.emit(SpeechBackendEvent.Error("Microphone permission denied"))
        assertEquals(JarvisState.ERROR, session.currentState)
    }

    @Test
    fun `no-match clears partial and stays LISTENING without CLARIFY spam or execution`() {
        val backend = FakeSpeechBackend()
        val tts = FakeTts()
        val listener = RecordingListener()
        val runner = FakeRunner(succeed = true)
        val session = WindowsVoiceSession(
            parser = WindowsCommandParser(),
            executor = WindowsCommandExecutor(runner),
            listener = listener,
            speechBackend = backend,
            ttsSpeaker = tts
        )

        session.startHandsFreeSession()
        backend.emit(SpeechBackendEvent.Ready("en-US"))
        backend.emit(SpeechBackendEvent.Partial("noise"))
        backend.emit(SpeechBackendEvent.NoMatch)

        assertEquals(JarvisState.LISTENING, session.currentState)
        assertEquals("", listener.partials.last())
        assertTrue(runner.launchedApps.isEmpty())
        assertTrue(listener.results.none { it.first == "CLARIFY" })
        assertTrue(listener.events.isEmpty())
        assertTrue(tts.spoken.isEmpty())
    }
}
