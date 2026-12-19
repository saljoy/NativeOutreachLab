package com.midey.outreachlab.data

import java.util.UUID

object EmailQualityRules {
    fun hasMinimumDigits(email: String, minimum: Int): Boolean {
        val at = email.lastIndexOf('@')
        val local = if (at > 0) email.substring(0, at) else email
        return local.count(Char::isDigit) >= minimum
    }

    fun hasRepeatedLetters(email: String, minimum: Int): Boolean {
        val at = email.lastIndexOf('@')
        val local = if (at > 0) email.substring(0, at).lowercase() else email.lowercase()
        var run = 1
        for (i in 1 until local.length) {
            if (local[i].isLetter() && local[i] == local[i - 1]) run++
            else run = 1
            if (run >= minimum) return true
        }
        return false
    }

    fun isSuspicious(email: String): Boolean {
        val at = email.lastIndexOf('@')
        if (at <= 0) return false
        val local = email.substring(0, at).lowercase()
        val letters = local.count(Char::isLetter)
        val digits = local.count(Char::isDigit)
        if (local.isEmpty()) return true
        if (hasRepeatedLetters(email, 3)) return true
        if (digits >= 2 && digits.toFloat() / local.length >= 0.35f) return true
        if (letters >= 8 && local.none { it in "aeiou" }) return true
        if (letters >= 10 && letters.toFloat() / local.length >= 0.85f) {
            val consonants = local.count { it.isLetter() && it !in "aeiou" }
            if (consonants >= 7) return true
        }
        return false
    }
}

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
    LESS_THAN("less than"),
    EMAIL_MIN_DIGITS("email has minimum digits"),
    EMAIL_CONSECUTIVE_LETTERS("email has repeated letters"),
    EMAIL_SUSPICIOUS_LOCAL("email local-part looks suspicious"),
    EMAIL_NOT_MIN_DIGITS("email has fewer than minimum digits"),
    EMAIL_NOT_CONSECUTIVE_LETTERS("email does not have repeated letters"),
    EMAIL_NOT_SUSPICIOUS_LOCAL("email local-part looks normal")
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
            MatchType.EMAIL_MIN_DIGITS -> {
                val minimum = query.toIntOrNull()?.coerceAtLeast(0) ?: 2
                val at = cellValue.lastIndexOf('@')
                val local = if (at > 0) cellValue.substring(0, at) else cellValue
                local.count { it.isDigit() } >= minimum
            }
            MatchType.EMAIL_CONSECUTIVE_LETTERS -> {
                val minimum = query.toIntOrNull()?.coerceAtLeast(2) ?: 3
                val at = cellValue.lastIndexOf('@')
                val local = if (at > 0) cellValue.substring(0, at).lowercase() else cellValue.lowercase()
                val run = Regex("(.)\\1{${minimum - 1},}")
                run.containsMatchIn(local)
            }
            MatchType.EMAIL_SUSPICIOUS_LOCAL -> EmailQualityRules.isSuspicious(cellValue)
            MatchType.EMAIL_NOT_MIN_DIGITS -> !EmailQualityRules.hasMinimumDigits(cellValue, query.toIntOrNull()?.coerceAtLeast(0) ?: 2)
            MatchType.EMAIL_NOT_CONSECUTIVE_LETTERS -> !EmailQualityRules.hasRepeatedLetters(cellValue, query.toIntOrNull()?.coerceAtLeast(2) ?: 3)
            MatchType.EMAIL_NOT_SUSPICIOUS_LOCAL -> !EmailQualityRules.isSuspicious(cellValue)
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
