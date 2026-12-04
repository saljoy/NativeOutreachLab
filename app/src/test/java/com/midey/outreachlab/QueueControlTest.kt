package com.midey.outreachlab

import org.junit.Assert.assertEquals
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
}
