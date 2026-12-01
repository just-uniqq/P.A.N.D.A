package com.jaswanth.panda

import com.jaswanth.panda.classifier.IntentClassifier
import com.jaswanth.panda.classifier.PandaPreprocessor
import com.jaswanth.panda.command.FileSystemPackSource
import com.jaswanth.panda.matcher.DoubleMetaphone
import com.jaswanth.panda.matcher.IndicTransliterator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CoreLogicTest {

    @Test
    fun `transliterator and preprocessor normalize Telugu and Hindi phrases`() {
        val romanTe = IndicTransliterator.toRoman("యూట్యూబ్")
        assertTrue(romanTe.isNotBlank())

        val stripped = PandaPreprocessor.stripFillers("please panda flashlight on")
        assertEquals("flashlight on", stripped)
    }

    @Test
    fun `double metaphone produces consistent phonetic key`() {
        val dm = DoubleMetaphone()
        assertEquals(dm.encode("phone").primary, dm.encode("fone").primary)
    }

    @Test
    fun `intent classifier trains and classifies offline`() {
        val classifier = IntentClassifier()
        classifier.train(
            mapOf(
                "volume_up" to listOf("volume up", "increase volume", "volume badhao"),
                "open_app" to listOf("open chrome", "launch youtube")
            )
        )
        val result = classifier.classify("increase volume please")
        assertEquals("volume_up", result.commandId)
        assertTrue(result.confidence > 0.3f)
    }

    @Test
    fun `filesystem pack source reads json pack files`() {
        val tempDir = File(System.getProperty("java.io.tmpdir"), "panda_core_test_${System.nanoTime()}")
        try {
            val packDir = File(tempDir, "packs/en").apply { mkdirs() }
            File(packDir, "commands_en.json").writeText("[]", Charsets.UTF_8)
            val source = FileSystemPackSource(tempDir)
            assertEquals(listOf("en"), source.listDirs("packs"))
            assertNotNull(source.readText("packs/en/commands_en.json"))
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
