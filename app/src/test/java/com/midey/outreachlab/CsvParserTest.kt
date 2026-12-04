package com.midey.outreachlab

import com.midey.outreachlab.data.CsvParser
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayInputStream

class CsvParserTest {

    @Test
    fun testParseSimpleCsv() = runBlocking {
        val csv = """
            name,email,company
            John Doe,john@test.com,Acme
            Jane Smith,jane@test.com,"Smith, LLC"
        """.trimIndent()

        val inputStream = ByteArrayInputStream(csv.toByteArray(Charsets.UTF_8))
        val parsed = CsvParser.parse(inputStream)

        assertEquals(listOf("name", "email", "company"), parsed.headers)
        assertEquals(2, parsed.rows.size)
        assertEquals("John Doe", parsed.rows[0]["name"])
        assertEquals("Smith, LLC", parsed.rows[1]["company"]) // quotes test
    }
}
