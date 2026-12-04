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
    fun `energy vad prepends 500ms pre-roll ignores short burst and ends after 900ms silence`() {
        val vad = EnergyVadSegmenter()
        val preRollFrame = ByteArray(3200) { 1 }
        val quietPreRollFrame = ByteArray(3200) { 2 }
        val loudFrame = ByteArray(3200) { 3 }
        val silenceFrame = ByteArray(3200) { 4 }

        // Short burst (<150ms) stays in ring pre-roll without triggering
        assertNull(vad.feedFrame(preRollFrame, 0.1f))
        assertNull(vad.feedFrame(quietPreRollFrame, 0.001f))

        // 200ms loud (>=150ms hold) -> activates clip with 400ms accumulated pre-roll
        assertNull(vad.feedFrame(loudFrame, 0.1f))
        assertNull(vad.feedFrame(loudFrame, 0.1f))
        assertNull(vad.feedFrame(loudFrame, 0.1f))
        repeat(8) {
            assertNull(vad.feedFrame(silenceFrame, 0.001f)) // 800ms silence (< 900ms)
        }
        val clip = vad.feedFrame(silenceFrame, 0.001f) // 900ms silence -> emits
        assertNotNull(clip)
        assertEquals(14 * 3200, clip!!.size)
        assertEquals(1.toByte(), clip[0]) // pre-roll frame preserved at start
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
        repeat(9) { audio.pushFrame(100, 0.001f) }
        assertTrue(latch.await(2, TimeUnit.SECONDS))
        assertTrue(events.any { it is SpeechBackendEvent.Final && it.text == "open notepad" && it.confidence == 1.0f })
        assertFalse(runner.lastWavFile!!.exists())

        // Trigger timeout -> NoMatch and temp wav deleted
        events.clear()
        latch = CountDownLatch(1)
        nextResult = WhisperRunResult("", timedOut = true, exitCode = -1)
        repeat(3) { audio.pushFrame(100, 0.1f) }
        repeat(9) { audio.pushFrame(100, 0.001f) }
        assertTrue(latch.await(2, TimeUnit.SECONDS))
        assertTrue(events.any { it is SpeechBackendEvent.NoMatch })
        assertFalse(runner.lastWavFile!!.exists())

        // Trigger hallucination -> NoMatch
        events.clear()
        latch = CountDownLatch(1)
        nextResult = WhisperRunResult("Thanks for watching.", timedOut = false, exitCode = 0)
        repeat(3) { audio.pushFrame(100, 0.1f) }
        repeat(9) { audio.pushFrame(100, 0.001f) }
        assertTrue(latch.await(2, TimeUnit.SECONDS))
        assertTrue(events.any { it is SpeechBackendEvent.NoMatch })
        assertTrue(events.none { it is SpeechBackendEvent.Final })
    }

    @Test
    fun `cli args include greedy flags for small and base_en but omit them for large-v3-turbo`() {
        val exe = File("whisper-cli.exe")
        val wav = File("clip.wav")

        val smallArgs = ProcessWhisperCliRunner.buildCommandArgs(
            exe, File("ggml-small.bin"), wav, "open app", useFastGreedyFlags = WhisperModelOption.SMALL.useFastGreedyFlags
        )
        assertTrue(smallArgs.containsAll(listOf("-l", "en", "-t", "8", "-bs", "1", "-bo", "1", "--prompt", "open app")))

        val baseArgs = ProcessWhisperCliRunner.buildCommandArgs(
            exe, File("ggml-base.en.bin"), wav, "open app", useFastGreedyFlags = WhisperModelOption.BASE_EN.useFastGreedyFlags
        )
        assertTrue(baseArgs.containsAll(listOf("-l", "en", "-t", "8", "-bs", "1", "-bo", "1")))

        val largeArgs = ProcessWhisperCliRunner.buildCommandArgs(
            exe, File("ggml-large-v3-turbo-q5_0.bin"), wav, "open app", useFastGreedyFlags = WhisperModelOption.LARGE_V3_TURBO.useFastGreedyFlags
        )
        assertTrue(largeArgs.containsAll(listOf("-l", "en", "-t", "8", "--prompt", "open app")))
        assertFalse(largeArgs.contains("-bs"))
        assertFalse(largeArgs.contains("-bo"))
    }

    @Test
    fun `missing selected model falls back to base_en and cli error falls back to base_en`() {
        val root = createDummyTools() // has whisper-cli.exe + ggml-base.en.bin only (no ggml-small.bin)
        val audio = FakeAudioSource()
        val events = CopyOnWriteArrayList<SpeechBackendEvent>()
        val backend = WhisperSpeechBackend(
            audioSource = audio,
            cliRunner = FakeCliRunner { WhisperRunResult("open notepad", timedOut = false, exitCode = 0) },
            baseDir = root,
            initialModel = WhisperModelOption.SMALL
        )
        backend.start { events.add(it) }

        assertEquals(WhisperModelOption.BASE_EN, backend.activeModel)
        assertTrue(events.any {
            it is SpeechBackendEvent.ModelFallback &&
                it.fromModel == WhisperModelOption.SMALL &&
                it.toModel == WhisperModelOption.BASE_EN
        })

        // Now test CLI error on SMALL when ggml-small.bin IS present -> falls back to BASE_EN
        File(root, "desktop-windows/tools/whisper/ggml-small.bin").writeText("small")
        val events2 = CopyOnWriteArrayList<SpeechBackendEvent>()
        val latch = CountDownLatch(1)
        val runner2 = FakeCliRunner { WhisperRunResult("", timedOut = false, exitCode = 1, errorMessage = "bad model") }
        val backend2 = WhisperSpeechBackend(
            audioSource = audio,
            cliRunner = runner2,
            baseDir = root,
            initialModel = WhisperModelOption.SMALL
        )
        backend2.start {
            events2.add(it)
            if (it is SpeechBackendEvent.NoMatch) latch.countDown()
        }
        assertEquals(WhisperModelOption.SMALL, backend2.activeModel)

        repeat(3) { audio.pushFrame(100, 0.1f) }
        repeat(9) { audio.pushFrame(100, 0.001f) }
        assertTrue(latch.await(2, TimeUnit.SECONDS))
        assertEquals(WhisperModelOption.BASE_EN, backend2.activeModel)
        assertTrue(events2.any {
            it is SpeechBackendEvent.ModelFallback &&
                it.fromModel == WhisperModelOption.SMALL &&
                it.toModel == WhisperModelOption.BASE_EN
        })
    }

    @Test
    fun `speech with 400ms middle pause stays one clip and long clip is not cut at 900ms`() {
        val vad = EnergyVadSegmenter()
        val preRollMarker = ByteArray(3200) { 9 }
        val speechFrame = ByteArray(3200) { 5 }
        val silenceFrame = ByteArray(3200) { 0 }

        // 1s room noise calibration at 0.003 -> threshold = 0.009
        assertNull(vad.feedFrame(preRollMarker, 0.003f))
        repeat(9) { assertNull(vad.feedFrame(silenceFrame, 0.003f)) }
        assertEquals(0.009f, vad.currentThreshold, 0.0005f)

        // 500ms pre-roll test: push 3 silent frames then 2 loud frames -> 500ms pre-roll
        // Speak 600ms, pause 400ms, speak 1200ms -> must stay ONE clip (> 2000ms)
        repeat(6) { assertNull(vad.feedFrame(speechFrame, 0.05f)) }
        repeat(4) { assertNull(vad.feedFrame(silenceFrame, 0.002f)) } // 400ms pause in middle
        repeat(12) { assertNull(vad.feedFrame(speechFrame, 0.06f)) } // long speech continues past 900ms

        // 800ms silence does not end yet
        repeat(8) { assertNull(vad.feedFrame(silenceFrame, 0.002f)) }
        // 900ms silence ends the single combined clip
        val clip = vad.feedFrame(silenceFrame, 0.002f)
        assertNotNull(clip)
        assertTrue("Expected clip > 2000ms, got ${clip!!.size / 32}ms", clip.size > 2000 * 32)
        assertEquals(0.06f, vad.lastClipPeakLevel, 0.0001f)
    }

    @Test
    fun `default whisper model is base_en and small remains selectable`() {
        val root = createDummyTools()
        File(root, "desktop-windows/tools/whisper/ggml-small.bin").writeText("small")
        val defaultBackend = WhisperSpeechBackend(audioSource = FakeAudioSource(), baseDir = root)
        assertEquals(WhisperModelOption.BASE_EN, defaultBackend.activeModel)

        val smallBackend = WhisperSpeechBackend(
            audioSource = FakeAudioSource(),
            baseDir = root,
            initialModel = WhisperModelOption.SMALL
        )
        assertEquals(WhisperModelOption.SMALL, smallBackend.activeModel)
    }
}
