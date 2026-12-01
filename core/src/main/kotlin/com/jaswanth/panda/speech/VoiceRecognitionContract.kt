package com.jaswanth.panda.speech

/**
 * Explicit script taxonomy so native scripts and Romanized code-mixed outputs
 * are never silently conflated.
 */
enum class ScriptType {
    LATIN,
    DEVANAGARI,
    TELUGU,
    LATIN_CODE_MIXED
}

/**
 * Explicit ASR language/dialect routing targets for P.A.N.D.A.
 */
enum class AsrLanguage(val code: String, val defaultScript: ScriptType) {
    ENGLISH_IN("en-in", ScriptType.LATIN),
    ENGLISH_US("en-us", ScriptType.LATIN),
    HINDI_DEVANAGARI("hi", ScriptType.DEVANAGARI),
    TELUGU_NATIVE("te", ScriptType.TELUGU),
    TENGLISH_ROMAN("te-tenglish", ScriptType.LATIN_CODE_MIXED),
    HINGLISH_ROMAN("hi-hinglish", ScriptType.LATIN_CODE_MIXED);

    companion object {
        fun fromCode(code: String): AsrLanguage {
            return entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: ENGLISH_IN
        }
    }
}

enum class DecodingMode {
    CONSTRAINED_GRAMMAR,
    UNCONSTRAINED
}

data class TranscriptOutput(
    val text: String,
    val language: AsrLanguage,
    val script: ScriptType = language.defaultScript,
    val isFinal: Boolean,
    val confidence: Float? = null
)

/**
 * Platform-agnostic offline voice recognition contract shared by Android and Windows adapters.
 * Audio input is strictly 16 kHz, 16-bit signed PCM, mono.
 */
interface VoiceRecognitionEngine {
    val engineName: String
    fun isOfflineReady(): Boolean
    fun setLanguage(language: AsrLanguage)
    fun setDecodingMode(mode: DecodingMode)
    fun startSession(onTranscript: (TranscriptOutput) -> Unit, onError: (String) -> Unit)
    fun feedPcm16kMono(pcmBytes: ByteArray, length: Int = pcmBytes.size)
    fun stopSession()
    fun release()
}
