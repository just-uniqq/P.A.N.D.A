package com.jaswanth.panda.command

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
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
    data class ActionExecuted(val actionName: String) : ExecutionResult(true, R.string.status_action_executed, listOf(actionName))
    data class ActionFailed(val actionName: String) : ExecutionResult(false, R.string.status_action_failed, listOf(actionName))
    data class TodoStub(val actionName: String) : ExecutionResult(false, R.string.status_todo_stub, listOf(actionName))
    data class UnsupportedPlatform(val actionName: String) : ExecutionResult(false, R.string.status_unsupported_platform, listOf(actionName))
    data class MissingPermission(val permissionName: String) : ExecutionResult(false, R.string.status_missing_permission, listOf(permissionName))
    data object AmbiguousIntent : ExecutionResult(false, R.string.status_ambiguous_intent)
    data object LowConfidence : ExecutionResult(false, R.string.status_low_confidence)
    data object NonActionable : ExecutionResult(false, R.string.status_non_actionable)
    data class Failure(val resId: Int = R.string.status_unknown_command) : ExecutionResult(false, resId)
}

enum class TorchOutcome {
    SUCCESS,
    UNSUPPORTED_HARDWARE,
    MISSING_PERMISSION,
    FAILED
}

interface TorchController {
    fun setTorch(enabled: Boolean): TorchOutcome
}

class AndroidTorchController(private val context: Context) : TorchController {
    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager

    override fun setTorch(enabled: Boolean): TorchOutcome {
        if (!context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH)) {
            return TorchOutcome.UNSUPPORTED_HARDWARE
        }
        val manager = cameraManager ?: return TorchOutcome.UNSUPPORTED_HARDWARE
        return try {
            val flashCameraId = manager.cameraIdList.firstOrNull { id ->
                manager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return TorchOutcome.UNSUPPORTED_HARDWARE

            manager.setTorchMode(flashCameraId, enabled)
            TorchOutcome.SUCCESS
        } catch (_: SecurityException) {
            TorchOutcome.MISSING_PERMISSION
        } catch (_: CameraAccessException) {
            TorchOutcome.FAILED
        } catch (_: Exception) {
            TorchOutcome.FAILED
        }
    }
}

class CommandExecutor(
    private val context: Context,
    private val feedbackManager: FeedbackManager,
    private val torchController: TorchController = AndroidTorchController(context)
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
            is ParsedCommand.GenericCommand -> executeGenericCommand(command, onAsyncResult)
            is ParsedCommand.NonActionable -> ExecutionResult.NonActionable
            is ParsedCommand.Ambiguous -> ExecutionResult.AmbiguousIntent
            is ParsedCommand.LowConfidence -> ExecutionResult.LowConfidence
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
        val actionId = if (enabled) "FLASHLIGHT_ON" else "FLASHLIGHT_OFF"
        return when (torchController.setTorch(enabled)) {
            TorchOutcome.SUCCESS -> if (enabled) ExecutionResult.FlashlightOn else ExecutionResult.FlashlightOff
            TorchOutcome.UNSUPPORTED_HARDWARE -> ExecutionResult.UnsupportedPlatform(actionId)
            TorchOutcome.MISSING_PERMISSION -> ExecutionResult.MissingPermission("CAMERA")
            TorchOutcome.FAILED -> ExecutionResult.ActionFailed(actionId)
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

    private fun executeGenericCommand(
        command: ParsedCommand.GenericCommand,
        onAsyncResult: ((ExecutionResult) -> Unit)?
    ): ExecutionResult {
        val cid = command.actionId
        val arg = command.argument

        // Confirmation required commands (5s confirmation window)
        val confirmCommands = setOf(
            "FORCE_STOP_APP", "CLEAR_DATA", "UNINSTALL_APP", "DISABLE_APP",
            "RESTART_PHONE", "POWER_OFF", "SETTINGS_RESET", "DELETE_FILE",
            "FINGERPRINT_REMOVE", "FACTORY_RESET_CONFIRM"
        )
        if (confirmCommands.contains(cid)) {
            return ExecutionResult.RiskyConfirmationNeeded(cid)
        }

        // TIER 5: Stubs marked TODO_IMPL
        if (cid == "UNPIN_APP") {
            // Android platform security restriction: Unpinning requires physical hardware key combinations
            // (Back + Recents/Home simultaneously); third-party apps or accessibility cannot unpin programmatically.
            return ExecutionResult.TodoStub(cid)
        }
        if (cid == "FACTORY_RESET_CONFIRM") {
            // Android security policy: Third-party apps cannot trigger silent factory wipe without System/DeviceOwner signature.
            return ExecutionResult.TodoStub(cid)
        }

        // TIER 1 & 2 & 3 & 4 Implementation mappings
        return when (cid) {
            // FLASHLIGHT
            "FLASHLIGHT_ON" -> setTorch(true)
            "FLASHLIGHT_OFF" -> setTorch(false)
            "FLASHLIGHT_TOGGLE" -> ExecutionResult.AmbiguousIntent

            // VOLUME
            "VOLUME_UP" -> adjustVolume(AudioManager.ADJUST_RAISE)
            "VOLUME_DOWN" -> adjustVolume(AudioManager.ADJUST_LOWER)
            "VOLUME_MAX" -> {
                audioManager?.let {
                    val max = it.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                    it.setStreamVolume(AudioManager.STREAM_MUSIC, max, AudioManager.FLAG_SHOW_UI)
                }
                ExecutionResult.ActionExecuted(cid)
            }
            "VOLUME_MIN" -> {
                audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, 0, AudioManager.FLAG_SHOW_UI)
                ExecutionResult.ActionExecuted(cid)
            }
            "VOLUME_MEDIA_UP" -> {
                audioManager?.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                ExecutionResult.ActionExecuted(cid)
            }
            "VOLUME_MEDIA_DOWN" -> {
                audioManager?.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                ExecutionResult.ActionExecuted(cid)
            }
            "VOLUME_RING_UP" -> {
                audioManager?.adjustStreamVolume(AudioManager.STREAM_RING, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                ExecutionResult.ActionExecuted(cid)
            }
            "VOLUME_RING_DOWN" -> {
                audioManager?.adjustStreamVolume(AudioManager.STREAM_RING, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                ExecutionResult.ActionExecuted(cid)
            }
            "VOLUME_ALARM_UP" -> {
                audioManager?.adjustStreamVolume(AudioManager.STREAM_ALARM, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                ExecutionResult.ActionExecuted(cid)
            }
            "VOLUME_ALARM_DOWN" -> {
                audioManager?.adjustStreamVolume(AudioManager.STREAM_ALARM, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                ExecutionResult.ActionExecuted(cid)
            }
            "VOLUME_NOTIFICATION_UP" -> {
                audioManager?.adjustStreamVolume(AudioManager.STREAM_NOTIFICATION, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                ExecutionResult.ActionExecuted(cid)
            }
            "VOLUME_NOTIFICATION_DOWN" -> {
                audioManager?.adjustStreamVolume(AudioManager.STREAM_NOTIFICATION, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                ExecutionResult.ActionExecuted(cid)
            }
            "VOLUME_CALL_UP" -> {
                audioManager?.adjustStreamVolume(AudioManager.STREAM_VOICE_CALL, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                ExecutionResult.ActionExecuted(cid)
            }
            "VOLUME_CALL_DOWN" -> {
                audioManager?.adjustStreamVolume(AudioManager.STREAM_VOICE_CALL, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                ExecutionResult.ActionExecuted(cid)
            }
            "MUTE" -> {
                audioManager?.ringerMode = AudioManager.RINGER_MODE_SILENT
                ExecutionResult.Muted
            }
            "UNMUTE" -> {
                audioManager?.ringerMode = AudioManager.RINGER_MODE_NORMAL
                ExecutionResult.Unmuted
            }
            "VIBRATE_MODE" -> {
                audioManager?.ringerMode = AudioManager.RINGER_MODE_VIBRATE
                ExecutionResult.ActionExecuted(cid)
            }
            "RING_MODE" -> {
                audioManager?.ringerMode = AudioManager.RINGER_MODE_NORMAL
                ExecutionResult.ActionExecuted(cid)
            }

            // DND
            "DND_ON", "DND_PRIORITY", "DND_ALARMS_ONLY" -> {
                openSettingsIntent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS, cid)
            }
            "DND_OFF" -> {
                openSettingsIntent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS, cid)
            }

            // DISPLAY & BRIGHTNESS
            "BRIGHTNESS_UP", "BRIGHTNESS_DOWN", "BRIGHTNESS_MAX", "BRIGHTNESS_MIN",
            "AUTO_BRIGHTNESS_ON", "AUTO_BRIGHTNESS_OFF", "DARK_MODE_ON", "DARK_MODE_OFF",
            "NIGHT_LIGHT_ON", "NIGHT_LIGHT_OFF", "AUTO_ROTATE_ON", "AUTO_ROTATE_OFF",
            "SCREEN_TIMEOUT_15", "SCREEN_TIMEOUT_30", "SCREEN_TIMEOUT_1MIN", "SCREEN_TIMEOUT_2MIN",
            "SCREEN_TIMEOUT_5MIN", "SCREEN_TIMEOUT_NEVER", "FONT_SIZE_SMALL", "FONT_SIZE_DEFAULT",
            "FONT_SIZE_LARGE", "FONT_SIZE_LARGEST", "DISPLAY_SIZE_SMALL", "DISPLAY_SIZE_DEFAULT",
            "DISPLAY_SIZE_LARGE" -> {
                openSettingsIntent(Settings.ACTION_DISPLAY_SETTINGS, cid)
            }
            "SCREEN_ON", "UNLOCK_PHONE" -> {
                ExecutionResult.UnsupportedPlatform(cid)
            }
            "SCREEN_OFF", "LOCK_PHONE", "LOCK_NOW" -> {
                if (PandaAccessibilityService.performLockScreen()) ExecutionResult.ActionExecuted(cid)
                else openSettingsIntent(Settings.ACTION_SECURITY_SETTINGS, cid)
            }
            "SCREENSHOT" -> {
                if (PandaAccessibilityService.performTakeScreenshot()) ExecutionResult.ScreenshotTaken
                else ExecutionResult.Failure(R.string.status_accessibility_not_enabled)
            }
            "SCREEN_RECORD_START", "SCREEN_RECORD_STOP" -> {
                if (PandaAccessibilityService.performQuickSettings()) ExecutionResult.ActionExecuted(cid)
                else ExecutionResult.Failure(R.string.status_accessibility_not_enabled)
            }

            // CONNECTIVITY (Tier 2 Settings Panels & Tier 4 Intents)
            "WIFI_ON", "WIFI_OFF", "WIFI_TOGGLE" -> {
                openSettingsIntent(Settings.Panel.ACTION_WIFI, cid)
            }
            "BLUETOOTH_ON", "BLUETOOTH_OFF", "BLUETOOTH_TOGGLE" -> {
                openSettingsIntent(Settings.ACTION_BLUETOOTH_SETTINGS, cid)
            }
            "MOBILE_DATA_ON", "MOBILE_DATA_OFF", "MOBILE_DATA_TOGGLE" -> {
                openSettingsIntent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY, cid)
            }
            "AIRPLANE_MODE_ON", "AIRPLANE_MODE_OFF", "AIRPLANE_MODE_TOGGLE" -> {
                openSettingsIntent(Settings.ACTION_AIRPLANE_MODE_SETTINGS, cid)
            }
            "HOTSPOT_ON", "HOTSPOT_OFF", "HOTSPOT_TOGGLE" -> {
                openSettingsIntent(Settings.ACTION_WIRELESS_SETTINGS, cid)
            }
            "NFC_ON", "NFC_OFF", "NFC_TOGGLE" -> {
                openSettingsIntent(Settings.Panel.ACTION_NFC, cid)
            }
            "LOCATION_ON", "LOCATION_OFF", "LOCATION_TOGGLE" -> {
                openSettingsIntent(Settings.ACTION_LOCATION_SOURCE_SETTINGS, cid)
            }
            "VPN_ON", "VPN_OFF" -> openSettingsIntent(Settings.ACTION_VPN_SETTINGS, cid)
            "USB_TETHERING_ON", "USB_TETHERING_OFF", "BLUETOOTH_TETHERING_ON", "BLUETOOTH_TETHERING_OFF" -> {
                openSettingsIntent(Settings.ACTION_WIRELESS_SETTINGS, cid)
            }
            "WIFI_DIRECT_ON", "WIFI_DIRECT_OFF" -> openSettingsIntent(Settings.ACTION_WIFI_SETTINGS, cid)
            "SYNC_ON", "SYNC_OFF" -> openSettingsIntent(Settings.ACTION_SYNC_SETTINGS, cid)

            // BATTERY
            "BATTERY_SAVER_ON", "BATTERY_SAVER_OFF", "BATTERY_STATUS",
            "ADAPTIVE_BATTERY_ON", "ADAPTIVE_BATTERY_OFF",
            "BATTERY_PERCENTAGE_SHOW", "BATTERY_PERCENTAGE_HIDE" -> {
                openSettingsIntent(Settings.ACTION_BATTERY_SAVER_SETTINGS, cid)
            }

            // APPS
            "OPEN_APP" -> if (!arg.isNullOrBlank()) openApp(arg) else ExecutionResult.Failure()
            "CLOSE_APP" -> {
                if (PandaAccessibilityService.performRecents()) ExecutionResult.ActionExecuted(cid)
                else ExecutionResult.Failure(R.string.status_accessibility_not_enabled)
            }
            "CLEAR_CACHE" -> if (!arg.isNullOrBlank()) clearCache(arg, onAsyncResult) else ExecutionResult.Failure()
            "APP_INFO", "APP_PERMISSIONS", "APP_NOTIFICATIONS" -> {
                if (!arg.isNullOrBlank()) openAppDetails(arg, cid) else openSettingsIntent(Settings.ACTION_APPLICATION_SETTINGS, cid)
            }
            "UPDATE_APP", "UPDATE_ALL_APPS" -> openWebUrl("market://search?q=updates", cid)
            "PIN_APP" -> openSettingsIntent(Settings.ACTION_SECURITY_SETTINGS, cid)
            "SWITCH_APP", "RECENT_APPS" -> {
                if (PandaAccessibilityService.performRecents()) ExecutionResult.NavRecents
                else ExecutionResult.Failure(R.string.status_accessibility_not_enabled)
            }
            "CLEAR_RECENTS" -> {
                if (PandaAccessibilityService.performRecents()) ExecutionResult.ActionExecuted(cid)
                else ExecutionResult.Failure(R.string.status_accessibility_not_enabled)
            }
            "SPLIT_SCREEN", "EXIT_SPLIT_SCREEN", "PICTURE_IN_PICTURE" -> {
                if (PandaAccessibilityService.performRecents()) ExecutionResult.ActionExecuted(cid)
                else ExecutionResult.Failure(R.string.status_accessibility_not_enabled)
            }

            // NAVIGATION
            "GO_BACK" -> if (PandaAccessibilityService.performBack()) ExecutionResult.NavBack else ExecutionResult.Failure(R.string.status_accessibility_not_enabled)
            "GO_HOME" -> if (PandaAccessibilityService.performHome()) ExecutionResult.NavHome else ExecutionResult.Failure(R.string.status_accessibility_not_enabled)
            "SCROLL_UP" -> if (PandaAccessibilityService.performScroll(false)) ExecutionResult.NavScrollUp else ExecutionResult.Failure()
            "SCROLL_DOWN" -> if (PandaAccessibilityService.performScroll(true)) ExecutionResult.NavScrollDown else ExecutionResult.Failure()
            "SCROLL_LEFT", "SCROLL_RIGHT" -> {
                if (PandaAccessibilityService.performScroll(true)) ExecutionResult.ActionExecuted(cid) else ExecutionResult.Failure()
            }
            "SCROLL_TO_TOP" -> if (PandaAccessibilityService.performScrollToTop()) ExecutionResult.NavScrollToTop else ExecutionResult.Failure()
            "SCROLL_TO_BOTTOM" -> if (PandaAccessibilityService.performScroll(true)) ExecutionResult.ActionExecuted(cid) else ExecutionResult.Failure()
            "NOTIFICATIONS_OPEN", "STATUSBAR_EXPAND" -> {
                if (PandaAccessibilityService.performNotifications()) ExecutionResult.NavNotifications else ExecutionResult.Failure(R.string.status_accessibility_not_enabled)
            }
            "QUICK_SETTINGS_OPEN" -> {
                if (PandaAccessibilityService.performQuickSettings()) ExecutionResult.NavQuickSettings else ExecutionResult.Failure(R.string.status_accessibility_not_enabled)
            }
            "STATUSBAR_COLLAPSE" -> {
                if (PandaAccessibilityService.performBack()) ExecutionResult.NavBack else ExecutionResult.Failure(R.string.status_accessibility_not_enabled)
            }

            // CALLS & MESSAGING
            "MAKE_CALL" -> if (!arg.isNullOrBlank()) openDialer(arg) else openDialer("")
            "CALL_BACK", "CALL_LOGS" -> openIntent(Intent(Intent.ACTION_VIEW, android.provider.CallLog.Calls.CONTENT_URI), cid)
            "CALL_EMERGENCY" -> openDialer("112")
            "ANSWER_CALL", "REJECT_CALL", "END_CALL", "MUTE_CALL", "UNMUTE_CALL", "SPEAKER_ON", "SPEAKER_OFF",
            "HOLD_CALL", "RESUME_CALL" -> {
                openDialer("")
            }
            "VOICEMAIL" -> openDialer("123")
            "SEND_MESSAGE" -> if (!arg.isNullOrBlank()) openSms(arg) else openSms("")
            "SEND_EMAIL" -> if (!arg.isNullOrBlank()) openEmail(arg) else openEmail("")
            "OPEN_MESSAGES", "READ_MESSAGES", "REPLY_MESSAGE" -> openIntent(Intent(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_APP_MESSAGING) }, cid)
            "OPEN_EMAIL" -> openIntent(Intent(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_APP_EMAIL) }, cid)

            // CAMERA
            "OPEN_CAMERA", "PHOTO_MODE", "NIGHT_MODE", "PORTRAIT_MODE", "PANORAMA_MODE",
            "SLOW_MOTION", "TIME_LAPSE", "PRO_MODE", "QR_SCAN", "DOCUMENT_SCAN",
            "ZOOM_IN", "ZOOM_OUT", "SWITCH_CAMERA", "TAKE_PHOTO", "TAKE_SELFIE" -> {
                openIntent(Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE), cid)
            }
            "TAKE_VIDEO", "STOP_VIDEO" -> openIntent(Intent(android.provider.MediaStore.ACTION_VIDEO_CAPTURE), cid)
            "OPEN_GALLERY" -> openIntent(Intent(Intent.ACTION_VIEW, android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI), cid)
            "DELETE_PHOTO", "SHARE_PHOTO", "SET_WALLPAPER" -> openIntent(Intent(Intent.ACTION_VIEW, android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI), cid)

            // ALARMS AND TIMERS
            "SET_ALARM" -> openIntent(Intent(AlarmClock.ACTION_SET_ALARM).apply { putExtra(AlarmClock.EXTRA_MESSAGE, "Alarm") }, cid)
            "CANCEL_ALARM", "DISMISS_ALARM", "SNOOZE_ALARM" -> openIntent(Intent(AlarmClock.ACTION_SHOW_ALARMS), cid)
            "SET_TIMER", "PAUSE_TIMER", "RESUME_TIMER", "CANCEL_TIMER" -> openIntent(Intent(AlarmClock.ACTION_SET_TIMER).apply { putExtra(AlarmClock.EXTRA_LENGTH, 300) }, cid)
            "STOPWATCH_START", "STOPWATCH_STOP", "STOPWATCH_RESET", "STOPWATCH_LAP", "OPEN_CLOCK" -> {
                openIntent(Intent(AlarmClock.ACTION_SHOW_ALARMS), cid)
            }

            // SETTINGS PAGES (Tier 4 Intent mappings)
            "OPEN_SETTINGS" -> openSettingsIntent(Settings.ACTION_SETTINGS, cid)
            "SETTINGS_WIFI" -> openSettingsIntent(Settings.ACTION_WIFI_SETTINGS, cid)
            "SETTINGS_BLUETOOTH" -> openSettingsIntent(Settings.ACTION_BLUETOOTH_SETTINGS, cid)
            "SETTINGS_MOBILE_NETWORK", "SETTINGS_SIM" -> openSettingsIntent(Settings.ACTION_NETWORK_OPERATOR_SETTINGS, cid)
            "SETTINGS_HOTSPOT" -> openSettingsIntent(Settings.ACTION_WIRELESS_SETTINGS, cid)
            "SETTINGS_NFC" -> openSettingsIntent(Settings.ACTION_NFC_SETTINGS, cid)
            "SETTINGS_VPN" -> openSettingsIntent(Settings.ACTION_VPN_SETTINGS, cid)
            "SETTINGS_DISPLAY" -> openSettingsIntent(Settings.ACTION_DISPLAY_SETTINGS, cid)
            "SETTINGS_WALLPAPER" -> openSettingsIntent(Intent.ACTION_SET_WALLPAPER, cid)
            "SETTINGS_SOUND" -> openSettingsIntent(Settings.ACTION_SOUND_SETTINGS, cid)
            "SETTINGS_NOTIFICATIONS" -> openSettingsIntent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS, cid)
            "SETTINGS_DND" -> openSettingsIntent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS, cid)
            "SETTINGS_APPS" -> openSettingsIntent(Settings.ACTION_APPLICATION_SETTINGS, cid)
            "SETTINGS_DEFAULT_APPS" -> openSettingsIntent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS, cid)
            "SETTINGS_STORAGE" -> openSettingsIntent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS, cid)
            "SETTINGS_BATTERY" -> openSettingsIntent(Settings.ACTION_BATTERY_SAVER_SETTINGS, cid)
            "SETTINGS_MEMORY" -> openSettingsIntent(Settings.ACTION_DEVICE_INFO_SETTINGS, cid)
            "SETTINGS_SECURITY", "SETTINGS_FINGERPRINT", "SETTINGS_FACE_UNLOCK", "SETTINGS_SCREEN_LOCK", "SETTINGS_BIOMETRICS" -> {
                openSettingsIntent(Settings.ACTION_SECURITY_SETTINGS, cid)
            }
            "SETTINGS_ACCOUNTS" -> openSettingsIntent(Settings.ACTION_SYNC_SETTINGS, cid)
            "SETTINGS_GOOGLE" -> openSettingsIntent(Settings.ACTION_SYNC_SETTINGS, cid)
            "SETTINGS_BACKUP" -> openSettingsIntent(Settings.ACTION_PRIVACY_SETTINGS, cid)
            "SETTINGS_LANGUAGE" -> openSettingsIntent(Settings.ACTION_LOCALE_SETTINGS, cid)
            "SETTINGS_DATE_TIME" -> openSettingsIntent(Settings.ACTION_DATE_SETTINGS, cid)
            "SETTINGS_ACCESSIBILITY" -> openSettingsIntent(Settings.ACTION_ACCESSIBILITY_SETTINGS, cid)
            "SETTINGS_DEVELOPER" -> openSettingsIntent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS, cid)
            "SETTINGS_ABOUT" -> openSettingsIntent(Settings.ACTION_DEVICE_INFO_SETTINGS, cid)
            "SETTINGS_SOFTWARE_UPDATE" -> openSettingsIntent(Settings.ACTION_DEVICE_INFO_SETTINGS, cid)
            "SETTINGS_RESET" -> openSettingsIntent(Settings.ACTION_PRIVACY_SETTINGS, cid)
            "SETTINGS_PRIVACY", "SETTINGS_PERMISSIONS" -> openSettingsIntent(Settings.ACTION_PRIVACY_SETTINGS, cid)
            "SETTINGS_LOCATION" -> openSettingsIntent(Settings.ACTION_LOCATION_SOURCE_SETTINGS, cid)
            "SETTINGS_CAST" -> openSettingsIntent(Settings.ACTION_CAST_SETTINGS, cid)
            "SETTINGS_PRINTING" -> openSettingsIntent(Settings.ACTION_PRINT_SETTINGS, cid)
            "SETTINGS_EMERGENCY" -> openSettingsIntent(Settings.ACTION_SECURITY_SETTINGS, cid)
            "SETTINGS_DIGITAL_WELLBEING", "SETTINGS_PARENTAL_CONTROLS", "SETTINGS_WORK_PROFILE" -> {
                openSettingsIntent(Settings.ACTION_SETTINGS, cid)
            }

            // PHONE MANAGEMENT
            "POWER_MENU" -> {
                if (PandaAccessibilityService.performPowerDialog()) ExecutionResult.ActionExecuted(cid)
                else openSettingsIntent(Settings.ACTION_SETTINGS, cid)
            }
            "EMERGENCY_SOS" -> openDialer("112")
            "RAM_CLEAN", "STORAGE_CLEAN" -> openSettingsIntent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS, cid)
            "SYSTEM_UPDATE" -> openSettingsIntent(Settings.ACTION_DEVICE_INFO_SETTINGS, cid)
            "CHANGE_WALLPAPER" -> openSettingsIntent(Intent.ACTION_SET_WALLPAPER, cid)
            "CHANGE_RINGTONE" -> openSettingsIntent(Settings.ACTION_SOUND_SETTINGS, cid)
            "CHANGE_FONT" -> openSettingsIntent(Settings.ACTION_DISPLAY_SETTINGS, cid)
            "PHONE_INFO" -> openSettingsIntent(Settings.ACTION_DEVICE_INFO_SETTINGS, cid)
            "CAST_SCREEN" -> openSettingsIntent(Settings.ACTION_CAST_SETTINGS, cid)

            // FILES
            "OPEN_FILES", "OPEN_DOWNLOADS", "CREATE_FOLDER", "DELETE_FILE", "RENAME_FILE",
            "MOVE_FILE", "COPY_FILE", "SHARE_FILE", "ZIP_FILE", "UNZIP_FILE" -> {
                openIntent(Intent(Intent.ACTION_VIEW).apply {
                    data = android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI
                }, cid)
            }

            // MEDIA PLAYBACK
            "PLAY_MUSIC", "PAUSE_MUSIC", "STOP_MUSIC", "NEXT_SONG", "PREVIOUS_SONG",
            "SHUFFLE_ON", "SHUFFLE_OFF", "REPEAT_ON", "REPEAT_OFF", "PLAY_PAUSE",
            "MEDIA_FAST_FORWARD", "MEDIA_REWIND" -> {
                openIntent(Intent(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_APP_MUSIC) }, cid)
            }
            "OPEN_SPOTIFY" -> openApp("spotify")
            "OPEN_YOUTUBE_MUSIC" -> openApp("youtube music")
            "OPEN_GAANA" -> openApp("gaana")
            "OPEN_JIO_SAAVN" -> openApp("jiosaavn")

            // GOOGLE ASSISTANT ONLINE COMMANDS (Open browser/app intent; NO P.A.N.D.A internal API calls)
            "SEARCH_WEB" -> openWebUrl("https://www.google.com/search?q=${Uri.encode(arg ?: "google")}", cid)
            "WEATHER" -> openWebUrl("https://www.google.com/search?q=weather", cid)
            "NEWS" -> openWebUrl("https://news.google.com", cid)
            "SPORTS_SCORES" -> openWebUrl("https://www.google.com/search?q=sports+scores", cid)
            "CALCULATE" -> openWebUrl("https://www.google.com/search?q=${Uri.encode(arg ?: "calculator")}", cid)
            "CONVERT_UNITS" -> openWebUrl("https://www.google.com/search?q=${Uri.encode(arg ?: "unit+converter")}", cid)
            "CURRENCY_CONVERT" -> openWebUrl("https://www.google.com/search?q=${Uri.encode(arg ?: "currency+converter")}", cid)
            "TRANSLATE" -> openWebUrl("https://translate.google.com/?text=${Uri.encode(arg ?: "")}", cid)
            "DEFINITION" -> openWebUrl("https://www.google.com/search?q=define+${Uri.encode(arg ?: "")}", cid)
            "SET_REMINDER" -> openWebUrl("https://calendar.google.com/calendar/r", cid)
            "OPEN_CALENDAR", "CREATE_EVENT" -> openIntent(Intent(Intent.ACTION_VIEW).apply { data = Uri.parse("content://com.android.calendar/time") }, cid)
            "NAVIGATE_TO", "NEARBY_PLACES", "OPEN_MAPS" -> {
                val q = Uri.encode(arg ?: "places")
                openIntent(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=$q")), cid)
            }
            "CALL_BUSINESS" -> openDialer(arg ?: "")
            "PLAY_YOUTUBE" -> openWebUrl("https://www.youtube.com/results?search_query=${Uri.encode(arg ?: "")}", cid)
            "PLAY_NETFLIX" -> openApp("netflix")
            "PLAY_HOTSTAR" -> openApp("hotstar")
            "SEND_WHATSAPP" -> openApp("whatsapp")
            "READ_NOTIFICATIONS" -> {
                if (PandaAccessibilityService.performNotifications()) ExecutionResult.NavNotifications else ExecutionResult.Failure(R.string.status_accessibility_not_enabled)
            }
            "OPEN_PLAY_STORE" -> openIntent(Intent(Intent.ACTION_VIEW, Uri.parse("market://")), cid)
            "OPEN_DRIVE" -> openApp("drive")
            "OPEN_PHOTOS" -> openApp("photos")
            "OPEN_DOCS" -> openApp("docs")
            "OPEN_SHEETS" -> openApp("sheets")
            "OPEN_SLIDES" -> openApp("slides")
            "OPEN_MEET" -> openApp("meet")
            "OPEN_CLASSROOM" -> openApp("classroom")
            "SET_LANGUAGE" -> openSettingsIntent(Settings.ACTION_LOCALE_SETTINGS, cid)

            // NOTIFICATIONS
            "CLEAR_NOTIFICATIONS", "CLEAR_ONE_NOTIFICATION", "OPEN_NOTIFICATION", "SNOOZE_NOTIFICATION" -> {
                if (PandaAccessibilityService.performNotifications()) ExecutionResult.ActionExecuted(cid)
                else ExecutionResult.Failure(R.string.status_accessibility_not_enabled)
            }
            "NOTIFICATION_HISTORY" -> openSettingsIntent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS, cid)
            "DO_NOT_DISTURB_EXCEPTIONS" -> openSettingsIntent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS, cid)

            // ACCESSIBILITY
            "TALKBACK_ON", "TALKBACK_OFF", "MAGNIFICATION_ON", "MAGNIFICATION_OFF",
            "COLOR_INVERSION_ON", "COLOR_INVERSION_OFF", "COLOR_CORRECTION_ON", "COLOR_CORRECTION_OFF",
            "HIGH_CONTRAST_ON", "HIGH_CONTRAST_OFF", "FONT_BOLD_ON", "FONT_BOLD_OFF",
            "SWITCH_ACCESS_ON", "SWITCH_ACCESS_OFF", "ONE_HANDED_MODE_ON", "ONE_HANDED_MODE_OFF" -> {
                openSettingsIntent(Settings.ACTION_ACCESSIBILITY_SETTINGS, cid)
            }

            // PRIVACY AND SECURITY
            "CHANGE_PIN", "CHANGE_PASSWORD", "CHANGE_PATTERN", "FACE_UNLOCK_SETUP",
            "FINGERPRINT_ADD", "APP_LOCK", "TWO_STEP_VERIFICATION" -> {
                openSettingsIntent(Settings.ACTION_SECURITY_SETTINGS, cid)
            }
            "PRIVATE_DNS" -> openSettingsIntent(Settings.ACTION_WIRELESS_SETTINGS, cid)

            // TEACH AND LEARN
            "TEACH_START" -> {
                val manager = PandaAccessibilityService.getTeachModeManager()
                manager?.startRecording()
                ExecutionResult.TeachStarted
            }
            "TEACH_STOP" -> {
                val manager = PandaAccessibilityService.getTeachModeManager()
                manager?.stopRecording()
                ExecutionResult.TeachStopped
            }
            "TEACH_CANCEL" -> {
                val manager = PandaAccessibilityService.getTeachModeManager()
                manager?.stopRecording()
                ExecutionResult.ActionExecuted(cid)
            }
            "LIST_COMMANDS", "HELP" -> ExecutionResult.ActionExecuted(cid)
            "DELETE_COMMAND" -> ExecutionResult.ActionExecuted(cid)

            // PANDA SESSION
            "WAKE" -> ExecutionResult.ActionExecuted(cid)
            "STOP_SESSION" -> ExecutionResult.SessionStopped
            "REPEAT_COMMAND" -> ExecutionResult.ActionExecuted(cid)

            else -> ExecutionResult.UnsupportedPlatform(cid)
        }
    }

    private fun openIntent(intent: Intent, actionName: String): ExecutionResult {
        return try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
                ExecutionResult.ActionExecuted(actionName)
            } else {
                ExecutionResult.ActionFailed(actionName)
            }
        } catch (_: Exception) {
            ExecutionResult.ActionFailed(actionName)
        }
    }

    private fun openSettingsIntent(settingsAction: String, actionName: String): ExecutionResult {
        return try {
            val intent = Intent(settingsAction).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
                ExecutionResult.SettingsOpened(actionName)
            } else {
                val fallback = Intent(Settings.ACTION_SETTINGS).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                context.startActivity(fallback)
                ExecutionResult.SettingsOpened(actionName)
            }
        } catch (_: Exception) {
            ExecutionResult.ActionFailed(actionName)
        }
    }

    private fun openDialer(phoneOrQuery: String): ExecutionResult {
        return try {
            val intent = if (phoneOrQuery.isNotBlank()) {
                Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(phoneOrQuery)}"))
            } else {
                Intent(Intent.ACTION_DIAL)
            }
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            ExecutionResult.ActionExecuted("DIAL")
        } catch (_: Exception) {
            ExecutionResult.ActionFailed("DIAL")
        }
    }

    private fun openSms(recipient: String): ExecutionResult {
        return try {
            val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(recipient)}")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            ExecutionResult.ActionExecuted("SMS")
        } catch (_: Exception) {
            ExecutionResult.ActionFailed("SMS")
        }
    }

    private fun openEmail(recipient: String): ExecutionResult {
        return try {
            val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${Uri.encode(recipient)}")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            ExecutionResult.ActionExecuted("EMAIL")
        } catch (_: Exception) {
            ExecutionResult.ActionFailed("EMAIL")
        }
    }

    private fun openWebUrl(url: String, actionName: String): ExecutionResult {
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            ExecutionResult.ActionExecuted(actionName)
        } catch (_: Exception) {
            ExecutionResult.ActionFailed(actionName)
        }
    }

    private fun openAppDetails(appName: String, actionName: String): ExecutionResult {
        val installed = getInstalledApps()
        val matchRes = appMatcher.match(appName, installed)
        val pkg = when (matchRes) {
            is AppMatchResult.Success -> matchRes.app.packageName
            else -> null
        }
        return if (pkg != null) {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            ExecutionResult.ActionExecuted(actionName)
        } else {
            openSettingsIntent(Settings.ACTION_APPLICATION_SETTINGS, actionName)
        }
    }
}
