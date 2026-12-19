package com.midey.outreachlab.data

import android.content.Context
import android.content.SharedPreferences
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.midey.outreachlab.utils.DefaultPrompts
import com.midey.outreachlab.utils.SecretCodes
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "outreach_settings_v2")

class SettingsRepository(private val context: Context) {

    companion object {
        // Security & Profile
        val PIN_GATE_ENABLED = booleanPreferencesKey("pin_gate_enabled")
        val USER_PIN_HASH = stringPreferencesKey("user_pin_hash")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val DISCLAIMER_ACCEPTED = booleanPreferencesKey("disclaimer_accepted")
        val USER_NAME = stringPreferencesKey("user_name")
        val NAME_DIALOG_DISMISSED = booleanPreferencesKey("name_dialog_dismissed")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")

        // Draggable Floating Send/Skip position
        val DRAG_OFFSET_X = androidx.datastore.preferences.core.floatPreferencesKey("drag_offset_x")
        val DRAG_OFFSET_Y = androidx.datastore.preferences.core.floatPreferencesKey("drag_offset_y")
        val HAS_CUSTOM_DRAG_POS = booleanPreferencesKey("has_custom_drag_pos")

        // Appearance (preserved on workspace wipe)
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val MATERIAL_YOU = booleanPreferencesKey("material_you")
        val ACCENT_PRESET_INDEX = intPreferencesKey("accent_preset_index")
        val CUSTOM_PRIMARY_HEX = stringPreferencesKey("custom_primary_hex")
        val CUSTOM_ACTION_HEX = stringPreferencesKey("custom_action_hex")

        // Lifetime Tier (preserved on workspace wipe)
        val LIFETIME_TIER_COUNT = intPreferencesKey("lifetime_tier_count")

        // Templates & Composer
        val TEMPLATES_JSON = stringPreferencesKey("templates_json")
        val ACTIVE_TEMPLATE_ID = stringPreferencesKey("active_template_id")
        val ROTATE_SUBJECTS = booleanPreferencesKey("rotate_subjects")
        val ROTATE_BODIES = booleanPreferencesKey("rotate_bodies")
        val SEND_COUNTER = intPreferencesKey("send_counter")
        val HTML_MODE = booleanPreferencesKey("html_mode")
        val SUBJECT_DRAFT = stringPreferencesKey("subject_draft")
        val BODY_DRAFT = stringPreferencesKey("body_draft")
        val HTML_DRAFT = stringPreferencesKey("html_draft")
        val DROP_TWO_LETTER_PARTS = booleanPreferencesKey("drop_two_letter_parts")
        val NORMAL_SIGNATURES_JSON = stringPreferencesKey("normal_signatures_json")
        val NORMAL_ROTATE_SIGS = booleanPreferencesKey("normal_rotate_sigs")
        val NORMAL_SIG_MODE = stringPreferencesKey("normal_sig_mode")
        val NORMAL_SIG_INDEX = intPreferencesKey("normal_sig_index")

        // Active Campaign & Queue
        val ACTIVE_CAMPAIGN_ID = stringPreferencesKey("active_campaign_id")
        val FILTER_PRESETS_JSON = stringPreferencesKey("filter_presets_json")

        // Send Limit & Test Sandbox & Auto-BCC
        val SEND_LIMIT_ENABLED = booleanPreferencesKey("send_limit_enabled")
        val SEND_LIMIT_COUNT = intPreferencesKey("send_limit_count")
        val SEND_LIMIT_ALARM = booleanPreferencesKey("send_limit_alarm")
        val SEND_LIMIT_STOP = booleanPreferencesKey("send_limit_stop")
        val SEND_LIMIT_SENT = intPreferencesKey("send_limit_sent")

        val TEST_RECIPIENT = stringPreferencesKey("test_recipient")
        val TEST_SAMPLE_ROW = intPreferencesKey("test_sample_row")
        val TEST_AUTO_PASTE = booleanPreferencesKey("test_auto_paste")
        val TEST_RANDOMIZE_PER_SEND = booleanPreferencesKey("test_randomize_per_send")

        val BCC_UNLOCKED_PERSISTENT = booleanPreferencesKey("bcc_unlocked_persistent")
        val BCC_TEST_ENABLED = booleanPreferencesKey("bcc_test_enabled")
        val BCC_QUEUE_ENABLED = booleanPreferencesKey("bcc_queue_enabled")
        val BCC_COUNT = intPreferencesKey("bcc_count")

        // Dedupe, Validity, Upcoming, Spam
        val DEDUPE_ENABLED = booleanPreferencesKey("dedupe_enabled")
        val DEDUPE_MATCH_DOMAINS = booleanPreferencesKey("dedupe_match_domains")
        val VALIDITY_ENABLED = booleanPreferencesKey("validity_enabled")
        val HIDE_CONTACTED = booleanPreferencesKey("hide_contacted")
        val HIDE_INVALID = booleanPreferencesKey("hide_invalid")
        val SPAM_AUTO_SUGGEST = booleanPreferencesKey("spam_auto_suggest")
        val UPCOMING_ENABLED = booleanPreferencesKey("upcoming_enabled")
        val UPCOMING_COUNT = intPreferencesKey("upcoming_count")
        val UPCOMING_COLUMNS_JSON = stringPreferencesKey("upcoming_columns_json")

        // Homepage Layout
        val LAYOUT_JSON = stringPreferencesKey("layout_json")

        // AI Providers & Prompts
        val ACTIVE_PROVIDER = stringPreferencesKey("active_provider")
        val PROVIDERS_JSON = stringPreferencesKey("providers_json")
        val PROMPTS_JSON = stringPreferencesKey("prompts_json")
        val OUTREACH_SENDER_NAME = stringPreferencesKey("outreach_sender_name")

        // Owner Mode
        val OWNER_CONFIG_JSON = stringPreferencesKey("owner_config_json")

        // Visual Editor extras
        val SAVED_COLORS_JSON = stringPreferencesKey("saved_colors_json")
        val SAVED_BLOCKS_JSON = stringPreferencesKey("saved_blocks_json")

        const val FAST_SUBJECT_DRAFT = "subject_draft"
        const val FAST_BODY_DRAFT = "body_draft"
        const val FAST_HTML_DRAFT = "html_draft"
        const val FAST_SEND_COUNTER = "send_counter"
        const val FAST_LIFETIME_TIER_COUNT = "lifetime_tier_count"
        const val FAST_SEND_LIMIT_SENT = "send_limit_sent"
        const val FAST_NORMAL_SIG_INDEX = "normal_sig_index"

        fun serializeLayoutConfig(c: HomepageLayoutConfig): String = JSONObject().apply {
            put("showGreetingHeader", c.showGreetingHeader)
            put("greetingDurationSeconds", c.greetingDurationSeconds)
            put("showWeeklyVictoryCard", c.showWeeklyVictoryCard)
            put("showLifetimeTierFooter", c.showLifetimeTierFooter)
            put("showAnalyticsBoard", c.showAnalyticsBoard)
            put("showAiControls", c.showAiControls)
            put("showSectionACard", c.showSectionACard)
            put("showUpcomingPreview", c.showUpcomingPreview)
            put("showSendLimitPanel", c.showSendLimitPanel)
            put("showBlockLookupByEmail", c.showBlockLookupByEmail)
            put("showBlockActiveTemplate", c.showBlockActiveTemplate)
            put("showBlockSpamLinkHealth", c.showBlockSpamLinkHealth)
            put("showBlockSubjectBody", c.showBlockSubjectBody)
            put("showBlockColumnTags", c.showBlockColumnTags)
            put("showBlockTestSandbox", c.showBlockTestSandbox)
            put("showBlockQueueFilters", c.showBlockQueueFilters)
            put("showFilterCommons", c.showFilterCommons)
            put("showHtmlModeTabs", c.showHtmlModeTabs)
            put("preferVisualHtmlEditor", c.preferVisualHtmlEditor)
            put("showFormattingTools", c.showFormattingTools)
            put("showSignaturesSection", c.showSignaturesSection)
            put("showLiveHtmlPreview", c.showLiveHtmlPreview)
        }.toString()

        fun deserializeLayoutConfig(raw: String): HomepageLayoutConfig {
            if (raw.isBlank()) return HomepageLayoutConfig()
            return runCatching {
                val o = JSONObject(raw)
                HomepageLayoutConfig(
                    showGreetingHeader = o.optBoolean("showGreetingHeader", true),
                    greetingDurationSeconds = o.optInt("greetingDurationSeconds", 120),
                    showWeeklyVictoryCard = o.optBoolean("showWeeklyVictoryCard", true),
                    showLifetimeTierFooter = o.optBoolean("showLifetimeTierFooter", true),
                    showAnalyticsBoard = o.optBoolean("showAnalyticsBoard", false),
                    showAiControls = o.optBoolean("showAiControls", true),
                    showSectionACard = o.optBoolean("showSectionACard", true),
                    showUpcomingPreview = o.optBoolean("showUpcomingPreview", true),
                    showSendLimitPanel = o.optBoolean("showSendLimitPanel", false),
                    showBlockLookupByEmail = o.optBoolean("showBlockLookupByEmail", true),
                    showBlockActiveTemplate = o.optBoolean("showBlockActiveTemplate", true),
                    showBlockSpamLinkHealth = o.optBoolean("showBlockSpamLinkHealth", true),
                    showBlockSubjectBody = o.optBoolean("showBlockSubjectBody", true),
                    showBlockColumnTags = o.optBoolean("showBlockColumnTags", true),
                    showBlockTestSandbox = o.optBoolean("showBlockTestSandbox", true),
                    showBlockQueueFilters = o.optBoolean("showBlockQueueFilters", true),
                    showFilterCommons = o.optBoolean("showFilterCommons", true),
                    showHtmlModeTabs = o.optBoolean("showHtmlModeTabs", true),
                    preferVisualHtmlEditor = o.optBoolean("preferVisualHtmlEditor", false),
                    showFormattingTools = o.optBoolean("showFormattingTools", true),
                    showSignaturesSection = o.optBoolean("showSignaturesSection", true),
                    showLiveHtmlPreview = o.optBoolean("showLiveHtmlPreview", true)
                )
            }.getOrDefault(HomepageLayoutConfig())
        }
    }

    val dataFlow: Flow<Preferences> = context.dataStore.data

    val pinGateEnabledFlow: Flow<Boolean> = dataFlow.map { it[PIN_GATE_ENABLED] ?: true }
    val userPinHashFlow: Flow<String> = dataFlow.map { it[USER_PIN_HASH] ?: "" }
    val biometricEnabledFlow: Flow<Boolean> = dataFlow.map { it[BIOMETRIC_ENABLED] ?: false }
    val userNameFlow: Flow<String> = dataFlow.map { it[USER_NAME] ?: "" }
    val nameDialogDismissedFlow: Flow<Boolean> = dataFlow.map { it[NAME_DIALOG_DISMISSED] ?: false }
    val notificationsEnabledFlow: Flow<Boolean> = dataFlow.map { it[NOTIFICATIONS_ENABLED] ?: true }

    val appearanceFlow: Flow<AppearanceConfig> = dataFlow.map { prefs ->
        val legacyDark = prefs[DARK_MODE]
        val mode = when (val raw = prefs[THEME_MODE]) {
            null -> when (legacyDark) {
                true -> ThemeMode.DARK
                false -> ThemeMode.LIGHT
                null -> ThemeMode.SYSTEM
            }
            else -> ThemeMode.fromId(raw)
        }
        AppearanceConfig(
            presetIndex = prefs[ACCENT_PRESET_INDEX] ?: 0,
            customPrimaryHex = prefs[CUSTOM_PRIMARY_HEX] ?: "",
            customActionHex = prefs[CUSTOM_ACTION_HEX] ?: "",
            isDarkMode = legacyDark ?: false,
            themeMode = mode,
            materialYouEnabled = prefs[MATERIAL_YOU] ?: false
        )
    }

    val lifetimeTierCountFlow: Flow<Int> = dataFlow.map { it[LIFETIME_TIER_COUNT] ?: 0 }

    val layoutConfigFlow: Flow<HomepageLayoutConfig> = dataFlow.map { prefs ->
        deserializeLayout(prefs[LAYOUT_JSON] ?: "")
    }

    val promptsFlow: Flow<PromptSettings> = dataFlow.map { prefs ->
        deserializePrompts(prefs[PROMPTS_JSON] ?: "")
    }

    val templatesFlow: Flow<List<OutreachTemplate>> = dataFlow.map { prefs ->
        deserializeTemplates(prefs[TEMPLATES_JSON] ?: "")
    }

    val ownerConfigFlow: Flow<OwnerModeConfig> = dataFlow.map { prefs ->
        deserializeOwnerConfig(prefs[OWNER_CONFIG_JSON] ?: "")
    }

    val providerConfigsFlow: Flow<Map<ProviderId, ProviderConfig>> = dataFlow.map { prefs ->
        deserializeProviders(prefs[PROVIDERS_JSON] ?: "")
    }

    private val fastPrefs: SharedPreferences by lazy {
        context.applicationContext.getSharedPreferences("outreach_fast_state", Context.MODE_PRIVATE)
    }

    fun getFastString(key: String, fallback: String): String =
        fastPrefs.getString(key, null) ?: fallback

    fun putFastString(key: String, value: String) {
        fastPrefs.edit().putString(key, value).apply()
    }

    fun getFastInt(key: String, fallback: Int): Int =
        if (fastPrefs.contains(key)) fastPrefs.getInt(key, fallback) else fallback

    fun putFastInt(key: String, value: Int) {
        fastPrefs.edit().putInt(key, value).apply()
    }

    fun saveFastSendCounters(
        sendCounter: Int,
        lifetimeTierCount: Int,
        sendLimitSent: Int,
        normalSigIndex: Int
    ) {
        fastPrefs.edit()
            .putInt(FAST_SEND_COUNTER, sendCounter)
            .putInt(FAST_LIFETIME_TIER_COUNT, lifetimeTierCount)
            .putInt(FAST_SEND_LIMIT_SENT, sendLimitSent)
            .putInt(FAST_NORMAL_SIG_INDEX, normalSigIndex)
            .apply()
    }

    suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.dataStore.edit(block)
    }

    suspend fun wipeWorkspaceData() {
        // Deliberately preserves: DARK_MODE, ACCENT_PRESET_INDEX, CUSTOM_PRIMARY_HEX, CUSTOM_ACTION_HEX,
        // LIFETIME_TIER_COUNT, USER_PIN, PIN_GATE_ENABLED, BIOMETRIC_ENABLED, USER_NAME, PROVIDERS_JSON, PROMPTS_JSON
        fastPrefs.edit()
            .remove(FAST_SUBJECT_DRAFT)
            .remove(FAST_BODY_DRAFT)
            .remove(FAST_HTML_DRAFT)
            .remove(FAST_SEND_COUNTER)
            .remove(FAST_SEND_LIMIT_SENT)
            .apply()
        context.dataStore.edit { prefs ->
            prefs.remove(TEMPLATES_JSON)
            prefs.remove(ACTIVE_TEMPLATE_ID)
            prefs.remove(ROTATE_SUBJECTS)
            prefs.remove(ROTATE_BODIES)
            prefs.remove(SEND_COUNTER)
            prefs.remove(HTML_MODE)
            prefs.remove(SUBJECT_DRAFT)
            prefs.remove(BODY_DRAFT)
            prefs.remove(HTML_DRAFT)
            prefs.remove(ACTIVE_CAMPAIGN_ID)
            prefs.remove(FILTER_PRESETS_JSON)
            prefs.remove(SEND_LIMIT_SENT)
            prefs.remove(TEST_RECIPIENT)
            prefs.remove(TEST_SAMPLE_ROW)
        }
    }

    // ---------- JSON Helpers ----------

    fun serializeTemplates(list: List<OutreachTemplate>): String {
        val arr = JSONArray()
        list.forEach { t ->
            arr.put(JSONObject().apply {
                put("id", t.id)
                put("name", t.name)
                put("subject", t.subject)
                put("plainTextBody", t.plainTextBody)
                put("htmlBody", t.htmlBody)
            })
        }
        return arr.toString()
    }

    fun deserializeTemplates(raw: String): List<OutreachTemplate> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                OutreachTemplate(
                    id = o.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
                    name = o.optString("name", "Template ${i + 1}"),
                    subject = o.optString("subject", ""),
                    plainTextBody = o.optString("plainTextBody", ""),
                    htmlBody = o.optString("htmlBody", "")
                )
            }
        }.getOrDefault(emptyList())
    }

    fun serializeStringList(list: List<String>): String = JSONArray(list).toString()

    fun deserializeStringList(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { arr.optString(it, "") }
        }.getOrDefault(emptyList())
    }

    fun serializeLayout(c: HomepageLayoutConfig): String = serializeLayoutConfig(c)

    fun deserializeLayout(raw: String): HomepageLayoutConfig = deserializeLayoutConfig(raw)

    fun serializePrompts(p: PromptSettings): String = JSONObject().apply {
        put("outreach", p.outreach)
        put("outreachFallback", p.outreachFallback)
        put("spamCheck", p.spamCheck)
        put("spintax", p.spintax)
    }.toString()

    fun deserializePrompts(raw: String): PromptSettings {
        val def = DefaultPrompts.defaults()
        if (raw.isBlank()) return def
        return runCatching {
            val o = JSONObject(raw)
            PromptSettings(
                outreach = o.optString("outreach", def.outreach).ifBlank { def.outreach },
                outreachFallback = o.optString("outreachFallback", def.outreachFallback).ifBlank { def.outreachFallback },
                spamCheck = o.optString("spamCheck", def.spamCheck).ifBlank { def.spamCheck },
                spintax = o.optString("spintax", def.spintax).ifBlank { def.spintax }
            )
        }.getOrDefault(def)
    }

    fun serializeProviders(map: Map<ProviderId, ProviderConfig>): String {
        val root = JSONObject()
        for (pid in ProviderId.entries) {
            val cfg = map[pid] ?: continue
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
            val modelsArr = JSONArray()
            cfg.cachedModels.forEach { m ->
                modelsArr.put(JSONObject().put("id", m.id).put("label", m.label))
            }
            root.put(pid.id, JSONObject().apply {
                put("selectedModel", cfg.selectedModel)
                put("modelsLastFetchedAt", cfg.modelsLastFetchedAt)
                put("keys", keysArr)
                put("cachedModels", modelsArr)
            })
        }
        return root.toString()
    }

    fun deserializeProviders(raw: String): Map<ProviderId, ProviderConfig> {
        val result = ProviderId.entries.associateWith { ProviderConfig(selectedModel = it.defaultModel) }.toMutableMap()
        if (raw.isBlank()) return result
        runCatching {
            val root = JSONObject(raw)
            for (pid in ProviderId.entries) {
                val o = root.optJSONObject(pid.id) ?: continue
                val keysArr = o.optJSONArray("keys") ?: JSONArray()
                val keys = List(keysArr.length()) { i ->
                    val ko = keysArr.getJSONObject(i)
                    ApiKeyEntry(
                        id = ko.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
                        label = ko.optString("label", ""),
                        value = ko.optString("value", ""),
                        enabled = ko.optBoolean("enabled", true),
                        status = runCatching { KeyStatus.valueOf(ko.optString("status", "UNKNOWN")) }.getOrDefault(KeyStatus.UNKNOWN)
                    )
                }
                val modelsArr = o.optJSONArray("cachedModels") ?: JSONArray()
                val models = List(modelsArr.length()) { i ->
                    val mo = modelsArr.getJSONObject(i)
                    ModelOption(mo.optString("id", ""), mo.optString("label", ""))
                }.filter { it.id.isNotBlank() }

                result[pid] = ProviderConfig(
                    keys = keys,
                    selectedModel = o.optString("selectedModel", pid.defaultModel).ifBlank { pid.defaultModel },
                    cachedModels = models,
                    modelsLastFetchedAt = o.optLong("modelsLastFetchedAt", 0L)
                )
            }
        }
        return result
    }

    fun serializeOwnerConfig(c: OwnerModeConfig): String = JSONObject().apply {
        put("enabled", c.enabled)
        put("sendColorHex", c.sendColorHex)
        put("useOwnerQueueInNormalMode", c.useOwnerQueueInNormalMode)
        put("keepSendColorInNormalMode", c.keepSendColorInNormalMode)
        put("ownerQuickAccess", c.ownerQuickAccess)
        put("useMovableSendQueue", c.useMovableSendQueue)
        put("useImportedForMatchingRows", c.useImportedForMatchingRows)
        put("signatures", JSONArray(c.signatures))
        put("rotateSignatures", c.rotateSignatures)
        put("signatureRotationMode", c.signatureRotationMode)
        put("signatureIndex", c.signatureIndex)
    }.toString()

    fun deserializeOwnerConfig(raw: String): OwnerModeConfig {
        if (raw.isBlank()) return OwnerModeConfig()
        return runCatching {
            val o = JSONObject(raw)
            val sigArr = o.optJSONArray("signatures") ?: JSONArray()
            OwnerModeConfig(
                enabled = o.optBoolean("enabled", false),
                sendColorHex = o.optString("sendColorHex", "#D97706"),
                useOwnerQueueInNormalMode = o.optBoolean("useOwnerQueueInNormalMode", false),
                keepSendColorInNormalMode = o.optBoolean("keepSendColorInNormalMode", false),
                ownerQuickAccess = o.optBoolean("ownerQuickAccess", false),
                useMovableSendQueue = o.optBoolean("useMovableSendQueue", false),
                useImportedForMatchingRows = o.optBoolean("useImportedForMatchingRows", false),
                signatures = List(sigArr.length()) { sigArr.optString(it, "") },
                rotateSignatures = o.optBoolean("rotateSignatures", false),
                signatureRotationMode = o.optString("signatureRotationMode", "sequential"),
                signatureIndex = o.optInt("signatureIndex", 0)
            )
        }.getOrDefault(OwnerModeConfig())
    }

    fun serializeSavedBlocks(blocks: List<SavedBlock>): String {
        val arr = JSONArray()
        blocks.forEach { b ->
            arr.put(JSONObject().put("id", b.id).put("name", b.name).put("html", b.html))
        }
        return arr.toString()
    }

    fun deserializeSavedBlocks(raw: String): List<SavedBlock> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                SavedBlock(o.optString("id"), o.optString("name"), o.optString("html"))
            }
        }.getOrDefault(emptyList())
    }

    fun serializeFilterPresets(presets: List<FilterPreset>, db: OutreachDatabase): String {
        val arr = JSONArray()
        presets.forEach { p ->
            arr.put(JSONObject().apply {
                put("id", p.id)
                put("name", p.name)
                put("matchMode", p.matchMode)
                put("rulesJson", db.serializeFilterRules(p.rules))
            })
        }
        return arr.toString()
    }

    fun deserializeFilterPresets(raw: String, db: OutreachDatabase): List<FilterPreset> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                FilterPreset(
                    id = o.optString("id"),
                    name = o.optString("name"),
                    matchMode = o.optString("matchMode", "all"),
                    rules = db.deserializeFilterRules(o.optString("rulesJson", ""))
                )
            }
        }.getOrDefault(emptyList())
    }
}
