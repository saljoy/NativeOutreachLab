package com.midey.outreachlab

import com.midey.outreachlab.utils.LeadDeduplicator
import org.junit.Assert.assertEquals
import org.junit.Test

class LeadDeduplicatorTest {

    @Test
    fun testDeduplicateByEmail() {
        val rows = listOf(
            mapOf("email" to "john@example.com", "name" to "John 1"),
            mapOf("email" to "john@example.com", "name" to "John 2"),
            mapOf("email" to "jane@example.com", "name" to "Jane")
        )

        val result = LeadDeduplicator.deduplicate(rows, LeadDeduplicator.DedupeStrategy.EXACT_EMAIL, "email")
        assertEquals(2, result.size)
        assertEquals("John 1", result[0]["name"])
        assertEquals("Jane", result[1]["name"])
    }

    @Test
    fun testDeduplicateByDomain() {
        val rows = listOf(
            mapOf("email" to "john@example.com", "name" to "John"),
            mapOf("email" to "support@example.com", "name" to "Support"),
            mapOf("email" to "sales@other.com", "name" to "Sales")
        )

        val result = LeadDeduplicator.deduplicate(rows, LeadDeduplicator.DedupeStrategy.DOMAIN, "email")
        assertEquals(2, result.size)
        assertEquals("John", result[0]["name"])
        assertEquals("Sales", result[1]["name"])
    }
}
