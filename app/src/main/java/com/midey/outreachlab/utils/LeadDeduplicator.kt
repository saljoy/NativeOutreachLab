package com.midey.outreachlab.utils

import java.util.Locale

object LeadDeduplicator {

    fun normalizeEmail(raw: String): String {
        return raw.trim().lowercase(Locale.ROOT)
    }

    fun extractDomain(raw: String): String {
        val email = normalizeEmail(raw)
        val atIndex = email.lastIndexOf('@')
        return if (atIndex != -1 && atIndex < email.length - 1) {
            email.substring(atIndex + 1)
        } else ""
    }

    fun splitAddresses(raw: String): List<String> {
        return raw.split(Regex("[,;:\\s]+"))
            .map { normalizeEmail(it) }
            .filter { it.contains("@") && it.length > 3 }
    }

    enum class DedupeStrategy {
        EXACT_EMAIL,
        DOMAIN,
        CUSTOM_COLUMN
    }

    fun deduplicate(
        rows: List<Map<String, String>>,
        strategy: DedupeStrategy,
        header: String
    ): List<Map<String, String>> {
        val seen = mutableSetOf<String>()
        val result = mutableListOf<Map<String, String>>()

        for (row in rows) {
            val rawValue = row[header] ?: ""
            val key = when (strategy) {
                DedupeStrategy.EXACT_EMAIL -> normalizeEmail(rawValue)
                DedupeStrategy.DOMAIN -> extractDomain(rawValue)
                DedupeStrategy.CUSTOM_COLUMN -> rawValue.trim().lowercase(Locale.ROOT)
            }

            if (key.isNotEmpty() && !seen.contains(key)) {
                seen.add(key)
                result.add(row)
            } else if (key.isEmpty()) {
                // Keep rows with missing deduplication keys
                result.add(row)
            }
        }
        return result
    }
}
