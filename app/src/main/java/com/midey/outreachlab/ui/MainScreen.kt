package com.midey.outreachlab.ui

import android.app.Activity
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.midey.outreachlab.data.RowState
import com.midey.outreachlab.ui.components.ConfettiOverlay
import com.midey.outreachlab.ui.components.GlowProgressBar
import com.midey.outreachlab.ui.components.GlowSkeletonBox
import com.midey.outreachlab.ui.components.ToastHostBanner
import com.midey.outreachlab.ui.theme.LocalGlowPalette
import com.midey.outreachlab.ui.theme.parseHexColorOrNull
import com.midey.outreachlab.utils.BiometricHelper
import com.midey.outreachlab.utils.CrashRecoveryManager
import com.midey.outreachlab.utils.VictoryCardRenderer

private enum class MainDestination(val label: String) {
    SEND("Send"),
    QUEUE("Queue"),
    LEADS("Leads"),
    SETTINGS("Settings")
}

@Composable
private fun LeadTabSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    val p = LocalGlowPalette.current
    Surface(
        color = p.surface1,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, p.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                color = p.textPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
            content()
        }

    }
}

@Composable
private fun QueueScreenContent(vm: OutreachViewModel, state: WorkspaceUiState) {
    LeadTabSection(title = "Queue & filters") {
        QueueAndFiltersContent(vm = vm, state = state)
    }

    LeadTabSection(title = "Next lead") {
        if (state.ownerConfig.useOwnerQueueInNormalMode && state.ownerEmails.isNotEmpty()) {
            OwnerQueuePreviewSection(vm = vm, state = state)
        } else {
            NextRowPreviewSection(vm = vm, state = state)
        }
    }
}

@Composable
private fun VirtualizedLeadList(state: WorkspaceUiState) {
    val p = LocalGlowPalette.current
    var query by remember { mutableStateOf("") }
    val filteredRows = remember(query, state.allRows) {
        val q = query.trim()
        if (q.isEmpty()) state.allRows
        else state.allRows.filter { row ->
            "#${row.rowIndex}".contains(q, true) ||
                row.data.values.any { it.contains(q, true) }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Search leads") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = "${filteredRows.size} leads",
            style = MaterialTheme.typography.bodySmall,
            color = p.textMuted
        )
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 180.dp, max = 430.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(filteredRows, key = { it.rowIndex }) { row ->
                val primary = row.data.entries.firstOrNull { it.value.isNotBlank() }
                val secondary = row.data.entries.drop(1).firstOrNull { it.value.isNotBlank() }
                Surface(
                    color = p.surface2,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = p.sky.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "#${row.rowIndex}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = p.sky
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = primary?.value?.ifBlank { "Lead #${row.rowIndex}" } ?: "Lead #${row.rowIndex}",
                                color = p.textPrimary,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (secondary != null) {
                                Text(
                                    text = secondary.value,
                                    color = p.textMuted,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OutreachLabRoot(vm: OutreachViewModel) {
    val state by vm.state.collectAsState()
    val context = LocalContext.current

    if (!state.isInitialized) {
        StartupSplashScreen(
            progress = state.startupProgress,
            statusText = state.startupStatusText
        )
        return
    }

    if (state.inRecoveryMode) {
        val report = remember(state.inRecoveryMode) { CrashRecoveryManager.getLastCrashReport(context) }
        if (report != null) {
            RecoveryScreen(
                report = report,
                onResetTransientUi = { vm.resetTransientUiRecovery() },
                onContinue = { vm.clearRecoveryAndContinue() }
            )
            return
        }
    }

    if ((state.pinGateEnabled || state.biometricEnabled) && !state.isPinUnlocked) {
        PinGateScreen(
            showPinPad = state.pinGateEnabled,
            isBiometricAvailable = state.biometricEnabled && BiometricHelper.isBiometricAvailable(context),
            onVerifyPin = { vm.verifyEnteredPin(it) },
            onBiometricClick = {
                BiometricHelper.authenticate(
                    context = context,
                    onSuccess = { vm.unlockSession() },
                    onError = { err -> vm.showToast(err, isError = true) }
                )
            },
            onUnlockSuccess = { vm.unlockSession() }
        )
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            ToastHostBanner(toast = state.currentToast, onDismiss = { vm.dismissToast() })
        }
        return
    }

    if (!state.disclaimerAccepted) {
        DisclaimerScreen(
            onAccept = { vm.acceptDisclaimer() },
            onDecline = { (context as? Activity)?.finish() }
        )
        return
    }

    if (state.isLoadingRows) {
        StartupSplashScreen(
            progress = state.startupProgress.coerceAtLeast(0.45f),
            statusText = state.startupStatusText.ifBlank { "Loading workspace & leads…" }
        )
        return
    }

    MainScreen(vm = vm, state = state)
}

@Composable
private fun StartupSplashScreen(
    progress: Float,
    statusText: String
) {
    val p = LocalGlowPalette.current
    val pct = (progress.coerceIn(0f, 1f) * 100).toInt()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(p.bgApp)
            .systemBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = p.surface1,
            border = BorderStroke(1.dp, p.sky.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 360.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(p.sky.copy(alpha = 0.14f))
                        .border(1.dp, p.sky.copy(alpha = 0.5f), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.MailOutline,
                        contentDescription = null,
                        tint = p.sky,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Text(
                    text = "Midey Outreach Lab",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = p.textPrimary
                )
                Text(
                    text = "Preparing campaigns, leads & active queue",
                    style = MaterialTheme.typography.bodySmall,
                    color = p.textMuted
                )
                GlowProgressBar(
                    progress = progress.coerceIn(0f, 1f),
                    height = 7.dp,
                    color = p.sky,
                    trackColor = p.surface2
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = statusText,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        color = p.sky,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    Text(
                        text = "$pct%",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = p.textPrimary
                    )
                }
                Spacer(Modifier.height(2.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    GlowSkeletonBox(height = 10.dp)
                    GlowSkeletonBox(height = 10.dp, modifier = Modifier.fillMaxWidth(0.75f))
                }
            }
        }
    }
}

@Composable
fun MainScreen(
    vm: OutreachViewModel,
    state: WorkspaceUiState
) {
    val p = LocalGlowPalette.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var selectedDestination by remember { mutableStateOf(MainDestination.SEND) }
    var previousDestination by remember { mutableStateOf(MainDestination.SEND) }
    var settingsSectionToOpen by remember { mutableStateOf<Int?>(null) }
    val sendScrollState = rememberScrollState()
    val queueScrollState = rememberScrollState()
    val leadsScrollState = rememberScrollState()
    var showExitDialog by remember { mutableStateOf(false) }
    val nextIdx = state.activeQueueIndices.firstOrNull()
    val ownerPending = state.ownerEmails.values.firstOrNull { it.rowState == RowState.PENDING }
    val ownerModeActive = (state.ownerConfig.useOwnerQueueInNormalMode || state.ownerConfig.useMovableSendQueue) && ownerPending != null
    val limitBlocked = state.sendLimit.enabled && state.sendLimit.stopAtLimit && state.sendLimit.sentInBatch >= state.sendLimit.limitCount

    LaunchedEffect(Unit) {
        CrashRecoveryManager.markHealthyStartup(context)
    }

    val flattener = remember(context) { HtmlClipboardFlattener(context) }
    LaunchedEffect(flattener) {
        vm.webViewHtmlFlattener = { html -> flattener.flatten(html) }
    }

    var showWipeDialog by remember { mutableStateOf(false) }
    var showVictoryModal by remember { mutableStateOf(false) }
    var showDisclaimerSheet by remember { mutableStateOf(false) }
    var confettiActiveKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(state.confettiTrigger) {
        if (state.confettiTrigger > 0) confettiActiveKey = state.confettiTrigger
    }

    BackHandler(enabled = selectedDestination == MainDestination.SEND && state.aiPanelOpen) {
        vm.toggleAiOutreachPanel()
    }
    BackHandler(enabled = selectedDestination == MainDestination.SEND && !state.aiPanelOpen) {
        showExitDialog = true
    }
    BackHandler(enabled = selectedDestination != MainDestination.SEND && settingsSectionToOpen == null) {
        selectedDestination = previousDestination
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        uri?.let { vm.exportFullBackup(it) }
    }
    val importBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri?.let { vm.importFullBackup(it) }
    }
    val leadFilePickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let { picked ->
            val resolvedName = runCatching {
                context.contentResolver.query(
                    picked,
                    arrayOf(OpenableColumns.DISPLAY_NAME),
                    null,
                    null,
                    null
                )?.use { c ->
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (c.moveToFirst() && idx >= 0) c.getString(idx) else null
                }
            }.getOrNull() ?: picked.lastPathSegment?.substringAfterLast('/') ?: "leads.csv"
            vm.ingestFileUri(picked, resolvedName)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(p.bgApp)
            .imePadding()
    ) {
            Column(modifier = Modifier.fillMaxSize()) {
                StickyTopHeader(
                    screenTitle = when (selectedDestination) {
                        MainDestination.SEND -> "Send"
                        MainDestination.QUEUE -> "Queue"
                        MainDestination.LEADS -> "Leads"
                        MainDestination.SETTINGS -> "Settings"
                    },
                    screenSubtitle = when (selectedDestination) {
                        MainDestination.SEND -> "Outreach Lab"
                        MainDestination.QUEUE -> "${state.totalPendingCount} pending · ${state.totalProcessedCount} done"
                        MainDestination.LEADS -> "${state.allRows.size} leads"
                        MainDestination.SETTINGS -> "App preferences"
                    },
                    userName = state.userName,
                    isDarkMode = p.isDark,
                    dragUnlocked = state.dragSendUnlocked,
                    onToggleTheme = { vm.toggleDarkMode(p.isDark) },
                    onDoubleTapTheme = { vm.resetDragPosition() },
                    onDoubleTapTitle = { vm.toggleDragSendUnlocked() },
                    onOpenProfile = {
                        previousDestination = selectedDestination
                        settingsSectionToOpen = 8
                        selectedDestination = MainDestination.SETTINGS
                    },
                    onRequestWipe = { showWipeDialog = true }
                )

                val globalActive = state.isBusyOperation || state.isParsingFile || state.isCheckingValidity ||
                    state.isTestingAiKeys || state.aiLoading || state.spamAiLoading ||
                    state.isPreparingSend || state.spintaxLoadingField != null
                if (globalActive) {
                    val globalFrac = when {
                        state.isBusyOperation -> state.busyOperationFraction
                        state.isParsingFile -> state.parseProgressFraction
                        state.isTestingAiKeys -> state.aiKeyProgressFraction
                        else -> null
                    }
                    GlowProgressBar(
                        progress = globalFrac,
                        height = 2.5.dp,
                        color = p.sky,
                        trackColor = p.surface2
                    )
                }

                when (selectedDestination) {
                    MainDestination.SETTINGS -> SettingsDrawerSheet(
                        vm = vm,
                        state = state,
                        initialExpandedSection = settingsSectionToOpen,
                        embedded = true,
                        modifier = Modifier.weight(1f),
                        onCloseDrawer = {},
                        onOpenVictoryCard = { showVictoryModal = true },
                        onOpenDisclaimer = { showDisclaimerSheet = true },
                        onPickLeadFile = {
                            runCatching { leadFilePickerLauncher.launch("*/*") }
                                .onFailure { vm.showToast("Unable to open file picker: ${it.message}", isError = true) }
                        },
                        onBackupExport = { exportBackupLauncher.launch("midey_outreach_backup.json") },
                        onBackupRestore = { importBackupLauncher.launch(arrayOf("application/json", "*/*")) }
                    )
                    else -> {
                        val scrollState = when (selectedDestination) {
                            MainDestination.SEND -> sendScrollState
                            MainDestination.QUEUE -> queueScrollState
                            MainDestination.LEADS -> leadsScrollState
                            MainDestination.SETTINGS -> sendScrollState
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .verticalScroll(scrollState)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            when (selectedDestination) {
                                MainDestination.SEND -> {
                                    if (state.aiPanelOpen) {
                                        AIOutreachPanel(
                                            vm = vm,
                                            state = state,
                                            onClose = {
                                                if (state.aiPanelOpen) vm.toggleAiOutreachPanel()
                                            }
                                        )
                                    } else {
                                        if (state.layout.showGreetingHeader) {
                                            GreetingBanner(
                                                visible = state.greetingVisible,
                                                greetingText = state.greetingText,
                                                autoVanishSeconds = state.layout.greetingDurationSeconds,
                                                onDismiss = { vm.dismissGreetingBanner() }
                                            )
                                        }
                                        if (state.layout.showSectionACard) {
                                            SendConsoleCard(vm = vm, state = state, flattener = flattener)
                                        }
                                        if (state.ownerConfig.useOwnerQueueInNormalMode && state.ownerEmails.isNotEmpty()) {
                                            OwnerQueuePreviewSection(vm = vm, state = state)
                                        } else {
                                            NextRowPreviewSection(vm = vm, state = state)
                                        }
                                        if (state.layout.showWeeklyVictoryCard) {
                                            WeeklyVictorySummarySection(
                                                userName = state.userName,
                                                analyticsTimestamps = state.analyticsTimestamps,
                                                lifetimeTotal = state.lifetimeTierCount,
                                                onOpenVictoryModal = { showVictoryModal = true }
                                            )
                                        }
                                        if (state.layout.showLifetimeTierFooter) {
                                            LifetimeTierFooter(
                                                lifetimeTotal = state.lifetimeTierCount,
                                                onCelebrate = { vm.triggerManualConfetti() }
                                            )
                                        }
                                    }
                                }
                                MainDestination.QUEUE -> QueueScreenContent(vm = vm, state = state)
                                MainDestination.LEADS -> {
                                    if (state.layout.showAnalyticsBoard) {
                                        AnalyticsBoard(
                                            sendTimestamps = state.analyticsTimestamps,
                                            ownerQuickAccess = state.ownerConfig.ownerQuickAccess,
                                            onSecretCode = { code -> vm.handleAnalyticsGateCode(code) },
                                            onConfirmBccPersistence = { persistent -> vm.setAutoBccPersistent(persistent) },
                                            onAdjustDay = { daysAgo, add, delta -> vm.adjustAnalyticsDay(daysAgo, add, delta) },
                                            onWipeAnalytics = { vm.wipeAllAnalytics() },
                                            onOpenOwnerMode = { vm.setOwnerModalOpen(true) }
                                        )
                                    }
                                    LeadTabSection(title = "Lead List / CSV") {
                                        DrawerLeadIngestSection(vm = vm, state = state, onPickLeadFile = {
                                            runCatching { leadFilePickerLauncher.launch("*/*") }
                                                .onFailure { vm.showToast("Unable to open file picker: ${it.message}", isError = true) }
                                        })
                                    }
                                    LeadTabSection(title = "Leads") {
                                        VirtualizedLeadList(state = state)
                                    }
                                    LeadTabSection(title = "CSV Lookup") {
                                        LeadLookupContent(state = state, onToast = { vm.showToast(it) })
                                    }
                                }
                                MainDestination.SETTINGS -> Unit
                            }

                            val showFloatingSend = state.dragSendUnlocked || state.hasCustomDragPos
                            Spacer(Modifier.height(if (showFloatingSend) 82.dp else 16.dp))
                        }
                    }
                }

                if (selectedDestination == MainDestination.SEND) {
                    Surface(
                        color = p.surface1,
                        tonalElevation = 3.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            FilledTonalButton(
                                onClick = {
                                    if (ownerModeActive && ownerPending != null) vm.skipOwnerQueueEmail(ownerPending.email)
                                    else if (nextIdx != null) vm.skipLead(nextIdx)
                                    else vm.showToast("No lead in queue to skip")
                                },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Text("Skip")
                            }
                            Button(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    if (ownerModeActive && ownerPending != null) vm.sendOwnerQueueEmail(context, ownerPending)
                                    else if (nextIdx != null) vm.sendCurrentLead(context, nextIdx)
                                    else vm.showToast("Load a CSV lead list first")
                                },
                                enabled = (nextIdx != null || ownerModeActive) && (!limitBlocked || ownerModeActive),
                                modifier = Modifier.weight(2f).height(48.dp)
                            ) {
                                Text("Send")
                            }
                        }
                    }
                }

                NavigationBar(modifier = Modifier.fillMaxWidth().navigationBarsPadding()) {
                    MainDestination.entries.forEach { destination ->
                        NavigationBarItem(
                            selected = selectedDestination == destination,
                            onClick = {
                                if (selectedDestination != destination) previousDestination = selectedDestination
                                selectedDestination = destination
                                if (destination == MainDestination.SETTINGS) settingsSectionToOpen = null
                            },
                            icon = {
                                val icon = when (destination) {
                                    MainDestination.SEND -> Icons.Default.MailOutline
                                    MainDestination.QUEUE -> Icons.Default.Info
                                    MainDestination.LEADS -> Icons.Default.Search
                                    MainDestination.SETTINGS -> Icons.Default.Settings
                                }
                                Icon(icon, contentDescription = destination.label)
                            },
                            label = { Text(destination.label) },
                            alwaysShowLabel = true
                        )
                    }
                }
            }

            // Draggable Floating Send/Skip Overlay
            val showFloatingSend = state.dragSendUnlocked || state.hasCustomDragPos
            val floatSendColor = if (state.ownerConfig.keepSendColorInNormalMode || ownerModeActive) {
                parseHexColorOrNull(state.ownerConfig.sendColorHex) ?: p.amber
            } else p.amber

            DraggableFloatingSendOverlay(
                visible = showFloatingSend,
                isDragUnlocked = state.dragSendUnlocked,
                savedOffsetX = state.dragOffsetX,
                savedOffsetY = state.dragOffsetY,
                resetSignal = state.dragResetSignal,
                sendEnabled = (nextIdx != null || ownerModeActive) && (!limitBlocked || ownerModeActive),
                isSending = state.isPreparingSend,
                sendColor = floatSendColor,
                onPositionChange = { x, y -> vm.saveDragPosition(x, y) },
                onSkip = {
                    if (ownerModeActive && ownerPending != null) vm.skipOwnerQueueEmail(ownerPending.email)
                    else if (nextIdx != null) vm.skipLead(nextIdx)
                    else vm.showToast("No lead in queue to skip")
                },
                onSend = {
                    if (ownerModeActive && ownerPending != null) vm.sendOwnerQueueEmail(context, ownerPending)
                    else if (nextIdx != null) vm.sendCurrentLead(context, nextIdx)
                    else vm.showToast("Load a CSV lead list first")
                },
                onReset = { vm.resetDragPosition() }
            )

            // Toast Banner
            ToastHostBanner(
                toast = state.currentToast,
                onDismiss = { vm.dismissToast() },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 12.dp)
            )

            // Full-Screen Confetti
            if (confettiActiveKey > 0) {
                ConfettiOverlay(
                    triggerKey = confettiActiveKey,
                    onFinished = { confettiActiveKey = 0 }
                )
            }
        }

    if (state.showNameModal) {
        UserNameModal(
            initialName = state.userName,
            onDismiss = { vm.dismissNameModal() },
            onSaveName = { vm.saveUserName(it) }
        )
    }

    if (showExitDialog) {
        AlertDialog(
            onDismissRequest = { showExitDialog = false },
            containerColor = p.surface1,
            title = { Text("Exit Outreach Lab?", color = p.textPrimary) },
            text = { Text("Your workspace is saved on this device.", color = p.textMuted) },
            confirmButton = {
                Button(onClick = { (context as? Activity)?.finish() }) {
                    Text("Exit")
                }
            },
            dismissButton = {
                TextButton(onClick = { showExitDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showWipeDialog) {
        WipeWorkspaceDialog(
            onDismiss = { showWipeDialog = false },
            onConfirmWipe = {
                vm.wipeWorkspaceData()
                showWipeDialog = false
            }
        )
    }

    if (state.ownerModalOpen) {
        OwnerModeModal(
            vm = vm,
            state = state,
            onDismiss = { vm.setOwnerModalOpen(false) }
        )
    }

    if (showVictoryModal) {
        val weeklyCount = remember(state.analyticsTimestamps) {
            VictoryCardRenderer.getWeeklySendCount(state.analyticsTimestamps)
        }
        VictoryCardDialog(
            userName = state.userName,
            weeklyCount = weeklyCount,
            totalSends = state.lifetimeTierCount,
            onDismiss = { showVictoryModal = false },
            onToast = { vm.showToast(it) }
        )
    }

    if (showDisclaimerSheet) {
        DisclaimerScreen(
            onAccept = { showDisclaimerSheet = false },
            onDecline = { showDisclaimerSheet = false }
        )
    }
}
