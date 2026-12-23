package com.handleprobe.clicker

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigInteger

class CandidateGeneratorTest {

    @Test
    fun patternSpaceUsesBigIntegerWithoutOverflow() {
        val total = CandidateGenerator.computeExactCombinations(
            mode = GenerationMode.WILDCARD_PATTERN,
            fixedLength = 10,
            patternMask = "uzb*******",
            charsetSize = 36,
            platform = TargetPlatform.INSTAGRAM
        )
        assertEquals(BigInteger.valueOf(36L).pow(7), total)
    }

    @Test
    fun telegramEnforcesLength5StartLetterAndNoDoubleUnderscore() {
        assertFalse(CandidateGenerator.isValidHandle("abcd", platform = TargetPlatform.TELEGRAM))
        assertFalse(CandidateGenerator.isValidHandle("1abcd", platform = TargetPlatform.TELEGRAM))
        assertFalse(CandidateGenerator.isValidHandle("ab__c", platform = TargetPlatform.TELEGRAM))
        assertFalse(CandidateGenerator.isValidHandle("abcd_", platform = TargetPlatform.TELEGRAM))
        assertFalse(CandidateGenerator.isValidHandle("ab.cd", platform = TargetPlatform.TELEGRAM))
        assertTrue(CandidateGenerator.isValidHandle("uzb77", platform = TargetPlatform.TELEGRAM))
    }

    @Test
    fun instagramRejectsAllDigitsAndInvalidDots() {
        assertFalse(CandidateGenerator.isValidHandle("1234", platform = TargetPlatform.INSTAGRAM))
        assertFalse(CandidateGenerator.isValidHandle(".abc", platform = TargetPlatform.INSTAGRAM))
        assertFalse(CandidateGenerator.isValidHandle("abc.", platform = TargetPlatform.INSTAGRAM))
        assertFalse(CandidateGenerator.isValidHandle("a..b", platform = TargetPlatform.INSTAGRAM))
        assertTrue(CandidateGenerator.isValidHandle("a.bc", platform = TargetPlatform.INSTAGRAM))
    }

    @Test
    fun prefixSuffixAndCustomListGenerateValidFilteredCandidates() {
        val list = CandidateGenerator.createSequence(
            mode = GenerationMode.FIXED_LENGTH,
            fixedLength = 5,
            patternMask = "",
            charSetConfig = CharSetConfig(includeLowercase = true, includeDigits = false),
            orderMode = OrderMode.SEQUENTIAL,
            shuffleSeed = 1L,
            startIndex = 0L,
            platform = TargetPlatform.INSTAGRAM,
            minLength = 5,
            maxLength = 5,
            prefix = "uzb",
            suffix = "x"
        ).take(5).toList()

        assertTrue(list.isNotEmpty())
        assertTrue(list.all { it.value.startsWith("uzb") && it.value.endsWith("x") && it.value.length == 5 })
    }
}
