package com.jaswanth.panda

import com.jaswanth.panda.command.ActionRequest
import com.jaswanth.panda.command.OperationGuard
import com.jaswanth.panda.command.ResolutionStatus
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ActionResolutionTest {

    @Test
    fun `operation guard rejects questions negations and quoted speech`() {
        assertTrue(OperationGuard.isNonActionableUtterance("is the flashlight on?"))
        assertTrue(OperationGuard.isNonActionableUtterance("don't turn on the flashlight"))
        assertTrue(OperationGuard.isNonActionableUtterance("do not turn the light on"))
        assertTrue(OperationGuard.isNonActionableUtterance("he said \"turn on flashlight\""))
        assertTrue(OperationGuard.isNonActionableUtterance(""))

        assertFalse(OperationGuard.isNonActionableUtterance("turn on flashlight"))
        assertFalse(OperationGuard.isNonActionableUtterance("flashlight on"))
        assertFalse(OperationGuard.isNonActionableUtterance("light on"))
        assertFalse(OperationGuard.isNonActionableUtterance("turn the light on"))
        assertFalse(OperationGuard.isNonActionableUtterance("switch on the torch"))
    }

    @Test
    fun `action request is executable only when resolved and allow-listed`() {
        val valid = ActionRequest("FLASHLIGHT_ON", status = ResolutionStatus.RESOLVED)
        val unregistered = ActionRequest("RUN_ARBITRARY_SHELL", status = ResolutionStatus.RESOLVED)
        val nonActionable = ActionRequest("FLASHLIGHT_ON", status = ResolutionStatus.NON_ACTIONABLE)
        val lowConf = ActionRequest("FLASHLIGHT_ON", confidence = 0.2f, status = ResolutionStatus.LOW_CONFIDENCE)

        assertTrue(valid.isExecutable)
        assertFalse(unregistered.isExecutable)
        assertFalse(nonActionable.isExecutable)
        assertFalse(lowConf.isExecutable)
    }
}
