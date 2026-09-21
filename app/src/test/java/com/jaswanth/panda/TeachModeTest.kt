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
}
