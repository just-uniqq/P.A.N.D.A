package com.jaswanth.panda.windows

import org.json.JSONObject
import java.io.File
import java.time.Instant
import java.util.concurrent.atomic.AtomicLong

/**
 * Appends one JSONL entry per voice turn to <project-root>/logs/speech_lab.jsonl,
 * and optionally saves the last 5 audio clips to <project-root>/logs/clips/ when enabled.
 */
class SpeechLabLogger(
    private val baseDir: File = resolveProjectRoot(),
    private val timestampProvider: () -> String = { Instant.now().toString() }
) {
    companion object {
        const val MAX_SAVED_CLIPS = 5

        fun resolveProjectRoot(startDir: File = File(System.getProperty("user.dir") ?: ".")): File {
            var dir: File? = startDir.absoluteFile
            while (dir != null) {
                if (File(dir, "settings.gradle.kts").isFile) {
                    return dir
                }
                dir = dir.parentFile
            }
            return startDir
        }
    }

    @Volatile
    var keepLastClips: Boolean = false

    private val clipCounter = AtomicLong(0L)

    val logsDir: File
        get() = File(baseDir, "logs")

    val logFile: File
        get() = File(logsDir, "speech_lab.jsonl")

    val clipsDir: File
        get() = File(logsDir, "clips")

    @Synchronized
    fun logTurn(
        rawText: String,
        matchedCommandId: String?,
        clipMs: Long,
        whisperMs: Long,
        model: String = "unknown",
        peakLevel: Float = 0f,
        noiseFloor: Float = 0f,
        threshold: Float = 0f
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
                put("model", model.ifBlank { "unknown" })
                put("peak_level", peakLevel.toDouble())
                put("noise_floor", noiseFloor.toDouble())
                put("threshold", threshold.toDouble())
            }
            file.appendText(entry.toString() + "\n", Charsets.UTF_8)
        } catch (_: Exception) {
        }
    }

    @Synchronized
    fun saveClipIfEnabled(pcmBytes: ByteArray) {
        if (!keepLastClips || pcmBytes.isEmpty()) return
        try {
            val dir = clipsDir
            dir.mkdirs()
            val seq = clipCounter.incrementAndGet()
            val clipFile = File(dir, "clip_${System.currentTimeMillis()}_${seq}.wav")
            WhisperWavWriter.writePcm16kMonoWav(pcmBytes, clipFile)

            val existing = dir.listFiles { f -> f.isFile && f.name.endsWith(".wav") }
                ?.sortedWith(compareBy<File> { it.lastModified() }.thenBy { it.name })
                ?: return
            val toDelete = existing.size - MAX_SAVED_CLIPS
            for (i in 0 until toDelete.coerceAtLeast(0)) {
                existing[i].delete()
            }
        } catch (_: Exception) {
        }
    }
}
