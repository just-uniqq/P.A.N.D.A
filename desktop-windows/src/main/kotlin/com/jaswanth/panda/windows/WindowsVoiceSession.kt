package com.jaswanth.panda.windows

import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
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
    data class Final(
        val text: String,
        val confidence: Float = 1.0f,
        val clipMs: Long = 0L,
        val whisperMs: Long = 0L,
        val modelId: String = "",
        val peakLevel: Float = 0f,
        val noiseFloor: Float = 0f,
        val threshold: Float = 0f
    ) : SpeechBackendEvent
    /** Windows rejected a hypothesis; this is not a recognized utterance. */
    data object NoMatch : SpeechBackendEvent
    data class Diagnostic(val stage: String, val detail: String) : SpeechBackendEvent
    data class ModelFallback(
        val fromModel: WhisperModelOption,
        val toModel: WhisperModelOption,
        val reason: String
    ) : SpeechBackendEvent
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

        val mics = try {
            WindowsAudioCapture().probeInputDevices()
        } catch (_: Exception) {
            emptyList()
        }
        if (mics.isEmpty()) {
            onEvent(SpeechBackendEvent.Diagnostic("MIC", "No 16kHz mono input device found by JVM AudioSystem (check Windows Mic Privacy & default recording device)"))
        } else {
            onEvent(SpeechBackendEvent.Diagnostic("MIC", "Detected: ${mics.first()} (${mics.size} input)"))
        }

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
                    var available = string.Join(", ", recognizers.Select(r => r.Culture.Name));
                    Console.WriteLine("DIAG:RECOGNIZERS|" + available);
                    Console.Out.Flush();

                    var info = recognizers.FirstOrDefault(r => r.Culture.Name.StartsWith("en", StringComparison.OrdinalIgnoreCase))
                        ?? recognizers[0];
                    Console.WriteLine("DIAG:CULTURE|" + info.Culture.Name + " (" + info.Name + ")");
                    Console.Out.Flush();

                    using (var rec = new SpeechRecognitionEngine(info)) {
                        rec.SetInputToDefaultAudioDevice();
                        Console.WriteLine("DIAG:INPUT|Default Windows audio device opened");
                        Console.Out.Flush();

                        // Load both a PANDA command bias grammar and open DictationGrammar so
                        // Windows SAPI recognizes short commands reliably while still accepting
                        // natural paraphrases for PANDA's offline parser.
                        var commandChoices = new Choices(new string[] {
                            "hey panda", "oye panda", "panda",
                            "stop", "stop listening", "go to sleep", "exit", "quit",
                            "open chrome", "open browser", "open notepad", "open calculator",
                            "open file explorer", "open explorer", "open settings", "open task manager",
                            "open command prompt", "open terminal", "open paint", "open edge",
                            "volume up", "increase volume", "turn up volume",
                            "volume down", "decrease volume", "turn down volume",
                            "mute", "unmute", "mute volume",
                            "brightness up", "brightness down",
                            "lock pc", "lock screen", "take screenshot", "screenshot",
                            "what time is it", "tell me the time"
                        });
                        var cmdGrammar = new Grammar(new GrammarBuilder(commandChoices));
                        cmdGrammar.Name = "PandaCommands";
                        cmdGrammar.Weight = 1.0f;
                        rec.LoadGrammar(cmdGrammar);

                        var dict = new DictationGrammar();
                        dict.Name = "OpenDictation";
                        dict.Weight = 0.25f;
                        rec.LoadGrammar(dict);
                        Console.WriteLine("DIAG:GRAMMAR|PandaCommands + DictationGrammar (" + info.Culture.Name + ")");
                        Console.Out.Flush();

                        rec.AudioLevelUpdated += (s, e) => {
                            Console.WriteLine("LEVEL:" + e.AudioLevel);
                            Console.Out.Flush();
                        };
                        rec.AudioStateChanged += (s, e) => {
                            Console.WriteLine("DIAG:AUDIO_STATE|" + e.AudioState);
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
                            var rejConf = e.Result != null ? e.Result.Confidence.ToString("0.00", CultureInfo.InvariantCulture) : "0.00";
                            var rejText = (e.Result != null && !string.IsNullOrWhiteSpace(e.Result.Text)) ? e.Result.Text : "";
                            Console.WriteLine("NOMATCH:" + rejConf + "|" + rejText);
                            Console.Out.Flush();
                        };
                        rec.RecognizeCompleted += (s, e) => {
                            if (e.Error != null) {
                                Console.WriteLine("ERROR:" + e.Error.Message);
                                Console.Out.Flush();
                            } else if (e.Cancelled) {
                                Console.WriteLine("DIAG:RECOGNIZER_STOPPED|Cancelled");
                                Console.Out.Flush();
                            } else {
                                Console.WriteLine("DIAG:RECOGNIZER_STOPPED|Completed unexpectedly");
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
                                if (!isPaused.get()) {
                                    val payload = line.removePrefix("NOMATCH:").trim()
                                    if (payload.isNotEmpty()) {
                                        onEvent(SpeechBackendEvent.Diagnostic("NOMATCH", "Rejected ($payload)"))
                                    }
                                    onEvent(SpeechBackendEvent.NoMatch)
                                }
                            }
                            line.startsWith("ERROR:") -> {
                                onEvent(SpeechBackendEvent.Error(line.removePrefix("ERROR:").trim()))
                            }
                            line.startsWith("DIAG:") -> {
                                val payload = line.removePrefix("DIAG:")
                                val sep = payload.indexOf('|')
                                if (sep > 0) {
                                    onEvent(
                                        SpeechBackendEvent.Diagnostic(
                                            payload.substring(0, sep).trim(),
                                            payload.substring(sep + 1).trim()
                                        )
                                    )
                                } else {
                                    onEvent(SpeechBackendEvent.Diagnostic("DIAG", payload.trim()))
                                }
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

enum class SpeechBackendType(val label: String) {
    WHISPER("Whisper (Offline)"),
    SAPI("Windows SAPI")
}

interface WindowsVoiceListener {
    fun onStateChanged(state: JarvisState, statusText: String)
    fun onMicLevel(rms: Float)
    fun onPartialTranscript(text: String)
    fun onLastResultChanged(operationId: String, summary: String, isSuccess: Boolean)
    fun onConversationEvent(event: ConversationEvent)
    fun onDiagnostic(stage: String, detail: String) {}
    fun onBackendChanged(backend: SpeechBackendType) {}
    fun onWhisperModelChanged(model: WhisperModelOption) {}
}

/**
 * Deterministic hands-free JARVIS voice session state machine:
 * Idle -> WakeListening / Listening -> Finalizing -> Executing -> Listening (or AwaitingConfirmation).
 */
class WindowsVoiceSession(
    private val parser: WindowsCommandParser,
    private val executor: WindowsCommandExecutor,
    private val listener: WindowsVoiceListener,
    speechBackend: WindowsSpeechBackend? = null,
    private val ttsSpeaker: WindowsTtsSpeaker = WindowsSapiTtsSpeaker(),
    private val duplicateWindowMs: Long = 1500L,
    private val minAsrConfidence: Float = 0.45f,
    private val silenceCommitMs: Long = 3000L,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
    private val speechLabLogger: SpeechLabLogger = SpeechLabLogger(),
    private val backendFactory: ((SpeechBackendType) -> WindowsSpeechBackend)? = null
) {
    private val transitionLock = Any()
    private val isShuttingDown = AtomicBoolean(false)
    private val silenceScheduler = Executors.newSingleThreadScheduledExecutor { r ->
        Thread(r, "PandaSilenceCommit").apply { isDaemon = true }
    }

    @Volatile
    var activeBackendType: SpeechBackendType = SpeechBackendType.WHISPER
        private set

    @Volatile
    var activeWhisperModel: WhisperModelOption = WhisperModelOption.BASE_EN
        private set

    private fun createBackend(type: SpeechBackendType): WindowsSpeechBackend {
        return backendFactory?.invoke(type) ?: when (type) {
            SpeechBackendType.WHISPER -> WhisperSpeechBackend(
                speechLabLogger = speechLabLogger,
                initialModel = activeWhisperModel
            )
            SpeechBackendType.SAPI -> WindowsSapiSpeechBackend()
        }
    }

    private var activeBackend: WindowsSpeechBackend = speechBackend ?: createBackend(activeBackendType)
    private var hasFallenBackToSapi = false

    @Volatile
    var currentState: JarvisState = JarvisState.IDLE
        private set

    @Volatile
    var currentLanguage: String = "en"
        set(value) {
            field = value
            (activeBackend as? WhisperSpeechBackend)?.currentPack = value
        }

    @Volatile
    var voiceRepliesEnabled: Boolean = true

    private var desiredMode: JarvisState = JarvisState.WAKE_LISTENING
    private var backendStarted = false
    private var backendReady = false
    private var handsFreeActive = false
    private var pendingConfirmationCommand: WindowsCommand? = null

    private var lastFinalNormalized: String = ""
    private var lastFinalTimeMs: Long = 0L
    private var pendingPartialText: String? = null
    private var pendingPartialGeneration: Long = 0L
    private var pendingSilenceTask: ScheduledFuture<*>? = null

    fun startAsync(@Suppress("UNUSED_PARAMETER") preferredModelName: String = "whisper") {
        desiredMode = JarvisState.WAKE_LISTENING
        ensureBackendStarted("Starting offline ${activeBackendType.label} voice engine...")
    }

    fun setKeepLastClips(enabled: Boolean) {
        speechLabLogger.keepLastClips = enabled
    }

    fun setWhisperModel(model: WhisperModelOption) {
        val restartWhisper: Boolean
        val oldBackend: WindowsSpeechBackend
        synchronized(transitionLock) {
            activeWhisperModel = model
            oldBackend = activeBackend
            (oldBackend as? WhisperSpeechBackend)?.activeModel = model
            restartWhisper = activeBackendType == SpeechBackendType.WHISPER &&
                (backendStarted || handsFreeActive || desiredMode == JarvisState.LISTENING || desiredMode == JarvisState.WAKE_LISTENING)
            if (restartWhisper) {
                backendStarted = false
                backendReady = false
                pendingConfirmationCommand = null
                cancelPendingSilenceLocked()
            }
        }
        listener.onWhisperModelChanged(model)
        listener.onDiagnostic("MODEL", "Selected ${model.label}")
        if (restartWhisper) {
            oldBackend.stop()
            ensureBackendStarted("Loading Whisper (${model.id})...")
        }
    }

    fun switchSpeechBackend(target: SpeechBackendType) {
        val oldBackend: WindowsSpeechBackend
        val shouldStart: Boolean
        val targetMode: JarvisState
        synchronized(transitionLock) {
            oldBackend = activeBackend
            backendStarted = false
            backendReady = false
            pendingConfirmationCommand = null
            cancelPendingSilenceLocked()
            activeBackendType = target
            activeBackend = createBackend(target)
            (activeBackend as? WhisperSpeechBackend)?.currentPack = currentLanguage
            targetMode = desiredMode
            shouldStart = targetMode == JarvisState.LISTENING || targetMode == JarvisState.WAKE_LISTENING || handsFreeActive
        }
        oldBackend.stop()
        listener.onPartialTranscript("")
        listener.onMicLevel(0f)
        listener.onBackendChanged(target)
        listener.onDiagnostic("BACKEND", "Switched to ${target.label}")
        if (shouldStart) {
            ensureBackendStarted("Starting ${target.label}...")
        } else {
            updateState(JarvisState.IDLE, "Backend: ${target.label}")
        }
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
            activeBackend.resume()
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
            cancelPendingSilenceLocked()
        }
        if (!backendStarted) {
            ensureBackendStarted("Starting wake-word standby...")
        } else if (backendReady) {
            activeBackend.resume()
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
            cancelPendingSilenceLocked()
        }
        activeBackend.stop()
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
                        activeBackend.resume()
                        updateState(JarvisState.LISTENING, "Listening hands-free... (say \"stop\" to end)")
                    }
                    JarvisState.WAKE_LISTENING -> {
                        activeBackend.resume()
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
                if (currentState == JarvisState.LISTENING || currentState == JarvisState.WAKE_LISTENING) {
                    listener.onPartialTranscript(event.text)
                    if (currentState == JarvisState.LISTENING && event.text.isNotBlank() && silenceCommitMs > 0L) {
                        synchronized(transitionLock) {
                            scheduleSilenceCommitLocked(event.text.trim())
                        }
                    }
                }
            }
            is SpeechBackendEvent.NoMatch -> {
                // Resume the visual listening prompt without logging a fake command or
                // interrupting the hands-free session with repeated TTS clarifications.
                if (currentState == JarvisState.LISTENING) {
                    listener.onPartialTranscript("")
                    listener.onDiagnostic("ASR", "NoMatch (speech rejected — still listening)")
                }
            }
            is SpeechBackendEvent.Diagnostic -> {
                listener.onDiagnostic(event.stage, event.detail)
            }
            is SpeechBackendEvent.ModelFallback -> {
                synchronized(transitionLock) {
                    activeWhisperModel = event.toModel
                }
                listener.onWhisperModelChanged(event.toModel)
                listener.onDiagnostic("MODEL", "Fallback -> ${event.toModel.id} (${event.reason})")
                listener.onConversationEvent(
                    ConversationEvent(
                        "P.A.N.D.A",
                        "Whisper model ${event.fromModel.id} ${event.reason}; falling back to ${event.toModel.id}.",
                        "MODEL_FALLBACK",
                        false
                    )
                )
            }
            is SpeechBackendEvent.Final -> onFinalSpeech(
                event.text,
                event.confidence,
                event.clipMs,
                event.whisperMs,
                event.modelId,
                event.peakLevel,
                event.noiseFloor,
                event.threshold
            )
            is SpeechBackendEvent.Error -> {
                if (activeBackendType == SpeechBackendType.WHISPER &&
                    event.message.contains("Missing", ignoreCase = true) &&
                    !hasFallenBackToSapi
                ) {
                    hasFallenBackToSapi = true
                    listener.onConversationEvent(
                        ConversationEvent("P.A.N.D.A", "${event.message} Falling back to Windows SAPI.", "FALLBACK", false)
                    )
                    listener.onDiagnostic("BACKEND", "Fallback to SAPI: ${event.message}")
                    switchSpeechBackend(SpeechBackendType.SAPI)
                    return
                }
                synchronized(transitionLock) {
                    handsFreeActive = false
                    backendStarted = false
                    backendReady = false
                    pendingConfirmationCommand = null
                    cancelPendingSilenceLocked()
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
            cancelPendingSilenceLocked()
        }
        silenceScheduler.shutdownNow()
        activeBackend.stop()
    }

    private fun ensureBackendStarted(statusMsg: String) {
        val backendToStart = synchronized(transitionLock) {
            if (backendStarted) return
            backendStarted = true
            backendReady = false
            (activeBackend as? WhisperSpeechBackend)?.currentPack = currentLanguage
            activeBackend
        }
        updateState(JarvisState.IDLE, statusMsg)
        backendToStart.start { event ->
            if (!isShuttingDown.get()) {
                handleBackendEvent(event)
            }
        }
    }

    private fun resolvedModelLabel(eventModelId: String): String {
        if (eventModelId.isNotBlank()) return eventModelId
        return if (activeBackendType == SpeechBackendType.WHISPER) activeWhisperModel.id else "sapi"
    }

    private fun onFinalSpeech(
        rawText: String,
        confidence: Float,
        clipMs: Long = 0L,
        whisperMs: Long = 0L,
        modelId: String = "",
        peakLevel: Float = 0f,
        noiseFloor: Float = 0f,
        threshold: Float = 0f
    ) {
        val trimmed = rawText.trim()
        val isLowConfOrEmpty = trimmed.isBlank() || trimmed == "[unk]" || confidence < minAsrConfidence
        val stateBefore = synchronized(transitionLock) {
            if (currentState != JarvisState.WAKE_LISTENING && currentState != JarvisState.LISTENING) {
                return
            }
            if (currentState == JarvisState.WAKE_LISTENING || !isLowConfOrEmpty) {
                cancelPendingSilenceLocked()
                // Deduplicate identical accepted final transcripts within duplicateWindowMs
                val now = clockMs()
                val norm = trimmed.lowercase()
                if (norm.isNotEmpty() && norm == lastFinalNormalized && (now - lastFinalTimeMs) < duplicateWindowMs) {
                    return
                }
                lastFinalNormalized = norm
                lastFinalTimeMs = now
            } else if (trimmed.isNotBlank() && trimmed != "[unk]" && silenceCommitMs > 0L) {
                // Keep any existing partial or low-confidence sentence armed for the silence-gap commit
                val candidate = if (pendingPartialText.isNullOrBlank()) trimmed else pendingPartialText!!
                scheduleSilenceCommitLocked(candidate)
            }

            if (currentState == JarvisState.LISTENING) {
                currentState = JarvisState.FINALIZING
            }
            currentState
        }

        if (stateBefore == JarvisState.WAKE_LISTENING) {
            val (woke, remainder) = JarvisWakeMatcher.detectWakeAndRemainder(trimmed)
            if (woke) {
                listener.onPartialTranscript("")
                synchronized(transitionLock) {
                    handsFreeActive = true
                    desiredMode = JarvisState.LISTENING
                }
                listener.onConversationEvent(ConversationEvent("You (Voice)", trimmed, null, true))
                if (remainder.isNotBlank()) {
                    executeTextSynchronized(
                        remainder,
                        fromVoice = true,
                        resumeHandsFreeAfter = true,
                        clipMs = clipMs,
                        whisperMs = whisperMs,
                        modelId = modelId,
                        peakLevel = peakLevel,
                        noiseFloor = noiseFloor,
                        threshold = threshold
                    )
                } else {
                    speechLabLogger.logTurn(trimmed, "wake", clipMs, whisperMs, resolvedModelLabel(modelId), peakLevel, noiseFloor, threshold)
                    speakAndResume("Yes, I'm listening.", resumeHandsFree = true)
                }
            } else if (trimmed.isNotBlank()) {
                speechLabLogger.logTurn(trimmed, null, clipMs, whisperMs, resolvedModelLabel(modelId), peakLevel, noiseFloor, threshold)
                listener.onPartialTranscript(trimmed)
                listener.onDiagnostic("STANDBY", "Heard \"$trimmed\" (waiting for wake phrase)")
            }
            return
        }

        // stateBefore == LISTENING (now FINALIZING)
        val confStr = String.format(java.util.Locale.US, "%.2f", confidence)
        listener.onDiagnostic("FINAL", "\"$trimmed\" (conf=$confStr)")
        if (isLowConfOrEmpty) {
            if (trimmed.isNotBlank()) {
                speechLabLogger.logTurn(trimmed, null, clipMs, whisperMs, resolvedModelLabel(modelId), peakLevel, noiseFloor, threshold)
                listener.onPartialTranscript("$trimmed (low conf $confStr)")
            } else {
                listener.onPartialTranscript("")
            }
            listener.onLastResultChanged(
                "CLARIFY",
                if (trimmed.isBlank()) "No speech captured — still listening" else "Low confidence ($confStr): \"$trimmed\"",
                false
            )
            resumeAfterTurn(resumeHandsFree = true)
            return
        }

        listener.onPartialTranscript("")
        executeTextSynchronized(
            trimmed,
            fromVoice = true,
            resumeHandsFreeAfter = true,
            clipMs = clipMs,
            whisperMs = whisperMs,
            modelId = modelId,
            peakLevel = peakLevel,
            noiseFloor = noiseFloor,
            threshold = threshold
        )
    }

    private fun executeTextSynchronized(
        text: String,
        fromVoice: Boolean,
        resumeHandsFreeAfter: Boolean,
        clipMs: Long = 0L,
        whisperMs: Long = 0L,
        modelId: String = "",
        peakLevel: Float = 0f,
        noiseFloor: Float = 0f,
        threshold: Float = 0f
    ) {
        if (JarvisWakeMatcher.isStopConversation(text)) {
            if (fromVoice) {
                listener.onConversationEvent(ConversationEvent("You (Voice)", text, null, true))
                speechLabLogger.logTurn(text, "win_stop_session", clipMs, whisperMs, resolvedModelLabel(modelId), peakLevel, noiseFloor, threshold)
            } else {
                listener.onConversationEvent(ConversationEvent("You (Manual)", text, null, true))
            }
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
                activeBackend.pause()
                ttsSpeaker.speak("Standing by.")
                activeBackend.resume()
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
                if (fromVoice) {
                    listener.onConversationEvent(ConversationEvent("You (Voice)", text, null, true))
                    speechLabLogger.logTurn(text, "wake", clipMs, whisperMs, resolvedModelLabel(modelId), peakLevel, noiseFloor, threshold)
                } else {
                    listener.onConversationEvent(ConversationEvent("You (Manual)", text, null, true))
                }
                speakAndResume("Yes, I'm listening.", resumeHandsFree = resumeHandsFreeAfter)
                return
            }
            remainder
        } else {
            text
        }

        val cmd = parser.parse(effectiveText, currentLanguage)
        listener.onDiagnostic("PARSER", "Parsed -> ${cmd.commandId}")

        // Voice input resolving to Unknown or NonActionable must NOT be spoken or show an error
        if (fromVoice && (cmd is WindowsCommand.Unknown || cmd is WindowsCommand.NonActionable)) {
            speechLabLogger.logTurn(text, null, clipMs, whisperMs, resolvedModelLabel(modelId), peakLevel, noiseFloor, threshold)
            listener.onDiagnostic("VOICE_NOISE", "Ignored ${cmd.commandId}: \"$effectiveText\"")
            resumeAfterTurn(resumeHandsFreeAfter)
            return
        }

        if (fromVoice) {
            listener.onConversationEvent(ConversationEvent("You (Voice)", text, null, true))
            speechLabLogger.logTurn(text, cmd.commandId, clipMs, whisperMs, resolvedModelLabel(modelId), peakLevel, noiseFloor, threshold)
        } else {
            listener.onConversationEvent(ConversationEvent("You (Manual)", text, null, true))
        }

        if (cmd is WindowsCommand.LockScreen) {
            synchronized(transitionLock) {
                pendingConfirmationCommand = cmd
            }
            activeBackend.pause()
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
        activeBackend.pause()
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
        activeBackend.pause()
        if (voiceRepliesEnabled) {
            ttsSpeaker.speak(message)
        }
        resumeAfterTurn(resumeHandsFree)
    }

    private fun resumeAfterTurn(resumeHandsFree: Boolean) {
        if (currentState == JarvisState.ERROR) return
        if (resumeHandsFree && handsFreeActive && backendReady) {
            activeBackend.resume()
            updateState(JarvisState.LISTENING, "Listening hands-free... (say \"stop\" to end)")
        } else if (desiredMode == JarvisState.WAKE_LISTENING && backendReady) {
            activeBackend.resume()
            updateState(JarvisState.WAKE_LISTENING, "Standby: say \"Hey Panda\", \"Oye Panda\", or \"Panda\"")
        } else {
            updateState(JarvisState.IDLE, if (backendReady) "Ready." else "Voice engine not ready.")
        }
    }

    private fun scheduleSilenceCommitLocked(text: String) {
        pendingPartialText = text
        pendingPartialGeneration++
        val gen = pendingPartialGeneration
        pendingSilenceTask?.cancel(false)
        pendingSilenceTask = silenceScheduler.schedule(
            { commitPendingPartialOnSilence(gen) },
            silenceCommitMs,
            TimeUnit.MILLISECONDS
        )
    }

    private fun cancelPendingSilenceLocked() {
        pendingSilenceTask?.cancel(false)
        pendingSilenceTask = null
        pendingPartialText = null
        pendingPartialGeneration++
    }

    private fun commitPendingPartialOnSilence(expectedGen: Long) {
        val textToExecute = synchronized(transitionLock) {
            if (isShuttingDown.get() || currentState != JarvisState.LISTENING || !handsFreeActive) {
                return
            }
            if (expectedGen != pendingPartialGeneration) {
                return
            }
            val text = pendingPartialText?.trim().orEmpty()
            pendingPartialText = null
            pendingSilenceTask = null
            if (text.isBlank()) return

            val now = clockMs()
            val norm = text.lowercase()
            if (norm == lastFinalNormalized && (now - lastFinalTimeMs) < duplicateWindowMs) {
                return
            }
            lastFinalNormalized = norm
            lastFinalTimeMs = now
            currentState = JarvisState.FINALIZING
            text
        }

        val isStop = JarvisWakeMatcher.isStopConversation(textToExecute)
        if (!isStop) {
            val (woke, remainder) = JarvisWakeMatcher.detectWakeAndRemainder(textToExecute)
            val effectiveText = if (woke) remainder else textToExecute
            if (effectiveText.isNotBlank()) {
                val parsed = parser.parse(effectiveText, currentLanguage)
                if (parsed is WindowsCommand.Unknown ||
                    parsed is WindowsCommand.NonActionable ||
                    parsed is WindowsCommand.UnsupportedPlatform
                ) {
                    listener.onDiagnostic("SILENCE_COMMIT", "dropped: not a command")
                    listener.onPartialTranscript("")
                    resumeAfterTurn(resumeHandsFree = true)
                    return
                }
            }
        }

        listener.onDiagnostic("SILENCE_COMMIT", "\"$textToExecute\" (${silenceCommitMs}ms gap)")
        listener.onPartialTranscript("")
        executeTextSynchronized(textToExecute, fromVoice = true, resumeHandsFreeAfter = true)
    }

    private fun updateState(newState: JarvisState, status: String) {
        currentState = newState
        listener.onStateChanged(newState, status)
    }
}
