package com.jaswanth.panda.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jaswanth.panda.R
import com.jaswanth.panda.command.CommandExecutor
import com.jaswanth.panda.command.CommandParser
import com.jaswanth.panda.command.ExecutionResult
import com.jaswanth.panda.feedback.FeedbackManager
import com.jaswanth.panda.speech.SpeechEngine
import com.jaswanth.panda.speech.SpeechState
import com.jaswanth.panda.speech.VoskSpeechEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class MainUiState(
    val speechState: SpeechState = SpeechState.Idle,
    val heardText: String = "",
    val statusResId: Int = R.string.mic_tap_to_listen,
    val statusArgs: List<Any> = emptyList(),
    val isListening: Boolean = false,
    val isReady: Boolean = false,
    val isAccessibilityEnabled: Boolean = false
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val speechEngine: SpeechEngine = VoskSpeechEngine(application)
    private val commandParser = CommandParser(application)
    private val feedbackManager = FeedbackManager(application)
    private val commandExecutor = CommandExecutor(application, feedbackManager)

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    init {
        initializeEngine()
        observeSpeechState()
        refreshAccessibilityStatus()
    }

    fun initializeEngine() {
        _uiState.value = _uiState.value.copy(
            speechState = SpeechState.Initializing,
            statusResId = R.string.mic_initializing
        )
        speechEngine.init(
            onReady = {
                _uiState.value = _uiState.value.copy(
                    isReady = true,
                    speechState = SpeechState.Ready,
                    statusResId = R.string.mic_ready
                )
            },
            onError = { err ->
                _uiState.value = _uiState.value.copy(
                    isReady = false,
                    speechState = SpeechState.Error(err),
                    statusResId = R.string.mic_error,
                    statusArgs = listOf(err)
                )
            }
        )
    }

    private fun observeSpeechState() {
        viewModelScope.launch {
            speechEngine.state.collect { state ->
                val listening = state is SpeechState.Listening
                val newText = when (state) {
                    is SpeechState.PartialResult -> state.text
                    is SpeechState.FinalResult -> state.text
                    else -> _uiState.value.heardText
                }

                _uiState.value = _uiState.value.copy(
                    speechState = state,
                    isListening = listening,
                    heardText = newText
                )
            }
        }
    }

    fun onMicToggled() {
        if (_uiState.value.isListening) {
            speechEngine.stopListening()
            _uiState.value = _uiState.value.copy(
                isListening = false,
                statusResId = R.string.mic_ready
            )
        } else {
            _uiState.value = _uiState.value.copy(
                heardText = "",
                statusResId = R.string.mic_listening,
                statusArgs = emptyList()
            )
            speechEngine.startListening { recognizedText ->
                handleHeardSpeech(recognizedText)
            }
        }
    }

    fun refreshAccessibilityStatus() {
        val enabled = com.jaswanth.panda.accessibility.PandaAccessibilityService.isEnabled(getApplication())
        _uiState.value = _uiState.value.copy(isAccessibilityEnabled = enabled)
    }

    private fun handleHeardSpeech(text: String) {
        executeCommandText(text)
    }

    fun executeCommandText(text: String) {
        if (text.isBlank()) return
        val command = commandParser.parse(text)
        val result = commandExecutor.execute(command) { asyncResult ->
            _uiState.value = _uiState.value.copy(
                statusResId = asyncResult.messageResId,
                statusArgs = asyncResult.formatArgs
            )
        }

        _uiState.value = _uiState.value.copy(
            heardText = text,
            statusResId = result.messageResId,
            statusArgs = result.formatArgs,
            isListening = false
        )
    }

    override fun onCleared() {
        super.onCleared()
        speechEngine.destroy()
        feedbackManager.release()
    }
}
