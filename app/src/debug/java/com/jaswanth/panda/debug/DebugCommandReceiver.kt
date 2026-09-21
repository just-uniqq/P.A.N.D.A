package com.jaswanth.panda.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.jaswanth.panda.command.CommandExecutor
import com.jaswanth.panda.command.CommandParser
import com.jaswanth.panda.feedback.FeedbackManager

class DebugCommandReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != "com.jaswanth.panda.ACTION_EXECUTE_COMMAND") return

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
