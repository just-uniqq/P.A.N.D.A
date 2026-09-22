package com.jaswanth.panda.session

import android.content.Context
import com.jaswanth.panda.command.CommandExecutor
import com.jaswanth.panda.command.CommandParser
import com.jaswanth.panda.command.ParsedCommand
import com.jaswanth.panda.feedback.FeedbackManager
import com.jaswanth.panda.log.PandaFlow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject

sealed interface SessionState {
    data object Idle : SessionState
    data object WakeListening : SessionState
    data class SessionActive(val consecutiveFailures: Int = 0) : SessionState
    data class Executing(val commandId: String) : SessionState
}

class SessionManager(
    private val context: Context,
    private val feedbackManager: FeedbackManager,
    private val commandParser: CommandParser,
    private val commandExecutor: CommandExecutor,
    private val onSessionEndCallback: () -> Unit = {}
) {
    companion object {
        const val DEFAULT_IDLE_TIMEOUT_MS = 10000L
        const val MAX_CONSECUTIVE_FAILURES = 3
    }

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val _state = MutableStateFlow<SessionState>(SessionState.Idle)
    val state: StateFlow<SessionState> = _state.asStateFlow()

    private val stopPhrases = mutableSetOf<String>()
    private var idleTimeoutJob: Job? = null
    private var isFeedbackPlaying = false

    init {
        loadStopPhrases()
    }

    private fun loadStopPhrases() {
        try {
            val json = context.assets.open("session_stop_phrases.json").bufferedReader().use { it.readText() }
            val root = JSONObject(json)
            val arr = root.optJSONArray("stop_phrases")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    stopPhrases.add(arr.getString(i).lowercase().trim())
                }
            }
        } catch (_: Exception) {
            stopPhrases.addAll(listOf("stop", "exit", "done", "that's all", "thats all", "bas", "aapu", "aapey", "ayipoyindi", "khatam"))
        }
    }

    fun startWakeListening() {
        cancelIdleTimer()
        _state.value = SessionState.WakeListening
    }

    fun onWakeDetected() {
        PandaFlow.sessionStart()
        _state.value = SessionState.SessionActive(0)
        resetIdleTimer()
    }

    fun setFeedbackPlaying(playing: Boolean) {
        this.isFeedbackPlaying = playing
    }

    fun isListeningAllowed(): Boolean {
        return !isFeedbackPlaying && (_state.value is SessionState.SessionActive || _state.value is SessionState.WakeListening)
    }

    fun onSpeechPartial(text: String) {
        if (_state.value is SessionState.SessionActive) {
            resetIdleTimer()
        }
    }

    fun handleSpeechFinal(text: String, onCommandExecuted: (String) -> Unit = {}) {
        val currentState = _state.value
        if (currentState !is SessionState.SessionActive) return

        resetIdleTimer()
        val clean = text.lowercase().trim()

        // 1. Check stop phrases (exact match or distinct sentence, not substring of words like stopwatch)
        if (isStopPhrase(clean)) {
            PandaFlow.log("session_stop_requested", "phrase='$clean'")
            endSession("User stop command")
            return
        }

        // 2. Parse command
        val parsed = commandParser.parse(text)
        if (parsed is ParsedCommand.Unknown) {
            val failures = currentState.consecutiveFailures + 1
            PandaFlow.log("session_command_failed", "failureCount=$failures")

            playFeedbackWithMuting {
                feedbackManager.playFailure()
            }

            if (failures >= MAX_CONSECUTIVE_FAILURES) {
                endSession("Max consecutive failures reached")
            } else {
                _state.value = SessionState.SessionActive(failures)
                resetIdleTimer()
            }
        } else {
            val commandId = parsed.commandId
            PandaFlow.commandMatched(commandId)
            _state.value = SessionState.Executing(commandId)
            cancelIdleTimer()

            PandaFlow.executorStarted(commandId)
            commandExecutor.execute(parsed) { result ->
                PandaFlow.executorResult(commandId, result.isSuccess, result.javaClass.simpleName)
                scope.launch {
                    onCommandExecuted(commandId)
                    // Continue session: reset failure count to 0 and keep listening
                    _state.value = SessionState.SessionActive(0)
                    resetIdleTimer()
                }
            }
        }
    }

    fun isStopPhrase(text: String): Boolean {
        if (stopPhrases.contains(text)) return true
        val words = text.split("\\s+".toRegex())
        if (words.size in 1..2 && words.any { stopPhrases.contains(it) }) {
            return true
        }
        return false
    }

    fun endSession(reason: String) {
        PandaFlow.log("session_ended", "reason=$reason")
        cancelIdleTimer()

        playFeedbackWithMuting {
            feedbackManager.playFailure()
        }

        _state.value = SessionState.WakeListening
        onSessionEndCallback()
    }

    private fun playFeedbackWithMuting(action: () -> Unit) {
        isFeedbackPlaying = true
        action()
        scope.launch {
            delay(600L)
            isFeedbackPlaying = false
        }
    }

    private fun resetIdleTimer() {
        cancelIdleTimer()
        val prefs = context.getSharedPreferences("panda_prefs", Context.MODE_PRIVATE)
        val timeoutMs = prefs.getLong("session_idle_timeout_ms", DEFAULT_IDLE_TIMEOUT_MS)

        idleTimeoutJob = scope.launch {
            delay(timeoutMs)
            if (_state.value is SessionState.SessionActive) {
                PandaFlow.log("session_idle_timeout", "${timeoutMs}ms elapsed")
                endSession("Idle timeout")
            }
        }
    }

    private fun cancelIdleTimer() {
        idleTimeoutJob?.cancel()
        idleTimeoutJob = null
    }

    fun stop() {
        cancelIdleTimer()
        _state.value = SessionState.Idle
    }
}
