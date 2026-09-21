package com.jaswanth.panda.speech

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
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
    private val context: Context
) : SpeechEngine, RecognitionListener {

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val _state = MutableStateFlow<SpeechState>(SpeechState.Idle)
    override val state: StateFlow<SpeechState> = _state.asStateFlow()

    private var model: Model? = null
    private var speechService: SpeechService? = null
    private var resultCallback: ((String) -> Unit)? = null

    override fun init(onReady: () -> Unit, onError: (String) -> Unit) {
        if (model != null) {
            _state.value = SpeechState.Ready
            onReady()
            return
        }

        _state.value = SpeechState.Initializing
        scope.launch {
            try {
                val modelDir = withContext(Dispatchers.IO) {
                    val target = File(context.filesDir, "vosk-model-en-us")
                    copyAssets("model-en-us", target)
                    target
                }
                val loadedModel = withContext(Dispatchers.IO) {
                    Model(modelDir.absolutePath)
                }
                model = loadedModel
                _state.value = SpeechState.Ready
                onReady()
            } catch (e: Exception) {
                val err = e.localizedMessage ?: "Failed to load offline speech model"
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

        try {
            val recognizer = Recognizer(currentModel, 16000.0f)
            val service = SpeechService(recognizer, 16000.0f)
            service.startListening(this)
            speechService = service
            _state.value = SpeechState.Listening
        } catch (e: Exception) {
            val err = e.localizedMessage ?: "Failed to start speech service"
            _state.value = SpeechState.Error(err)
        }
    }

    override fun stopListening() {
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
        model = null
        _state.value = SpeechState.Idle
    }

    override fun onPartialResult(hypothesis: String?) {
        hypothesis?.let {
            val text = extractText(it, "partial")
            if (text.isNotBlank()) {
                _state.value = SpeechState.PartialResult(text)
            }
        }
    }

    override fun onResult(hypothesis: String?) {
        hypothesis?.let {
            val text = extractText(it, "text")
            if (text.isNotBlank()) {
                handleCompletedText(text)
            }
        }
    }

    override fun onFinalResult(hypothesis: String?) {
        hypothesis?.let {
            val text = extractText(it, "text")
            if (text.isNotBlank()) {
                handleCompletedText(text)
            }
        }
    }

    private fun handleCompletedText(text: String) {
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
        stopListening()
    }

    private fun extractText(json: String, key: String): String {
        return try {
            JSONObject(json).optString(key, "").trim()
        } catch (_: Exception) {
            ""
        }
    }
}
