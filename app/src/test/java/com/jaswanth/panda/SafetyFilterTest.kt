package com.jaswanth.panda

import com.jaswanth.panda.accessibility.SafetyFilter
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SafetyFilterTest {

    private lateinit var safetyFilter: SafetyFilter

    @Before
    fun setUp() {
        safetyFilter = SafetyFilter()
    }

    @Test
    fun testForbiddenWordsAreBlocked() {
        // Hard rule: Never tap anything containing "Clear data", "Clear all data", "Uninstall", "Force stop", "Delete"
        assertFalse(safetyFilter.isSafeToTap("Clear data", null))
        assertFalse(safetyFilter.isSafeToTap(null, "Clear data"))
        assertFalse(safetyFilter.isSafeToTap("Clear all data", null))
        assertFalse(safetyFilter.isSafeToTap("Force stop", null))
        assertFalse(safetyFilter.isSafeToTap("Uninstall updates", null))
        assertFalse(safetyFilter.isSafeToTap("Uninstall", null))
        assertFalse(safetyFilter.isSafeToTap("Delete app data", null))
        assertFalse(safetyFilter.isSafeToTap("Delete", null))
    }

    @Test
    fun testCaseInsensitiveAndPartialMatch() {
        assertFalse(safetyFilter.isSafeToTap("FORCE STOP NOW", null))
        assertFalse(safetyFilter.isSafeToTap("Are you sure you want to delete this?", null))
        assertFalse(safetyFilter.isSafeToTap("CLEAR ALL DATA", null))
        assertFalse(safetyFilter.isSafeToTap(null, "uninstall this app"))
    }

    @Test
    fun testSafeActionsAreAllowed() {
        assertTrue(safetyFilter.isSafeToTap("Clear cache", null))
        assertTrue(safetyFilter.isSafeToTap(null, "Clear cache"))
        assertTrue(safetyFilter.isSafeToTap("Storage", null))
        assertTrue(safetyFilter.isSafeToTap("OK", null))
        assertTrue(safetyFilter.isSafeToTap("Confirm", null))
        assertTrue(safetyFilter.isSafeToTap("Cancel", null))
        assertTrue(safetyFilter.isSafeToTap("", null))
    }

    @Test
    fun testMenuTriggerException() {
        // When isMenuTrigger is true, OEM intermediate menu "Clear data" is permitted
        assertTrue(safetyFilter.isSafeToTap("Clear data", null, isMenuTrigger = true))
        assertTrue(safetyFilter.isSafeToTap(null, "Clear data", isMenuTrigger = true))

        // BUT truly destructive options are STILL BLOCKED even if marked as menu trigger
        assertFalse(safetyFilter.isSafeToTap("Clear all data", null, isMenuTrigger = true))
        assertFalse(safetyFilter.isSafeToTap("Delete", null, isMenuTrigger = true))
        assertFalse(safetyFilter.isSafeToTap("Uninstall", null, isMenuTrigger = true))
        assertFalse(safetyFilter.isSafeToTap("Force stop", null, isMenuTrigger = true))
    }

    @Test
    fun testConfirmationDialogTitleSafety() {
        // Must contain "Clear cache"
        assertTrue(safetyFilter.isConfirmationSafe("Clear cache?"))
        assertTrue(safetyFilter.isConfirmationSafe("Clear Cache"))
        assertTrue(safetyFilter.isConfirmationSafe("Do you want to clear cache?"))

        // Unsafe or dangerous dialogs MUST ABORT
        assertFalse(safetyFilter.isConfirmationSafe("Clear all data?"))
        assertFalse(safetyFilter.isConfirmationSafe("Delete app data?"))
        assertFalse(safetyFilter.isConfirmationSafe("Uninstall application?"))
        assertFalse(safetyFilter.isConfirmationSafe("Force stop?"))
        assertFalse(safetyFilter.isConfirmationSafe(null))
        assertFalse(safetyFilter.isConfirmationSafe(""))
    }

    @Test
    fun testStage5ForbiddenWordsAreBlocked() {
        // Stage 5 additions: Factory reset, Erase, Format, Sign out, Pay, Send money, Buy
        assertFalse(safetyFilter.isSafeToTap("Factory reset", null))
        assertFalse(safetyFilter.isSafeToTap("Erase all content", null))
        assertFalse(safetyFilter.isSafeToTap("Format SD card", null))
        assertFalse(safetyFilter.isSafeToTap("Sign out", null))
        assertFalse(safetyFilter.isSafeToTap("Pay now", null))
        assertFalse(safetyFilter.isSafeToTap("Send money to friend", null))
        assertFalse(safetyFilter.isSafeToTap("Buy now", null))
        assertFalse(safetyFilter.isSafeToTap(null, "Erase"))
        assertFalse(safetyFilter.isSafeToTap(null, "Format"))
        assertFalse(safetyFilter.isSafeToTap(null, "Sign out"))
        assertFalse(safetyFilter.isSafeToTap(null, "Pay"))
    }

    @Test
    fun testRiskyActionsRequireConfirmation() {
        // Risky targets: Reset, Restart, Shut down, Turn off phone, Call
        assertTrue(safetyFilter.isRiskyAction("Reset network settings", null))
        assertTrue(safetyFilter.isRiskyAction("Restart device", null))
        assertTrue(safetyFilter.isRiskyAction("Shut down", null))
        assertTrue(safetyFilter.isRiskyAction("Turn off phone", null))
        assertTrue(safetyFilter.isRiskyAction("Call emergency", null))
        assertTrue(safetyFilter.isRiskyAction(null, "Restart"))

        // Safe targets should not be flagged as risky
        assertFalse(safetyFilter.isRiskyAction("Clear cache", null))
        assertFalse(safetyFilter.isRiskyAction("Bluetooth", null))
        assertFalse(safetyFilter.isRiskyAction("Display", null))
        assertFalse(safetyFilter.isRiskyAction("Open settings", null))
    }
}
