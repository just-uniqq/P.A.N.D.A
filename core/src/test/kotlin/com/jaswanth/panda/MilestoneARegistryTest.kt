package com.jaswanth.panda

import com.jaswanth.panda.command.DataManifestValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MilestoneARegistryTest {

    @Test
    fun `registry_v2 json loads and enforces platform separation`() {
        val registryStream = javaClass.classLoader.getResourceAsStream("registry_v2.json")!!
        val registry = DataManifestValidator.loadRegistry(registryStream.bufferedReader().readText())

        assertTrue(registry.containsKey("FLASHLIGHT_ON"))
        assertTrue(registry["FLASHLIGHT_ON"]!!.androidSupported)
        assertFalse(registry["FLASHLIGHT_ON"]!!.windowsSupported)
        assertTrue(registry["OPEN_TASK_MANAGER"]!!.windowsSupported)
        assertFalse(registry["OPEN_TASK_MANAGER"]!!.androidSupported)
    }

    @Test
    fun `paraphrases_v1 and audio_manifest_v1 pass schema validation`() {
        val registry = DataManifestValidator.loadRegistry(
            javaClass.classLoader.getResourceAsStream("registry_v2.json")!!.bufferedReader().readText()
        )
        val paraphrasesFile = File("../data/paraphrases/paraphrases_v1.json")
        if (paraphrasesFile.exists()) {
            val errors = DataManifestValidator.validateParaphrases(paraphrasesFile.readText(), registry)
            assertEquals(emptyList<String>(), errors)
        }
        val audioFile = File("../data/audio_manifest_v1.json")
        if (audioFile.exists()) {
            val errors = DataManifestValidator.validateAudioManifest(audioFile.readText(), registry)
            assertEquals(emptyList<String>(), errors)
        }
    }

    @Test
    fun `audio manifest validator rejects speaker leakage between train and test`() {
        val registry = DataManifestValidator.loadRegistry(
            javaClass.classLoader.getResourceAsStream("registry_v2.json")!!.bufferedReader().readText()
        )
        val leakyManifest = """
            {
              "entries": [
                {
                  "audio_ref": "a1.wav", "transcript": "flashlight on", "language": "en-in",
                  "script": "LATIN", "speaker_pseudonym": "spk_01", "speech_variety": "Indian English",
                  "operation_id": "FLASHLIGHT_ON", "arguments": {}, "source": "consented",
                  "license": "project", "consent_status": "signed", "split": "train"
                },
                {
                  "audio_ref": "a2.wav", "transcript": "light on", "language": "en-in",
                  "script": "LATIN", "speaker_pseudonym": "spk_01", "speech_variety": "Indian English",
                  "operation_id": "FLASHLIGHT_ON", "arguments": {}, "source": "consented",
                  "license": "project", "consent_status": "signed", "split": "test"
                }
              ]
            }
        """.trimIndent()

        val errors = DataManifestValidator.validateAudioManifest(leakyManifest, registry)
        assertTrue(errors.any { it.contains("Speaker leakage") })
    }
}
