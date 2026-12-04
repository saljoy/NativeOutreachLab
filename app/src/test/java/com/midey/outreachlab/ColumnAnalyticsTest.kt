package com.midey.outreachlab

import com.midey.outreachlab.data.FilterRule
import com.midey.outreachlab.data.MatchType
import com.midey.outreachlab.utils.ColumnAnalytics
import com.midey.outreachlab.utils.CommonsKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ColumnAnalyticsTest {

    @Test
    fun testColumnAnalyticsDomainBreakdown() {
        val rows = listOf(
            mapOf("email" to "john@example.com", "price" to "$100"),
            mapOf("email" to "jane@example.com", "price" to "$200"),
            mapOf("email" to "support@other.com", "price" to "$150")
        )

        val result = ColumnAnalytics.analyze(rows, "email")
        assertEquals("email", result.header)
        assertEquals(3, result.totalRows)
        assertEquals(2, result.topDomains.size)
        assertEquals("example.com", result.topDomains[0].domain)
        assertEquals(2, result.topDomains[0].count)
    }

    @Test
    fun testAnalyzeForCommonsEmailAndCountry() {
        val rows = listOf(
            mapOf("email" to "a@gmail.com", "country" to "US"),
            mapOf("email" to "b@gmail.com", "country" to "US"),
            mapOf("email" to "c@yahoo.com", "country" to "UK"),
            mapOf("email" to "d@gmail.com", "country" to "CA")
        )

        val emailCommons = ColumnAnalytics.analyzeForCommons(rows, "email")
        assertEquals(CommonsKind.EMAIL, emailCommons.kind)
        assertEquals("@gmail.com", emailCommons.chips[0].label)
        assertEquals(MatchType.ENDS_WITH, emailCommons.chips[0].matchType)
        assertEquals(3, emailCommons.chips[0].count)

        val countryCommons = ColumnAnalytics.analyzeForCommons(rows, "country")
        assertEquals(CommonsKind.CATEGORY, countryCommons.kind)
        assertEquals("US", countryCommons.chips[0].label)
        assertEquals(MatchType.EQUALS, countryCommons.chips[0].matchType)
        assertEquals(2, countryCommons.chips[0].count)
    }

    @Test
    fun testFilterRuleEvaluation() {
        val row = mapOf("email" to "john@example.com", "name" to "John Doe")

        val ruleContains = FilterRule(header = "email", matchType = MatchType.CONTAINS, value = "example")
        assertTrue(ruleContains.matches(row))

        val ruleStartsWith = FilterRule(header = "name", matchType = MatchType.STARTS_WITH, value = "John")
        assertTrue(ruleStartsWith.matches(row))

        val ruleMultiEndsWith = FilterRule(header = "email", matchType = MatchType.ENDS_WITH, values = listOf("@gmail.com", "@example.com"))
        assertTrue(ruleMultiEndsWith.matches(row))
        assertTrue(ruleMultiEndsWith.showCommons)
    }
}
