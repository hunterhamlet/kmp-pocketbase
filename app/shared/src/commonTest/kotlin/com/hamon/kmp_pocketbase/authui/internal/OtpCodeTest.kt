package com.hamon.kmp_pocketbase.authui.internal

import com.hamon.kmp_pocketbase.authui.api.OtpLength
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OtpCodeTest {
    @Test
    fun sanitizeKeepsOnlyDigits() {
        assertEquals("1234", sanitizeOtpInput("12a3-4", OtpLength.Eight.digits))
    }

    @Test
    fun sanitizeHandlesPastedCodeWithSpaces() {
        assertEquals("12345678", sanitizeOtpInput(" 1234 5678 ", OtpLength.Eight.digits))
    }

    @Test
    fun sanitizeTruncatesToLength() {
        assertEquals("123456", sanitizeOtpInput("12345678", OtpLength.Six.digits))
    }

    @Test
    fun sanitizeReturnsEmptyForNonDigits() {
        assertEquals("", sanitizeOtpInput("abc", OtpLength.Six.digits))
    }

    @Test
    fun isCompleteOnlyWhenLengthMatches() {
        assertTrue(isOtpComplete("123456", OtpLength.Six.digits))
        assertFalse(isOtpComplete("12345", OtpLength.Six.digits))
        assertFalse(isOtpComplete("123456", OtpLength.Eight.digits))
    }

    @Test
    fun notifyCompleteWhenCodeBecomesComplete() {
        assertTrue(shouldNotifyOtpComplete("1234567", "12345678", OtpLength.Eight.digits))
    }

    @Test
    fun notifyCompleteWhenFullCodeIsPastedAtOnce() {
        assertTrue(shouldNotifyOtpComplete("", "123456", OtpLength.Six.digits))
    }

    @Test
    fun doNotNotifyTwiceForSameCode() {
        assertFalse(shouldNotifyOtpComplete("123456", "123456", OtpLength.Six.digits))
    }

    @Test
    fun doNotNotifyWhenIncomplete() {
        assertFalse(shouldNotifyOtpComplete("12", "123", OtpLength.Six.digits))
    }

    @Test
    fun otpLengthDigits() {
        assertEquals(8, OtpLength.Eight.digits)
        assertEquals(6, OtpLength.Six.digits)
    }
}
