package com.jaswanth.panda.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import com.jaswanth.panda.MainActivity
import com.jaswanth.panda.R
import com.jaswanth.panda.command.CommandExecutor
import com.jaswanth.panda.command.CommandParser
import com.jaswanth.panda.feedback.FeedbackManager
import com.jaswanth.panda.speech.AudioConstants
import com.jaswanth.panda.speech.GrammarManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.RecognitionListener
import org.vosk.android.SpeechService
import java.io.File

class WakeWordService : Service(), RecognitionListener {

    companion object {
        const val CHANNEL_ID = "panda_wake_word_channel"
        const val NOTIFICATION_ID = 1001

        const val ACTION_START = "com.jaswanth.panda.service.WAKE_WORD_START"
        const val ACTION_STOP = "com.jaswanth.panda.service.WAKE_WORD_STOP"
        const val ACTION_SIMULATE_WAKE = "com.jaswanth.panda.service.SIMULATE_WAKE"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun start(context: Context) {
            val intent = Intent(context, WakeWordService::class.java).apply {
                action = ACTION_START
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, WakeWordService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }

        fun simulateWake(context: Context) {
            val intent = Intent(context, WakeWordService::class.java).apply {
                action = ACTION_SIMULATE_WAKE
            }
            context.startService(intent)
        }
    }

    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val mainHandler = Handler(Looper.getMainLooper())

    private lateinit var feedbackManager: FeedbackManager
    private lateinit var commandParser: CommandParser
    private lateinit var commandExecutor: CommandExecutor

    private var model: Model? = null
    private var speechService: SpeechService? = null

    private var wakeGrammarJson: String = "[\"panda\", \"hey\", \"[unk]\"]"
    private var commandGrammarJson: String? = null

    private var isListeningForCommand = false
    private var lastWakeTriggerTime: Long = 0L
    private val cooldownMs = 2000L

    private var commandTimeoutJob: Job? = null
    private var commandSilenceJob: Job? = null
    private var lastCommandText: String = ""

    override fun onCreate() {
        super.onCreate()
        feedbackManager = FeedbackManager(this)
        commandParser = CommandParser(this)
        commandExecutor = CommandExecutor(this, feedbackManager)

        createNotificationChannel()
        loadWakeConfig()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_SIMULATE_WAKE -> {
                handleWakeWordTriggered()
                return START_STICKY
            }
        }

        startForegroundNotification()
        _isRunning.value = true

        initializeModelAndStartWakeListener()
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        _isRunning.value = false
        stopListening()
        model?.close()
        model = null
        feedbackManager.release()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_desc)
                setShowBadge(false)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    private fun startForegroundNotification(isCommandListening: Boolean = false) {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openAppPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, WakeWordService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_IMMUTABLE
        )

        val textRes = if (isCommandListening) R.string.notification_listening_command else R.string.notification_listening_wake

        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(getString(textRes))
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentIntent(openAppPendingIntent)
            .setOngoing(true)
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                getString(R.string.notification_stop),
                stopPendingIntent
            )
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun loadWakeConfig() {
        try {
            val jsonStr = assets.open("wake_phrases.json").bufferedReader().use { it.readText() }
            val root = JSONObject(jsonStr)
            val grammarArr = root.optJSONArray("grammar")
            if (grammarArr != null) {
                wakeGrammarJson = grammarArr.toString()
            }
        } catch (_: Exception) {
            wakeGrammarJson = "[\"panda\", \"hey\", \"[unk]\"]"
        }
    }

    private fun initializeModelAndStartWakeListener() {
        serviceScope.launch {
            if (model == null) {
                val prefs = getSharedPreferences("panda_prefs", Context.MODE_PRIVATE)
                val preferredModel = prefs.getString("speech_model", "model-en-us") ?: "model-en-us"
                val targetDir = withContext(Dispatchers.IO) {
                    val target = File(filesDir, "vosk-$preferredModel")
                    if (!target.exists()) {
                        copyAssetsRecursively(preferredModel, target)
                    }
                    target
                }
                model = withContext(Dispatchers.IO) {
                    Model(targetDir.absolutePath)
                }
                // Prebuild command grammar
                withContext(Dispatchers.IO) {
                    val gResult = GrammarManager.buildGrammar(this@WakeWordService, targetDir, includeInstalledApps = true)
                    commandGrammarJson = gResult.grammarJson
                }
            }
            startWakeListening()
        }
    }

    private fun startWakeListening() {
        val currentModel = model ?: return
        isListeningForCommand = false
        startForegroundNotification(isCommandListening = false)

        try {
            stopListening()
            val recognizer = Recognizer(currentModel, AudioConstants.SAMPLE_RATE_FLOAT, wakeGrammarJson)
            val service = SpeechService(recognizer, AudioConstants.SAMPLE_RATE_FLOAT)
            service.startListening(this)
            speechService = service
        } catch (_: Exception) {
        }
    }

    private fun handleWakeWordTriggered() {
        val now = System.currentTimeMillis()
        if (now - lastWakeTriggerTime < cooldownMs) {
            return
        }
        lastWakeTriggerTime = now

        feedbackManager.playWakeAlert()
        startCommandListening()
    }

    private fun startCommandListening() {
        val currentModel = model ?: return
        isListeningForCommand = true
        lastCommandText = ""
        startForegroundNotification(isCommandListening = true)

        try {
            stopListening()
            val recognizer = if (!commandGrammarJson.isNullOrBlank()) {
                Recognizer(currentModel, AudioConstants.SAMPLE_RATE_FLOAT, commandGrammarJson)
            } else {
                Recognizer(currentModel, AudioConstants.SAMPLE_RATE_FLOAT)
            }
            val service = SpeechService(recognizer, AudioConstants.SAMPLE_RATE_FLOAT)
            service.startListening(this)
            speechService = service

            // 6 second maximum listening duration
            commandTimeoutJob?.cancel()
            commandTimeoutJob = serviceScope.launch {
                delay(AudioConstants.MAX_SPEECH_DURATION_MS)
                if (isListeningForCommand) {
                    processCommandAndResumeWake(lastCommandText)
                }
            }
        } catch (_: Exception) {
            startWakeListening()
        }
    }

    private fun stopListening() {
        try {
            speechService?.stop()
            speechService?.shutdown()
        } catch (_: Exception) {
        } finally {
            speechService = null
        }
    }

    private fun processCommandAndResumeWake(commandText: String) {
        commandTimeoutJob?.cancel()
        commandTimeoutJob = null
        commandSilenceJob?.cancel()
        commandSilenceJob = null

        stopListening()

        if (commandText.isNotBlank()) {
            val parsed = commandParser.parse(commandText)
            commandExecutor.execute(parsed)
        } else {
            feedbackManager.playFailure()
        }

        // Return to wake listening
        mainHandler.postDelayed({
            if (_isRunning.value) {
                startWakeListening()
            }
        }, 1000)
    }

    override fun onPartialResult(hypothesis: String?) {
        hypothesis?.let {
            val text = extractText(it, "partial")
            if (isListeningForCommand) {
                if (text.isNotBlank()) {
                    lastCommandText = text
                    commandSilenceJob?.cancel()
                    commandSilenceJob = serviceScope.launch {
                        delay(AudioConstants.END_OF_SPEECH_SILENCE_MS)
                        if (isListeningForCommand && lastCommandText.isNotBlank()) {
                            processCommandAndResumeWake(lastCommandText)
                        }
                    }
                }
            } else {
                if (text.contains("panda", ignoreCase = true)) {
                    handleWakeWordTriggered()
                }
            }
        }
    }

    override fun onResult(hypothesis: String?) {
        hypothesis?.let {
            val text = extractText(it, "text")
            if (isListeningForCommand) {
                if (text.isNotBlank()) {
                    processCommandAndResumeWake(text)
                }
            } else {
                if (text.contains("panda", ignoreCase = true)) {
                    handleWakeWordTriggered()
                }
            }
        }
    }

    override fun onFinalResult(hypothesis: String?) {
        hypothesis?.let {
            val text = extractText(it, "text")
            if (isListeningForCommand) {
                processCommandAndResumeWake(if (text.isNotBlank()) text else lastCommandText)
            } else {
                if (text.contains("panda", ignoreCase = true)) {
                    handleWakeWordTriggered()
                }
            }
        }
    }

    override fun onError(exception: java.lang.Exception?) {
        if (isListeningForCommand) {
            processCommandAndResumeWake("")
        } else {
            mainHandler.postDelayed({
                if (_isRunning.value) startWakeListening()
            }, 1000)
        }
    }

    override fun onTimeout() {
        if (isListeningForCommand) {
            processCommandAndResumeWake(lastCommandText)
        } else {
            startWakeListening()
        }
    }

    private fun extractText(json: String, key: String): String {
        return try {
            JSONObject(json).optString(key, "").trim()
        } catch (_: Exception) {
            ""
        }
    }

    private fun copyAssetsRecursively(assetPath: String, targetDir: File) {
        if (!targetDir.exists()) targetDir.mkdirs()
        val list = assets.list(assetPath) ?: return
        for (item in list) {
            val fullPath = if (assetPath.isEmpty()) item else "$assetPath/$item"
            val subList = assets.list(fullPath)
            val destFile = File(targetDir, item)
            if (!subList.isNullOrEmpty()) {
                copyAssetsRecursively(fullPath, destFile)
            } else {
                if (!destFile.exists() || destFile.length() == 0L) {
                    assets.open(fullPath).use { input ->
                        destFile.outputStream().use { output ->
                            input.copyTo(output)
                        }
                    }
                }
            }
        }
    }
}
