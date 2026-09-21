package com.jaswanth.panda.debug

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import com.jaswanth.panda.speech.AudioConstants
import com.jaswanth.panda.speech.GrammarManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import java.io.ByteArrayOutputStream
import java.io.File

data class SpeechLabResult(
    val usGrammarOn: String,
    val usGrammarOff: String,
    val inGrammarOn: String,
    val inGrammarOff: String
)

object SpeechLab {

    @SuppressLint("MissingPermission")
    suspend fun recordAndEvaluate(
        context: Context,
        onStatusUpdate: (String) -> Unit
    ): SpeechLabResult = withContext(Dispatchers.IO) {
        onStatusUpdate("Recording 4s test clip...")

        val bufferSize = AudioRecord.getMinBufferSize(
            AudioConstants.SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        val record = AudioRecord(
            AudioConstants.AUDIO_SOURCE,
            AudioConstants.SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            bufferSize
        )

        val audioStream = ByteArrayOutputStream()
        val readBuffer = ByteArray(bufferSize)
        val targetBytes = AudioConstants.SAMPLE_RATE * 2 * 4 // 4 seconds of 16-bit 16kHz mono

        try {
            record.startRecording()
            var totalRead = 0
            while (totalRead < targetBytes) {
                val toRead = (targetBytes - totalRead).coerceAtMost(readBuffer.size)
                val read = record.read(readBuffer, 0, toRead)
                if (read > 0) {
                    audioStream.write(readBuffer, 0, read)
                    totalRead += read
                }
            }
        } finally {
            try {
                record.stop()
                record.release()
            } catch (_: Exception) {
            }
        }

        val audioBytes = audioStream.toByteArray()
        audioStream.close()

        onStatusUpdate("Evaluating variants offline...")

        // 1. Prepare models
        val usDir = ensureModelCopied(context, "model-en-us")
        val inDir = ensureModelCopied(context, "model-en-in")

        val usGrammar = GrammarManager.buildGrammar(context, usDir, includeInstalledApps = true).grammarJson
        val inGrammar = GrammarManager.buildGrammar(context, inDir, includeInstalledApps = true).grammarJson

        // Evaluate US model
        val usModel = Model(usDir.absolutePath)
        val usGrmOn = runInference(usModel, audioBytes, usGrammar)
        val usGrmOff = runInference(usModel, audioBytes, null)
        usModel.close()

        // Evaluate Indian model
        val inModel = Model(inDir.absolutePath)
        val inGrmOn = runInference(inModel, audioBytes, inGrammar)
        val inGrmOff = runInference(inModel, audioBytes, null)
        inModel.close()

        // Zero trace: memory buffer is immediately released / garbage collected
        SpeechLabResult(
            usGrammarOn = usGrmOn,
            usGrammarOff = usGrmOff,
            inGrammarOn = inGrmOn,
            inGrammarOff = inGrmOff
        )
    }

    private fun runInference(model: Model, audioBytes: ByteArray, grammarJson: String?): String {
        val recognizer = if (!grammarJson.isNullOrBlank()) {
            Recognizer(model, AudioConstants.SAMPLE_RATE_FLOAT, grammarJson)
        } else {
            Recognizer(model, AudioConstants.SAMPLE_RATE_FLOAT)
        }

        val chunkSize = 4096
        var offset = 0
        while (offset < audioBytes.size) {
            val length = (audioBytes.size - offset).coerceAtMost(chunkSize)
            recognizer.acceptWaveForm(audioBytes.copyOfRange(offset, offset + length), length)
            offset += length
        }

        val finalJson = recognizer.finalResult
        recognizer.close()

        return try {
            JSONObject(finalJson).optString("text", "").trim()
        } catch (_: Exception) {
            ""
        }
    }

    private fun ensureModelCopied(context: Context, assetPath: String): File {
        val target = File(context.filesDir, "vosk-$assetPath")
        if (!target.exists()) {
            target.mkdirs()
            copyAssetsRecursively(context, assetPath, target)
        }
        return target
    }

    private fun copyAssetsRecursively(context: Context, assetPath: String, targetDir: File) {
        val list = context.assets.list(assetPath) ?: return
        for (item in list) {
            val fullPath = if (assetPath.isEmpty()) item else "$assetPath/$item"
            val subList = context.assets.list(fullPath)
            val destFile = File(targetDir, item)
            if (!subList.isNullOrEmpty()) {
                if (!destFile.exists()) destFile.mkdirs()
                copyAssetsRecursively(context, fullPath, destFile)
            } else {
                if (!destFile.exists() || destFile.length() == 0L) {
                    context.assets.open(fullPath).use { input ->
                        destFile.outputStream().use { output ->
                            input.copyTo(output)
                        }
                    }
                }
            }
        }
    }
}
