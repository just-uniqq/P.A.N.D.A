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
}
