package com.midey.outreachlab.utils

import com.midey.outreachlab.data.ApiKeyEntry
import com.midey.outreachlab.data.FilterRule
import com.midey.outreachlab.data.KeyStatus
import com.midey.outreachlab.data.MatchType
import com.midey.outreachlab.data.OutreachTemplate
import com.midey.outreachlab.data.PromptSettings
import com.midey.outreachlab.data.ProviderConfig
import com.midey.outreachlab.data.ProviderId
import com.midey.outreachlab.data.RowState
import org.json.JSONArray
import org.json.JSONObject
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

data class FullBackupPayload(
    val templates: List<OutreachTemplate>,
    val activeTemplateId: String,
    val subject: String,
    val body: String,
    val html: String,
    val htmlMode: Boolean,
    val targetEmailHeader: String,
    val domainHeader: String,
    val userName: String,
    val prompts: PromptSettings,
    val providerConfigs: Map<ProviderId, ProviderConfig>,
    val activeProvider: ProviderId,
    val analyticsTimestamps: List<Long>,
    val lifetimeTierCount: Int,
    val sentHistoryEmails: List<Triple<String, String, Long>>,
    val activeCampaignName: String,
    val activeHeaders: List<String>,
    val activeRows: List<Map<String, String>>,
    val rowStates: Map<Int, RowState> = emptyMap(),
    val filters: List<FilterRule> = emptyList(),
    val filterMatchMode: String = "all",
    val filterStrictMode: Boolean = false,
    val normalSignatures: List<String> = emptyList(),
    val sendCounter: Int = 0
)

object BackupExporter {

    fun exportFullBackup(payload: FullBackupPayload, outputStream: OutputStream) {
        val root = JSONObject()
        root.put("app", "Midey")
        root.put("version", 2)
        root.put("backupVersion", 2)
        root.put("exportedAt", System.currentTimeMillis())
        root.put("userName", payload.userName)
        root.put("activeTemplateId", payload.activeTemplateId)
        root.put("subject", payload.subject)
        root.put("body", payload.body)
        root.put("html", payload.html)
        root.put("htmlMode", payload.htmlMode)
        root.put("targetEmailHeader", payload.targetEmailHeader)
        root.put("domainHeader", payload.domainHeader)
        root.put("activeProvider", payload.activeProvider.id)
        root.put("lifetimeTierCount", payload.lifetimeTierCount)
        root.put("sendCounter", payload.sendCounter)

        val tArr = JSONArray()
        payload.templates.forEach { t ->
            tArr.put(JSONObject().apply {
                put("id", t.id)
                put("name", t.name)
                put("subject", t.subject)
                put("plainTextBody", t.plainTextBody)
                put("body", t.plainTextBody)
                put("htmlBody", t.htmlBody)
                put("html", t.htmlBody)
            })
        }
        root.put("templates", tArr)

        root.put("prompts", JSONObject().apply {
            put("outreach", payload.prompts.outreach)
            put("outreachFallback", payload.prompts.outreachFallback)
            put("spamCheck", payload.prompts.spamCheck)
            put("spintax", payload.prompts.spintax)
        })

        val pObj = JSONObject()
        payload.providerConfigs.forEach { (pid, cfg) ->
            val keysArr = JSONArray()
            cfg.keys.forEach { k ->
                keysArr.put(JSONObject().apply {
                    put("id", k.id)
                    put("label", k.label)
                    put("value", k.value)
                    put("enabled", k.enabled)
                    put("status", k.status.name)
                })
            }
            pObj.put(pid.id, JSONObject().apply {
                put("selectedModel", cfg.selectedModel)
                put("keys", keysArr)
            })
        }
        root.put("providers", pObj)

        val tsArr = JSONArray()
        payload.analyticsTimestamps.forEach { tsArr.put(it) }
        root.put("analyticsEvents", tsArr)

        val histArr = JSONArray()
        payload.sentHistoryEmails.forEach { (email, domain, ts) ->
            histArr.put(JSONObject().apply {
                put("email", email)
                put("domain", domain)
                put("sentAt", ts)
            })
        }
        root.put("sentHistory", histArr)

        root.put("activeCampaignName", payload.activeCampaignName)
        root.put("activeHeaders", JSONArray(payload.activeHeaders))

        val rowsArr = JSONArray()
        payload.activeRows.forEach { row ->
            val rObj = JSONObject()
            row.forEach { (k, v) -> if (v.isNotEmpty()) rObj.put(k, v) }
            rowsArr.put(rObj)
        }
        root.put("activeRows", rowsArr)

        val rsObj = JSONObject()
        payload.rowStates.forEach { (idx, st) ->
            if (st != RowState.PENDING) rsObj.put(idx.toString(), st.dbValue)
        }
        root.put("rowStates", rsObj)

        outputStream.write(root.toString(2).toByteArray(Charsets.UTF_8))
        outputStream.flush()
    }

    fun importFullBackup(inputStream: InputStream): FullBackupPayload {
        val raw = inputStream.bufferedReader().use { it.readText() }
        val root = JSONObject(raw)

        // Detect Lovable Web App backup format ("app": "Midey" with nested "state" / "csvData" / "geminiKeys")
        val isWebBackup = root.has("state") || root.has("csvData") || root.has("geminiKeys") || root.has("sendStats")
        if (isWebBackup) {
            return importWebBackup(root)
        }

        val templates = parseTemplatesArray(root.optJSONArray("templates"))
        val prompts = parsePromptsObject(root.optJSONObject("prompts"))

        val providersMap = mutableMapOf<ProviderId, ProviderConfig>()
        val pObj = root.optJSONObject("providers")
        if (pObj != null) {
            for (pid in ProviderId.entries) {
                val sub = pObj.optJSONObject(pid.id) ?: continue
                providersMap[pid] = ProviderConfig(
                    keys = parseKeysArray(sub.optJSONArray("keys")),
                    selectedModel = sub.optString("selectedModel", pid.defaultModel).ifBlank { pid.defaultModel }
                )
            }
        }

        val tsList = mutableListOf<Long>()
        val tsArr = root.optJSONArray("analyticsEvents")
        if (tsArr != null) {
            for (i in 0 until tsArr.length()) tsList.add(tsArr.optLong(i))
        }

        val history = mutableListOf<Triple<String, String, Long>>()
        val histArr = root.optJSONArray("sentHistory")
        if (histArr != null) {
            for (i in 0 until histArr.length()) {
                val ho = histArr.getJSONObject(i)
                val e = ho.optString("email", "")
                if (e.isNotBlank()) history.add(Triple(e, ho.optString("domain", ""), ho.optLong("sentAt", 0L)))
            }
        }

        val headers = parseStringArray(root.optJSONArray("activeHeaders"))
        val rows = parseRowsArray(root.optJSONArray("activeRows"))
        val rowStates = parseRowStatesObject(root.optJSONObject("rowStates"))

        return FullBackupPayload(
            templates = templates,
            activeTemplateId = root.optString("activeTemplateId", ""),
            subject = root.optString("subject", root.optString("subjectTemplate", "")),
            body = root.optString("body", root.optString("bodyTemplate", "")),
            html = root.optString("html", root.optString("htmlSource", "")),
            htmlMode = root.optBoolean("htmlMode", false),
            targetEmailHeader = root.optString("targetEmailHeader", root.optString("targetHeader", "")),
            domainHeader = root.optString("domainHeader", ""),
            userName = root.optString("userName", ""),
            prompts = prompts,
            providerConfigs = providersMap,
            activeProvider = ProviderId.fromId(root.optString("activeProvider", "gemini")),
            analyticsTimestamps = tsList,
            lifetimeTierCount = root.optInt("lifetimeTierCount", 0),
            sentHistoryEmails = history,
            activeCampaignName = root.optString("activeCampaignName", "Restored Campaign"),
            activeHeaders = headers,
            activeRows = rows,
            rowStates = rowStates,
            sendCounter = root.optInt("sendCounter", 0)
        )
    }

    private fun importWebBackup(root: JSONObject): FullBackupPayload {
        val stateObj = root.optJSONObject("state") ?: JSONObject()
        val csvDataObj = root.optJSONObject("csvData")

        val headers = parseStringArray(csvDataObj?.optJSONArray("headers") ?: stateObj.optJSONArray("headers"))
        val rows = parseRowsArray(csvDataObj?.optJSONArray("rows") ?: stateObj.optJSONArray("rows"))
        val rowStates = parseRowStatesObject(stateObj.optJSONObject("rowStates"))

        val templates = parseTemplatesArray(stateObj.optJSONArray("templates"))
        val prompts = parsePromptsObject(root.optJSONObject("prompts"))

        val providerModels = stateObj.optJSONObject("providerModel") ?: JSONObject()
        val keyFieldMap = mapOf(
            ProviderId.GEMINI to "geminiKeys",
            ProviderId.OPENROUTER to "openrouterKeys",
            ProviderId.GROQ to "groqKeys",
            ProviderId.MISTRAL to "mistralKeys",
            ProviderId.CEREBRAS to "cerebrasKeys"
        )
        val providersMap = mutableMapOf<ProviderId, ProviderConfig>()
        for ((pid, keyName) in keyFieldMap) {
            val keys = parseKeysArray(root.optJSONArray(keyName))
            val model = providerModels.optString(pid.id, pid.defaultModel).ifBlank { pid.defaultModel }
            if (keys.isNotEmpty() || model != pid.defaultModel) {
                providersMap[pid] = ProviderConfig(keys = keys, selectedModel = model)
            }
        }

        val statsObj = root.optJSONObject("sendStats")
        val eventsArr = statsObj?.optJSONArray("events")
        val tsList = mutableListOf<Long>()
        if (eventsArr != null) {
            for (i in 0 until eventsArr.length()) {
                val ts = eventsArr.optLong(i, 0L)
                if (ts > 0L) tsList.add(ts)
            }
        }

        val filters = parseWebFilters(stateObj.optJSONArray("filters"))
        val sigs = parseStringArray(stateObj.optJSONArray("normalSignatures"))

        return FullBackupPayload(
            templates = templates,
            activeTemplateId = stateObj.optString("activeTemplateId", ""),
            subject = stateObj.optString("subjectA", stateObj.optString("subjectB", "")),
            body = stateObj.optString("bodyA", ""),
            html = stateObj.optString("htmlB", ""),
            htmlMode = stateObj.optBoolean("htmlMode", false),
            targetEmailHeader = stateObj.optString("targetEmailHeader", ""),
            domainHeader = stateObj.optString("domainHeader", ""),
            userName = stateObj.optString("outreachName", ""),
            prompts = prompts,
            providerConfigs = providersMap,
            activeProvider = ProviderId.fromId(stateObj.optString("activeProvider", "gemini")),
            analyticsTimestamps = tsList,
            lifetimeTierCount = tsList.size,
            sentHistoryEmails = emptyList(),
            activeCampaignName = "Lovable Backup",
            activeHeaders = headers,
            activeRows = rows,
            rowStates = rowStates,
            filters = filters,
            filterMatchMode = stateObj.optString("filterMatchMode", "all"),
            filterStrictMode = stateObj.optBoolean("filterStrictMode", false),
            normalSignatures = sigs,
            sendCounter = stateObj.optInt("sendCounter", 0)
        )
    }

    private fun parseTemplatesArray(arr: JSONArray?): List<OutreachTemplate> {
        if (arr == null) return emptyList()
        val list = mutableListOf<OutreachTemplate>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            list.add(
                OutreachTemplate(
                    id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
                    name = o.optString("name", "Template ${i + 1}"),
                    subject = o.optString("subject", ""),
                    plainTextBody = o.optString("plainTextBody", o.optString("body", "")),
                    htmlBody = o.optString("htmlBody", o.optString("html", ""))
                )
            )
        }
        return list
    }

    private fun parsePromptsObject(prObj: JSONObject?): PromptSettings {
        val def = DefaultPrompts.defaults()
        if (prObj == null) return def
        return PromptSettings(
            outreach = prObj.optString("outreach", def.outreach).ifBlank { def.outreach },
            outreachFallback = prObj.optString("outreachFallback", def.outreachFallback).ifBlank { def.outreachFallback },
            spamCheck = prObj.optString("spamCheck", def.spamCheck).ifBlank { def.spamCheck },
            spintax = prObj.optString("spintax", def.spintax).ifBlank { def.spintax }
        )
    }

    private fun parseKeysArray(kArr: JSONArray?): List<ApiKeyEntry> {
        if (kArr == null) return emptyList()
        val keys = mutableListOf<ApiKeyEntry>()
        for (i in 0 until kArr.length()) {
            val ko = kArr.optJSONObject(i) ?: continue
            val rawStatus = ko.optString("status", "UNKNOWN").uppercase()
            val mappedStatus = when (rawStatus) {
                "ACTIVE" -> KeyStatus.ACTIVE
                "QUOTA" -> KeyStatus.QUOTA
                "INVALID" -> KeyStatus.INVALID
                else -> KeyStatus.UNKNOWN
            }
            keys.add(
                ApiKeyEntry(
                    id = ko.optString("id").ifBlank { UUID.randomUUID().toString() },
                    label = ko.optString("label", ""),
                    value = ko.optString("value", ""),
                    enabled = ko.optBoolean("enabled", true),
                    status = mappedStatus
                )
            )
        }
        return keys
    }

    private fun parseStringArray(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return List(arr.length()) { arr.optString(it, "") }.filter { it.isNotEmpty() }
    }

    private fun parseRowsArray(rowsArr: JSONArray?): List<Map<String, String>> {
        if (rowsArr == null) return emptyList()
        val rows = ArrayList<Map<String, String>>(rowsArr.length())
        for (i in 0 until rowsArr.length()) {
            val ro = rowsArr.optJSONObject(i) ?: continue
            val map = LinkedHashMap<String, String>(ro.length())
            val ks = ro.keys()
            while (ks.hasNext()) {
                val k = ks.next()
                val v = ro.optString(k, "")
                if (v.isNotEmpty()) map[k] = v
            }
            rows.add(map)
        }
        return rows
    }

    private fun parseRowStatesObject(obj: JSONObject?): Map<Int, RowState> {
        if (obj == null) return emptyMap()
        val out = HashMap<Int, RowState>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val idx = k.toIntOrNull() ?: continue
            out[idx] = RowState.fromDb(obj.optString(k, "pending"))
        }
        return out
    }

    private fun parseWebFilters(arr: JSONArray?): List<FilterRule> {
        if (arr == null) return emptyList()
        val out = mutableListOf<FilterRule>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val mt = when (o.optString("matchType", "contains")) {
                "equals" -> MatchType.EQUALS
                "startsWith" -> MatchType.STARTS_WITH
                "endsWith" -> MatchType.ENDS_WITH
                "notContains" -> MatchType.NOT_CONTAINS
                "notEquals" -> MatchType.NOT_EQUALS
                "isEmpty" -> MatchType.IS_EMPTY
                "isNotEmpty" -> MatchType.IS_NOT_EMPTY
                "greaterThan" -> MatchType.GREATER_THAN
                "lessThan" -> MatchType.LESS_THAN
                else -> MatchType.CONTAINS
            }
            val vals = parseStringArray(o.optJSONArray("values"))
            out.add(
                FilterRule(
                    id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
                    header = o.optString("header", ""),
                    matchType = mt,
                    value = o.optString("value", ""),
                    values = vals,
                    tagReplacement = o.optString("tagReplacement", ""),
                    showCommons = o.optBoolean("showCommons", true)
                )
            )
        }
        return out
    }
}
