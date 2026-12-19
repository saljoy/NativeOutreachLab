package com.midey.outreachlab.ui

import android.annotation.SuppressLint
import android.view.MotionEvent
import android.webkit.WebView
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.midey.outreachlab.data.*
import com.midey.outreachlab.ui.components.ActionButton
import com.midey.outreachlab.ui.components.CollapsibleSubSection
import com.midey.outreachlab.ui.components.CompactButton
import com.midey.outreachlab.ui.components.CompactOutlinedButton
import com.midey.outreachlab.ui.components.FilterPillButton
import com.midey.outreachlab.ui.components.GlowCard
import com.midey.outreachlab.ui.components.GlowProgressBar
import com.midey.outreachlab.ui.components.GlowSkeletonBox
import com.midey.outreachlab.ui.components.MonoBadge
import com.midey.outreachlab.ui.theme.LocalGlowPalette
import com.midey.outreachlab.utils.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun SendConsoleCard(
    vm: OutreachViewModel,
    state: WorkspaceUiState,
    flattener: HtmlClipboardFlattener
) {
    val p = LocalGlowPalette.current
    var editorMode by rememberSaveable { mutableStateOf("Edit") }
    var previewWidth by rememberSaveable { mutableIntStateOf(375) }

    val layout = state.layout

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = {},
                    onDoubleClick = { vm.toggleAiOutreachPanel() }
                )
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Campaign progress",
                style = MaterialTheme.typography.labelMedium,
                color = p.textMuted
            )
            Text(
                text = "${state.totalProcessedCount} / ${state.allRows.size}",
                style = MaterialTheme.typography.labelMedium,
                color = p.textPrimary
            )
        }
        GlowProgressBar(
            progress = if (state.allRows.isEmpty()) 0f else state.totalProcessedCount.toFloat() / state.allRows.size,
            height = 5.dp,
            color = p.sky,
            trackColor = p.surface2
        )

        if (layout.showBlockSubjectBody) {
            ComposerBlock(
                vm = vm,
                state = state,
                editorMode = editorMode,
                previewWidth = previewWidth,
                onEditorModeChange = { editorMode = it },
                onPreviewWidthChange = { previewWidth = it }
            )
        }

        if (state.htmlMode && layout.showLiveHtmlPreview && editorMode == "Preview") {
            LiveHtmlPreviewBlock(
                vm = vm,
                state = state,
                flattener = flattener,
                previewWidth = previewWidth
            )
        }

        MailtoLengthIndicator(vm = vm, state = state)
    }
}

@Composable
internal fun UseHtmlTemplateToggle(
    htmlMode: Boolean,
    onToggle: (Boolean) -> Unit
) {
    val p = LocalGlowPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(p.surface2)
            .clickable { onToggle(!htmlMode) }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text("Use HTML template", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = p.textPrimary)
            Text(
                text = if (htmlMode) "Rich HTML mode (clipboard + mailto)" else "Plain-Text mode",
                fontFamily = FontFamily.SansSerif,
                fontSize = 10.sp,
                color = p.textMuted
            )
        }
        Switch(checked = htmlMode, onCheckedChange = onToggle)
    }
}

@Composable
internal fun SendLimitContent(vm: OutreachViewModel, state: WorkspaceUiState) {
    val p = LocalGlowPalette.current
    val sl = state.sendLimit
    var limitInput by remember(sl.limitCount) { mutableStateOf(sl.limitCount.toString()) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text("Enable batch limit", fontSize = 12.sp, color = p.textPrimary, modifier = Modifier.weight(1f))
            Switch(checked = sl.enabled, onCheckedChange = { vm.updateSendLimit(sl.copy(enabled = it)) })
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextField(
                value = limitInput,
                onValueChange = {
                    limitInput = it.filter { c -> c.isDigit() }
                    val parsed = limitInput.toIntOrNull()?.coerceIn(1, 100_000)
                    if (parsed != null) vm.updateSendLimit(sl.copy(limitCount = parsed))
                },
                label = { Text("Limit (1–100k)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            CompactOutlinedButton("New batch", onClick = { vm.resetBatchCounter() })
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text("Ring alarm at limit", fontSize = 12.sp, color = p.textPrimary, modifier = Modifier.weight(1f))
            Switch(checked = sl.ringAlarm, onCheckedChange = { vm.updateSendLimit(sl.copy(ringAlarm = it)) })
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text("Stop sending at limit", fontSize = 12.sp, color = p.textPrimary, modifier = Modifier.weight(1f))
            Switch(checked = sl.stopAtLimit, onCheckedChange = { vm.updateSendLimit(sl.copy(stopAtLimit = it)) })
        }
        Text("This batch: ${sl.sentInBatch} / ${sl.limitCount} sent", fontFamily = FontFamily.SansSerif, fontSize = 11.sp, color = p.textMuted)
        GlowProgressBar(
            progress = if (sl.limitCount > 0) (sl.sentInBatch.toFloat() / sl.limitCount).coerceIn(0f, 1f) else 0f,
            height = 6.dp,
            color = p.amber,
            trackColor = p.surface1
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CampaignSwitcherBar(vm: OutreachViewModel, state: WorkspaceUiState) {
    val p = LocalGlowPalette.current
    var menuOpen by remember { mutableStateOf(false) }
    var manageExpanded by remember { mutableStateOf(false) }
    var showNewDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    Surface(
        color = p.surface2,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { menuOpen = true }
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Text("Campaign: ", fontSize = 12.sp, color = p.textMuted)
                            Text(
                                text = state.activeCampaign.name,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = p.sky,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = p.sky, modifier = Modifier.size(18.dp))
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        state.campaigns.forEach { c ->
                            DropdownMenuItem(
                                text = { Text(c.name, fontWeight = if (c.id == state.activeCampaign.id) FontWeight.Bold else FontWeight.Normal) },
                                onClick = {
                                    vm.switchCampaign(c.id)
                                    menuOpen = false
                                }
                            )
                        }
                        Divider()
                        DropdownMenuItem(
                            text = { Text("+ New campaign…", color = p.sky) },
                            onClick = {
                                menuOpen = false
                                showNewDialog = true
                            }
                        )
                    }
                }
                FilterPillButton(
                    label = if (manageExpanded) "Manage ▴" else "Manage ▾",
                    selected = manageExpanded,
                    onClick = { manageExpanded = !manageExpanded },
                    accent = p.sky
                )
            }

            if (manageExpanded) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    CompactOutlinedButton("+ New", onClick = { showNewDialog = true }, textColor = p.sky)
                    CompactOutlinedButton("Rename", onClick = { showRenameDialog = true })
                    CompactOutlinedButton("Delete", onClick = { showDeleteDialog = true }, textColor = p.error)
                }
            }
        }
    }

    if (showNewDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewDialog = false },
            containerColor = p.surface1,
            title = { Text("New Campaign", color = p.textPrimary) },
            text = { TextField(value = name, onValueChange = { name = it }, label = { Text("Campaign Name") }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
            confirmButton = { CompactButton("Create", onClick = { vm.createCampaign(name); showNewDialog = false }) },
            dismissButton = { TextButton(onClick = { showNewDialog = false }) { Text("Cancel") } }
        )
    }

    if (showRenameDialog) {
        var name by remember { mutableStateOf(state.activeCampaign.name) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            containerColor = p.surface1,
            title = { Text("Rename Campaign", color = p.textPrimary) },
            text = { TextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
            confirmButton = { CompactButton("Save", onClick = { vm.renameActiveCampaign(name); showRenameDialog = false }) },
            dismissButton = { TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") } }
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            containerColor = p.surface1,
            title = { Text("Delete Campaign?", color = p.textPrimary) },
            text = { Text("Delete \"${state.activeCampaign.name}\" and its loaded leads?", color = p.textMuted) },
            confirmButton = {
                CompactButton("Delete", containerColor = p.error, onClick = { vm.deleteActiveCampaign(); showDeleteDialog = false })
            },
            dismissButton = { TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
internal fun LeadLookupContent(vm: OutreachViewModel, state: WorkspaceUiState, onToast: (String) -> Unit) {
    val p = LocalGlowPalette.current
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var submittedQuery by remember { mutableStateOf("") }
    var copiedCellKey by remember { mutableStateOf("") }
    var copiedRowKey by remember { mutableStateOf("") }

    val matches = remember(submittedQuery, state.allRows) {
        val q = submittedQuery.trim()
        if (q.isEmpty()) emptyList()
        else state.allRows.filter { row ->
            row.email.contains(q, ignoreCase = true)
        }.take(25)
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Search any CSV cell…") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            CompactButton(
                text = "Search",
                onClick = { submittedQuery = query.trim() }
            )
        }
        if (matches.isNotEmpty()) {
            Text("${matches.size} match(es)", fontFamily = FontFamily.SansSerif, fontSize = 10.sp, color = p.textMuted)
        }
        matches.forEach { row ->
            LaunchedEffect(row.rowIndex) { vm.loadLeadRow(row.rowIndex) }
            val fullRow = state.rowByIndex[row.rowIndex]
            Surface(
                color = p.surface1,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Row #${row.rowIndex}", fontFamily = FontFamily.SansSerif, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = p.sky)
                        TextButton(
                            onClick = {
                                val details = fullRow?.data?.entries
                                    ?.filter { it.value.isNotBlank() }
                                    ?.joinToString("\n") { (col, valStr) -> "$col: $valStr" }
                                    ?: row.email
                                EmailIntentHelper.copyPlainText(context, "Lead details", details)
                                copiedRowKey = "${row.rowIndex}"
                                onToast("Copied all lead details")
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                        ) {
                            Text(if (copiedRowKey == "${row.rowIndex}") "✓ Copied" else "Copy all", fontSize = 11.sp)
                        }
                    }
                    val entries = fullRow?.data?.entries?.filter { it.value.isNotBlank() }.orEmpty()
                    if (entries.isEmpty()) {
                        Text("Email: ${row.email}", fontSize = 11.sp, color = p.textPrimary)
                    }
                    entries.forEach { (col, valStr) ->
                        val key = "${row.rowIndex}:$col"
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp, horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("$col: $valStr", fontSize = 11.sp, color = p.textPrimary, modifier = Modifier.weight(1f))
                            if (col.equals(state.activeCampaign.domainHeader, ignoreCase = true)) {
                                IconButton(
                                    onClick = { EmailIntentHelper.openGoogleSearch(context, valStr) },
                                    modifier = Modifier.size(22.dp)
                                ) {
                                    Icon(Icons.Default.Search, contentDescription = "Google Search", tint = p.sky, modifier = Modifier.size(14.dp))
                                }
                            }
                            TextButton(
                                onClick = {
                                    EmailIntentHelper.copyPlainText(context, col, valStr)
                                    copiedCellKey = key
                                    onToast("Copied $col")
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Text(if (copiedCellKey == key) "✓ Copied" else "Copy", fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ActiveTemplateRotationBlock(vm: OutreachViewModel, state: WorkspaceUiState) {
    val p = LocalGlowPalette.current
    var dropdownOpen by remember { mutableStateOf(false) }
    val activeT = state.templates.firstOrNull { it.id == state.activeTemplateId }

    Surface(
        color = p.surface2,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    CompactOutlinedButton(
                        text = activeT?.name ?: "Select Template (${state.templates.size})",
                        onClick = { dropdownOpen = true },
                        modifier = Modifier.fillMaxWidth()
                    )
                    DropdownMenu(expanded = dropdownOpen, onDismissRequest = { dropdownOpen = false }) {
                        state.templates.forEach { t ->
                            DropdownMenuItem(
                                text = { Text(t.name) },
                                onClick = {
                                    vm.selectTemplate(t.id)
                                    dropdownOpen = false
                                }
                            )
                        }
                        if (state.templates.isEmpty()) {
                            DropdownMenuItem(text = { Text("No templates yet — tap + Save") }, onClick = { dropdownOpen = false })
                        }
                    }
                }
                CompactOutlinedButton("+ Save", onClick = { vm.createTemplateFromDraft("Template ${state.templates.size + 1}") })
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterPillButton(
                    label = "Rotate Subjects",
                    selected = state.rotateSubjects,
                    onClick = { vm.setRotateSubjects(!state.rotateSubjects) },
                    accent = p.sky
                )
                FilterPillButton(
                    label = "Rotate Body",
                    selected = state.rotateBodies,
                    onClick = { vm.setRotateBodies(!state.rotateBodies) },
                    accent = p.amber
                )
            }

            if ((state.rotateSubjects || state.rotateBodies) && state.templates.size > 1) {
                val slotIdx = state.sendCounter % state.templates.size
                val nextT = state.templates[slotIdx]
                Text(
                    text = "Next send → ${nextT.name} (slot #${slotIdx + 1}/${state.templates.size})",
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 11.sp,
                    color = p.sky
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SpamLinkHealthContent(
    vm: OutreachViewModel,
    state: WorkspaceUiState,
    subject: String,
    body: String
) {
    val p = LocalGlowPalette.current

    var report by remember { mutableStateOf(TemplateEngine.scanSpamAndLinks(subject, body, state.htmlMode)) }
    LaunchedEffect(subject, body, state.htmlMode) {
        delay(280L)
        report = TemplateEngine.scanSpamAndLinks(subject, body, state.htmlMode)
    }

    LaunchedEffect(report.hasIssues, state.spamAutoSuggest) {
        if (state.spamAutoSuggest && report.hasIssues && state.spamRewriteSuggestion == null && !state.spamAiLoading) {
            delay(2000L)
            vm.suggestCleanerVersion()
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!report.hasIssues) {
            Text("Offline scanner: 0 spam phrases, clean punctuation & links.", fontSize = 12.sp, color = p.success)
        } else {
                report.flaggedTerms.distinctBy { it.term }.forEach { m ->
                    val sug = state.termSuggestions[m.term]
                    val isTermLoading = m.term in state.loadingSpamTerms
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                                Text("Trigger (${m.source}): \"${m.term}\"", fontFamily = FontFamily.SansSerif, fontSize = 11.sp, color = p.amber)
                                if (sug != null) {
                                    Text("Suggestion: ${m.term} → $sug", fontFamily = FontFamily.SansSerif, fontSize = 11.sp, color = p.success)
                                }
                            }
                            if (sug != null) {
                                CompactOutlinedButton("Replace", textColor = p.success, onClick = { vm.replaceSpamTerm(m.term, sug) })
                            } else {
                                CompactOutlinedButton(
                                    text = if (isTermLoading) "Loading…" else "Suggest",
                                    enabled = !isTermLoading,
                                    textColor = p.sky,
                                    onClick = { vm.suggestSpamReplacement(m.term) }
                                )
                            }
                        }
                        if (isTermLoading) {
                            GlowProgressBar(height = 2.5.dp, color = p.sky, trackColor = p.surface1)
                        }
                    }
                }
                if (report.subjectExclamations > 2 || report.bodyExclamations > 4) {
                    Text("Excessive exclamation marks: ${report.subjectExclamations} in subject, ${report.bodyExclamations} in body", fontSize = 11.sp, color = p.amber)
                }
                if (report.capsWords.isNotEmpty()) {
                    Text("ALL-CAPS words: ${report.capsWords.joinToString(", ")}", fontSize = 11.sp, color = p.amber)
                }
                report.linkIssues.forEach { issue ->
                    Text("Link issue: $issue", fontSize = 11.sp, color = p.error)
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CompactOutlinedButton(
                    text = if (state.spamAiLoading) "Working…" else "Suggest cleaner version",
                    enabled = !state.spamAiLoading,
                    onClick = { vm.suggestCleanerVersion() }
                )
                CompactOutlinedButton(
                    text = if (state.spamAiLoading) "Checking…" else "Check with AI",
                    enabled = !state.spamAiLoading,
                    onClick = { vm.runAiSpamCheck() }
                )
            }

            if (state.spamAiLoading) {
                Text(
                    text = state.spamAiActionLabel.ifBlank { "Running AI check…" },
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 10.sp,
                    color = p.sky
                )
                GlowProgressBar(color = p.sky, trackColor = p.surface1)
                GlowSkeletonBox(height = 10.dp)
                GlowSkeletonBox(height = 10.dp, modifier = Modifier.fillMaxWidth(0.70f))
            }

            state.spamRewriteSuggestion?.let { sug ->
                Surface(
                    color = p.surface1,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("AI Cleaner Rewrite", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = p.sky)
                        Text("Subject: ${sug.subject}", fontSize = 11.sp, color = p.amber)
                        Text(sug.body, fontSize = 11.sp, color = p.textPrimary)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            CompactOutlinedButton("Use subject", onClick = { vm.applySpamSuggestion(true, false) })
                            CompactOutlinedButton("Use body", onClick = { vm.applySpamSuggestion(false, true) })
                            CompactButton("Use both", onClick = { vm.applySpamSuggestion(true, true) })
                            CompactOutlinedButton("Undo", onClick = { vm.undoSpamSuggestion() })
                            CompactOutlinedButton(
                                text = if (state.spamAiLoading) "Working…" else "Regenerate",
                                enabled = !state.spamAiLoading,
                                onClick = { vm.suggestCleanerVersion() }
                            )
                            CompactOutlinedButton("Dismiss", textColor = p.textMuted, onClick = { vm.dismissSpamSuggestion() })
                        }
                    }
                }
            }

            if (state.spamCheckAiResult.isNotBlank()) {
                Surface(
                    color = p.surface1,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = state.spamCheckAiResult,
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 11.sp,
                        color = p.textPrimary,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun rememberLoadedSampleRow(vm: OutreachViewModel, state: WorkspaceUiState): LeadRowItem? {
    val summary = state.allRows.firstOrNull { it.rowIndex == state.testSampleRowId }
        ?: state.allRows.firstOrNull()
    LaunchedEffect(summary?.rowIndex) {
        summary?.rowIndex?.let { vm.loadLeadRow(it) }
    }
    return summary?.rowIndex?.let { state.rowByIndex[it] }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MailtoLengthIndicator(
    vm: OutreachViewModel,
    state: WorkspaceUiState
) {
    val p = LocalGlowPalette.current
    if (state.htmlMode) {
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "html mode · body sent via clipboard",
                fontFamily = FontFamily.SansSerif,
                fontSize = 11.sp,
                color = p.textMuted
            )
        }
        return
    }
    val rawSubject by vm.subjectField.collectAsState()
    val rawBody by vm.plainBodyField.collectAsState()
    var debouncedSubject by remember { mutableStateOf(rawSubject.text) }
    var debouncedBody by remember { mutableStateOf(rawBody.text) }
    LaunchedEffect(rawSubject.text, rawBody.text) {
        delay(180)
        debouncedSubject = rawSubject.text
        debouncedBody = rawBody.text
    }
    val sampleRow = rememberLoadedSampleRow(vm, state)
    val emailH = state.activeCampaign.targetEmailHeader
    val sampleTo = sampleRow?.data?.get(emailH) ?: "lead@example.com"
    val mailtoLen = remember(
        sampleRow?.rowIndex,
        sampleTo,
        debouncedSubject,
        debouncedBody,
        state.sendCounter,
        state.templates,
        state.rotateSubjects,
        state.rotateBodies,
        state.normalSignatures,
        state.dropTwoLetterParts,
        state.activeCampaign.filters
    ) {
        val (sSubj, sBody) = if (sampleRow != null) vm.resolveNextSubjectAndBodyForRow(sampleRow, sampleTo)
        else debouncedSubject to debouncedBody
        TemplateEngine.buildMailto(sampleTo, sSubj, sBody).length
    }
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = "mailto length: $mailtoLen chars",
            fontFamily = FontFamily.SansSerif,
            fontSize = 11.sp,
            color = if (mailtoLen > 2000) p.amber else p.textMuted
        )
        if (mailtoLen > 2000) {
            MonoBadge("Approaching mobile link limit", p.amber)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ComposerBlock(
    vm: OutreachViewModel,
    state: WorkspaceUiState,
    editorMode: String,
    previewWidth: Int,
    onEditorModeChange: (String) -> Unit,
    onPreviewWidthChange: (Int) -> Unit
) {
    val p = LocalGlowPalette.current
    val camp = state.activeCampaign
    val sampleRow = rememberLoadedSampleRow(vm, state)
    val emailH = camp.targetEmailHeader
    val sampleEmail = sampleRow?.data?.get(emailH) ?: ""
    val derivedEmailName = TemplateEngine.deriveEmailName(sampleEmail, state.dropTwoLetterParts)

    var htmlEditorTab by rememberSaveable(state.layout.showHtmlModeTabs, state.layout.preferVisualHtmlEditor) {
        mutableIntStateOf(if (!state.layout.showHtmlModeTabs || state.layout.preferVisualHtmlEditor) 1 else 0)
    }
    var tagsExpanded by rememberSaveable(camp.headers.size) { mutableStateOf(camp.headers.size <= 12) }
    var sigsExpanded by rememberSaveable { mutableStateOf(false) }
    var previewMenuOpen by rememberSaveable { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SubjectFieldBox(
            vm = vm,
            spintaxLoadingField = state.spintaxLoadingField,
            activeProviderLabel = state.activeProvider.label
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(p.surface2)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf("Edit", "Preview").forEach { mode ->
                val selected = editorMode == mode
                Text(
                    text = mode,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    color = if (selected) p.textPrimary else p.textMuted,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) p.surface1 else Color.Transparent)
                        .clickable { onEditorModeChange(mode) }
                        .padding(vertical = 10.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }

        if (editorMode == "Preview") {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                CompactOutlinedButton(
                    text = if (previewWidth == 0) "Desktop" else "${previewWidth}px",
                    onClick = { previewMenuOpen = true }
                )
                DropdownMenu(expanded = previewMenuOpen, onDismissRequest = { previewMenuOpen = false }) {
                    listOf(0, 320, 375, 414).forEach { width ->
                        DropdownMenuItem(
                            text = { Text(if (width == 0) "Desktop" else "${width}px") },
                            onClick = {
                                onPreviewWidthChange(width)
                                previewMenuOpen = false
                            }
                        )
                    }
                }
            }
        }

        if (state.isDraftUnsynced) {
            Surface(
                color = p.amber.copy(alpha = 0.14f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Unsynced changes — active template differs", fontSize = 11.sp, color = p.amber, modifier = Modifier.weight(1f))
                    TextButton(onClick = { vm.syncDraftToActiveTemplate() }) {
                        Text("Sync", fontWeight = FontWeight.Bold, color = p.amber)
                    }
                }
            }
        }

        // Fluid TokenChipBar
        if (state.layout.showBlockColumnTags) {
            CollapsibleSubSection(
                title = "Column tags (${camp.headers.size + 1})",
                expanded = tagsExpanded,
                onToggle = { tagsExpanded = !tagsExpanded }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Remove two-letter email parts", fontSize = 11.sp, color = p.textMuted, modifier = Modifier.weight(1f))
                        Switch(checked = state.dropTwoLetterParts, onCheckedChange = { vm.setDropTwoLetterParts(it) })
                    }
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TokenChip(
                            token = "{use email address}",
                            sample = derivedEmailName.ifBlank { "John Doe" },
                            accent = p.amber,
                            onClick = { vm.insertTokenAtCursor("{use email address}") }
                        )
                        camp.headers.forEach { h ->
                            val sample = (sampleRow?.data?.get(h) ?: "").take(18)
                            TokenChip(
                                token = "{$h}",
                                sample = sample,
                                accent = p.sky,
                                onClick = { vm.insertTokenAtCursor("{$h}") }
                            )
                        }
                    }
                }
            }
        }

        // Plain-Text or Dual HTML Editor (isolated recomposition scopes)
        if (editorMode == "Edit") {
            if (!state.htmlMode) {
                PlainBodyEditorBox(
                    vm = vm,
                    spintaxLoadingField = state.spintaxLoadingField,
                    activeProviderLabel = state.activeProvider.label
                )
            } else {
                if (state.layout.showHtmlModeTabs) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterPillButton("Code", htmlEditorTab == 0, { htmlEditorTab = 0 }, modifier = Modifier.weight(1f))
                        FilterPillButton("Visual", htmlEditorTab == 1, { htmlEditorTab = 1 }, modifier = Modifier.weight(1f))
                    }
                }
                HtmlEditorContainer(vm = vm, state = state, htmlEditorTab = htmlEditorTab)
            }
        }

        // Signature Footer
        if (state.layout.showSignaturesSection) {
        CollapsibleSubSection(
            title = "Signatures (${state.normalSignatures.size})",
            expanded = sigsExpanded,
            onToggle = { sigsExpanded = !sigsExpanded }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                state.normalSignatures.forEachIndexed { idx, sig ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextField(
                            value = sig,
                            onValueChange = { txt ->
                                val list = state.normalSignatures.toMutableList()
                                list[idx] = txt
                                vm.updateNormalSignatures(list, state.normalRotateSignatures, state.normalSignatureMode)
                            },
                            label = { Text("Sig ${idx + 1}") },
                            modifier = Modifier.weight(1f)
                        )
                        CompactOutlinedButton("Del", textColor = p.error, onClick = {
                            val updated = state.normalSignatures.filterIndexed { i, _ -> i != idx }
                            vm.updateNormalSignatures(updated, state.normalRotateSignatures, state.normalSignatureMode)
                        })
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    CompactOutlinedButton("+ Add signature", onClick = {
                        vm.updateNormalSignatures(state.normalSignatures + "", state.normalRotateSignatures, state.normalSignatureMode)
                    })
                    FilterPillButton(
                        label = if (state.normalRotateSignatures) "Rotate: ${state.normalSignatureMode}" else "Rotate off",
                        selected = state.normalRotateSignatures,
                        onClick = { vm.updateNormalSignatures(state.normalSignatures, !state.normalRotateSignatures, state.normalSignatureMode) }
                    )
                    if (state.normalRotateSignatures) {
                        FilterPillButton(
                            label = if (state.normalSignatureMode == "random") "Random" else "Consecutive",
                            selected = true,
                            onClick = {
                                val nextMode = if (state.normalSignatureMode == "random") "sequential" else "random"
                                vm.updateNormalSignatures(state.normalSignatures, true, nextMode)
                            }
                        )
                    }
                }
            }
        }
        }

        // Unknown Token Warning (debounced, isolated recomposition scope)
        UnknownTokensBanner(vm = vm, htmlMode = state.htmlMode, headers = camp.headers)
    }
}

@Composable
private fun SubjectFieldBox(
    vm: OutreachViewModel,
    spintaxLoadingField: ComposerFocusField?,
    activeProviderLabel: String
) {
    val p = LocalGlowPalette.current
    val subjectTfv by vm.subjectField.collectAsState()
    val isLoading = spintaxLoadingField == ComposerFocusField.SUBJECT
    TextField(
        value = subjectTfv,
        onValueChange = { vm.onSubjectChange(it) },
        label = { Text("Subject (supports {Hi|Hello} spintax)") },
        textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.SansSerif, fontSize = 14.sp),
        shape = RoundedCornerShape(12.dp),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = p.surface2,
            unfocusedContainerColor = p.surface2,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            cursorColor = p.sky,
            focusedTextColor = p.textPrimary,
            unfocusedTextColor = p.textPrimary
        ),
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { if (it.isFocused) vm.lastFocusedField = ComposerFocusField.SUBJECT }
    )
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        CompactOutlinedButton(
            text = if (isLoading) "Generating…" else "✦ Spintax subject",
            enabled = spintaxLoadingField == null,
            textColor = p.sky,
            onClick = { vm.generateSpintaxForField(ComposerFocusField.SUBJECT) }
        )
    }
    if (isLoading) {
        Text(
            text = "Generating spintax with $activeProviderLabel…",
            fontFamily = FontFamily.SansSerif,
            fontSize = 10.sp,
            color = p.sky
        )
        GlowProgressBar(color = p.sky, trackColor = p.surface1)
    }
}

@Composable
private fun PlainBodyEditorBox(
    vm: OutreachViewModel,
    spintaxLoadingField: ComposerFocusField?,
    activeProviderLabel: String
) {
    val p = LocalGlowPalette.current
    val plainBodyTfv by vm.plainBodyField.collectAsState()
    val isLoading = spintaxLoadingField == ComposerFocusField.PLAIN_BODY
    TextField(
        value = plainBodyTfv,
        onValueChange = { vm.onPlainBodyChange(it) },
        label = { Text("Plain-Text Body") },
        minLines = 5,
        textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.SansSerif, fontSize = 14.sp),
        shape = RoundedCornerShape(12.dp),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = p.surface2,
            unfocusedContainerColor = p.surface2,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            cursorColor = p.sky,
            focusedTextColor = p.textPrimary,
            unfocusedTextColor = p.textPrimary
        ),
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { if (it.isFocused) vm.lastFocusedField = ComposerFocusField.PLAIN_BODY }
    )
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        CompactOutlinedButton(
            text = if (isLoading) "Generating…" else "✦ Spintax body",
            enabled = spintaxLoadingField == null,
            textColor = p.sky,
            onClick = { vm.generateSpintaxForField(ComposerFocusField.PLAIN_BODY) }
        )
    }
    if (isLoading) {
        Text(
            text = "Generating spintax with $activeProviderLabel…",
            fontFamily = FontFamily.SansSerif,
            fontSize = 10.sp,
            color = p.sky
        )
        GlowProgressBar(color = p.sky, trackColor = p.surface1)
    }
}

@Composable
private fun HtmlEditorContainer(
    vm: OutreachViewModel,
    state: WorkspaceUiState,
    htmlEditorTab: Int
) {
    val p = LocalGlowPalette.current
    val htmlCodeTfv by vm.htmlCodeField.collectAsState()
    val isHtmlSpintaxLoading = state.spintaxLoadingField == ComposerFocusField.HTML_CODE ||
        state.spintaxLoadingField == ComposerFocusField.VISUAL_HTML
    if (htmlEditorTab == 0) {
        if (state.layout.showFormattingTools) {
            HtmlCodeRichToolsBar(codeValue = htmlCodeTfv, onCodeChange = { vm.onHtmlCodeChange(it) })
        }
        TextField(
            value = htmlCodeTfv,
            onValueChange = { vm.onHtmlCodeChange(it) },
            label = { Text("HTML Source") },
            minLines = 7,
            textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.SansSerif, fontSize = 12.sp),
            shape = RoundedCornerShape(12.dp),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = p.surface2,
                unfocusedContainerColor = p.surface2,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                cursorColor = p.sky,
                focusedTextColor = p.textPrimary,
                unfocusedTextColor = p.textPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { if (it.isFocused) vm.lastFocusedField = ComposerFocusField.HTML_CODE }
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            CompactOutlinedButton(
                text = if (isHtmlSpintaxLoading) "Generating…" else "✦ Spintax HTML",
                enabled = state.spintaxLoadingField == null,
                textColor = p.sky,
                onClick = { vm.generateSpintaxForField(ComposerFocusField.HTML_CODE) }
            )
        }
        if (isHtmlSpintaxLoading) {
            Text(
                text = "Generating spintax with ${state.activeProvider.label}…",
                fontFamily = FontFamily.SansSerif,
                fontSize = 10.sp,
                color = p.sky
            )
            GlowProgressBar(color = p.sky, trackColor = p.surface1)
        }
    } else {
        VisualHtmlEditorPanel(
            htmlValue = htmlCodeTfv.text,
            savedColors = state.savedColors,
            savedBlocks = state.savedBlocks,
            showFormattingTools = state.layout.showFormattingTools,
            onHtmlChanged = { vm.onVisualHtmlChange(it) },
            onSaveColor = { vm.saveCustomColor(it) },
            onSaveBlock = { n, h -> vm.saveReusableBlock(n, h) },
            onDeleteBlock = { vm.deleteSavedBlock(it) },
            onToast = { vm.showToast(it) }
        )
    }
}

@Composable
private fun UnknownTokensBanner(
    vm: OutreachViewModel,
    htmlMode: Boolean,
    headers: List<String>
) {
    if (headers.isEmpty()) return
    val p = LocalGlowPalette.current
    val subjectTfv by vm.subjectField.collectAsState()
    val bodyTfv by (if (htmlMode) vm.htmlCodeField else vm.plainBodyField).collectAsState()
    var debouncedSubject by remember { mutableStateOf(subjectTfv.text) }
    var debouncedBody by remember { mutableStateOf(bodyTfv.text) }
    LaunchedEffect(htmlMode) {
        debouncedBody = bodyTfv.text
    }
    LaunchedEffect(subjectTfv.text, bodyTfv.text) {
        if (debouncedSubject != subjectTfv.text || debouncedBody != bodyTfv.text) {
            delay(220)
            debouncedSubject = subjectTfv.text
            debouncedBody = bodyTfv.text
        }
    }
    val unknowns = remember(debouncedSubject, debouncedBody, headers) {
        TemplateEngine.findUnknownTokens("$debouncedSubject\n$debouncedBody", headers)
    }
    if (unknowns.isNotEmpty()) {
        Surface(
            color = p.amber.copy(alpha = 0.12f),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            val msg = unknowns.joinToString(", ") { (tok, sug) ->
                if (sug != null) "{$tok} (did you mean {$sug}?)" else "{$tok}"
            }
            Text(
                text = "Unknown tokens render blank: $msg",
                fontFamily = FontFamily.SansSerif,
                fontSize = 11.sp,
                color = p.amber,
                modifier = Modifier.padding(8.dp)
            )
        }
    }
}

@Composable
private fun TokenChip(token: String, sample: String, accent: Color, onClick: () -> Unit) {
    val p = LocalGlowPalette.current
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(accent.copy(alpha = 0.11f))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 5.dp)
    ) {
        Text(token, fontFamily = FontFamily.SansSerif, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = accent)
        if (sample.isNotBlank()) {
            Text(sample, fontSize = 10.sp, color = p.textMuted, maxLines = 1)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
@Composable
private fun LiveHtmlPreviewBlock(
    vm: OutreachViewModel,
    state: WorkspaceUiState,
    flattener: HtmlClipboardFlattener,
    previewWidth: Int
) {
    val p = LocalGlowPalette.current
    var renderRecoveryKey by remember { mutableIntStateOf(0) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val mobileMode = previewWidth > 0
    var zoom by rememberSaveable { mutableIntStateOf(100) }
    var allowPreviewScroll by rememberSaveable { mutableStateOf(false) }
    var previewExpanded by rememberSaveable { mutableStateOf(false) }
    var isFlatteningCopy by remember { mutableStateOf(false) }
    var isPreviewWebLoading by remember(renderRecoveryKey) { mutableStateOf(true) }

    CollapsibleSubSection(
        title = "Live HTML Preview",
        expanded = previewExpanded,
        onToggle = { previewExpanded = !previewExpanded },
        badge = if (mobileMode) "${previewWidth}px · $zoom%" else "Desktop · $zoom%",
        accent = p.sky
    ) {
        val rawHtmlCode by vm.htmlCodeField.collectAsState()
        var debouncedHtmlCode by remember { mutableStateOf(rawHtmlCode.text) }
        LaunchedEffect(rawHtmlCode.text) {
            if (debouncedHtmlCode != rawHtmlCode.text) {
                delay(200)
                debouncedHtmlCode = rawHtmlCode.text
            }
        }

        val sampleRow = rememberLoadedSampleRow(vm, state)
        val sampleEmail = sampleRow?.data?.get(state.activeCampaign.targetEmailHeader) ?: ""
        val rendered = remember(debouncedHtmlCode, sampleRow, state.sendCounter, state.dropTwoLetterParts, state.activeCampaign.filters, state.normalSignatures) {
            val base = TemplateEngine.autoFormatHtml(
                TemplateEngine.renderTemplate(debouncedHtmlCode, sampleRow?.data, sampleEmail, state.sendCounter, state.dropTwoLetterParts, state.activeCampaign.filters)
            )
            val sig = state.normalSignatures.firstOrNull { it.isNotBlank() }.orEmpty()
            if (sig.isNotBlank()) TemplateEngine.appendSignature(base, sig, true) else base
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ActionButton(
                    text = if (isFlatteningCopy) "Copying…" else "Copy template",
                    enabled = !isFlatteningCopy,
                    color = p.sky,
                    onClick = {
                        isFlatteningCopy = true
                        scope.launch {
                            try {
                                val flat = flattener.flatten(rendered)
                                EmailIntentHelper.copyRichHtmlToClipboard(context, flat)
                                vm.showToast("Rich HTML template copied!")
                            } finally {
                                isFlatteningCopy = false
                            }
                        }
                    }
                )
            }
            if (isFlatteningCopy) {
                GlowProgressBar(color = p.sky, trackColor = p.surface1)
                GlowSkeletonBox(height = 10.dp)
                GlowSkeletonBox(height = 10.dp, modifier = Modifier.fillMaxWidth(0.70f))
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterPillButton("-", false, { zoom = (zoom - 10).coerceAtLeast(50) })
                FilterPillButton("${zoom}%", true, { zoom = 100 })
                FilterPillButton("+", false, { zoom = (zoom + 10).coerceAtMost(200) })
                FilterPillButton(
                    label = if (allowPreviewScroll) "Preview scroll" else "Scroll page",
                    selected = allowPreviewScroll,
                    onClick = { allowPreviewScroll = !allowPreviewScroll }
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(300.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White),
                contentAlignment = Alignment.TopCenter
            ) {
                val widthMod = if (mobileMode) Modifier.width(previewWidth.dp) else Modifier.fillMaxWidth()
                key(renderRecoveryKey) {
                    AndroidView(
                        factory = { ctx ->
                            WebView(ctx).apply {
                                settings.javaScriptEnabled = false
                                installSafeWebViewClient(
                                    this,
                                    onPageLoading = { l -> post { isPreviewWebLoading = l } }
                                ) {
                                    post { renderRecoveryKey++ }
                                }
                                setOnTouchListener { v, ev ->
                                    when (ev.actionMasked) {
                                        MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE ->
                                            v.parent?.requestDisallowInterceptTouchEvent(allowPreviewScroll)
                                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                                            v.parent?.requestDisallowInterceptTouchEvent(false)
                                    }
                                    false
                                }
                            }
                        },
                        update = { wv ->
                            val doc = "<!doctype html><html><body style=\"margin:0;padding:12px;background:#fff;zoom:${zoom}%;\">$rendered</body></html>"
                            if (wv.tag != doc) {
                                wv.tag = doc
                                isPreviewWebLoading = true
                                wv.loadDataWithBaseURL(null, doc, "text/html", "UTF-8", null)
                            }
                        },
                        onRelease = { safelyDestroyWebView(it) },
                        modifier = widthMod.fillMaxHeight()
                    )
                }
                if (isPreviewWebLoading) {
                    GlowProgressBar(
                        height = 2.5.dp,
                        color = p.sky,
                        trackColor = Color.Transparent,
                        modifier = Modifier.align(Alignment.TopCenter)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TestSandboxContent(vm: OutreachViewModel, state: WorkspaceUiState) {
    val p = LocalGlowPalette.current
    val context = LocalContext.current

    val recipients = TemplateEngine.extractPastedEmails(state.testRecipientText)
    val sampleRow = rememberLoadedSampleRow(vm, state)
    val firstAddr = recipients.firstOrNull() ?: "test@example.com"
    val (subjPreview, bodyPreview) = if (sampleRow != null) vm.resolveNextSubjectAndBodyForRow(sampleRow, firstAddr)
    else vm.subjectField.collectAsState().value.text to vm.plainBodyField.collectAsState().value.text
    val mailtoLen = TemplateEngine.buildMailto(recipients.joinToString(","), subjPreview, if (state.htmlMode) "" else bodyPreview).length

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (state.autoBcc.isVisible) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("BCC next ${state.autoBcc.count} leads on test", fontSize = 11.sp, color = p.sky, modifier = Modifier.weight(1f))
                Switch(checked = state.autoBcc.testEnabled, onCheckedChange = { vm.updateAutoBcc(state.autoBcc.copy(testEnabled = it)) })
            }
        }

        TextField(
            value = state.testRecipientText,
            onValueChange = { vm.updateTestRecipients(it, autoFormatOnPaste = true) },
            label = { Text("Test Recipients (${recipients.size} valid)") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth()
        )
        if (!state.htmlMode && mailtoLen > 2000) {
            Text("⚠ mailto length $mailtoLen chars (>2,000 limit risk)", fontSize = 11.sp, color = p.amber)
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextField(
                value = state.testSampleRowId.toString(),
                onValueChange = { v -> vm.setTestSampleRowId(v.filter { it.isDigit() }.toIntOrNull() ?: 0) },
                label = { Text("Sample Row #") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            CompactOutlinedButton("Shuffle row", onClick = { vm.randomizeSampleRow() })
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Auto-format & generate on paste", fontSize = 11.sp, color = p.textPrimary, modifier = Modifier.weight(1f))
            Switch(checked = state.testAutoPaste, onCheckedChange = { vm.setTestOptions(it, state.testRandomizePerSend) })
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Randomize data per send", fontSize = 11.sp, color = p.textPrimary, modifier = Modifier.weight(1f))
            Switch(checked = state.testRandomizePerSend, onCheckedChange = { vm.setTestOptions(state.testAutoPaste, it) })
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CompactOutlinedButton("Generate test emails", onClick = { vm.generateTestChips() })
            ActionButton(
                text = if (state.isPreparingSend) "Preparing…" else "Send to all at once",
                enabled = recipients.isNotEmpty() && !state.isPreparingSend,
                color = p.amber,
                onClick = { vm.sendTestDraft(context, recipients.joinToString(",")) }
            )
        }
        if (state.isPreparingSend) {
            Text(
                text = if (state.htmlMode) "Flattening HTML & preparing email…" else "Opening email app…",
                fontFamily = FontFamily.SansSerif,
                fontSize = 10.sp,
                color = p.sky
            )
            GlowProgressBar(color = p.sky, trackColor = p.surface1)
        }

        if (state.testGeneratedChips.isNotEmpty()) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                state.testGeneratedChips.forEach { email ->
                    FilterPillButton(
                        label = "➤ $email",
                        selected = true,
                        onClick = { vm.sendTestDraft(context, email, forceRandomRow = state.testRandomizePerSend) },
                        accent = p.sky
                    )
                }
            }
        }

        Text("Subject preview: $subjPreview", fontFamily = FontFamily.SansSerif, fontSize = 11.sp, color = p.textMuted)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun QueueAndFiltersContent(vm: OutreachViewModel, state: WorkspaceUiState) {
    val p = LocalGlowPalette.current
    val context = LocalContext.current
    val camp = state.activeCampaign
    var searchEmailQuery by rememberSaveable(camp.id) { mutableStateOf(camp.queueSearchPersisted) }
    var processedSearch by rememberSaveable { mutableStateOf("") }
    var presetNameInput by remember { mutableStateOf("") }
    var columnAnalysis by remember { mutableStateOf<ColumnAnalysisResult?>(null) }
    var rowMaps by remember { mutableStateOf<List<Map<String, String>>>(emptyList()) }
    val scope = rememberCoroutineScope()

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterPillButton("All", state.queueViewFilter == QueueViewFilter.ALL, { vm.setQueueViewFilter(QueueViewFilter.ALL) })
                FilterPillButton("Pending", state.queueViewFilter == QueueViewFilter.ACTIVE_ONLY, { vm.setQueueViewFilter(QueueViewFilter.ACTIVE_ONLY) })
                FilterPillButton("Done", state.queueViewFilter == QueueViewFilter.PROCESSED, { vm.setQueueViewFilter(QueueViewFilter.PROCESSED) })
                FilterPillButton("Failed", state.queueViewFilter == QueueViewFilter.FAILED, { vm.setQueueViewFilter(QueueViewFilter.FAILED) }, accent = p.error)
                if (state.dedupeEnabled) {
                    FilterPillButton("Hide contacted", state.hideContacted, { vm.toggleHideContacted() }, accent = p.amber)
                }
                if (state.validityEnabled) {
                    FilterPillButton("Hide invalid", state.hideInvalid, { vm.toggleHideInvalid() }, accent = p.error)
                }
                if (camp.targetEmailHeader.isNotBlank()) {
                    val hideDigitEmails = camp.filters.any {
                        it.header.equals(camp.targetEmailHeader, ignoreCase = true) &&
                            it.matchType == MatchType.EMAIL_NOT_MIN_DIGITS &&
                            (it.value.ifBlank { "2" }.toIntOrNull() ?: 2) >= 2
                    }
                    val hideRepeatedEmails = camp.filters.any {
                        it.header.equals(camp.targetEmailHeader, ignoreCase = true) &&
                            it.matchType == MatchType.EMAIL_CONSECUTIVE_LETTERS
                    }
                    val hideSuspiciousEmails = camp.filters.any {
                        it.header.equals(camp.targetEmailHeader, ignoreCase = true) &&
                            it.matchType == MatchType.EMAIL_NOT_SUSPICIOUS_LOCAL
                    }
                    FilterPillButton(
                        "Hide emails with 2+ digits",
                        hideDigitEmails,
                        {
                            val next = if (hideDigitEmails) {
                                camp.filters.filterNot {
                                    it.header.equals(camp.targetEmailHeader, ignoreCase = true) &&
                                        it.matchType == MatchType.EMAIL_NOT_MIN_DIGITS
                                }
                            } else {
                                camp.filters + FilterRule(
                                    header = camp.targetEmailHeader,
                                    matchType = MatchType.EMAIL_NOT_MIN_DIGITS,
                                    value = "2"
                                )
                            }
                            vm.updateActiveCampaign { c -> c.copy(filters = next) }
                        },
                        accent = p.amber
                    )
                    FilterPillButton(
                        "Hide repeated letters",
                        hideRepeatedEmails,
                        {
                            val next = if (hideRepeatedEmails) {
                                camp.filters.filterNot {
                                    it.header.equals(camp.targetEmailHeader, ignoreCase = true) &&
                                        it.matchType == MatchType.EMAIL_NOT_CONSECUTIVE_LETTERS
                                }
                            } else {
                                camp.filters + FilterRule(
                                    header = camp.targetEmailHeader,
                                    matchType = MatchType.EMAIL_NOT_CONSECUTIVE_LETTERS,
                                    value = "3"
                                )
                            }
                            vm.updateActiveCampaign { c -> c.copy(filters = next) }
                        },
                        accent = p.amber
                    )
                    FilterPillButton(
                        "Hide suspicious emails",
                        hideSuspiciousEmails,
                        {
                            val next = if (hideSuspiciousEmails) {
                                camp.filters.filterNot {
                                    it.header.equals(camp.targetEmailHeader, ignoreCase = true) &&
                                        it.matchType == MatchType.EMAIL_NOT_SUSPICIOUS_LOCAL
                                }
                            } else {
                                camp.filters + FilterRule(
                                    header = camp.targetEmailHeader,
                                    matchType = MatchType.EMAIL_NOT_SUSPICIOUS_LOCAL
                                )
                            }
                            vm.updateActiveCampaign { c -> c.copy(filters = next) }
                        },
                        accent = p.error
                    )
                }
            }

            Surface(
                color = p.surface2,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Start queue position",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = p.textPrimary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterPillButton(
                            "Filtered leads",
                            camp.startFromFilteredQueue,
                            {
                                vm.updateActiveCampaign { c -> c.copy(startFromFilteredQueue = true) }
                            },
                            modifier = Modifier.weight(1f)
                        )
                        FilterPillButton(
                            "Whole CSV",
                            !camp.startFromFilteredQueue,
                            {
                                vm.updateActiveCampaign { c -> c.copy(startFromFilteredQueue = false) }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    var startPosition by remember(state.startFromRow) {
                        mutableStateOf(state.startFromRow?.toString().orEmpty())
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        TextField(
                            value = startPosition,
                            onValueChange = {
                                startPosition = it.filter(Char::isDigit)
                                vm.setStartFromRow(startPosition.toIntOrNull())
                            },
                            label = {
                                Text(if (camp.startFromFilteredQueue) "Position in filtered queue" else "Row number in whole CSV")
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        CompactOutlinedButton("Clear", onClick = {
                            startPosition = ""
                            vm.setStartFromRow(null)
                        })
                    }
                    Text(
                        text = if (camp.startFromFilteredQueue)
                            "Position is counted after all current filters are applied."
                        else
                            "Position is counted using row numbers in the original CSV.",
                        fontSize = 10.sp,
                        color = p.textMuted
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text("Strict queue mode", fontSize = 12.sp, color = p.textPrimary)
                    if (camp.filterStrictMode && state.strictHiddenCount > 0) {
                        Text("${state.strictHiddenCount} non-matching rows hidden", fontSize = 10.sp, color = p.amber)
                    }
                }
                Switch(checked = camp.filterStrictMode, onCheckedChange = { vm.updateActiveCampaign { c -> c.copy(filterStrictMode = it) } })
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Restrict recipients to matching emails", fontSize = 12.sp, color = p.textPrimary, modifier = Modifier.weight(1f).padding(end = 8.dp))
                Switch(checked = camp.restrictRecipientsToFilter, onCheckedChange = { vm.updateActiveCampaign { c -> c.copy(restrictRecipientsToFilter = it) } })
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Show popular values (Commons)", fontSize = 12.sp, color = p.textPrimary, modifier = Modifier.weight(1f).padding(end = 8.dp))
                Switch(checked = state.layout.showFilterCommons, onCheckedChange = { vm.updateLayoutConfig(state.layout.copy(showFilterCommons = it)) })
            }

            Text("Queue Ordering", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = p.textPrimary)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                QueueOrderMode.entries.forEach { mode ->
                    FilterPillButton(mode.label, camp.queueOrder == mode, {
                        vm.updateActiveCampaign { c -> c.copy(queueOrder = mode) }
                    })
                }
                FilterPillButton(camp.queueOrderDir.label, true, {
                    val next = if (camp.queueOrderDir == QueueOrderDir.ASC) QueueOrderDir.DESC else QueueOrderDir.ASC
                    vm.updateActiveCampaign { c -> c.copy(queueOrderDir = next) }
                }, accent = p.amber)
                if (camp.queueOrder == QueueOrderMode.RANDOM) {
                    FilterPillButton("Shuffle", false, {
                        vm.updateActiveCampaign { c -> c.copy(queueShuffleSeed = c.queueShuffleSeed + 1) }
                    }, accent = p.sky)
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Filters (${state.matchingPendingCount} of ${state.totalPendingCount} pending match)", fontSize = 12.sp, color = p.textPrimary, modifier = Modifier.weight(1f))
                if (camp.filters.isNotEmpty()) {
                    TextButton(onClick = { vm.updateActiveCampaign { c -> c.copy(filters = emptyList()) } }) {
                        Text("clear all", color = p.error, fontSize = 11.sp)
                    }
                }
            }
            if (camp.filters.size >= 2) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterPillButton("Match All", camp.filterMatchMode == "all", { vm.updateActiveCampaign { c -> c.copy(filterMatchMode = "all") } }, modifier = Modifier.weight(1f))
                    FilterPillButton("Match Any", camp.filterMatchMode == "any", { vm.updateActiveCampaign { c -> c.copy(filterMatchMode = "any") } }, modifier = Modifier.weight(1f))
                }
            }

            camp.filters.forEachIndexed { idx, rule ->
                FilterRuleRow(
                    rule = rule,
                    headers = camp.headers,
                    emailHeader = camp.targetEmailHeader,
                    rowsData = rowMaps,
                    showCommons = state.layout.showFilterCommons,
                    onAnalyze = {
                        if (rule.header.isNotBlank()) {
                            scope.launch(Dispatchers.IO) {
                                val loadedRows = vm.loadFullRows().map { it.data }
                                rowMaps = loadedRows
                                columnAnalysis = ColumnAnalytics.analyze(loadedRows, rule.header)
                            }
                        }
                    },
                    onUpdate = { updatedRule ->
                        val next = camp.filters.toMutableList()
                        next[idx] = updatedRule
                        vm.updateActiveCampaign { c -> c.copy(filters = next) }
                    },
                    onDelete = {
                        vm.updateActiveCampaign { c -> c.copy(filters = c.filters.filterIndexed { i, _ -> i != idx }) }
                    }
                )
            }

            CompactOutlinedButton(
                text = "+ Add filter",
                onClick = {
                    val defHeader = camp.headers.firstOrNull().orEmpty()
                    val newRule = FilterRule(header = defHeader, matchType = MatchType.CONTAINS)
                    vm.updateActiveCampaign { c -> c.copy(filters = c.filters + newRule) }
                }
            )

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextField(
                    value = presetNameInput,
                    onValueChange = { presetNameInput = it },
                    label = { Text("Save filter preset") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                CompactButton("Save", onClick = { vm.saveFilterPreset(presetNameInput); presetNameInput = "" })
            }
            if (state.filterPresets.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    state.filterPresets.forEach { pr ->
                        FilterPillButton(pr.name, false, { vm.applyFilterPreset(pr) }, accent = p.sky)
                    }
                }
            }

    if (state.allRows.isNotEmpty() && state.queueViewFilter != QueueViewFilter.PROCESSED) {
        Spacer(Modifier.height(6.dp))
        TextField(
            value = searchEmailQuery,
            onValueChange = {
                searchEmailQuery = it
                vm.updateActiveCampaign { c -> c.copy(queueSearchPersisted = it) }
            },
            label = { Text("Search by Email or #row…") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        if (searchEmailQuery.isNotBlank()) {
            val q = searchEmailQuery.trim()
            val emailH = camp.targetEmailHeader
            val found = remember(q, state.allRows) {
                state.allRows.filter { r ->
                    val statusMatches = when (state.queueViewFilter) {
                        QueueViewFilter.ALL -> r.state != RowState.SKIPPED
                        QueueViewFilter.ACTIVE_ONLY -> r.state == RowState.PENDING
                        QueueViewFilter.PROCESSED -> r.state == RowState.PROCESSED
                        QueueViewFilter.FAILED -> r.state == RowState.SKIPPED
                    }
                    statusMatches && (
                        "#${r.rowIndex}".contains(q, true) ||
                        r.rowIndex.toString() == q ||
                        r.email.contains(q, true)
                    )
                }.take(50)
            }
            if (found.isNotEmpty()) {
                val top = found.first()
                LaunchedEffect(top.rowIndex) { vm.loadLeadRow(top.rowIndex) }
                val topFullRow = state.rowByIndex[top.rowIndex]
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("${found.size} matches", fontSize = 11.sp, color = p.textMuted)
                    TextButton(onClick = {
                        val details = topFullRow?.data?.entries
                            ?.filter { it.value.isNotBlank() }
                            ?.mapIndexed { i, e -> "${i + 1}. ${e.key}: ${e.value}" }
                            ?.joinToString("\n")
                            ?: top.email
                        EmailIntentHelper.copyPlainText(context, "Lead Details", details)
                        vm.showToast("Copied details for #${top.rowIndex}")
                    }) {
                        Text("Copy details for top match", fontSize = 11.sp, color = p.sky)
                    }
                }
                Surface(
                    color = p.surface2,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 180.dp)
                ) {
                    LazyColumn(contentPadding = PaddingValues(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        items(found, key = { it.rowIndex }) { r ->
                            Row(
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(p.surface1).padding(horizontal = 8.dp, vertical = 5.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "#${r.rowIndex} · ${r.email}",
                                    fontSize = 11.sp,
                                    color = p.textPrimary,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (r.state == RowState.PROCESSED) {
                                    MonoBadge("done", p.success)
                                    Spacer(Modifier.width(4.dp))
                                }
                                if (r.state == RowState.SKIPPED) {
                                    MonoBadge("failed", p.error)
                                    Spacer(Modifier.width(4.dp))
                                }
                                CompactOutlinedButton("Load", textColor = p.amber, onClick = { vm.setJumpToRow(r.rowIndex) })
                            }
                        }
                    }
                }
            }
        }
    }

    if (state.queueViewFilter == QueueViewFilter.PROCESSED) {
        Spacer(Modifier.height(6.dp))
        TextField(
            value = processedSearch,
            onValueChange = { processedSearch = it },
            label = { Text("Search processed by email, row #, or any field…") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        val processedItems = remember(processedSearch, state.allRows) {
            val q = processedSearch.trim()
            state.allRows.filter { r ->
                r.state == RowState.PROCESSED && (q.isEmpty() || "#${r.rowIndex}".contains(q, true) || r.email.contains(q, true))
            }
        }
        Surface(
            color = p.surface2,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp)
        ) {
            if (processedItems.isEmpty()) {
                Text(
                    text = "No done leads match this search",
                    style = MaterialTheme.typography.bodyMedium,
                    color = p.textMuted,
                    modifier = Modifier.padding(12.dp)
                )
            }
            LazyColumn(contentPadding = PaddingValues(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(processedItems, key = { it.rowIndex }) { r ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(p.surface1).padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "#${r.rowIndex} · ${r.email}",
                            fontSize = 12.sp,
                            color = p.textPrimary,
                            modifier = Modifier.weight(1f).padding(end = 6.dp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        CompactOutlinedButton("Resend", onClick = { vm.sendCurrentLead(context, r.rowIndex) })
                    }
                }
            }
        }
    }

    columnAnalysis?.let { res ->
        AnalyticsSheet(result = res, onDismiss = { columnAnalysis = null })
    }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterRuleRow(
    rule: FilterRule,
    headers: List<String>,
    emailHeader: String,
    rowsData: List<Map<String, String>>,
    showCommons: Boolean,
    onAnalyze: () -> Unit,
    onUpdate: (FilterRule) -> Unit,
    onDelete: () -> Unit
) {
    val p = LocalGlowPalette.current
    var colOpen by remember { mutableStateOf(false) }
    var matchOpen by remember { mutableStateOf(false) }
    var commonsExpanded by remember(rule.id, rule.header) { mutableStateOf(false) }
    val commons = remember(showCommons, rule.showCommons, rule.header, rowsData) {
        if (showCommons && rule.showCommons && rule.header.isNotBlank() && rowsData.isNotEmpty()) {
            ColumnAnalytics.analyzeForCommons(rowsData, rule.header)
        } else null
    }

    Surface(
        color = p.surface1,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.weight(1f)) {
                    CompactOutlinedButton(
                        text = rule.header.ifBlank { "Pick column" },
                        onClick = { colOpen = true },
                        modifier = Modifier.fillMaxWidth()
                    )
                    DropdownMenu(expanded = colOpen, onDismissRequest = { colOpen = false }) {
                        headers.forEach { h ->
                            DropdownMenuItem(text = { Text(h) }, onClick = { onUpdate(rule.copy(header = h, value = "", values = emptyList())); colOpen = false })
                        }
                    }
                }
                if (showCommons) {
                    FilterPillButton(
                        label = if (rule.showCommons) "Commons: On" else "Commons: Off",
                        selected = rule.showCommons,
                        accent = p.sky,
                        onClick = { onUpdate(rule.copy(showCommons = !rule.showCommons)) }
                    )
                }
                CompactOutlinedButton("✕", textColor = p.error, onClick = onDelete)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.weight(1f)) {
                    CompactOutlinedButton(
                        text = "Condition: ${rule.matchType.label}",
                        onClick = { matchOpen = true },
                        modifier = Modifier.fillMaxWidth()
                    )
                    DropdownMenu(expanded = matchOpen, onDismissRequest = { matchOpen = false }) {
                        val availableTypes = if (rule.header.equals(emailHeader, ignoreCase = true)) {
                            MatchType.entries
                        } else {
                            MatchType.entries.filter {
                                it != MatchType.EMAIL_MIN_DIGITS &&
                                    it != MatchType.EMAIL_CONSECUTIVE_LETTERS &&
                                    it != MatchType.EMAIL_SUSPICIOUS_LOCAL
                            }
                        }
                        availableTypes.forEach { mt ->
                            DropdownMenuItem(text = { Text(mt.label) }, onClick = { onUpdate(rule.copy(matchType = mt)); matchOpen = false })
                        }
                    }
                }
                CompactOutlinedButton("Stats", textColor = p.sky, onClick = onAnalyze)
            }
            if (commons != null && commons.chips.isNotEmpty()) {
                val kindLabel = when (commons.kind) {
                    CommonsKind.EMAIL -> "Email domains"
                    CommonsKind.URL -> "Hosts & TLDs"
                    CommonsKind.NUMBER -> "Numeric"
                    CommonsKind.CATEGORY -> "Popular values"
                    CommonsKind.TEXT -> "Field presence"
                }
                CollapsibleSubSection(
                    title = "Commons · $kindLabel",
                    expanded = commonsExpanded,
                    onToggle = { commonsExpanded = !commonsExpanded },
                    badge = "${commons.chips.size}",
                    accent = p.sky
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        commons.numericStats?.let { st ->
                            Text(
                                text = "Min ${st.min} · Median ${st.median} · Max ${st.max} (${st.count} rows)",
                                fontFamily = FontFamily.SansSerif,
                                fontSize = 10.sp,
                                color = p.textMuted
                            )
                        }
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            commons.chips.forEach { chip ->
                                val activeVals = when {
                                    rule.values.isNotEmpty() -> rule.values
                                    rule.value.isNotBlank() -> listOf(rule.value.trim())
                                    else -> emptyList()
                                }
                                val isSelected = if (chip.matchType == MatchType.IS_EMPTY || chip.matchType == MatchType.IS_NOT_EMPTY) {
                                    rule.matchType == chip.matchType
                                } else {
                                    rule.matchType == chip.matchType && activeVals.any { it.equals(chip.value, ignoreCase = true) }
                                }
                                FilterPillButton(
                                    label = "${chip.label} (${chip.count})",
                                    selected = isSelected,
                                    accent = p.sky,
                                    onClick = {
                                        if (chip.matchType == MatchType.IS_EMPTY || chip.matchType == MatchType.IS_NOT_EMPTY ||
                                            chip.matchType == MatchType.GREATER_THAN || chip.matchType == MatchType.LESS_THAN
                                        ) {
                                            onUpdate(rule.copy(matchType = chip.matchType, value = chip.value, values = emptyList()))
                                        } else {
                                            val currentVals = if (rule.matchType == chip.matchType) {
                                                if (rule.values.isNotEmpty()) rule.values
                                                else if (rule.value.isNotBlank()) listOf(rule.value.trim())
                                                else emptyList()
                                            } else emptyList()
                                            val nextVals = if (currentVals.any { it.equals(chip.value, ignoreCase = true) }) {
                                                currentVals.filterNot { it.equals(chip.value, ignoreCase = true) }
                                            } else {
                                                currentVals + chip.value
                                            }
                                            when {
                                                nextVals.isEmpty() -> onUpdate(rule.copy(matchType = chip.matchType, value = "", values = emptyList()))
                                                nextVals.size == 1 -> onUpdate(rule.copy(matchType = chip.matchType, value = nextVals.first(), values = emptyList()))
                                                else -> onUpdate(rule.copy(matchType = chip.matchType, value = nextVals.joinToString(", "), values = nextVals))
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
            if (rule.matchType == MatchType.EMAIL_MIN_DIGITS || rule.matchType == MatchType.EMAIL_NOT_MIN_DIGITS) {
                TextField(
                    value = rule.value.ifBlank { "2" },
                    onValueChange = { onUpdate(rule.copy(value = it.filter(Char::isDigit).ifBlank { "2" }, values = emptyList())) },
                    label = { Text("Minimum digits in email local-part") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            } else if (rule.matchType == MatchType.EMAIL_CONSECUTIVE_LETTERS || rule.matchType == MatchType.EMAIL_NOT_CONSECUTIVE_LETTERS) {
                TextField(
                    value = rule.value.ifBlank { "3" },
                    onValueChange = { onUpdate(rule.copy(value = it.filter(Char::isDigit).ifBlank { "3" }, values = emptyList())) },
                    label = { Text("Minimum consecutive repeated letters") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            } else if (rule.matchType != MatchType.IS_EMPTY && rule.matchType != MatchType.IS_NOT_EMPTY && rule.matchType != MatchType.EMAIL_SUSPICIOUS_LOCAL) {
                TextField(
                    value = rule.value,
                    onValueChange = { onUpdate(rule.copy(value = it, values = emptyList())) },
                    label = { Text("Filter value") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            TextField(
                value = rule.tagReplacement,
                onValueChange = { onUpdate(rule.copy(tagReplacement = it)) },
                label = { Text("Rewrite {${rule.header}} tag as:") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
