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
    data object NavBack : ExecutionResult(true, R.string.status_nav_back)
    data object NavHome : ExecutionResult(true, R.string.status_nav_home)
    data object NavRecents : ExecutionResult(true, R.string.status_nav_recents)
    data object NavNotifications : ExecutionResult(true, R.string.status_nav_notifications)
    data object NavQuickSettings : ExecutionResult(true, R.string.status_nav_quick_settings)
    data object NavScrollDown : ExecutionResult(true, R.string.status_nav_scroll_down)
    data object NavScrollUp : ExecutionResult(true, R.string.status_nav_scroll_up)
    data object NavScrollToTop : ExecutionResult(true, R.string.status_nav_scroll_to_top)
    data class SettingsOpened(val name: String) : ExecutionResult(true, R.string.status_settings_opened, listOf(name))
    data class LabelTapped(val label: String) : ExecutionResult(true, R.string.status_label_tapped, listOf(label))
    data class SwitchToggled(val label: String, val state: String) : ExecutionResult(true, R.string.status_switch_toggled, listOf(label, state))
    data class LabelScrolledTo(val label: String) : ExecutionResult(true, R.string.status_label_scrolled_to, listOf(label))
    data class LabelNotFound(val label: String) : ExecutionResult(false, R.string.status_label_not_found, listOf(label))
    data class LabelAmbiguous(val label: String) : ExecutionResult(false, R.string.status_label_ambiguous, listOf(label))
    data object ActionBlockedSafety : ExecutionResult(false, R.string.status_action_blocked_safety)
    data class RiskyConfirmationNeeded(val action: String) : ExecutionResult(false, R.string.status_risky_confirmation_needed, listOf(action))
    data object Muted : ExecutionResult(true, R.string.status_muted)
    data object Unmuted : ExecutionResult(true, R.string.status_unmuted)
    data object CameraOpened : ExecutionResult(true, R.string.status_camera_opened)
    data object GalleryOpened : ExecutionResult(true, R.string.status_gallery_opened)
    data object ScreenshotTaken : ExecutionResult(true, R.string.status_screenshot_taken)
    data class CallInitiated(val contact: String) : ExecutionResult(true, R.string.status_call_initiated, listOf(contact))
    data class MessageInitiated(val contact: String) : ExecutionResult(true, R.string.status_message_initiated, listOf(contact))
    data class AlarmSet(val timeStr: String) : ExecutionResult(true, R.string.status_alarm_set, listOf(timeStr))
    data object SessionStopped : ExecutionResult(true, R.string.status_session_stopped)
    data class ConfirmationNeeded(val commandId: String, val confidence: Float) : ExecutionResult(false, R.string.status_confirmation_needed, listOf(commandId))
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
            is ParsedCommand.GoBack -> {
                if (PandaAccessibilityService.performBack()) ExecutionResult.NavBack else ExecutionResult.Failure(R.string.status_accessibility_not_enabled)
            }
            is ParsedCommand.GoHome -> {
                if (PandaAccessibilityService.performHome()) ExecutionResult.NavHome else ExecutionResult.Failure(R.string.status_accessibility_not_enabled)
            }
            is ParsedCommand.OpenRecents -> {
                if (PandaAccessibilityService.performRecents()) ExecutionResult.NavRecents else ExecutionResult.Failure(R.string.status_accessibility_not_enabled)
            }
            is ParsedCommand.OpenNotifications -> {
                if (PandaAccessibilityService.performNotifications()) ExecutionResult.NavNotifications else ExecutionResult.Failure(R.string.status_accessibility_not_enabled)
            }
            is ParsedCommand.OpenQuickSettings -> {
                if (PandaAccessibilityService.performQuickSettings()) ExecutionResult.NavQuickSettings else ExecutionResult.Failure(R.string.status_accessibility_not_enabled)
            }
            is ParsedCommand.ScrollDown -> {
                if (PandaAccessibilityService.performScroll(true)) ExecutionResult.NavScrollDown else ExecutionResult.Failure()
            }
            is ParsedCommand.ScrollUp -> {
                if (PandaAccessibilityService.performScroll(false)) ExecutionResult.NavScrollUp else ExecutionResult.Failure()
            }
            is ParsedCommand.ScrollToTop -> {
                if (PandaAccessibilityService.performScrollToTop()) ExecutionResult.NavScrollToTop else ExecutionResult.Failure()
            }
            is ParsedCommand.OpenSettingsShortcut -> openSettingsShortcut(command.shortcutName)
            is ParsedCommand.TapLabel -> tapLabel(command.label, onAsyncResult)
            is ParsedCommand.ToggleSwitch -> toggleSwitch(command.label, command.enable, onAsyncResult)
            is ParsedCommand.ScrollToLabel -> scrollToLabel(command.label, onAsyncResult)
            is ParsedCommand.Mute -> {
                audioManager?.ringerMode = AudioManager.RINGER_MODE_SILENT
                ExecutionResult.Muted
            }
            is ParsedCommand.Unmute -> {
                audioManager?.ringerMode = AudioManager.RINGER_MODE_NORMAL
                ExecutionResult.Unmuted
            }
            is ParsedCommand.OpenCamera -> {
                try {
                    val intent = Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                    context.startActivity(intent)
                    ExecutionResult.CameraOpened
                } catch (_: Exception) {
                    ExecutionResult.Failure()
                }
            }
            is ParsedCommand.OpenGallery -> {
                try {
                    val intent = Intent(Intent.ACTION_VIEW, android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                    context.startActivity(intent)
                    ExecutionResult.GalleryOpened
                } catch (_: Exception) {
                    ExecutionResult.Failure()
                }
            }
            is ParsedCommand.TakeScreenshot -> {
                val success = PandaAccessibilityService.performTakeScreenshot()
                if (success) ExecutionResult.ScreenshotTaken else ExecutionResult.Failure()
            }
            is ParsedCommand.MakeCall -> {
                try {
                    val intent = Intent(Intent.ACTION_DIAL).apply {
                        data = Uri.parse("tel:${Uri.encode(command.contact)}")
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                    context.startActivity(intent)
                    ExecutionResult.CallInitiated(command.contact)
                } catch (_: Exception) {
                    ExecutionResult.Failure()
                }
            }
            is ParsedCommand.SendMessage -> {
                try {
                    val intent = Intent(Intent.ACTION_SENDTO).apply {
                        data = Uri.parse("smsto:${Uri.encode(command.contact)}")
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                    context.startActivity(intent)
                    ExecutionResult.MessageInitiated(command.contact)
                } catch (_: Exception) {
                    ExecutionResult.Failure()
                }
            }
            is ParsedCommand.SetAlarm -> {
                try {
                    val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                        putExtra(AlarmClock.EXTRA_MESSAGE, "PANDA Alarm")
                        putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                    context.startActivity(intent)
                    ExecutionResult.AlarmSet(command.timeStr)
                } catch (_: Exception) {
                    ExecutionResult.Failure()
                }
            }
            is ParsedCommand.StopSession -> ExecutionResult.SessionStopped
            is ParsedCommand.AskConfirmation -> ExecutionResult.ConfirmationNeeded(command.command.commandId, command.confidence)
            is ParsedCommand.FailureFeedback -> {
                val resId = when (command.detectedLanguage) {
                    "te", "te_tenglish" -> R.string.failure_feedback_te
                    "hi", "hi_hinglish" -> R.string.failure_feedback_hi
                    else -> R.string.failure_feedback_en
                }
                ExecutionResult.Failure(resId)
            }
            is ParsedCommand.Unknown -> ExecutionResult.Failure(R.string.status_unknown_command)
        }

        val isAsyncCommand = command is ParsedCommand.ClearCache ||
                command is ParsedCommand.ReplayMacro ||
                command is ParsedCommand.TapLabel ||
                command is ParsedCommand.ToggleSwitch ||
                command is ParsedCommand.ScrollToLabel

        if (!isAsyncCommand) {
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

    private fun openSettingsShortcut(shortcutName: String): ExecutionResult {
        val clean = shortcutName.lowercase().trim()
        var targetAction: String? = null
        var matchedName: String = clean

        try {
            val jsonStr = context.assets.open("settings_shortcuts.json").bufferedReader().use { it.readText() }
            val root = org.json.JSONObject(jsonStr)
            val arr = root.getJSONArray("shortcuts")
            for (i in 0 until arr.length()) {
                val item = arr.getJSONObject(i)
                val name = item.getString("name")
                val action = item.getString("intent_action")
                val syns = item.getJSONArray("synonyms")
                var match = clean == name || clean.contains(name)
                if (!match) {
                    for (j in 0 until syns.length()) {
                        val s = syns.getString(j).lowercase().trim()
                        if (clean == s || clean.contains(s)) {
                            match = true
                            break
                        }
                    }
                }
                if (match) {
                    targetAction = action
                    matchedName = name
                    break
                }
            }
        } catch (_: Exception) {}

        if (targetAction != null) {
            try {
                val intent = Intent(targetAction).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (intent.resolveActivity(context.packageManager) != null) {
                    context.startActivity(intent)
                    return ExecutionResult.SettingsOpened(matchedName)
                }
            } catch (_: Exception) {}
        }

        // Fallback: Open standard settings and navigate on-screen
        try {
            val intent = Intent(Settings.ACTION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            if (PandaAccessibilityService.isRunning()) {
                PandaAccessibilityService.scrollToLabel(matchedName) { success, _ ->
                    if (success) {
                        PandaAccessibilityService.tapLabel(matchedName) { _, _ -> }
                    }
                }
            }
            return ExecutionResult.SettingsOpened(matchedName)
        } catch (_: Exception) {
            return ExecutionResult.Failure()
        }
    }

    private fun tapLabel(
        label: String,
        onAsyncResult: ((ExecutionResult) -> Unit)?
    ): ExecutionResult {
        if (!PandaAccessibilityService.isRunning()) {
            feedbackManager.playFailure()
            return ExecutionResult.Failure(R.string.status_accessibility_not_enabled)
        }
        PandaAccessibilityService.tapLabel(label) { success, reason ->
            if (success) {
                feedbackManager.playSuccess()
                onAsyncResult?.invoke(ExecutionResult.LabelTapped(label))
            } else {
                feedbackManager.playFailure()
                when {
                    reason.contains("safety") -> onAsyncResult?.invoke(ExecutionResult.ActionBlockedSafety)
                    reason.contains("Risky") -> onAsyncResult?.invoke(ExecutionResult.RiskyConfirmationNeeded(label))
                    reason.contains("Multiple") -> onAsyncResult?.invoke(ExecutionResult.LabelAmbiguous(label))
                    else -> onAsyncResult?.invoke(ExecutionResult.LabelNotFound(label))
                }
            }
        }
        return ExecutionResult.LabelTapped(label)
    }

    private fun toggleSwitch(
        label: String,
        enable: Boolean,
        onAsyncResult: ((ExecutionResult) -> Unit)?
    ): ExecutionResult {
        if (!PandaAccessibilityService.isRunning()) {
            feedbackManager.playFailure()
            return ExecutionResult.Failure(R.string.status_accessibility_not_enabled)
        }
        PandaAccessibilityService.toggleSwitch(label, enable) { success, _ ->
            val stateStr = if (enable) "on" else "off"
            if (success) {
                feedbackManager.playSuccess()
                onAsyncResult?.invoke(ExecutionResult.SwitchToggled(label, stateStr))
            } else {
                feedbackManager.playFailure()
                onAsyncResult?.invoke(ExecutionResult.LabelNotFound(label))
            }
        }
        return ExecutionResult.SwitchToggled(label, if (enable) "on" else "off")
    }

    private fun scrollToLabel(
        label: String,
        onAsyncResult: ((ExecutionResult) -> Unit)?
    ): ExecutionResult {
        if (!PandaAccessibilityService.isRunning()) {
            feedbackManager.playFailure()
            return ExecutionResult.Failure(R.string.status_accessibility_not_enabled)
        }
        PandaAccessibilityService.scrollToLabel(label) { success, _ ->
            if (success) {
                feedbackManager.playSuccess()
                onAsyncResult?.invoke(ExecutionResult.LabelScrolledTo(label))
            } else {
                feedbackManager.playFailure()
                onAsyncResult?.invoke(ExecutionResult.LabelNotFound(label))
            }
        }
        return ExecutionResult.LabelScrolledTo(label)
    }
}
