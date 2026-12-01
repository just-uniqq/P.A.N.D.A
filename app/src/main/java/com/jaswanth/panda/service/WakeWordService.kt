package com.jaswanth.panda.service

import android.app.KeyguardManager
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
import android.os.PowerManager
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.jaswanth.panda.MainActivity
import com.jaswanth.panda.R
import com.jaswanth.panda.command.CommandExecutor
import com.jaswanth.panda.command.CommandParser
import com.jaswanth.panda.command.ParsedCommand
import com.jaswanth.panda.feedback.FeedbackManager
import com.jaswanth.panda.log.PandaFlow
import com.jaswanth.panda.speech.AudioConstants
import com.jaswanth.panda.speech.GrammarManager
import com.jaswanth.panda.speech.PandaAudioCapture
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
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import java.io.File

data class WakeLabData(
    val isRunning: Boolean = false,
    val isCommandListening: Boolean = false,
    val micLevel: Float = 0f,
    val lastPartialText: String = "",
    val lastConfidence: Double = 0.0,
    val lastStopReason: String = "",
    val nearMissesCount: Int = 0
)

class WakeWordService : Service() {

    companion object {
        const val CHANNEL_ID = "panda_wake_word_channel"
        const val NOTIFICATION_ID = 1001

        const val ACTION_START = "com.jaswanth.panda.service.WAKE_WORD_START"
        const val ACTION_STOP = "com.jaswanth.panda.service.WAKE_WORD_STOP"
        const val ACTION_SIMULATE_WAKE = "com.jaswanth.panda.service.SIMULATE_WAKE"
        const val ACTION_SIMULATE_WAKE_LEGACY = "com.jaswanth.panda.ACTION_SIMULATE_WAKE"
        const val ACTION_DEBUG_POPUP = "com.jaswanth.panda.ACTION_DEBUG_POPUP"
        const val ACTION_DEBUG_COMMAND = "com.jaswanth.panda.ACTION_DEBUG_COMMAND"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        private val _wakeLabData = MutableStateFlow(WakeLabData())
        val wakeLabData: StateFlow<WakeLabData> = _wakeLabData.asStateFlow()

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

        val defaultWakePhrases = listOf("panda", "hey panda", "oye panda", "paanda", "hey paanda", "bhanda", "hey bhanda", "penda", "hey penda")

        fun matchesWakePhrase(text: String, phrases: List<String> = defaultWakePhrases): Boolean {
            val clean = text.lowercase().trim()
            if (clean.isBlank() || clean == "[unk]") return false
            for (phrase in phrases) {
                val pattern = Regex("(^|\\s+)${Regex.escape(phrase.lowercase().trim())}(\\s+|$)")
                if (pattern.containsMatchIn(clean)) {
                    return true
                }
            }
            return false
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

    val audioCapture = PandaAudioCapture()

    private var model: Model? = null
    private var wakeRecognizer: Recognizer? = null
    private var commandRecognizer: Recognizer? = null
    @Volatile
    private var activeRecognizer: Recognizer? = null

    private var wakePhrases = mutableListOf("panda", "hey panda", "paanda", "hey paanda", "bhanda", "hey bhanda", "penda", "hey penda")
    private var wakeGrammarJson: String = "[\"panda\", \"hey panda\", \"paanda\", \"hey paanda\", \"bhanda\", \"hey bhanda\", \"penda\", \"hey penda\", \"hey\", \"[unk]\"]"
    private var commandGrammarJson: String? = null

    @Volatile
    private var isListeningForCommand = false
    private var lastWakeTriggerTime: Long = 0L
    private val cooldownMs = 2000L

    private var commandTimeoutJob: Job? = null
    private var commandSilenceJob: Job? = null
    private var lastCommandText: String = ""
    private var firstFrameReported = false

    private var wakeLock: PowerManager.WakeLock? = null
    private var wakeLockRenewalJob: Job? = null
    private var isExplicitStop = false
    private var nearMissCount = 0
    private lateinit var overlayManager: com.jaswanth.panda.overlay.PandaOverlayManager

    private val debugPopupReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent != null) {
                when (intent.action) {
                    ACTION_DEBUG_POPUP -> handleDebugPopup(intent)
                    ACTION_DEBUG_COMMAND -> handleDebugCommand(intent)
                    ACTION_SIMULATE_WAKE, ACTION_SIMULATE_WAKE_LEGACY -> handleWakeWordTriggered(1.0)
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        feedbackManager = FeedbackManager(this)
        commandParser = CommandParser(this)
        commandExecutor = CommandExecutor(this, feedbackManager)
        overlayManager = com.jaswanth.panda.overlay.PandaOverlayManager.getInstance(this)

        createNotificationChannel()
        loadWakeConfig()

        // Sync mic level to WakeLabData and overlay popup
        serviceScope.launch {
            audioCapture.loudnessMeter.loudness.collect { level ->
                _wakeLabData.value = _wakeLabData.value.copy(micLevel = level)
                if (isListeningForCommand) {
                    overlayManager.updateLoudness(level)
                }
            }
        }

        val filter = android.content.IntentFilter().apply {
            addAction(ACTION_DEBUG_POPUP)
            addAction(ACTION_DEBUG_COMMAND)
            addAction(ACTION_SIMULATE_WAKE)
            addAction(ACTION_SIMULATE_WAKE_LEGACY)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(debugPopupReceiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            registerReceiver(debugPopupReceiver, filter)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                isExplicitStop = true
                val prefs = getSharedPreferences("panda_prefs", Context.MODE_PRIVATE)
                prefs.edit().putBoolean("wake_word_enabled", false).putBoolean("wake_word_stopped", false).apply()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_SIMULATE_WAKE, ACTION_SIMULATE_WAKE_LEGACY -> {
                handleWakeWordTriggered(1.0)
                return START_STICKY
            }
            ACTION_DEBUG_COMMAND -> {
                handleDebugCommand(intent)
                return START_STICKY
            }
            ACTION_DEBUG_POPUP -> {
                handleDebugPopup(intent)
                return START_STICKY
            }
        }

        isExplicitStop = false
        val prefs = getSharedPreferences("panda_prefs", Context.MODE_PRIVATE)
        prefs.edit().putBoolean("wake_word_enabled", true).putBoolean("wake_word_stopped", false).apply()

        acquireWakeLock()
        startForegroundNotification()
        _isRunning.value = true
        _wakeLabData.value = _wakeLabData.value.copy(isRunning = true, lastStopReason = "")

        initializeModelAndAudioCapture()
        return START_STICKY
    }

    private fun handleDebugCommand(intent: Intent) {
        val commandText = intent.getStringExtra("command") ?: ""
        if (commandText.isNotBlank()) {
            handleWakeWordTriggered(1.0)
            mainHandler.postDelayed({
                processCommandAndResumeWake(commandText)
            }, 300)
        }
    }

    private fun handleDebugPopup(intent: Intent) {
        val sweep = intent.getBooleanExtra("sweep", false)
        if (sweep) {
            overlayManager.showListening()
            serviceScope.launch {
                for (i in 0..10) {
                    overlayManager.updateLoudness(i / 10f)
                    delay(50)
                }
                for (i in 10 downTo 0) {
                    overlayManager.updateLoudness(i / 10f)
                    delay(50)
                }
            }
            return
        }

        val state = intent.getStringExtra("state") ?: "wake"
        val cmd = intent.getStringExtra("command")
        val reason = intent.getStringExtra("reason")
        val loudness = intent.getFloatExtra("loudness", -1f)

        if (loudness >= 0f) {
            overlayManager.updateLoudness(loudness)
        }

        when (state.lowercase()) {
            "wake" -> overlayManager.showWake()
            "listening" -> overlayManager.showListening()
            "processing" -> overlayManager.showProcessing(cmd)
            "success" -> overlayManager.showSuccess(cmd ?: "flashlight_on")
            "failure" -> overlayManager.showFailure(reason ?: "Command failed")
            "hide" -> overlayManager.hide()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        _isRunning.value = false
        releaseWakeLock()
        audioCapture.stop()
        wakeRecognizer?.close()
        wakeRecognizer = null
        commandRecognizer?.close()
        commandRecognizer = null
        activeRecognizer = null
        try {
            unregisterReceiver(debugPopupReceiver)
        } catch (_: Exception) {}
        overlayManager.hide()
        feedbackManager.release()

        val prefs = getSharedPreferences("panda_prefs", Context.MODE_PRIVATE)
        if (!isExplicitStop) {
            prefs.edit()
                .putBoolean("wake_word_stopped", true)
                .putString("last_stop_reason", "Terminated by OS or memory pressure")
                .apply()
            _wakeLabData.value = _wakeLabData.value.copy(
                isRunning = false,
                lastStopReason = "Terminated by OS or memory pressure"
            )
        } else {
            prefs.edit()
                .putBoolean("wake_word_stopped", false)
                .putString("last_stop_reason", "Explicitly stopped by user")
                .apply()
            _wakeLabData.value = _wakeLabData.value.copy(
                isRunning = false,
                lastStopReason = "Explicitly stopped by user"
            )
        }
    }

    private fun acquireWakeLock() {
        try {
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
            wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "panda:WakeWordServiceLock")
            wakeLock?.acquire(10 * 60 * 1000L) // 10 minutes timeout

            wakeLockRenewalJob?.cancel()
            wakeLockRenewalJob = serviceScope.launch {
                while (_isRunning.value) {
                    delay(8 * 60 * 1000L) // Renew every 8 minutes
                    try {
                        wakeLock?.let {
                            if (it.isHeld) it.release()
                            it.acquire(10 * 60 * 1000L)
                        }
                    } catch (_: Exception) {}
                }
            }
        } catch (_: Exception) {}
    }

    private fun releaseWakeLock() {
        wakeLockRenewalJob?.cancel()
        wakeLockRenewalJob = null
        try {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        } catch (_: Exception) {}
        wakeLock = null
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
            val wpArr = root.optJSONArray("wake_phrases")
            if (wpArr != null) {
                wakePhrases.clear()
                for (i in 0 until wpArr.length()) {
                    wakePhrases.add(wpArr.getString(i).lowercase().trim())
                }
            }
            val grammarArr = root.optJSONArray("grammar")
            if (grammarArr != null) {
                wakeGrammarJson = grammarArr.toString()
            }
        } catch (_: Exception) {
            wakePhrases = mutableListOf("panda", "hey panda", "paanda", "hey paanda", "bhanda", "hey bhanda", "penda", "hey penda")
            wakeGrammarJson = "[\"panda\", \"hey panda\", \"paanda\", \"hey paanda\", \"bhanda\", \"hey bhanda\", \"penda\", \"hey penda\", \"hey\", \"[unk]\"]"
        }
    }

    private fun initializeModelAndAudioCapture() {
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
                val loadedModel = withContext(Dispatchers.IO) {
                    Model(targetDir.absolutePath)
                }
                model = loadedModel

                // Prebuild command grammar
                withContext(Dispatchers.IO) {
                    val gResult = GrammarManager.buildGrammar(this@WakeWordService, targetDir, includeInstalledApps = true)
                    commandGrammarJson = gResult.grammarJson
                }

                // Initialize both recognizers in memory
                wakeRecognizer = Recognizer(loadedModel, AudioConstants.SAMPLE_RATE_FLOAT, wakeGrammarJson)
                commandRecognizer = if (!commandGrammarJson.isNullOrBlank()) {
                    Recognizer(loadedModel, AudioConstants.SAMPLE_RATE_FLOAT, commandGrammarJson)
                } else {
                    Recognizer(loadedModel, AudioConstants.SAMPLE_RATE_FLOAT)
                }
            }

            // Set frame sink
            audioCapture.setActiveSink { buffer, readCount ->
                val rec = activeRecognizer ?: return@setActiveSink
                synchronized(rec) {
                    if (rec !== activeRecognizer) return@setActiveSink
                    if (isListeningForCommand && !firstFrameReported) {
                        firstFrameReported = true
                        PandaFlow.firstFrame()
                    }

                    if (rec.acceptWaveForm(buffer, readCount)) {
                        val resJson = rec.result
                        onResult(resJson)
                    } else {
                        val partJson = rec.partialResult
                        onPartialResult(partJson)
                    }
                }
            }

            // Start the ONE unified audio loop
            audioCapture.start()
            startWakeListening()
        }
    }

    private fun startWakeListening() {
        isListeningForCommand = false
        _wakeLabData.value = _wakeLabData.value.copy(isCommandListening = false)
        startForegroundNotification(isCommandListening = false)

        val wRec = wakeRecognizer
        if (wRec != null) {
            synchronized(wRec) {
                wRec.reset()
                activeRecognizer = wRec
            }
        }
        overlayManager.hide()
        PandaFlow.returnToListening()
    }

    private fun getSensitivityThreshold(): Double {
        val prefs = getSharedPreferences("panda_prefs", Context.MODE_PRIVATE)
        return when (prefs.getString("wake_sensitivity", "medium")) {
            "low" -> 0.75
            "high" -> 0.30
            else -> 0.50
        }
    }

    private fun handleWakeWordTriggered(confidence: Double = 1.0) {
        val threshold = getSensitivityThreshold()
        if (confidence < threshold) {
            nearMissCount++
            android.util.Log.d("PandaWake", "Wake word near-miss: conf=$confidence < threshold=$threshold")
            _wakeLabData.value = _wakeLabData.value.copy(
                lastConfidence = confidence,
                nearMissesCount = nearMissCount
            )
            return
        }

        val now = System.currentTimeMillis()
        if (now - lastWakeTriggerTime < cooldownMs) {
            return
        }
        lastWakeTriggerTime = now

        PandaFlow.wakeDetected(confidence)
        PandaFlow.sessionStart()

        _wakeLabData.value = _wakeLabData.value.copy(
            lastConfidence = confidence
        )

        feedbackManager.playWakeAlert()
        overlayManager.showWake()
        startCommandListening()
    }

    private fun startCommandListening() {
        isListeningForCommand = true
        firstFrameReported = false
        lastCommandText = ""
        _wakeLabData.value = _wakeLabData.value.copy(isCommandListening = true)
        startForegroundNotification(isCommandListening = true)

        PandaFlow.commandRecognizerStarted()

        val cmdRec = commandRecognizer
        if (cmdRec != null) {
            synchronized(cmdRec) {
                cmdRec.reset()
                activeRecognizer = cmdRec
            }
        }

        mainHandler.postDelayed({
            if (isListeningForCommand) {
                overlayManager.showListening()
            }
        }, 350)

        // 6 second maximum listening duration
        commandTimeoutJob?.cancel()
        commandTimeoutJob = serviceScope.launch {
            delay(AudioConstants.MAX_SPEECH_DURATION_MS)
            if (isListeningForCommand) {
                processCommandAndResumeWake(lastCommandText)
            }
        }
    }

    private fun processCommandAndResumeWake(commandText: String) {
        commandTimeoutJob?.cancel()
        commandTimeoutJob = null
        commandSilenceJob?.cancel()
        commandSilenceJob = null

        val cmdRec = commandRecognizer
        activeRecognizer = null // Stop frame routing into cmdRec before finalResult

        val textFromFinal = if (cmdRec != null) {
            synchronized(cmdRec) {
                extractText(cmdRec.finalResult, "text")
            }
        } else ""
        val resolvedText = if (commandText.isNotBlank()) commandText else textFromFinal

        PandaFlow.finalResult(resolvedText.isNotBlank())

        if (resolvedText.isNotBlank()) {
            val parsed = commandParser.parse(resolvedText)
            val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            val isLocked = km?.isKeyguardLocked ?: false

            val commandId = parsed.commandId
            PandaFlow.commandMatched(commandId)
            overlayManager.showProcessing(commandId)

            if (isLocked && isScreenRequiredCommand(parsed)) {
                feedbackManager.playFailure()
                overlayManager.showFailure("Device locked")
                PandaFlow.executorResult(commandId, false, "Device locked")
                mainHandler.post {
                    Toast.makeText(
                        this@WakeWordService,
                        getString(R.string.error_device_locked),
                        Toast.LENGTH_LONG
                    ).show()
                }
            } else {
                PandaFlow.executorStarted(commandId)
                val result = commandExecutor.execute(parsed) { asyncResult ->
                    if (asyncResult.isSuccess) {
                        overlayManager.showSuccess(commandId)
                    } else {
                        overlayManager.showFailure("Failed")
                    }
                    PandaFlow.executorResult(commandId, asyncResult.isSuccess, asyncResult.javaClass.simpleName)
                }
                if (result.isSuccess) {
                    overlayManager.showSuccess(commandId)
                } else {
                    overlayManager.showFailure("Failed")
                }
                PandaFlow.executorResult(commandId, result.isSuccess, result.javaClass.simpleName)
            }
        } else {
            feedbackManager.playFailure()
            overlayManager.showFailure("No speech")
            PandaFlow.executorResult("none", false, "Empty speech / timeout")
        }

        // Return to wake listening with 2s cooldown
        mainHandler.postDelayed({
            if (_isRunning.value) {
                startWakeListening()
            }
        }, cooldownMs)
    }

    private fun isScreenRequiredCommand(command: ParsedCommand): Boolean {
        return command is ParsedCommand.ClearCache ||
                command is ParsedCommand.ReplayMacro ||
                command is ParsedCommand.StartTeach ||
                command is ParsedCommand.StopTeach
    }

    private fun onPartialResult(hypothesis: String) {
        val text = extractText(hypothesis, "partial")
        _wakeLabData.value = _wakeLabData.value.copy(lastPartialText = text)
        if (isListeningForCommand) {
            if (text.isNotBlank()) {
                PandaFlow.partialResult(true)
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
            if (matchesWakePhrase(text)) {
                handleWakeWordTriggered(1.0)
            }
        }
    }

    private fun onResult(hypothesis: String) {
        val text = extractText(hypothesis, "text")
        val conf = extractConfidence(hypothesis)
        _wakeLabData.value = _wakeLabData.value.copy(lastPartialText = text, lastConfidence = conf)
        if (isListeningForCommand) {
            if (text.isNotBlank()) {
                processCommandAndResumeWake(text)
            }
        } else {
            if (matchesWakePhrase(text)) {
                handleWakeWordTriggered(conf)
            }
        }
    }

    private fun matchesWakePhrase(text: String): Boolean {
        return Companion.matchesWakePhrase(text, wakePhrases)
    }


    private fun extractText(json: String, key: String): String {
        return try {
            JSONObject(json).optString(key, "").trim()
        } catch (_: Exception) {
            ""
        }
    }

    private fun extractConfidence(json: String): Double {
        return try {
            val root = JSONObject(json)
            val resultArr = root.optJSONArray("result")
            if (resultArr != null && resultArr.length() > 0) {
                var totalConf = 0.0
                var count = 0
                for (i in 0 until resultArr.length()) {
                    val wordObj = resultArr.getJSONObject(i)
                    val conf = wordObj.optDouble("conf", 1.0)
                    totalConf += conf
                    count++
                }
                if (count > 0) totalConf / count else 1.0
            } else {
                1.0
            }
        } catch (_: Exception) {
            1.0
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
