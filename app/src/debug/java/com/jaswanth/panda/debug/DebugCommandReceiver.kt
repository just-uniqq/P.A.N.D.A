package com.jaswanth.panda.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.jaswanth.panda.command.CommandExecutor
import com.jaswanth.panda.command.CommandParser
import com.jaswanth.panda.feedback.FeedbackManager

class DebugCommandReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == "com.jaswanth.panda.ACTION_SIMULATE_WAKE_WORD") {
            android.util.Log.d("PandaDebug", "Simulating wake word trigger via broadcast")
            com.jaswanth.panda.service.WakeWordService.simulateWake(context)
            return
        }

        if (action == "com.jaswanth.panda.ACTION_START_WAKE_WORD") {
            android.util.Log.d("PandaDebug", "Starting WakeWordService via debug broadcast")
            com.jaswanth.panda.service.WakeWordService.start(context)
            return
        }

        if (action == "com.jaswanth.panda.ACTION_STOP_WAKE_WORD") {
            android.util.Log.d("PandaDebug", "Stopping WakeWordService via debug broadcast")
            com.jaswanth.panda.service.WakeWordService.stop(context)
            return
        }

        if (action == "com.jaswanth.panda.ACTION_LOG_WAKE_STATE") {
            val state = com.jaswanth.panda.service.WakeWordService.wakeLabData.value
            android.util.Log.i(
                "PandaWakeLab",
                "WAKE_STATE: running=${state.isRunning}, listeningCommand=${state.isCommandListening}, partial='${state.lastPartialText}', conf=${state.lastConfidence}, stopReason='${state.lastStopReason}', nearMisses=${state.nearMissesCount}"
            )
            return
        }

        if (action == "com.jaswanth.panda.ACTION_START_TEACH") {
            android.util.Log.d("PandaDebug", "Starting Teach recording via broadcast")
            com.jaswanth.panda.accessibility.PandaAccessibilityService.getTeachModeManager()?.startRecording()
            return
        }

        if (action == "com.jaswanth.panda.ACTION_STOP_TEACH") {
            android.util.Log.d("PandaDebug", "Stopping Teach recording via broadcast")
            com.jaswanth.panda.accessibility.PandaAccessibilityService.getTeachModeManager()?.stopRecording()
            return
        }

        if (action == "com.jaswanth.panda.ACTION_REPLAY_MACRO") {
            val macroName = intent.getStringExtra("macro_name") ?: intent.getStringExtra("trigger_phrase") ?: "test"
            android.util.Log.d("PandaDebug", "Replaying macro '$macroName' via debug broadcast")
            val storage = com.jaswanth.panda.teach.MacroStorage(context)
            val macro = storage.loadMacros().find {
                it.name.equals(macroName, ignoreCase = true) || it.triggerPhrase.equals(macroName, ignoreCase = true)
            }
            if (macro != null) {
                com.jaswanth.panda.accessibility.PandaAccessibilityService.executeMacro(macro) { success, msg ->
                    android.util.Log.d("PandaDebug", "Macro replay completed: success=$success, msg=$msg")
                }
            } else {
                android.util.Log.w("PandaDebug", "Macro '$macroName' not found in KeyStore storage")
            }
            return
        }

        if (action != "com.jaswanth.panda.ACTION_EXECUTE_COMMAND") return

        val commandText = intent.getStringExtra("command") ?: return
        if (commandText.isBlank()) return

        android.util.Log.d("PandaDebug", "Received debug command text: '$commandText'")

        val parser = CommandParser(context)
        val feedbackManager = FeedbackManager(context)
        val executor = CommandExecutor(context, feedbackManager)

        val parsed = parser.parse(commandText)
        android.util.Log.d("PandaDebug", "Parsed command: $parsed")

        val syncResult = executor.execute(parsed) { asyncResult ->
            android.util.Log.d("PandaDebug", "Async execution completed: isSuccess=${asyncResult.isSuccess}")
        }
        android.util.Log.d("PandaDebug", "Sync execution result: isSuccess=${syncResult.isSuccess}")
    }
}
