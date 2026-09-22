package com.jaswanth.panda.speech

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sqrt

/**
 * LoudnessMeter computes the normalized RMS of incoming audio PCM frames (16-bit 16kHz mono),
 * auto-calibrating against a 2-second noise floor and a 5-second peak,
 * with ~50 ms attack and ~250 ms release time constants.
 */
class LoudnessMeter(
    private val attackTimeMs: Float = 50f,
    private val releaseTimeMs: Float = 250f
) {
    private val _loudness = MutableStateFlow(0f)
    val loudness: StateFlow<Float> = _loudness.asStateFlow()

    // History of (timestampMs, rms) pairs
    private val history = ArrayDeque<Pair<Long, Float>>()
    private var smoothedLevel = 0f
    private var lastProcessTimeMs = 0L

    companion object {
        const val NOISE_FLOOR_WINDOW_MS = 2000L
        const val PEAK_WINDOW_MS = 5000L
        const val MIN_DYNAMIC_RANGE = 0.005f
    }

    @Synchronized
    fun processFrame(pcmShorts: ShortArray, length: Int = pcmShorts.size, nowMs: Long = System.currentTimeMillis()): Float {
        if (length <= 0) return _loudness.value

        var sumSq = 0.0
        for (i in 0 until length) {
            val sample = pcmShorts[i].toDouble()
            sumSq += sample * sample
        }
        val rmsRaw = sqrt(sumSq / length)
        val normalizedRms = (rmsRaw / 32768.0).toFloat().coerceIn(0f, 1f)

        return updateLoudness(normalizedRms, nowMs)
    }

    @Synchronized
    fun processFrame(pcmBytes: ByteArray, length: Int = pcmBytes.size, nowMs: Long = System.currentTimeMillis()): Float {
        val sampleCount = length / 2
        if (sampleCount <= 0) return _loudness.value

        var sumSq = 0.0
        for (i in 0 until sampleCount) {
            val low = pcmBytes[i * 2].toInt() and 0xFF
            val high = pcmBytes[i * 2 + 1].toInt()
            val sample = (high shl 8) or low
            sumSq += (sample.toDouble() * sample.toDouble())
        }
        val rmsRaw = sqrt(sumSq / sampleCount)
        val normalizedRms = (rmsRaw / 32768.0).toFloat().coerceIn(0f, 1f)

        return updateLoudness(normalizedRms, nowMs)
    }

    private fun updateLoudness(currentRms: Float, nowMs: Long): Float {
        history.addLast(Pair(nowMs, currentRms))

        // Evict older than 5s
        val cutoff5s = nowMs - PEAK_WINDOW_MS
        while (history.isNotEmpty() && history.first().first < cutoff5s) {
            history.removeFirst()
        }

        // Calculate noise floor (min over last 2s) and peak (max over last 5s)
        val cutoff2s = nowMs - NOISE_FLOOR_WINDOW_MS
        var noiseFloor = Float.MAX_VALUE
        var peak = Float.MIN_VALUE

        for (entry in history) {
            val ts = entry.first
            val rms = entry.second
            if (ts >= cutoff2s) {
                if (rms < noiseFloor) noiseFloor = rms
            }
            if (rms > peak) peak = rms
        }

        if (noiseFloor == Float.MAX_VALUE) noiseFloor = currentRms
        if (peak == Float.MIN_VALUE) peak = currentRms

        val dynamicRange = max(peak - noiseFloor, MIN_DYNAMIC_RANGE)
        val targetLevel = ((currentRms - noiseFloor) / dynamicRange).coerceIn(0f, 1f)

        // Time delta for attack/release
        val dtMs = if (lastProcessTimeMs > 0L) (nowMs - lastProcessTimeMs).toFloat().coerceIn(1f, 500f) else 50f
        lastProcessTimeMs = nowMs

        val alpha = if (targetLevel > smoothedLevel) {
            1f - exp(-dtMs / attackTimeMs)
        } else {
            1f - exp(-dtMs / releaseTimeMs)
        }

        smoothedLevel += alpha * (targetLevel - smoothedLevel)
        smoothedLevel = smoothedLevel.coerceIn(0f, 1f)

        _loudness.value = smoothedLevel
        return smoothedLevel
    }

    @Synchronized
    fun reset() {
        history.clear()
        smoothedLevel = 0f
        lastProcessTimeMs = 0L
        _loudness.value = 0f
    }
}
