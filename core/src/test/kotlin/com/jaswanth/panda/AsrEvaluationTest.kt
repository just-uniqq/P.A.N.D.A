package com.jaswanth.panda

import com.jaswanth.panda.speech.AsrEvaluator
import com.jaswanth.panda.speech.AsrLanguage
import com.jaswanth.panda.speech.DecodingMode
import com.jaswanth.panda.speech.ScriptType
import com.jaswanth.panda.speech.TranscriptOutput
import com.jaswanth.panda.speech.VoiceRecognitionEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AsrEvaluationTest {

    private class FakeOfflineAsrAdapter : VoiceRecognitionEngine {
        override val engineName: String = "fake-offline-asr"
        private var language: AsrLanguage = AsrLanguage.ENGLISH_IN
        private var decodingMode: DecodingMode = DecodingMode.CONSTRAINED_GRAMMAR
        private var callback: ((TranscriptOutput) -> Unit)? = null
        private var fedBytes = 0

        override fun isOfflineReady(): Boolean = true
        override fun setLanguage(language: AsrLanguage) { this.language = language }
        override fun setDecodingMode(mode: DecodingMode) { this.decodingMode = mode }

        override fun startSession(onTranscript: (TranscriptOutput) -> Unit, onError: (String) -> Unit) {
            callback = onTranscript
            fedBytes = 0
        }

        override fun feedPcm16kMono(pcmBytes: ByteArray, length: Int) {
            fedBytes += length
        }

        override fun stopSession() {
            if (fedBytes > 0) {
                val text = when {
                    language == AsrLanguage.TENGLISH_ROMAN && decodingMode == DecodingMode.CONSTRAINED_GRAMMAR -> "[unk]"
                    language == AsrLanguage.TENGLISH_ROMAN -> "torch on chey"
                    language == AsrLanguage.HINDI_DEVANAGARI -> "टॉर्च ऑन करो"
                    language == AsrLanguage.TELUGU_NATIVE -> "టార్చ్ ఆన్ చెయ్యి"
                    else -> "flashlight on"
                }
                callback?.invoke(TranscriptOutput(text, language, language.defaultScript, isFinal = true))
            }
            callback = null
        }

        override fun release() { callback = null }
    }

    @Test
    fun `language and script types remain distinct`() {
        assertEquals(ScriptType.LATIN, AsrLanguage.ENGLISH_IN.defaultScript)
        assertEquals(ScriptType.DEVANAGARI, AsrLanguage.HINDI_DEVANAGARI.defaultScript)
        assertEquals(ScriptType.TELUGU, AsrLanguage.TELUGU_NATIVE.defaultScript)
        assertEquals(ScriptType.LATIN_CODE_MIXED, AsrLanguage.TENGLISH_ROMAN.defaultScript)
        assertNotEquals(AsrLanguage.TELUGU_NATIVE, AsrLanguage.TENGLISH_ROMAN)
    }

    @Test
    fun `constrained vs unconstrained decoding preserves code-mixed Tenglish in unconstrained mode`() {
        val adapter = FakeOfflineAsrAdapter()
        val outputs = mutableListOf<TranscriptOutput>()
        adapter.setLanguage(AsrLanguage.TENGLISH_ROMAN)

        adapter.setDecodingMode(DecodingMode.CONSTRAINED_GRAMMAR)
        adapter.startSession({ outputs.add(it) }, {})
        adapter.feedPcm16kMono(ByteArray(3200))
        adapter.stopSession()

        adapter.setDecodingMode(DecodingMode.UNCONSTRAINED)
        adapter.startSession({ outputs.add(it) }, {})
        adapter.feedPcm16kMono(ByteArray(3200))
        adapter.stopSession()

        assertEquals("[unk]", outputs[0].text)
        assertEquals("torch on chey", outputs[1].text)
        assertEquals(ScriptType.LATIN_CODE_MIXED, outputs[1].script)
    }

    @Test
    fun `asr evaluator separates WER CER and command intent accuracy per language`() {
        val samples = listOf(
            AsrEvaluator.EvalSample("spk_1", AsrLanguage.ENGLISH_IN, "flashlight on", "flash light on", "FLASHLIGHT_ON", "FLASHLIGHT_ON"),
            AsrEvaluator.EvalSample("spk_2", AsrLanguage.TENGLISH_ROMAN, "volume penchu", "volume penchu", "VOLUME_UP", "VOLUME_UP"),
            AsrEvaluator.EvalSample("spk_3", AsrLanguage.HINDI_DEVANAGARI, "वॉल्यूम बढ़ाओ", "वॉल्यूम बढ़ाओ", "VOLUME_UP", "VOLUME_UP")
        )
        val report = AsrEvaluator.evaluate(samples)

        assertEquals(3, report.totalSamples)
        assertEquals(1.0, report.overallIntentAccuracy, 0.001)
        assertTrue(report.overallWer > 0.0)
        assertEquals(0.0, report.perLanguage[AsrLanguage.TENGLISH_ROMAN]!!.wer, 0.001)
        assertFalse(AsrEvaluator.hasSpeakerLeakage(setOf("spk_train_1"), setOf("spk_1", "spk_2", "spk_3")))
    }
}
