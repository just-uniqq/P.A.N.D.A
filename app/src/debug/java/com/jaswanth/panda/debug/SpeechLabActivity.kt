package com.jaswanth.panda.debug

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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
import com.jaswanth.panda.R
import kotlinx.coroutines.launch

class SpeechLabActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    SpeechLabScreen(onClose = { finish() })
                }
            }
        }
    }

    @Composable
    private fun SpeechLabScreen(onClose: () -> Unit) {
        val scope = rememberCoroutineScope()
        var status by remember { mutableStateOf<String?>(null) }
        var isProcessing by remember { mutableStateOf(false) }
        var result by remember { mutableStateOf<SpeechLabResult?>(null) }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.debug_speech_lab_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                OutlinedButton(onClick = onClose) {
                    Text(text = stringResource(R.string.close))
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = stringResource(R.string.debug_speech_lab_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(20.dp))

            Button(
                onClick = {
                    if (isProcessing) return@Button
                    isProcessing = true
                    result = null
                    scope.launch {
                        try {
                            val res = SpeechLab.recordAndEvaluate(this@SpeechLabActivity) { update ->
                                status = update
                            }
                            result = res
                        } catch (e: Exception) {
                            status = "Error: ${e.message}"
                        } finally {
                            isProcessing = false
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !isProcessing
            ) {
                if (isProcessing) {
                    CircularProgressIndicator(
                        color = Color.White,
                        modifier = Modifier.height(20.dp)
                    )
                    Spacer(modifier = Modifier.padding(start = 8.dp))
                    Text(text = status ?: stringResource(R.string.speech_lab_evaluating_status))
                } else {
                    Text(text = stringResource(R.string.speech_lab_record_button))
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            result?.let { r ->
                Text(
                    text = "Evaluation Results (Side-by-Side):",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(12.dp))

                ResultCard(
                    title = stringResource(R.string.speech_lab_col_us_grm_on),
                    text = r.usGrammarOn.ifBlank { "(no speech / [unk])" },
                    color = Color(0xFFE8F5E9)
                )

                Spacer(modifier = Modifier.height(8.dp))

                ResultCard(
                    title = stringResource(R.string.speech_lab_col_us_grm_off),
                    text = r.usGrammarOff.ifBlank { "(no speech / [unk])" },
                    color = Color(0xFFEDE7F6)
                )

                Spacer(modifier = Modifier.height(8.dp))

                ResultCard(
                    title = stringResource(R.string.speech_lab_col_in_grm_on),
                    text = r.inGrammarOn.ifBlank { "(no speech / [unk])" },
                    color = Color(0xFFE0F7FA)
                )

                Spacer(modifier = Modifier.height(8.dp))

                ResultCard(
                    title = stringResource(R.string.speech_lab_col_in_grm_off),
                    text = r.inGrammarOff.ifBlank { "(no speech / [unk])" },
                    color = Color(0xFFFFF3E0)
                )
            }
        }
    }

    @Composable
    private fun ResultCard(title: String, text: String, color: Color) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = color)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF263238)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF1B1B1B)
                )
            }
        }
    }
}
