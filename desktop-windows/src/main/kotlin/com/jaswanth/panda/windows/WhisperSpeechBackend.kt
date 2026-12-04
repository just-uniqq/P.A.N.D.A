package com.jaswanth.panda.windows

import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

enum class WhisperModelOption(
    val id: String,
    val fileName: String,
    val label: String,
    val useFastGreedyFlags: Boolean
) {
    BASE_EN("base.en", "ggml-base.en.bin", "base.en (default, fastest)", true),
    SMALL("small", "ggml-small.bin", "small", true),
    LARGE_V3_TURBO(
        "large-v3-turbo-q5_0",
        "ggml-large-v3-turbo-q5_0.bin",
        "large-v3-turbo-q5_0 (experimental, very slow on CPU)",
        false
    )
}

data class WhisperVadConfig(
    val speechStartRmsThreshold: Float = 0.02f,
    val speechStartHoldMs: Long = 150L,
    val preRollMs: Long = DEFAULT_PRE_ROLL_MS,
    val silenceEndMs: Long = DEFAULT_SILENCE_END_MS,
    val minClipMs: Long = 300L,
    val maxClipMs: Long = 10_000L,
    val noiseCalibrationMs: Long = DEFAULT_NOISE_CALIBRATION_MS,
    val noiseMultiplier: Float = DEFAULT_NOISE_MULTIPLIER,
    val minSpeechThreshold: Float = DEFAULT_MIN_SPEECH_THRESHOLD,
    val maxSpeechThreshold: Float = DEFAULT_MAX_SPEECH_THRESHOLD,
    val sampleRateHz: Int = 16_000,
    val bytesPerMs: Int = 32
) {
    companion object {
        const val DEFAULT_PRE_ROLL_MS = 500L
        const val DEFAULT_SILENCE_END_MS = 900L
        const val DEFAULT_NOISE_CALIBRATION_MS = 1000L
        const val DEFAULT_NOISE_MULTIPLIER = 3.0f
        const val DEFAULT_MIN_SPEECH_THRESHOLD = 0.005f
        const val DEFAULT_MAX_SPEECH_THRESHOLD = 0.08f
    }
}

interface WhisperAudioSource {
    fun start(
        onAudioFrame: (bytes: ByteArray, rmsLevel: Float) -> Unit,
        onError: (String) -> Unit
    )
    fun stop()
}

class DefaultWhisperAudioSource(
    private val capture: WindowsAudioCapture = WindowsAudioCapture()
) : WhisperAudioSource {
    override fun start(onAudioFrame: (bytes: ByteArray, rmsLevel: Float) -> Unit, onError: (String) -> Unit) {
        capture.start(onAudioFrame, onError)
    }

    override fun stop() {
        capture.stop()
    }
}

data class WhisperRunResult(
    val stdout: String,
    val timedOut: Boolean,
    val exitCode: Int,
    val errorMessage: String? = null
)

interface WhisperCliRunner {
    fun run(
        exeFile: File,
        modelFile: File,
        wavFile: File,
        promptHint: String,
        timeoutMs: Long
    ): WhisperRunResult

    fun run(
        exeFile: File,
        modelFile: File,
        wavFile: File,
        promptHint: String,
        timeoutMs: Long,
        useFastGreedyFlags: Boolean
    ): WhisperRunResult = run(exeFile, modelFile, wavFile, promptHint, timeoutMs)
}

class ProcessWhisperCliRunner : WhisperCliRunner {
    companion object {
        const val THREAD_COUNT = "8"
        const val BEAM_SIZE = "1"
        const val BEST_OF = "1"

        fun buildCommandArgs(
            exeFile: File,
            modelFile: File,
            wavFile: File,
            promptHint: String,
            useFastGreedyFlags: Boolean = true
        ): List<String> {
            val cmd = mutableListOf(
                exeFile.absolutePath,
                "-m", modelFile.absolutePath,
                "-f", wavFile.absolutePath,
                "-nt",
                "-l", "en",
                "-t", THREAD_COUNT
            )
            if (useFastGreedyFlags) {
                cmd.add("-bs")
                cmd.add(BEAM_SIZE)
                cmd.add("-bo")
                cmd.add(BEST_OF)
            }
            if (promptHint.isNotBlank()) {
                cmd.add("--prompt")
                cmd.add(promptHint)
            }
            return cmd
        }
    }

    override fun run(
        exeFile: File,
        modelFile: File,
        wavFile: File,
        promptHint: String,
        timeoutMs: Long
    ): WhisperRunResult = run(exeFile, modelFile, wavFile, promptHint, timeoutMs, useFastGreedyFlags = true)

    override fun run(
        exeFile: File,
        modelFile: File,
        wavFile: File,
        promptHint: String,
        timeoutMs: Long,
        useFastGreedyFlags: Boolean
    ): WhisperRunResult {
        val cmd = buildCommandArgs(exeFile, modelFile, wavFile, promptHint, useFastGreedyFlags)

        return try {
            val proc = ProcessBuilder(cmd)
                .directory(exeFile.parentFile)
                .redirectErrorStream(false)
                .start()

            val stdoutBuilder = StringBuilder()
            val readerThread = Thread {
                try {
                    proc.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                        stdoutBuilder.append(reader.readText())
                    }
                } catch (_: Exception) {
                }
            }.apply {
                isDaemon = true
                start()
            }

            val finished = proc.waitFor(timeoutMs, TimeUnit.MILLISECONDS)
            if (!finished) {
                proc.destroyForcibly()
                readerThread.join(500)
                return WhisperRunResult(stdout = "", timedOut = true, exitCode = -1)
            }
            readerThread.join(1000)
            val exit = proc.exitValue()
            val err = if (exit != 0) {
                try {
                    proc.errorStream.bufferedReader(Charsets.UTF_8).use { it.readText().trim() }
                } catch (_: Exception) {
                    null
                }
            } else {
                null
            }
            WhisperRunResult(
                stdout = stdoutBuilder.toString().trim(),
                timedOut = false,
                exitCode = exit,
                errorMessage = err?.takeIf { it.isNotBlank() }
            )
        } catch (e: Exception) {
            WhisperRunResult(
                stdout = "",
                timedOut = false,
                exitCode = -1,
                errorMessage = e.message ?: "Failed to execute whisper-cli"
            )
        }
    }
}

object WhisperWavWriter {
    fun writePcm16kMonoWav(pcmBytes: ByteArray, outFile: File) {
        val sampleRate = 16_000
        val channels = 1
        val bitsPerSample = 16
        val byteRate = sampleRate * channels * (bitsPerSample / 8)
        val blockAlign = channels * (bitsPerSample / 8)
        val dataSize = pcmBytes.size
        val chunkSize = 36 + dataSize

        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(chunkSize)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16) // PCM subchunk size
            putShort(1.toShort()) // AudioFormat = PCM
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate)
            putShort(blockAlign.toShort())
            putShort(bitsPerSample.toShort())
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize)
        }.array()

        FileOutputStream(outFile).use { fos ->
            fos.write(header)
            fos.write(pcmBytes)
        }
    }
}

class WhisperHallucinationFilter(
    private val exactIgnore: Set<String> = loadDefaultIgnoreSet()
) {
    private val bracketTagRegex = Regex("\\[[^\\]]*\\]|\\([^)]*\\)")
    private val edgePunctRegex = Regex("^[\\s.,!?;:'\"-]+|[\\s.,!?;:'\"-]+$")
    private val multiSpaceRegex = Regex("\\s+")

    fun cleanTranscript(rawText: String): String {
        val withoutTags = rawText.replace(bracketTagRegex, " ")
        return withoutTags.replace(multiSpaceRegex, " ").trim()
    }

    fun isHallucinationOrEmpty(rawText: String): Boolean {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return true
        if (trimmed.equals("[BLANK_AUDIO]", ignoreCase = true)) return true

        val cleaned = cleanTranscript(trimmed)
        if (cleaned.isEmpty()) return true

        val normalized = cleaned.replace(edgePunctRegex, "").lowercase()
        if (normalized.isEmpty()) return true
        return exactIgnore.contains(normalized)
    }

    companion object {
        fun loadDefaultIgnoreSet(
            classLoader: ClassLoader = WhisperHallucinationFilter::class.java.classLoader
        ): Set<String> {
            val stream = classLoader.getResourceAsStream("whisper_hallucinations.json") ?: return emptySet()
            return try {
                val json = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val arr = JSONObject(json).getJSONArray("exact_ignore")
                buildSet {
                    for (i in 0 until arr.length()) {
                        add(arr.getString(i).trim().lowercase())
                    }
                }
            } catch (_: Exception) {
                emptySet()
            }
        }
    }
}

/**
 * Simple energy-based speech segmenter over 16 kHz mono PCM frames.
 */
class EnergyVadSegmenter(private val config: WhisperVadConfig = WhisperVadConfig()) {
    private val ringPreRoll = ArrayDeque<ByteArray>()
    private var ringPreRollMs = 0L
    private var speechHoldMs = 0L
    private val activeBuffer = ByteArrayOutputStream()
    private var inSpeech = false
    private var activeDurationMs = 0L
    private var silenceDurationMs = 0L
    private var activePeakLevel = 0f

    private var calibrationElapsedMs = 0L
    private var calibrationRmsSum = 0.0
    private var calibrationFrames = 0
    private var calibrated = false

    var noiseFloor: Float = 0f
        private set
    var currentThreshold: Float = config.speechStartRmsThreshold
        private set
    var lastClipPeakLevel: Float = 0f
        private set

    fun reset(resetCalibration: Boolean = false) {
        ringPreRoll.clear()
        ringPreRollMs = 0L
        speechHoldMs = 0L
        activeBuffer.reset()
        inSpeech = false
        activeDurationMs = 0L
        silenceDurationMs = 0L
        activePeakLevel = 0f
        if (resetCalibration) {
            calibrationElapsedMs = 0L
            calibrationRmsSum = 0.0
            calibrationFrames = 0
            calibrated = false
            noiseFloor = 0f
            currentThreshold = config.speechStartRmsThreshold
        }
    }

    fun feedFrame(pcmBytes: ByteArray, rmsLevel: Float): ByteArray? {
        if (pcmBytes.isEmpty()) return null
        val frameMs = (pcmBytes.size.toLong() / config.bytesPerMs).coerceAtLeast(1L)

        if (!calibrated && !inSpeech) {
            calibrationElapsedMs += frameMs
            calibrationRmsSum += rmsLevel.toDouble()
            calibrationFrames++
            if (calibrationElapsedMs >= config.noiseCalibrationMs && calibrationFrames > 0) {
                noiseFloor = (calibrationRmsSum / calibrationFrames.toDouble()).toFloat()
                currentThreshold = (noiseFloor * config.noiseMultiplier)
                    .coerceIn(config.minSpeechThreshold, config.maxSpeechThreshold)
                calibrated = true
            }
        }

        val isSpeech = rmsLevel >= currentThreshold

        if (!inSpeech) {
            ringPreRoll.addLast(pcmBytes)
            ringPreRollMs += frameMs
            while (ringPreRollMs > config.preRollMs && ringPreRoll.size > 1) {
                val dropped = ringPreRoll.removeFirst()
                ringPreRollMs -= (dropped.size.toLong() / config.bytesPerMs).coerceAtLeast(1L)
            }

            if (isSpeech) {
                speechHoldMs += frameMs
                if (rmsLevel > activePeakLevel) activePeakLevel = rmsLevel
                if (speechHoldMs >= config.speechStartHoldMs) {
                    inSpeech = true
                    silenceDurationMs = 0L
                    activeBuffer.reset()
                    activeDurationMs = 0L
                    for (frame in ringPreRoll) {
                        activeBuffer.write(frame)
                        activeDurationMs += (frame.size.toLong() / config.bytesPerMs).coerceAtLeast(1L)
                    }
                    ringPreRoll.clear()
                    ringPreRollMs = 0L
                    speechHoldMs = 0L
                }
            } else {
                speechHoldMs = 0L
                activePeakLevel = 0f
            }
            return null
        }

        // Currently in speech clip
        activeBuffer.write(pcmBytes)
        activeDurationMs += frameMs
        if (rmsLevel > activePeakLevel) activePeakLevel = rmsLevel

        if (isSpeech) {
            silenceDurationMs = 0L
        } else {
            silenceDurationMs += frameMs
        }

        val reachedMax = activeDurationMs >= config.maxClipMs
        val reachedSilenceEnd = silenceDurationMs >= config.silenceEndMs
        if (reachedMax || reachedSilenceEnd) {
            val clipBytes = activeBuffer.toByteArray()
            val clipDurationMs = activeDurationMs
            lastClipPeakLevel = activePeakLevel
            reset(resetCalibration = false)
            return if (clipDurationMs >= config.minClipMs) clipBytes else null
        }
        return null
    }
}

object WhisperToolLocator {
    data class LocatedTools(
        val exeFile: File?,
        val modelFile: File?,
        val resolvedModel: WhisperModelOption,
        val fallbackReason: String? = null
    )

    fun locate(
        baseDir: File = File(System.getProperty("user.dir") ?: "."),
        modelOption: WhisperModelOption = WhisperModelOption.BASE_EN
    ): Pair<File?, File?> {
        val candidates = listOf(
            File(baseDir, "desktop-windows/tools/whisper"),
            File(baseDir, "tools/whisper"),
            File(baseDir.parentFile ?: baseDir, "desktop-windows/tools/whisper")
        )
        for (dir in candidates) {
            val exe = File(dir, "whisper-cli.exe")
            val model = File(dir, modelOption.fileName)
            val hasAnyBin = dir.listFiles { f -> f.isFile && f.name.endsWith(".bin") }?.isNotEmpty() == true
            if (exe.isFile || model.isFile || hasAnyBin) {
                return exe.takeIf { it.isFile } to model.takeIf { it.isFile }
            }
        }
        return null to null
    }

    fun locateWithFallback(
        baseDir: File = File(System.getProperty("user.dir") ?: "."),
        requestedModel: WhisperModelOption = WhisperModelOption.SMALL
    ): LocatedTools {
        val (exe, requestedFile) = locate(baseDir, requestedModel)
        if (requestedFile != null) {
            return LocatedTools(exe, requestedFile, requestedModel, null)
        }
        if (requestedModel != WhisperModelOption.BASE_EN) {
            val (fallbackExe, baseEnFile) = locate(baseDir, WhisperModelOption.BASE_EN)
            if (baseEnFile != null) {
                return LocatedTools(
                    exeFile = exe ?: fallbackExe,
                    modelFile = baseEnFile,
                    resolvedModel = WhisperModelOption.BASE_EN,
                    fallbackReason = "Missing ${requestedModel.fileName}"
                )
            }
        }
        return LocatedTools(exe, null, requestedModel, null)
    }
}

/**
 * Offline whisper.cpp speech backend using WindowsAudioCapture + ProcessBuilder.
 * Zero network behavior; temporary WAV clips are deleted immediately after inference.
 */
class WhisperSpeechBackend(
    private val vadConfig: WhisperVadConfig = WhisperVadConfig(),
    private val audioSource: WhisperAudioSource = DefaultWhisperAudioSource(),
    private val cliRunner: WhisperCliRunner = ProcessWhisperCliRunner(),
    private val hallucinationFilter: WhisperHallucinationFilter = WhisperHallucinationFilter(),
    private val hintBuilder: WhisperHintBuilder = WhisperHintBuilder(),
    private val promptHintProvider: (() -> String)? = null,
    private val timeoutMs: Long = DEFAULT_TIMEOUT_MS,
    private val baseDir: File = File(System.getProperty("user.dir") ?: "."),
    private val speechLabLogger: SpeechLabLogger? = null,
    initialModel: WhisperModelOption = WhisperModelOption.BASE_EN
) : WindowsSpeechBackend {

    companion object {
        const val DEFAULT_TIMEOUT_MS = 15_000L
    }

    @Volatile
    var currentPack: String = "en"

    @Volatile
    var activeModel: WhisperModelOption = initialModel

    @Volatile
    private var activeModelFile: File? = null

    private val isPaused = AtomicBoolean(false)
    private val isStopped = AtomicBoolean(true)
    private val segmenter = EnergyVadSegmenter(vadConfig)
    private val worker = Executors.newSingleThreadExecutor { r ->
        Thread(r, "PandaWhisperWorker").apply { isDaemon = true }
    }

    override fun start(onEvent: (SpeechBackendEvent) -> Unit) {
        stop()
        val requested = activeModel
        val located = WhisperToolLocator.locateWithFallback(baseDir, requested)
        val exeFile = located.exeFile
        val modelFile = located.modelFile
        if (exeFile == null) {
            onEvent(SpeechBackendEvent.Error("Missing whisper-cli.exe in desktop-windows/tools/whisper/"))
            return
        }
        if (modelFile == null) {
            onEvent(SpeechBackendEvent.Error("Missing ${located.resolvedModel.fileName} in desktop-windows/tools/whisper/"))
            return
        }

        activeModel = located.resolvedModel
        activeModelFile = modelFile
        if (located.fallbackReason != null) {
            onEvent(SpeechBackendEvent.ModelFallback(requested, located.resolvedModel, located.fallbackReason))
        }

        isStopped.set(false)
        isPaused.set(false)
        segmenter.reset(resetCalibration = true)

        audioSource.start(
            onAudioFrame = { bytes, rms ->
                if (isStopped.get() || isPaused.get()) {
                    segmenter.reset()
                    return@start
                }
                onEvent(SpeechBackendEvent.MicLevel(rms))
                val clip = segmenter.feedFrame(bytes, rms)
                if (clip != null) {
                    val currentOpt = activeModel
                    val currentFile = activeModelFile ?: modelFile
                    val peakLevel = segmenter.lastClipPeakLevel
                    val noiseFloor = segmenter.noiseFloor
                    val threshold = segmenter.currentThreshold
                    onEvent(SpeechBackendEvent.Diagnostic("WHISPER", "Transcribing clip (${currentOpt.id})..."))
                    worker.execute {
                        transcribeClip(exeFile, currentFile, currentOpt, clip, peakLevel, noiseFloor, threshold, onEvent)
                    }
                }
            },
            onError = { err ->
                isStopped.set(true)
                onEvent(SpeechBackendEvent.Error(err))
            }
        )

        if (!isStopped.get()) {
            onEvent(SpeechBackendEvent.Diagnostic("WHISPER", "Loaded ${exeFile.name} (${modelFile.name})"))
            onEvent(SpeechBackendEvent.Ready("en-${activeModel.id}"))
        }
    }

    private fun transcribeClip(
        exeFile: File,
        modelFile: File,
        modelOption: WhisperModelOption,
        pcmBytes: ByteArray,
        peakLevel: Float,
        noiseFloor: Float,
        threshold: Float,
        onEvent: (SpeechBackendEvent) -> Unit
    ) {
        if (isStopped.get()) return
        val tempWav = File.createTempFile("panda_whisper_", ".wav")
        try {
            val clipMs = pcmBytes.size.toLong() / vadConfig.bytesPerMs.coerceAtLeast(1)
            speechLabLogger?.saveClipIfEnabled(pcmBytes)
            WhisperWavWriter.writePcm16kMonoWav(pcmBytes, tempWav)
            val startNs = System.nanoTime()
            val result = cliRunner.run(
                exeFile = exeFile,
                modelFile = modelFile,
                wavFile = tempWav,
                promptHint = promptHintProvider?.invoke() ?: hintBuilder.buildHint(currentPack),
                timeoutMs = timeoutMs,
                useFastGreedyFlags = modelOption.useFastGreedyFlags
            )
            val whisperMs = (System.nanoTime() - startNs) / 1_000_000L
            deleteTempFileQuietly(tempWav)
            if (isStopped.get() || isPaused.get()) return

            if (result.timedOut) {
                onEvent(SpeechBackendEvent.Diagnostic("WHISPER", "whisper-cli timed out after ${timeoutMs}ms"))
                fallbackToBaseEnIfPossible(modelOption, "timed out", onEvent)
                onEvent(SpeechBackendEvent.NoMatch)
                return
            }
            if (result.exitCode != 0 && result.stdout.isBlank()) {
                onEvent(SpeechBackendEvent.Diagnostic("WHISPER", result.errorMessage ?: "whisper-cli failed (exit ${result.exitCode})"))
                fallbackToBaseEnIfPossible(modelOption, "failed (exit ${result.exitCode})", onEvent)
                onEvent(SpeechBackendEvent.NoMatch)
                return
            }

            if (hallucinationFilter.isHallucinationOrEmpty(result.stdout)) {
                onEvent(SpeechBackendEvent.Diagnostic("WHISPER", "Dropped empty/hallucination"))
                onEvent(SpeechBackendEvent.NoMatch)
            } else {
                val cleaned = hallucinationFilter.cleanTranscript(result.stdout)
                onEvent(
                    SpeechBackendEvent.Final(
                        text = cleaned,
                        confidence = 1.0f,
                        clipMs = clipMs,
                        whisperMs = whisperMs,
                        modelId = modelOption.id,
                        peakLevel = peakLevel,
                        noiseFloor = noiseFloor,
                        threshold = threshold
                    )
                )
            }
        } catch (e: Exception) {
            deleteTempFileQuietly(tempWav)
            onEvent(SpeechBackendEvent.Diagnostic("WHISPER", e.message ?: "Whisper transcription failed"))
            fallbackToBaseEnIfPossible(modelOption, e.message ?: "error", onEvent)
            onEvent(SpeechBackendEvent.NoMatch)
        } finally {
            deleteTempFileQuietly(tempWav)
        }
    }

    private fun fallbackToBaseEnIfPossible(
        failedModel: WhisperModelOption,
        reason: String,
        onEvent: (SpeechBackendEvent) -> Unit
    ) {
        if (failedModel == WhisperModelOption.BASE_EN) return
        val (_, baseEnFile) = WhisperToolLocator.locate(baseDir, WhisperModelOption.BASE_EN)
        if (baseEnFile != null) {
            activeModel = WhisperModelOption.BASE_EN
            activeModelFile = baseEnFile
            onEvent(SpeechBackendEvent.ModelFallback(failedModel, WhisperModelOption.BASE_EN, reason))
        }
    }

    private fun deleteTempFileQuietly(file: File) {
        try {
            if (file.exists()) {
                file.delete()
            }
        } catch (_: Exception) {
        }
    }

    override fun pause() {
        isPaused.set(true)
        segmenter.reset()
    }

    override fun resume() {
        segmenter.reset()
        isPaused.set(false)
    }

    override fun stop() {
        isStopped.set(true)
        segmenter.reset()
        audioSource.stop()
    }
}
