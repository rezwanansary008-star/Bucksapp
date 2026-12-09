package com.rezwan.chat

import com.rezwan.chat.util.ValidationUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

class ValidationUtilsTest {

    @Test
    fun deterministicChatId_isOrderIndependent() {
        val id1 = ValidationUtils.deterministicChatId("uid_alpha", "uid_beta")
        val id2 = ValidationUtils.deterministicChatId("uid_beta", "uid_alpha")
        assertEquals("uid_alpha_uid_beta", id1)
        assertEquals(id1, id2)
    }

    @Test
    fun sha256Email_normalizesCaseAndWhitespace() {
        val hashA = ValidationUtils.sha256Email("  Rezwan.User@Example.COM ")
        val hashB = ValidationUtils.sha256Email("rezwan.user@example.com")
        assertEquals(64, hashA.length)
        assertEquals(hashA, hashB)
        assertTrue(Regex("^[a-f0-9]{64}$").matches(hashA))
    }

    @Test
    fun deriveHandle_alwaysProducesValidLowercaseHandle() {
        val handle = ValidationUtils.deriveHandle("User+Test@Gmail.com", "User Test", "AbCdEf1234")
        assertTrue(handle.length in 2..32)
        assertTrue(Regex("^[a-z0-9_.]+$").matches(handle))
    }

    @Test
    fun statusExpiry_checks24HourWindow() {
        val now = 1_700_000_000_000L
        val activeExpiry = now + TimeUnit.HOURS.toMillis(24)
        val pastExpiry = now - 1_000L
        assertTrue(ValidationUtils.isStatusActive(activeExpiry, now))
        assertFalse(ValidationUtils.isStatusActive(pastExpiry, now))
    }

    @Test
    fun sanitizeSingleLine_trimsAndCapsLength() {
        val result = ValidationUtils.sanitizeSingleLine("  Hello\nWorld  ", 8)
        assertEquals("Hello Wo", result)
    }
}
