package com.midey.outreachlab.utils

import com.midey.outreachlab.data.DocMailEntry
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

data class OwnerImportSkip(
    val email: String,
    val reason: String
)

data class OwnerImportResult(
    val entries: List<DocMailEntry>,
    val skipped: List<OwnerImportSkip>,
    val error: String? = null
)

object OwnerMailParser {
    private val BASIC_EMAIL = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")

    fun parse(rawInput: String): OwnerImportResult {
        var input = rawInput.trim()
        input = input.replace(Regex("^```(?:json)?\\s*", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s*```$"), "")
            .trim()

        if (input.isEmpty()) {
            return OwnerImportResult(emptyList(), emptyList(), "Nothing to import.")
        }

        val rawRecords = mutableListOf<Map<String, String>>()

        if (input.startsWith("[") || input.startsWith("{")) {
            try {
                if (input.startsWith("[")) {
                    val arr = JSONArray(input)
                    for (i in 0 until arr.length()) {
                        rawRecords.add(jsonObjectToMap(arr.getJSONObject(i)))
                    }
                } else {
                    val obj = JSONObject(input)
                    val arr = obj.optJSONArray("emails") ?: obj.optJSONArray("items")
                        ?: return OwnerImportResult(emptyList(), emptyList(), "JSON object must contain an \"emails\" or \"items\" array.")
                    for (i in 0 until arr.length()) {
                        rawRecords.add(jsonObjectToMap(arr.getJSONObject(i)))
                    }
                }
            } catch (e: Exception) {
                return OwnerImportResult(emptyList(), emptyList(), "JSON parse error: ${e.message}")
            }
        } else if (Regex("^\\s*email\\s*:", setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE)).containsMatchIn(input) ||
            Regex("^\\s*\\[new\\s+lead\\]\\s*$", setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE)).containsMatchIn(input) ||
            Regex("\\b(?:LEAD|PARAGRAPH)\\b").containsMatchIn(input)
        ) {
            var current: MutableMap<String, String>? = null
            var readingBody = false
            var paragraphBreakPending = false

            val expandedLines = mutableListOf<String>()
            for (orig in input.split(Regex("\\r?\\n"))) {
                if ((readingBody || Regex("^\\s*body\\s*:", RegexOption.IGNORE_CASE).containsMatchIn(orig)) &&
                    orig.trim() != "LEAD" && orig.trim() != "PARAGRAPH" &&
                    Regex("\\b(?:LEAD|PARAGRAPH)\\b").containsMatchIn(orig)
                ) {
                    expandedLines.addAll(
                        orig.replace(Regex("\\b(LEAD|PARAGRAPH)\\b"), "\n$1\n")
                            .split(Regex("\\r?\\n"))
                            .filter { it.isNotBlank() }
                    )
                } else {
                    expandedLines.add(orig)
                }
                val f = Regex("^\\s*(email|subject|body)\\s*:", RegexOption.IGNORE_CASE).find(orig)?.groupValues?.get(1)?.lowercase(Locale.ROOT)
                if (f == "body") readingBody = true
                else if (f == "email" || f == "subject" || orig.trim() == "LEAD" || orig.trim().equals("[new lead]", true)) {
                    readingBody = false
                }
            }

            var inBody = false
            for (line in expandedLines) {
                val trimmed = line.trim()
                if (trimmed == "LEAD" || trimmed.equals("[new lead]", true)) {
                    current?.let { rawRecords.add(it) }
                    current = linkedMapOf()
                    inBody = false
                    paragraphBreakPending = false
                    continue
                }
                if (trimmed == "PARAGRAPH" || trimmed.equals("[paragraph break]", true)) {
                    if (current != null && inBody) paragraphBreakPending = true
                    continue
                }
                val label = Regex("^\\s*(email|subject|body|store|confidence|flags)\\s*:\\s*(.*)$", RegexOption.IGNORE_CASE).find(line)
                if (label != null) {
                    val field = label.groupValues[1].lowercase(Locale.ROOT)
                    val valPart = label.groupValues[2]
                    if (field == "email") {
                        if (current != null && current.isNotEmpty()) rawRecords.add(current)
                        current = linkedMapOf("email" to valPart)
                        inBody = false
                        paragraphBreakPending = false
                    } else {
                        if (current == null) current = linkedMapOf()
                        current[field] = valPart
                        inBody = (field == "body")
                        paragraphBreakPending = false
                    }
                } else if (current != null && inBody) {
                    val existing = current["body"] ?: ""
                    current["body"] = if (existing.isEmpty()) line else {
                        existing + (if (paragraphBreakPending) "\n\n" else "\n") + line
                    }
                    paragraphBreakPending = false
                }
            }
            current?.let { if (it.isNotEmpty()) rawRecords.add(it) }
        } else {
            // CSV fallback
            val lines = input.split(Regex("\\r?\\n")).filter { it.isNotBlank() }
            if (lines.size < 2) {
                return OwnerImportResult(emptyList(), emptyList(), "CSV needs a header row and at least one data row.")
            }
            val headers = splitSimpleCsv(lines.first()).map { it.trim().lowercase(Locale.ROOT) }
            for (i in 1 until lines.size) {
                val vals = splitSimpleCsv(lines[i])
                val map = linkedMapOf<String, String>()
                for (c in headers.indices) {
                    map[headers[c]] = if (c < vals.size) vals[c] else ""
                }
                rawRecords.add(map)
            }
        }

        val entries = mutableListOf<DocMailEntry>()
        val skipped = mutableListOf<OwnerImportSkip>()
        val now = System.currentTimeMillis()

        for (rec in rawRecords) {
            val lowerRec = rec.entries.associate { it.key.trim().lowercase(Locale.ROOT) to it.value.trim() }
            val email = firstNonBlank(lowerRec, "email", "to", "recipient").lowercase(Locale.ROOT)
            val subject = firstNonBlank(lowerRec, "subject")
            val body = firstNonBlank(lowerRec, "body", "message", "content", "text").replace("\r\n", "\n").replace("\r", "\n")

            when {
                !BASIC_EMAIL.matches(email) -> skipped.add(OwnerImportSkip(email, "invalid email"))
                subject.isBlank() -> skipped.add(OwnerImportSkip(email, "missing subject"))
                body.isBlank() -> skipped.add(OwnerImportSkip(email, "missing body"))
                else -> entries.add(
                    DocMailEntry(
                        email = email,
                        subject = subject,
                        body = body,
                        store = firstNonBlank(lowerRec, "store"),
                        confidence = firstNonBlank(lowerRec, "confidence"),
                        flags = firstNonBlank(lowerRec, "flags"),
                        importedAt = now
                    )
                )
            }
        }

        return OwnerImportResult(entries, skipped)
    }

    private fun jsonObjectToMap(obj: JSONObject): Map<String, String> {
        val map = linkedMapOf<String, String>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val v = obj.opt(k)
            map[k] = when (v) {
                is JSONArray -> (0 until v.length()).mapNotNull { v.optString(it)?.takeIf { s -> s.isNotBlank() } }.joinToString(", ")
                null, JSONObject.NULL -> ""
                else -> v.toString()
            }
        }
        return map
    }

    private fun firstNonBlank(map: Map<String, String>, vararg keys: String): String {
        for (k in keys) {
            val v = map[k]
            if (!v.isNullOrBlank()) return v.trim()
        }
        return ""
    }

    private fun splitSimpleCsv(line: String): List<String> {
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var inQ = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            if (ch == '"') {
                if (inQ && i + 1 < line.length && line[i + 1] == '"') {
                    cur.append('"')
                    i++
                } else inQ = !inQ
            } else if (ch == ',' && !inQ) {
                out.add(cur.toString().trim())
                cur.setLength(0)
            } else {
                cur.append(ch)
            }
            i++
        }
        out.add(cur.toString().trim())
        return out
    }
}
