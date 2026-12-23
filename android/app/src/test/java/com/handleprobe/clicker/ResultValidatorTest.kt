package com.handleprobe.clicker

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ResultValidatorTest {

    @Test
    fun rejectsStaleInputAndGreenOnlyFalsePositive() {
        val stale = ResultValidator.validate(
            SignalValidationInput(
                platform = TargetPlatform.INSTAGRAM,
                checkedUsername = "uzb99",
                observedInputText = "oldhandle",
                accessibilityTexts = listOf("oldhandle"),
                hasGreenIndicatorPixel = true,
                hasRedIndicatorPixel = false
            )
        )
        assertEquals(UsernameStatus.UNKNOWN, stale.status)
        assertFalse(stale.shouldPersistAvailable)

        val greenOnly = ResultValidator.validate(
            SignalValidationInput(
                platform = TargetPlatform.INSTAGRAM,
                checkedUsername = "uzb99",
                observedInputText = "uzb99",
                accessibilityTexts = listOf("Edit username"),
                hasGreenIndicatorPixel = true,
                hasRedIndicatorPixel = false
            )
        )
        assertEquals(UsernameStatus.UNKNOWN, greenOnly.status)
        assertFalse(greenOnly.shouldPersistAvailable)
    }

    @Test
    fun acceptsMultiSignalConfirmationAndDetectsRateLimit() {
        val tgOk = ResultValidator.validate(
            SignalValidationInput(
                platform = TargetPlatform.TELEGRAM,
                checkedUsername = "uzb77",
                observedInputText = "uzb77",
                accessibilityTexts = listOf("uzb77 is available."),
                hasGreenIndicatorPixel = false,
                hasRedIndicatorPixel = false
            )
        )
        assertEquals(UsernameStatus.AVAILABLE, tgOk.status)
        assertTrue(tgOk.shouldPersistAvailable)

        val rateLimit = ResultValidator.validate(
            SignalValidationInput(
                platform = TargetPlatform.INSTAGRAM,
                checkedUsername = "uzb77",
                observedInputText = "uzb77",
                accessibilityTexts = listOf("Please try again later"),
                hasGreenIndicatorPixel = false,
                hasRedIndicatorPixel = true
            )
        )
        assertEquals(UsernameStatus.RATE_LIMITED, rateLimit.status)
    }
}
