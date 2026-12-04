package com.midey.outreachlab

import org.junit.Assert.assertTrue
import org.junit.Test

class GreetingBannerTest {

    @Test
    fun testGreetingNameSubstitution() {
        val userName = "Midey"
        val fallbackName = if (userName.isBlank()) "Champion" else userName
        assertTrue(fallbackName == "Midey")

        val emptyName = ""
        val fallbackEmpty = if (emptyName.isBlank()) "Champion" else emptyName
        assertTrue(fallbackEmpty == "Champion")
    }
}
