package com.jaswanth.panda.command

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.provider.AlarmClock
import com.jaswanth.panda.R
import com.jaswanth.panda.feedback.FeedbackManager

sealed class ExecutionResult(
    val isSuccess: Boolean,
    val messageResId: Int,
    val formatArgs: List<Any> = emptyList()
) {
    data object FlashlightOn : ExecutionResult(true, R.string.status_flashlight_on)
    data object FlashlightOff : ExecutionResult(true, R.string.status_flashlight_off)
    data object VolumeUp : ExecutionResult(true, R.string.status_volume_up)
    data object VolumeDown : ExecutionResult(true, R.string.status_volume_down)
    data class AppOpened(val appName: String) : ExecutionResult(true, R.string.status_app_opened, listOf(appName))
    data class AppNotFound(val appName: String) : ExecutionResult(false, R.string.status_app_not_found, listOf(appName))
    data class TimerSet(val seconds: Int) : ExecutionResult(true, R.string.status_timer_set, listOf(seconds))
    data object TimerInvalid : ExecutionResult(false, R.string.status_timer_invalid)
    data class Failure(val resId: Int = R.string.status_unknown_command) : ExecutionResult(false, resId)
}

class CommandExecutor(
    private val context: Context,
    private val feedbackManager: FeedbackManager
) {
    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    fun execute(command: ParsedCommand): ExecutionResult {
        val result = when (command) {
            is ParsedCommand.FlashlightOn -> setTorch(true)
            is ParsedCommand.FlashlightOff -> setTorch(false)
            is ParsedCommand.VolumeUp -> adjustVolume(AudioManager.ADJUST_RAISE)
            is ParsedCommand.VolumeDown -> adjustVolume(AudioManager.ADJUST_LOWER)
            is ParsedCommand.OpenApp -> openApp(command.appName)
            is ParsedCommand.SetTimer -> setTimer(command.seconds)
            is ParsedCommand.Unknown -> ExecutionResult.Failure(R.string.status_unknown_command)
        }

        if (result.isSuccess) {
            feedbackManager.playSuccess()
        } else {
            feedbackManager.playFailure()
        }
        return result
    }

    private fun setTorch(enabled: Boolean): ExecutionResult {
        return try {
            val cameraId = cameraManager?.cameraIdList?.firstOrNull() ?: return ExecutionResult.Failure()
            cameraManager.setTorchMode(cameraId, enabled)
            if (enabled) ExecutionResult.FlashlightOn else ExecutionResult.FlashlightOff
        } catch (_: Exception) {
            ExecutionResult.Failure()
        }
    }

    private fun adjustVolume(direction: Int): ExecutionResult {
        return try {
            audioManager?.adjustStreamVolume(
                AudioManager.STREAM_MUSIC,
                direction,
                AudioManager.FLAG_SHOW_UI
            )
            if (direction == AudioManager.ADJUST_RAISE) ExecutionResult.VolumeUp else ExecutionResult.VolumeDown
        } catch (_: Exception) {
            ExecutionResult.Failure()
        }
    }

    private fun openApp(appName: String): ExecutionResult {
        val pm = context.packageManager
        val queryIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = pm.queryIntentActivities(queryIntent, PackageManager.MATCH_ALL)

        val targetName = appName.lowercase().trim()
        val matchedApp = resolveInfos.firstOrNull {
            it.loadLabel(pm).toString().lowercase().contains(targetName)
        } ?: resolveInfos.firstOrNull {
            it.activityInfo.packageName.lowercase().contains(targetName)
        }

        if (matchedApp != null) {
            val launchIntent = pm.getLaunchIntentForPackage(matchedApp.activityInfo.packageName)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launchIntent)
                return ExecutionResult.AppOpened(matchedApp.loadLabel(pm).toString())
            }
        }
        return ExecutionResult.AppNotFound(appName)
    }

    private fun setTimer(seconds: Int): ExecutionResult {
        if (seconds <= 0) return ExecutionResult.TimerInvalid
        return try {
            val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
                putExtra(AlarmClock.EXTRA_LENGTH, seconds)
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
                ExecutionResult.TimerSet(seconds)
            } else {
                ExecutionResult.Failure(R.string.status_timer_invalid)
            }
        } catch (_: Exception) {
            ExecutionResult.Failure(R.string.status_timer_invalid)
        }
    }
}
