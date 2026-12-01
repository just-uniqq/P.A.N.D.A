package com.jaswanth.panda

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.media.AudioRecord
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.jaswanth.panda.speech.AudioConstants
import com.jaswanth.panda.speech.GrammarManager
import com.jaswanth.panda.ui.theme.PandaEmberTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import java.io.ByteArrayOutputStream
import java.io.File

class SpeechLabActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            PandaEmberTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    SpeechLabScreen(onClose = { finish() })
                }
            }
        }
    }
}

enum class LabRecordingState {
    IDLE,
    RECORDING,
    EVALUATING,
    DONE
}

@Composable
fun SpeechLabScreen(onClose: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    var state by remember { mutableStateOf(LabRecordingState.IDLE) }
    var usGrammarOnResult by remember { mutableStateOf("") }
    var usGrammarOffResult by remember { mutableStateOf("") }
    var inGrammarOnResult by remember { mutableStateOf("") }
    var inGrammarOffResult by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun copyModelAsset(assetPath: String, targetDir: File) {
        if (!targetDir.exists()) {
            targetDir.mkdirs()
            val list = context.assets.list(assetPath) ?: emptyArray()
            for (item in list) {
                val subAsset = "$assetPath/$item"
                val subTarget = File(targetDir, item)
                val subList = context.assets.list(subAsset)
                if (subList != null && subList.isNotEmpty()) {
                    copyModelAsset(subAsset, subTarget)
                } else {
                    context.assets.open(subAsset).use { input ->
                        subTarget.outputStream().use { output ->
                            input.copyTo(output)
                        }
                    }
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun recordAndEvaluate() {
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasPermission) {
            errorMessage = "Record audio permission required"
            return
        }

        coroutineScope.launch {
            state = LabRecordingState.RECORDING
            errorMessage = null

            // 1. Record 4 seconds of PCM in memory only (never written to disk)
            val pcmBytes = withContext(Dispatchers.IO) {
                val sampleRate = AudioConstants.SAMPLE_RATE
                val bufferSize = AudioRecord.getMinBufferSize(
                    sampleRate,
                    AudioConstants.CHANNEL_CONFIG,
                    AudioConstants.AUDIO_FORMAT
                ).coerceAtLeast(3200)

                val recorder = AudioRecord(
                    AudioConstants.AUDIO_SOURCE,
                    sampleRate,
                    AudioConstants.CHANNEL_CONFIG,
                    AudioConstants.AUDIO_FORMAT,
                    bufferSize
                )

                val outStream = ByteArrayOutputStream()
                val readBuffer = ByteArray(bufferSize)
                val totalBytesToRead = sampleRate * 2 * 4 // 4 seconds of 16-bit 16kHz mono = 128,000 bytes

                try {
                    recorder.startRecording()
                    var bytesReadTotal = 0
                    while (bytesReadTotal < totalBytesToRead) {
                        val read = recorder.read(readBuffer, 0, minOf(readBuffer.size, totalBytesToRead - bytesReadTotal))
                        if (read > 0) {
                            outStream.write(readBuffer, 0, read)
                            bytesReadTotal += read
                        }
                    }
                } catch (e: Exception) {
                    null
                } finally {
                    try {
                        recorder.stop()
                        recorder.release()
                    } catch (_: Exception) {}
                }

                outStream.toByteArray()
            }

            if (pcmBytes == null || pcmBytes.isEmpty()) {
                state = LabRecordingState.IDLE
                errorMessage = "Audio capture failed"
                return@launch
            }

            state = LabRecordingState.EVALUATING

            // 2. Offline evaluation across 4 combinations
            val (usOn, usOff, inOn, inOff) = withContext(Dispatchers.IO) {
                fun decodePcm(modelPath: String, useGrammar: Boolean): String {
                    return try {
                        val targetDir = File(context.filesDir, "vosk-$modelPath")
                        copyModelAsset(modelPath, targetDir)
                        val model = Model(targetDir.absolutePath)
                        val grammarRes = if (useGrammar) {
                            GrammarManager.buildGrammar(context, targetDir, includeInstalledApps = true).grammarJson
                        } else null

                        val recognizer = if (grammarRes != null) {
                            Recognizer(model, AudioConstants.SAMPLE_RATE_FLOAT, grammarRes)
                        } else {
                            Recognizer(model, AudioConstants.SAMPLE_RATE_FLOAT)
                        }

                        recognizer.acceptWaveForm(pcmBytes, pcmBytes.size)
                        val resJson = JSONObject(recognizer.finalResult)
                        val text = resJson.optString("text", "")
                        recognizer.close()
                        model.close()
                        text.ifBlank { "[no speech detected]" }
                    } catch (e: Exception) {
                        "[error: ${e.message}]"
                    }
                }

                val usGrmOn = decodePcm("model-en-us", useGrammar = true)
                val usGrmOff = decodePcm("model-en-us", useGrammar = false)
                val inGrmOn = decodePcm("model-en-in", useGrammar = true)
                val inGrmOff = decodePcm("model-en-in", useGrammar = false)

                listOf(usGrmOn, usGrmOff, inGrmOn, inGrmOff)
            }

            // In-memory buffer pcmBytes falls out of scope here and is garbage collected
            usGrammarOnResult = usOn
            usGrammarOffResult = usOff
            inGrammarOnResult = inOn
            inGrammarOffResult = inOff
            state = LabRecordingState.DONE
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.debug_speech_lab_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(R.string.debug_speech_lab_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            OutlinedButton(onClick = onClose) {
                Text(text = stringResource(R.string.close))
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = { recordAndEvaluate() },
            enabled = state == LabRecordingState.IDLE || state == LabRecordingState.DONE,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(text = stringResource(R.string.speech_lab_record_button))
        }

        if (state == LabRecordingState.RECORDING) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.error)
                Text(
                    text = stringResource(R.string.speech_lab_recording_status),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }

        if (state == LabRecordingState.EVALUATING) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CircularProgressIndicator()
                Text(
                    text = stringResource(R.string.speech_lab_evaluating_status),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        errorMessage?.let { err ->
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Side-by-side / 4-variant results
        if (state == LabRecordingState.DONE) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    ResultRow(
                        title = stringResource(R.string.speech_lab_col_us_grm_on),
                        result = usGrammarOnResult,
                        badgeColor = Color(0xFF1E88E5)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    ResultRow(
                        title = stringResource(R.string.speech_lab_col_us_grm_off),
                        result = usGrammarOffResult,
                        badgeColor = Color(0xFF5E35B1)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    ResultRow(
                        title = stringResource(R.string.speech_lab_col_in_grm_on),
                        result = inGrammarOnResult,
                        badgeColor = Color(0xFF2E7D32)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    ResultRow(
                        title = stringResource(R.string.speech_lab_col_in_grm_off),
                        result = inGrammarOffResult,
                        badgeColor = Color(0xFFD84315)
                    )
                }
            }
        }
    }
}

@Composable
private fun ResultRow(title: String, result: String, badgeColor: Color) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.White.copy(alpha = 0.85f), RoundedCornerShape(8.dp))
            .padding(10.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = badgeColor
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "\"$result\"",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = Color.Black
        )
    }
}
