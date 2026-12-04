package com.jaswanth.panda.windows

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class WhisperSpeechBackendTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private class FakeAudioSource : WhisperAudioSource {
        private var frameCallback: ((ByteArray, Float) -> Unit)? = null
        var stopped = false

        override fun start(onAudioFrame: (bytes: ByteArray, rmsLevel: Float) -> Unit, onError: (String) -> Unit) {
            frameCallback = onAudioFrame
            stopped = false
        }

        override fun stop() {
            stopped = true
        }

        fun pushFrame(durationMs: Int, rms: Float) {
            val bytes = ByteArray(durationMs * 32)
            frameCallback?.invoke(bytes, rms)
        }
    }

    private class FakeCliRunner(
        private val onRun: (wavFile: File) -> WhisperRunResult
    ) : WhisperCliRunner {
        var lastWavFile: File? = null
        override fun run(
            exeFile: File,
            modelFile: File,
            wavFile: File,
            promptHint: String,
            timeoutMs: Long
        ): WhisperRunResult {
            lastWavFile = wavFile
            return onRun(wavFile)
        }
    }

    private fun createDummyTools(): File {
        val root = tempFolder.newFolder("proj")
        val whisperDir = File(root, "desktop-windows/tools/whisper").apply { mkdirs() }
        File(whisperDir, "whisper-cli.exe").writeText("exe")
        File(whisperDir, "ggml-base.en.bin").writeText("bin")
        return root
    }

    @Test
    fun `wav writer creates valid 16khz 16bit mono RIFF header`() {
        val pcm = ByteArray(6400) // 200ms
        val wav = tempFolder.newFile("test.wav")
        WhisperWavWriter.writePcm16kMonoWav(pcm, wav)

        val bytes = wav.readBytes()
        assertEquals(44 + 6400, bytes.size)
        assertEquals("RIFF", String(bytes, 0, 4, Charsets.US_ASCII))
        assertEquals("WAVE", String(bytes, 8, 4, Charsets.US_ASCII))
        assertEquals("fmt ", String(bytes, 12, 4, Charsets.US_ASCII))
        assertEquals("data", String(bytes, 36, 4, Charsets.US_ASCII))

        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(1, bb.getShort(20).toInt()) // PCM
        assertEquals(1, bb.getShort(22).toInt()) // Mono
        assertEquals(16_000, bb.getInt(24)) // Sample rate
        assertEquals(32_000, bb.getInt(28)) // Byte rate
        assertEquals(6400, bb.getInt(40)) // Data size
    }

    @Test
    fun `energy vad ignores short burst and segments speech clip with 700ms trailing silence`() {
        val vad = EnergyVadSegmenter()
        val frame100ms = ByteArray(3200)

        // 200ms speech then 700ms silence -> total clip 900ms? Wait: 200ms >= 150ms hold,
        // so it enters speech, plus 700ms silence = 900ms >= 300ms min.
        // Test < 150ms burst: 100ms loud then silence -> never triggers speech
        assertNull(vad.feedFrame(frame100ms, 0.1f))
        assertNull(vad.feedFrame(frame100ms, 0.001f))

        // Test 150ms hold + 300ms speech + 700ms silence -> produces clip
        assertNull(vad.feedFrame(frame100ms, 0.1f))
        assertNull(vad.feedFrame(frame100ms, 0.1f)) // 200ms >= 150ms -> active
        assertNull(vad.feedFrame(frame100ms, 0.1f))
        repeat(6) {
            assertNull(vad.feedFrame(frame100ms, 0.001f)) // 600ms silence
        }
        val clip = vad.feedFrame(frame100ms, 0.001f) // 700ms silence -> emits
        assertNotNull(clip)
        assertEquals(10 * 3200, clip!!.size)
    }

    @Test
    fun `energy vad caps clip at 10 seconds`() {
        val vad = EnergyVadSegmenter(WhisperVadConfig(maxClipMs = 1000L, minClipMs = 300L))
        val frame100ms = ByteArray(3200)

        var emitted: ByteArray? = null
        repeat(10) {
            emitted = vad.feedFrame(frame100ms, 0.1f)
        }
        assertNotNull(emitted)
        assertEquals(10 * 3200, emitted!!.size)
    }

    @Test
    fun `hallucination filter drops blank bracketed and json-configured hallucinations`() {
        val filter = WhisperHallucinationFilter()
        assertTrue(filter.isHallucinationOrEmpty(""))
        assertTrue(filter.isHallucinationOrEmpty("   "))
        assertTrue(filter.isHallucinationOrEmpty("[BLANK_AUDIO]"))
        assertTrue(filter.isHallucinationOrEmpty("[music]"))
        assertTrue(filter.isHallucinationOrEmpty("(coughing)"))
        assertTrue(filter.isHallucinationOrEmpty("thank you"))
        assertTrue(filter.isHallucinationOrEmpty("Thanks for watching!"))
        assertTrue(filter.isHallucinationOrEmpty("you"))
        assertTrue(filter.isHallucinationOrEmpty("bye."))

        assertFalse(filter.isHallucinationOrEmpty("open notepad"))
        assertEquals("open notepad", filter.cleanTranscript("[music] open notepad (sigh)"))
    }

    @Test
    fun `missing whisper executable emits clear Error event`() {
        val emptyRoot = tempFolder.newFolder("missing")
        val events = CopyOnWriteArrayList<SpeechBackendEvent>()
        val backend = WhisperSpeechBackend(
            audioSource = FakeAudioSource(),
            baseDir = emptyRoot
        )
        backend.start { events.add(it) }

        assertTrue(events.any { it is SpeechBackendEvent.Error && it.message.contains("whisper-cli.exe") })
    }

    @Test
    fun `whisper backend emits Final for valid speech and NoMatch for hallucination or timeout while deleting temp wav`() {
        val root = createDummyTools()
        val audio = FakeAudioSource()
        var nextResult = WhisperRunResult("open notepad", timedOut = false, exitCode = 0)
        var latch = CountDownLatch(1)
        val events = CopyOnWriteArrayList<SpeechBackendEvent>()
        val runner = FakeCliRunner { wav ->
            assertTrue(wav.exists())
            nextResult
        }

        val backend = WhisperSpeechBackend(
            audioSource = audio,
            cliRunner = runner,
            baseDir = root
        )
        backend.start {
            events.add(it)
            if (it is SpeechBackendEvent.Final || it is SpeechBackendEvent.NoMatch) {
                latch.countDown()
            }
        }
        assertTrue(events.any { it is SpeechBackendEvent.Ready })

        // Trigger valid speech clip
        repeat(3) { audio.pushFrame(100, 0.1f) }
        repeat(7) { audio.pushFrame(100, 0.001f) }
        assertTrue(latch.await(2, TimeUnit.SECONDS))
        assertTrue(events.any { it is SpeechBackendEvent.Final && it.text == "open notepad" && it.confidence == 1.0f })
        assertFalse(runner.lastWavFile!!.exists())

        // Trigger timeout -> NoMatch and temp wav deleted
        events.clear()
        latch = CountDownLatch(1)
        nextResult = WhisperRunResult("", timedOut = true, exitCode = -1)
        repeat(3) { audio.pushFrame(100, 0.1f) }
        repeat(7) { audio.pushFrame(100, 0.001f) }
        assertTrue(latch.await(2, TimeUnit.SECONDS))
        assertTrue(events.any { it is SpeechBackendEvent.NoMatch })
        assertFalse(runner.lastWavFile!!.exists())

        // Trigger hallucination -> NoMatch
        events.clear()
        latch = CountDownLatch(1)
        nextResult = WhisperRunResult("Thanks for watching.", timedOut = false, exitCode = 0)
        repeat(3) { audio.pushFrame(100, 0.1f) }
        repeat(7) { audio.pushFrame(100, 0.001f) }
        assertTrue(latch.await(2, TimeUnit.SECONDS))
        assertTrue(events.any { it is SpeechBackendEvent.NoMatch })
        assertTrue(events.none { it is SpeechBackendEvent.Final })
    }
}
