package com.jaswanth.panda

import com.jaswanth.panda.speech.LoudnessMeter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sin

class LoudnessMeterTest {

    @Test
    fun testSilenceOutputsZeroLoudness() {
        val meter = LoudnessMeter()
        val silentShorts = ShortArray(800) { 0 }
        var now = 1000L

        // Feed 1 second of silence (20 frames of 50ms)
        repeat(20) {
            meter.processFrame(silentShorts, silentShorts.size, now)
            now += 50
        }

        assertEquals(0f, meter.loudness.value, 0.01f)
    }

    @Test
    fun testAttackAndReleaseDynamics() {
        val meter = LoudnessMeter(attackTimeMs = 50f, releaseTimeMs = 250f)
        var now = 1000L

        // 1. Establish noise floor for 2 seconds with quiet synthetic noise (amplitude ~300)
        val quietFrame = ShortArray(800) { i -> (300 * sin(i * 0.1)).toInt().toShort() }
        repeat(40) {
            meter.processFrame(quietFrame, quietFrame.size, now)
            now += 50
        }

        val initialQuietLoudness = meter.loudness.value
        assertTrue("Initial calibrated quiet loudness should be low", initialQuietLoudness < 0.2f)

        // 2. Sudden loud voice burst (amplitude ~15000)
        val loudFrame = ShortArray(800) { i -> (15000 * sin(i * 0.2)).toInt().toShort() }

        // First frame of loud burst: attack should quickly elevate loudness
        meter.processFrame(loudFrame, loudFrame.size, now)
        now += 50
        val afterOneLoudFrame = meter.loudness.value
        assertTrue("Attack should quickly increase loudness (got $afterOneLoudFrame)", afterOneLoudFrame > initialQuietLoudness + 0.3f)

        // Continue loud signal for 200ms
        repeat(4) {
            meter.processFrame(loudFrame, loudFrame.size, now)
            now += 50
        }
        val peakLoudness = meter.loudness.value
        assertTrue("Peak loudness should be high (got $peakLoudness)", peakLoudness > 0.7f)

        // 3. Return to quiet: release should take longer than attack
        meter.processFrame(quietFrame, quietFrame.size, now)
        now += 50
        val afterOneReleaseFrame = meter.loudness.value

        // In 50ms, release (250ms time constant) should only drop by ~18%, staying well above 0.4
        assertTrue("Release should be smooth and gradual (got $afterOneReleaseFrame)", afterOneReleaseFrame > 0.4f)
        assertTrue("Release level should be lower than peak", afterOneReleaseFrame < peakLoudness)
    }

    @Test
    fun testByteArrayMatchesShortArrayRMS() {
        val meterShort = LoudnessMeter()
        val meterByte = LoudnessMeter()

        val sampleCount = 800
        val shorts = ShortArray(sampleCount) { i -> (5000 * sin(i * 0.05)).toInt().toShort() }
        val bytes = ByteArray(sampleCount * 2)

        for (i in 0 until sampleCount) {
            val s = shorts[i].toInt()
            bytes[i * 2] = (s and 0xFF).toByte()
            bytes[i * 2 + 1] = ((s shr 8) and 0xFF).toByte()
        }

        val lShort = meterShort.processFrame(shorts, shorts.size, 1000L)
        val lByte = meterByte.processFrame(bytes, bytes.size, 1000L)

        assertEquals("ByteArray and ShortArray processing must yield identical results", lShort, lByte, 0.001f)
    }
}
