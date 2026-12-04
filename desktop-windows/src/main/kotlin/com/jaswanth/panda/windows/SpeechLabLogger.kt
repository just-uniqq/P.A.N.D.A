package com.jaswanth.panda.windows

import org.json.JSONObject
import java.io.File
import java.time.Instant

/**
 * Appends one JSONL entry per voice turn to logs/speech_lab.jsonl.
 * Never stores audio samples.
 */
class SpeechLabLogger(
    private val baseDir: File = File(System.getProperty("user.dir") ?: "."),
    private val timestampProvider: () -> String = { Instant.now().toString() }
) {
    val logFile: File
        get() = File(File(baseDir, "logs"), "speech_lab.jsonl")

    @Synchronized
    fun logTurn(
        rawText: String,
        matchedCommandId: String?,
        clipMs: Long,
        whisperMs: Long
    ) {
        try {
            val file = logFile
            file.parentFile?.mkdirs()
            val entry = JSONObject().apply {
                put("timestamp", timestampProvider())
                put("raw_text", rawText)
                put("matched_command", matchedCommandId?.takeIf { it.isNotBlank() } ?: "none")
                put("clip_ms", clipMs.coerceAtLeast(0L))
                put("whisper_ms", whisperMs.coerceAtLeast(0L))
            }
            file.appendText(entry.toString() + "\n", Charsets.UTF_8)
        } catch (_: Exception) {
        }
    }
}
