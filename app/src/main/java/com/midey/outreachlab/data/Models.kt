package com.midey.outreachlab.data

import androidx.compose.runtime.Immutable
import java.util.UUID

enum class RowState(val dbValue: String) {
    PENDING("pending"),
    PROCESSED("processed"),
    SKIPPED("skipped");

    companion object {
        fun fromDb(raw: String?): RowState =
            entries.firstOrNull { it.dbValue.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

enum class QueueViewFilter {
    ALL,
    ACTIVE_ONLY,
    PROCESSED,
    FAILED
}

enum class QueueOrderMode(val label: String) {
    FILE("File order"),
    COLUMN("Column"),
    DOMAIN("Domain"),
    RANDOM("Random")
}

enum class QueueOrderDir(val label: String) {
    ASC("Asc"),
    DESC("Desc")
}

enum class ProviderId(
    val id: String,
    val label: String,
    val chatUrl: String,
    val modelsUrl: String,
    val defaultModel: String,
    val keyHint: String,
    val freeNote: String
) {
    GEMINI(
        id = "gemini",
        label = "Gemini",
        chatUrl = "https://generativelanguage.googleapis.com/v1beta/models",
        modelsUrl = "https://generativelanguage.googleapis.com/v1beta/models",
        defaultModel = "gemini-2.5-flash",
        keyHint = "AIza…",
        freeNote = "Free tier via Google AI Studio + Google Search grounding."
    ),
    OPENROUTER(
        id = "openrouter",
        label = "OpenRouter",
        chatUrl = "https://openrouter.ai/api/v1/chat/completions",
        modelsUrl = "https://openrouter.ai/api/v1/models",
        defaultModel = "meta-llama/llama-3.3-70b-instruct:free",
        keyHint = "sk-or-v1-…",
        freeNote = "Free ':free' models available — one key, dozens of models."
    ),
    GROQ(
        id = "groq",
        label = "Groq",
        chatUrl = "https://api.groq.com/openai/v1/chat/completions",
        modelsUrl = "https://api.groq.com/openai/v1/models",
        defaultModel = "llama-3.3-70b-versatile",
        keyHint = "gsk_…",
        freeNote = "Generous free tier, very fast inference."
    ),
    MISTRAL(
        id = "mistral",
        label = "Mistral",
        chatUrl = "https://api.mistral.ai/v1/chat/completions",
        modelsUrl = "https://api.mistral.ai/v1/models",
        defaultModel = "mistral-small-latest",
        keyHint = "API key…",
        freeNote = "Free tier available for smaller Mistral models."
    ),
    CEREBRAS(
        id = "cerebras",
        label = "Cerebras",
        chatUrl = "https://api.cerebras.ai/v1/chat/completions",
        modelsUrl = "https://api.cerebras.ai/v1/models",
        defaultModel = "llama-3.3-70b",
        keyHint = "csk-…",
        freeNote = "Free tier, extremely fast inference."
    );

    companion object {
        fun fromId(id: String?): ProviderId =
            entries.firstOrNull { it.id == id } ?: GEMINI
    }
}

enum class KeyStatus(val label: String) {
    UNKNOWN("Untested"),
    ACTIVE("Active"),
    QUOTA("Quota exhausted"),
    INVALID("Invalid"),
    TESTING("Testing…")
}

@Immutable
data class ApiKeyEntry(
    val id: String = UUID.randomUUID().toString(),
    val label: String = "",
    val value: String,
    val enabled: Boolean = true,
    val status: KeyStatus = KeyStatus.UNKNOWN
)

@Immutable
data class ModelOption(
    val id: String,
    val label: String
)

@Immutable
data class ProviderConfig(
    val keys: List<ApiKeyEntry> = emptyList(),
    val selectedModel: String = "",
    val cachedModels: List<ModelOption> = emptyList(),
    val modelsLastFetchedAt: Long = 0L
)

@Immutable
data class OutreachTemplate(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val subject: String,
    val plainTextBody: String,
    val htmlBody: String
)

@Immutable
data class FilterPreset(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val matchMode: String = "all",
    val rules: List<FilterRule> = emptyList()
)

@Immutable
data class LeadRowItem(
    val rowIndex: Int,
    val data: Map<String, String>,
    val state: RowState = RowState.PENDING,
    val validityStatus: String = "unchecked"
)

@Immutable
data class LeadSummary(
    val rowIndex: Int,
    val email: String,
    val state: RowState,
    val validityStatus: String
)

@Immutable
data class CampaignSnapshot(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
    val lastOpenedAt: Long = System.currentTimeMillis(),
    val headers: List<String> = emptyList(),
    val targetEmailHeader: String = "",
    val domainHeader: String = "",
    val filters: List<FilterRule> = emptyList(),
    val filterMatchMode: String = "all",
    val filterStrictMode: Boolean = false,
    val queueOrder: QueueOrderMode = QueueOrderMode.FILE,
    val queueOrderColumn: String = "",
    val queueOrderDir: QueueOrderDir = QueueOrderDir.ASC,
    val queueShuffleSeed: Int = 1,
    val restrictRecipientsToFilter: Boolean = false,
    val queueSearchPersisted: String = "",
    val startFromFilteredQueue: Boolean = true,
    val selectedDomainIdx: Int? = null
)

@Immutable
data class PromptSettings(
    val outreach: String,
    val outreachFallback: String,
    val spamCheck: String,
    val spintax: String
)

@Immutable
data class HomepageLayoutConfig(
    val showGreetingHeader: Boolean = true,
    val greetingDurationSeconds: Int = 120,
    val showWeeklyVictoryCard: Boolean = true,
    val showLifetimeTierFooter: Boolean = true,
    val showAnalyticsBoard: Boolean = false,
    val showAiControls: Boolean = true,
    val showSectionACard: Boolean = true,
    val showUpcomingPreview: Boolean = true,
    val showSendLimitPanel: Boolean = false,
    val showBlockLookupByEmail: Boolean = true,
    val showBlockActiveTemplate: Boolean = true,
    val showBlockSpamLinkHealth: Boolean = true,
    val showBlockSubjectBody: Boolean = true,
    val showBlockColumnTags: Boolean = true,
    val showBlockTestSandbox: Boolean = true,
    val showBlockQueueFilters: Boolean = true,
    val showFilterCommons: Boolean = true,
    val showHtmlModeTabs: Boolean = true,
    val preferVisualHtmlEditor: Boolean = false,
    val showFormattingTools: Boolean = true,
    val showSignaturesSection: Boolean = true,
    val showLiveHtmlPreview: Boolean = true
)

enum class ThemeMode(val id: String, val label: String) {
    SYSTEM("system", "Follow System"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark");

    companion object {
        fun fromId(id: String?): ThemeMode =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: SYSTEM
    }
}

@Immutable
data class AppearanceConfig(
    val presetIndex: Int = 0,
    val customPrimaryHex: String = "",
    val customActionHex: String = "",
    val isDarkMode: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val materialYouEnabled: Boolean = false
)

@Immutable
data class SendLimitConfig(
    val enabled: Boolean = false,
    val limitCount: Int = 50,
    val ringAlarm: Boolean = true,
    val stopAtLimit: Boolean = false,
    val sentInBatch: Int = 0
)

@Immutable
data class AutoBccConfig(
    val unlockedUntilHidden: Boolean = false,
    val unlockedThisSession: Boolean = false,
    val testEnabled: Boolean = false,
    val queueEnabled: Boolean = false,
    val count: Int = 3
) {
    val isVisible: Boolean get() = unlockedUntilHidden || unlockedThisSession
}

@Immutable
data class UpcomingPreviewConfig(
    val enabled: Boolean = false,
    val count: Int = 3,
    val columns: List<String> = emptyList()
)

@Immutable
data class DocMailEntry(
    val email: String,
    val subject: String,
    val body: String,
    val store: String = "",
    val confidence: String = "",
    val flags: String = "",
    val rowState: RowState = RowState.PENDING,
    val importedAt: Long = System.currentTimeMillis()
)

@Immutable
data class OwnerModeConfig(
    val enabled: Boolean = false,
    val sendColorHex: String = "#D97706",
    val useOwnerQueueInNormalMode: Boolean = false,
    val keepSendColorInNormalMode: Boolean = false,
    val ownerQuickAccess: Boolean = false,
    val useMovableSendQueue: Boolean = false,
    val useImportedForMatchingRows: Boolean = false,
    val signatures: List<String> = emptyList(),
    val rotateSignatures: Boolean = false,
    val signatureRotationMode: String = "sequential",
    val signatureIndex: Int = 0
)

@Immutable
data class SavedBlock(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val html: String
)

@Immutable
data class AppToast(
    val id: Long = System.nanoTime(),
    val message: String,
    val isError: Boolean = false
)
