package com.midey.outreachlab.ui

import android.app.Activity
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.midey.outreachlab.data.RowState
import com.midey.outreachlab.ui.components.ConfettiOverlay
import com.midey.outreachlab.ui.components.ToastHostBanner
import com.midey.outreachlab.ui.theme.LocalGlowPalette
import com.midey.outreachlab.ui.theme.parseHexColorOrNull
import com.midey.outreachlab.utils.BiometricHelper
import com.midey.outreachlab.utils.CrashRecoveryManager
import com.midey.outreachlab.utils.VictoryCardRenderer
import kotlinx.coroutines.launch

@Composable
fun OutreachLabRoot(vm: OutreachViewModel) {
    val state by vm.state.collectAsState()
    val context = LocalContext.current
    val p = LocalGlowPalette.current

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
            shape = RoundedCornerShape(20.dp),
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
                LinearProgressIndicator(
                    progress = progress.coerceIn(0f, 1f),
                    color = p.sky,
                    trackColor = p.surface2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(4.dp))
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
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    var drawerSectionToOpen by remember { mutableStateOf<Int?>(null) }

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

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            SettingsDrawerSheet(
                vm = vm,
                state = state,
                initialExpandedSection = drawerSectionToOpen,
                onCloseDrawer = { scope.launch { drawerState.close() } },
                onOpenVictoryCard = { showVictoryModal = true },
                onOpenDisclaimer = { showDisclaimerSheet = true },
                onPickLeadFile = {
                    runCatching { leadFilePickerLauncher.launch("*/*") }
                        .onFailure { vm.showToast("Unable to open file picker: ${it.message}", isError = true) }
                },
                onBackupExport = { exportBackupLauncher.launch("midey_outreach_backup.json") },
                onBackupRestore = { importBackupLauncher.launch(arrayOf("application/json", "*/*")) }
            )
        }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(p.bgApp)
                .imePadding()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                StickyTopHeader(
                    userName = state.userName,
                    processedCount = state.totalProcessedCount,
                    totalCount = state.allRows.size,
                    isDarkMode = state.appearance.isDarkMode,
                    dragUnlocked = state.dragSendUnlocked,
                    onOpenDrawer = {
                        drawerSectionToOpen = null
                        scope.launch { drawerState.open() }
                    },
                    onToggleTheme = { vm.toggleDarkMode() },
                    onDoubleTapTheme = { vm.resetDragPosition() },
                    onDoubleTapTitle = { vm.toggleDragSendUnlocked() },
                    onOpenProfile = {
                        drawerSectionToOpen = 8
                        scope.launch { drawerState.open() }
                    },
                    onRequestWipe = { showWipeDialog = true }
                )

                val globalActive = state.isBusyOperation || state.isParsingFile || state.isCheckingValidity ||
                    state.isTestingAiKeys || state.aiLoading || state.spamAiLoading
                if (globalActive) {
                    val globalFrac = when {
                        state.isBusyOperation -> state.busyOperationFraction
                        state.isParsingFile -> state.parseProgressFraction
                        state.isTestingAiKeys -> state.aiKeyProgressFraction
                        else -> null
                    }
                    if (globalFrac != null) {
                        LinearProgressIndicator(
                            progress = globalFrac.coerceIn(0f, 1f),
                            color = p.sky,
                            trackColor = p.surface2,
                            modifier = Modifier.fillMaxWidth().height(2.5.dp)
                        )
                    } else {
                        LinearProgressIndicator(
                            color = p.sky,
                            trackColor = p.surface2,
                            modifier = Modifier.fillMaxWidth().height(2.5.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (state.layout.showGreetingHeader) {
                        GreetingBanner(
                            visible = state.greetingVisible,
                            greetingText = state.greetingText,
                            autoVanishSeconds = state.layout.greetingDurationSeconds,
                            onDismiss = { vm.dismissGreetingBanner() }
                        )
                    }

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

                    if (state.layout.showSectionACard) {
                        SendConsoleCard(vm = vm, state = state, flattener = flattener)
                    }

                    // Active Queue / AI Outreach / Owner Queue
                    when {
                        state.aiPanelOpen -> AIOutreachPanel(vm = vm, state = state)
                        state.ownerConfig.useOwnerQueueInNormalMode && state.ownerEmails.isNotEmpty() ->
                            OwnerQueuePreviewSection(vm = vm, state = state)
                        else -> NextRowPreviewSection(vm = vm, state = state)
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

                    val showFloatingSend = state.dragSendUnlocked || state.hasCustomDragPos
                    Spacer(Modifier.height(if (showFloatingSend) 82.dp else 16.dp))
                }
            }

            // Draggable Floating Send/Skip Overlay
            val showFloatingSend = state.dragSendUnlocked || state.hasCustomDragPos
            val nextIdx = state.activeQueueIndices.firstOrNull()
            val ownerPending = state.ownerEmails.values.firstOrNull { it.rowState == RowState.PENDING }
            val ownerModeActive = (state.ownerConfig.useOwnerQueueInNormalMode || state.ownerConfig.useMovableSendQueue) && ownerPending != null
            val limitBlocked = state.sendLimit.enabled && state.sendLimit.stopAtLimit && state.sendLimit.sentInBatch >= state.sendLimit.limitCount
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
    }

    if (state.showNameModal) {
        UserNameModal(
            initialName = state.userName,
            onDismiss = { vm.dismissNameModal() },
            onSaveName = { vm.saveUserName(it) }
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
