package com.midey.outreachlab.ui

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.text.TextUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.midey.outreachlab.accessibility.AutoClickEngine
import com.midey.outreachlab.accessibility.EnginePlayState
import com.midey.outreachlab.accessibility.EngineStatus
import com.midey.outreachlab.accessibility.RichPasteAccessibilityService
import com.midey.outreachlab.data.*
import com.midey.outreachlab.overlay.FloatingButtonService
import com.midey.outreachlab.ui.components.CompactButton
import com.midey.outreachlab.ui.components.CompactOutlinedButton
import com.midey.outreachlab.ui.components.FilterPillButton
import com.midey.outreachlab.ui.components.MonoBadge
import com.midey.outreachlab.ui.theme.LocalGlowPalette
import com.midey.outreachlab.ui.theme.parseHexColorOrNull
import java.util.UUID
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DrawerFloatingPasteSection(vm: OutreachViewModel) {
    val p = LocalGlowPalette.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var serviceEnabled by remember { mutableStateOf(AutoClickPrefs.isServiceEnabled(context)) }
    var alwaysShow by remember { mutableStateOf(AutoClickPrefs.isAlwaysShowOverlay(context)) }
    var preferLiveClipboard by remember { mutableStateOf(AutoClickPrefs.isPreferLiveClipboard(context)) }

    var hasOverlay by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var hasA11y by remember { mutableStateOf(isOutreachAccessibilityEnabled(context)) }
    var hasGestures by remember { mutableStateOf(RichPasteAccessibilityService.instance?.hasGestureCapability() == true) }
    var hasNotif by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        )
    }

    var draftConfig by remember { mutableStateOf(AutoClickPrefs.getAutoClickConfig(context)) }
    var hasUnsavedChanges by remember { mutableStateOf(false) }
    var needsMenuSync by remember { mutableStateOf(false) }
    var engineStatus by remember { mutableStateOf(AutoClickEngine.status) }

    var editingStep by remember { mutableStateOf<FlowStepItem?>(null) }
    var editingStepClickOrd by remember { mutableIntStateOf(1) }
    var showRepeatDialog by remember { mutableStateOf(false) }
    var showFallbackHtmlDialog by remember { mutableStateOf(false) }
    var showOverlayRationale by remember { mutableStateOf(false) }
    var showA11yRationale by remember { mutableStateOf(false) }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasNotif = granted
        if (!granted) vm.showToast("Notification permission denied — service indicator may be hidden", isError = true)
    }

    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasOverlay = Settings.canDrawOverlays(context)
                hasA11y = isOutreachAccessibilityEnabled(context)
                hasGestures = RichPasteAccessibilityService.instance?.hasGestureCapability() == true
                hasNotif = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

                val persisted = AutoClickPrefs.getAutoClickConfig(context)
                if (!hasUnsavedChanges) {
                    draftConfig = persisted
                } else {
                    val byId = persisted.steps.associateBy { it.id }
                    val merged = draftConfig.steps.map { s ->
                        val match = byId[s.id]
                        if (s.type == FlowStepType.CLICK && match != null) s.copy(x = match.x, y = match.y) else s
                    }
                    draftConfig = draftConfig.copy(steps = merged, barCollapsed = persisted.barCollapsed)
                }

                val wantOn = AutoClickPrefs.isServiceEnabled(context)
                if (wantOn && hasOverlay && !FloatingButtonService.isRunning) {
                    FloatingButtonService.start(context)
                } else if (wantOn && !hasOverlay) {
                    AutoClickPrefs.setServiceEnabled(context, false)
                }
                serviceEnabled = AutoClickPrefs.isServiceEnabled(context) && hasOverlay
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        val engListener: (EngineStatus) -> Unit = { st -> engineStatus = st }
        AutoClickEngine.addStatusListener(engListener)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(obs)
            AutoClickEngine.removeStatusListener(engListener)
        }
    }

    fun updateDraft(next: AutoClickConfig) {
        draftConfig = next
        hasUnsavedChanges = true
        needsMenuSync = true
    }

    fun persistDraftToProgram(toastMsg: String? = null) {
        val persisted = AutoClickPrefs.getAutoClickConfig(context)
        val toSave = draftConfig.copy(barCollapsed = persisted.barCollapsed)
        AutoClickPrefs.saveAutoClickConfig(context, toSave)
        AutoClickEngine.syncSavedConfig(context)
        draftConfig = toSave
        hasUnsavedChanges = false
        needsMenuSync = true
        if (toastMsg != null) vm.showToast(toastMsg)
    }

    fun syncToFloatingMenu(toast: Boolean = true) {
        val persisted = AutoClickPrefs.getAutoClickConfig(context)
        val toSave = draftConfig.copy(barCollapsed = persisted.barCollapsed)
        AutoClickPrefs.saveAutoClickConfig(context, toSave)
        val synced = AutoClickEngine.syncSavedConfig(context)
        draftConfig = toSave
        hasUnsavedChanges = false
        needsMenuSync = false
        if (FloatingButtonService.isRunning) {
            FloatingButtonService.sync(context)
        } else if (serviceEnabled && Settings.canDrawOverlays(context)) {
            FloatingButtonService.start(context)
        }
        if (toast) {
            val suffix = if (FloatingButtonService.isRunning || (serviceEnabled && Settings.canDrawOverlays(context))) {
                "Floating menu synced: ${synced.formatWaitSummary()}"
            } else {
                "Saved to program (${synced.formatWaitSummary()}) — turn ON Floating Bar to view"
            }
            vm.showToast(suffix)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Master Service Switch
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text("Enable Floating Paste & Auto-Clicker", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = p.textPrimary)
                Text("Long-press the Paste circle anytime to collapse/expand Play, Pause, Stop", fontSize = 10.sp, color = p.textMuted)
            }
            Switch(
                checked = serviceEnabled,
                onCheckedChange = { checked ->
                    if (checked) {
                        if (!Settings.canDrawOverlays(context)) {
                            showOverlayRationale = true
                        } else {
                            AutoClickPrefs.setServiceEnabled(context, true)
                            serviceEnabled = true
                            FloatingButtonService.start(context)
                            if (!hasA11y) {
                                vm.showToast("Floating bar started — enable Accessibility Service below for Paste & Click")
                            }
                        }
                    } else {
                        AutoClickEngine.stop()
                        AutoClickPrefs.setServiceEnabled(context, false)
                        serviceEnabled = false
                        FloatingButtonService.stop(context)
                    }
                }
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text("Always Show Across All Apps", fontSize = 12.sp, color = p.textPrimary)
                Text("OFF = Auto-show only inside Gmail", fontSize = 10.sp, color = p.textMuted)
            }
            Switch(
                checked = alwaysShow,
                onCheckedChange = { checked ->
                    alwaysShow = checked
                    AutoClickPrefs.setAlwaysShowOverlay(context, checked)
                    FloatingButtonService.refresh(context)
                }
            )
        }

        CompactOutlinedButton(
            text = "Reset Floating Bar Position",
            onClick = {
                FloatingButtonService.resetPosition(context)
                vm.showToast("Floating bar position reset")
            },
            modifier = Modifier.fillMaxWidth()
        )

        Divider(color = p.borderSubtle)

        // Permission Rows
        Text("Permissions", fontFamily = FontFamily.Monospace, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = p.sky)

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                Text("Overlay (Display Over Apps)", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = p.textPrimary)
                Text(if (hasOverlay) "Granted" else "Required to float over Gmail", fontSize = 10.sp, color = if (hasOverlay) p.success else p.amber)
            }
            CompactOutlinedButton(if (hasOverlay) "Active" else "Grant", onClick = { showOverlayRationale = true })
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                Text("Accessibility (Paste & Gestures)", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = p.textPrimary)
                val statusMsg = when {
                    !hasA11y -> "Disabled — tap Settings to turn ON"
                    RichPasteAccessibilityService.instance == null -> "Reconnecting — toggle OFF & ON if stuck"
                    !hasGestures -> "Gestures OFF — toggle Accessibility OFF & ON once"
                    else -> "Active · Paste & Auto-Click ready"
                }
                Text(statusMsg, fontSize = 10.sp, color = if (hasA11y && hasGestures) p.success else p.amber)
            }
            CompactOutlinedButton(if (hasA11y && hasGestures) "Active" else "Settings", onClick = { showA11yRationale = true })
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotif) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Notifications (Background Bar)", fontSize = 11.sp, color = p.textPrimary, modifier = Modifier.weight(1f))
                CompactOutlinedButton("Allow", onClick = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) })
            }
        }

        Divider(color = p.borderSubtle)

        // Graphical Flow Chart Header
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text("Graphical Flow Chart", fontFamily = FontFamily.Monospace, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = p.sky)
                val engText = when (engineStatus.playState) {
                    EnginePlayState.PLAYING -> "Running: ${engineStatus.activeStepLabel} (${engineStatus.currentCycle}/${if (engineStatus.totalCycles == 0) "∞" else engineStatus.totalCycles})"
                    EnginePlayState.PAUSED -> "Paused: ${engineStatus.activeStepLabel}"
                    EnginePlayState.STOPPED -> engineStatus.lastMessage.ifBlank { "Waits: ${draftConfig.formatWaitSummary()}" }
                }
                Text(engText, fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = p.textMuted)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CompactOutlinedButton(
                    text = if (needsMenuSync || hasUnsavedChanges) "Sync Menu ↻" else "Sync Menu",
                    textColor = if (needsMenuSync || hasUnsavedChanges) p.amber else p.sky,
                    modifier = Modifier.weight(1f),
                    onClick = { syncToFloatingMenu(toast = true) }
                )
                CompactOutlinedButton(
                    text = "Pick Targets",
                    textColor = p.amber,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        if (!Settings.canDrawOverlays(context)) {
                            showOverlayRationale = true
                        } else {
                            syncToFloatingMenu(toast = false)
                            AutoClickPrefs.setServiceEnabled(context, true)
                            serviceEnabled = true
                            FloatingButtonService.showTargetsOnScreen(context)
                        }
                    }
                )
            }
        }

        // Dynamic Flow Step Cards
        val clickColors = listOf(p.sky, p.amber, p.success, Color(0xFF8B5CF6), Color(0xFFEC4899))
        var clickOrd = 0
        draftConfig.steps.forEachIndexed { idx, step ->
            if (idx > 0) {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text("⬇", fontSize = 12.sp, color = p.sky)
                }
            }
            val currentClickOrd = if (step.type == FlowStepType.CLICK) ++clickOrd else 0
            val isRunningStep = engineStatus.playState != EnginePlayState.STOPPED && engineStatus.activeStepIndex == idx
            val baseAccent = when (step.type) {
                FlowStepType.CLICK -> clickColors[(currentClickOrd - 1) % clickColors.size]
                FlowStepType.PASTE -> p.sky
                FlowStepType.WAIT -> p.borderStrong
            }
            val stroke = if (isRunningStep) p.success else baseAccent

            Surface(
                color = p.surface2,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(if (isRunningStep) 2.dp else 1.dp, stroke),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        editingStepClickOrd = currentClickOrd
                        editingStep = step
                    }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (step.type == FlowStepType.CLICK) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(baseAccent),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(currentClickOrd.toString(), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        val title = when (step.type) {
                            FlowStepType.CLICK -> "Click Target $currentClickOrd"
                            FlowStepType.WAIT -> "⏱ Wait · ${step.delay.formatShort()}"
                            FlowStepType.PASTE -> "📋 Paste Rich-Text"
                        }
                        val sub = when (step.type) {
                            FlowStepType.CLICK -> "(${step.x.roundToInt()}, ${step.y.roundToInt()}) · Tap to edit"
                            FlowStepType.WAIT -> "Tap to change ms / s / min"
                            FlowStepType.PASTE -> if (preferLiveClipboard) "Outreach Lab Live Clipboard" else "Stored Fallback HTML"
                        }
                        Text(title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = p.textPrimary)
                        Text(sub, fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = p.textMuted)
                    }
                    if (idx > 0) {
                        Text(
                            text = "▲",
                            fontSize = 12.sp,
                            color = p.sky,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable {
                                    val list = draftConfig.steps.toMutableList()
                                    val item = list.removeAt(idx)
                                    list.add(idx - 1, item)
                                    updateDraft(draftConfig.copy(steps = list))
                                }
                                .padding(horizontal = 5.dp, vertical = 4.dp)
                        )
                    }
                    if (idx < draftConfig.steps.lastIndex) {
                        Text(
                            text = "▼",
                            fontSize = 12.sp,
                            color = p.sky,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable {
                                    val list = draftConfig.steps.toMutableList()
                                    val item = list.removeAt(idx)
                                    list.add(idx + 1, item)
                                    updateDraft(draftConfig.copy(steps = list))
                                }
                                .padding(horizontal = 5.dp, vertical = 4.dp)
                        )
                    }
                    if (draftConfig.steps.size > 1) {
                        Text(
                            text = "✕",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = p.error,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable {
                                    val list = draftConfig.steps.filterIndexed { i, _ -> i != idx }
                                    updateDraft(draftConfig.copy(steps = list))
                                }
                                .padding(horizontal = 5.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        // Repeat Node
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text("↻", fontSize = 13.sp, color = p.success, fontWeight = FontWeight.Bold)
        }
        Surface(
            color = p.success.copy(alpha = 0.12f),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, p.success),
            modifier = Modifier.fillMaxWidth().clickable { showRepeatDialog = true }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("🔁 Repeat Sequence", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = p.textPrimary)
                MonoBadge(if (draftConfig.repeatCount == 0) "Infinite (∞)" else "${draftConfig.repeatCount} times", p.success)
            }
        }

        // Add / Reset Step Buttons
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CompactOutlinedButton("+ Click", onClick = {
                val cnt = draftConfig.steps.count { it.type == FlowStepType.CLICK }
                val step = FlowStepItem(id = UUID.randomUUID().toString(), type = FlowStepType.CLICK, x = 540f, y = (400f + cnt * 140f).coerceAtMost(1700f))
                updateDraft(draftConfig.copy(steps = draftConfig.steps + step))
            })
            CompactOutlinedButton("+ Wait", onClick = {
                val step = FlowStepItem(id = UUID.randomUUID().toString(), type = FlowStepType.WAIT, delay = DelaySpec(1L, DelayUnit.SECONDS))
                updateDraft(draftConfig.copy(steps = draftConfig.steps + step))
            })
            CompactOutlinedButton("+ Paste", onClick = {
                val step = FlowStepItem(id = UUID.randomUUID().toString(), type = FlowStepType.PASTE)
                updateDraft(draftConfig.copy(steps = draftConfig.steps + step))
            })
            CompactOutlinedButton("Default", textColor = p.amber, onClick = {
                updateDraft(draftConfig.copy(steps = AutoClickConfig.defaultSteps(), repeatCount = 5))
            })
        }

        Divider(color = p.borderSubtle)

        // Clipboard Handoff Mode
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text("Prefer Live Clipboard (Outreach Lab)", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = p.textPrimary)
                Text("Pastes HTML copied by Send / Copy; OFF uses stored fallback HTML", fontSize = 10.sp, color = p.textMuted)
            }
            Switch(checked = preferLiveClipboard, onCheckedChange = {
                preferLiveClipboard = it
                AutoClickPrefs.setPreferLiveClipboard(context, it)
            })
        }
        if (!preferLiveClipboard) {
            CompactOutlinedButton("Edit Stored Fallback HTML", onClick = { showFallbackHtmlDialog = true }, modifier = Modifier.fillMaxWidth())
        }

        Divider(color = p.borderSubtle)

        // Customize Floating Button & Bar
        Text("Customize Floating Button", fontFamily = FontFamily.Monospace, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = p.sky)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Show Play / Pause / Stop Bar", fontSize = 11.sp, color = p.textPrimary, modifier = Modifier.weight(1f))
            Switch(
                checked = draftConfig.autoClickerBarEnabled,
                onCheckedChange = { updateDraft(draftConfig.copy(autoClickerBarEnabled = it, barCollapsed = false)) }
            )
        }

        Text("Button Size: ${draftConfig.buttonSizeDp} dp", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = p.textMuted)
        Slider(
            value = draftConfig.buttonSizeDp.toFloat(),
            onValueChange = { updateDraft(draftConfig.copy(buttonSizeDp = it.roundToInt().coerceIn(40, 76))) },
            valueRange = 40f..76f
        )

        Text("Opacity: ${draftConfig.buttonOpacityPercent}%", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = p.textMuted)
        Slider(
            value = draftConfig.buttonOpacityPercent.toFloat(),
            onValueChange = { updateDraft(draftConfig.copy(buttonOpacityPercent = it.roundToInt().coerceIn(30, 100))) },
            valueRange = 30f..100f
        )

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OverlayPresetColor.entries.forEach { preset ->
                val accentColor = parseHexColorOrNull(preset.fillHex) ?: p.sky
                FilterPillButton(
                    label = preset.label.substringBefore(" "),
                    selected = draftConfig.buttonColor == preset,
                    accent = accentColor,
                    onClick = { updateDraft(draftConfig.copy(buttonColor = preset)) }
                )
            }
        }

        // Save / Sync / Discard Card
        val pendingSyncOrSave = hasUnsavedChanges || needsMenuSync
        Surface(
            color = p.surface2,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, if (pendingSyncOrSave) p.amber else p.borderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val bannerText = when {
                    hasUnsavedChanges -> "Unsaved edits — tap Save & Sync Menu to apply"
                    needsMenuSync -> "Duration saved to program (${draftConfig.formatWaitSummary()}) — tap Sync to update floating menu"
                    else -> "Floating menu synced · ${draftConfig.formatWaitSummary()}"
                }
                Text(
                    text = bannerText,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    color = if (pendingSyncOrSave) p.amber else p.success,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    CompactButton(
                        text = if (pendingSyncOrSave) "Save & Sync Menu" else "Sync Floating Menu",
                        enabled = true,
                        onClick = { syncToFloatingMenu(toast = true) },
                        modifier = Modifier.weight(1f)
                    )
                    CompactOutlinedButton(
                        text = "Discard",
                        enabled = hasUnsavedChanges,
                        onClick = {
                            draftConfig = AutoClickPrefs.getAutoClickConfig(context)
                            hasUnsavedChanges = false
                            needsMenuSync = false
                            vm.showToast("Draft discarded")
                        }
                    )
                }
            }
        }
    }

    // Step Editor Dialogs
    editingStep?.let { step ->
        when (step.type) {
            FlowStepType.CLICK -> {
                var xTxt by remember(step.id) { mutableStateOf(step.x.roundToInt().toString()) }
                var yTxt by remember(step.id) { mutableStateOf(step.y.roundToInt().toString()) }
                AlertDialog(
                    onDismissRequest = { editingStep = null },
                    containerColor = p.surface1,
                    title = { Text("Click Target $editingStepClickOrd", color = p.textPrimary) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = xTxt,
                                onValueChange = { xTxt = it.filter { c -> c.isDigit() } },
                                label = { Text("X (px)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = yTxt,
                                onValueChange = { yTxt = it.filter { c -> c.isDigit() } },
                                label = { Text("Y (px)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    },
                    confirmButton = {
                        CompactButton("Apply", onClick = {
                            val nx = xTxt.toFloatOrNull() ?: step.x
                            val ny = yTxt.toFloatOrNull() ?: step.y
                            updateDraft(draftConfig.copy(steps = draftConfig.steps.map { if (it.id == step.id) it.copy(x = nx, y = ny) else it }))
                            editingStep = null
                        })
                    },
                    dismissButton = {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TextButton(onClick = {
                                editingStep = null
                                if (Settings.canDrawOverlays(context)) {
                                    syncToFloatingMenu(toast = false)
                                    AutoClickPrefs.setServiceEnabled(context, true)
                                    serviceEnabled = true
                                    FloatingButtonService.showTargetsOnScreen(context)
                                } else {
                                    showOverlayRationale = true
                                }
                            }) { Text("Pick on Screen", color = p.sky) }
                            TextButton(onClick = { editingStep = null }) { Text("Cancel") }
                        }
                    }
                )
            }
            FlowStepType.WAIT -> {
                var amtTxt by remember(step.id) { mutableStateOf(step.delay.amount.toString()) }
                var unit by remember(step.id) { mutableStateOf(step.delay.unit) }
                AlertDialog(
                    onDismissRequest = { editingStep = null },
                    containerColor = p.surface1,
                    title = { Text("Edit Wait Duration", color = p.textPrimary) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = amtTxt,
                                onValueChange = { amtTxt = it.filter { c -> c.isDigit() } },
                                label = { Text("Duration") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                DelayUnit.entries.forEach { u ->
                                    FilterPillButton(u.label, unit == u, { unit = u })
                                }
                            }
                            Text(
                                "Save sticks immediately to the Auto-Click program; use Sync Menu to push to the floating bar.",
                                fontSize = 10.sp,
                                color = p.textMuted
                            )
                        }
                    },
                    confirmButton = {
                        CompactButton("Save Duration", onClick = {
                            val amt = amtTxt.toLongOrNull()?.coerceAtLeast(0L) ?: step.delay.amount
                            val newSpec = DelaySpec(amt, unit)
                            draftConfig = draftConfig.withUpdatedStepDelay(step.id, newSpec)
                            editingStep = null
                            persistDraftToProgram("Duration saved (${newSpec.formatShort()}) — tap Sync Menu to update floating bar")
                        })
                    },
                    dismissButton = {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TextButton(onClick = {
                                val amt = amtTxt.toLongOrNull()?.coerceAtLeast(0L) ?: step.delay.amount
                                val newSpec = DelaySpec(amt, unit)
                                draftConfig = draftConfig.withUpdatedStepDelay(step.id, newSpec)
                                editingStep = null
                                syncToFloatingMenu(toast = true)
                            }) { Text("Save & Sync", color = p.sky) }
                            TextButton(onClick = { editingStep = null }) { Text("Cancel") }
                        }
                    }
                )
            }
            FlowStepType.PASTE -> {
                editingStep = null
                val next = !preferLiveClipboard
                preferLiveClipboard = next
                AutoClickPrefs.setPreferLiveClipboard(context, next)
                vm.showToast(if (next) "Paste step: Outreach Lab Live Clipboard" else "Paste step: Stored Fallback HTML")
            }
        }
    }

    if (showRepeatDialog) {
        var repTxt by remember(draftConfig.repeatCount) { mutableStateOf(draftConfig.repeatCount.toString()) }
        AlertDialog(
            onDismissRequest = { showRepeatDialog = false },
            containerColor = p.surface1,
            title = { Text("Repeat Count", color = p.textPrimary) },
            text = {
                OutlinedTextField(
                    value = repTxt,
                    onValueChange = { repTxt = it.filter { c -> c.isDigit() } },
                    label = { Text("Cycles (0 = infinite)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                CompactButton("Apply", onClick = {
                    val cnt = repTxt.toIntOrNull()?.coerceIn(0, 9999) ?: draftConfig.repeatCount
                    updateDraft(draftConfig.copy(repeatCount = cnt))
                    showRepeatDialog = false
                })
            },
            dismissButton = { TextButton(onClick = { showRepeatDialog = false }) { Text("Cancel") } }
        )
    }

    if (showFallbackHtmlDialog) {
        var htmlTxt by remember { mutableStateOf(AutoClickPrefs.getFallbackHtml(context)) }
        AlertDialog(
            onDismissRequest = { showFallbackHtmlDialog = false },
            containerColor = p.surface1,
            title = { Text("Stored Fallback HTML", color = p.textPrimary) },
            text = {
                OutlinedTextField(
                    value = htmlTxt,
                    onValueChange = { htmlTxt = it },
                    label = { Text("Inline-CSS HTML") },
                    minLines = 5,
                    maxLines = 9,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                CompactButton("Save", onClick = {
                    AutoClickPrefs.setFallbackHtml(context, htmlTxt)
                    AutoClickPrefs.copyFallbackHtmlToClipboard(context)
                    showFallbackHtmlDialog = false
                    vm.showToast("Stored HTML saved & copied")
                })
            },
            dismissButton = { TextButton(onClick = { showFallbackHtmlDialog = false }) { Text("Cancel") } }
        )
    }

    if (showOverlayRationale) {
        AlertDialog(
            onDismissRequest = { showOverlayRationale = false },
            containerColor = p.surface1,
            title = { Text("Overlay Permission", color = p.textPrimary) },
            text = { Text("Needed to display the floating Paste & Auto-Clicker bar and numbered target circles over Gmail.", fontSize = 12.sp, color = p.textMuted) },
            confirmButton = {
                CompactButton("Open Settings", onClick = {
                    showOverlayRationale = false
                    context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")))
                })
            },
            dismissButton = { TextButton(onClick = { showOverlayRationale = false }) { Text("Cancel") } }
        )
    }

    if (showA11yRationale) {
        AlertDialog(
            onDismissRequest = { showA11yRationale = false },
            containerColor = p.surface1,
            title = { Text("Accessibility Service Permission", color = p.textPrimary) },
            text = {
                Text(
                    "Used strictly when enabled to trigger Paste in your focused editor and dispatch taps at your chosen Target Points. If Gestures show OFF after an update, toggle Outreach Lab OFF then ON once in Accessibility Settings.",
                    fontSize = 12.sp,
                    color = p.textMuted
                )
            },
            confirmButton = {
                CompactButton("Open Accessibility Settings", onClick = {
                    showA11yRationale = false
                    context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                })
            },
            dismissButton = { TextButton(onClick = { showA11yRationale = false }) { Text("Cancel") } }
        )
    }
}

private fun isOutreachAccessibilityEnabled(context: Context): Boolean {
    if (RichPasteAccessibilityService.isEnabled()) return true
    val expected = ComponentName(context, RichPasteAccessibilityService::class.java).flattenToString()
    val enabled = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
    val splitter = TextUtils.SimpleStringSplitter(':')
    splitter.setString(enabled)
    while (splitter.hasNext()) {
        if (splitter.next().equals(expected, ignoreCase = true)) return true
    }
    return false
}
