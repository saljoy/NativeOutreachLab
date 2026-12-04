package com.midey.outreachlab.data

import com.midey.outreachlab.utils.LeadDeduplicator
import com.midey.outreachlab.utils.SpreadsheetParser
import java.io.InputStream

data class ParsedCsv(
    val headers: List<String>,
    val rows: List<Map<String, String>>
)

object CsvParser {
    suspend fun parse(inputStream: InputStream): ParsedCsv {
        val parsed = SpreadsheetParser.parseCsvStream(inputStream)
        val expandedRows = mutableListOf<Map<String, String>>()
        val emailKeys = parsed.headers.filter { it.contains("email", ignoreCase = true) }
        for (row in parsed.rows) {
            var expanded = false
            for (eKey in emailKeys) {
                val rawVal = row[eKey] ?: ""
                val addresses = LeadDeduplicator.splitAddresses(rawVal)
                if (addresses.size > 1) {
                    for (addr in addresses) {
                        val copy = HashMap(row)
                        copy[eKey] = addr
                        expandedRows.add(copy)
                    }
                    expanded = true
                    break
                }
            }
            if (!expanded) expandedRows.add(row)
        }
        return ParsedCsv(parsed.headers, expandedRows)
    }
}
