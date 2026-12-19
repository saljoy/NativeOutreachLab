package com.midey.outreachlab.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.datastore.preferences.core.Preferences
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.midey.outreachlab.data.*
import com.midey.outreachlab.utils.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.io.ByteArrayInputStream
import java.util.Calendar
import java.util.Locale
import java.util.UUID
import kotlin.random.Random

enum class ComposerFocusField {
    SUBJECT,
    PLAIN_BODY,
    HTML_CODE,
    VISUAL_HTML
}

@androidx.compose.runtime.Immutable
data class AiSpamSuggestion(
    val subject: String,
    val body: String,
    val previousSubject: String,
    val previousBody: String
)

@androidx.compose.runtime.Immutable
data class WorkspaceUiState(
    val isInitialized: Boolean = false,
    val isLoadingRows: Boolean = false,
    val startupProgress: Float = 0.08f,
    val startupStatusText: String = "Starting Outreach Lab…",
    val isBusyOperation: Boolean = false,
    val busyOperationLabel: String = "",
    val busyOperationFraction: Float? = null,
    val isTestingAiKeys: Boolean = false,
    val aiKeyProgressLabel: String = "",
    val aiKeyProgressFraction: Float? = null,
    val spintaxLoadingField: ComposerFocusField? = null,
    val loadingSpamTerms: Set<String> = emptySet(),
    val spamAiActionLabel: String = "",
    val isPreparingSend: Boolean = false,
    val inRecoveryMode: Boolean = false,
    val isPinUnlocked: Boolean = false,
    val pinGateEnabled: Boolean = true,
    val userPinHash: String = "",
    val biometricEnabled: Boolean = false,
    val disclaimerAccepted: Boolean = false,
    val userName: String = "",
    val showNameModal: Boolean = false,
    val notificationsEnabled: Boolean = true,

    val appearance: AppearanceConfig = AppearanceConfig(),
    val layout: HomepageLayoutConfig = HomepageLayoutConfig(),
    val prompts: PromptSettings = DefaultPrompts.defaults(),

    val templates: List<OutreachTemplate> = emptyList(),
    val activeTemplateId: String = "",
    val rotateSubjects: Boolean = false,
    val rotateBodies: Boolean = false,
    val htmlMode: Boolean = false,
    val sendCounter: Int = 0,
    val dropTwoLetterParts: Boolean = true,

    val normalSignatures: List<String> = emptyList(),
    val normalRotateSignatures: Boolean = false,
    val normalSignatureMode: String = "sequential",
    val normalSignatureIndex: Int = 0,

    val campaigns: List<CampaignSnapshot> = emptyList(),
    val activeCampaign: CampaignSnapshot = CampaignSnapshot(id = "default", name = "Default Campaign"),
    val allRows: List<LeadSummary> = emptyList(),
    val rowByIndex: Map<Int, LeadRowItem> = emptyMap(),
    val queueViewFilter: QueueViewFilter = QueueViewFilter.ALL,
    val jumpToRow: Int? = null,
    val startFromRow: Int? = null,
    val hideContacted: Boolean = false,
    val hideInvalid: Boolean = false,
    val activeQueueIndices: List<Int> = emptyList(),
    val processedFilteredIndices: List<Int> = emptyList(),
    val strictHiddenCount: Int = 0,
    val matchingPendingCount: Int = 0,
    val totalPendingCount: Int = 0,
    val totalProcessedCount: Int = 0,
    val filterPresets: List<FilterPreset> = emptyList(),

    val sendLimit: SendLimitConfig = SendLimitConfig(),
    val autoBcc: AutoBccConfig = AutoBccConfig(),
    val upcomingConfig: UpcomingPreviewConfig = UpcomingPreviewConfig(),

    val dedupeEnabled: Boolean = true,
    val dedupeMatchDomains: Boolean = false,
    val sentEmailHistory: Map<String, Long> = emptyMap(),
    val sentDomainHistory: Map<String, Long> = emptyMap(),
    val validityEnabled: Boolean = false,
    val isCheckingValidity: Boolean = false,
    val validityProgress: String = "",

    val analyticsTimestamps: List<Long> = emptyList(),
    val lifetimeTierCount: Int = 0,

    val activeProvider: ProviderId = ProviderId.GEMINI,
    val providerConfigs: Map<ProviderId, ProviderConfig> = ProviderId.entries.associateWith { ProviderConfig(selectedModel = it.defaultModel) },
    val outreachSenderName: String = "",
    val aiPanelOpen: Boolean = false,
    val aiUseWebSearch: Boolean = true,
    val aiPromptText: String = DefaultPrompts.OUTREACH,
    val aiDraftOutput: String = "",
    val aiLoading: Boolean = false,

    val spamAutoSuggest: Boolean = false,
    val spamCheckAiResult: String = "",
    val spamRewriteSuggestion: AiSpamSuggestion? = null,
    val termSuggestions: Map<String, String> = emptyMap(),
    val spamAiLoading: Boolean = false,

    val testRecipientText: String = "",
    val testSampleRowId: Int = 0,
    val testAutoPaste: Boolean = true,
    val testRandomizePerSend: Boolean = false,
    val testGeneratedChips: List<String> = emptyList(),

    val ownerConfig: OwnerModeConfig = OwnerModeConfig(),
    val ownerEmails: Map<String, DocMailEntry> = emptyMap(),
    val ownerModalOpen: Boolean = false,

    val savedColors: List<String> = emptyList(),
    val savedBlocks: List<SavedBlock> = emptyList(),

    val dragSendUnlocked: Boolean = false,
    val dragOffsetX: Float = 0f,
    val dragOffsetY: Float = 0f,
    val hasCustomDragPos: Boolean = false,
    val dragResetSignal: Int = 0,
    val confettiTrigger: Int = 0,
    val isParsingFile: Boolean = false,
    val parseProgressLabel: String = "",
    val parseProgressFraction: Float = 0f,
    val isDraftUnsynced: Boolean = false,
    val currentToast: AppToast? = null,
    val greetingVisible: Boolean = true,
    val greetingText: String = ""
)

class OutreachViewModel(application: Application) : AndroidViewModel(application) {

    val db = OutreachDatabase(application)
    val repo = SettingsRepository(application)

    private val _state = MutableStateFlow(WorkspaceUiState())
    val state: StateFlow<WorkspaceUiState> = _state.asStateFlow()

    // Responsive composer text fields (kept out of DataStore roundtrips per keystroke)
    val subjectField = MutableStateFlow(TextFieldValue("Quick question, {first_name}"))
    val plainBodyField = MutableStateFlow(TextFieldValue("Hi {first_name},\n\nNoticed {company} — wanted to reach out.\n\nBest"))
    val htmlCodeField = MutableStateFlow(
        TextFieldValue(
            "<div style=\"font-family:system-ui;line-height:1.55\">\n  <h2 style=\"color:#0ea5e9\">Hi {first_name}</h2>\n  <p>Loved what you're doing at <b>{company}</b>.</p>\n</div>"
        )
    )
    var lastFocusedField: ComposerFocusField = ComposerFocusField.PLAIN_BODY

    private var draftSaveJob: Job? = null
    private var queueJob: Job? = null
    private var dragSaveJob: Job? = null
    private var toastJob: Job? = null
    private var validityJob: Job? = null
    private var cancelValidityFlag = false

    // Optional WebView-backed HTML flattener provided by UI
    var webViewHtmlFlattener: (suspend (String) -> String)? = null

    init {
        loadInitialData()
    }

    private fun loadInitialData() {
        viewModelScope.launch(Dispatchers.IO) {
            // Phase 1: Fast preferences + crash recovery check so PIN/Disclaimer/UI appear immediately
            val prefs = repo.dataFlow.first()
            val recoveryNeeded = CrashRecoveryManager.shouldEnterRecoveryMode(getApplication())
            val pinGateEnabled = prefs[SettingsRepository.PIN_GATE_ENABLED] ?: true
            val userPinHash = prefs[SettingsRepository.USER_PIN_HASH] ?: ""
            val biometricEnabled = prefs[SettingsRepository.BIOMETRIC_ENABLED] ?: false
            val disclaimerAccepted = prefs[SettingsRepository.DISCLAIMER_ACCEPTED] ?: false
            val userName = prefs[SettingsRepository.USER_NAME] ?: ""
            val nameDismissed = prefs[SettingsRepository.NAME_DIALOG_DISMISSED] ?: false
            val notifications = prefs[SettingsRepository.NOTIFICATIONS_ENABLED] ?: true

            val dragOffsetX = prefs[SettingsRepository.DRAG_OFFSET_X] ?: 0f
            val dragOffsetY = prefs[SettingsRepository.DRAG_OFFSET_Y] ?: 0f
            val hasCustomDragPos = prefs[SettingsRepository.HAS_CUSTOM_DRAG_POS] ?: false

            val legacyDark = prefs[SettingsRepository.DARK_MODE]
            val themeMode = when (val raw = prefs[SettingsRepository.THEME_MODE]) {
                null -> when (legacyDark) {
                    true -> ThemeMode.DARK
                    false -> ThemeMode.LIGHT
                    null -> ThemeMode.SYSTEM
                }
                else -> ThemeMode.fromId(raw)
            }
            val appearance = AppearanceConfig(
                presetIndex = prefs[SettingsRepository.ACCENT_PRESET_INDEX] ?: 0,
                customPrimaryHex = prefs[SettingsRepository.CUSTOM_PRIMARY_HEX] ?: "",
                customActionHex = prefs[SettingsRepository.CUSTOM_ACTION_HEX] ?: "",
                isDarkMode = legacyDark ?: false,
                themeMode = themeMode,
                materialYouEnabled = prefs[SettingsRepository.MATERIAL_YOU] ?: false
            )
            val layout = repo.deserializeLayout(prefs[SettingsRepository.LAYOUT_JSON] ?: "")
            val prompts = repo.deserializePrompts(prefs[SettingsRepository.PROMPTS_JSON] ?: "")
            val templates = repo.deserializeTemplates(prefs[SettingsRepository.TEMPLATES_JSON] ?: "")
            val activeTemplateId = prefs[SettingsRepository.ACTIVE_TEMPLATE_ID] ?: templates.firstOrNull()?.id.orEmpty()
            val htmlMode = prefs[SettingsRepository.HTML_MODE] ?: false
            val rotateSubjects = prefs[SettingsRepository.ROTATE_SUBJECTS] ?: false
            val rotateBodies = prefs[SettingsRepository.ROTATE_BODIES] ?: false
            val sendCounter = repo.getFastInt(SettingsRepository.FAST_SEND_COUNTER, prefs[SettingsRepository.SEND_COUNTER] ?: 0)
            val dropTwo = prefs[SettingsRepository.DROP_TWO_LETTER_PARTS] ?: true

            val subjDraft = repo.getFastString(
                SettingsRepository.FAST_SUBJECT_DRAFT,
                prefs[SettingsRepository.SUBJECT_DRAFT] ?: templates.firstOrNull { it.id == activeTemplateId }?.subject ?: "Quick question, {first_name}"
            )
            val bodyDraft = repo.getFastString(
                SettingsRepository.FAST_BODY_DRAFT,
                prefs[SettingsRepository.BODY_DRAFT] ?: templates.firstOrNull { it.id == activeTemplateId }?.plainTextBody ?: "Hi {first_name},\n\nNoticed {company} — wanted to reach out."
            )
            val htmlDraft = repo.getFastString(
                SettingsRepository.FAST_HTML_DRAFT,
                prefs[SettingsRepository.HTML_DRAFT] ?: templates.firstOrNull { it.id == activeTemplateId }?.htmlBody ?: "<div style=\"font-family:system-ui;line-height:1.55\">\n  <p>Hi {first_name},</p>\n  <p>Wanted to reach out about <b>{company}</b>.</p>\n</div>"
            )

            subjectField.value = TextFieldValue(subjDraft, TextRange(subjDraft.length))
            plainBodyField.value = TextFieldValue(bodyDraft, TextRange(bodyDraft.length))
            htmlCodeField.value = TextFieldValue(htmlDraft, TextRange(htmlDraft.length))

            val activeProv = ProviderId.fromId(prefs[SettingsRepository.ACTIVE_PROVIDER])
            val provConfigs = repo.deserializeProviders(prefs[SettingsRepository.PROVIDERS_JSON] ?: "")
            val ownerCfg = repo.deserializeOwnerConfig(prefs[SettingsRepository.OWNER_CONFIG_JSON] ?: "")

            val sendLimit = SendLimitConfig(
                enabled = prefs[SettingsRepository.SEND_LIMIT_ENABLED] ?: false,
                limitCount = prefs[SettingsRepository.SEND_LIMIT_COUNT] ?: 50,
                ringAlarm = prefs[SettingsRepository.SEND_LIMIT_ALARM] ?: true,
                stopAtLimit = prefs[SettingsRepository.SEND_LIMIT_STOP] ?: false,
                sentInBatch = repo.getFastInt(SettingsRepository.FAST_SEND_LIMIT_SENT, prefs[SettingsRepository.SEND_LIMIT_SENT] ?: 0)
            )
            val autoBcc = AutoBccConfig(
                unlockedUntilHidden = prefs[SettingsRepository.BCC_UNLOCKED_PERSISTENT] ?: false,
                testEnabled = prefs[SettingsRepository.BCC_TEST_ENABLED] ?: false,
                queueEnabled = prefs[SettingsRepository.BCC_QUEUE_ENABLED] ?: false,
                count = prefs[SettingsRepository.BCC_COUNT] ?: 3
            )
            val upcomingCfg = UpcomingPreviewConfig(
                enabled = prefs[SettingsRepository.UPCOMING_ENABLED] ?: false,
                count = (prefs[SettingsRepository.UPCOMING_COUNT] ?: 3).coerceAtLeast(2),
                columns = repo.deserializeStringList(prefs[SettingsRepository.UPCOMING_COLUMNS_JSON] ?: "")
            )

            val savedActiveCampId = prefs[SettingsRepository.ACTIVE_CAMPAIGN_ID] ?: "default"
            val shellState = WorkspaceUiState(
                isInitialized = true,
                isLoadingRows = true,
                startupProgress = 0.25f,
                startupStatusText = "Loading campaigns & analytics…",
                inRecoveryMode = recoveryNeeded,
                isPinUnlocked = !(pinGateEnabled || biometricEnabled),
                pinGateEnabled = pinGateEnabled,
                userPinHash = userPinHash,
                biometricEnabled = biometricEnabled,
                disclaimerAccepted = disclaimerAccepted,
                userName = userName,
                showNameModal = userName.isBlank() && !nameDismissed,
                notificationsEnabled = notifications,
                appearance = appearance,
                layout = layout,
                prompts = prompts,
                templates = templates,
                activeTemplateId = activeTemplateId,
                rotateSubjects = rotateSubjects,
                rotateBodies = rotateBodies,
                htmlMode = htmlMode,
                sendCounter = sendCounter,
                dropTwoLetterParts = dropTwo,
                normalSignatures = repo.deserializeStringList(prefs[SettingsRepository.NORMAL_SIGNATURES_JSON] ?: ""),
                normalRotateSignatures = prefs[SettingsRepository.NORMAL_ROTATE_SIGS] ?: false,
                normalSignatureMode = prefs[SettingsRepository.NORMAL_SIG_MODE] ?: "sequential",
                normalSignatureIndex = repo.getFastInt(SettingsRepository.FAST_NORMAL_SIG_INDEX, prefs[SettingsRepository.NORMAL_SIG_INDEX] ?: 0),
                hideContacted = prefs[SettingsRepository.HIDE_CONTACTED] ?: false,
                hideInvalid = prefs[SettingsRepository.HIDE_INVALID] ?: false,
                filterPresets = repo.deserializeFilterPresets(prefs[SettingsRepository.FILTER_PRESETS_JSON] ?: "", db),
                sendLimit = sendLimit,
                autoBcc = autoBcc,
                upcomingConfig = upcomingCfg,
                dedupeEnabled = prefs[SettingsRepository.DEDUPE_ENABLED] ?: true,
                dedupeMatchDomains = prefs[SettingsRepository.DEDUPE_MATCH_DOMAINS] ?: false,
                validityEnabled = prefs[SettingsRepository.VALIDITY_ENABLED] ?: false,
                lifetimeTierCount = maxOf(
                    prefs[SettingsRepository.LIFETIME_TIER_COUNT] ?: 0,
                    repo.getFastInt(SettingsRepository.FAST_LIFETIME_TIER_COUNT, 0)
                ),
                activeProvider = activeProv,
                providerConfigs = provConfigs,
                outreachSenderName = prefs[SettingsRepository.OUTREACH_SENDER_NAME] ?: userName,
                aiUseWebSearch = activeProv == ProviderId.GEMINI,
                aiPromptText = if (activeProv == ProviderId.GEMINI) prompts.outreach else prompts.outreachFallback,
                spamAutoSuggest = prefs[SettingsRepository.SPAM_AUTO_SUGGEST] ?: false,
                testRecipientText = prefs[SettingsRepository.TEST_RECIPIENT] ?: "",
                testSampleRowId = prefs[SettingsRepository.TEST_SAMPLE_ROW] ?: 0,
                testAutoPaste = prefs[SettingsRepository.TEST_AUTO_PASTE] ?: true,
                testRandomizePerSend = prefs[SettingsRepository.TEST_RANDOMIZE_PER_SEND] ?: false,
                ownerConfig = ownerCfg,
                savedColors = repo.deserializeStringList(prefs[SettingsRepository.SAVED_COLORS_JSON] ?: ""),
                savedBlocks = repo.deserializeSavedBlocks(prefs[SettingsRepository.SAVED_BLOCKS_JSON] ?: ""),
                dragOffsetX = dragOffsetX,
                dragOffsetY = dragOffsetY,
                hasCustomDragPos = hasCustomDragPos,
                greetingVisible = layout.showGreetingHeader,
                greetingText = GreetingsProvider.pickGreeting(userName)
            )
            _state.value = shellState

            // Phase 2: Parallel SQLite hydration so campaigns/leads/history load quickly without blocking first frame
            coroutineScope {
                val campaignsDeferred = async {
                    var campaigns = db.getAllCampaigns()
                    if (campaigns.isEmpty()) {
                        val def = CampaignSnapshot(id = "default", name = "Default Campaign")
                        db.upsertCampaign(def)
                        campaigns = listOf(def)
                    }
                    campaigns
                }
                val sentDeferred = async { db.loadSentHistory() }
                val analyticsDeferred = async { db.loadAnalyticsEvents() }
                val ownerEmailsDeferred = async { db.loadOwnerEmails() }

                val campaigns = campaignsDeferred.await()
                val activeCamp = campaigns.firstOrNull { it.id == savedActiveCampId } ?: campaigns.first()
                _state.update {
                    it.copy(
                        startupProgress = 0.55f,
                        startupStatusText = "Loading leads for ${activeCamp.name}…"
                    )
                }
                val rows = db.loadCampaignRowsLight(activeCamp.id)
                _state.update {
                    it.copy(
                        startupProgress = 0.78f,
                        startupStatusText = "Hydrating contact history (${rows.size} leads)…"
                    )
                }
                val (sentEmails, sentDomains) = sentDeferred.await()
                val analytics = analyticsDeferred.await()
                val ownerEmails = ownerEmailsDeferred.await()

                _state.update { cur ->
                    cur.copy(
                        startupProgress = 0.90f,
                        startupStatusText = "Preparing active queue…",
                        campaigns = campaigns,
                        activeCampaign = activeCamp,
                        allRows = rows,
                        rowByIndex = emptyMap(),
                        sentEmailHistory = sentEmails,
                        sentDomainHistory = sentDomains,
                        analyticsTimestamps = analytics,
                        lifetimeTierCount = maxOf(cur.lifetimeTierCount, analytics.size),
                        ownerEmails = ownerEmails
                    )
                }
            }
            recomputeQueue()
            _state.update {
                it.copy(
                    isLoadingRows = false,
                    startupProgress = 1.0f,
                    startupStatusText = "Workspace ready"
                )
            }
            autoRefreshModelsIfStale(activeProv)
        }
    }

    private fun startBusy(label: String, fraction: Float? = null) {
        _state.update {
            it.copy(
                isBusyOperation = true,
                busyOperationLabel = label,
                busyOperationFraction = fraction
            )
        }
    }

    private fun endBusy() {
        _state.update {
            it.copy(
                isBusyOperation = false,
                busyOperationLabel = "",
                busyOperationFraction = null
            )
        }
    }

    // ---------- Toast & Notifications ----------

    fun showToast(message: String, isError: Boolean = false) {
        if (!_state.value.notificationsEnabled && !isError) return
        val toast = AppToast(message = message, isError = isError)
        _state.update { it.copy(currentToast = toast) }
        toastJob?.cancel()
        toastJob = viewModelScope.launch {
            delay(3200L)
            _state.update { if (it.currentToast?.id == toast.id) it.copy(currentToast = null) else it }
        }
    }

    fun dismissToast() = _state.update { it.copy(currentToast = null) }

    fun setNotificationsEnabled(enabled: Boolean) {
        _state.update { it.copy(notificationsEnabled = enabled) }
        viewModelScope.launch { repo.edit { it[SettingsRepository.NOTIFICATIONS_ENABLED] = enabled } }
    }

    // ---------- Security, Recovery & Profile ----------

    fun unlockSession() = _state.update { it.copy(isPinUnlocked = true) }

    fun verifyEnteredPin(pin: String): Boolean = SecretCodes.verifyPin(pin, _state.value.userPinHash)

    fun acceptDisclaimer() {
        _state.update { it.copy(disclaimerAccepted = true) }
        viewModelScope.launch { repo.edit { it[SettingsRepository.DISCLAIMER_ACCEPTED] = true } }
    }

    fun clearRecoveryAndContinue() {
        CrashRecoveryManager.markHealthyStartup(getApplication())
        _state.update { it.copy(inRecoveryMode = false) }
    }

    fun resetTransientUiRecovery() {
        _state.update {
            it.copy(
                dragSendUnlocked = false,
                dragOffsetX = 0f,
                dragOffsetY = 0f,
                hasCustomDragPos = false,
                dragResetSignal = it.dragResetSignal + 1,
                jumpToRow = null,
                startFromRow = null,
                aiPanelOpen = false,
                ownerModalOpen = false
            )
        }
        viewModelScope.launch {
            repo.edit {
                it[SettingsRepository.HAS_CUSTOM_DRAG_POS] = false
                it[SettingsRepository.DRAG_OFFSET_X] = 0f
                it[SettingsRepository.DRAG_OFFSET_Y] = 0f
            }
        }
        recomputeQueue()
        showToast("Transient UI state reset")
    }

    fun updateSecurityPin(newPin: String, pinEnabled: Boolean, biometricEnabled: Boolean) {
        val clean = newPin.trim()
        val updatedHash = if (clean.isNotEmpty()) SecretCodes.hashPin(clean) else _state.value.userPinHash
        _state.update {
            it.copy(
                userPinHash = updatedHash,
                pinGateEnabled = pinEnabled,
                biometricEnabled = biometricEnabled
            )
        }
        viewModelScope.launch {
            repo.edit {
                if (clean.isNotEmpty()) {
                    it[SettingsRepository.USER_PIN_HASH] = updatedHash
                }
                it[SettingsRepository.PIN_GATE_ENABLED] = pinEnabled
                it[SettingsRepository.BIOMETRIC_ENABLED] = biometricEnabled
            }
        }
        showToast("Security settings saved")
    }

    fun saveUserName(name: String) {
        val clean = name.trim()
        _state.update {
            it.copy(
                userName = clean,
                showNameModal = false,
                outreachSenderName = it.outreachSenderName.ifBlank { clean },
                greetingText = GreetingsProvider.pickGreeting(clean)
            )
        }
        viewModelScope.launch {
            repo.edit {
                it[SettingsRepository.USER_NAME] = clean
                it[SettingsRepository.NAME_DIALOG_DISMISSED] = true
            }
        }
    }

    fun dismissNameModal() {
        _state.update { it.copy(showNameModal = false) }
        viewModelScope.launch { repo.edit { it[SettingsRepository.NAME_DIALOG_DISMISSED] = true } }
    }

    fun dismissGreetingBanner() = _state.update { it.copy(greetingVisible = false) }

    // ---------- Theme, Appearance & Layout ----------

    fun toggleDarkMode(currentlyDark: Boolean = _state.value.appearance.isDarkMode) {
        val nextDark = !currentlyDark
        val nextMode = if (nextDark) ThemeMode.DARK else ThemeMode.LIGHT
        setThemeMode(nextMode)
    }

    fun setThemeMode(mode: ThemeMode) {
        val resolvedFlag = when (mode) {
            ThemeMode.DARK -> true
            ThemeMode.LIGHT -> false
            ThemeMode.SYSTEM -> _state.value.appearance.isDarkMode
        }
        _state.update {
            it.copy(
                appearance = it.appearance.copy(
                    themeMode = mode,
                    isDarkMode = resolvedFlag
                )
            )
        }
        viewModelScope.launch {
            repo.edit {
                it[SettingsRepository.THEME_MODE] = mode.id
                if (mode != ThemeMode.SYSTEM) {
                    it[SettingsRepository.DARK_MODE] = (mode == ThemeMode.DARK)
                }
            }
        }
    }

    fun setMaterialYouEnabled(enabled: Boolean) {
        _state.update {
            it.copy(
                appearance = it.appearance.copy(
                    materialYouEnabled = enabled,
                    customPrimaryHex = if (enabled) "" else it.appearance.customPrimaryHex,
                    customActionHex = if (enabled) "" else it.appearance.customActionHex
                )
            )
        }
        viewModelScope.launch {
            repo.edit {
                it[SettingsRepository.MATERIAL_YOU] = enabled
                if (enabled) {
                    it[SettingsRepository.CUSTOM_PRIMARY_HEX] = ""
                    it[SettingsRepository.CUSTOM_ACTION_HEX] = ""
                }
            }
        }
    }

    fun setAccentPreset(index: Int) {
        _state.update {
            it.copy(
                appearance = it.appearance.copy(
                    presetIndex = index,
                    customPrimaryHex = "",
                    customActionHex = "",
                    materialYouEnabled = false
                )
            )
        }
        viewModelScope.launch {
            repo.edit {
                it[SettingsRepository.ACCENT_PRESET_INDEX] = index
                it[SettingsRepository.CUSTOM_PRIMARY_HEX] = ""
                it[SettingsRepository.CUSTOM_ACTION_HEX] = ""
                it[SettingsRepository.MATERIAL_YOU] = false
            }
        }
    }

    fun setCustomAccents(primaryHex: String, actionHex: String) {
        _state.update {
            it.copy(
                appearance = it.appearance.copy(
                    customPrimaryHex = primaryHex,
                    customActionHex = actionHex,
                    materialYouEnabled = false
                )
            )
        }
        viewModelScope.launch {
            repo.edit {
                it[SettingsRepository.CUSTOM_PRIMARY_HEX] = primaryHex
                it[SettingsRepository.CUSTOM_ACTION_HEX] = actionHex
                it[SettingsRepository.MATERIAL_YOU] = false
            }
        }
    }

    fun updateLayoutConfig(newConfig: HomepageLayoutConfig) {
        _state.update { it.copy(layout = newConfig, greetingVisible = newConfig.showGreetingHeader) }
        viewModelScope.launch { repo.edit { it[SettingsRepository.LAYOUT_JSON] = repo.serializeLayout(newConfig) } }
    }

    fun toggleDragSendUnlocked() {
        val next = !_state.value.dragSendUnlocked
        _state.update { it.copy(dragSendUnlocked = next) }
        val msg = when {
            next -> "Floating Send/Skip unlocked — drag anywhere"
            _state.value.hasCustomDragPos -> "Send/Skip locked at custom position (double-tap theme or tap Reset to restore)"
            else -> "Send/Skip locked inline"
        }
        showToast(msg)
    }

    fun saveDragPosition(x: Float, y: Float) {
        _state.update { it.copy(dragOffsetX = x, dragOffsetY = y, hasCustomDragPos = true) }
        dragSaveJob?.cancel()
        dragSaveJob = viewModelScope.launch {
            delay(180L)
            repo.edit {
                it[SettingsRepository.DRAG_OFFSET_X] = x
                it[SettingsRepository.DRAG_OFFSET_Y] = y
                it[SettingsRepository.HAS_CUSTOM_DRAG_POS] = true
            }
        }
    }

    fun resetDragPosition() {
        dragSaveJob?.cancel()
        _state.update {
            it.copy(
                dragSendUnlocked = false,
                dragOffsetX = 0f,
                dragOffsetY = 0f,
                hasCustomDragPos = false,
                dragResetSignal = it.dragResetSignal + 1
            )
        }
        viewModelScope.launch {
            repo.edit {
                it[SettingsRepository.HAS_CUSTOM_DRAG_POS] = false
                it[SettingsRepository.DRAG_OFFSET_X] = 0f
                it[SettingsRepository.DRAG_OFFSET_Y] = 0f
            }
        }
        showToast("Floating Send/Skip reset inline")
    }

    // ---------- Composer & Templates ----------

    fun onSubjectChange(tfv: TextFieldValue) {
        subjectField.value = tfv
        markDraftDirtyAndSave(SettingsRepository.FAST_SUBJECT_DRAFT, tfv.text)
    }

    fun onPlainBodyChange(tfv: TextFieldValue) {
        plainBodyField.value = tfv
        markDraftDirtyAndSave(SettingsRepository.FAST_BODY_DRAFT, tfv.text)
    }

    fun onHtmlCodeChange(tfv: TextFieldValue) {
        htmlCodeField.value = tfv
        markDraftDirtyAndSave(SettingsRepository.FAST_HTML_DRAFT, tfv.text)
    }

    fun onVisualHtmlChange(newHtml: String) {
        htmlCodeField.value = TextFieldValue(newHtml, TextRange(newHtml.length))
        markDraftDirtyAndSave(SettingsRepository.FAST_HTML_DRAFT, newHtml)
    }

    private fun markDraftDirtyAndSave(fastKey: String, value: String) {
        val activeT = _state.value.templates.firstOrNull { it.id == _state.value.activeTemplateId }
        val dirty = activeT != null && (
            subjectField.value.text != activeT.subject ||
                plainBodyField.value.text != activeT.plainTextBody ||
                htmlCodeField.value.text != activeT.htmlBody
            )
        if (_state.value.isDraftUnsynced != dirty) {
            _state.update { it.copy(isDraftUnsynced = dirty) }
        }
        draftSaveJob?.cancel()
        draftSaveJob = viewModelScope.launch {
            delay(300L)
            repo.putFastString(fastKey, value)
        }
    }

    fun insertTokenAtCursor(token: String) {
        when (lastFocusedField) {
            ComposerFocusField.SUBJECT -> {
                val cur = subjectField.value
                val start = cur.selection.min.coerceIn(0, cur.text.length)
                val end = cur.selection.max.coerceIn(0, cur.text.length)
                val updated = cur.text.substring(0, start) + token + cur.text.substring(end)
                onSubjectChange(TextFieldValue(updated, TextRange(start + token.length)))
            }
            ComposerFocusField.HTML_CODE, ComposerFocusField.VISUAL_HTML -> {
                val cur = htmlCodeField.value
                val start = cur.selection.min.coerceIn(0, cur.text.length)
                val end = cur.selection.max.coerceIn(0, cur.text.length)
                val updated = cur.text.substring(0, start) + token + cur.text.substring(end)
                onHtmlCodeChange(TextFieldValue(updated, TextRange(start + token.length)))
            }
            ComposerFocusField.PLAIN_BODY -> {
                val cur = plainBodyField.value
                val start = cur.selection.min.coerceIn(0, cur.text.length)
                val end = cur.selection.max.coerceIn(0, cur.text.length)
                val updated = cur.text.substring(0, start) + token + cur.text.substring(end)
                onPlainBodyChange(TextFieldValue(updated, TextRange(start + token.length)))
            }
        }
    }

    fun syncDraftToActiveTemplate() {
        val st = _state.value
        val activeId = st.activeTemplateId
        if (activeId.isBlank()) {
            createTemplateFromDraft("Template ${st.templates.size + 1}")
            return
        }
        val updated = st.templates.map {
            if (it.id == activeId) it.copy(
                subject = subjectField.value.text,
                plainTextBody = plainBodyField.value.text,
                htmlBody = htmlCodeField.value.text
            ) else it
        }
        _state.update { it.copy(templates = updated, isDraftUnsynced = false) }
        repo.putFastString(SettingsRepository.FAST_SUBJECT_DRAFT, subjectField.value.text)
        repo.putFastString(SettingsRepository.FAST_BODY_DRAFT, plainBodyField.value.text)
        repo.putFastString(SettingsRepository.FAST_HTML_DRAFT, htmlCodeField.value.text)
        viewModelScope.launch {
            repo.edit {
                it[SettingsRepository.TEMPLATES_JSON] = repo.serializeTemplates(updated)
            }
        }
        showToast("Template synced")
    }

    fun createTemplateFromDraft(name: String) {
        val clean = name.trim().ifEmpty { "Template ${_state.value.templates.size + 1}" }
        val newT = OutreachTemplate(
            name = clean,
            subject = subjectField.value.text,
            plainTextBody = plainBodyField.value.text,
            htmlBody = htmlCodeField.value.text
        )
        val updated = _state.value.templates + newT
        _state.update { it.copy(templates = updated, activeTemplateId = newT.id, isDraftUnsynced = false) }
        viewModelScope.launch {
            repo.edit {
                it[SettingsRepository.TEMPLATES_JSON] = repo.serializeTemplates(updated)
                it[SettingsRepository.ACTIVE_TEMPLATE_ID] = newT.id
            }
        }
        showToast("Saved template \"$clean\"")
    }

    fun selectTemplate(templateId: String) {
        val target = _state.value.templates.firstOrNull { it.id == templateId } ?: return
        subjectField.value = TextFieldValue(target.subject, TextRange(target.subject.length))
        plainBodyField.value = TextFieldValue(target.plainTextBody, TextRange(target.plainTextBody.length))
        htmlCodeField.value = TextFieldValue(target.htmlBody, TextRange(target.htmlBody.length))
        _state.update { it.copy(activeTemplateId = templateId, isDraftUnsynced = false) }
        repo.putFastString(SettingsRepository.FAST_SUBJECT_DRAFT, target.subject)
        repo.putFastString(SettingsRepository.FAST_BODY_DRAFT, target.plainTextBody)
        repo.putFastString(SettingsRepository.FAST_HTML_DRAFT, target.htmlBody)
        viewModelScope.launch {
            repo.edit {
                it[SettingsRepository.ACTIVE_TEMPLATE_ID] = templateId
            }
        }
    }

    fun updateTemplateInLibrary(updatedTemplate: OutreachTemplate) {
        val updated = _state.value.templates.map { if (it.id == updatedTemplate.id) updatedTemplate else it }
        _state.update { it.copy(templates = updated) }
        if (updatedTemplate.id == _state.value.activeTemplateId) {
            subjectField.value = TextFieldValue(updatedTemplate.subject)
            plainBodyField.value = TextFieldValue(updatedTemplate.plainTextBody)
            htmlCodeField.value = TextFieldValue(updatedTemplate.htmlBody)
            repo.putFastString(SettingsRepository.FAST_SUBJECT_DRAFT, updatedTemplate.subject)
            repo.putFastString(SettingsRepository.FAST_BODY_DRAFT, updatedTemplate.plainTextBody)
            repo.putFastString(SettingsRepository.FAST_HTML_DRAFT, updatedTemplate.htmlBody)
            _state.update { it.copy(isDraftUnsynced = false) }
        }
        viewModelScope.launch { repo.edit { it[SettingsRepository.TEMPLATES_JSON] = repo.serializeTemplates(updated) } }
    }

    fun deleteTemplate(templateId: String) {
        val updated = _state.value.templates.filterNot { it.id == templateId }
        val nextActive = if (_state.value.activeTemplateId == templateId) updated.firstOrNull()?.id.orEmpty() else _state.value.activeTemplateId
        _state.update { it.copy(templates = updated, activeTemplateId = nextActive) }
        viewModelScope.launch {
            repo.edit {
                it[SettingsRepository.TEMPLATES_JSON] = repo.serializeTemplates(updated)
                it[SettingsRepository.ACTIVE_TEMPLATE_ID] = nextActive
            }
        }
    }

    fun setHtmlMode(enabled: Boolean) {
        _state.update { it.copy(htmlMode = enabled) }
        viewModelScope.launch { repo.edit { it[SettingsRepository.HTML_MODE] = enabled } }
    }

    fun setRotateSubjects(enabled: Boolean) {
        _state.update { it.copy(rotateSubjects = enabled) }
        viewModelScope.launch { repo.edit { it[SettingsRepository.ROTATE_SUBJECTS] = enabled } }
    }

    fun setRotateBodies(enabled: Boolean) {
        _state.update { it.copy(rotateBodies = enabled) }
        viewModelScope.launch { repo.edit { it[SettingsRepository.ROTATE_BODIES] = enabled } }
    }

    fun setDropTwoLetterParts(enabled: Boolean) {
        _state.update { it.copy(dropTwoLetterParts = enabled) }
        viewModelScope.launch { repo.edit { it[SettingsRepository.DROP_TWO_LETTER_PARTS] = enabled } }
    }

    fun updateNormalSignatures(sigs: List<String>, rotate: Boolean, mode: String) {
        _state.update {
            it.copy(normalSignatures = sigs, normalRotateSignatures = rotate, normalSignatureMode = mode)
        }
        viewModelScope.launch {
            repo.edit {
                it[SettingsRepository.NORMAL_SIGNATURES_JSON] = repo.serializeStringList(sigs)
                it[SettingsRepository.NORMAL_ROTATE_SIGS] = rotate
                it[SettingsRepository.NORMAL_SIG_MODE] = mode
            }
        }
    }

    // ---------- Campaigns & Ingestion (500k+ SQLite) ----------

    fun ingestFileUri(uri: Uri, fileName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            _state.update { it.copy(isParsingFile = true, parseProgressLabel = "Opening $fileName…", parseProgressFraction = 0.05f) }
            try {
                val context = getApplication<Application>()
                val isExcel = fileName.endsWith(".xlsx", true) || fileName.endsWith(".xls", true)
                val campId = _state.value.activeCampaign.id

                val parsedHeaders: List<String>
                val totalCount: Int

                if (isExcel) {
                    _state.update { it.copy(parseProgressLabel = "Parsing Excel workbook…", parseProgressFraction = 0.25f) }
                    val table = context.contentResolver.openInputStream(uri)?.use { SpreadsheetParser.parseXlsxStream(it) }
                        ?: throw Exception("Unable to open file")
                    parsedHeaders = table.headers
                    val emailH = autoDetectEmailHeader(parsedHeaders)
                    val domainH = autoDetectDomainHeader(parsedHeaders, emailH)
                    _state.update { it.copy(parseProgressLabel = "Saving ${table.rows.size} rows to local DB…", parseProgressFraction = 0.6f) }
                    db.replaceCampaignRows(campId, parsedHeaders, table.rows, emailH, domainH) { done, tot ->
                        if (tot > 0) {
                            _state.update { it.copy(parseProgressFraction = 0.6f + 0.38f * (done.toFloat() / tot)) }
                        }
                    }
                    totalCount = table.rows.size
                    saveIngestedCampaignMetadata(parsedHeaders, emailH, domainH)
                } else {
                    var detectedHeaders: List<String> = emptyList()
                    var detectedEmailH = ""
                    var detectedDomainH = ""
                    var rowCursor = 0
                    db.clearCampaignRows(campId)
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        SpreadsheetParser.parseCsvStream(stream) { hdrs, batch, totalSoFar ->
                            if (detectedHeaders.isEmpty()) {
                                detectedHeaders = hdrs
                                detectedEmailH = autoDetectEmailHeader(hdrs)
                                detectedDomainH = autoDetectDomainHeader(hdrs, detectedEmailH)
                            }
                            db.insertRowBatch(campId, hdrs, rowCursor, batch, detectedEmailH, detectedDomainH)
                            rowCursor += batch.size
                            _state.update {
                                it.copy(
                                    parseProgressLabel = "Indexed $totalSoFar rows…",
                                    parseProgressFraction = 0.2f + 0.75f * (1f - 1f / (1f + totalSoFar / 10000f))
                                )
                            }
                        }
                    } ?: throw Exception("Unable to open file")
                    parsedHeaders = detectedHeaders
                    totalCount = rowCursor
                    saveIngestedCampaignMetadata(parsedHeaders, detectedEmailH, detectedDomainH)
                }

                val loaded = db.loadCampaignRowsLight(campId)
                val updatedCampaign = _state.value.activeCampaign.copy(
                    filters = emptyList(),
                    filterStrictMode = false,
                    queueSearchPersisted = ""
                )
                db.upsertCampaign(updatedCampaign)
                _state.update {
                    it.copy(
                        activeCampaign = updatedCampaign,
                        allRows = loaded,
                        rowByIndex = emptyMap(),
                        jumpToRow = null,
                        startFromRow = null,
                        hideContacted = false,
                        hideInvalid = false,
                        isParsingFile = false,
                        parseProgressFraction = 1f
                    )
                }
                recomputeQueue()
                withContext(Dispatchers.Main) {
                    showToast("Loaded $totalCount leads from $fileName")
                }
            } catch (t: Throwable) {
                _state.update { it.copy(isParsingFile = false) }
                withContext(Dispatchers.Main) {
                    showToast("Import failed: ${t.message ?: t::class.simpleName}", isError = true)
                }
            }
        }
    }

    fun ingestPastedEmails(rawText: String) {
        viewModelScope.launch {
            _state.update { it.copy(isParsingFile = true, parseProgressLabel = "Parsing pasted emails…", parseProgressFraction = 0.25f) }
            try {
                val table = withContext(Dispatchers.Default) { SpreadsheetParser.parsePastedEmails(rawText) }
                if (table.rows.isEmpty()) {
                    _state.update { it.copy(isParsingFile = false) }
                    showToast("No valid emails found in pasted text", isError = true)
                    return@launch
                }
                _state.update { it.copy(parseProgressLabel = "Saving ${table.rows.size} leads to DB…", parseProgressFraction = 0.7f) }
                val campId = _state.value.activeCampaign.id
                db.replaceCampaignRows(campId, table.headers, table.rows, "email", "")
                saveIngestedCampaignMetadata(table.headers, "email", "")
                val loaded = db.loadCampaignRowsLight(campId)
                val updatedCampaign = _state.value.activeCampaign.copy(
                    filters = emptyList(),
                    filterStrictMode = false,
                    queueSearchPersisted = ""
                )
                db.upsertCampaign(updatedCampaign)
                _state.update {
                    it.copy(
                        activeCampaign = updatedCampaign,
                        allRows = loaded,
                        rowByIndex = emptyMap(),
                        jumpToRow = null,
                        startFromRow = null,
                        hideContacted = false,
                        hideInvalid = false,
                        isParsingFile = false,
                        parseProgressFraction = 1f
                    )
                }
                recomputeQueue()
                showToast("Imported ${table.rows.size} pasted emails")
            } catch (t: Throwable) {
                _state.update { it.copy(isParsingFile = false) }
                showToast("Paste import failed: ${t.message ?: t::class.simpleName}", isError = true)
            }
        }
    }

    private suspend fun saveIngestedCampaignMetadata(headers: List<String>, emailH: String, domainH: String) {
        val updated = _state.value.activeCampaign.copy(
            headers = headers,
            targetEmailHeader = emailH,
            domainHeader = domainH,
            lastOpenedAt = System.currentTimeMillis()
        )
        db.upsertCampaign(updated)
        val allCamps = db.getAllCampaigns()
        _state.update { it.copy(activeCampaign = updated, campaigns = allCamps) }
    }

    private fun autoDetectEmailHeader(headers: List<String>): String {
        return headers.firstOrNull { it.equals("email", true) }
            ?: headers.firstOrNull { it.contains("email", true) }
            ?: headers.firstOrNull { it.contains("mail", true) }
            ?: headers.firstOrNull().orEmpty()
    }

    private fun autoDetectDomainHeader(headers: List<String>, emailH: String): String {
        return headers.firstOrNull {
            it != emailH && (it.contains("domain", true) || it.contains("website", true) || it.contains("store", true) || it.contains("company", true) || it.contains("url", true))
        } ?: headers.firstOrNull { it != emailH }.orEmpty()
    }

    fun switchCampaign(campaignId: String) {
        viewModelScope.launch {
            val target = _state.value.campaigns.firstOrNull { it.id == campaignId } ?: return@launch
            startBusy("Loading ${target.name}…", 0.3f)
            try {
                val bumped = target.copy(lastOpenedAt = System.currentTimeMillis())
                db.upsertCampaign(bumped)
                startBusy("Loading leads…", 0.65f)
                val rows = db.loadCampaignRowsLight(bumped.id)
                val camps = db.getAllCampaigns()
                repo.edit { it[SettingsRepository.ACTIVE_CAMPAIGN_ID] = bumped.id }
                _state.update { it.copy(activeCampaign = bumped, campaigns = camps, allRows = rows, rowByIndex = emptyMap(), jumpToRow = null, startFromRow = null) }
                recomputeQueue()
            } finally {
                endBusy()
            }
        }
    }

    fun createCampaign(name: String) {
        val clean = name.trim().ifEmpty { "Campaign ${_state.value.campaigns.size + 1}" }
        viewModelScope.launch {
            startBusy("Creating $clean…")
            try {
                val c = CampaignSnapshot(id = UUID.randomUUID().toString(), name = clean)
                db.upsertCampaign(c)
                val camps = db.getAllCampaigns()
                repo.edit { it[SettingsRepository.ACTIVE_CAMPAIGN_ID] = c.id }
                _state.update { it.copy(activeCampaign = c, campaigns = camps, allRows = emptyList(), rowByIndex = emptyMap(), jumpToRow = null, startFromRow = null) }
                recomputeQueue()
                showToast("Created campaign \"$clean\"")
            } finally {
                endBusy()
            }
        }
    }

    fun renameActiveCampaign(newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val updated = _state.value.activeCampaign.copy(name = clean)
            db.upsertCampaign(updated)
            val camps = db.getAllCampaigns()
            _state.update { it.copy(activeCampaign = updated, campaigns = camps) }
            showToast("Renamed campaign to \"$clean\"")
        }
    }

    fun deleteActiveCampaign() {
        val current = _state.value.activeCampaign
        if (_state.value.campaigns.size <= 1) {
            viewModelScope.launch {
                startBusy("Clearing campaign leads…")
                try {
                    db.clearCampaignRows(current.id)
                    val reset = current.copy(headers = emptyList(), targetEmailHeader = "", domainHeader = "", filters = emptyList())
                    db.upsertCampaign(reset)
                    _state.update { it.copy(activeCampaign = reset, allRows = emptyList(), rowByIndex = emptyMap()) }
                    recomputeQueue()
                    showToast("Cleared campaign leads")
                } finally {
                    endBusy()
                }
            }
            return
        }
        viewModelScope.launch {
            startBusy("Deleting ${current.name}…")
            try {
                db.deleteCampaign(current.id)
                val remaining = db.getAllCampaigns()
                val next = remaining.first()
                val rows = db.loadCampaignRowsLight(next.id)
                repo.edit { it[SettingsRepository.ACTIVE_CAMPAIGN_ID] = next.id }
                _state.update { it.copy(activeCampaign = next, campaigns = remaining, allRows = rows, rowByIndex = emptyMap()) }
                recomputeQueue()
                showToast("Deleted \"${current.name}\"")
            } finally {
                endBusy()
            }
        }
    }

    fun updateActiveCampaign(transform: (CampaignSnapshot) -> CampaignSnapshot) {
        val updated = transform(_state.value.activeCampaign)
        _state.update { it.copy(activeCampaign = updated) }
        viewModelScope.launch { db.upsertCampaign(updated) }
        recomputeQueue()
    }

    // ---------- Queue & Filter Engine ----------

    fun setQueueViewFilter(filter: QueueViewFilter) {
        _state.update { it.copy(queueViewFilter = filter) }
        recomputeQueue()
    }

    fun setJumpToRow(rowNum: Int?) {
        _state.update { it.copy(jumpToRow = rowNum) }
        recomputeQueue()
    }

    fun setStartFromRow(rowNum: Int?) {
        _state.update { it.copy(startFromRow = rowNum) }
        recomputeQueue()
    }

    fun toggleHideContacted() {
        val next = !_state.value.hideContacted
        _state.update { it.copy(hideContacted = next) }
        viewModelScope.launch { repo.edit { it[SettingsRepository.HIDE_CONTACTED] = next } }
        recomputeQueue()
    }

    fun toggleHideInvalid() {
        val next = !_state.value.hideInvalid
        _state.update { it.copy(hideInvalid = next) }
        viewModelScope.launch { repo.edit { it[SettingsRepository.HIDE_INVALID] = next } }
        recomputeQueue()
    }

    fun saveFilterPreset(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        val camp = _state.value.activeCampaign
        val preset = FilterPreset(name = clean, matchMode = camp.filterMatchMode, rules = camp.filters)
        val updated = _state.value.filterPresets + preset
        _state.update { it.copy(filterPresets = updated) }
        viewModelScope.launch { repo.edit { it[SettingsRepository.FILTER_PRESETS_JSON] = repo.serializeFilterPresets(updated, db) } }
        showToast("Saved filter preset \"$clean\"")
    }

    fun applyFilterPreset(preset: FilterPreset) {
        updateActiveCampaign { it.copy(filters = preset.rules, filterMatchMode = preset.matchMode) }
        showToast("Applied \"${preset.name}\"")
    }

    fun deleteFilterPreset(id: String) {
        val updated = _state.value.filterPresets.filterNot { it.id == id }
        _state.update { it.copy(filterPresets = updated) }
        viewModelScope.launch { repo.edit { it[SettingsRepository.FILTER_PRESETS_JSON] = repo.serializeFilterPresets(updated, db) } }
    }

    fun isRowContacted(row: LeadRowItem): Boolean {
        val st = _state.value
        if (!st.dedupeEnabled) return false
        val emailH = st.activeCampaign.targetEmailHeader
        val raw = row.data[emailH] ?: ""
        val addrs = LeadDeduplicator.splitAddresses(raw)
        if (addrs.any { st.sentEmailHistory.containsKey(it) }) return true
        if (st.dedupeMatchDomains) {
            val domH = st.activeCampaign.domainHeader
            val dVal = (row.data[domH] ?: "").trim().lowercase(Locale.ROOT)
            if (dVal.isNotEmpty() && st.sentDomainHistory.containsKey(dVal)) return true
            if (addrs.any { st.sentDomainHistory.containsKey(LeadDeduplicator.extractDomain(it)) }) return true
        }
        return false
    }

    fun isRowContacted(row: LeadSummary): Boolean {
        val st = _state.value
        if (!st.dedupeEnabled) return false
        val addrs = LeadDeduplicator.splitAddresses(row.email)
        if (addrs.any { st.sentEmailHistory.containsKey(it) }) return true
        if (st.dedupeMatchDomains) {
            if (addrs.any { st.sentDomainHistory.containsKey(LeadDeduplicator.extractDomain(it)) }) return true
        }
        return false
    }

    fun contactedDaysAgoLabel(row: LeadRowItem): String? {
        val st = _state.value
        if (!st.dedupeEnabled) return null
        val emailH = st.activeCampaign.targetEmailHeader
        val addrs = LeadDeduplicator.splitAddresses(row.data[emailH] ?: "")
        var ts = addrs.mapNotNull { st.sentEmailHistory[it] }.maxOrNull()
        if (ts == null && st.dedupeMatchDomains) {
            val domH = st.activeCampaign.domainHeader
            val dVal = (row.data[domH] ?: "").trim().lowercase(Locale.ROOT)
            ts = st.sentDomainHistory[dVal]
                ?: addrs.mapNotNull { st.sentDomainHistory[LeadDeduplicator.extractDomain(it)] }.maxOrNull()
        }
        if (ts == null) return null
        val days = ((System.currentTimeMillis() - ts) / 86_400_000L).toInt().coerceAtLeast(0)
        return if (days == 0) "sent today" else "sent $days days ago"
    }

    fun recomputeQueue() {
        val snapshot = _state.value
        queueJob?.cancel()
        queueJob = viewModelScope.launch(Dispatchers.Default) {
            val rows = db.loadCampaignRows(snapshot.activeCampaign.id)
            val camp = snapshot.activeCampaign
            val rules = camp.filters.filter { it.header.isNotBlank() }
            val matchAll = camp.filterMatchMode == "all"

            fun matchesFilters(item: LeadRowItem): Boolean {
                if (rules.isEmpty()) return true
                return if (matchAll) rules.all { it.matches(item.data) } else rules.any { it.matches(item.data) }
            }

            var pendingCount = 0
            var processedCount = 0
            var matchingPending = 0
            var hiddenStrict = 0

            val candidatePending = mutableListOf<Pair<LeadRowItem, Boolean>>()
            val candidateProcessed = mutableListOf<LeadRowItem>()
            val candidateAll = mutableListOf<Pair<LeadRowItem, Boolean>>()
            val invalidValidityStatuses = setOf("invalid-syntax", "invalid-domain", "no-mail-server")

            val startFloor = snapshot.startFromRow ?: 0

            for (item in rows) {
                when (item.state) {
                    RowState.PENDING -> pendingCount++
                    RowState.PROCESSED -> processedCount++
                    RowState.SKIPPED -> Unit
                }

                val ruleOk = matchesFilters(item)
                if (item.state == RowState.PENDING && ruleOk) matchingPending++

                if (item.state == RowState.PROCESSED) {
                    candidateProcessed.add(item)
                }

                if (item.rowIndex < startFloor) continue

                if (snapshot.hideContacted && isRowContacted(item)) continue
                if (snapshot.hideInvalid && item.validityStatus in invalidValidityStatuses) continue

                if (camp.filterStrictMode && rules.isNotEmpty() && !ruleOk) {
                    if (item.state == RowState.PENDING) hiddenStrict++
                    continue
                }

                when (snapshot.queueViewFilter) {
                    QueueViewFilter.ACTIVE_ONLY -> if (item.state == RowState.PENDING) candidatePending.add(item to ruleOk)
                    QueueViewFilter.ALL -> if (item.state != RowState.SKIPPED) candidateAll.add(item to ruleOk)
                    QueueViewFilter.PROCESSED -> Unit
                    QueueViewFilter.FAILED -> if (item.state == RowState.SKIPPED) candidateAll.add(item to ruleOk)
                }
            }

            val baseList = when (snapshot.queueViewFilter) {
                QueueViewFilter.ACTIVE_ONLY -> candidatePending
                QueueViewFilter.ALL -> candidateAll
                QueueViewFilter.PROCESSED -> emptyList()
                QueueViewFilter.FAILED -> candidateAll
            }

            val comparator = Comparator<Pair<LeadRowItem, Boolean>> { a, b ->
                // Non-strict mode prioritizes matching rows first
                if (!camp.filterStrictMode && rules.isNotEmpty() && a.second != b.second) {
                    return@Comparator if (a.second) -1 else 1
                }
                // Pending before processed in ALL view
                if (a.first.state != b.first.state) {
                    return@Comparator if (a.first.state == RowState.PENDING) -1 else 1
                }
                val dirMult = if (camp.queueOrderDir == QueueOrderDir.ASC) 1 else -1
                when (camp.queueOrder) {
                    QueueOrderMode.FILE -> (a.first.rowIndex - b.first.rowIndex) * dirMult
                    QueueOrderMode.COLUMN -> {
                        val av = (a.first.data[camp.queueOrderColumn] ?: "").lowercase(Locale.ROOT)
                        val bv = (b.first.data[camp.queueOrderColumn] ?: "").lowercase(Locale.ROOT)
                        av.compareTo(bv) * dirMult
                    }
                    QueueOrderMode.DOMAIN -> {
                        val ah = LeadDeduplicator.extractDomain(a.first.data[camp.targetEmailHeader] ?: "")
                        val bh = LeadDeduplicator.extractDomain(b.first.data[camp.targetEmailHeader] ?: "")
                        ah.compareTo(bh) * dirMult
                    }
                    QueueOrderMode.RANDOM -> {
                        val ascore = TemplateEngine.deterministicSeedForShuffle(camp.queueShuffleSeed, a.first.rowIndex)
                        val bscore = TemplateEngine.deterministicSeedForShuffle(camp.queueShuffleSeed, b.first.rowIndex)
                        ascore.compareTo(bscore) * dirMult
                    }
                }
            }

            val sortedIndices = baseList.sortedWith(comparator).map { it.first.rowIndex }
            val finalActiveIndices = when {
                snapshot.startFromRow != null && camp.startFromFilteredQueue -> {
                    val position = snapshot.startFromRow.coerceAtLeast(1)
                    if (position > 1) sortedIndices.drop(position - 1) else sortedIndices
                }
                snapshot.startFromRow != null -> {
                    val rowIdx = snapshot.startFromRow
                    sortedIndices.filter { it >= rowIdx }
                }
                snapshot.jumpToRow != null && camp.startFromFilteredQueue -> {
                    val position = snapshot.jumpToRow.coerceAtLeast(1)
                    if (position > 1) sortedIndices.drop(position - 1) else sortedIndices
                }
                snapshot.jumpToRow != null -> {
                    val jumpIdx = snapshot.jumpToRow
                    val jumped = sortedIndices.filter { it >= jumpIdx }
                    if (jumped.isNotEmpty()) jumped else sortedIndices
                }
                else -> sortedIndices
            }

            val searchQ = camp.queueSearchPersisted.trim()
            val processedFiltered = candidateProcessed.filter { item ->
                if (searchQ.isEmpty()) true
                else "#${item.rowIndex}".contains(searchQ, true) || item.data.values.any { it.contains(searchQ, true) }
            }.map { it.rowIndex }

            _state.update {
                it.copy(
                    activeQueueIndices = finalActiveIndices,
                    processedFilteredIndices = processedFiltered,
                    strictHiddenCount = hiddenStrict,
                    matchingPendingCount = matchingPending,
                    totalPendingCount = pendingCount,
                    totalProcessedCount = processedCount
                )
            }
        }
    }

    fun loadLeadRow(rowIndex: Int) {
        viewModelScope.launch {
            val campaignId = _state.value.activeCampaign.id
            val row = db.loadLeadRow(campaignId, rowIndex) ?: return@launch
            _state.update { cur ->
                cur.copy(rowByIndex = cur.rowByIndex + (rowIndex to row))
            }
        }
    }

    suspend fun loadFullRows(): List<LeadRowItem> =
        db.loadCampaignRows(_state.value.activeCampaign.id)

    // ---------- Sending, Skipping, Auto-BCC, Limits ----------

    fun updateSendLimit(config: SendLimitConfig) {
        _state.update { it.copy(sendLimit = config) }
        repo.putFastInt(SettingsRepository.FAST_SEND_LIMIT_SENT, config.sentInBatch)
        viewModelScope.launch {
            repo.edit {
                it[SettingsRepository.SEND_LIMIT_ENABLED] = config.enabled
                it[SettingsRepository.SEND_LIMIT_COUNT] = config.limitCount
                it[SettingsRepository.SEND_LIMIT_ALARM] = config.ringAlarm
                it[SettingsRepository.SEND_LIMIT_STOP] = config.stopAtLimit
                it[SettingsRepository.SEND_LIMIT_SENT] = config.sentInBatch
            }
        }
    }

    fun resetBatchCounter() = updateSendLimit(_state.value.sendLimit.copy(sentInBatch = 0))

    fun updateAutoBcc(config: AutoBccConfig) {
        _state.update { it.copy(autoBcc = config) }
        viewModelScope.launch {
            repo.edit {
                it[SettingsRepository.BCC_UNLOCKED_PERSISTENT] = config.unlockedUntilHidden
                it[SettingsRepository.BCC_TEST_ENABLED] = config.testEnabled
                it[SettingsRepository.BCC_QUEUE_ENABLED] = config.queueEnabled
                it[SettingsRepository.BCC_COUNT] = config.count.coerceIn(1, 200)
            }
        }
    }

    fun hideBccControls() = updateAutoBcc(_state.value.autoBcc.copy(unlockedUntilHidden = false, unlockedThisSession = false))

    fun resolveNextSubjectAndBodyForRow(row: LeadRowItem, recipientEmail: String): Pair<String, String> {
        val st = _state.value
        val camp = st.activeCampaign
        val templates = st.templates
        val count = st.sendCounter

        val subjTpl = if (st.rotateSubjects && templates.size > 1) {
            templates[count % templates.size].subject
        } else subjectField.value.text

        val bodyTpl = if (st.rotateBodies && templates.size > 1) {
            val t = templates[count % templates.size]
            if (st.htmlMode) t.htmlBody else t.plainTextBody
        } else {
            if (st.htmlMode) htmlCodeField.value.text else plainBodyField.value.text
        }

        val seed = if (templates.size > 1 && (st.rotateSubjects || st.rotateBodies)) count / templates.size else count

        // Check Owner Mode overrides
        val normEmail = recipientEmail.split(",").firstOrNull()?.trim()?.lowercase(Locale.ROOT) ?: ""
        val matchedOwner = if (st.ownerConfig.useImportedForMatchingRows) st.ownerEmails[normEmail] else null

        val renderedSub = matchedOwner?.subject ?: TemplateEngine.renderTemplate(
            subjTpl, row.data, recipientEmail, seed, st.dropTwoLetterParts, camp.filters
        )
        var renderedBody = matchedOwner?.body ?: TemplateEngine.renderTemplate(
            bodyTpl, row.data, recipientEmail, seed, st.dropTwoLetterParts, camp.filters
        )

        if (st.htmlMode && matchedOwner == null) {
            renderedBody = TemplateEngine.autoFormatHtml(renderedBody)
        }

        val sig = pickNormalSignature()
        if (sig.isNotBlank()) {
            renderedBody = TemplateEngine.appendSignature(renderedBody, sig, st.htmlMode && matchedOwner == null)
        }
        return renderedSub to renderedBody
    }

    private fun pickNormalSignature(): String {
        val st = _state.value
        val list = st.normalSignatures.filter { it.isNotBlank() }
        if (list.isEmpty()) return ""
        return if (st.normalRotateSignatures && list.size > 1) {
            if (st.normalSignatureMode == "random") list[Random.nextInt(list.size)]
            else list[st.normalSignatureIndex % list.size]
        } else list.first()
    }

    fun pickBccLeads(excludeRowIndex: Int? = null, excludeAddresses: List<String> = emptyList()): Pair<List<Int>, List<String>> {
        val st = _state.value
        val limit = st.autoBcc.count.coerceIn(1, 200)
        val emailH = st.activeCampaign.targetEmailHeader
        if (emailH.isBlank()) return emptyList<Int>() to emptyList()
        val seen = excludeAddresses.flatMap { LeadDeduplicator.splitAddresses(it) }.toMutableSet()
        val indices = mutableListOf<Int>()
        val addrs = mutableListOf<String>()

        for (idx in st.activeQueueIndices) {
            if (indices.size >= limit) break
            if (idx == excludeRowIndex) continue
            val row = st.rowByIndex[idx] ?: continue
            if (row.state != RowState.PENDING) continue
            val cleaned = TemplateEngine.cleanEmails(
                row.data[emailH] ?: "",
                st.activeCampaign.restrictRecipientsToFilter,
                emailH,
                st.activeCampaign.filters
            )
            val rowAddrs = LeadDeduplicator.splitAddresses(cleaned).filter { seen.add(it) }
            if (rowAddrs.isEmpty()) continue
            indices.add(idx)
            addrs.addAll(rowAddrs)
        }
        return indices to addrs
    }

    fun sendCurrentLead(context: Context, rowIndex: Int) {
        val st = _state.value
        if (st.sendLimit.enabled && st.sendLimit.stopAtLimit && st.sendLimit.sentInBatch >= st.sendLimit.limitCount) {
            showToast("Batch send limit reached (${st.sendLimit.sentInBatch}/${st.sendLimit.limitCount}). Click New Batch to continue.", isError = true)
            return
        }
        if (st.isPreparingSend) return
        val row = st.rowByIndex[rowIndex] ?: return
        val emailH = st.activeCampaign.targetEmailHeader
        val toAddr = TemplateEngine.cleanEmails(
            row.data[emailH] ?: "",
            st.activeCampaign.restrictRecipientsToFilter,
            emailH,
            st.activeCampaign.filters
        )
        if (toAddr.isBlank()) {
            showToast("Row #$rowIndex has no email address in \"$emailH\"", isError = true)
            return
        }

        val (subj, body) = resolveNextSubjectAndBodyForRow(row, toAddr)
        val (bccIndices, bccAddrs) = if (st.autoBcc.isVisible && st.autoBcc.queueEnabled) {
            pickBccLeads(rowIndex, LeadDeduplicator.splitAddresses(toAddr))
        } else emptyList<Int>() to emptyList()
        val bccCsv = bccAddrs.joinToString(",")

        val allSentIndices = (listOf(rowIndex) + bccIndices).distinct()
        val allSentAddrs = (LeadDeduplicator.splitAddresses(toAddr) + bccAddrs).distinct()

        _state.update { it.copy(isPreparingSend = true) }
        viewModelScope.launch {
            try {
                if (st.htmlMode) {
                    val flattened = webViewHtmlFlattener?.invoke(body) ?: body
                    withContext(Dispatchers.Main) {
                        showToast("Rich HTML copied — opening mail in 300ms…")
                        EmailIntentHelper.copyHtmlAndLaunchMailto(context, toAddr, subj, flattened, bccCsv) {
                            showToast("No email app found on device", isError = true)
                        }
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        val ok = EmailIntentHelper.launchMailto(context, toAddr, subj, body, bccCsv)
                        if (!ok) showToast("No email app found on device", isError = true)
                    }
                }
                recordProcessedSend(allSentIndices, allSentAddrs, context)
            } finally {
                _state.update { it.copy(isPreparingSend = false) }
            }
        }
    }

    fun skipLead(rowIndex: Int) {
        viewModelScope.launch {
            val st = _state.value
            val campId = st.activeCampaign.id
            db.updateRowStates(campId, listOf(rowIndex), RowState.SKIPPED)
            val nextRows = withContext(Dispatchers.Default) {
                st.allRows.map { if (it.rowIndex == rowIndex) it.copy(state = RowState.SKIPPED) else it }
            }
            _state.update { cur ->
                cur.copy(
                    jumpToRow = null,
                    allRows = nextRows,
                    activeQueueIndices = cur.activeQueueIndices.filterNot { it == rowIndex },
                    totalPendingCount = (cur.totalPendingCount - 1).coerceAtLeast(0)
                )
            }
            recomputeQueue()
        }
    }

    private suspend fun recordProcessedSend(indices: List<Int>, addresses: List<String>, context: Context) {
        val st = _state.value
        val campId = st.activeCampaign.id
        val sentCount = indices.size.coerceAtLeast(1)
        val now = System.currentTimeMillis()

        db.updateRowStates(campId, indices, RowState.PROCESSED)
        db.recordAnalyticsEvents(sentCount, now)
        if (st.dedupeEnabled && addresses.isNotEmpty()) {
            db.recordSentEmails(addresses, now)
        }

        val prevTierCount = st.lifetimeTierCount
        val newTierCount = prevTierCount + sentCount
        val leveledUp = (newTierCount / 5000) > (prevTierCount / 5000) && prevTierCount > 0

        val newBatchCount = st.sendLimit.sentInBatch + sentCount
        val hitLimit = st.sendLimit.enabled && st.sendLimit.sentInBatch < st.sendLimit.limitCount && newBatchCount >= st.sendLimit.limitCount
        if (hitLimit && st.sendLimit.ringAlarm) {
            AlarmHelper.triggerSendLimitAlarm(context)
        }

        val nextSigIdx = if (st.normalRotateSignatures && st.normalSignatureMode != "random") st.normalSignatureIndex + 1 else st.normalSignatureIndex
        val nextCounter = st.sendCounter + 1

        // Store hot send counters in lightweight SharedPreferences instead of rewriting monolithic DataStore
        repo.saveFastSendCounters(nextCounter, newTierCount, newBatchCount, nextSigIdx)

        val idxSet = indices.toSet()
        val loadedRows = indices.mapNotNull { db.loadLeadRow(campId, it) }
        val (nextRows, nextMap, pendingDelta) = withContext(Dispatchers.Default) {
            var deltaPending = 0
            val mutableMap = HashMap<Int, LeadRowItem>(loadedRows.associateBy { it.rowIndex })
            for (idx in indices) {
                val curRow = mutableMap[idx] ?: continue
                if (curRow.state == RowState.PENDING) deltaPending++
                mutableMap[idx] = curRow.copy(state = RowState.PROCESSED)
            }
            val updatedList = st.allRows.map { row ->
                if (row.rowIndex in idxSet) row.copy(state = RowState.PROCESSED) else row
            }
            Triple(updatedList, mutableMap, deltaPending)
        }

        val normalizedAddrs = if (st.dedupeEnabled) {
            addresses.map { it.trim().lowercase(Locale.ROOT) }.filter { it.contains("@") && it.length > 3 }
        } else emptyList()
        val addedEmails = if (normalizedAddrs.isNotEmpty()) st.sentEmailHistory + normalizedAddrs.associateWith { now } else st.sentEmailHistory
        val addedDomains = if (normalizedAddrs.isNotEmpty()) {
            val domMap = HashMap<String, Long>(st.sentDomainHistory)
            for (em in normalizedAddrs) {
                val d = LeadDeduplicator.extractDomain(em)
                if (d.isNotEmpty()) domMap[d] = now
            }
            domMap
        } else st.sentDomainHistory

        _state.update { cur ->
            val filteredActive = cur.activeQueueIndices.filterNot { it in idxSet }
            cur.copy(
                jumpToRow = null,
                sendCounter = nextCounter,
                normalSignatureIndex = nextSigIdx,
                lifetimeTierCount = newTierCount,
                analyticsTimestamps = cur.analyticsTimestamps + List(sentCount) { now },
                sentEmailHistory = addedEmails,
                sentDomainHistory = addedDomains,
                sendLimit = cur.sendLimit.copy(sentInBatch = newBatchCount),
                allRows = nextRows,
                rowByIndex = nextMap,
                activeQueueIndices = filteredActive,
                processedFilteredIndices = (cur.processedFilteredIndices + indices).distinct(),
                totalPendingCount = (cur.totalPendingCount - pendingDelta).coerceAtLeast(0),
                totalProcessedCount = cur.totalProcessedCount + sentCount,
                confettiTrigger = if (leveledUp) cur.confettiTrigger + 1 else cur.confettiTrigger
            )
        }
        if (leveledUp) {
            val tier = LifetimeTier.calculateTier(newTierCount)
            showToast("🎉 Rank Up! Level ${tier.level}: ${tier.title}!")
        } else if (hitLimit) {
            showToast("Batch send limit reached ($newBatchCount / ${st.sendLimit.limitCount})")
        }
        recomputeQueue()
    }

    fun triggerManualConfetti() {
        _state.update { it.copy(confettiTrigger = it.confettiTrigger + 1) }
    }

    // ---------- Test Sandbox ----------

    fun updateTestRecipients(raw: String, autoFormatOnPaste: Boolean = false) {
        val st = _state.value
        val processed = if (autoFormatOnPaste && st.testAutoPaste && raw.length - st.testRecipientText.length > 6) {
            val extracted = TemplateEngine.extractPastedEmails(raw)
            if (extracted.isNotEmpty()) extracted.joinToString("\n") else raw
        } else raw

        val chips = if (autoFormatOnPaste && st.testAutoPaste) TemplateEngine.extractPastedEmails(processed) else st.testGeneratedChips
        _state.update { it.copy(testRecipientText = processed, testGeneratedChips = chips) }
        viewModelScope.launch { repo.edit { it[SettingsRepository.TEST_RECIPIENT] = processed } }
    }

    fun generateTestChips() {
        val extracted = TemplateEngine.extractPastedEmails(_state.value.testRecipientText)
        _state.update { it.copy(testGeneratedChips = extracted) }
        if (extracted.isEmpty()) showToast("Enter at least one valid test email", isError = true)
    }

    fun setTestSampleRowId(id: Int) {
        _state.update { it.copy(testSampleRowId = id) }
        viewModelScope.launch { repo.edit { it[SettingsRepository.TEST_SAMPLE_ROW] = id } }
    }

    fun randomizeSampleRow() {
        val rows = _state.value.allRows
        if (rows.isNotEmpty()) {
            setTestSampleRowId(rows[Random.nextInt(rows.size)].rowIndex)
        }
    }

    fun setTestOptions(autoPaste: Boolean, randomizePerSend: Boolean) {
        _state.update { it.copy(testAutoPaste = autoPaste, testRandomizePerSend = randomizePerSend) }
        viewModelScope.launch {
            repo.edit {
                it[SettingsRepository.TEST_AUTO_PASTE] = autoPaste
                it[SettingsRepository.TEST_RANDOMIZE_PER_SEND] = randomizePerSend
            }
        }
    }

    fun sendTestDraft(context: Context, toAddresses: String, forceRandomRow: Boolean = false) {
        val st = _state.value
        if (st.isPreparingSend) return
        val rows = st.allRows
        viewModelScope.launch {
            val summary = if (rows.isEmpty()) null else if (forceRandomRow) rows[Random.nextInt(rows.size)] else rows.firstOrNull { it.rowIndex == st.testSampleRowId } ?: rows.first()
            val sampleRow = summary?.let { db.loadLeadRow(st.activeCampaign.id, it.rowIndex) } ?: LeadRowItem(0, emptyMap())
            val (subj, body) = resolveNextSubjectAndBodyForRow(sampleRow, toAddresses)
            val (bccIndices, bccAddrs) = if (st.autoBcc.isVisible && st.autoBcc.testEnabled) {
                pickBccLeads(null, LeadDeduplicator.splitAddresses(toAddresses))
            } else emptyList<Int>() to emptyList()
            val bccCsv = bccAddrs.joinToString(",")

            _state.update { it.copy(isPreparingSend = true) }
            try {
                if (st.htmlMode) {
                    val flattened = webViewHtmlFlattener?.invoke(body) ?: body
                    withContext(Dispatchers.Main) {
                        showToast("Rich HTML copied — opening mail in 300ms…")
                        EmailIntentHelper.copyHtmlAndLaunchMailto(context, toAddresses, subj, flattened, bccCsv) {
                            showToast("No email app found", isError = true)
                        }
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        val ok = EmailIntentHelper.launchMailto(context, toAddresses, subj, body, bccCsv)
                        if (!ok) showToast("No email app found", isError = true)
                    }
                }
                // Test never advances main queue or counts test recipient, EXCEPT BCC'd leads if Test Auto-BCC is enabled
                if (bccIndices.isNotEmpty()) {
                    recordProcessedSend(bccIndices, bccAddrs, context)
                }
            } finally {
                _state.update { it.copy(isPreparingSend = false) }
            }
        }
    }

    // ---------- Analytics Reset & Secret Gate ----------

    fun handleAnalyticsGateCode(code: String): SecretCodes.AnalyticsGateAction {
        val action = SecretCodes.evaluateCode(code)
        when (action) {
            SecretCodes.AnalyticsGateAction.UNLOCK_BCC -> {
                _state.update { it.copy(autoBcc = it.autoBcc.copy(unlockedThisSession = true)) }
                showToast("Auto-BCC Controls unlocked")
            }
            SecretCodes.AnalyticsGateAction.OPEN_OWNER_MODE -> {
                _state.update { it.copy(ownerModalOpen = true, ownerConfig = it.ownerConfig.copy(enabled = true)) }
                viewModelScope.launch { repo.edit { it[SettingsRepository.OWNER_CONFIG_JSON] = repo.serializeOwnerConfig(_state.value.ownerConfig) } }
            }
            SecretCodes.AnalyticsGateAction.WIPE_ANALYTICS -> {
                wipeAllAnalytics()
            }
            SecretCodes.AnalyticsGateAction.OPEN_EDIT_ANALYTICS,
            SecretCodes.AnalyticsGateAction.NONE -> Unit
        }
        return action
    }

    fun setAutoBccPersistent(persistent: Boolean) {
        updateAutoBcc(_state.value.autoBcc.copy(unlockedUntilHidden = persistent, unlockedThisSession = !persistent))
    }

    fun wipeAllAnalytics() {
        viewModelScope.launch {
            db.clearAnalyticsEvents()
            _state.update { it.copy(analyticsTimestamps = emptyList()) }
            showToast("Analytics wiped")
        }
    }

    fun adjustAnalyticsDay(daysAgo: Int, add: Boolean, delta: Int) {
        viewModelScope.launch {
            val cal = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, -daysAgo)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val start = cal.timeInMillis
            val end = start + 86_400_000L
            db.adjustAnalyticsDay(start, end, add, delta)
            val updated = db.loadAnalyticsEvents()
            _state.update { it.copy(analyticsTimestamps = updated) }
            showToast("Adjusted day count")
        }
    }

    // ---------- AI Providers, Prompts, Spintax, Spam Check & AI Outreach ----------

    fun setActiveProvider(provider: ProviderId) {
        val prompts = _state.value.prompts
        _state.update {
            it.copy(
                activeProvider = provider,
                aiUseWebSearch = provider == ProviderId.GEMINI,
                aiPromptText = if (provider == ProviderId.GEMINI) prompts.outreach else prompts.outreachFallback
            )
        }
        viewModelScope.launch { repo.edit { it[SettingsRepository.ACTIVE_PROVIDER] = provider.id } }
        autoRefreshModelsIfStale(provider)
    }

    private fun autoRefreshModelsIfStale(provider: ProviderId) {
        val cfg = _state.value.providerConfigs[provider] ?: return
        val age = System.currentTimeMillis() - cfg.modelsLastFetchedAt
        if (age > 24 * 3600_000L && cfg.keys.any { it.value.isNotBlank() }) {
            refreshProviderModels(provider, silent = true)
        }
    }

    fun refreshProviderModels(provider: ProviderId, silent: Boolean = false) {
        viewModelScope.launch {
            if (!silent) {
                _state.update {
                    it.copy(
                        isTestingAiKeys = true,
                        aiKeyProgressLabel = "Fetching ${provider.label} models…",
                        aiKeyProgressFraction = null
                    )
                }
            }
            try {
                val cfg = _state.value.providerConfigs[provider] ?: return@launch
                val key = cfg.keys.firstOrNull { it.enabled && it.value.isNotBlank() }?.value
                    ?: cfg.keys.firstOrNull()?.value ?: ""
                val res = AiClients.listModels(provider, key)
                res.onSuccess { list ->
                    val updatedMap = _state.value.providerConfigs.toMutableMap()
                    val cur = updatedMap[provider] ?: ProviderConfig()
                    updatedMap[provider] = cur.copy(cachedModels = list, modelsLastFetchedAt = System.currentTimeMillis())
                    _state.update { it.copy(providerConfigs = updatedMap) }
                    repo.edit { it[SettingsRepository.PROVIDERS_JSON] = repo.serializeProviders(updatedMap) }
                    if (!silent) showToast("Loaded ${list.size} ${provider.label} models")
                }.onFailure { err ->
                    if (!silent) showToast("Model refresh failed: ${err.message}", isError = true)
                }
            } finally {
                if (!silent) {
                    _state.update { it.copy(isTestingAiKeys = false, aiKeyProgressLabel = "", aiKeyProgressFraction = null) }
                }
            }
        }
    }

    fun updateProviderConfig(provider: ProviderId, transform: (ProviderConfig) -> ProviderConfig) {
        val updated = _state.value.providerConfigs.toMutableMap()
        val cur = updated[provider] ?: ProviderConfig(selectedModel = provider.defaultModel)
        updated[provider] = transform(cur)
        _state.update { it.copy(providerConfigs = updated) }
        viewModelScope.launch { repo.edit { it[SettingsRepository.PROVIDERS_JSON] = repo.serializeProviders(updated) } }
    }

    fun testProviderKey(provider: ProviderId, keyId: String) {
        viewModelScope.launch {
            _state.update {
                it.copy(
                    isTestingAiKeys = true,
                    aiKeyProgressLabel = "Testing ${provider.label} API key…",
                    aiKeyProgressFraction = null
                )
            }
            try {
                testProviderKeyInternal(provider, keyId)
            } finally {
                _state.update { it.copy(isTestingAiKeys = false, aiKeyProgressLabel = "", aiKeyProgressFraction = null) }
            }
        }
    }

    private suspend fun testProviderKeyInternal(provider: ProviderId, keyId: String) {
        val cfg = _state.value.providerConfigs[provider] ?: return
        val target = cfg.keys.firstOrNull { it.id == keyId } ?: return
        updateProviderConfig(provider) { c ->
            c.copy(keys = c.keys.map { if (it.id == keyId) it.copy(status = KeyStatus.TESTING) else it })
        }
        val status = AiClients.testKey(provider, target.value, cfg.selectedModel)
        updateProviderConfig(provider) { c ->
            c.copy(keys = c.keys.map { if (it.id == keyId) it.copy(status = status) else it })
        }
    }

    fun testAllProviderKeys(provider: ProviderId) {
        viewModelScope.launch {
            val keys = _state.value.providerConfigs[provider]?.keys ?: return@launch
            if (keys.isEmpty()) return@launch
            try {
                keys.forEachIndexed { idx, k ->
                    _state.update {
                        it.copy(
                            isTestingAiKeys = true,
                            aiKeyProgressLabel = "Testing key ${idx + 1} / ${keys.size}…",
                            aiKeyProgressFraction = idx.toFloat() / keys.size.toFloat()
                        )
                    }
                    testProviderKeyInternal(provider, k.id)
                }
            } finally {
                _state.update { it.copy(isTestingAiKeys = false, aiKeyProgressLabel = "", aiKeyProgressFraction = null) }
            }
        }
    }

    fun savePrompts(prompts: PromptSettings) {
        _state.update { it.copy(prompts = prompts) }
        viewModelScope.launch { repo.edit { it[SettingsRepository.PROMPTS_JSON] = repo.serializePrompts(prompts) } }
        showToast("Prompts saved")
    }

    fun generateSpintaxForField(target: ComposerFocusField) {
        if (_state.value.spintaxLoadingField != null) return
        val sourceText = when (target) {
            ComposerFocusField.SUBJECT -> subjectField.value.text
            ComposerFocusField.PLAIN_BODY -> plainBodyField.value.text
            ComposerFocusField.HTML_CODE, ComposerFocusField.VISUAL_HTML -> htmlCodeField.value.text
        }
        if (sourceText.isBlank()) {
            showToast("Field is empty", isError = true)
            return
        }
        _state.update { it.copy(spintaxLoadingField = target) }
        viewModelScope.launch {
            try {
                val st = _state.value
                val cfg = st.providerConfigs[st.activeProvider] ?: ProviderConfig()
                val prompt = st.prompts.spintax.replace("[TEXT]", sourceText)
                showToast("Generating spintax with ${st.activeProvider.label}…")
                val res = AiClients.generateWithRotation(st.activeProvider, cfg.keys, cfg.selectedModel, prompt)
                res.onSuccess { comp ->
                    updateProviderConfig(st.activeProvider) { it.copy(keys = comp.updatedKeys) }
                    when (target) {
                        ComposerFocusField.SUBJECT -> onSubjectChange(TextFieldValue(comp.text))
                        ComposerFocusField.PLAIN_BODY -> onPlainBodyChange(TextFieldValue(comp.text))
                        ComposerFocusField.HTML_CODE, ComposerFocusField.VISUAL_HTML -> onHtmlCodeChange(TextFieldValue(comp.text))
                    }
                    showToast("Spintax updated")
                }.onFailure { err ->
                    showToast("Spintax failed: ${err.message}", isError = true)
                }
            } finally {
                _state.update { it.copy(spintaxLoadingField = null) }
            }
        }
    }

    fun runAiSpamCheck() {
        val st = _state.value
        if (st.spamAiLoading) return
        viewModelScope.launch {
            val summary = st.allRows.firstOrNull { it.rowIndex == st.testSampleRowId } ?: st.allRows.firstOrNull()
            val row = summary?.let { db.loadLeadRow(st.activeCampaign.id, it.rowIndex) }
            val emailH = st.activeCampaign.targetEmailHeader
            val toAddr = row?.data?.get(emailH) ?: "lead@example.com"
            val (subj, body) = if (row != null) resolveNextSubjectAndBodyForRow(row, toAddr) else subjectField.value.text to plainBodyField.value.text
            val plainBody = if (st.htmlMode) TemplateEngine.htmlToPlainText(body) else body
            val prompt = st.prompts.spamCheck.replace("[EMAIL_TEXT]", "Subject: $subj\n\n$plainBody")

            _state.update { it.copy(spamAiLoading = true, spamAiActionLabel = "Running ${st.activeProvider.label} spam check…") }
            try {
                val cfg = st.providerConfigs[st.activeProvider] ?: ProviderConfig()
                val res = AiClients.generateWithRotation(st.activeProvider, cfg.keys, cfg.selectedModel, prompt)
                res.onSuccess { comp ->
                    updateProviderConfig(st.activeProvider) { it.copy(keys = comp.updatedKeys) }
                    _state.update { it.copy(spamCheckAiResult = comp.text) }
                }.onFailure { err ->
                    showToast("AI Spam Check failed: ${err.message}", isError = true)
                }
            } finally {
                _state.update { it.copy(spamAiLoading = false, spamAiActionLabel = "") }
            }
        }
    }

    fun suggestSpamReplacement(term: String) {
        val st = _state.value
        if (term in st.loadingSpamTerms) return
        val body = if (st.htmlMode) htmlCodeField.value.text else plainBodyField.value.text
        val prompt = "Suggest one natural, low-spam replacement word or short phrase for \"$term\" in this cold email context. Reply ONLY with the replacement phrase, nothing else.\n\nSubject: ${subjectField.value.text}\nBody:\n$body"
        _state.update { it.copy(loadingSpamTerms = it.loadingSpamTerms + term) }
        viewModelScope.launch {
            try {
                val cfg = st.providerConfigs[st.activeProvider] ?: ProviderConfig()
                val res = AiClients.generateWithRotation(st.activeProvider, cfg.keys, cfg.selectedModel, prompt)
                res.onSuccess { comp ->
                    updateProviderConfig(st.activeProvider) { it.copy(keys = comp.updatedKeys) }
                    val clean = comp.text.trim().removeSurrounding("\"")
                    _state.update { it.copy(termSuggestions = it.termSuggestions + (term to clean)) }
                }.onFailure { err ->
                    showToast("AI suggestion failed: ${err.message}", isError = true)
                }
            } finally {
                _state.update { it.copy(loadingSpamTerms = it.loadingSpamTerms - term) }
            }
        }
    }

    fun replaceSpamTerm(oldTerm: String, replacement: String) {
        val regex = Regex("\\b${Regex.escape(oldTerm)}\\b", RegexOption.IGNORE_CASE)
        val newSubj = regex.replace(subjectField.value.text, replacement)
        onSubjectChange(TextFieldValue(newSubj))
        if (_state.value.htmlMode) {
            onHtmlCodeChange(TextFieldValue(regex.replace(htmlCodeField.value.text, replacement)))
        } else {
            onPlainBodyChange(TextFieldValue(regex.replace(plainBodyField.value.text, replacement)))
        }
        _state.update { it.copy(termSuggestions = it.termSuggestions - oldTerm) }
        showToast("Replaced \"$oldTerm\" → \"$replacement\"")
    }

    fun suggestCleanerVersion() {
        val st = _state.value
        val curSubj = subjectField.value.text
        val curBody = if (st.htmlMode) htmlCodeField.value.text else plainBodyField.value.text
        val prompt = """Rewrite this cold email subject and body to eliminate spam triggers while keeping a human 1:1 tone.
CRITICAL: Preserve ALL {tokens}, {spintax|groups}, and HTML tags untouched.
Respond ONLY with:
<subject>...</subject>
<body>...</body>

Subject: $curSubj
Body:
$curBody"""
        _state.update { it.copy(spamAiLoading = true, spamAiActionLabel = "Drafting cleaner rewrite with ${st.activeProvider.label}…") }
        viewModelScope.launch {
            try {
                val cfg = st.providerConfigs[st.activeProvider] ?: ProviderConfig()
                val res = AiClients.generateWithRotation(st.activeProvider, cfg.keys, cfg.selectedModel, prompt)
                res.onSuccess { comp ->
                    updateProviderConfig(st.activeProvider) { it.copy(keys = comp.updatedKeys) }
                    val parsed = AiClients.parseSubjectAndBody(comp.text)
                    if (!TemplateEngine.validatePreservedMarkers(curSubj, parsed.subject) ||
                        !TemplateEngine.validatePreservedMarkers(curBody, parsed.body)
                    ) {
                        showToast("AI rewrite dropped a {token}; please regenerate.", isError = true)
                    } else {
                        _state.update {
                            it.copy(
                                spamRewriteSuggestion = AiSpamSuggestion(
                                    subject = parsed.subject,
                                    body = parsed.body,
                                    previousSubject = curSubj,
                                    previousBody = curBody
                                )
                            )
                        }
                    }
                }.onFailure { err ->
                    showToast("Rewrite failed: ${err.message}", isError = true)
                }
            } finally {
                _state.update { it.copy(spamAiLoading = false, spamAiActionLabel = "") }
            }
        }
    }

    fun applySpamSuggestion(useSubj: Boolean, useBody: Boolean) {
        val sug = _state.value.spamRewriteSuggestion ?: return
        if (useSubj) onSubjectChange(TextFieldValue(sug.subject))
        if (useBody) {
            if (_state.value.htmlMode) onHtmlCodeChange(TextFieldValue(sug.body))
            else onPlainBodyChange(TextFieldValue(sug.body))
        }
        showToast("Applied cleaner rewrite")
    }

    fun undoSpamSuggestion() {
        val sug = _state.value.spamRewriteSuggestion ?: return
        onSubjectChange(TextFieldValue(sug.previousSubject))
        if (_state.value.htmlMode) onHtmlCodeChange(TextFieldValue(sug.previousBody))
        else onPlainBodyChange(TextFieldValue(sug.previousBody))
        _state.update { it.copy(spamRewriteSuggestion = null) }
        showToast("Reverted rewrite")
    }

    fun dismissSpamSuggestion() = _state.update { it.copy(spamRewriteSuggestion = null) }

    fun toggleAiOutreachPanel() {
        _state.update { it.copy(aiPanelOpen = !it.aiPanelOpen) }
    }

    fun setAiResearchSource(useWebSearch: Boolean) {
        val prompts = _state.value.prompts
        _state.update {
            it.copy(
                aiUseWebSearch = useWebSearch,
                aiPromptText = if (useWebSearch) prompts.outreach else prompts.outreachFallback
            )
        }
    }

    fun updateAiPromptText(text: String) = _state.update { it.copy(aiPromptText = text) }

    fun resetAiPromptToDefault() {
        val st = _state.value
        val def = if (st.aiUseWebSearch && st.activeProvider == ProviderId.GEMINI) st.prompts.outreach else st.prompts.outreachFallback
        _state.update { it.copy(aiPromptText = def) }
    }

    fun updateAiSenderName(name: String) {
        _state.update { it.copy(outreachSenderName = name) }
        viewModelScope.launch { repo.edit { it[SettingsRepository.OUTREACH_SENDER_NAME] = name } }
    }

    fun updateAiDraftOutput(text: String) = _state.update { it.copy(aiDraftOutput = text) }

    fun generateAiOutreachForRow(row: LeadRowItem) {
        val st = _state.value
        val camp = st.activeCampaign
        val domLabel = (row.data[camp.domainHeader] ?: "").ifBlank {
            row.data[camp.targetEmailHeader]?.substringAfter('@', "") ?: "Store #${row.rowIndex}"
        }
        val details = row.data.entries.filter { it.value.isNotBlank() }.joinToString("\n") { "${it.key}: ${it.value}" }

        val mainPrompt = st.aiPromptText
            .replace("{{domain}}", domLabel)
            .replace("{{details}}", details)
        val fallbackPrompt = st.prompts.outreachFallback
            .replace("{{domain}}", domLabel)
            .replace("{{details}}", details)

        _state.update { it.copy(aiLoading = true) }
        viewModelScope.launch {
            val cfg = st.providerConfigs[st.activeProvider] ?: ProviderConfig()
            val useSearch = st.aiUseWebSearch && st.activeProvider == ProviderId.GEMINI
            val res = AiClients.generateWithRotation(
                provider = st.activeProvider,
                keys = cfg.keys,
                model = cfg.selectedModel,
                prompt = mainPrompt,
                fallbackPrompt = fallbackPrompt,
                useSearchGrounding = useSearch
            )
            _state.update { it.copy(aiLoading = false) }
            res.onSuccess { comp ->
                updateProviderConfig(st.activeProvider) { it.copy(keys = comp.updatedKeys) }
                _state.update { it.copy(aiDraftOutput = comp.text) }
                if (comp.usedFallbackNotice) {
                    showToast("Web search quota hit — drafted from CSV details")
                }
            }.onFailure { err ->
                showToast("AI Outreach error: ${err.message}", isError = true)
            }
        }
    }

    fun sendAiOutreachDraft(context: Context, row: LeadRowItem) {
        val st = _state.value
        val parsed = AiClients.parseSubjectAndBody(st.aiDraftOutput)
        val sender = st.outreachSenderName.trim()
        val finalBody = if (sender.isNotEmpty()) "${parsed.body}\n\n$sender" else parsed.body
        val emailH = st.activeCampaign.targetEmailHeader
        val rawTo = row.data[emailH] ?: TemplateEngine.extractContactEmail(st.aiDraftOutput)
        val toAddr = TemplateEngine.cleanEmails(rawTo, st.activeCampaign.restrictRecipientsToFilter, emailH, st.activeCampaign.filters)
        if (toAddr.isBlank()) {
            showToast("No recipient email found for this lead", isError = true)
            return
        }
        val ok = EmailIntentHelper.launchMailto(context, toAddr, parsed.subject, finalBody)
        if (!ok) {
            showToast("No email app found", isError = true)
            return
        }
        viewModelScope.launch {
            recordProcessedSend(listOf(row.rowIndex), LeadDeduplicator.splitAddresses(toAddr), context)
            _state.update { it.copy(aiDraftOutput = "") }
        }
    }

    // ---------- Dedupe & Email Validity ----------

    fun setDedupeConfig(enabled: Boolean, matchDomains: Boolean) {
        _state.update { it.copy(dedupeEnabled = enabled, dedupeMatchDomains = matchDomains) }
        viewModelScope.launch {
            repo.edit {
                it[SettingsRepository.DEDUPE_ENABLED] = enabled
                it[SettingsRepository.DEDUPE_MATCH_DOMAINS] = matchDomains
            }
        }
        recomputeQueue()
    }

    fun skipAllPreviouslyContacted() {
        val st = _state.value
        val toSkip = st.allRows.filter { it.state == RowState.PENDING && isRowContacted(it) }.map { it.rowIndex }
        if (toSkip.isEmpty()) {
            showToast("No previously contacted pending leads found")
            return
        }
        viewModelScope.launch {
            startBusy("Skipping ${toSkip.size} contacted leads…", 0.5f)
            try {
                db.updateRowStates(st.activeCampaign.id, toSkip, RowState.SKIPPED)
                val skipSet = toSkip.toSet()
                _state.update { cur ->
                    val updated = cur.allRows.map { if (it.rowIndex in skipSet) it.copy(state = RowState.SKIPPED) else it }
                    cur.copy(allRows = updated, rowByIndex = emptyMap())
                }
                recomputeQueue()
                showToast("Skipped ${toSkip.size} contacted leads")
            } finally {
                endBusy()
            }
        }
    }

    fun clearContactHistory() {
        viewModelScope.launch {
            startBusy("Clearing contact history…")
            try {
                db.clearSentHistory()
                _state.update { it.copy(sentEmailHistory = emptyMap(), sentDomainHistory = emptyMap()) }
                recomputeQueue()
                showToast("Cleared contact dedupe history")
            } finally {
                endBusy()
            }
        }
    }

    fun setValidityEnabled(enabled: Boolean) {
        _state.update { it.copy(validityEnabled = enabled) }
        viewModelScope.launch { repo.edit { it[SettingsRepository.VALIDITY_ENABLED] = enabled } }
    }

    fun runValidityCheck() {
        val st = _state.value
        val emailH = st.activeCampaign.targetEmailHeader
        if (emailH.isBlank()) {
            showToast("Select a Target Email Column first", isError = true)
            return
        }
        val targets = st.allRows.filter { it.state == RowState.PENDING }.mapNotNull { row ->
            val e = LeadDeduplicator.splitAddresses(row.email).firstOrNull()
            if (e != null) row.rowIndex to e else null
        }
        if (targets.isEmpty()) {
            showToast("No pending emails to validate")
            return
        }
        cancelValidityFlag = false
        _state.update { it.copy(isCheckingValidity = true, validityProgress = "0 / ${targets.size}") }
        validityJob = viewModelScope.launch {
            EmailValidator.checkBatch(
                items = targets,
                batchSize = 200,
                onBatchDone = { done, total, chunk ->
                    val dbMap = chunk.mapValues { it.value.dbValue }
                    db.updateRowValidityBatch(st.activeCampaign.id, dbMap)
                    _state.update { cur ->
                        val updated = cur.allRows.map { r ->
                            val stVal = dbMap[r.rowIndex]
                            if (stVal != null) r.copy(validityStatus = stVal) else r
                        }
                        cur.copy(
                            validityProgress = "$done / $total",
                            allRows = updated,
                            rowByIndex = emptyMap()
                        )
                    }
                },
                isCancelled = { cancelValidityFlag }
            )
            _state.update { it.copy(isCheckingValidity = false, validityProgress = "") }
            recomputeQueue()
            showToast(if (cancelValidityFlag) "Validity check stopped" else "Email validity check finished")
        }
    }

    fun cancelValidityCheck() {
        cancelValidityFlag = true
    }

    // ---------- Upcoming Preview & Visual Saved Colors/Blocks ----------

    fun updateUpcomingConfig(config: UpcomingPreviewConfig) {
        val clean = config.copy(count = config.count.coerceAtLeast(2))
        _state.update { it.copy(upcomingConfig = clean) }
        viewModelScope.launch {
            repo.edit {
                it[SettingsRepository.UPCOMING_ENABLED] = clean.enabled
                it[SettingsRepository.UPCOMING_COUNT] = clean.count
                it[SettingsRepository.UPCOMING_COLUMNS_JSON] = repo.serializeStringList(clean.columns)
            }
        }
    }

    fun saveCustomColor(hex: String) {
        val clean = hex.trim().uppercase(Locale.ROOT)
        if (!clean.startsWith("#") || (clean.length != 7 && clean.length != 9)) return
        val updated = (_state.value.savedColors + clean).distinct().takeLast(12)
        _state.update { it.copy(savedColors = updated) }
        viewModelScope.launch { repo.edit { it[SettingsRepository.SAVED_COLORS_JSON] = repo.serializeStringList(updated) } }
    }

    fun saveReusableBlock(name: String, html: String) {
        if (html.toByteArray().size > 20 * 1024) {
            showToast("Block exceeds 20KB limit", isError = true)
            return
        }
        val block = SavedBlock(name = name.trim().ifEmpty { "Block ${_state.value.savedBlocks.size + 1}" }, html = html)
        val updated = (_state.value.savedBlocks + block).takeLast(20)
        _state.update { it.copy(savedBlocks = updated) }
        viewModelScope.launch { repo.edit { it[SettingsRepository.SAVED_BLOCKS_JSON] = repo.serializeSavedBlocks(updated) } }
        showToast("Saved block \"${block.name}\"")
    }

    fun deleteSavedBlock(id: String) {
        val updated = _state.value.savedBlocks.filterNot { it.id == id }
        _state.update { it.copy(savedBlocks = updated) }
        viewModelScope.launch { repo.edit { it[SettingsRepository.SAVED_BLOCKS_JSON] = repo.serializeSavedBlocks(updated) } }
    }

    // ---------- Owner Mode ----------

    fun setOwnerModalOpen(open: Boolean) = _state.update { it.copy(ownerModalOpen = open) }

    fun updateOwnerConfig(transform: (OwnerModeConfig) -> OwnerModeConfig) {
        val updated = transform(_state.value.ownerConfig)
        _state.update { it.copy(ownerConfig = updated) }
        viewModelScope.launch { repo.edit { it[SettingsRepository.OWNER_CONFIG_JSON] = repo.serializeOwnerConfig(updated) } }
    }

    fun importOwnerEmails(rawText: String, onResult: (Int, Int, List<OwnerImportSkip>, String?) -> Unit) {
        val res = OwnerMailParser.parse(rawText)
        if (res.error != null || res.entries.isEmpty()) {
            onResult(0, 0, res.skipped, res.error ?: "No valid entries found.")
            return
        }
        viewModelScope.launch {
            val (stored, replaced) = db.upsertOwnerEmails(res.entries)
            val all = db.loadOwnerEmails()
            _state.update { it.copy(ownerEmails = all, ownerConfig = it.ownerConfig.copy(enabled = true)) }
            repo.edit { it[SettingsRepository.OWNER_CONFIG_JSON] = repo.serializeOwnerConfig(_state.value.ownerConfig) }
            onResult(stored, replaced, res.skipped, null)
        }
    }

    fun sendOwnerQueueEmail(context: Context, entry: DocMailEntry) {
        val cfg = _state.value.ownerConfig
        val sigs = cfg.signatures.filter { it.isNotBlank() }
        val sig = if (sigs.isNotEmpty()) {
            if (cfg.rotateSignatures && sigs.size > 1) {
                if (cfg.signatureRotationMode == "random") sigs[Random.nextInt(sigs.size)]
                else sigs[cfg.signatureIndex % sigs.size]
            } else sigs.first()
        } else ""
        val body = if (sig.isNotBlank()) "${entry.body}\n\n$sig" else entry.body

        val ok = EmailIntentHelper.launchMailto(context, entry.email, entry.subject, body)
        if (!ok) {
            showToast("No email app found", isError = true)
            return
        }
        viewModelScope.launch {
            db.updateOwnerEmailState(entry.email, RowState.PROCESSED)
            db.recordAnalyticsEvents(1)
            db.recordSentEmails(listOf(entry.email))
            val newTier = _state.value.lifetimeTierCount + 1
            val nextSigIdx = if (cfg.rotateSignatures && cfg.signatureRotationMode != "random") cfg.signatureIndex + 1 else cfg.signatureIndex
            updateOwnerConfig { it.copy(signatureIndex = nextSigIdx) }
            repo.edit { it[SettingsRepository.LIFETIME_TIER_COUNT] = newTier }
            val all = db.loadOwnerEmails()
            val analytics = db.loadAnalyticsEvents()
            val (se, sd) = db.loadSentHistory()
            _state.update { it.copy(ownerEmails = all, analyticsTimestamps = analytics, lifetimeTierCount = newTier, sentEmailHistory = se, sentDomainHistory = sd) }
        }
    }

    fun skipOwnerQueueEmail(email: String) {
        viewModelScope.launch {
            db.updateOwnerEmailState(email, RowState.SKIPPED)
            _state.update { it.copy(ownerEmails = db.loadOwnerEmails()) }
        }
    }

    fun clearOwnerEmails() {
        viewModelScope.launch {
            db.clearOwnerEmails()
            _state.update { it.copy(ownerEmails = emptyMap()) }
            showToast("Cleared imported owner emails")
        }
    }

    // ---------- Backup, Wipe & CSV Export ----------

    fun wipeWorkspaceData() {
        viewModelScope.launch {
            startBusy("Wiping workspace data…", 0.5f)
            try {
                db.wipeWorkspaceData()
                repo.wipeWorkspaceData()
                val def = CampaignSnapshot(id = "default", name = "Default Campaign")
                db.upsertCampaign(def)
                withContext(Dispatchers.Main) {
                    subjectField.value = TextFieldValue("")
                    plainBodyField.value = TextFieldValue("")
                    htmlCodeField.value = TextFieldValue("")
                }
                _state.update {
                    it.copy(
                        templates = emptyList(),
                        activeTemplateId = "",
                        campaigns = listOf(def),
                        activeCampaign = def,
                        allRows = emptyList(),
                        rowByIndex = emptyMap(),
                        activeQueueIndices = emptyList(),
                        processedFilteredIndices = emptyList(),
                        sendCounter = 0,
                        isDraftUnsynced = false
                    )
                }
                showToast("Workspace data wiped (Analytics & Dedupe kept)")
            } finally {
                endBusy()
            }
        }
    }

    fun exportFullBackup(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            startBusy("Preparing backup JSON…", 0.25f)
            try {
                val st = _state.value
                val historyTriples = st.sentEmailHistory.entries.map { (e, ts) ->
                    Triple(e, LeadDeduplicator.extractDomain(e), ts)
                }
                val payload = FullBackupPayload(
                    templates = st.templates,
                    activeTemplateId = st.activeTemplateId,
                    subject = subjectField.value.text,
                    body = plainBodyField.value.text,
                    html = htmlCodeField.value.text,
                    htmlMode = st.htmlMode,
                    targetEmailHeader = st.activeCampaign.targetEmailHeader,
                    domainHeader = st.activeCampaign.domainHeader,
                    userName = st.userName,
                    prompts = st.prompts,
                    providerConfigs = st.providerConfigs,
                    activeProvider = st.activeProvider,
                    analyticsTimestamps = st.analyticsTimestamps,
                    lifetimeTierCount = st.lifetimeTierCount,
                    sentHistoryEmails = historyTriples,
                    activeCampaignName = st.activeCampaign.name,
                    activeHeaders = st.activeCampaign.headers,
                    activeRows = db.loadCampaignRows(st.activeCampaign.id).map { it.data }
                )
                startBusy("Writing backup file (${st.allRows.size} leads)…", 0.7f)
                getApplication<Application>().contentResolver.openOutputStream(uri)?.use {
                    BackupExporter.exportFullBackup(payload, it)
                }
                withContext(Dispatchers.Main) { showToast("Full backup exported!") }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) { showToast("Backup failed: ${e.message}", isError = true) }
            } finally {
                endBusy()
            }
        }
    }

    fun importFullBackup(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            startBusy("Reading backup file…", 0.15f)
            try {
                val payload = getApplication<Application>().contentResolver.openInputStream(uri)?.use {
                    BackupExporter.importFullBackup(it)
                } ?: throw Exception("Could not open backup")

                startBusy("Restoring templates & settings…", 0.45f)
                repo.putFastString(SettingsRepository.FAST_SUBJECT_DRAFT, payload.subject)
                repo.putFastString(SettingsRepository.FAST_BODY_DRAFT, payload.body)
                repo.putFastString(SettingsRepository.FAST_HTML_DRAFT, payload.html)
                repo.saveFastSendCounters(payload.sendCounter, payload.lifetimeTierCount, 0, 0)
                repo.edit {
                    if (payload.templates.isNotEmpty()) {
                        it[SettingsRepository.TEMPLATES_JSON] = repo.serializeTemplates(payload.templates)
                    }
                    if (payload.activeTemplateId.isNotBlank()) {
                        it[SettingsRepository.ACTIVE_TEMPLATE_ID] = payload.activeTemplateId
                    }
                    it[SettingsRepository.SUBJECT_DRAFT] = payload.subject
                    it[SettingsRepository.BODY_DRAFT] = payload.body
                    it[SettingsRepository.HTML_DRAFT] = payload.html
                    it[SettingsRepository.HTML_MODE] = payload.htmlMode
                    if (payload.userName.isNotBlank()) {
                        it[SettingsRepository.USER_NAME] = payload.userName
                    }
                    it[SettingsRepository.PROMPTS_JSON] = repo.serializePrompts(payload.prompts)
                    it[SettingsRepository.PROVIDERS_JSON] = repo.serializeProviders(payload.providerConfigs)
                    it[SettingsRepository.ACTIVE_PROVIDER] = payload.activeProvider.id
                    if (payload.lifetimeTierCount > 0) {
                        it[SettingsRepository.LIFETIME_TIER_COUNT] = payload.lifetimeTierCount
                    }
                    if (payload.normalSignatures.isNotEmpty()) {
                        it[SettingsRepository.NORMAL_SIGNATURES_JSON] = repo.serializeStringList(payload.normalSignatures)
                    }
                    it[SettingsRepository.SEND_COUNTER] = payload.sendCounter
                }

                startBusy("Restoring ${payload.activeRows.size} leads & history…", 0.75f)
                if (payload.analyticsTimestamps.isNotEmpty()) {
                    db.clearAnalyticsEvents()
                    for (ts in payload.analyticsTimestamps) db.recordAnalyticsEvents(1, ts)
                }
                if (payload.sentHistoryEmails.isNotEmpty()) {
                    for ((e, _, ts) in payload.sentHistoryEmails) {
                        db.recordSentEmails(listOf(e), ts)
                    }
                }
                if (payload.activeRows.isNotEmpty()) {
                    val camp = _state.value.activeCampaign.copy(
                        name = payload.activeCampaignName.ifBlank { _state.value.activeCampaign.name },
                        headers = payload.activeHeaders,
                        targetEmailHeader = payload.targetEmailHeader,
                        domainHeader = payload.domainHeader,
                        filters = payload.filters,
                        filterMatchMode = payload.filterMatchMode,
                        filterStrictMode = payload.filterStrictMode
                    )
                    db.upsertCampaign(camp)
                    db.replaceCampaignRows(camp.id, camp.headers, payload.activeRows, camp.targetEmailHeader, camp.domainHeader)
                    if (payload.rowStates.isNotEmpty()) {
                        payload.rowStates.entries
                            .groupBy({ it.value }, { it.key })
                            .forEach { (rowState, indices) ->
                                db.updateRowStates(camp.id, indices, rowState)
                            }
                    }
                } else if (payload.filters.isNotEmpty()) {
                    val camp = _state.value.activeCampaign.copy(
                        filters = payload.filters,
                        filterMatchMode = payload.filterMatchMode,
                        filterStrictMode = payload.filterStrictMode
                    )
                    db.upsertCampaign(camp)
                }
                loadInitialData()
                withContext(Dispatchers.Main) { showToast("Backup restored successfully (${payload.activeRows.size} leads)!") }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) { showToast("Restore failed: ${e.message}", isError = true) }
            } finally {
                endBusy()
            }
        }
    }
}
