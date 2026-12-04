package com.midey.outreachlab.utils

import com.midey.outreachlab.data.ApiKeyEntry
import com.midey.outreachlab.data.KeyStatus
import com.midey.outreachlab.data.ModelOption
import com.midey.outreachlab.data.PromptSettings
import com.midey.outreachlab.data.ProviderId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

object DefaultPrompts {
    const val OUTREACH = """I'm going to give you a store's domain or name: {{domain}}

Research this store and its ownership using web search — look at its website, About/Contact pages, product lines, recent news, and any public info about the founder or team, the same way you would to prepare a cold outreach message.

Then write a short, highly personalized cold outreach email rooted in these themes (don't use them all as rigid sections, weave them naturally based on what fits this specific store):

1. Empathy & recognition — Acknowledge the real overwhelm of running an online store (juggling apps, costs, customer queries, day to day operations). Validate that they're likely overworked and stretched thin.
2. Cost reduction, no new expense — Make clear this isn't pitching another subscription or tool to add to their stack.
3. Automation & simplification — Frame the solution as consolidating and automating what's currently manual and repetitive, ideally something built once rather than another recurring cost.
4. Freedom & time recovery — Tie this back to giving them time back for the things that actually matter.
5. Low pressure, no obligation — Make it clear there's zero commitment.
6. Personalization & credibility — Reference something specific about their store that proves it wasn't a generic template.

Tone & language requirements:
- Feel highly human, like it was genuinely typed by a real person who cares, not AI generated or templated.
- Do not use hyphens or em dashes anywhere in the message.
- Keep it formal enough to be taken seriously by a business owner, but simple and easy to understand.
- Keep the body under roughly 180 words.
- End with ONE clear, low friction call to action, framed as a casual reply (yes or no), not a meeting or call.
- Do NOT include any signature, sign-off, or closing line ("Best," / "Regards," etc.) in the body — that is added automatically afterward.

Respond with ONLY the following two tags, in exactly this format, and nothing else before, between, or after them:

<subject>the email subject line</subject>
<body>the email body text, with no signature or closing</body>"""

    const val OUTREACH_FALLBACK = """Live web search isn't available for this draft, so you can't research {{domain}} online right now. Instead, use only the store details already known from the lead list below — weave them together into something that reads specific and genuine, not like a generic template.

Store: {{domain}}

Known details:
{{details}}

Write a short, personalized cold outreach email using whatever of those details actually help (skip anything blank or unhelpful), rooted in empathy, cost reduction without new recurring expenses, automation & simplification, time recovery, low pressure, and specific credibility without mentioning any spreadsheet or lead list.

Tone & language requirements:
- Feel highly human, simple easy English, conversational, not salesy.
- Do not use hyphens or em dashes anywhere in the message.
- Keep the body under roughly 180 words.
- End with ONE clear, low friction call to action (yes/no reply).
- Do NOT include any signature, sign-off, or closing line.

Respond with ONLY the following two tags:

<subject>the email subject line</subject>
<body>the email body text, with no signature or closing</body>"""

    const val SPAM_CHECK = """Review the cold outreach email below the way an experienced deliverability reviewer would — looking for things a simple keyword scanner would miss, not just obvious spam trigger words.

Look specifically for:
- Overly salesy or pressure-heavy phrasing
- Spintax or templated phrasing that reads awkwardly
- Generic mass-email tells
- Vague, clickbait-y, or spammy subject lines
- Anything that reads more like a blast than a 1:1 message

Respond in this exact plain text format, nothing else, no markdown formatting, no asterisks:

Risk: [Low / Medium / High]

Issues found:
- [one line per issue, or "None found"]

Suggestions:
- [one line per suggestion, or "None needed"]

Email to review:
[EMAIL_TEXT]"""

    const val SPINTAX = """Convert the text into valid spintax using "{option1|option2|option3}" with at least 3 natural alternatives per group. If spintax already exists, preserve all existing alternatives in order and append one new unique natural alternative. Never modify or wrap personalization placeholders like {first_name} or {email}. Output only the final spintax text without explanations or markdown.

Text to convert:

[TEXT]"""

    fun defaults(): PromptSettings = PromptSettings(
        outreach = OUTREACH,
        outreachFallback = OUTREACH_FALLBACK,
        spamCheck = SPAM_CHECK,
        spintax = SPINTAX
    )
}

data class ParsedEmailTags(
    val subject: String,
    val body: String
)

object AiClients {

    val FALLBACK_GEMINI_MODELS = listOf(
        ModelOption("gemini-2.5-flash", "gemini-2.5-flash"),
        ModelOption("gemini-2.5-pro", "gemini-2.5-pro"),
        ModelOption("gemini-2.0-flash", "gemini-2.0-flash"),
        ModelOption("gemini-1.5-flash", "gemini-1.5-flash")
    )

    fun parseSubjectAndBody(raw: String): ParsedEmailTags {
        val clean = raw.replace("[web search unavailable right now — answered without live research]", "").trim()
        val subjMatch = Regex("(?is)<subject>(.*?)</subject>").find(clean)
        val bodyMatch = Regex("(?is)<body>(.*?)</body>").find(clean)
        if (subjMatch != null && bodyMatch != null) {
            return ParsedEmailTags(subjMatch.groupValues[1].trim(), bodyMatch.groupValues[1].trim())
        }
        val lines = clean.lines()
        val firstNonEmpty = lines.firstOrNull { it.isNotBlank() }?.removePrefix("Subject:")?.trim() ?: ""
        val rest = lines.drop(1).joinToString("\n").trim()
        return ParsedEmailTags(firstNonEmpty, rest.ifEmpty { clean })
    }

    fun exportKeysText(keys: List<ApiKeyEntry>): String =
        keys.joinToString("\n") { k ->
            if (k.label.isNotBlank()) "${k.value} (${k.label})" else k.value
        }

    fun importKeysText(text: String): List<ApiKeyEntry> {
        return text.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { line ->
                val match = Regex("^(\\S+)\\s*\\((.+)\\)$").find(line)
                if (match != null) {
                    ApiKeyEntry(value = match.groupValues[1].trim(), label = match.groupValues[2].trim())
                } else {
                    ApiKeyEntry(value = line.split(Regex("\\s+")).first(), label = "")
                }
            }
    }

    suspend fun listModels(provider: ProviderId, apiKey: String): Result<List<ModelOption>> = withContext(Dispatchers.IO) {
        try {
            if (provider == ProviderId.GEMINI) {
                if (apiKey.isBlank()) return@withContext Result.success(FALLBACK_GEMINI_MODELS)
                val url = URL("https://generativelanguage.googleapis.com/v1beta/models?key=${URLEncoder.encode(apiKey.trim(), "UTF-8")}")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 10000
                    readTimeout = 10000
                }
                if (conn.responseCode !in 200..299) {
                    return@withContext Result.failure(Exception("HTTP ${conn.responseCode}"))
                }
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val arr = JSONObject(body).optJSONArray("models") ?: JSONArray()
                val out = mutableListOf<ModelOption>()
                for (i in 0 until arr.length()) {
                    val m = arr.getJSONObject(i)
                    val methods = m.optJSONArray("supportedGenerationMethods")?.toString() ?: ""
                    if (methods.contains("generateContent")) {
                        val id = m.optString("name", "").removePrefix("models/")
                        val disp = m.optString("displayName", id)
                        if (id.isNotBlank()) out.add(ModelOption(id, if (disp != id) "$id ($disp)" else id))
                    }
                }
                Result.success(if (out.isNotEmpty()) out.sortedBy { it.id } else FALLBACK_GEMINI_MODELS)
            } else {
                val url = URL(provider.modelsUrl)
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    if (apiKey.isNotBlank()) setRequestProperty("Authorization", "Bearer ${apiKey.trim()}")
                    connectTimeout = 10000
                    readTimeout = 10000
                }
                if (conn.responseCode !in 200..299) {
                    return@withContext Result.failure(Exception("HTTP ${conn.responseCode}"))
                }
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val arr = JSONObject(body).optJSONArray("data") ?: JSONArray()
                val out = mutableListOf<ModelOption>()
                for (i in 0 until arr.length()) {
                    val m = arr.getJSONObject(i)
                    val id = m.optString("id", "")
                    val name = m.optString("name", id)
                    if (id.isNotBlank()) out.add(ModelOption(id, if (name != id && name.isNotBlank()) "$id · $name" else id))
                }
                Result.success(out.sortedBy { it.id })
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun testKey(provider: ProviderId, apiKey: String, model: String): KeyStatus = withContext(Dispatchers.IO) {
        val resolvedModel = model.ifBlank { provider.defaultModel }
        try {
            val (code, _) = sendSingleRequest(provider, apiKey.trim(), resolvedModel, "Reply with the single word: ok", useSearchGrounding = false, maxTokens = 8)
            when {
                code in 200..299 -> KeyStatus.ACTIVE
                code == 429 || code == 503 -> KeyStatus.QUOTA
                else -> KeyStatus.INVALID
            }
        } catch (_: Exception) {
            KeyStatus.INVALID
        }
    }

    data class CompletionResult(
        val text: String,
        val usedFallbackNotice: Boolean,
        val updatedKeys: List<ApiKeyEntry>
    )

    suspend fun generateWithRotation(
        provider: ProviderId,
        keys: List<ApiKeyEntry>,
        model: String,
        prompt: String,
        fallbackPrompt: String? = null,
        useSearchGrounding: Boolean = false
    ): Result<CompletionResult> = withContext(Dispatchers.IO) {
        val enabled = keys.filter { it.enabled && it.value.isNotBlank() }
        if (enabled.isEmpty()) {
            return@withContext Result.failure(Exception("No enabled ${provider.label} keys. Add one in Settings → AI Provider & Keys."))
        }

        val resolvedModel = model.ifBlank { provider.defaultModel }
        val keyList = keys.toMutableList()

        fun markKey(id: String, status: KeyStatus) {
            val idx = keyList.indexOfFirst { it.id == id }
            if (idx >= 0) keyList[idx] = keyList[idx].copy(status = status)
        }

        for (key in enabled) {
            try {
                var (code, payload) = sendSingleRequest(
                    provider = provider,
                    apiKey = key.value.trim(),
                    model = resolvedModel,
                    prompt = prompt,
                    useSearchGrounding = useSearchGrounding && provider == ProviderId.GEMINI
                )
                var degraded = false

                // If Gemini grounding hits quota/permission, retry plain generation with fallback prompt
                if (provider == ProviderId.GEMINI && useSearchGrounding && (code == 429 || code == 403 || code == 503)) {
                    val fb = fallbackPrompt ?: prompt
                    val retry = sendSingleRequest(provider, key.value.trim(), resolvedModel, fb, useSearchGrounding = false)
                    if (retry.first in 200..299) {
                        code = retry.first
                        payload = retry.second
                        degraded = true
                    }
                }

                when {
                    code in 200..299 -> {
                        val txt = extractText(provider, payload)
                        if (txt.isBlank()) return@withContext Result.failure(Exception("Empty response from ${provider.label}"))
                        markKey(key.id, KeyStatus.ACTIVE)
                        val finalTxt = if (degraded) "[web search unavailable right now — answered without live research]\n\n$txt" else txt
                        return@withContext Result.success(CompletionResult(finalTxt, degraded, keyList))
                    }
                    code == 429 || code == 503 -> {
                        markKey(key.id, KeyStatus.QUOTA)
                    }
                    code == 404 -> {
                        return@withContext Result.failure(Exception("Model \"$resolvedModel\" not available on ${provider.label}."))
                    }
                    code == 400 || code == 401 || code == 403 -> {
                        markKey(key.id, KeyStatus.INVALID)
                    }
                    else -> {
                        return@withContext Result.failure(Exception("${provider.label} error $code"))
                    }
                }
            } catch (e: Exception) {
                // Network glitch: try next key
            }
        }
        Result.failure(Exception("All enabled ${provider.label} keys are exhausted or invalid."))
    }

    private fun sendSingleRequest(
        provider: ProviderId,
        apiKey: String,
        model: String,
        prompt: String,
        useSearchGrounding: Boolean,
        maxTokens: Int? = null
    ): Pair<Int, String> {
        if (provider == ProviderId.GEMINI) {
            val endpoint = "${provider.chatUrl}/${URLEncoder.encode(model, "UTF-8")}:generateContent?key=${URLEncoder.encode(apiKey, "UTF-8")}"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("Content-Type", "application/json")
                connectTimeout = 25000
                readTimeout = 35000
                doOutput = true
            }
            val bodyJson = JSONObject().apply {
                put("contents", JSONArray().put(JSONObject().put("parts", JSONArray().put(JSONObject().put("text", prompt)))))
                if (useSearchGrounding) {
                    put("tools", JSONArray().put(JSONObject().put("google_search", JSONObject())))
                }
                if (maxTokens != null) {
                    put("generationConfig", JSONObject().put("maxOutputTokens", maxTokens))
                }
            }
            conn.outputStream.bufferedWriter().use { it.write(bodyJson.toString()) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
            return code to text
        } else {
            val conn = (URL(provider.chatUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Authorization", "Bearer $apiKey")
                connectTimeout = 25000
                readTimeout = 35000
                doOutput = true
            }
            val bodyJson = JSONObject().apply {
                put("model", model)
                put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", prompt)))
                put("temperature", 0.75)
                if (maxTokens != null) put("max_tokens", maxTokens)
            }
            conn.outputStream.bufferedWriter().use { it.write(bodyJson.toString()) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
            return code to text
        }
    }

    private fun extractText(provider: ProviderId, payload: String): String {
        val root = JSONObject(payload)
        return if (provider == ProviderId.GEMINI) {
            root.optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
                ?.optJSONObject(0)
                ?.optString("text", "")
                ?.trim()
                ?: ""
        } else {
            root.optJSONArray("choices")
                ?.optJSONObject(0)
                ?.optJSONObject("message")
                ?.optString("content", "")
                ?.trim()
                ?: ""
        }
    }
}
