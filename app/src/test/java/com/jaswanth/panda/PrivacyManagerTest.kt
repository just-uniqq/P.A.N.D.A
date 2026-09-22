package com.jaswanth.panda

import android.content.Context
import android.content.SharedPreferences
import com.jaswanth.panda.privacy.PrivacyManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.ArgumentMatchers.anyBoolean
import org.mockito.ArgumentMatchers.anyInt
import org.mockito.ArgumentMatchers.anyString
import org.mockito.Mockito.`when`
import org.mockito.Mockito.mock

class PrivacyManagerTest {

    private val mockContext = mock(Context::class.java)
    private val mockPrefs = mock(SharedPreferences::class.java)
    private val mockEditor = mock(SharedPreferences.Editor::class.java)

    private val storageMap = mutableMapOf<String, Any?>()

    @Before
    fun setUp() {
        storageMap.clear()
        `when`(mockContext.getSharedPreferences(anyString(), anyInt())).thenReturn(mockPrefs)

        `when`(mockPrefs.getBoolean(anyString(), anyBoolean())).thenAnswer { invocation ->
            val key = invocation.arguments[0] as String
            val def = invocation.arguments[1] as Boolean
            (storageMap[key] as? Boolean) ?: def
        }

        `when`(mockPrefs.getString(anyString(), org.mockito.ArgumentMatchers.nullable(String::class.java))).thenAnswer { invocation ->
            val key = invocation.arguments[0] as String
            val def = invocation.arguments[1] as? String
            (storageMap[key] as? String) ?: def
        }

        `when`(mockPrefs.edit()).thenReturn(mockEditor)
        `when`(mockEditor.putBoolean(anyString(), anyBoolean())).thenAnswer { invocation ->
            storageMap[invocation.arguments[0] as String] = invocation.arguments[1]
            mockEditor
        }
        `when`(mockEditor.putString(anyString(), anyString())).thenAnswer { invocation ->
            storageMap[invocation.arguments[0] as String] = invocation.arguments[1]
            mockEditor
        }
        `when`(mockEditor.remove(anyString())).thenAnswer { invocation ->
            storageMap.remove(invocation.arguments[0] as String)
            mockEditor
        }
    }

    @Test
    fun testLogCommandExecution_savesEntry() {
        val manager = PrivacyManager(mockContext)
        manager.logCommandExecution("FLASHLIGHT_ON", "success")

        val logs = manager.getActivityLogs()
        assertEquals(1, logs.size)
        assertEquals("FLASHLIGHT_ON", logs[0].actionName)
        assertEquals("success", logs[0].details)
    }

    @Test
    fun testLogCommandExecution_whenPaused_doesNotLog() {
        val manager = PrivacyManager(mockContext)
        manager.isPaused = true

        manager.logCommandExecution("VOLUME_UP", "success")
        val logs = manager.getActivityLogs()
        assertTrue(logs.isEmpty())
    }

    @Test
    fun testClearAllLogs_removesEverything() {
        val manager = PrivacyManager(mockContext)
        manager.logCommandExecution("OPEN_APP", "youtube")
        assertEquals(1, manager.getActivityLogs().size)

        manager.clearAllLogs()
        assertTrue(manager.getActivityLogs().isEmpty())
    }

    @Test
    fun testDeclaredPermissions_neverContainsNetwork() {
        val manager = PrivacyManager(mockContext)
        val perms = manager.getDeclaredPermissions()
        for (p in perms) {
            assertTrue("Must not contain INTERNET", !p.permission.contains("INTERNET", ignoreCase = true))
            assertTrue("Must not contain ACCESS_NETWORK_STATE", !p.permission.contains("NETWORK", ignoreCase = true))
        }
    }

    @Test
    fun testStoredDataDescription_confirmsNoAudioOnDisk() {
        val manager = PrivacyManager(mockContext)
        val dataDesc = manager.getStoredDataDescription()
        val combined = dataDesc.joinToString { "${it.first}: ${it.second}" }
        assertTrue(combined.contains("Zero audio data"))
    }
}
