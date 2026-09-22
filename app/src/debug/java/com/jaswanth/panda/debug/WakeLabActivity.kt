package com.jaswanth.panda.debug

import android.content.Context
import android.content.Intent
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jaswanth.panda.R
import com.jaswanth.panda.service.WakeWordService

class WakeLabActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    WakeLabScreen(onClose = { finish() })
                }
            }
        }
    }

    @Composable
    private fun WakeLabScreen(onClose: () -> Unit) {
        val labData by WakeWordService.wakeLabData.collectAsState()
        val isServiceRunning by WakeWordService.isRunning.collectAsState()
        val prefs = getSharedPreferences("panda_prefs", Context.MODE_PRIVATE)
        val sensitivity = prefs.getString("wake_sensitivity", "medium") ?: "medium"
        val lastStopReasonPref = prefs.getString("last_stop_reason", "None recorded") ?: "None recorded"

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
                    text = stringResource(R.string.wake_lab_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                OutlinedButton(onClick = onClose) {
                    Text(text = stringResource(R.string.close))
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // State Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isServiceRunning) Color(0xFFE8F5E9) else Color(0xFFFFEBEE)
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = if (isServiceRunning) "SERVICE RUNNING (Foreground)" else "SERVICE STOPPED",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isServiceRunning) Color(0xFF1B5E20) else Color(0xFFB71C1C)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (labData.isCommandListening) "Listening for 6s command..." else "Listening for wake word 'panda'...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF37474F)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Telemetry Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFE3F2FD))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Detection Telemetry",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0D47A1)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "• ${stringResource(R.string.wake_lab_last_partial)}: \"${labData.lastPartialText}\"",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF1565C0)
                    )
                    Text(
                        text = String.format("• %s: %.2f (Threshold for '%s': %.2f)",
                            stringResource(R.string.wake_lab_last_conf),
                            labData.lastConfidence,
                            sensitivity,
                            when(sensitivity) { "low" -> 0.75; "high" -> 0.30; else -> 0.50 }
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF1565C0)
                    )
                    Text(
                        text = "• Near-Misses Count: ${labData.nearMissesCount}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF1565C0)
                    )
                    Text(
                        text = "• ${stringResource(R.string.wake_lab_last_stop_reason)}: ${if (labData.lastStopReason.isNotBlank()) labData.lastStopReason else lastStopReasonPref}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF1565C0)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Action: Simulate Wake
            Button(
                onClick = {
                    WakeWordService.simulateWake(this@WakeLabActivity)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(text = "Simulate 'Panda' Wake Word")
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Action: Toggle service
            if (isServiceRunning) {
                OutlinedButton(
                    onClick = {
                        WakeWordService.stop(this@WakeLabActivity)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(text = "Stop WakeWordService")
                }
            } else {
                Button(
                    onClick = {
                        WakeWordService.start(this@WakeLabActivity)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(text = "Start WakeWordService (Foreground)")
                }
            }
        }
    }
}
