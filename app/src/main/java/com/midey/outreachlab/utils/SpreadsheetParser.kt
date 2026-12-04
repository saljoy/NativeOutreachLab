package com.midey.outreachlab.utils

import android.util.Xml
import com.midey.outreachlab.data.ParsedCsv
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

object SpreadsheetParser {

    /**
     * Streams CSV from an InputStream on Dispatchers.IO.
     * Supports RFC-4180 multiline quoted fields, escaped "" quotes, BOM stripping, and clean headers.
     */
    suspend fun parseCsvStream(
        inputStream: InputStream,
        onBatch: (suspend (headers: List<String>, batch: List<Map<String, String>>, totalSoFar: Int) -> Unit)? = null
    ): ParsedCsv = withContext(Dispatchers.IO) {
        val reader = BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8), 64 * 1024)
        var headers: List<String>? = null
        val allRows = if (onBatch == null) mutableListOf<Map<String, String>>() else null
        val batchBuffer = ArrayList<Map<String, String>>(1000)
        var totalRows = 0

        val sb = StringBuilder()
        var inQuotes = false
        var line = reader.readLine()
        var firstLine = true

        while (line != null) {
            if (firstLine) {
                firstLine = false
                if (line.startsWith("\uFEFF")) line = line.substring(1)
            }
            if (sb.isNotEmpty()) sb.append('\n')
            sb.append(line)

            var i = 0
            while (i < line.length) {
                if (line[i] == '"') {
                    if (i + 1 < line.length && line[i + 1] == '"') {
                        i++ // escaped quote
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                i++
            }

            if (!inQuotes || sb.length > 65536) {
                inQuotes = false
                val record = sb.toString()
                sb.setLength(0)
                if (record.isNotBlank()) {
                    val fields = parseCsvRecord(record)
                    if (headers == null) {
                        val seen = HashSet<String>()
                        headers = fields.map { it.trim() }.mapIndexed { idx, h ->
                            val clean = h.ifEmpty { "column_${idx + 1}" }
                            if (seen.add(clean)) clean else "${clean}_${idx + 1}"
                        }
                    } else {
                        val hdrs = headers
                        val map = LinkedHashMap<String, String>(hdrs.size)
                        for (c in hdrs.indices) {
                            val v = if (c < fields.size) fields[c].trim() else ""
                            if (v.isNotEmpty()) map[hdrs[c]] = v
                        }
                        if (map.isNotEmpty()) {
                            totalRows++
                            if (onBatch != null) {
                                batchBuffer.add(map)
                                if (batchBuffer.size >= 1000) {
                                    onBatch(hdrs, batchBuffer.toList(), totalRows)
                                    batchBuffer.clear()
                                }
                            } else {
                                allRows?.add(map)
                            }
                        }
                    }
                }
            }
            line = reader.readLine()
        }

        if (sb.isNotEmpty() && headers != null) {
            val fields = parseCsvRecord(sb.toString())
            val hdrs = headers
            val map = LinkedHashMap<String, String>(hdrs.size)
            for (c in hdrs.indices) {
                val v = if (c < fields.size) fields[c].trim() else ""
                if (v.isNotEmpty()) map[hdrs[c]] = v
            }
            if (map.isNotEmpty()) {
                totalRows++
                if (onBatch != null) batchBuffer.add(map) else allRows?.add(map)
            }
        }

        val finalHeaders = headers ?: emptyList()
        if (onBatch != null && batchBuffer.isNotEmpty()) {
            onBatch(finalHeaders, batchBuffer.toList(), totalRows)
            batchBuffer.clear()
        }

        ParsedCsv(finalHeaders, allRows ?: emptyList())
    }

    private fun parseCsvRecord(record: String): List<String> {
        val result = ArrayList<String>()
        val cur = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < record.length) {
            val ch = record[i]
            if (ch == '"') {
                if (inQuotes && i + 1 < record.length && record[i + 1] == '"') {
                    cur.append('"')
                    i++
                } else {
                    inQuotes = !inQuotes
                }
            } else if (ch == ',' && !inQuotes) {
                result.add(cur.toString())
                cur.setLength(0)
            } else {
                cur.append(ch)
            }
            i++
        }
        result.add(cur.toString())
        return result
    }

    /**
     * Parses a .xlsx spreadsheet using ZipInputStream + XmlPullParser (no POI bloat).
     */
    suspend fun parseXlsxStream(inputStream: InputStream): ParsedCsv = withContext(Dispatchers.IO) {
        val sharedStrings = ArrayList<String>()
        var sheetXmlBytes: ByteArray? = null

        ZipInputStream(inputStream).use { zip ->
            var entry: ZipEntry? = zip.nextEntry
            while (entry != null) {
                val name = entry.name
                if (name.equals("xl/sharedStrings.xml", ignoreCase = true)) {
                    val bytes = zip.readBytes()
                    parseSharedStrings(bytes, sharedStrings)
                } else if (name.equals("xl/worksheets/sheet1.xml", ignoreCase = true) ||
                    (sheetXmlBytes == null && name.startsWith("xl/worksheets/sheet", ignoreCase = true) && name.endsWith(".xml", ignoreCase = true))
                ) {
                    sheetXmlBytes = zip.readBytes()
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }

        val bytes = sheetXmlBytes ?: return@withContext ParsedCsv(emptyList(), emptyList())
        val rawTable = parseWorksheetRows(bytes, sharedStrings)
        if (rawTable.isEmpty()) return@withContext ParsedCsv(emptyList(), emptyList())

        val rawHeaders = rawTable.first()
        val seen = HashSet<String>()
        val headers = rawHeaders.mapIndexed { idx, h ->
            val trimmed = h.trim().ifEmpty { "column_${idx + 1}" }
            if (seen.add(trimmed)) trimmed else "${trimmed}_${idx + 1}"
        }

        val rows = ArrayList<Map<String, String>>(rawTable.size - 1)
        for (r in 1 until rawTable.size) {
            val cells = rawTable[r]
            val map = LinkedHashMap<String, String>(headers.size)
            for (c in headers.indices) {
                val v = if (c < cells.size) cells[c].trim() else ""
                if (v.isNotEmpty()) map[headers[c]] = v
            }
            if (map.isNotEmpty()) rows.add(map)
        }
        ParsedCsv(headers, rows)
    }

    private fun parseSharedStrings(bytes: ByteArray, out: MutableList<String>) {
        val parser = Xml.newPullParser()
        parser.setInput(bytes.inputStream(), "UTF-8")
        var event = parser.eventType
        var insideSi = false
        var insideT = false
        val sb = StringBuilder()
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "si" -> {
                            insideSi = true
                            sb.setLength(0)
                        }
                        "t" -> if (insideSi) insideT = true
                    }
                }
                XmlPullParser.TEXT -> {
                    if (insideSi && insideT) sb.append(parser.text)
                }
                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "t" -> insideT = false
                        "si" -> {
                            out.add(sb.toString())
                            insideSi = false
                        }
                    }
                }
            }
            event = parser.next()
        }
    }

    private fun parseWorksheetRows(bytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val parser = Xml.newPullParser()
        parser.setInput(bytes.inputStream(), "UTF-8")
        val rows = ArrayList<List<String>>()
        var currentRow = ArrayList<String>()
        var cellType = ""
        var cellColIdx = -1
        var insideV = false
        var insideInlineT = false
        val cellText = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "row" -> currentRow = ArrayList()
                        "c" -> {
                            cellType = parser.getAttributeValue(null, "t") ?: ""
                            val ref = parser.getAttributeValue(null, "r") ?: ""
                            cellColIdx = columnRefToIndex(ref)
                            cellText.setLength(0)
                        }
                        "v" -> insideV = true
                        "t" -> insideInlineT = true
                    }
                }
                XmlPullParser.TEXT -> {
                    if (insideV || insideInlineT) cellText.append(parser.text)
                }
                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "v" -> insideV = false
                        "t" -> insideInlineT = false
                        "c" -> {
                            val raw = cellText.toString()
                            val value = if (cellType == "s") {
                                val idx = raw.toIntOrNull()
                                if (idx != null && idx in sharedStrings.indices) sharedStrings[idx] else ""
                            } else raw
                            val targetCol = if (cellColIdx >= 0) cellColIdx else currentRow.size
                            while (currentRow.size <= targetCol) currentRow.add("")
                            currentRow[targetCol] = value
                        }
                        "row" -> {
                            if (currentRow.any { it.isNotBlank() }) {
                                rows.add(currentRow)
                            }
                        }
                    }
                }
            }
            event = parser.next()
        }
        return rows
    }

    private fun columnRefToIndex(ref: String): Int {
        var col = 0
        var hasLetter = false
        for (ch in ref) {
            if (ch in 'A'..'Z') {
                hasLetter = true
                col = col * 26 + (ch - 'A' + 1)
            } else if (ch in 'a'..'z') {
                hasLetter = true
                col = col * 26 + (ch - 'a' + 1)
            } else break
        }
        return if (hasLetter) col - 1 else -1
    }

    fun parsePastedEmails(rawText: String): ParsedCsv {
        val emailRegex = Regex("[A-Za-z0-9._%+'-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}")
        val seen = LinkedHashSet<String>()
        for (m in emailRegex.findAll(rawText)) {
            seen.add(m.value.trim())
        }
        val headers = listOf("email")
        val rows = seen.map { mapOf("email" to it) }
        return ParsedCsv(headers, rows)
    }

    fun mergeTables(tables: List<ParsedCsv>): ParsedCsv {
        if (tables.isEmpty()) return ParsedCsv(emptyList(), emptyList())
        val unionHeaders = LinkedHashSet<String>()
        for (t in tables) unionHeaders.addAll(t.headers)
        val headersList = unionHeaders.toList()
        val emailHeader = headersList.firstOrNull { it.contains("email", ignoreCase = true) } ?: headersList.firstOrNull() ?: ""

        val byEmail = LinkedHashMap<String, MutableMap<String, String>>()
        val anonymous = mutableListOf<Map<String, String>>()

        for (t in tables) {
            val tEmailHeader = t.headers.firstOrNull { it.contains("email", ignoreCase = true) } ?: emailHeader
            for (row in t.rows) {
                val emailVal = (row[tEmailHeader] ?: "").trim().lowercase()
                if (emailVal.isNotEmpty() && emailVal.contains("@")) {
                    val existing = byEmail.getOrPut(emailVal) { LinkedHashMap() }
                    for ((k, v) in row) {
                        if (v.isNotBlank() && existing[k].isNullOrBlank()) {
                            existing[k] = v
                        }
                    }
                } else {
                    anonymous.add(row)
                }
            }
        }

        val mergedRows = ArrayList<Map<String, String>>(byEmail.size + anonymous.size)
        mergedRows.addAll(byEmail.values)
        mergedRows.addAll(anonymous)
        return ParsedCsv(headersList, mergedRows)
    }

    fun writeCsv(headers: List<String>, rows: List<Map<String, String>>, out: OutputStream, includeHeader: Boolean = true) {
        val writer = out.bufferedWriter(Charsets.UTF_8)
        if (includeHeader && headers.isNotEmpty()) {
            writer.write(headers.joinToString(",") { escapeCsvCell(it) })
            writer.newLine()
        }
        for (row in rows) {
            writer.write(headers.joinToString(",") { h -> escapeCsvCell(row[h] ?: "") })
            writer.newLine()
        }
        writer.flush()
    }

    fun splitToZip(
        headers: List<String>,
        rows: List<Map<String, String>>,
        rowsPerFile: Int,
        repeatHeader: Boolean,
        prefix: String,
        zipOutStream: OutputStream,
        onProgress: ((Int, Int) -> Unit)? = null,
        isCancelled: (() -> Boolean)? = null
    ): Int {
        val safeChunk = rowsPerFile.coerceAtLeast(1)
        val cleanPrefix = prefix.trim().ifEmpty { "leads_part" }
        var partNum = 0
        ZipOutputStream(zipOutStream).use { zos ->
            var idx = 0
            while (idx < rows.size) {
                if (isCancelled?.invoke() == true) break
                partNum++
                val end = (idx + safeChunk).coerceAtMost(rows.size)
                val chunk = rows.subList(idx, end)
                zos.putNextEntry(ZipEntry("${cleanPrefix}_$partNum.csv"))
                val sb = StringBuilder()
                if (repeatHeader && headers.isNotEmpty()) {
                    sb.append(headers.joinToString(",") { escapeCsvCell(it) }).append('\n')
                }
                for (row in chunk) {
                    sb.append(headers.joinToString(",") { h -> escapeCsvCell(row[h] ?: "") }).append('\n')
                }
                zos.write(sb.toString().toByteArray(Charsets.UTF_8))
                zos.closeEntry()
                idx = end
                onProgress?.invoke(idx, rows.size)
            }
        }
        return partNum
    }

    private fun escapeCsvCell(raw: String): String {
        return if (raw.contains(',') || raw.contains('"') || raw.contains('\n') || raw.contains('\r')) {
            "\"${raw.replace("\"", "\"\"")}\""
        } else raw
    }
}
