package com.jaswanth.panda.speech

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.util.Log
import java.util.concurrent.atomic.AtomicBoolean

/**
 * High-performance single AudioRecord manager (16 kHz mono, VOICE_RECOGNITION).
 * Implements ONE continuous audio capture loop for the entire application,
 * routing identical PCM frames to the LoudnessMeter and the active recognizer sink.
 * NEVER opens two AudioRecords simultaneously.
 */
class PandaAudioCapture(
    val loudnessMeter: LoudnessMeter = LoudnessMeter()
) {
    companion object {
        private const val TAG = "PandaAudioCapture"
        const val FRAME_SAMPLES = 800 // 50 ms at 16 kHz
        const val FRAME_BYTES = FRAME_SAMPLES * 2 // 1600 bytes for 16-bit PCM
    }

    private var audioRecord: AudioRecord? = null
    private var captureThread: Thread? = null
    private val isRecording = AtomicBoolean(false)

    @Volatile
    private var activeSink: ((ByteArray, Int) -> Unit)? = null

    /**
     * Sets the active recognizer sink callback.
     * When switching recognizers, this allows instant zero-latency routing
     * without stopping or reopening AudioRecord.
     */
    fun setActiveSink(sink: ((ByteArray, Int) -> Unit)?) {
        this.activeSink = sink
    }

    @SuppressLint("MissingPermission")
    @Synchronized
    fun start(): Boolean {
        if (isRecording.get()) {
            return true
        }

        val minBufferSize = AudioRecord.getMinBufferSize(
            AudioConstants.SAMPLE_RATE,
            AudioConstants.CHANNEL_CONFIG,
            AudioConstants.AUDIO_FORMAT
        )
        val bufferSize = minBufferSize.coerceAtLeast(FRAME_BYTES * 4)

        try {
            val record = AudioRecord(
                AudioConstants.AUDIO_SOURCE,
                AudioConstants.SAMPLE_RATE,
                AudioConstants.CHANNEL_CONFIG,
                AudioConstants.AUDIO_FORMAT,
                bufferSize
            )

            if (record.state != AudioRecord.STATE_INITIALIZED) {
                Log.e(TAG, "AudioRecord initialization failed")
                record.release()
                return false
            }

            record.startRecording()
            audioRecord = record
            isRecording.set(true)

            captureThread = Thread({
                android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_URGENT_AUDIO)
                val buffer = ByteArray(FRAME_BYTES)

                while (isRecording.get()) {
                    val read = record.read(buffer, 0, buffer.size)
                    if (read > 0) {
                        // 1. Always update loudness meter
                        loudnessMeter.processFrame(buffer, read)

                        // 2. Route identical frames to active recognizer sink
                        val sink = activeSink
                        sink?.invoke(buffer, read)
                    } else if (read == AudioRecord.ERROR_INVALID_OPERATION || read == AudioRecord.ERROR_BAD_VALUE) {
                        Log.e(TAG, "AudioRecord read error: $read")
                        break
                    }
                }
            }, "PandaAudioCaptureThread").apply {
                start()
            }

            return true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start AudioRecord: ${e.message}")
            stop()
            return false
        }
    }

    @Synchronized
    fun stop() {
        isRecording.set(false)
        try {
            captureThread?.interrupt()
            captureThread = null

            audioRecord?.let {
                if (it.state == AudioRecord.STATE_INITIALIZED) {
                    try {
                        it.stop()
                    } catch (_: Exception) {}
                }
                it.release()
            }
            audioRecord = null
        } catch (e: Exception) {
            Log.w(TAG, "Exception during stop: ${e.message}")
        }
        loudnessMeter.reset()
    }

    fun isCapturing(): Boolean = isRecording.get()
}
