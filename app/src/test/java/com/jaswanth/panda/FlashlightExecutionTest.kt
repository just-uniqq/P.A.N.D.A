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

class FlashlightExecutionTest {

    private class RecordingTorchController(
        var outcome: TorchOutcome = TorchOutcome.SUCCESS
    ) : TorchController {
        val calls = mutableListOf<Boolean>()
        override fun setTorch(enabled: Boolean): TorchOutcome {
            calls.add(enabled)
            return outcome
        }
    }

    private lateinit var parser: CommandParser
    private lateinit var mockContext: Context
    private lateinit var mockFeedback: FeedbackManager

    private val sampleJson = """
        {
          "version": 1,
          "default_language": "en",
          "commands": [
            {
              "id": "flashlight_on",
              "action": "FLASHLIGHT_ON",
              "phrases": {
                "en": [
                  "turn on flashlight",
                  "flashlight on",
                  "light on",
                  "turn the light on",
                  "switch on the torch"
                ]
              }
            }
          ]
        }
    """.trimIndent()

    @Before
    fun setUp() {
        parser = CommandParser(sampleJson)
        mockContext = mock(Context::class.java)
        val mockPm = mock(PackageManager::class.java)
        `when`(mockContext.packageManager).thenReturn(mockPm)
        mockFeedback = mock(FeedbackManager::class.java)
    }

    @Test
    fun `all five flashlight-on phrases resolve to FLASHLIGHT_ON`() {
        val phrases = listOf(
            "turn on flashlight",
            "flashlight on",
            "light on",
            "turn the light on",
            "switch on the torch"
        )
        for (phrase in phrases) {
            val parsed = parser.parse(phrase, "en")
            assertEquals("Failed for '$phrase'", ParsedCommand.FlashlightOn, parsed)

            val req = parser.resolveAction(phrase, "en")
            assertEquals("FLASHLIGHT_ON", req.operationId)
            assertEquals(ResolutionStatus.RESOLVED, req.status)
            assertTrue(req.isExecutable)
        }
    }

    @Test
    fun `questions negations quotes and unknown text never execute torch`() {
        val torch = RecordingTorchController()
        val executor = CommandExecutor(mockContext, mockFeedback, torch)

        val nonActionableInputs = listOf(
            "is the flashlight on?",
            "don't turn on the flashlight",
            "do not switch on the torch",
            "he said \"turn on flashlight\"",
            "xyzzy unknown gibberish"
        )
        for (input in nonActionableInputs) {
            val cmd = parser.parse(input, "en")
            val res = executor.execute(cmd)
            assertFalse("Should not succeed for '$input'", res.isSuccess)
        }
        assertTrue("No torch calls allowed", torch.calls.isEmpty())
    }

    @Test
    fun `repeated FLASHLIGHT_ON never toggles flashlight off and executes once per utterance`() {
        val torch = RecordingTorchController(TorchOutcome.SUCCESS)
        val executor = CommandExecutor(mockContext, mockFeedback, torch)

        val res1 = executor.execute(parser.parse("turn on flashlight", "en"))
        val res2 = executor.execute(parser.parse("turn the light on", "en"))

        assertTrue(res1 is ExecutionResult.FlashlightOn)
        assertTrue(res2 is ExecutionResult.FlashlightOn)
        assertEquals(listOf(true, true), torch.calls)
    }

    @Test
    fun `unsupported platform missing permission and adapter failure are reported honestly`() {
        val torch = RecordingTorchController()
        val executor = CommandExecutor(mockContext, mockFeedback, torch)

        torch.outcome = TorchOutcome.UNSUPPORTED_HARDWARE
        val unsupported = executor.execute(ParsedCommand.FlashlightOn)
        assertFalse(unsupported.isSuccess)
        assertTrue(unsupported is ExecutionResult.UnsupportedPlatform)

        torch.outcome = TorchOutcome.MISSING_PERMISSION
        val missingPerm = executor.execute(ParsedCommand.FlashlightOn)
        assertFalse(missingPerm.isSuccess)
        assertTrue(missingPerm is ExecutionResult.MissingPermission)

        torch.outcome = TorchOutcome.FAILED
        val failed = executor.execute(ParsedCommand.FlashlightOn)
        assertFalse(failed.isSuccess)
        assertTrue(failed is ExecutionResult.ActionFailed)
    }
}
