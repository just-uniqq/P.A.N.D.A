package com.jaswanth.panda.privacy

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ActivityLogEntry(
    val id: String,
    val timestamp: String,
    val actionName: String,
    val details: String
)

data class PermissionDetail(
    val permission: String,
    val title: String,
    val purpose: String
)

class PrivacyManager(private val context: Context) {

    private val prefs = context.getSharedPreferences("panda_privacy_prefs", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_IS_PAUSED = "is_logging_paused"
        private const val KEY_ACTIVITY_LOG = "activity_log_json"
        private const val MAX_LOG_ENTRIES = 50
    }

    var isPaused: Boolean
        get() = prefs.getBoolean(KEY_IS_PAUSED, false)
        set(value) = prefs.edit().putBoolean(KEY_IS_PAUSED, value).apply()

    fun logCommandExecution(actionName: String, details: String) {
        if (isPaused) return
        val currentLogs = getActivityLogs().toMutableList()
        val timeStr = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
        val newEntry = ActivityLogEntry(
            id = System.currentTimeMillis().toString(),
            timestamp = timeStr,
            actionName = actionName,
            details = details
        )
        currentLogs.add(0, newEntry)
        if (currentLogs.size > MAX_LOG_ENTRIES) {
            currentLogs.removeAt(currentLogs.size - 1)
        }
        saveLogs(currentLogs)
    }

    fun getActivityLogs(): List<ActivityLogEntry> {
        val jsonStr = prefs.getString(KEY_ACTIVITY_LOG, null) ?: return emptyList()
        return try {
            val arr = JSONArray(jsonStr)
            val list = mutableListOf<ActivityLogEntry>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(
                    ActivityLogEntry(
                        id = obj.getString("id"),
                        timestamp = obj.getString("timestamp"),
                        actionName = obj.getString("action"),
                        details = obj.optString("details", "")
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun clearAllLogs() {
        prefs.edit().remove(KEY_ACTIVITY_LOG).apply()
    }

    private fun saveLogs(list: List<ActivityLogEntry>) {
        val arr = JSONArray()
        for (item in list) {
            val obj = JSONObject().apply {
                put("id", item.id)
                put("timestamp", item.timestamp)
                put("action", item.actionName)
                put("details", item.details)
            }
            arr.put(obj)
        }
        prefs.edit().putString(KEY_ACTIVITY_LOG, arr.toString()).apply()
    }

    fun getDeclaredPermissions(): List<PermissionDetail> {
        return listOf(
            PermissionDetail(
                permission = "android.permission.RECORD_AUDIO",
                title = "Microphone",
                purpose = "Processes offline voice recognition strictly in RAM. Audio is never saved to storage or transmitted."
            ),
            PermissionDetail(
                permission = "android.permission.VIBRATE",
                title = "Vibration",
                purpose = "Provides tactile confirmation when wake word is detected or commands finish executing."
            ),
            PermissionDetail(
                permission = "com.android.alarm.permission.SET_ALARM",
                title = "Set Alarm / Timers",
                purpose = "Allows the voice command 'timer <duration>' to schedule on-device clock alerts."
            ),
            PermissionDetail(
                permission = "android.permission.FOREGROUND_SERVICE",
                title = "Foreground Service",
                purpose = "Maintains persistent offline wake word listening without being terminated by OS power management."
            ),
            PermissionDetail(
                permission = "android.permission.FOREGROUND_SERVICE_MICROPHONE",
                title = "Microphone Service",
                purpose = "Android 14+ requirement for foreground services accessing microphone hardware offline."
            ),
            PermissionDetail(
                permission = "android.permission.POST_NOTIFICATIONS",
                title = "Notifications",
                purpose = "Displays the mandatory foreground service notification with instant 'Stop' action."
            ),
            PermissionDetail(
                permission = "BIND_ACCESSIBILITY_SERVICE",
                title = "Accessibility Automation",
                purpose = "Navigates system App Info and triggers cache clearing. No window or keyboard data is recorded or stored."
            ),
            PermissionDetail(
                permission = "android.permission.SYSTEM_ALERT_WINDOW",
                title = "Display Over Other Apps",
                purpose = "Displays the animated offline panda face above the navigation bar during active sessions. Touches pass through completely."
            ),
            PermissionDetail(
                permission = "android.permission.WAKE_LOCK",
                title = "Wake Lock",
                purpose = "Prevents CPU sleep when screen is turned off so offline wake word detection can continue listening."
            )
        )
    }

    fun getStoredDataDescription(): List<Pair<String, String>> {
        return listOf(
            "User Preferences" to "Language pack selection, active speech model, and restricted grammar toggle.",
            "Execution Audit Log" to "Sanitized action timestamps (e.g., 'FLASHLIGHT_ON', 'CLEAR_CACHE'). Zero audio data, zero speech text.",
            "Taught Macros" to "Stored locally in app private sandbox, encrypted using hardware-backed Android KeyStore AES-256-GCM.",
            "Zero Cloud Sync" to "No backups, no cloud extraction, no telemetry endpoints, no crash reporters."
        )
    }
}
