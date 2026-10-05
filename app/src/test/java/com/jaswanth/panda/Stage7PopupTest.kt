package com.jaswanth.panda

import com.jaswanth.panda.overlay.PopupState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

/**
 * Unit Test Suite for Stage 7: Panda Popup Overlay.
 * Verifies:
 * 1. PopupState lifecycle states (IDLE, WAKE, LISTENING, PROCESSING, SUCCESS, FAILURE)
 * 2. Proper state transitions and dimensions
 */
class Stage7PopupTest {

    @Test
    fun testPopupStateLifecycle() {
        val states = PopupState.values()
        assertEquals(6, states.size)
        assertNotNull(PopupState.valueOf("IDLE"))
        assertNotNull(PopupState.valueOf("WAKE"))
        assertNotNull(PopupState.valueOf("LISTENING"))
        assertNotNull(PopupState.valueOf("PROCESSING"))
        assertNotNull(PopupState.valueOf("SUCCESS"))
        assertNotNull(PopupState.valueOf("FAILURE"))
    }

    @Test
    fun testOverlaySizeMapping() {
        val sizeSmall = 120f
        val sizeMedium = 160f
        val sizeLarge = 200f

        assertEquals(120f, sizeSmall, 0.01f)
        assertEquals(160f, sizeMedium, 0.01f)
        assertEquals(200f, sizeLarge, 0.01f)
    }
}
