package com.jaswanth.panda.ui

import android.app.Application
import android.content.Context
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
    val isAccessibilityEnabled: Boolean = false,
    val currentModel: String = "model-en-us",
    val isGrammarEnabled: Boolean = true,
    val droppedWords: List<String> = emptyList(),
    val isWakeWordEnabled: Boolean = false,
    val selectedLanguage: String = "en",
    val isLoggingPaused: Boolean = false,
    val activityLogs: List<com.jaswanth.panda.privacy.ActivityLogEntry> = emptyList(),
    val isTeaching: Boolean = false,
    val recordedSteps: List<com.jaswanth.panda.teach.MacroStep> = emptyList(),
    val userMacros: List<com.jaswanth.panda.teach.UserMacro> = emptyList(),
    val isWakeWordStopped: Boolean = false,
    val wakeSensitivity: String = "medium",
    val isPopupEnabled: Boolean = true,
    val popupSize: String = "medium",
    val hasOverlayPermission: Boolean = false
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences("panda_prefs", Context.MODE_PRIVATE)
    private val initialModel = prefs.getString("speech_model", "model-en-us") ?: "model-en-us"
    private val initialLang = prefs.getString("command_language", "en") ?: "en"
    private val savedWakeWord = prefs.getBoolean("wake_word_enabled", false)
    private val savedWakeStopped = prefs.getBoolean("wake_word_stopped", false)
    private val savedSensitivity = prefs.getString("wake_sensitivity", "medium") ?: "medium"
    private val savedPopupEnabled = prefs.getBoolean("popup_enabled", true)
    private val savedPopupSize = prefs.getString("popup_size", "medium") ?: "medium"

    private val speechEngine: SpeechEngine = VoskSpeechEngine(application, initialModel)
    private val commandParser = CommandParser(application)
    private val feedbackManager = FeedbackManager(application)
    private val commandExecutor = CommandExecutor(application, feedbackManager)
    val privacyManager = com.jaswanth.panda.privacy.PrivacyManager(application)
    val macroStorage = com.jaswanth.panda.teach.MacroStorage(application)

    private val _uiState = MutableStateFlow(
        MainUiState(
            currentModel = initialModel,
            selectedLanguage = initialLang,
            isWakeWordEnabled = savedWakeWord,
            isWakeWordStopped = savedWakeStopped,
            wakeSensitivity = savedSensitivity,
            isLoggingPaused = privacyManager.isPaused,
            activityLogs = privacyManager.getActivityLogs(),
            isPopupEnabled = savedPopupEnabled,
            popupSize = savedPopupSize
        )
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    init {
        initializeEngine()
        observeSpeechState()
        observeEngineProperties()
        observeWakeWordService()
        refreshAccessibilityStatus()
        refreshPrivacyLogs()
        loadSavedMacros()
        observeTeachRecording()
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

    private fun observeEngineProperties() {
        viewModelScope.launch {
            speechEngine.droppedWords.collect { words ->
                _uiState.value = _uiState.value.copy(droppedWords = words)
            }
        }
        viewModelScope.launch {
            speechEngine.currentModelPath.collect { model ->
                _uiState.value = _uiState.value.copy(currentModel = model)
            }
        }
        viewModelScope.launch {
            speechEngine.isGrammarEnabled.collect { enabled ->
                _uiState.value = _uiState.value.copy(isGrammarEnabled = enabled)
            }
        }
    }

    fun switchModel(modelAssetPath: String) {
        if (modelAssetPath == _uiState.value.currentModel) return
        prefs.edit().putString("speech_model", modelAssetPath).apply()
        _uiState.value = _uiState.value.copy(
            speechState = SpeechState.Initializing,
            statusResId = R.string.mic_initializing
        )
        speechEngine.switchModel(
            modelAssetPath,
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

    fun setGrammarEnabled(enabled: Boolean) {
        speechEngine.setGrammarEnabled(enabled)
    }

    private fun observeWakeWordService() {
        viewModelScope.launch {
            com.jaswanth.panda.service.WakeWordService.isRunning.collect { running ->
                _uiState.value = _uiState.value.copy(isWakeWordEnabled = running)
            }
        }
    }

    fun toggleWakeWord(enabled: Boolean) {
        prefs.edit().putBoolean("wake_word_enabled", enabled).putBoolean("wake_word_stopped", false).apply()
        _uiState.value = _uiState.value.copy(isWakeWordEnabled = enabled, isWakeWordStopped = false)
        if (enabled) {
            com.jaswanth.panda.service.WakeWordService.start(getApplication())
        } else {
            com.jaswanth.panda.service.WakeWordService.stop(getApplication())
        }
    }

    fun restartWakeWord() {
        prefs.edit().putBoolean("wake_word_enabled", true).putBoolean("wake_word_stopped", false).apply()
        _uiState.value = _uiState.value.copy(isWakeWordEnabled = true, isWakeWordStopped = false)
        com.jaswanth.panda.service.WakeWordService.start(getApplication())
    }

    fun setWakeSensitivity(level: String) {
        prefs.edit().putString("wake_sensitivity", level).apply()
        _uiState.value = _uiState.value.copy(wakeSensitivity = level)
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

    fun setLanguage(languageId: String) {
        prefs.edit().putString("command_language", languageId).apply()
        _uiState.value = _uiState.value.copy(selectedLanguage = languageId)
    }

    fun executeCommandText(text: String) {
        if (text.isBlank()) return
        val currentLang = _uiState.value.selectedLanguage
        val command = commandParser.parse(text, language = currentLang)
        
        // Audit logging: strictly sanitized action + target, ZERO raw audio/speech transcripts
        val actionName = command::class.java.simpleName
        val details = when (command) {
            is com.jaswanth.panda.command.ParsedCommand.OpenApp -> "app=${command.appName}"
            is com.jaswanth.panda.command.ParsedCommand.ClearCache -> "app=${command.appName}"
            is com.jaswanth.panda.command.ParsedCommand.SetTimer -> "seconds=${command.seconds}"
            is com.jaswanth.panda.command.ParsedCommand.FlashlightOn -> "state=ON"
            is com.jaswanth.panda.command.ParsedCommand.FlashlightOff -> "state=OFF"
            is com.jaswanth.panda.command.ParsedCommand.VolumeUp -> "delta=+1"
            is com.jaswanth.panda.command.ParsedCommand.VolumeDown -> "delta=-1"
            is com.jaswanth.panda.command.ParsedCommand.ReplayMacro -> "macro=${command.macro.name}"
            is com.jaswanth.panda.command.ParsedCommand.StartTeach -> "teach=start"
            is com.jaswanth.panda.command.ParsedCommand.StopTeach -> "teach=stop"
            is com.jaswanth.panda.command.ParsedCommand.GoBack -> "nav=back"
            is com.jaswanth.panda.command.ParsedCommand.GoHome -> "nav=home"
            is com.jaswanth.panda.command.ParsedCommand.OpenRecents -> "nav=recents"
            is com.jaswanth.panda.command.ParsedCommand.OpenNotifications -> "nav=notifications"
            is com.jaswanth.panda.command.ParsedCommand.OpenQuickSettings -> "nav=quick_settings"
            is com.jaswanth.panda.command.ParsedCommand.ScrollDown -> "nav=scroll_down"
            is com.jaswanth.panda.command.ParsedCommand.ScrollUp -> "nav=scroll_up"
            is com.jaswanth.panda.command.ParsedCommand.ScrollToTop -> "nav=scroll_to_top"
            is com.jaswanth.panda.command.ParsedCommand.OpenSettingsShortcut -> "shortcut=${command.shortcutName}"
            is com.jaswanth.panda.command.ParsedCommand.TapLabel -> "label=${command.label}"
            is com.jaswanth.panda.command.ParsedCommand.ToggleSwitch -> "label=${command.label},enable=${command.enable}"
            is com.jaswanth.panda.command.ParsedCommand.ScrollToLabel -> "label=${command.label}"
            is com.jaswanth.panda.command.ParsedCommand.Unknown -> "unrecognized"
            else -> "action"
        }
        privacyManager.logCommandExecution(actionName, details)
        refreshPrivacyLogs()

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

    fun toggleLoggingPaused(paused: Boolean) {
        privacyManager.isPaused = paused
        _uiState.value = _uiState.value.copy(isLoggingPaused = paused)
    }

    fun clearAllLogs() {
        privacyManager.clearAllLogs()
        refreshPrivacyLogs()
    }

    fun refreshPrivacyLogs() {
        _uiState.value = _uiState.value.copy(
            isLoggingPaused = privacyManager.isPaused,
            activityLogs = privacyManager.getActivityLogs()
        )
    }

    fun loadSavedMacros() {
        val macros = macroStorage.loadMacros()
        commandParser.userMacros = macros
        _uiState.value = _uiState.value.copy(userMacros = macros)
    }

    private fun observeTeachRecording() {
        viewModelScope.launch {
            // Polling accessibility service teach manager state
            while (true) {
                kotlinx.coroutines.delay(500)
                val manager = com.jaswanth.panda.accessibility.PandaAccessibilityService.getTeachModeManager()
                if (manager != null) {
                    val recording = manager.isRecording.value
                    val steps = manager.currentRecordedSteps.value
                    if (_uiState.value.isTeaching != recording || _uiState.value.recordedSteps != steps) {
                        _uiState.value = _uiState.value.copy(
                            isTeaching = recording,
                            recordedSteps = steps
                        )
                    }
                }
            }
        }
    }

    fun startTeaching() {
        val manager = com.jaswanth.panda.accessibility.PandaAccessibilityService.getTeachModeManager()
        manager?.startRecording()
        _uiState.value = _uiState.value.copy(isTeaching = true, recordedSteps = emptyList())
    }

    fun stopTeaching() {
        val manager = com.jaswanth.panda.accessibility.PandaAccessibilityService.getTeachModeManager()
        val steps = manager?.stopRecording() ?: emptyList()
        _uiState.value = _uiState.value.copy(isTeaching = false, recordedSteps = steps)
    }

    fun cancelTeaching() {
        val manager = com.jaswanth.panda.accessibility.PandaAccessibilityService.getTeachModeManager()
        manager?.cancelRecording()
        _uiState.value = _uiState.value.copy(isTeaching = false, recordedSteps = emptyList())
    }

    fun deleteRecordedStep(index: Int) {
        val manager = com.jaswanth.panda.accessibility.PandaAccessibilityService.getTeachModeManager()
        manager?.deleteStep(index)
        _uiState.value = _uiState.value.copy(recordedSteps = manager?.currentRecordedSteps?.value ?: emptyList())
    }

    fun moveRecordedStepUp(index: Int) {
        val manager = com.jaswanth.panda.accessibility.PandaAccessibilityService.getTeachModeManager()
        manager?.moveStepUp(index)
        _uiState.value = _uiState.value.copy(recordedSteps = manager?.currentRecordedSteps?.value ?: emptyList())
    }

    fun moveRecordedStepDown(index: Int) {
        val manager = com.jaswanth.panda.accessibility.PandaAccessibilityService.getTeachModeManager()
        manager?.moveStepDown(index)
        _uiState.value = _uiState.value.copy(recordedSteps = manager?.currentRecordedSteps?.value ?: emptyList())
    }

    fun saveMacro(name: String, triggerPhrase: String) {
        val manager = com.jaswanth.panda.accessibility.PandaAccessibilityService.getTeachModeManager()
        val macro = manager?.saveMacro(name, triggerPhrase)
        if (macro != null) {
            loadSavedMacros()
        }
    }

    fun deleteSavedMacro(id: String) {
        macroStorage.deleteMacro(id)
        loadSavedMacros()
    }

    fun replayMacro(macro: com.jaswanth.panda.teach.UserMacro) {
        executeCommandText(macro.triggerPhrase)
    }

    fun refreshOverlayPermission() {
        val hasPerm = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
            android.provider.Settings.canDrawOverlays(getApplication())
        } else {
            true
        }
        _uiState.value = _uiState.value.copy(hasOverlayPermission = hasPerm)
    }

    fun setPopupEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("popup_enabled", enabled).apply()
        _uiState.value = _uiState.value.copy(isPopupEnabled = enabled)
    }

    fun setPopupSize(size: String) {
        prefs.edit().putString("popup_size", size).apply()
        _uiState.value = _uiState.value.copy(popupSize = size)
    }

    override fun onCleared() {
        super.onCleared()
        speechEngine.destroy()
        feedbackManager.release()
    }
}
