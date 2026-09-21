package com.jaswanth.panda.speech

import android.content.Context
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
import org.vosk.android.RecognitionListener
import org.vosk.android.SpeechService
import java.io.File

class VoskSpeechEngine(
    private val context: Context,
    initialModelAsset: String = "model-en-us"
) : SpeechEngine, RecognitionListener {

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val _state = MutableStateFlow<SpeechState>(SpeechState.Idle)
    override val state: StateFlow<SpeechState> = _state.asStateFlow()

    private val _droppedWords = MutableStateFlow<List<String>>(emptyList())
    override val droppedWords: StateFlow<List<String>> = _droppedWords.asStateFlow()

    private val _currentModelPath = MutableStateFlow(initialModelAsset)
    override val currentModelPath: StateFlow<String> = _currentModelPath.asStateFlow()

    private val _isGrammarEnabled = MutableStateFlow(true)
    override val isGrammarEnabled: StateFlow<Boolean> = _isGrammarEnabled.asStateFlow()

    private var model: Model? = null
    private var modelDir: File? = null
    private var speechService: SpeechService? = null
    private var resultCallback: ((String) -> Unit)? = null
    private var grammarJson: String? = null

    private var maxDurationJob: Job? = null
    private var silenceTimeoutJob: Job? = null
    private var lastSpokenText: String = ""

    override fun init(onReady: () -> Unit, onError: (String) -> Unit) {
        loadModelInternal(_currentModelPath.value, onReady, onError)
    }

    override fun setGrammarEnabled(enabled: Boolean) {
        _isGrammarEnabled.value = enabled
    }

    override fun switchModel(modelAssetPath: String, onReady: () -> Unit, onError: (String) -> Unit) {
        stopListening()
        scope.launch {
            model?.close()
            model = null
            _currentModelPath.value = modelAssetPath
            loadModelInternal(modelAssetPath, onReady, onError)
        }
    }

    private fun loadModelInternal(assetPath: String, onReady: () -> Unit, onError: (String) -> Unit) {
        _state.value = SpeechState.Initializing
        scope.launch {
            try {
                val targetDir = withContext(Dispatchers.IO) {
                    val target = File(context.filesDir, "vosk-$assetPath")
                    copyAssets(assetPath, target)
                    target
                }
                modelDir = targetDir
                val loadedModel = withContext(Dispatchers.IO) {
                    Model(targetDir.absolutePath)
                }
                model = loadedModel

                // Build grammar and compute dropped words
                withContext(Dispatchers.IO) {
                    val result = GrammarManager.buildGrammar(context, targetDir, includeInstalledApps = true)
                    grammarJson = result.grammarJson
                    _droppedWords.value = result.droppedWords
                }

                _state.value = SpeechState.Ready
                onReady()
            } catch (e: Exception) {
                val err = e.localizedMessage ?: "Failed to load offline speech model ($assetPath)"
                _state.value = SpeechState.Error(err)
                onError(err)
            }
        }
    }

    private fun copyAssets(assetPath: String, targetDir: File) {
        if (!targetDir.exists()) {
            targetDir.mkdirs()
        }
        val list = context.assets.list(assetPath) ?: return
        for (item in list) {
            val fullAssetPath = if (assetPath.isEmpty()) item else "$assetPath/$item"
            val subList = context.assets.list(fullAssetPath)
            val destFile = File(targetDir, item)
            if (!subList.isNullOrEmpty()) {
                copyAssets(fullAssetPath, destFile)
            } else {
                if (!destFile.exists() || destFile.length() == 0L) {
                    context.assets.open(fullAssetPath).use { input ->
                        destFile.outputStream().use { output ->
                            input.copyTo(output)
                        }
                    }
                }
            }
        }
    }

    override fun startListening(onResult: (String) -> Unit) {
        val currentModel = model
        if (currentModel == null) {
            _state.value = SpeechState.Error("Offline model not loaded")
            return
        }

        stopListening()
        this.resultCallback = onResult
        lastSpokenText = ""

        try {
            val recognizer = if (_isGrammarEnabled.value && !grammarJson.isNullOrBlank()) {
                Recognizer(currentModel, AudioConstants.SAMPLE_RATE_FLOAT, grammarJson)
            } else {
                Recognizer(currentModel, AudioConstants.SAMPLE_RATE_FLOAT)
            }

            val service = SpeechService(recognizer, AudioConstants.SAMPLE_RATE_FLOAT)
            service.startListening(this)
            speechService = service
            _state.value = SpeechState.Listening

            // Cap listening at max duration
            maxDurationJob = scope.launch {
                delay(AudioConstants.MAX_SPEECH_DURATION_MS)
                if (_state.value is SpeechState.Listening) {
                    finishWithText(lastSpokenText)
                }
            }
        } catch (e: Exception) {
            val err = e.localizedMessage ?: "Failed to start speech service"
            _state.value = SpeechState.Error(err)
        }
    }

    override fun stopListening() {
        maxDurationJob?.cancel()
        maxDurationJob = null
        silenceTimeoutJob?.cancel()
        silenceTimeoutJob = null

        try {
            speechService?.stop()
            speechService?.shutdown()
        } catch (_: Exception) {
        } finally {
            speechService = null
            if (_state.value is SpeechState.Listening) {
                _state.value = SpeechState.Ready
            }
        }
    }

    override fun destroy() {
        stopListening()
        speechService = null
        model?.close()
        model = null
        _state.value = SpeechState.Idle
    }

    override fun onPartialResult(hypothesis: String?) {
        hypothesis?.let {
            val text = extractText(it, "partial")
            if (text.isNotBlank()) {
                lastSpokenText = text
                _state.value = SpeechState.PartialResult(text)
                resetSilenceTimer()
            }
        }
    }

    override fun onResult(hypothesis: String?) {
        hypothesis?.let {
            val text = extractText(it, "text")
            if (text.isNotBlank()) {
                finishWithText(text)
            }
        }
    }

    override fun onFinalResult(hypothesis: String?) {
        hypothesis?.let {
            val text = extractText(it, "text")
            if (text.isNotBlank()) {
                finishWithText(text)
            } else if (lastSpokenText.isNotBlank()) {
                finishWithText(lastSpokenText)
            }
        }
    }

    private fun resetSilenceTimer() {
        silenceTimeoutJob?.cancel()
        silenceTimeoutJob = scope.launch {
            delay(AudioConstants.END_OF_SPEECH_SILENCE_MS)
            if (_state.value is SpeechState.Listening && lastSpokenText.isNotBlank()) {
                finishWithText(lastSpokenText)
            }
        }
    }

    private fun finishWithText(text: String) {
        if (text.isBlank()) {
            stopListening()
            return
        }
        _state.value = SpeechState.FinalResult(text)
        val cb = resultCallback
        stopListening()
        cb?.invoke(text)
    }

    override fun onError(exception: Exception?) {
        val err = exception?.localizedMessage ?: "Offline speech error"
        _state.value = SpeechState.Error(err)
        stopListening()
    }

    override fun onTimeout() {
        if (lastSpokenText.isNotBlank()) {
            finishWithText(lastSpokenText)
        } else {
            stopListening()
        }
    }

    private fun extractText(json: String, key: String): String {
        return try {
            JSONObject(json).optString(key, "").trim()
        } catch (_: Exception) {
            ""
        }
    }
}
