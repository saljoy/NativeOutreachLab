package com.midey.outreachlab

import com.midey.outreachlab.utils.SecretCodes
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PinGateTest {

    @Test
    fun testObfuscatedDefaultPinValidation() {
        val expected = listOf(50, 53, 48, 48, 53).map { it.toChar() }.joinToString("")
        assertTrue(SecretCodes.verifyPin(expected, ""))
        assertFalse(SecretCodes.verifyPin("12345", ""))
        assertFalse(SecretCodes.verifyPin("25250", ""))
        assertFalse(SecretCodes.verifyPin("", ""))
    }

    @Test
    fun testCustomPinHashVerification() {
        val customHash = SecretCodes.hashPin("987654")
        assertTrue(SecretCodes.verifyPin("987654", customHash))
        assertFalse(SecretCodes.verifyPin("123456", customHash))
    }
}
