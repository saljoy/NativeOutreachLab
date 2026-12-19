package com.midey.outreachlab

import org.junit.Assert.assertEquals
import com.midey.outreachlab.data.LeadSummary
import com.midey.outreachlab.data.RowState
import org.junit.Test

class QueueControlTest {

    @Test
    fun testJumpToRowCursorFilter() {
        val rows = listOf("Row 0", "Row 1", "Row 2", "Row 3", "Row 4")
        val jumpTarget = 2
        val filtered = rows.mapIndexed { index, item -> index to item }.filter { (index, _) -> index >= jumpTarget }
        assertEquals(3, filtered.size)
        assertEquals(2, filtered.first().first)
    }

    @Test
    fun testQueueFilteringUsesLightLeadSummaries() {
        val rows = listOf(
            LeadSummary(1, "a@example.com", RowState.PENDING, "valid"),
            LeadSummary(2, "b@example.com", RowState.PROCESSED, "valid"),
            LeadSummary(3, "c@example.com", RowState.SKIPPED, "invalid-syntax")
        )

        val pending = rows.filter { it.state == RowState.PENDING }
        val search = rows.filter { it.email.contains("b@", ignoreCase = true) }
        val skipped = rows.filter { it.state == RowState.SKIPPED }

        assertEquals(1, pending.size)
        assertEquals(1, search.size)
        assertEquals(1, skipped.size)
    }
}
