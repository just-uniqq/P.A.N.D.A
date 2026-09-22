package com.jaswanth.panda.speech

import android.media.AudioFormat
import android.media.MediaRecorder

/**
 * Audio capture constants for P.A.N.D.A speech recognition.
 * All audio recording must strictly adhere to these constants.
 */
object AudioConstants {
    const val SAMPLE_RATE = 16000
    const val SAMPLE_RATE_FLOAT = 16000.0f
    const val CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO
    const val AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT
    const val AUDIO_SOURCE = MediaRecorder.AudioSource.VOICE_RECOGNITION

    /** Command start timeout in milliseconds (5.0 s). */
    const val COMMAND_START_TIMEOUT_MS = 5000L

    /** End of speech silence detection timeout in milliseconds (1.2 s). */
    const val END_OF_SPEECH_SILENCE_MS = 1200L

    /** Maximum allowed speech recognition duration in milliseconds (6.0 s). */
    const val MAX_SPEECH_DURATION_MS = 6000L
}
