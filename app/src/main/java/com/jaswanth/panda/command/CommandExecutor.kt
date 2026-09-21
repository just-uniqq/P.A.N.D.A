package com.jaswanth.panda.command

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.provider.AlarmClock
import android.provider.Settings
import com.jaswanth.panda.R
import com.jaswanth.panda.accessibility.PandaAccessibilityService
import com.jaswanth.panda.accessibility.RecipeLoader
import com.jaswanth.panda.feedback.FeedbackManager
import com.jaswanth.panda.matcher.AppMatcher
import com.jaswanth.panda.matcher.AppMatchResult
import com.jaswanth.panda.matcher.InstalledApp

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
    data class CacheClearing(val appName: String) : ExecutionResult(true, R.string.status_clearing_cache, listOf(appName))
    data class CacheCleared(val appName: String) : ExecutionResult(true, R.string.status_cache_cleared, listOf(appName))
    data class CacheClearFailed(val appName: String) : ExecutionResult(false, R.string.status_cache_clear_failed, listOf(appName))
    data class AppAmbiguous(val appName: String) : ExecutionResult(false, R.string.status_app_ambiguous, listOf(appName))
    data class MacroReplaying(val macroName: String) : ExecutionResult(true, R.string.status_macro_replaying, listOf(macroName))
    data class MacroSuccess(val macroName: String) : ExecutionResult(true, R.string.status_macro_success, listOf(macroName))
    data class MacroFailed(val macroName: String, val reason: String) : ExecutionResult(false, R.string.status_macro_failed, listOf(macroName, reason))
    data object TeachStarted : ExecutionResult(true, R.string.teach_start)
    data object TeachStopped : ExecutionResult(true, R.string.teach_stop)
    data class Failure(val resId: Int = R.string.status_unknown_command) : ExecutionResult(false, resId)
}

class CommandExecutor(
    private val context: Context,
    private val feedbackManager: FeedbackManager
) {
    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val appMatcher = AppMatcher.fromAssets(context)

    private fun getInstalledApps(): List<com.jaswanth.panda.matcher.InstalledApp> {
        val pm = context.packageManager
        val queryIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = pm.queryIntentActivities(queryIntent, PackageManager.MATCH_ALL)
        val list = mutableListOf<com.jaswanth.panda.matcher.InstalledApp>()
        for (ri in resolveInfos) {
            val label = ri.loadLabel(pm).toString()
            val pkg = ri.activityInfo.packageName
            list.add(com.jaswanth.panda.matcher.InstalledApp(label, pkg))
        }
        return list
    }

    fun execute(
        command: ParsedCommand,
        onAsyncResult: ((ExecutionResult) -> Unit)? = null
    ): ExecutionResult {
        val result = when (command) {
            is ParsedCommand.FlashlightOn -> setTorch(true)
            is ParsedCommand.FlashlightOff -> setTorch(false)
            is ParsedCommand.VolumeUp -> adjustVolume(AudioManager.ADJUST_RAISE)
            is ParsedCommand.VolumeDown -> adjustVolume(AudioManager.ADJUST_LOWER)
            is ParsedCommand.OpenApp -> openApp(command.appName)
            is ParsedCommand.SetTimer -> setTimer(command.seconds)
            is ParsedCommand.ClearCache -> clearCache(command.appName, onAsyncResult)
            is ParsedCommand.ReplayMacro -> replayMacro(command.macro, onAsyncResult)
            is ParsedCommand.StartTeach -> {
                val manager = PandaAccessibilityService.getTeachModeManager()
                manager?.startRecording()
                ExecutionResult.TeachStarted
            }
            is ParsedCommand.StopTeach -> {
                val manager = PandaAccessibilityService.getTeachModeManager()
                manager?.stopRecording()
                ExecutionResult.TeachStopped
            }
            is ParsedCommand.Unknown -> ExecutionResult.Failure(R.string.status_unknown_command)
        }

        if (command !is ParsedCommand.ClearCache && command !is ParsedCommand.ReplayMacro) {
            if (result.isSuccess) {
                feedbackManager.playSuccess()
            } else {
                feedbackManager.playFailure()
            }
        }
        return result
    }

    private fun replayMacro(
        macro: com.jaswanth.panda.teach.UserMacro,
        onAsyncResult: ((ExecutionResult) -> Unit)?
    ): ExecutionResult {
        if (!PandaAccessibilityService.isRunning()) {
            return ExecutionResult.Failure(R.string.status_accessibility_not_enabled)
        }
        PandaAccessibilityService.executeMacro(macro) { success, reason ->
            if (success) {
                feedbackManager.playSuccess()
                onAsyncResult?.invoke(ExecutionResult.MacroSuccess(macro.name))
            } else {
                feedbackManager.playFailure()
                onAsyncResult?.invoke(ExecutionResult.MacroFailed(macro.name, reason))
            }
        }
        return ExecutionResult.MacroReplaying(macro.name)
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
        val installed = getInstalledApps()
        return when (val matchRes = appMatcher.match(appName, installed)) {
            is AppMatchResult.Success -> {
                val launchIntent = context.packageManager.getLaunchIntentForPackage(matchRes.app.packageName)
                if (launchIntent != null) {
                    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(launchIntent)
                    ExecutionResult.AppOpened(matchRes.app.label)
                } else {
                    ExecutionResult.AppNotFound(appName)
                }
            }
            is AppMatchResult.Ambiguous -> {
                ExecutionResult.AppAmbiguous(appName)
            }
            is AppMatchResult.NoMatch -> {
                ExecutionResult.AppNotFound(appName)
            }
            else -> {
                ExecutionResult.AppNotFound(appName)
            }
        }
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

    private fun clearCache(
        appName: String,
        onAsyncResult: ((ExecutionResult) -> Unit)? = null
    ): ExecutionResult {
        val installed = getInstalledApps()
        val matchRes = appMatcher.match(appName, installed)

        var targetPackage: String? = null
        var appLabel: String? = null

        when (matchRes) {
            is AppMatchResult.Success -> {
                targetPackage = matchRes.app.packageName
                appLabel = matchRes.app.label
            }
            is AppMatchResult.Ambiguous -> {
                feedbackManager.playFailure()
                return ExecutionResult.AppAmbiguous(appName)
            }
            is AppMatchResult.NoMatch -> {
                val pm = context.packageManager
                val targetName = appName.lowercase().trim()
                val pkg = pm.getInstalledPackages(PackageManager.MATCH_ALL).firstOrNull {
                    it.packageName.lowercase().contains(targetName) ||
                    it.applicationInfo.loadLabel(pm).toString().lowercase().contains(targetName)
                }
                targetPackage = pkg?.packageName
                appLabel = pkg?.applicationInfo?.loadLabel(pm)?.toString()
            }
        }

        if (targetPackage == null || appLabel == null) {
            feedbackManager.playFailure()
            return ExecutionResult.AppNotFound(appName)
        }

        if (!PandaAccessibilityService.isEnabled(context)) {
            feedbackManager.playFailure()
            return ExecutionResult.Failure(R.string.status_accessibility_not_enabled)
        }

        val recipe = RecipeLoader.loadRecipe(context, "clear_cache", "hyperos")
        if (recipe == null) {
            feedbackManager.playFailure()
            return ExecutionResult.Failure(R.string.status_cache_clear_failed)
        }

        // Open target app details in Settings
        val settingsIntent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:$targetPackage")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(settingsIntent)

        // Dispatch to accessibility service
        PandaAccessibilityService.executeRecipe(recipe) { success, _ ->
            if (success) {
                feedbackManager.playSuccess()
                onAsyncResult?.invoke(ExecutionResult.CacheCleared(appLabel))
            } else {
                feedbackManager.playFailure()
                onAsyncResult?.invoke(ExecutionResult.CacheClearFailed(appLabel))
            }
        }

        return ExecutionResult.CacheClearing(appLabel)
    }
}
