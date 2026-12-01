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
import java.io.File

class VoskSpeechEngine(
    private val context: Context,
    initialModelAsset: String = "model-en-us",
    private val audioCapture: PandaAudioCapture = PandaAudioCapture()
) : SpeechEngine {

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val _state = MutableStateFlow<SpeechState>(SpeechState.Idle)
    override val state: StateFlow<SpeechState> = _state.asStateFlow()

    private val _droppedWords = MutableStateFlow<List<String>>(emptyList())
    override val droppedWords: StateFlow<List<String>> = _droppedWords.asStateFlow()

    private val _currentModelPath = MutableStateFlow(initialModelAsset)
    override val currentModelPath: StateFlow<String> = _currentModelPath.asStateFlow()

    private val _isGrammarEnabled = MutableStateFlow(true)
    override val isGrammarEnabled: StateFlow<Boolean> = _isGrammarEnabled.asStateFlow()

    val loudness: StateFlow<Float> = audioCapture.loudnessMeter.loudness

    private var model: Model? = null
    private var modelDir: File? = null
    private var recognizer: Recognizer? = null
    private val recognizerLock = Any()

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
            val rec = if (_isGrammarEnabled.value && !grammarJson.isNullOrBlank()) {
                Recognizer(currentModel, AudioConstants.SAMPLE_RATE_FLOAT, grammarJson)
            } else {
                Recognizer(currentModel, AudioConstants.SAMPLE_RATE_FLOAT)
            }

            synchronized(recognizerLock) {
                recognizer = rec
            }

            audioCapture.setActiveSink { bytes, len ->
                processAudioFrame(bytes, len)
            }

            if (!audioCapture.start()) {
                synchronized(recognizerLock) {
                    recognizer?.close()
                    recognizer = null
                }
                audioCapture.setActiveSink(null)
                _state.value = SpeechState.Error("Failed to start microphone capture")
                return
            }

            _state.value = SpeechState.Listening

            maxDurationJob = scope.launch {
                delay(AudioConstants.MAX_SPEECH_DURATION_MS)
                if (_state.value is SpeechState.Listening || _state.value is SpeechState.PartialResult) {
                    val finalFallback = synchronized(recognizerLock) {
                        recognizer?.finalResult?.let { extractText(it, "text") }.orEmpty()
                    }
                    finishWithText(finalFallback.ifBlank { lastSpokenText })
                }
            }
        } catch (e: Exception) {
            val err = e.localizedMessage ?: "Failed to start offline speech capture"
            _state.value = SpeechState.Error(err)
        }
    }

    private fun processAudioFrame(bytes: ByteArray, length: Int) {
        var isFinal = false
        var text = ""
        synchronized(recognizerLock) {
            val rec = recognizer ?: return
            isFinal = rec.acceptWaveForm(bytes, length)
            text = if (isFinal) {
                extractText(rec.result, "text")
            } else {
                extractText(rec.partialResult, "partial")
            }
        }

        if (text.isBlank()) return

        if (isFinal) {
            scope.launch {
                finishWithText(text)
            }
        } else if (text != lastSpokenText) {
            lastSpokenText = text
            scope.launch {
                if (_state.value is SpeechState.Listening || _state.value is SpeechState.PartialResult) {
                    _state.value = SpeechState.PartialResult(text)
                    resetSilenceTimer()
                }
            }
        }
    }

    override fun stopListening() {
        maxDurationJob?.cancel()
        maxDurationJob = null
        silenceTimeoutJob?.cancel()
        silenceTimeoutJob = null

        audioCapture.setActiveSink(null)
        audioCapture.stop()

        synchronized(recognizerLock) {
            try {
                recognizer?.close()
            } catch (_: Exception) {
            } finally {
                recognizer = null
            }
        }

        if (_state.value is SpeechState.Listening || _state.value is SpeechState.PartialResult) {
            _state.value = SpeechState.Ready
        }
    }

    override fun destroy() {
        stopListening()
        model?.close()
        model = null
        _state.value = SpeechState.Idle
    }

    private fun resetSilenceTimer() {
        silenceTimeoutJob?.cancel()
        silenceTimeoutJob = scope.launch {
            delay(AudioConstants.END_OF_SPEECH_SILENCE_MS)
            if ((_state.value is SpeechState.Listening || _state.value is SpeechState.PartialResult) &&
                lastSpokenText.isNotBlank()
            ) {
                val finalFromRec = synchronized(recognizerLock) {
                    recognizer?.finalResult?.let { extractText(it, "text") }.orEmpty()
                }
                finishWithText(finalFromRec.ifBlank { lastSpokenText })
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

    private fun extractText(json: String, key: String): String {
        return try {
            val obj = JSONObject(json)
            val raw = obj.optString(key, "").trim()
            if (raw == "[unk]") "" else raw
        } catch (_: Exception) {
            ""
        }
    }
}
