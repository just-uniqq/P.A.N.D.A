package com.jaswanth.panda.windows

import com.jaswanth.panda.command.CommandPackSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class WhisperHintBuilderTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `en hint respects 220 char limit and puts important phrases first`() {
        val builder = WhisperHintBuilder()
        val hint = builder.buildHint("en")

        assertTrue(hint.isNotBlank())
        assertTrue("Expected hint length <= 220, got ${hint.length}", hint.length <= 220)

        val idxOpen = hint.indexOf("open app")
        val idxVolUp = hint.indexOf("volume up")
        val idxMute = hint.indexOf("mute")
        assertTrue(idxOpen >= 0)
        assertTrue(idxVolUp > idxOpen)
        assertTrue(idxMute > idxVolUp)
    }

    @Test
    fun `selectable packs en hi_hinglish and te_tenglish all build valid bounded hints`() {
        val builder = WhisperHintBuilder()
        for (pack in listOf("en", "hi_hinglish", "te_tenglish")) {
            val hint = builder.buildHint(pack)
            assertTrue("Hint for $pack should be non-blank", hint.isNotBlank())
            assertTrue("Hint for $pack exceeded 220 chars: ${hint.length}", hint.length <= 220)
        }
        assertTrue(builder.buildHint("hi_hinglish").contains("kholo"))
        assertTrue(builder.buildHint("te_tenglish").contains("open chey"))
    }

    @Test
    fun `skips duplicate phrases case-insensitively`() {
        val fakeSource = object : CommandPackSource {
            override fun readText(relativePath: String): String {
                return """
                    [
                      {"id": "win_mute", "phrases": ["mute", "Mute", "mute audio"]},
                      {"id": "win_open_app", "phrases": ["open {arg}", "OPEN {arg}", "launch {arg}"]},
                      {"id": "win_screenshot", "phrases": ["screenshot", "Screenshot"]}
                    ]
                """.trimIndent()
            }

            override fun listDirs(relativePath: String): List<String> = emptyList()
        }

        val hint = WhisperHintBuilder(fakeSource).buildHint("en")
        val parts = hint.split(",").map { it.trim().lowercase() }
        assertEquals(parts.distinct().size, parts.size)
        // win_open_app has higher priority than win_mute and win_screenshot
        assertTrue(hint.startsWith("open app"))
    }

    @Test
    fun `missing pack returns safe default hint`() {
        val builder = WhisperHintBuilder()
        assertEquals(WhisperHintBuilder.DEFAULT_HINT, builder.buildHint("non_existent_pack"))

        val emptySource = object : CommandPackSource {
            override fun readText(relativePath: String): String? = null
            override fun listDirs(relativePath: String): List<String> = emptyList()
        }
        assertEquals(WhisperHintBuilder.DEFAULT_HINT, WhisperHintBuilder(emptySource).buildHint("en"))
    }

    @Test
    fun `whisper speech backend passes built pack hint to cli runner`() {
        val root = tempFolder.newFolder("proj")
        val whisperDir = File(root, "desktop-windows/tools/whisper").apply { mkdirs() }
        File(whisperDir, "whisper-cli.exe").writeText("exe")
        File(whisperDir, "ggml-base.en.bin").writeText("bin")

        var frameCb: ((ByteArray, Float) -> Unit)? = null
        val audio = object : WhisperAudioSource {
            override fun start(onAudioFrame: (bytes: ByteArray, rmsLevel: Float) -> Unit, onError: (String) -> Unit) {
                frameCb = onAudioFrame
            }
            override fun stop() {}
        }

        var capturedPrompt = ""
        val latch = CountDownLatch(1)
        val runner = object : WhisperCliRunner {
            override fun run(
                exeFile: File,
                modelFile: File,
                wavFile: File,
                promptHint: String,
                timeoutMs: Long
            ): WhisperRunResult {
                capturedPrompt = promptHint
                latch.countDown()
                return WhisperRunResult("volume badhao", timedOut = false, exitCode = 0)
            }
        }

        val backend = WhisperSpeechBackend(
            audioSource = audio,
            cliRunner = runner,
            baseDir = root
        )
        backend.currentPack = "hi_hinglish"
        backend.start { }

        repeat(12) { frameCb?.invoke(ByteArray(3200), 0.001f) }
        repeat(3) { frameCb?.invoke(ByteArray(3200), 0.1f) }
        repeat(9) { frameCb?.invoke(ByteArray(3200), 0.001f) }

        assertTrue(latch.await(2, TimeUnit.SECONDS))
        assertTrue(capturedPrompt.isNotBlank())
        assertTrue(capturedPrompt.length <= 220)
        assertTrue(capturedPrompt.contains("kholo"))
    }

    @Test
    fun `guaranteed phrases are present in order across en hi_hinglish and te_tenglish within 220 chars`() {
        val builder = WhisperHintBuilder()
        val guaranteed = listOf(
            "open notepad",
            "open chrome",
            "open calculator",
            "volume up",
            "volume down",
            "mute",
            "lock screen",
            "screenshot"
        )

        for (pack in listOf("en", "hi_hinglish", "te_tenglish")) {
            val hint = builder.buildHint(pack)
            assertTrue("Hint for $pack exceeded 220 chars: ${hint.length}", hint.length <= 220)
            var prevIdx = -1
            for (phrase in guaranteed) {
                val idx = hint.indexOf(phrase)
                assertTrue("Pack '$pack' missing guaranteed phrase '$phrase' in: $hint", idx >= 0)
                assertTrue("Pack '$pack' phrase '$phrase' out of order in: $hint", idx > prevIdx)
                prevIdx = idx
            }
        }
    }
}
