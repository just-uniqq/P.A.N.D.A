package com.jaswanth.panda.log

import android.util.Log

/**
 * Privacy-safe lifecycle logging for P.A.N.D.A execution flow.
 * HARD RULE: Never logs raw ambient speech text or sensitive screen text.
 * Only logs lifecycle state transitions, matched command IDs, and failure reasons.
 */
object PandaFlow {
    private const val TAG = "PandaFlow"

    fun log(stage: String, detail: String = "") {
        val msg = if (detail.isBlank()) "[$stage]" else "[$stage] $detail"
        Log.i(TAG, msg)
    }

    fun wakeDetected(confidence: Double) {
        log("wake_detected", "conf=%.2f".format(confidence))
    }

    fun sessionStart() {
        log("session_start")
    }

    fun commandRecognizerStarted() {
        log("command_recognizer_started")
    }

    fun firstFrame() {
        log("first_frame")
    }

    fun partialResult(hasContent: Boolean) {
        log("partial_result", "received=$hasContent")
    }

    fun finalResult(recognized: Boolean) {
        log("final_result", "recognized=$recognized")
    }

    fun commandMatched(commandId: String) {
        log("command_matched", "id=$commandId")
    }

    fun executorStarted(commandId: String) {
        log("executor_started", "id=$commandId")
    }

    fun executorResult(commandId: String, success: Boolean, reason: String = "") {
        log("executor_result", "id=$commandId success=$success reason=$reason")
    }

    fun returnToListening() {
        log("return_to_listening")
    }
}
