package com.midey.outreachlab.utils

import com.midey.outreachlab.data.MatchType
import java.util.Locale

data class DomainStat(val domain: String, val count: Int)
data class CategoryStat(val category: String, val count: Int)
data class NumericStats(val min: Double, val max: Double, val median: Double, val count: Int)

data class CommonChip(
    val label: String,
    val matchType: MatchType,
    val value: String,
    val count: Int
)

enum class CommonsKind {
    EMAIL,
    URL,
    NUMBER,
    CATEGORY,
    TEXT
}

data class ColumnCommonsResult(
    val header: String,
    val kind: CommonsKind,
    val chips: List<CommonChip>,
    val numericStats: NumericStats? = null
)

data class ColumnAnalysisResult(
    val header: String,
    val totalRows: Int,
    val topDomains: List<DomainStat>,
    val categories: List<CategoryStat>,
    val numericStats: NumericStats?
)

object ColumnAnalytics {

    private val URL_HOST_RE = Regex("^(?:https?://|www\\.|[a-z0-9](?:[a-z0-9-]*[a-z0-9])?\\.[a-z]{2,}(?::\\d+)?(?:[/?#]|$))", RegexOption.IGNORE_CASE)

    fun analyze(rows: List<Map<String, String>>, header: String): ColumnAnalysisResult {
        val domainCounts = mutableMapOf<String, Int>()
        val categoryCounts = mutableMapOf<String, Int>()
        val numericValues = mutableListOf<Double>()

        for (row in rows) {
            val raw = (row[header] ?: "").trim()
            if (raw.isEmpty()) continue

            if (raw.contains("@")) {
                val domain = EmailValidator.extractDomain(raw)
                if (domain.isNotEmpty()) {
                    domainCounts[domain] = (domainCounts[domain] ?: 0) + 1
                }
            }

            val num = raw.replace(Regex("[^0-9.-]"), "").toDoubleOrNull()
            if (num != null) {
                numericValues.add(num)
            }

            val catKey = raw.lowercase(Locale.ROOT)
            categoryCounts[catKey] = (categoryCounts[catKey] ?: 0) + 1
        }

        val topDomains = domainCounts.entries
            .map { DomainStat(it.key, it.value) }
            .sortedByDescending { it.count }
            .take(10)

        val categories = categoryCounts.entries
            .map { CategoryStat(it.key, it.value) }
            .sortedByDescending { it.count }
            .take(10)

        val numStats = if (numericValues.isNotEmpty()) {
            val sorted = numericValues.sorted()
            NumericStats(sorted.first(), sorted.last(), sorted[sorted.size / 2], sorted.size)
        } else null

        return ColumnAnalysisResult(
            header = header,
            totalRows = rows.size,
            topDomains = topDomains,
            categories = categories,
            numericStats = numStats
        )
    }

    fun analyzeForCommons(rows: List<Map<String, String>>, header: String): ColumnCommonsResult {
        if (header.isBlank() || rows.isEmpty()) {
            return ColumnCommonsResult(header, CommonsKind.TEXT, emptyList())
        }

        val emailDomains = HashMap<String, Int>()
        val hostCounts = HashMap<String, Int>()
        val categoryCounts = HashMap<String, Int>()
        val originalCase = HashMap<String, String>()
        val numericValues = ArrayList<Double>()

        var nonEmptyCount = 0
        var emptyCount = 0
        var numberCount = 0
        var urlCount = 0

        for (row in rows) {
            val raw = row[header] ?: ""
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) {
                emptyCount++
                continue
            }
            nonEmptyCount++

            val num = trimmed.replace(Regex("[^0-9.\\-]"), "").toDoubleOrNull()?.takeIf { it.isFinite() }
            if (num != null) {
                numberCount++
                numericValues.add(num)
            }

            val addrs = LeadDeduplicator.splitAddresses(trimmed)
            for (addr in addrs) {
                val dom = LeadDeduplicator.extractDomain(addr)
                if (dom.isNotEmpty()) {
                    emailDomains[dom] = (emailDomains[dom] ?: 0) + 1
                }
            }

            if (!trimmed.contains(" ") && !trimmed.contains("@") && URL_HOST_RE.containsMatchIn(trimmed)) {
                urlCount++
                val host = trimmed
                    .replace(Regex("^https?://", RegexOption.IGNORE_CASE), "")
                    .replace(Regex("^www\\.", RegexOption.IGNORE_CASE), "")
                    .substringBefore('/')
                    .substringBefore('?')
                    .substringBefore('#')
                    .lowercase(Locale.ROOT)
                if (host.contains(".")) {
                    val parts = host.split('.').filter { it.isNotEmpty() }
                    if (parts.size > 1) {
                        val tld = parts.last()
                        val second = if (parts.size > 2 && parts[parts.size - 2].length <= 3) "${parts[parts.size - 2]}.$tld" else tld
                        hostCounts[".$second"] = (hostCounts[".$second"] ?: 0) + 1
                        hostCounts[host] = (hostCounts[host] ?: 0) + 1
                    }
                }
            }

            val catKey = trimmed.lowercase(Locale.ROOT)
            categoryCounts[catKey] = (categoryCounts[catKey] ?: 0) + 1
            if (!originalCase.containsKey(catKey)) {
                originalCase[catKey] = trimmed
            }
        }

        if (nonEmptyCount > 0 && emailDomains.isNotEmpty()) {
            val domHits = emailDomains.values.sum()
            if (domHits.toDouble() / nonEmptyCount >= 0.5) {
                val chips = emailDomains.entries
                    .sortedByDescending { it.value }
                    .take(15)
                    .map { (dom, count) ->
                        CommonChip("@$dom", MatchType.ENDS_WITH, "@$dom", count)
                    }
                return ColumnCommonsResult(header, CommonsKind.EMAIL, chips)
            }
        }

        if (nonEmptyCount > 0 && urlCount.toDouble() / nonEmptyCount >= 0.7 && hostCounts.isNotEmpty()) {
            val chips = hostCounts.entries
                .sortedByDescending { it.value }
                .take(15)
                .map { (lbl, count) ->
                    val mt = if (lbl.startsWith(".")) MatchType.ENDS_WITH else MatchType.CONTAINS
                    CommonChip(lbl, mt, lbl, count)
                }
            return ColumnCommonsResult(header, CommonsKind.URL, chips)
        }

        if (nonEmptyCount > 0 && numberCount.toDouble() / nonEmptyCount >= 0.9 && numericValues.isNotEmpty()) {
            val sorted = numericValues.sorted()
            val stats = NumericStats(sorted.first(), sorted.last(), sorted[sorted.size / 2], sorted.size)
            val medStr = if (stats.median == stats.median.toLong().toDouble()) stats.median.toLong().toString() else stats.median.toString()
            val chips = listOf(
                CommonChip("Above median (>$medStr)", MatchType.GREATER_THAN, medStr, sorted.count { it > stats.median }),
                CommonChip("Below median (<$medStr)", MatchType.LESS_THAN, medStr, sorted.count { it < stats.median })
            )
            return ColumnCommonsResult(header, CommonsKind.NUMBER, chips, stats)
        }

        if (categoryCounts.isNotEmpty() && (categoryCounts.size <= 80 || categoryCounts.values.max() >= 2)) {
            val chips = categoryCounts.entries
                .sortedByDescending { it.value }
                .take(16)
                .map { (key, count) ->
                    val orig = originalCase[key] ?: key
                    CommonChip(orig, MatchType.EQUALS, orig, count)
                }
            return ColumnCommonsResult(header, CommonsKind.CATEGORY, chips)
        }

        val fallback = mutableListOf<CommonChip>()
        if (emptyCount > 0) fallback.add(CommonChip("Empty", MatchType.IS_EMPTY, "", emptyCount))
        if (nonEmptyCount > 0) fallback.add(CommonChip("Not empty", MatchType.IS_NOT_EMPTY, "", nonEmptyCount))
        return ColumnCommonsResult(header, CommonsKind.TEXT, fallback)
    }
}
