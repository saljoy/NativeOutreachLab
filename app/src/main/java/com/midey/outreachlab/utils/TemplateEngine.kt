package com.midey.outreachlab.utils

import com.midey.outreachlab.data.FilterRule
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.abs
import kotlin.random.Random

data class SpamMatch(
    val term: String,
    val source: String // "subject" or "body"
)

data class SpamScanReport(
    val flaggedTerms: List<SpamMatch>,
    val subjectExclamations: Int,
    val bodyExclamations: Int,
    val capsWords: List<String>,
    val linkIssues: List<String>
) {
    val hasIssues: Boolean
        get() = flaggedTerms.isNotEmpty() || subjectExclamations > 2 || bodyExclamations > 4 || capsWords.isNotEmpty() || linkIssues.isNotEmpty()
}

object TemplateEngine {

    private val TOKEN_RE = Regex("\\{([^{}|]+?)\\}")
    private val SPINTAX_RE = Regex("\\{([^{}]+?)\\}")
    private val EMAIL_TOKEN_RE = Regex("[A-Za-z0-9._%+'-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}")
    private val GENERIC_INBOX_RE = Regex("^(info|support|hello|sales|contact|admin|help|team|office|enquiries|inquiries)@", RegexOption.IGNORE_CASE)
    private val MARKUP_RE = Regex("</?[a-zA-Z][a-zA-Z0-9-]*(\\s[^<>]*)?/?>")

    val SPAM_TERMS = listOf(
        "free", "guarantee", "guaranteed", "urgent", "act now", "risk-free", "risk free",
        "winner", "cash", "click here", "buy now", "100%", "limited time", "no cost",
        "no obligation", "offer expires", "earn money", "double your", "make money",
        "amazing", "congratulations", "miracle", "lowest price", "best price"
    )

    fun extractPastedEmails(text: String): List<String> {
        val seen = HashSet<String>()
        val out = mutableListOf<String>()
        for (m in EMAIL_TOKEN_RE.findAll(text)) {
            val e = m.value.trim()
            val key = e.lowercase(Locale.ROOT)
            if (seen.add(key)) out.add(e)
        }
        return out
    }

    fun extractContactEmail(text: String): String {
        val matches = EMAIL_TOKEN_RE.findAll(text).map { it.value }.toList()
        if (matches.isEmpty()) return ""
        return matches.firstOrNull { !GENERIC_INBOX_RE.containsMatchIn(it) } ?: matches.first()
    }

    fun deriveEmailName(email: String?, dropTwoLetterParts: Boolean = true): String {
        val address = (email ?: "").split(Regex("[,;:\\n]+"))
            .map { it.trim() }
            .firstOrNull { it.contains("@") } ?: return ""
        val localPart = address.substringBefore("@").substringBefore("+")
        return localPart
            .replace(Regex("([a-z\\d])([A-Z])"), "$1 $2")
            .split(Regex("[._-]+"))
            .filter { part -> part.isNotEmpty() && !(dropTwoLetterParts && Regex("^[a-z]{2}$", RegexOption.IGNORE_CASE).matches(part)) }
            .joinToString(" ") { part ->
                part.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }.let { titled ->
                    if (titled.length > 1) titled.substring(0, 1) + titled.substring(1).lowercase(Locale.ROOT) else titled
                }
            }
    }

    fun expandSpintax(text: String, seed: Int? = null): String {
        val rng = if (seed != null) Random(seed) else Random.Default
        var current = text
        val protectedTokens = mutableListOf<String>()
        var match = SPINTAX_RE.find(current)
        var guard = 0
        while (match != null && guard < 200) {
            guard++
            val full = match.value
            val content = match.groupValues[1]
            if (content.contains("|")) {
                val options = content.split("|")
                val choice = options[rng.nextInt(options.size)]
                current = current.replaceFirst(full, choice)
            } else {
                val marker = "\u0000TOK_${protectedTokens.size}\u0000"
                protectedTokens.add(full)
                current = current.replaceFirst(full, marker)
            }
            match = SPINTAX_RE.find(current)
        }
        for (i in protectedTokens.indices) {
            current = current.replace("\u0000TOK_${i}\u0000", protectedTokens[i])
        }
        return current
    }

    fun renderTemplate(
        template: String,
        row: Map<String, String>?,
        recipientEmail: String? = null,
        seed: Int? = null,
        dropTwoLetterEmailParts: Boolean = true,
        filters: List<FilterRule> = emptyList(),
        extras: Map<String, String> = emptyMap()
    ): String {
        val expanded = expandSpintax(template, seed)
        return TOKEN_RE.replace(expanded) { mr ->
            val key = mr.groupValues[1].trim()
            val kLower = key.lowercase(Locale.ROOT)
            if (kLower == "use email address") {
                return@replace deriveEmailName(recipientEmail, dropTwoLetterEmailParts)
            }
            extras.entries.firstOrNull { it.key.trim().lowercase(Locale.ROOT) == kLower }?.let {
                return@replace it.value
            }

            if (filters.isNotEmpty()) {
                for (rule in filters) {
                    if (rule.header.isNotBlank() && rule.tagReplacement.isNotBlank() &&
                        rule.header.trim().lowercase(Locale.ROOT) == kLower
                    ) {
                        if (row == null || rule.matches(row)) {
                            return@replace rule.tagReplacement.trim()
                        }
                    }
                }
            }

            val raw = row?.get(key)
                ?: row?.entries?.firstOrNull { it.key.trim().lowercase(Locale.ROOT) == kLower }?.value
            raw ?: ""
        }
    }

    fun findUnknownTokens(text: String, headers: List<String>): List<Pair<String, String?>> {
        val known = headers.map { it.trim().lowercase(Locale.ROOT) }.toSet()
        val unknowns = LinkedHashMap<String, String?>()
        for (m in TOKEN_RE.findAll(text)) {
            val raw = m.groupValues[1].trim()
            val lower = raw.lowercase(Locale.ROOT)
            if (lower == "use email address") continue
            if (!known.contains(lower)) {
                val close = headers.firstOrNull {
                    val hl = it.trim().lowercase(Locale.ROOT)
                    hl.contains(lower) || lower.contains(hl) || levenshtein(hl, lower) <= 2
                }
                unknowns[raw] = close
            }
        }
        return unknowns.entries.map { it.key to it.value }
    }

    private fun levenshtein(a: String, b: String): Int {
        val dp = Array(a.length + 1) { IntArray(b.length + 1) }
        for (i in 0..a.length) dp[i][0] = i
        for (j in 0..b.length) dp[0][j] = j
        for (i in 1..a.length) {
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                dp[i][j] = minOf(dp[i - 1][j] + 1, dp[i][j - 1] + 1, dp[i - 1][j - 1] + cost)
            }
        }
        return dp[a.length][b.length]
    }

    fun cleanEmails(
        rawCell: String,
        restrictToFilter: Boolean,
        emailHeader: String,
        filters: List<FilterRule>
    ): String {
        val parts = LeadDeduplicator.splitAddresses(rawCell)
        if (parts.isEmpty()) return rawCell.trim()
        if (!restrictToFilter || emailHeader.isBlank()) return parts.joinToString(",")
        val emailFilters = filters.filter {
            it.header.trim().equals(emailHeader.trim(), ignoreCase = true) &&
                it.matchType != FilterRule(header = "", matchType = com.midey.outreachlab.data.MatchType.GREATER_THAN).matchType &&
                it.matchType != com.midey.outreachlab.data.MatchType.LESS_THAN
        }
        if (emailFilters.isEmpty()) return parts.joinToString(",")
        val matching = parts.filter { addr ->
            val fakeRow = mapOf(emailHeader to addr)
            emailFilters.all { it.matches(fakeRow) }
        }
        return if (matching.isNotEmpty()) matching.joinToString(",") else parts.joinToString(",")
    }

    fun appendSignature(body: String, signature: String, isHtml: Boolean): String {
        val sig = signature.trim()
        if (sig.isEmpty()) return body
        return if (isHtml) {
            val sigHtml = if (MARKUP_RE.containsMatchIn(sig)) sig else "<p>${sig.replace("\n", "<br />")}</p>"
            "$body\n<br />\n$sigHtml"
        } else {
            "$body\n\n$sig"
        }
    }

    fun autoFormatHtml(src: String): String {
        if (src.isBlank()) return src
        if (MARKUP_RE.containsMatchIn(src)) return src
        return src.split(Regex("\\n{2,}"))
            .mapNotNull { chunk ->
                val t = chunk.trim()
                if (t.isEmpty()) null else "<p>${t.replace("\n", "<br />")}</p>"
            }
            .joinToString("\n")
    }

    fun buildMailto(to: String, subject: String = "", body: String = "", bcc: String = ""): String {
        fun encAddrs(s: String): String =
            LeadDeduplicator.splitAddresses(s)
                .joinToString(",") { addr -> URLEncoder.encode(addr, "UTF-8").replace("+", "%20").replace("%40", "@") }

        fun encParam(s: String): String =
            URLEncoder.encode(s, "UTF-8").replace("+", "%20")

        val parts = mutableListOf<String>()
        val bccEnc = if (bcc.isNotBlank()) encAddrs(bcc) else ""
        if (bccEnc.isNotEmpty()) parts.add("bcc=$bccEnc")
        if (subject.isNotEmpty()) parts.add("subject=${encParam(subject)}")
        if (body.isNotEmpty()) {
            val crlfBody = body.replace("\r\n", "\n").replace("\r", "\n").replace("\n", "\r\n")
            parts.add("body=${encParam(crlfBody)}")
        }
        val toEnc = encAddrs(to).ifEmpty { encParam(to.trim()) }
        val query = parts.joinToString("&")
        return if (query.isNotEmpty()) "mailto:$toEnc?$query" else "mailto:$toEnc"
    }

    fun scanSpamAndLinks(subject: String, body: String, isHtml: Boolean): SpamScanReport {
        val matches = mutableListOf<SpamMatch>()
        val subjLower = subject.lowercase(Locale.ROOT)
        val plainBody = if (isHtml) body.replace(Regex("<[^>]+>"), " ") else body
        val bodyLower = plainBody.lowercase(Locale.ROOT)

        for (term in SPAM_TERMS) {
            val regex = Regex("\\b${Regex.escape(term)}\\b", RegexOption.IGNORE_CASE)
            if (regex.containsMatchIn(subjLower)) matches.add(SpamMatch(term, "subject"))
            if (regex.containsMatchIn(bodyLower)) matches.add(SpamMatch(term, "body"))
        }

        val subjExcl = subject.count { it == '!' }
        val bodyExcl = plainBody.count { it == '!' }

        val capsWords = Regex("\\b[A-Z]{4,}\\b")
            .findAll("$subject $plainBody")
            .map { it.value }
            .filter { it !in setOf("HTML", "HTTP", "HTTPS", "UTF-8", "ASAP") }
            .distinct()
            .toList()

        val linkIssues = mutableListOf<String>()
        if (isHtml) {
            val openCount = Regex("<a\\b", RegexOption.IGNORE_CASE).findAll(body).count()
            val closeCount = Regex("</a>", RegexOption.IGNORE_CASE).findAll(body).count()
            if (openCount != closeCount) {
                linkIssues.add("Unbalanced <a> tags ($openCount opening vs $closeCount closing)")
            }
            val aTagRe = Regex("<a\\b([^>]*)>", RegexOption.IGNORE_CASE)
            for (m in aTagRe.findAll(body)) {
                val attrs = m.groupValues[1]
                val hrefMatch = Regex("href\\s*=\\s*[\"']([^\"']*)[\"']", RegexOption.IGNORE_CASE).find(attrs)
                if (hrefMatch == null) {
                    linkIssues.add("<a> tag missing href attribute")
                } else {
                    val href = hrefMatch.groupValues[1]
                    when {
                        href.isBlank() -> linkIssues.add("Empty href=\"\" link")
                        href.contains(" ") -> linkIssues.add("Whitespace inside link URL: $href")
                        !href.startsWith("http://", true) && !href.startsWith("https://", true) && !href.startsWith("mailto:", true) && !href.startsWith("{") ->
                            linkIssues.add("Link missing http(s):// protocol: $href")
                    }
                }
            }
        }

        return SpamScanReport(matches, subjExcl, bodyExcl, capsWords, linkIssues)
    }

    fun htmlToPlainText(html: String): String {
        return html
            .replace(Regex("(?is)<style.*?</style>"), "")
            .replace(Regex("(?is)<script.*?</script>"), "")
            .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("</(p|div|li|tr|h[1-6])>", RegexOption.IGNORE_CASE), "\n\n")
            .replace(Regex("<[^>]+>"), "")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
    }

    fun validatePreservedMarkers(original: String, rewritten: String): Boolean {
        val origTokens = TOKEN_RE.findAll(original).map { it.value.trim() }.toSet()
        val newTokens = TOKEN_RE.findAll(rewritten).map { it.value.trim() }.toSet()
        return origTokens.all { newTokens.contains(it) }
    }

    fun deterministicSeedForShuffle(seed: Int, rowIndex: Int): Int {
        return abs((seed * 1103515245 + rowIndex * 12345) xor (rowIndex shl 7))
    }
}
