package com.jaswanth.panda.accessibility

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import java.util.concurrent.atomic.AtomicBoolean

class PandaAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        private var instance: PandaAccessibilityService? = null

        fun isRunning(): Boolean = instance != null

        fun isEnabled(context: Context): Boolean {
            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            val myServiceName = "${context.packageName}/${PandaAccessibilityService::class.java.name}"
            return enabledServices.split(":").any { it.equals(myServiceName, ignoreCase = true) }
        }

        fun executeRecipe(
            recipe: UiRecipe,
            onResult: (Boolean, String) -> Unit
        ) {
            val service = instance
            if (service == null) {
                onResult(false, "Accessibility service is not running")
                return
            }
            service.startRecipe(recipe, onResult)
        }

        fun executeMacro(
            macro: com.jaswanth.panda.teach.UserMacro,
            onResult: (Boolean, String) -> Unit
        ) {
            val service = instance
            if (service == null) {
                onResult(false, "Accessibility service is not running")
                return
            }
            service.startMacro(macro, onResult)
        }

        fun getTeachModeManager(): com.jaswanth.panda.teach.TeachModeManager? = instance?.teachModeManager
    }

    private val safetyFilter = SafetyFilter()
    private val mainHandler = Handler(Looper.getMainLooper())
    var teachModeManager: com.jaswanth.panda.teach.TeachModeManager? = null
        private set

    private var activeRecipe: UiRecipe? = null
    private var activeMacro: com.jaswanth.panda.teach.UserMacro? = null
    private var currentStepIndex = 0
    private var callback: ((Boolean, String) -> Unit)? = null
    private val isExecuting = AtomicBoolean(false)
    private var stepStartTime = 0L
    private var lastScreenHash = 0
    private var waitingForScreenChange = false

    private val stepCheckRunnable = object : Runnable {
        override fun run() {
            if (isExecuting.get()) {
                if (activeRecipe != null) {
                    evaluateCurrentStep()
                } else if (activeMacro != null) {
                    evaluateCurrentMacroStep()
                }
                mainHandler.postDelayed(this, 300)
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        teachModeManager = com.jaswanth.panda.teach.TeachModeManager(applicationContext)
        try {
            val info = serviceInfo ?: android.accessibilityservice.AccessibilityServiceInfo()
            info.eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                    AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED or
                    AccessibilityEvent.TYPE_WINDOWS_CHANGED or
                    AccessibilityEvent.TYPE_VIEW_CLICKED or
                    AccessibilityEvent.TYPE_VIEW_SCROLLED or
                    AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED
            info.feedbackType = android.accessibilityservice.AccessibilityServiceInfo.FEEDBACK_GENERIC
            info.flags = android.accessibilityservice.AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS or
                    android.accessibilityservice.AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS or
                    android.accessibilityservice.AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS
            info.notificationTimeout = 100
            serviceInfo = info
            android.util.Log.d("PandaA11y", "PandaAccessibilityService connected and configured")
        } catch (e: Exception) {
            android.util.Log.e("PandaA11y", "Error configuring serviceInfo", e)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        instance = null
        stopExecution(false, "Service destroyed")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event != null && teachModeManager?.isRecording?.value == true) {
            teachModeManager?.processAccessibilityEvent(event)
        }
        if (!isExecuting.get()) return
        if (activeRecipe != null) {
            evaluateCurrentStep()
        } else if (activeMacro != null) {
            evaluateCurrentMacroStep()
        }
    }

    override fun onInterrupt() {
        stopExecution(false, "Service interrupted")
    }

    @Synchronized
    fun startRecipe(recipe: UiRecipe, onResult: (Boolean, String) -> Unit) {
        if (isExecuting.get()) {
            onResult(false, "Another automation task is currently in progress")
            return
        }

        activeRecipe = recipe
        activeMacro = null
        currentStepIndex = 0
        callback = onResult
        isExecuting.set(true)
        stepStartTime = System.currentTimeMillis()

        mainHandler.post(stepCheckRunnable)

        // Set global recipe timeout
        mainHandler.postDelayed({
            if (isExecuting.get()) {
                stopExecution(false, "Recipe timed out")
            }
        }, recipe.timeoutMs)
    }

    @Synchronized
    fun startMacro(macro: com.jaswanth.panda.teach.UserMacro, onResult: (Boolean, String) -> Unit) {
        if (isExecuting.get()) {
            onResult(false, "Another automation task is currently in progress")
            return
        }

        if (macro.steps.isEmpty()) {
            onResult(false, "Macro has no steps")
            return
        }

        activeMacro = macro
        activeRecipe = null
        currentStepIndex = 0
        callback = onResult
        isExecuting.set(true)
        stepStartTime = System.currentTimeMillis()
        waitingForScreenChange = false
        lastScreenHash = 0

        // Launch the initial package if needed
        val firstPackage = macro.steps.first().packageName
        if (firstPackage.isNotBlank() && firstPackage != packageName) {
            try {
                val launchIntent = packageManager.getLaunchIntentForPackage(firstPackage)
                if (launchIntent != null) {
                    launchIntent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                    startActivity(launchIntent)
                }
            } catch (_: Exception) {
            }
        }

        mainHandler.post(stepCheckRunnable)

        mainHandler.postDelayed({
            if (isExecuting.get()) {
                stopExecution(false, "stopped at step ${currentStepIndex + 1}")
            }
        }, 20000)
    }

    private var isPausedForTransition = false

    private fun getActiveRoots(): List<AccessibilityNodeInfo> {
        val roots = mutableListOf<AccessibilityNodeInfo>()
        val windowList = try { windows } catch (_: Exception) { emptyList() }
        for (window in windowList) {
            val r = window.root ?: continue
            // Skip pure system UI status bar/nav bar if application window exists
            if (r.packageName != "com.android.systemui") {
                roots.add(r)
            }
        }
        val active = rootInActiveWindow
        if (active != null && !roots.contains(active)) {
            roots.add(active)
        }
        return roots
    }

    @Synchronized
    private fun evaluateCurrentStep() {
        if (isPausedForTransition) return
        val recipe = activeRecipe ?: return
        if (!isExecuting.get()) return

        if (currentStepIndex >= recipe.steps.size) {
            stopExecution(true, "Recipe completed successfully")
            return
        }

        val step = recipe.steps[currentStepIndex]
        val now = System.currentTimeMillis()

        if (now - stepStartTime > step.timeoutMs) {
            android.util.Log.d("PandaA11y", "Step '${step.stepName}' timed out")
            stopExecution(false, "Step '${step.stepName}' timed out")
            return
        }

        val roots = getActiveRoots()
        if (roots.isEmpty()) {
            android.util.Log.d("PandaA11y", "evaluateCurrentStep: roots is empty")
            return
        }

        var targetNode: AccessibilityNodeInfo? = null
        for (root in roots) {
            targetNode = findTargetNode(root, step)
            if (targetNode != null) break
        }

        if (targetNode == null) {
            val pkgs = roots.map { it.packageName }.joinToString()
            android.util.Log.d("PandaA11y", "evaluateCurrentStep: targetNode for '${step.stepName}' not found in pkgs=[$pkgs]")
            return
        }

        // Safety verify: Never tap forbidden actions
        val isSafe = safetyFilter.isSafeToTap(
            text = targetNode.text,
            contentDescription = targetNode.contentDescription,
            isMenuTrigger = step.isMenuTrigger
        )

        if (!isSafe) {
            android.util.Log.w("PandaA11y", "Safety block on step '${step.stepName}'")
            stopExecution(false, "Safety block: forbidden node label encountered")
            return
        }

        // Hard safety rule: Confirm tap ("OK") may ONLY run when the dialog title contains "Clear cache"; otherwise abort
        if (step.requiresDialogTitle != null) {
            val titleFound = roots.any { root ->
                hasNodeContainingText(root, step.requiresDialogTitle)
            }
            if (!titleFound || !safetyFilter.isConfirmationSafe(step.requiresDialogTitle)) {
                android.util.Log.w("PandaA11y", "Safety abort: Dialog title '${step.requiresDialogTitle}' not found or unsafe")
                stopExecution(false, "Safety abort: Dialog title does not contain '${step.requiresDialogTitle}'")
                return
            }
        }

        val clicked = performClick(targetNode)
        android.util.Log.d("PandaA11y", "performClick on '${step.stepName}' returned $clicked")
            if (clicked) {
                android.util.Log.d("PandaA11y", "Clicked step '${step.stepName}', pausing ${step.waitAfterMs}ms")
                isPausedForTransition = true
                mainHandler.postDelayed({
                    currentStepIndex++
                    stepStartTime = System.currentTimeMillis()
                    isPausedForTransition = false
                    if (currentStepIndex >= recipe.steps.size) {
                        stopExecution(true, "Recipe completed successfully")
                    }
                }, step.waitAfterMs)
            }
    }

    private fun findTargetNode(root: AccessibilityNodeInfo, step: RecipeStep): AccessibilityNodeInfo? {
        // Strategy 1: Find by view ID first
        for (viewId in step.targetViewIds) {
            val nodes = root.findAccessibilityNodeInfosByViewId(viewId)
            for (node in nodes) {
                if (matchesLabels(node, step.targetLabels)) {
                    return node
                }
            }
        }

        // Strategy 2: Find by text
        for (label in step.targetLabels) {
            val nodes = root.findAccessibilityNodeInfosByText(label)
            for (node in nodes) {
                if (matchesLabels(node, step.targetLabels)) {
                    return node
                }
            }
        }

        // Strategy 3: Recursive traversal for nested structures (e.g. buttons with child textviews)
        return searchRecursive(root, step)
    }

    private fun searchRecursive(node: AccessibilityNodeInfo, step: RecipeStep): AccessibilityNodeInfo? {
        if (matchesLabels(node, step.targetLabels)) {
            return node
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val found = searchRecursive(child, step)
            if (found != null) return found
        }
        return null
    }

    private fun matchesLabels(node: AccessibilityNodeInfo, targetLabels: List<String>): Boolean {
        val text = node.text?.toString()?.trim()
        val desc = node.contentDescription?.toString()?.trim()

        for (label in targetLabels) {
            if (text != null && text.equals(label, ignoreCase = true)) return true
            if (desc != null && desc.equals(label, ignoreCase = true)) return true
            if (text != null && text.contains(label, ignoreCase = true)) return true
            if (desc != null && desc.contains(label, ignoreCase = true)) return true
        }
        return false
    }

    private fun performClick(node: AccessibilityNodeInfo): Boolean {
        var target: AccessibilityNodeInfo? = node
        while (target != null) {
            if (target.isClickable && target.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                return true
            }
            target = target.parent
        }
        if (node.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
            return true
        }

        // Gesture tap fallback if Accessibility action is not consumed by custom OEM view
        val rect = android.graphics.Rect()
        node.getBoundsInScreen(rect)
        if (!rect.isEmpty) {
            val path = android.graphics.Path().apply {
                moveTo(rect.centerX().toFloat(), rect.centerY().toFloat())
            }
            val stroke = android.accessibilityservice.GestureDescription.StrokeDescription(path, 0, 50)
            val gesture = android.accessibilityservice.GestureDescription.Builder().addStroke(stroke).build()
            return dispatchGesture(gesture, null, null)
        }
        return false
    }

    private fun hasNodeContainingText(node: AccessibilityNodeInfo, targetText: String): Boolean {
        val nodeText = node.text?.toString() ?: ""
        val nodeDesc = node.contentDescription?.toString() ?: ""
        if (nodeText.contains(targetText, ignoreCase = true) || nodeDesc.contains(targetText, ignoreCase = true)) {
            return true
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            if (hasNodeContainingText(child, targetText)) {
                return true
            }
        }
        return false
    }

    @Synchronized
    private fun evaluateCurrentMacroStep() {
        if (isPausedForTransition) return
        val macro = activeMacro ?: return
        if (!isExecuting.get()) return

        if (currentStepIndex >= macro.steps.size) {
            stopExecution(true, "Macro '${macro.name}' executed successfully")
            return
        }

        val step = macro.steps[currentStepIndex]
        val roots = getActiveRoots()
        if (roots.isEmpty()) return

        val currentHash = computeScreenHash(roots)

        if (waitingForScreenChange) {
            // Verify screen changed
            if (currentHash != lastScreenHash) {
                waitingForScreenChange = false
                currentStepIndex++
                stepStartTime = System.currentTimeMillis()
                if (currentStepIndex >= macro.steps.size) {
                    stopExecution(true, "Macro '${macro.name}' executed successfully")
                }
            } else if (System.currentTimeMillis() - stepStartTime > 3000) {
                stopExecution(false, "stopped at step ${currentStepIndex + 1}")
            }
            return
        }

        var targetNode: AccessibilityNodeInfo? = null
        for (root in roots) {
            targetNode = findMacroTargetNode(root, step)
            if (targetNode != null) break
        }

        if (targetNode == null) {
            if (System.currentTimeMillis() - stepStartTime > 4000) {
                stopExecution(false, "stopped at step ${currentStepIndex + 1}")
            }
            return
        }

        // Safety verify on replay
        val isSafe = safetyFilter.isSafeToTap(targetNode.text, targetNode.contentDescription)
        if (!isSafe) {
            stopExecution(false, "Safety block: forbidden node label encountered at step ${currentStepIndex + 1}")
            return
        }

        lastScreenHash = currentHash
        val executed = when (step.actionType) {
            "CLICK" -> performClick(targetNode)
            "SCROLL" -> targetNode.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
            "SET_TEXT" -> {
                if (step.inputText != null) {
                    val args = android.os.Bundle().apply {
                        putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, step.inputText)
                    }
                    targetNode.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
                } else {
                    performClick(targetNode)
                }
            }
            else -> performClick(targetNode)
        }

        if (executed) {
            waitingForScreenChange = true
            stepStartTime = System.currentTimeMillis()
        }
    }

    private fun computeScreenHash(roots: List<AccessibilityNodeInfo>): Int {
        var hash = 0
        for (root in roots) {
            hash = 31 * hash + (root.packageName?.hashCode() ?: 0)
            hash = 31 * hash + (root.text?.hashCode() ?: 0)
            hash = 31 * hash + (root.contentDescription?.hashCode() ?: 0)
            hash = 31 * hash + root.childCount
        }
        return hash
    }

    private fun findMacroTargetNode(root: AccessibilityNodeInfo, step: com.jaswanth.panda.teach.MacroStep): AccessibilityNodeInfo? {
        if (!step.viewId.isNullOrBlank()) {
            val nodes = root.findAccessibilityNodeInfosByViewId(step.viewId)
            for (node in nodes) {
                if (nodeMatchesMacroStep(node, step)) return node
            }
        }
        if (!step.text.isNullOrBlank()) {
            val nodes = root.findAccessibilityNodeInfosByText(step.text)
            for (node in nodes) {
                if (nodeMatchesMacroStep(node, step)) return node
            }
        }
        if (!step.contentDescription.isNullOrBlank()) {
            val nodes = root.findAccessibilityNodeInfosByText(step.contentDescription)
            for (node in nodes) {
                if (nodeMatchesMacroStep(node, step)) return node
            }
        }
        return searchRecursiveBounds(root, step)
    }

    private fun nodeMatchesMacroStep(node: AccessibilityNodeInfo, step: com.jaswanth.panda.teach.MacroStep): Boolean {
        if (!step.text.isNullOrBlank() && node.text?.toString()?.equals(step.text, ignoreCase = true) == true) return true
        if (!step.contentDescription.isNullOrBlank() && node.contentDescription?.toString()?.equals(step.contentDescription, ignoreCase = true) == true) return true
        if (!step.viewId.isNullOrBlank() && node.viewIdResourceName?.equals(step.viewId, ignoreCase = true) == true) return true
        return false
    }

    private fun searchRecursiveBounds(node: AccessibilityNodeInfo, step: com.jaswanth.panda.teach.MacroStep): AccessibilityNodeInfo? {
        val rect = android.graphics.Rect()
        node.getBoundsInScreen(rect)
        if (!rect.isEmpty && step.boundsRight > step.boundsLeft && step.boundsBottom > step.boundsTop) {
            val recordedCenterX = (step.boundsLeft + step.boundsRight) / 2
            val recordedCenterY = (step.boundsTop + step.boundsBottom) / 2
            if (rect.contains(recordedCenterX, recordedCenterY) && (node.isClickable || node.isScrollable)) {
                return node
            }
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val found = searchRecursiveBounds(child, step)
            if (found != null) return found
        }
        return null
    }

    @Synchronized
    private fun stopExecution(success: Boolean, message: String) {
        if (!isExecuting.getAndSet(false)) return

        mainHandler.removeCallbacks(stepCheckRunnable)
        activeRecipe = null
        activeMacro = null
        currentStepIndex = 0
        isPausedForTransition = false
        waitingForScreenChange = false

        val cb = callback
        callback = null
        cb?.invoke(success, message)
    }
}
