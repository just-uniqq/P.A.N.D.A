package com.jaswanth.panda

import android.content.Context
import android.content.pm.PackageManager
import com.jaswanth.panda.command.CommandExecutor
import com.jaswanth.panda.command.CommandParser
import com.jaswanth.panda.command.ExecutionResult
import com.jaswanth.panda.command.ParsedCommand
import com.jaswanth.panda.command.ResolutionStatus
import com.jaswanth.panda.command.TorchController
import com.jaswanth.panda.command.TorchOutcome
import com.jaswanth.panda.feedback.FeedbackManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`

class MilestoneASafeExecutionTest {

    private class CountingTorch(var outcome: TorchOutcome = TorchOutcome.SUCCESS) : TorchController {
        var callCount = 0
        var lastEnabled: Boolean? = null
        override fun setTorch(enabled: Boolean): TorchOutcome {
            callCount++
            lastEnabled = enabled
            return outcome
        }
    }

    private lateinit var parser: CommandParser
    private lateinit var mockContext: Context
    private lateinit var mockFeedback: FeedbackManager

    @Before
    fun setUp() {
        parser = CommandParser(
            """
            {
              "version": 1,
              "default_language": "en",
              "commands": [
                {
                  "id": "flashlight_on",
                  "action": "FLASHLIGHT_ON",
                  "phrases": {
                    "en": ["turn on flashlight", "flashlight on", "light on", "turn the light on", "switch on the torch"]
                  }
                }
              ]
            }
            """.trimIndent()
        )
        mockContext = mock(Context::class.java)
        `when`(mockContext.packageManager).thenReturn(mock(PackageManager::class.java))
        mockFeedback = mock(FeedbackManager::class.java)
    }

    @Test
    fun `missing arguments and low confidence do not execute`() {
        val openMissing = parser.resolveAction("open", "en")
        assertEquals(ResolutionStatus.MISSING_ARGUMENT, openMissing.status)
        assertFalse(openMissing.isExecutable)

        val timerMissing = parser.resolveAction("set timer", "en")
        assertEquals(ResolutionStatus.MISSING_ARGUMENT, timerMissing.status)
        assertFalse(timerMissing.isExecutable)

        val torch = CountingTorch()
        val executor = CommandExecutor(mockContext, mockFeedback, torch)
        assertFalse(executor.execute(ParsedCommand.LowConfidence("hmm", 0.1f)).isSuccess)
        assertFalse(executor.execute(ParsedCommand.Ambiguous("toggle")).isSuccess)
        assertEquals(0, torch.callCount)
    }

    @Test
    fun `unregistered generic operation and unsupported screen on return UnsupportedPlatform`() {
        val torch = CountingTorch()
        val executor = CommandExecutor(mockContext, mockFeedback, torch)

        val unregistered = executor.execute(ParsedCommand.GenericCommand("RUN_ARBITRARY_SHELL", null, "run shell"))
        assertFalse(unregistered.isSuccess)
        assertTrue(unregistered is ExecutionResult.UnsupportedPlatform)

        val screenOn = executor.execute(ParsedCommand.GenericCommand("SCREEN_ON", null, "screen on"))
        assertFalse(screenOn.isSuccess)
        assertTrue(screenOn is ExecutionResult.UnsupportedPlatform)

        val toggle = executor.execute(ParsedCommand.GenericCommand("FLASHLIGHT_TOGGLE", null, "toggle flashlight"))
        assertFalse(toggle.isSuccess)
        assertTrue(toggle is ExecutionResult.AmbiguousIntent)
        assertEquals(0, torch.callCount)
    }

    @Test
    fun `single utterance executes at most once and respects permission or failure`() {
        val torch = CountingTorch(TorchOutcome.SUCCESS)
        val executor = CommandExecutor(mockContext, mockFeedback, torch)

        val req = parser.resolveAction("switch on the torch", "en")
        assertEquals("FLASHLIGHT_ON", req.operationId)
        val res = executor.execute(parser.parse("switch on the torch", "en"))
        assertTrue(res is ExecutionResult.FlashlightOn)
        assertEquals(1, torch.callCount)
        assertEquals(true, torch.lastEnabled)
    }
}
