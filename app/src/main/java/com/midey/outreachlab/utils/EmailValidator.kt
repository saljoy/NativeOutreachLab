package com.midey.outreachlab.utils

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

enum class ValidityStatus(val dbValue: String, val label: String) {
    UNCHECKED("unchecked", "unchecked"),
    VALID("valid", "valid"),
    INVALID_SYNTAX("invalid-syntax", "invalid syntax"),
    INVALID_DOMAIN("invalid-domain", "domain not found"),
    NO_MAIL_SERVER("no-mail-server", "no mail server");

    companion object {
        fun fromDb(raw: String?): ValidityStatus =
            entries.firstOrNull { it.dbValue == raw } ?: UNCHECKED
    }
}

object EmailValidator {

    private val SYNTAX_REGEX = Regex("^[a-zA-Z0-9._%+'-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}$")

    private val ROLE_PREFIXES = setOf(
        "info", "support", "sales", "contact", "admin", "billing",
        "help", "team", "jobs", "careers", "hello", "office", "media", "press"
    )

    private val DISPOSABLE_DOMAINS = setOf(
        "mailinator.com", "tempmail.com", "10minutemail.com", "guerrillamail.com",
        "trashmail.com", "yopmail.com", "sharklasers.com", "dispostable.com"
    )

    private val domainCache = ConcurrentHashMap<String, ValidityStatus>()

    fun hasValidSyntax(email: String): Boolean {
        val trimmed = email.trim()
        if (trimmed.isEmpty() || trimmed.length > 254) return false
        val atIndex = trimmed.lastIndexOf('@')
        if (atIndex < 1 || trimmed.substring(0, atIndex).length > 64) return false
        if (trimmed.contains("..")) return false
        return SYNTAX_REGEX.matches(trimmed)
    }

    fun isRoleBased(email: String): Boolean {
        val trimmed = email.trim().lowercase(Locale.ROOT)
        val atIndex = trimmed.lastIndexOf('@')
        if (atIndex < 1) return false
        return ROLE_PREFIXES.contains(trimmed.substring(0, atIndex))
    }

    fun isDisposable(email: String): Boolean = DISPOSABLE_DOMAINS.contains(extractDomain(email))

    fun extractDomain(email: String): String {
        val trimmed = email.trim().lowercase(Locale.ROOT)
        val atIndex = trimmed.lastIndexOf('@')
        return if (atIndex != -1 && atIndex < trimmed.length - 1) trimmed.substring(atIndex + 1) else ""
    }

    suspend fun checkEmail(email: String): ValidityStatus = withContext(Dispatchers.IO) {
        val trimmed = email.trim()
        if (!hasValidSyntax(trimmed)) return@withContext ValidityStatus.INVALID_SYNTAX
        val domain = extractDomain(trimmed)
        if (domain.isEmpty()) return@withContext ValidityStatus.INVALID_DOMAIN
        domainCache[domain]?.let { return@withContext it }

        val verdict = checkDomainDns(domain)
        if (verdict != ValidityStatus.UNCHECKED) {
            domainCache[domain] = verdict
        }
        verdict
    }

    suspend fun checkBatch(
        items: List<Pair<Int, String>>,
        batchSize: Int = 200,
        onBatchDone: suspend (done: Int, total: Int, chunkResults: Map<Int, ValidityStatus>) -> Unit,
        isCancelled: () -> Boolean
    ): Map<Int, ValidityStatus> = coroutineScope {
        val all = HashMap<Int, ValidityStatus>(items.size)
        var done = 0
        var i = 0
        while (i < items.size) {
            if (isCancelled()) break
            val end = (i + batchSize).coerceAtMost(items.size)
            val slice = items.subList(i, end)
            val results = slice.chunked(25).flatMap { sub ->
                sub.map { (idx, addr) ->
                    async(Dispatchers.IO) { idx to checkEmail(addr) }
                }.awaitAll()
            }
            val chunkMap = HashMap<Int, ValidityStatus>(results.size)
            for ((idx, status) in results) {
                chunkMap[idx] = status
                all[idx] = status
            }
            done += slice.size
            onBatchDone(done, items.size, chunkMap)
            i = end
        }
        all
    }

    private fun checkDomainDns(domain: String): ValidityStatus {
        val mxHit = queryDoh(domain, "MX")
        if (mxHit == true) return ValidityStatus.VALID
        val aHit = queryDoh(domain, "A")
        if (aHit == true) return ValidityStatus.NO_MAIL_SERVER
        val aaaaHit = queryDoh(domain, "AAAA")
        if (aaaaHit == true) return ValidityStatus.NO_MAIL_SERVER
        return if (mxHit == false && aHit == false) ValidityStatus.INVALID_DOMAIN else ValidityStatus.UNCHECKED
    }

    private fun queryDoh(domain: String, type: String): Boolean? {
        val enc = URLEncoder.encode(domain, "UTF-8")
        val endpoints = listOf(
            "https://cloudflare-dns.com/dns-query?name=$enc&type=$type",
            "https://dns.google/resolve?name=$enc&type=$type"
        )
        for (endpoint in endpoints) {
            try {
                val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    setRequestProperty("Accept", "application/dns-json")
                    connectTimeout = 3500
                    readTimeout = 3500
                }
                if (conn.responseCode == 200) {
                    val response = conn.inputStream.bufferedReader().use { it.readText() }
                    return response.contains("\"Answer\":")
                }
            } catch (_: Exception) {
                // try next DoH resolver
            }
        }
        return null
    }

    fun clearCache() = domainCache.clear()
}
