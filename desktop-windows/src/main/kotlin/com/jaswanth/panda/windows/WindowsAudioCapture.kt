package com.jaswanth.panda.windows

import java.util.concurrent.atomic.AtomicBoolean
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.DataLine
import javax.sound.sampled.TargetDataLine
import kotlin.concurrent.thread
import kotlin.math.sqrt

/**
 * Offline 16 kHz, 16-bit, mono PCM microphone capture for Windows using standard JDK AudioSystem.
 * Zero network behavior; audio stays in memory only.
 */
class WindowsAudioCapture {
    private val isCapturing = AtomicBoolean(false)
    private var captureThread: Thread? = null
    private var line: TargetDataLine? = null

    val audioFormat = AudioFormat(16000f, 16, 1, true, false)

    fun isMicAvailable(): Boolean {
        val info = DataLine.Info(TargetDataLine::class.java, audioFormat)
        return AudioSystem.isLineSupported(info)
    }

    fun probeInputDevices(): List<String> {
        val info = DataLine.Info(TargetDataLine::class.java, audioFormat)
        return AudioSystem.getMixerInfo().mapNotNull { mixerInfo ->
            try {
                val mixer = AudioSystem.getMixer(mixerInfo)
                if (mixer.isLineSupported(info)) mixerInfo.name else null
            } catch (_: Exception) {
                null
            }
        }
    }

    fun start(
        onAudioFrame: (bytes: ByteArray, rmsLevel: Float) -> Unit,
        onError: (String) -> Unit
    ) {
        if (isCapturing.get()) return
        val info = DataLine.Info(TargetDataLine::class.java, audioFormat)
        if (!AudioSystem.isLineSupported(info)) {
            onError("No supported 16kHz mono microphone input found.")
            return
        }

        try {
            val targetLine = (AudioSystem.getLine(info) as TargetDataLine).apply {
                open(audioFormat)
                start()
            }
            line = targetLine
            isCapturing.set(true)

            captureThread = thread(isDaemon = true, name = "PandaWindowsMic") {
                val buffer = ByteArray(3200) // 100ms at 16kHz 16-bit mono
                while (isCapturing.get()) {
                    val read = targetLine.read(buffer, 0, buffer.size)
                    if (read > 0) {
                        val copy = buffer.copyOf(read)
                        onAudioFrame(copy, computeRms(copy, read))
                    }
                }
            }
        } catch (e: Exception) {
            isCapturing.set(false)
            onError(e.message ?: "Failed to open Windows microphone")
        }
    }

    fun stop() {
        isCapturing.set(false)
        try {
            line?.stop()
            line?.close()
        } catch (_: Exception) {}
        line = null
        captureThread = null
    }

    companion object {
        fun computeRms(pcmBytes: ByteArray, length: Int = pcmBytes.size): Float {
            if (length < 2) return 0f
            var sumSq = 0.0
            var samples = 0
            var i = 0
            while (i + 1 < length) {
                val sample = ((pcmBytes[i + 1].toInt() shl 8) or (pcmBytes[i].toInt() and 0xFF)).toShort()
                val normalized = sample / 32768.0
                sumSq += normalized * normalized
                samples++
                i += 2
            }
            return if (samples == 0) 0f else sqrt(sumSq / samples).toFloat().coerceIn(0f, 1f)
        }
    }
}
