package com.zonepulse.app.data.account

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OperatorNamePolicyTest {
    @Test
    fun trimsAndNormalizesNamesCaseInsensitively() {
        val result = OperatorNamePolicy.validate("  Shadow_42 ")

        assertEquals("shadow_42", result.normalized)
        assertNull(result.error)
    }

    @Test
    fun rejectsEmptyAndMalformedNames() {
        assertEquals(OperatorNameError.EMPTY, OperatorNamePolicy.validate("  ").error)
        assertEquals(OperatorNameError.INVALID_FORMAT, OperatorNamePolicy.validate("tw").error)
        assertEquals(OperatorNameError.INVALID_FORMAT, OperatorNamePolicy.validate("name with spaces").error)
        assertEquals(OperatorNameError.INVALID_FORMAT, OperatorNamePolicy.validate("name!").error)
    }

    @Test
    fun rejectsReservedNamesAfterNormalization() {
        val result = OperatorNamePolicy.validate("  ADMIN ")

        assertEquals(OperatorNameError.RESERVED, result.error)
        assertNull(result.normalized)
    }

    @Test
    fun acceptsBoundaryLengths() {
        assertEquals("abc", OperatorNamePolicy.validate("abc").normalized)
        assertEquals("abcdefghijklmnopqrst", OperatorNamePolicy.validate("abcdefghijklmnopqrst").normalized)
    }
}
