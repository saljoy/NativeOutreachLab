package com.midey.outreachlab.data

import java.util.UUID

enum class MatchType(val label: String) {
    CONTAINS("contains"),
    EQUALS("equals"),
    STARTS_WITH("starts with"),
    ENDS_WITH("ends with"),
    NOT_CONTAINS("does not contain"),
    NOT_EQUALS("does not equal"),
    IS_EMPTY("is empty"),
    IS_NOT_EMPTY("is not empty"),
    GREATER_THAN("greater than"),
    LESS_THAN("less than")
}

data class FilterRule(
    val id: String = UUID.randomUUID().toString(),
    val header: String,
    val matchType: MatchType,
    val value: String = "",
    val values: List<String> = emptyList(),
    val tagReplacement: String = "",
    val showCommons: Boolean = true
) {
    fun matches(row: Map<String, String>): Boolean {
        val rawCell = findColumnValue(row, header)
        val cellValue = rawCell.trim()
        val query = value.trim()

        if (values.isNotEmpty() && (matchType == MatchType.EQUALS || matchType == MatchType.CONTAINS || matchType == MatchType.STARTS_WITH || matchType == MatchType.ENDS_WITH || matchType == MatchType.NOT_EQUALS || matchType == MatchType.NOT_CONTAINS)) {
            val hitsAny = values.any { v ->
                val vTrim = v.trim()
                when (matchType) {
                    MatchType.EQUALS, MatchType.NOT_EQUALS -> cellValue.equals(vTrim, ignoreCase = true)
                    MatchType.STARTS_WITH -> cellValue.startsWith(vTrim, ignoreCase = true)
                    MatchType.ENDS_WITH -> cellValue.endsWith(vTrim, ignoreCase = true)
                    else -> cellValue.contains(vTrim, ignoreCase = true)
                }
            }
            return when (matchType) {
                MatchType.NOT_EQUALS, MatchType.NOT_CONTAINS -> !hitsAny
                else -> hitsAny
            }
        }

        return when (matchType) {
            MatchType.CONTAINS -> cellValue.contains(query, ignoreCase = true)
            MatchType.EQUALS -> cellValue.equals(query, ignoreCase = true)
            MatchType.STARTS_WITH -> cellValue.startsWith(query, ignoreCase = true)
            MatchType.ENDS_WITH -> cellValue.endsWith(query, ignoreCase = true)
            MatchType.NOT_CONTAINS -> query.isEmpty() || !cellValue.contains(query, ignoreCase = true)
            MatchType.NOT_EQUALS -> !cellValue.equals(query, ignoreCase = true)
            MatchType.IS_EMPTY -> cellValue.isEmpty()
            MatchType.IS_NOT_EMPTY -> cellValue.isNotEmpty()
            MatchType.GREATER_THAN -> {
                val cellNum = parseCurrencyNumber(cellValue)
                val targetNum = parseCurrencyNumber(query)
                cellNum != null && targetNum != null && cellNum > targetNum
            }
            MatchType.LESS_THAN -> {
                val cellNum = parseCurrencyNumber(cellValue)
                val targetNum = parseCurrencyNumber(query)
                cellNum != null && targetNum != null && cellNum < targetNum
            }
        }
    }

    companion object {
        fun findColumnValue(row: Map<String, String>, header: String): String {
            row[header]?.let { return it }
            val trimmed = header.trim()
            return row.entries.firstOrNull { it.key.trim().equals(trimmed, ignoreCase = true) }?.value ?: ""
        }

        fun parseCurrencyNumber(raw: String): Double? {
            val cleaned = raw.replace(Regex("[^0-9.\\-]"), "").trim()
            if (cleaned.isEmpty()) return null
            return cleaned.toDoubleOrNull()?.takeIf { it.isFinite() }
        }
    }
}
