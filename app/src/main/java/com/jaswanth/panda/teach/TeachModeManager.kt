package com.jaswanth.panda.teach

import android.content.Context
import android.graphics.Rect
import android.view.accessibility.AccessibilityEvent
import com.jaswanth.panda.accessibility.SafetyFilter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

class TeachModeManager(private val context: Context) {

    private val blockedPackages = mutableSetOf<String>()
    private val safetyFilter = SafetyFilter()
    val macroStorage = MacroStorage(context)

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _currentRecordedSteps = MutableStateFlow<List<MacroStep>>(emptyList())
    val currentRecordedSteps: StateFlow<List<MacroStep>> = _currentRecordedSteps.asStateFlow()

    init {
        loadBlocklist()
    }

    private fun loadBlocklist() {
        try {
            val jsonStr = context.assets.open("teach_blocklist.json").bufferedReader().use { it.readText() }
            val root = JSONObject(jsonStr)
            val arr = root.optJSONArray("blocked_packages")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    blockedPackages.add(arr.getString(i).trim())
                }
            }
        } catch (_: Exception) {
        }
    }

    fun isPackageBlocked(pkg: String): Boolean = blockedPackages.contains(pkg)

    fun startRecording() {
        _currentRecordedSteps.value = emptyList()
        _isRecording.value = true
    }

    fun stopRecording(): List<MacroStep> {
        _isRecording.value = false
        return _currentRecordedSteps.value
    }

    fun cancelRecording() {
        _isRecording.value = false
        _currentRecordedSteps.value = emptyList()
    }

    fun deleteStep(index: Int) {
        val list = _currentRecordedSteps.value.toMutableList()
        if (index in 0 until list.size) {
            list.removeAt(index)
            _currentRecordedSteps.value = list
        }
    }

    fun moveStepUp(index: Int) {
        if (index > 0) {
            val list = _currentRecordedSteps.value.toMutableList()
            val temp = list[index]
            list[index] = list[index - 1]
            list[index - 1] = temp
            _currentRecordedSteps.value = list
        }
    }

    fun moveStepDown(index: Int) {
        val list = _currentRecordedSteps.value.toMutableList()
        if (index in 0 until list.size - 1) {
            val temp = list[index]
            list[index] = list[index + 1]
            list[index + 1] = temp
            _currentRecordedSteps.value = list
        }
    }

    fun saveMacro(name: String, triggerPhrase: String): UserMacro? {
        val steps = _currentRecordedSteps.value
        if (steps.isEmpty() || triggerPhrase.isBlank()) return null
        val macro = UserMacro(
            id = System.currentTimeMillis().toString(),
            name = name.ifBlank { triggerPhrase },
            triggerPhrase = triggerPhrase.lowercase().trim(),
            steps = steps
        )
        macroStorage.addMacro(macro)
        _currentRecordedSteps.value = emptyList()
        _isRecording.value = false
        return macro
    }

    /**
     * Captures user interactions during Teach Mode.
     * Enforces privacy:
     * - Discards events from blocked banking / payment / password manager apps
     * - Never captures text typed into password fields
     * - Discards steps with forbidden destructive words
     */
    fun processAccessibilityEvent(event: AccessibilityEvent) {
        if (!_isRecording.value) return

        val pkg = event.packageName?.toString() ?: return
        // 1. Blocklist check: do NOT record screens from blocked apps
        if (blockedPackages.contains(pkg)) {
            return
        }

        val source = event.source ?: return
        try {
            val actionType = when (event.eventType) {
                AccessibilityEvent.TYPE_VIEW_CLICKED -> "CLICK"
                AccessibilityEvent.TYPE_VIEW_SCROLLED -> "SCROLL"
                AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED -> "SET_TEXT"
                else -> return
            }

            val isPassword = source.isPassword || event.isPassword
            val text = if (isPassword) null else event.text.joinToString(" ").ifBlank { null }
            val nodeText = if (isPassword) null else source.text?.toString()
            val contentDesc = source.contentDescription?.toString()

            // 2. Safety filter check: reject forbidden destructive terms
            if (!safetyFilter.isSafeToTap(nodeText ?: text, contentDesc)) {
                return
            }

            val rect = Rect()
            source.getBoundsInScreen(rect)

            val step = MacroStep(
                actionType = actionType,
                packageName = pkg,
                className = source.className?.toString() ?: "",
                viewId = source.viewIdResourceName,
                text = nodeText ?: text,
                contentDescription = contentDesc,
                boundsLeft = rect.left,
                boundsTop = rect.top,
                boundsRight = rect.right,
                boundsBottom = rect.bottom,
                inputText = if (actionType == "SET_TEXT" && !isPassword) text else null
            )

            val current = _currentRecordedSteps.value.toMutableList()
            current.add(step)
            _currentRecordedSteps.value = current
        } finally {
            source.recycle()
        }
    }
}
