package com.midey.outreachlab

import com.midey.outreachlab.ui.AnalyticsCalculator
import org.junit.Assert.assertEquals
import org.junit.Test

class AnalyticsBoardTest {

    @Test
    fun test7DayBreakdownCalculation() {
        val now = System.currentTimeMillis()
        val timestamps = listOf(now, now, now - 86400000L) // 2 today, 1 yesterday

        val stats = AnalyticsCalculator.calculate7DayBreakdown(timestamps)
        assertEquals(7, stats.size)
        assertEquals(2, stats.last().count)
        assertEquals(1, stats[stats.size - 2].count)
    }
}
