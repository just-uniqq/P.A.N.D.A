package com.jaswanth.panda.windows

import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

enum class JarvisState {
    IDLE,
    WAKE_LISTENING,
    LISTENING,
    FINALIZING,
    EXECUTING,
    AWAITING_CONFIRMATION,
    ERROR
}

data class ConversationEvent(
    val speaker: String,
    val text: String,
    val operationId: String? = null,
    val isSuccess: Boolean = true
)

sealed interface SpeechBackendEvent {
    data class Ready(val culture: String) : SpeechBackendEvent
    data class MicLevel(val level: Float) : SpeechBackendEvent
    data class Partial(val text: String) : SpeechBackendEvent
    data class Final(val text: String, val confidence: Float = 1.0f) : SpeechBackendEvent
    /** Windows rejected a hypothesis; this is not a recognized utterance. */
    data object NoMatch : SpeechBackendEvent
    data class Error(val message: String) : SpeechBackendEvent
}

interface WindowsSpeechBackend {
    fun start(onEvent: (SpeechBackendEvent) -> Unit)
    fun pause()
    fun resume()
    fun stop()
}

interface WindowsTtsSpeaker {
    fun speak(message: String)
}

object JarvisWakeMatcher {
    val wakePhrases = listOf(
        "hey panda",
        "oye panda",
        "panda",
        "hey paanda",
        "oye paanda",
        "paanda",
        "hey penda",
        "oye penda",
        "penda"
    )

    val stopConversationPhrases = setOf(
        "stop",
        "exit",
        "quit",
        "stop listening",
        "go to sleep",
        "sleep",
        "bye panda",
        "goodbye panda"
    )

    fun detectWakeAndRemainder(transcript: String): Pair<Boolean, String> {
        val clean = transcript.lowercase().trim()
        if (clean.isBlank() || clean == "[unk]") return false to ""

        for (phrase in wakePhrases) {
            val regex = Regex("(^|\\s+)${Regex.escape(phrase)}(\\s+|$)")
            val match = regex.find(clean)
            if (match != null) {
                val remainder = clean.substring(match.range.last + 1).trim()
                return true to remainder
            }
        }
        return false to ""
    }

    fun isStopConversation(transcript: String): Boolean {
        val clean = transcript.lowercase().trim()
        return stopConversationPhrases.contains(clean)
    }
}

class WindowsSapiSpeechBackend : WindowsSpeechBackend {
    private val isPaused = AtomicBoolean(false)
    private val isStopped = AtomicBoolean(false)
    private var speechProcess: Process? = null
    private var speechScriptFile: File? = null

    override fun start(onEvent: (SpeechBackendEvent) -> Unit) {
        stop()
        isStopped.set(false)
        isPaused.set(false)

        val script = """
            ${'$'}ErrorActionPreference = 'Stop'
            ${'$'}code = @'
            using System;
            using System.Globalization;
            using System.Linq;
            using System.Speech.Recognition;
            using System.Threading;

            public static class PandaSpeechBridge {
                public static void Run() {
                    var recognizers = SpeechRecognitionEngine.InstalledRecognizers();
                    if (recognizers.Count == 0) {
                        Console.WriteLine("ERROR:No offline Windows Speech Recognizer installed.");
                        Console.Out.Flush();
                        return;
                    }
                    var info = recognizers.FirstOrDefault(r => r.Culture.Name.StartsWith("en", StringComparison.OrdinalIgnoreCase))
                        ?? recognizers[0];

                    using (var rec = new SpeechRecognitionEngine(info)) {
                        rec.SetInputToDefaultAudioDevice();
                        // Use open dictation so natural command phrasings reach PANDA's
                        // offline parser. A hard-coded Choices grammar rejects valid
                        // paraphrases before PANDA can classify them.
                        var dict = new DictationGrammar();
                        rec.LoadGrammar(dict);

                        rec.AudioLevelUpdated += (s, e) => {
                            Console.WriteLine("LEVEL:" + e.AudioLevel);
                            Console.Out.Flush();
                        };
                        rec.AudioStateChanged += (s, e) => {
                            Console.WriteLine("DIAG:audio_state=" + e.AudioState);
                            Console.Out.Flush();
                        };
                        rec.SpeechHypothesized += (s, e) => {
                            if (e.Result != null && !string.IsNullOrWhiteSpace(e.Result.Text)) {
                                Console.WriteLine("PARTIAL:" + e.Result.Text);
                                Console.Out.Flush();
                            }
                        };
                        rec.SpeechRecognized += (s, e) => {
                            if (e.Result != null && !string.IsNullOrWhiteSpace(e.Result.Text)) {
                                var conf = e.Result.Confidence.ToString("0.00", CultureInfo.InvariantCulture);
                                Console.WriteLine("FINAL:" + conf + "|" + e.Result.Text);
                                Console.Out.Flush();
                            }
                        };
                        rec.SpeechRecognitionRejected += (s, e) => {
                            // A rejected hypothesis is not a final transcript. Treating it
                            // as FINAL made the session repeatedly ask users to repeat.
                            Console.WriteLine("NOMATCH:");
                            Console.Out.Flush();
                        };
                        rec.RecognizeCompleted += (s, e) => {
                            if (e.Error != null) {
                                Console.WriteLine("ERROR:" + e.Error.Message);
                                Console.Out.Flush();
                            }
                        };

                        rec.RecognizeAsync(RecognizeMode.Multiple);
                        Console.WriteLine("READY:" + info.Culture.Name);
                        Console.Out.Flush();
                        Thread.Sleep(Timeout.Infinite);
                    }
                }
            }
            '@
            try {
                Add-Type -TypeDefinition ${'$'}code -ReferencedAssemblies @('System.Speech')
                [PandaSpeechBridge]::Run()
            } catch {
                [Console]::Out.WriteLine("ERROR:" + ${'$'}_.Exception.Message)
                [Console]::Out.Flush()
            }
        """.trimIndent()

        try {
            val scriptFile = File.createTempFile("panda_speech_", ".ps1").apply {
                writeText(script, Charsets.UTF_8)
                deleteOnExit()
            }
            speechScriptFile = scriptFile

            val proc = ProcessBuilder(
                "powershell.exe",
                "-NoProfile",
                "-NonInteractive",
                "-ExecutionPolicy",
                "Bypass",
                "-File",
                scriptFile.absolutePath
            )
                .redirectErrorStream(true)
                .start()
            speechProcess = proc

            thread(isDaemon = true, name = "PandaWinSpeechReader") {
                proc.inputStream.bufferedReader().useLines { lines ->
                    for (line in lines) {
                        if (isStopped.get()) break
                        when {
                            line.startsWith("READY:") -> {
                                onEvent(SpeechBackendEvent.Ready(line.removePrefix("READY:").trim()))
                            }
                            line.startsWith("LEVEL:") -> {
                                if (!isPaused.get()) {
                                    val lvl = line.removePrefix("LEVEL:").trim().toFloatOrNull() ?: 0f
                                    onEvent(SpeechBackendEvent.MicLevel((lvl / 100f).coerceIn(0f, 1f)))
                                }
                            }
                            line.startsWith("PARTIAL:") -> {
                                if (!isPaused.get()) {
                                    onEvent(SpeechBackendEvent.Partial(line.removePrefix("PARTIAL:").trim()))
                                }
                            }
                            line.startsWith("FINAL:") -> {
                                if (!isPaused.get()) {
                                    val payload = line.removePrefix("FINAL:")
                                    val sep = payload.indexOf('|')
                                    if (sep > 0) {
                                        val conf = payload.substring(0, sep).toFloatOrNull() ?: 1.0f
                                        val text = payload.substring(sep + 1).trim()
                                        onEvent(SpeechBackendEvent.Final(text, conf))
                                    } else {
                                        onEvent(SpeechBackendEvent.Final(payload.trim(), 1.0f))
                                    }
                                }
                            }
                            line.startsWith("NOMATCH:") -> {
                                if (!isPaused.get()) onEvent(SpeechBackendEvent.NoMatch)
                            }
                            line.startsWith("ERROR:") -> {
                                onEvent(SpeechBackendEvent.Error(line.removePrefix("ERROR:").trim()))
                            }
                            line.startsWith("DIAG:") -> {
                                // Sanitized audio state diagnostic (no audio samples or PII)
                            }
                            line.isNotBlank() -> {
                                onEvent(SpeechBackendEvent.Error(line.trim()))
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) {
            onEvent(SpeechBackendEvent.Error(e.message ?: "Failed to start Windows Speech"))
        }
    }

    override fun pause() {
        isPaused.set(true)
    }

    override fun resume() {
        isPaused.set(false)
    }

    override fun stop() {
        isStopped.set(true)
        try { speechProcess?.destroyForcibly() } catch (_: Exception) {}
        speechProcess = null
        try { speechScriptFile?.delete() } catch (_: Exception) {}
        speechScriptFile = null
    }
}

class WindowsSapiTtsSpeaker : WindowsTtsSpeaker {
    override fun speak(message: String) {
        if (message.isBlank()) return
        val safeMsg = message.replace("'", " ").replace("\"", " ")
        try {
            val script = "Add-Type -AssemblyName System.Speech; " +
                "\$s = New-Object System.Speech.Synthesis.SpeechSynthesizer; " +
                "\$s.Rate = 1; \$s.Speak('$safeMsg')"
            ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-Command", script)
                .redirectErrorStream(true)
                .start()
                .waitFor()
        } catch (_: Exception) {}
    }
}

interface WindowsVoiceListener {
    fun onStateChanged(state: JarvisState, statusText: String)
    fun onMicLevel(rms: Float)
    fun onPartialTranscript(text: String)
    fun onLastResultChanged(operationId: String, summary: String, isSuccess: Boolean)
    fun onConversationEvent(event: ConversationEvent)
}

/**
 * Deterministic hands-free JARVIS voice session state machine:
 * Idle -> WakeListening / Listening -> Finalizing -> Executing -> Listening (or AwaitingConfirmation).
 */
class WindowsVoiceSession(
    private val parser: WindowsCommandParser,
    private val executor: WindowsCommandExecutor,
    private val listener: WindowsVoiceListener,
    private val speechBackend: WindowsSpeechBackend = WindowsSapiSpeechBackend(),
    private val ttsSpeaker: WindowsTtsSpeaker = WindowsSapiTtsSpeaker(),
    private val duplicateWindowMs: Long = 1500L,
    private val minAsrConfidence: Float = 0.45f,
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) {
    private val transitionLock = Any()
    private val isShuttingDown = AtomicBoolean(false)

    @Volatile
    var currentState: JarvisState = JarvisState.IDLE
        private set

    @Volatile
    var currentLanguage: String = "en"

    @Volatile
    var voiceRepliesEnabled: Boolean = true

    private var desiredMode: JarvisState = JarvisState.WAKE_LISTENING
    private var backendStarted = false
    private var backendReady = false
    private var handsFreeActive = false
    private var pendingConfirmationCommand: WindowsCommand? = null

    private var lastFinalNormalized: String = ""
    private var lastFinalTimeMs: Long = 0L

    fun startAsync(@Suppress("UNUSED_PARAMETER") preferredModelName: String = "windows-sapi") {
        desiredMode = JarvisState.WAKE_LISTENING
        ensureBackendStarted("Starting offline Windows voice engine...")
    }

    fun startHandsFreeSession() {
        synchronized(transitionLock) {
            handsFreeActive = true
            desiredMode = JarvisState.LISTENING
            pendingConfirmationCommand = null
        }
        if (!backendStarted) {
            ensureBackendStarted("Starting hands-free listening...")
        } else if (backendReady) {
            speechBackend.resume()
            updateState(JarvisState.LISTENING, "Listening hands-free... (say \"stop\" to end)")
        } else {
            updateState(JarvisState.IDLE, "Initializing voice engine...")
        }
    }

    fun startWakeStandby() {
        synchronized(transitionLock) {
            handsFreeActive = false
            desiredMode = JarvisState.WAKE_LISTENING
            pendingConfirmationCommand = null
        }
        if (!backendStarted) {
            ensureBackendStarted("Starting wake-word standby...")
        } else if (backendReady) {
            speechBackend.resume()
            updateState(JarvisState.WAKE_LISTENING, "Standby: say \"Hey Panda\", \"Oye Panda\", or \"Panda\"")
        }
    }

    fun stopHandsFreeSession() {
        synchronized(transitionLock) {
            handsFreeActive = false
            desiredMode = JarvisState.IDLE
            pendingConfirmationCommand = null
            backendStarted = false
            backendReady = false
        }
        speechBackend.stop()
        listener.onMicLevel(0f)
        listener.onPartialTranscript("")
        updateState(JarvisState.IDLE, "Hands-free session stopped. Click Start to begin.")
    }

    fun submitManualText(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        thread(isDaemon = true, name = "PandaManualExec") {
            executeTextSynchronized(trimmed, fromVoice = false, resumeHandsFreeAfter = handsFreeActive)
        }
    }

    fun confirmPendingAction() {
        val pending = synchronized(transitionLock) {
            if (currentState != JarvisState.AWAITING_CONFIRMATION) return
            val cmd = pendingConfirmationCommand
            pendingConfirmationCommand = null
            cmd
        } ?: return

        thread(isDaemon = true, name = "PandaConfirmExec") {
            runExecutionAndResume(pending, fromVoice = true, resumeHandsFree = handsFreeActive)
        }
    }

    fun cancelPendingAction() {
        synchronized(transitionLock) {
            if (currentState != JarvisState.AWAITING_CONFIRMATION) return
            pendingConfirmationCommand = null
        }
        listener.onConversationEvent(ConversationEvent("P.A.N.D.A", "Action cancelled.", null, true))
        listener.onLastResultChanged("CANCELLED", "Action cancelled", true)
        resumeAfterTurn(handsFreeActive)
    }

    fun handleBackendEvent(event: SpeechBackendEvent) {
        when (event) {
            is SpeechBackendEvent.Ready -> {
                backendReady = true
                when (desiredMode) {
                    JarvisState.LISTENING -> {
                        speechBackend.resume()
                        updateState(JarvisState.LISTENING, "Listening hands-free... (say \"stop\" to end)")
                    }
                    JarvisState.WAKE_LISTENING -> {
                        speechBackend.resume()
                        updateState(
                            JarvisState.WAKE_LISTENING,
                            "Ready (${event.culture}). Say \"Hey Panda\", \"Oye Panda\", or \"Panda\"."
                        )
                    }
                    else -> updateState(JarvisState.IDLE, "Ready (${event.culture}).")
                }
            }
            is SpeechBackendEvent.MicLevel -> listener.onMicLevel(event.level)
            is SpeechBackendEvent.Partial -> {
                if (currentState == JarvisState.LISTENING) {
                    listener.onPartialTranscript(event.text)
                }
            }
            is SpeechBackendEvent.NoMatch -> {
                // Resume the visual listening prompt without logging a fake command or
                // interrupting the hands-free session with repeated TTS clarifications.
                if (currentState == JarvisState.LISTENING) {
                    listener.onPartialTranscript("")
                }
            }
            is SpeechBackendEvent.Final -> onFinalSpeech(event.text, event.confidence)
            is SpeechBackendEvent.Error -> {
                synchronized(transitionLock) {
                    handsFreeActive = false
                    backendStarted = false
                    backendReady = false
                    pendingConfirmationCommand = null
                }
                listener.onPartialTranscript("")
                listener.onMicLevel(0f)
                listener.onConversationEvent(ConversationEvent("P.A.N.D.A", "Voice error: ${event.message}", "ERROR", false))
                updateState(JarvisState.ERROR, "Microphone/ASR error: ${event.message}")
            }
        }
    }

    fun shutdown() {
        isShuttingDown.set(true)
        synchronized(transitionLock) {
            handsFreeActive = false
            backendStarted = false
            backendReady = false
        }
        speechBackend.stop()
    }

    private fun ensureBackendStarted(statusMsg: String) {
        synchronized(transitionLock) {
            if (backendStarted) return
            backendStarted = true
            backendReady = false
        }
        updateState(JarvisState.IDLE, statusMsg)
        speechBackend.start { event ->
            if (!isShuttingDown.get()) {
                handleBackendEvent(event)
            }
        }
    }

    private fun onFinalSpeech(rawText: String, confidence: Float) {
        val trimmed = rawText.trim()
        val stateBefore = synchronized(transitionLock) {
            if (currentState != JarvisState.WAKE_LISTENING && currentState != JarvisState.LISTENING) {
                return
            }
            // Deduplicate identical final transcripts within duplicateWindowMs
            val now = clockMs()
            val norm = trimmed.lowercase()
            if (norm.isNotEmpty() && norm == lastFinalNormalized && (now - lastFinalTimeMs) < duplicateWindowMs) {
                return
            }
            lastFinalNormalized = norm
            lastFinalTimeMs = now

            if (currentState == JarvisState.LISTENING) {
                currentState = JarvisState.FINALIZING
            }
            currentState
        }

        listener.onPartialTranscript("")

        if (stateBefore == JarvisState.WAKE_LISTENING) {
            val (woke, remainder) = JarvisWakeMatcher.detectWakeAndRemainder(trimmed)
            if (woke) {
                synchronized(transitionLock) {
                    handsFreeActive = true
                    desiredMode = JarvisState.LISTENING
                }
                listener.onConversationEvent(ConversationEvent("You (Voice)", trimmed, null, true))
                if (remainder.isNotBlank()) {
                    executeTextSynchronized(remainder, fromVoice = true, resumeHandsFreeAfter = true)
                } else {
                    speakAndResume("Yes, I'm listening.", resumeHandsFree = true)
                }
            }
            return
        }

        // stateBefore == LISTENING (now FINALIZING)
        if (trimmed.isBlank() || trimmed == "[unk]" || confidence < minAsrConfidence) {
            listener.onConversationEvent(
                ConversationEvent("P.A.N.D.A", "Unclear speech. Please repeat your command.", "CLARIFY", false)
            )
            listener.onLastResultChanged("CLARIFY", "Unclear speech — please repeat", false)
            speakAndResume("Please repeat that.", resumeHandsFree = true)
            return
        }

        executeTextSynchronized(trimmed, fromVoice = true, resumeHandsFreeAfter = true)
    }

    private fun executeTextSynchronized(text: String, fromVoice: Boolean, resumeHandsFreeAfter: Boolean) {
        if (fromVoice) {
            listener.onConversationEvent(ConversationEvent("You (Voice)", text, null, true))
        } else {
            listener.onConversationEvent(ConversationEvent("You (Manual)", text, null, true))
        }

        if (JarvisWakeMatcher.isStopConversation(text)) {
            synchronized(transitionLock) {
                handsFreeActive = false
                desiredMode = JarvisState.WAKE_LISTENING
                pendingConfirmationCommand = null
            }
            listener.onConversationEvent(
                ConversationEvent("P.A.N.D.A", "Hands-free stopped. Standing by for wake word.", "STOP", true)
            )
            listener.onLastResultChanged("STOP", "Hands-free stopped", true)
            if (fromVoice && voiceRepliesEnabled) {
                speechBackend.pause()
                ttsSpeaker.speak("Standing by.")
                speechBackend.resume()
            }
            if (backendReady) {
                updateState(JarvisState.WAKE_LISTENING, "Standby: say \"Hey Panda\", \"Oye Panda\", or \"Panda\"")
            } else {
                updateState(JarvisState.IDLE, "Stopped.")
            }
            return
        }

        // Strip leading wake phrase if user repeated it while already in LISTENING
        val (woke, remainder) = JarvisWakeMatcher.detectWakeAndRemainder(text)
        val effectiveText = if (woke) {
            if (remainder.isBlank()) {
                speakAndResume("Yes, I'm listening.", resumeHandsFree = resumeHandsFreeAfter)
                return
            }
            remainder
        } else {
            text
        }

        val cmd = parser.parse(effectiveText, currentLanguage)
        if (cmd is WindowsCommand.LockScreen) {
            synchronized(transitionLock) {
                pendingConfirmationCommand = cmd
            }
            speechBackend.pause()
            updateState(JarvisState.AWAITING_CONFIRMATION, "Confirm: Lock Windows PC? Click Confirm or Cancel.")
            listener.onConversationEvent(
                ConversationEvent("P.A.N.D.A", "Confirmation required: Lock Windows PC?", cmd.commandId, false)
            )
            listener.onLastResultChanged(cmd.commandId, "Awaiting confirmation to lock PC", false)
            return
        }

        runExecutionAndResume(cmd, fromVoice, resumeHandsFreeAfter)
    }

    private fun runExecutionAndResume(cmd: WindowsCommand, fromVoice: Boolean, resumeHandsFree: Boolean) {
        speechBackend.pause()
        updateState(JarvisState.EXECUTING, "Executing ${cmd.commandId}...")

        try {
            val result = executor.execute(cmd)
            listener.onConversationEvent(ConversationEvent("P.A.N.D.A", result.message, cmd.commandId, result.success))
            listener.onLastResultChanged(cmd.commandId, result.message, result.success)
            if (voiceRepliesEnabled && fromVoice && result.message.isNotBlank()) {
                ttsSpeaker.speak(result.message)
            }
        } catch (e: Exception) {
            val errMsg = e.message ?: "Execution failed"
            listener.onConversationEvent(ConversationEvent("P.A.N.D.A", errMsg, cmd.commandId, false))
            listener.onLastResultChanged(cmd.commandId, errMsg, false)
        } finally {
            resumeAfterTurn(resumeHandsFree)
        }
    }

    private fun speakAndResume(message: String, resumeHandsFree: Boolean) {
        speechBackend.pause()
        if (voiceRepliesEnabled) {
            ttsSpeaker.speak(message)
        }
        resumeAfterTurn(resumeHandsFree)
    }

    private fun resumeAfterTurn(resumeHandsFree: Boolean) {
        if (currentState == JarvisState.ERROR) return
        if (resumeHandsFree && handsFreeActive && backendReady) {
            speechBackend.resume()
            updateState(JarvisState.LISTENING, "Listening hands-free... (say \"stop\" to end)")
        } else if (desiredMode == JarvisState.WAKE_LISTENING && backendReady) {
            speechBackend.resume()
            updateState(JarvisState.WAKE_LISTENING, "Standby: say \"Hey Panda\", \"Oye Panda\", or \"Panda\"")
        } else {
            updateState(JarvisState.IDLE, if (backendReady) "Ready." else "Voice engine not ready.")
        }
    }

    private fun updateState(newState: JarvisState, status: String) {
        currentState = newState
        listener.onStateChanged(newState, status)
    }
}
