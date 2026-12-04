package com.jaswanth.panda.windows

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class WindowsStage1DTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private class FakeBackend(val id: String) : WindowsSpeechBackend {
        private var cb: ((SpeechBackendEvent) -> Unit)? = null
        var started = false
        var stopped = false
        var paused = false

        override fun start(onEvent: (SpeechBackendEvent) -> Unit) {
            cb = onEvent
            started = true
            stopped = false
            paused = false
        }

        override fun pause() { paused = true }
        override fun resume() { paused = false }
        override fun stop() { stopped = true }

        fun emit(event: SpeechBackendEvent) {
            cb?.invoke(event)
        }
    }

    private class FakeTts : WindowsTtsSpeaker {
        val spoken = mutableListOf<String>()
        override fun speak(message: String) {
            spoken.add(message)
        }
    }

    private class RecordingListener : WindowsVoiceListener {
        val events = mutableListOf<ConversationEvent>()
        val diagnostics = mutableListOf<Pair<String, String>>()
        val backends = mutableListOf<SpeechBackendType>()

        override fun onStateChanged(state: JarvisState, statusText: String) {}
        override fun onMicLevel(rms: Float) {}
        override fun onPartialTranscript(text: String) {}
        override fun onLastResultChanged(operationId: String, summary: String, isSuccess: Boolean) {}
        override fun onConversationEvent(event: ConversationEvent) {
            events.add(event)
        }
        override fun onDiagnostic(stage: String, detail: String) {
            diagnostics.add(stage to detail)
        }
        override fun onBackendChanged(backend: SpeechBackendType) {
            backends.add(backend)
        }
    }

    private class FakeRunner : WindowsActionRunner {
        val launchedApps = mutableListOf<String>()
        override fun launchApp(appName: String): Boolean {
            launchedApps.add(appName)
            return true
        }
        override fun sendVirtualKey(keyCharCode: Int, repeat: Int): Boolean = true
        override fun runCommand(vararg command: String): Boolean = true
    }

    @Test
    fun `unknown and non-actionable voice input is not spoken and does not show error in conversation list`() {
        val backend = FakeBackend("whisper")
        val tts = FakeTts()
        val listener = RecordingListener()
        val runner = FakeRunner()
        val logger = SpeechLabLogger(tempFolder.root) { "2026-12-04T00:00:00Z" }

        val session = WindowsVoiceSession(
            parser = WindowsCommandParser(),
            executor = WindowsCommandExecutor(runner),
            listener = listener,
            speechBackend = backend,
            ttsSpeaker = tts,
            speechLabLogger = logger
        )

        session.startHandsFreeSession()
        backend.emit(SpeechBackendEvent.Ready("en-whisper"))

        backend.emit(SpeechBackendEvent.Final("banana window", 1.0f, clipMs = 900L, whisperMs = 240L))
        backend.emit(SpeechBackendEvent.Final("what time is it?", 1.0f, clipMs = 800L, whisperMs = 210L))

        assertTrue(tts.spoken.isEmpty())
        assertTrue(listener.events.isEmpty())
        assertTrue(runner.launchedApps.isEmpty())
        assertTrue(listener.diagnostics.any { it.first == "VOICE_NOISE" && it.second.contains("banana window") })
        assertTrue(listener.diagnostics.any { it.first == "VOICE_NOISE" && it.second.contains("what time is it?") })
        assertEquals(JarvisState.LISTENING, session.currentState)
    }

    @Test
    fun `speech lab logger writes jsonl with expected fields and creates logs folder`() {
        val projDir = tempFolder.newFolder("lab")
        val logger = SpeechLabLogger(projDir) { "2026-12-04T12:00:00Z" }
        val backend = FakeBackend("whisper")
        val listener = RecordingListener()
        val runner = FakeRunner()

        val session = WindowsVoiceSession(
            parser = WindowsCommandParser(),
            executor = WindowsCommandExecutor(runner),
            listener = listener,
            speechBackend = backend,
            ttsSpeaker = FakeTts(),
            speechLabLogger = logger
        )

        session.startHandsFreeSession()
        backend.emit(SpeechBackendEvent.Ready("en-whisper"))
        backend.emit(
            SpeechBackendEvent.Final(
                "open notepad",
                1.0f,
                clipMs = 1100L,
                whisperMs = 320L,
                modelId = "base.en",
                peakLevel = 0.12f,
                noiseFloor = 0.003f,
                threshold = 0.009f
            )
        )
        backend.emit(SpeechBackendEvent.Final("banana window", 1.0f, clipMs = 700L, whisperMs = 180L, modelId = "base.en"))

        val logFile = File(projDir, "logs/speech_lab.jsonl")
        assertTrue(logFile.isFile)
        val lines = logFile.readLines(Charsets.UTF_8)
        assertEquals(2, lines.size)

        val first = JSONObject(lines[0])
        assertEquals("2026-12-04T12:00:00Z", first.getString("timestamp"))
        assertEquals("open notepad", first.getString("raw_text"))
        assertEquals("win_open_app", first.getString("matched_command"))
        assertEquals(1100L, first.getLong("clip_ms"))
        assertEquals(320L, first.getLong("whisper_ms"))
        assertEquals("base.en", first.getString("model"))
        assertEquals(0.12, first.getDouble("peak_level"), 0.001)
        assertEquals(0.003, first.getDouble("noise_floor"), 0.0005)
        assertEquals(0.009, first.getDouble("threshold"), 0.0005)

        val second = JSONObject(lines[1])
        assertEquals("banana window", second.getString("raw_text"))
        assertEquals("none", second.getString("matched_command"))
        assertEquals(700L, second.getLong("clip_ms"))
        assertEquals(180L, second.getLong("whisper_ms"))
        assertEquals("base.en", second.getString("model"))
    }

    @Test
    fun `backend defaults to Whisper switches cleanly and falls back to SAPI if whisper binary is missing`() {
        val whisperBackend = FakeBackend("whisper")
        val sapiBackend = FakeBackend("sapi")
        val listener = RecordingListener()

        val session = WindowsVoiceSession(
            parser = WindowsCommandParser(),
            executor = WindowsCommandExecutor(FakeRunner()),
            listener = listener,
            ttsSpeaker = FakeTts(),
            speechLabLogger = SpeechLabLogger(tempFolder.root),
            backendFactory = { type ->
                when (type) {
                    SpeechBackendType.WHISPER -> whisperBackend
                    SpeechBackendType.SAPI -> sapiBackend
                }
            }
        )

        // Default is Whisper
        assertEquals(SpeechBackendType.WHISPER, session.activeBackendType)

        session.startHandsFreeSession()
        assertTrue(whisperBackend.started)
        assertFalse(sapiBackend.started)

        // Missing binary/model triggers fallback to SAPI with a clear message
        whisperBackend.emit(SpeechBackendEvent.Error("Missing whisper-cli.exe in desktop-windows/tools/whisper/"))
        assertTrue(whisperBackend.stopped)
        assertEquals(SpeechBackendType.SAPI, session.activeBackendType)
        assertTrue(sapiBackend.started)
        assertEquals(SpeechBackendType.SAPI, listener.backends.last())
        assertTrue(listener.events.any { it.operationId == "FALLBACK" && it.text.contains("Falling back to Windows SAPI") })
    }

    @Test
    fun `speech lab logger resolves project root and keeps at most last 5 clips only when enabled`() {
        val fakeProjectRoot = tempFolder.newFolder("root")
        File(fakeProjectRoot, "settings.gradle.kts").writeText("rootProject.name = \"panda\"")
        val moduleSubdir = File(fakeProjectRoot, "desktop-windows").apply { mkdirs() }

        val resolved = SpeechLabLogger.resolveProjectRoot(moduleSubdir)
        assertEquals(fakeProjectRoot.absolutePath, resolved.absolutePath)

        val logger = SpeechLabLogger(resolved)
        assertFalse(logger.keepLastClips)

        // Default OFF: writes nothing
        logger.saveClipIfEnabled(ByteArray(3200) { 1 })
        assertFalse(logger.clipsDir.exists())

        // Enabled: keeps only last 5 clips
        logger.keepLastClips = true
        repeat(7) {
            Thread.sleep(5)
            logger.saveClipIfEnabled(ByteArray(3200) { 1 })
        }
        val saved = logger.clipsDir.listFiles { f -> f.isFile && f.name.endsWith(".wav") } ?: emptyArray()
        assertEquals(5, saved.size)
    }
}
