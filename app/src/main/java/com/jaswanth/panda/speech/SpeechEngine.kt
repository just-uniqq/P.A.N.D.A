package com.jaswanth.panda.speech

import kotlinx.coroutines.flow.StateFlow

sealed interface SpeechState {
    data object Idle : SpeechState
    data object Initializing : SpeechState
    data object Ready : SpeechState
    data object Listening : SpeechState
    data class PartialResult(val text: String) : SpeechState
    data class FinalResult(val text: String) : SpeechState
    data class Error(val message: String) : SpeechState
}

interface SpeechEngine {
    val state: StateFlow<SpeechState>
    val droppedWords: StateFlow<List<String>>
    val currentModelPath: StateFlow<String>
    val isGrammarEnabled: StateFlow<Boolean>

    fun init(onReady: () -> Unit, onError: (String) -> Unit)
    fun setGrammarEnabled(enabled: Boolean)
    fun switchModel(modelAssetPath: String, onReady: () -> Unit, onError: (String) -> Unit)
    fun startListening(onResult: (String) -> Unit)
    fun stopListening()
    fun destroy()
}
