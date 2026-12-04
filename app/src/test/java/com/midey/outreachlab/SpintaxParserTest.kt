package com.midey.outreachlab

import com.midey.outreachlab.utils.SpintaxParser
import org.junit.Assert.assertTrue
import org.junit.Test

class SpintaxParserTest {

    @Test
    fun testSpintaxResolution() {
        val template = "{Hi|Hello|Hey} {name}, check out our store at {domain}!"
        val parsed = SpintaxParser.parse(template)

        assertTrue(parsed.contains("name"))
        assertTrue(parsed.contains("domain"))
        assertTrue(parsed.startsWith("Hi ") || parsed.startsWith("Hello ") || parsed.startsWith("Hey "))
    }
}
