package com.midey.outreachlab

import com.midey.outreachlab.data.DatabaseMigrationSql
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Stage4MigrationTest {
    @Test
    fun migrationAddsLightLeadColumnsAndIndexes() {
        val sql = DatabaseMigrationSql.upgradeFrom1To2()

        assertTrue(sql.any { it.contains("ADD COLUMN email_text") })
        assertTrue(sql.any { it.contains("ADD COLUMN status") })
        assertTrue(sql.any { it.contains("SET email_text = email_lower") })
        assertTrue(sql.any { it.contains("idx_rows_campaign_status") })
        assertTrue(sql.any { it.contains("idx_rows_campaign_email_text") })
        assertEquals(5, sql.size)
    }
}
