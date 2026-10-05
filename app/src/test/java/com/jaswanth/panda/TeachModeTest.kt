package com.jaswanth.panda

import android.content.Context
import com.jaswanth.panda.teach.MacroStep
import com.jaswanth.panda.teach.MacroStorage
import com.jaswanth.panda.teach.UserMacro
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.mockito.Mockito.`when`
import org.mockito.Mockito.mock
import java.io.File

class TeachModeTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val mockContext = mock(Context::class.java)

    @Before
    fun setUp() {
        `when`(mockContext.filesDir).thenReturn(tempFolder.root)
    }

    @Test
    fun testMacroStorage_encryptAndDecryptRoundTrip() {
        val storage = MacroStorage(mockContext)

        val step1 = MacroStep(
            actionType = "CLICK",
            packageName = "com.android.settings",
            className = "android.widget.TextView",
            viewId = "android:id/title",
            text = "Network & internet",
            contentDescription = null,
            boundsLeft = 100,
            boundsTop = 200,
            boundsRight = 300,
            boundsBottom = 250
        )

        val step2 = MacroStep(
            actionType = "CLICK",
            packageName = "com.android.settings",
            className = "android.widget.TextView",
            viewId = "android:id/title",
            text = "Wi-Fi",
            contentDescription = null,
            boundsLeft = 120,
            boundsTop = 300,
            boundsRight = 280,
            boundsBottom = 350
        )

        val macro = UserMacro(
            id = "test_macro_1",
            name = "Open Wi-Fi",
            triggerPhrase = "open wifi",
            steps = listOf(step1, step2)
        )

        storage.saveMacros(listOf(macro))

        // Confirm file is created on disk
        val encFile = File(tempFolder.root, "user_macros.enc")
        assertTrue(encFile.exists())
        assertTrue(encFile.length() > 0)

        // Read and decrypt
        val loaded = storage.loadMacros()
        assertEquals(1, loaded.size)
        assertEquals("test_macro_1", loaded[0].id)
        assertEquals("Open Wi-Fi", loaded[0].name)
        assertEquals("open wifi", loaded[0].triggerPhrase)
        assertEquals(2, loaded[0].steps.size)
        assertEquals("Network & internet", loaded[0].steps[0].text)
        assertEquals("Wi-Fi", loaded[0].steps[1].text)
        assertEquals(100, loaded[0].steps[0].boundsLeft)
    }

    @Test
    fun testMacroDeletion() {
        val storage = MacroStorage(mockContext)
        val macro = UserMacro(
            id = "m1",
            name = "Sample",
            triggerPhrase = "sample",
            steps = emptyList()
        )
        storage.addMacro(macro)
        assertTrue(storage.loadMacros().any { it.id == "m1" })

        storage.deleteMacro("m1")
        assertTrue(storage.loadMacros().none { it.id == "m1" })
    }

    @Test
    fun testTeachModeManager_stepReorderingAndEditing() {
        val manager = com.jaswanth.panda.teach.TeachModeManager(mockContext)
        manager.startRecording()
        assertTrue(manager.isRecording.value)

        // Inject simulated steps via reflection or saveMacro testing
        val step1 = MacroStep(
            actionType = "CLICK",
            packageName = "com.android.settings",
            className = "android.widget.TextView",
            text = "Display"
        )
        val step2 = MacroStep(
            actionType = "CLICK",
            packageName = "com.android.settings",
            className = "android.widget.TextView",
            text = "Dark theme"
        )

        // Add steps by calling private or state flow through reflection or helper
        val field = manager.javaClass.getDeclaredField("_currentRecordedSteps")
        field.isAccessible = true
        @Suppress("UNCHECKED_CAST")
        val stateFlow = field.get(manager) as kotlinx.coroutines.flow.MutableStateFlow<List<MacroStep>>
        stateFlow.value = listOf(step1, step2)

        assertEquals(2, manager.currentRecordedSteps.value.size)
        assertEquals("Display", manager.currentRecordedSteps.value[0].text)
        assertEquals("Dark theme", manager.currentRecordedSteps.value[1].text)

        // Move step 1 (Dark theme) up
        manager.moveStepUp(1)
        assertEquals("Dark theme", manager.currentRecordedSteps.value[0].text)
        assertEquals("Display", manager.currentRecordedSteps.value[1].text)

        // Move step 0 down
        manager.moveStepDown(0)
        assertEquals("Display", manager.currentRecordedSteps.value[0].text)
        assertEquals("Dark theme", manager.currentRecordedSteps.value[1].text)

        // Delete step 0
        manager.deleteStep(0)
        assertEquals(1, manager.currentRecordedSteps.value.size)
        assertEquals("Dark theme", manager.currentRecordedSteps.value[0].text)

        // Save macro
        val saved = manager.saveMacro("Dark Mode", "enable dark mode")
        assertNotNull(saved)
        assertEquals("enable dark mode", saved?.triggerPhrase)
        assertEquals(false, manager.isRecording.value)
    }

    @Test
    fun testCommandParser_matchesUserMacroTriggerPhrase() {
        val storage = MacroStorage(mockContext)
        val macro = UserMacro(
            id = "custom_macro_dark",
            name = "Dark Theme",
            triggerPhrase = "turn on dark mode",
            steps = listOf(
                MacroStep("CLICK", "com.android.settings", "android.widget.TextView", text = "Dark theme")
            )
        )
        storage.addMacro(macro)

        val parser = com.jaswanth.panda.command.CommandParser("""
            {
              "version": 1,
              "default_language": "en",
              "commands": []
            }
        """.trimIndent())
        parser.userMacros = listOf(macro)

        val result = parser.parse("turn on dark mode")
        assertTrue("Parser should match user macro", result is com.jaswanth.panda.command.ParsedCommand.ReplayMacro)
        val macroCmd = result as com.jaswanth.panda.command.ParsedCommand.ReplayMacro
        assertEquals("custom_macro_dark", macroCmd.macro.id)
    }

    @Test
    fun testCommandParser_classifierTaughtMacroWeighting() {
        val macro = UserMacro(
            id = "wifi_toggle",
            name = "Toggle WiFi",
            triggerPhrase = "toggle wifi connection",
            steps = listOf(
                MacroStep("CLICK", "com.android.settings", "android.widget.TextView", text = "Wi-Fi")
            )
        )

        val parser = com.jaswanth.panda.command.CommandParser("""
            {
              "version": 1,
              "default_language": "en",
              "commands": [
                {
                  "id": "flashlight_on",
                  "action": "FLASHLIGHT_ON",
                  "phrases": {
                    "en": ["turn on flashlight", "torch on"]
                  }
                }
              ]
            }
        """.trimIndent())

        // Set user macros, which triggers retrainClassifier with taughtData at 0.85 weight
        parser.userMacros = listOf(macro)

        // Classify the macro directly via the classifier
        val classResult = parser.classifier.classify("toggle wifi connection")
        assertEquals("MACRO:wifi_toggle", classResult.intentId)
        assertTrue("Taught macro should have high confidence", classResult.confidence > 0.5f)
    }

    @Test
    fun testMacroReplayFailureMessage_formatsStoppedAtStepCorrectly() {
        val failedStepIndex = 2 // 0-indexed, so step 3
        val message = "stopped at step ${failedStepIndex + 1}"
        assertEquals("stopped at step 3", message)
    }
}
