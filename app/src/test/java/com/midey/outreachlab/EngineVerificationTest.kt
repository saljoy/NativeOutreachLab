package com.midey.outreachlab

import com.midey.outreachlab.data.FilterRule
import com.midey.outreachlab.data.MatchType
import com.midey.outreachlab.utils.OwnerMailParser
import com.midey.outreachlab.utils.SecretCodes
import com.midey.outreachlab.utils.TemplateEngine
import org.junit.Assert.*
import org.junit.Test

class EngineVerificationTest {

    @Test
    fun testDeriveEmailNameAndTokens() {
        assertEquals("John Doe Smith", TemplateEngine.deriveEmailName("john.doe-smith.ar@store.com", dropTwoLetterParts = true))
        assertEquals("John Doe Smith Ar", TemplateEngine.deriveEmailName("john.doe-smith.ar@store.com", dropTwoLetterParts = false))
    }

    @Test
    fun testBuildMailtoFormatting() {
        val uri = TemplateEngine.buildMailto(
            to = "owner@brand.com",
            subject = "Quick question",
            body = "Line 1\nLine 2",
            bcc = "a@b.com,c@d.com"
        )
        assertTrue(uri.startsWith("mailto:owner@brand.com?bcc=a@b.com,c@d.com&"))
        assertTrue(uri.contains("subject=Quick%20question"))
        assertTrue(uri.contains("Line%201%0D%0ALine%202"))
    }

    @Test
    fun testSecretCodes() {
        assertEquals(SecretCodes.AnalyticsGateAction.UNLOCK_BCC, SecretCodes.evaluateCode("252525"))
        assertEquals(SecretCodes.AnalyticsGateAction.NONE, SecretCodes.evaluateCode("wrong"))
    }

    @Test
    fun testOwnerMailLabeledTextParser() {
        val raw = """
            LEAD
            Email: founder@shop.com
            Subject: Quick note
            Body: Hello there
            PARAGRAPH
            Second paragraph
        """.trimIndent()
        val res = OwnerMailParser.parse(raw)
        assertNull(res.error)
        assertEquals(1, res.entries.size)
        assertEquals("founder@shop.com", res.entries[0].email)
        assertEquals("Hello there\n\nSecond paragraph", res.entries[0].body)
    }

    @Test
    fun testSpamScannerAndFilterNumeric() {
        val report = TemplateEngine.scanSpamAndLinks("URGENT!! 100% Free!", "<a href=\"bad link\">click</a>", isHtml = true)
        assertTrue(report.hasIssues)
        assertTrue(report.linkIssues.isNotEmpty())

        val rule = FilterRule(header = "revenue", matchType = MatchType.GREATER_THAN, value = "1000")
        assertTrue(rule.matches(mapOf("revenue" to "$2,500")))
        assertFalse(rule.matches(mapOf("revenue" to "$500")))
    }

    @Test
    fun testCsvStreamWithBomAndMalformedQuotes() = kotlinx.coroutines.runBlocking {
        val csv = "\uFEFFemail,company\na@store.com,\"Acme\nb@store.com,Beta"
        val parsed = com.midey.outreachlab.utils.SpreadsheetParser.parseCsvStream(csv.byteInputStream())
        assertEquals(listOf("email", "company"), parsed.headers)
        assertTrue(parsed.rows.isNotEmpty())
    }
}
