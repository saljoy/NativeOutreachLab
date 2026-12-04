package com.midey.outreachlab

import com.midey.outreachlab.utils.EmailValidator
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EmailValidatorTest {

    @Test
    fun testValidSyntax() {
        assertTrue(EmailValidator.hasValidSyntax("user@example.com"))
        assertTrue(EmailValidator.hasValidSyntax("john.doe@sub.domain.co.uk"))
        assertFalse(EmailValidator.hasValidSyntax("invalid-email"))
        assertFalse(EmailValidator.hasValidSyntax("@domain.com"))
        assertFalse(EmailValidator.hasValidSyntax("user@.com"))
    }

    @Test
    fun testRoleBased() {
        assertTrue(EmailValidator.isRoleBased("info@company.com"))
        assertTrue(EmailValidator.isRoleBased("support@service.io"))
        assertFalse(EmailValidator.isRoleBased("john.smith@company.com"))
    }

    @Test
    fun testDisposable() {
        assertTrue(EmailValidator.isDisposable("temp@mailinator.com"))
        assertFalse(EmailValidator.isDisposable("user@gmail.com"))
    }
}
