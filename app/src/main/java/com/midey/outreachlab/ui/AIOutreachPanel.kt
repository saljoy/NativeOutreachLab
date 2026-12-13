package com.midey.outreachlab.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.midey.outreachlab.data.ProviderId
import com.midey.outreachlab.data.RowState
import com.midey.outreachlab.ui.components.ActionButton
import com.midey.outreachlab.ui.components.CollapsibleSubSection
import com.midey.outreachlab.ui.components.CompactOutlinedButton
import com.midey.outreachlab.ui.components.FilterPillButton
import com.midey.outreachlab.ui.components.GlowCard
import com.midey.outreachlab.ui.components.GlowProgressBar
import com.midey.outreachlab.ui.components.GlowSkeletonBox
import com.midey.outreachlab.ui.components.MonoBadge
import com.midey.outreachlab.ui.theme.LocalGlowPalette
import com.midey.outreachlab.utils.AiClients
import com.midey.outreachlab.utils.EmailIntentHelper
import com.midey.outreachlab.utils.TemplateEngine

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AIOutreachPanel(
    vm: OutreachViewModel,
    state: WorkspaceUiState
) {
    val p = LocalGlowPalette.current
    val context = LocalContext.current
    val camp = state.activeCampaign

    var applyFiltersHere by remember { mutableStateOf(true) }
    var searchQuery by remember { mutableStateOf("") }
    var leadsExpanded by remember { mutableStateOf(true) }
    var promptExpanded by remember { mutableStateOf(true) }
    var selectedRowIndex by remember(camp.selectedDomainIdx, state.allRows) {
        mutableStateOf(camp.selectedDomainIdx ?: state.activeQueueIndices.firstOrNull() ?: state.allRows.firstOrNull()?.rowIndex)
    }

    val displayRows = remember(state.allRows, state.activeQueueIndices, applyFiltersHere, searchQuery) {
        val base = if (applyFiltersHere) {
            val idxSet = state.activeQueueIndices.toHashSet()
            state.allRows.filter { it.rowIndex in idxSet }
        } else state.allRows
        val q = searchQuery.trim()
        val filtered = if (q.isEmpty()) base else base.filter { r ->
            "#${r.rowIndex}".contains(q, true) || r.data.values.any { it.contains(q, true) }
        }
        filtered.take(200)
    }

    val selectedRow = remember(selectedRowIndex, state.allRows) {
        state.allRows.firstOrNull { it.rowIndex == selectedRowIndex }
    }

    GlowCard(glowColor = p.sky.copy(alpha = 0.5f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("AI Outreach Research & Draft", style = MaterialTheme.typography.titleSmall, color = p.sky, fontWeight = FontWeight.Bold)
                Text("Provider: ${state.activeProvider.label} · Double-tap Send console to exit", fontSize = 11.sp, color = p.textMuted)
            }
            TextButton(onClick = { vm.toggleAiOutreachPanel() }) {
                Text("Close", color = p.textMuted)
            }
        }

        Spacer(Modifier.height(10.dp))

        CollapsibleSubSection(
            title = "Leads (${displayRows.size})",
            expanded = leadsExpanded,
            onToggle = { leadsExpanded = !leadsExpanded },
            badge = selectedRowIndex?.let { "Row #$it" }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Search leads / domains") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = applyFiltersHere, onCheckedChange = { applyFiltersHere = it })
                        Text("Apply queue filters here", fontSize = 11.sp, color = p.textMuted)
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        MonoBadge("sent", p.success)
                        MonoBadge("skip", p.amber)
                        MonoBadge("todo", p.textMuted)
                    }
                }
                Surface(
                    color = p.surface2,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, p.borderSubtle),
                    modifier = Modifier.fillMaxWidth().height(170.dp)
                ) {
                    LazyColumn(contentPadding = PaddingValues(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        items(displayRows, key = { it.rowIndex }) { row ->
                            val isSel = row.rowIndex == selectedRowIndex
                            val domVal = (row.data[camp.domainHeader] ?: "").ifBlank {
                                row.data[camp.targetEmailHeader] ?: row.data.values.firstOrNull().orEmpty()
                            }
                            val statusColor = when (row.state) {
                                RowState.PROCESSED -> p.success
                                RowState.SKIPPED -> p.amber
                                RowState.PENDING -> p.textMuted
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSel) p.sky.copy(alpha = 0.14f) else p.surface1)
                                    .border(1.dp, if (isSel) p.sky else p.borderSubtle, RoundedCornerShape(8.dp))
                                    .clickable {
                                        selectedRowIndex = row.rowIndex
                                        vm.updateActiveCampaign { it.copy(selectedDomainIdx = row.rowIndex) }
                                    }
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    RadioButton(selected = isSel, onClick = {
                                        selectedRowIndex = row.rowIndex
                                        vm.updateActiveCampaign { it.copy(selectedDomainIdx = row.rowIndex) }
                                    }, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("#${row.rowIndex} $domVal", fontSize = 12.sp, color = p.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    MonoBadge(
                                        text = when (row.state) {
                                            RowState.PROCESSED -> "sent"
                                            RowState.SKIPPED -> "skip"
                                            RowState.PENDING -> "todo"
                                        },
                                        color = statusColor
                                    )
                                    IconButton(
                                        onClick = { EmailIntentHelper.openGoogleSearch(context, domVal) },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(Icons.Default.Search, contentDescription = "Google Search", tint = p.sky, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        CollapsibleSubSection(
            title = "Prompt & Research",
            expanded = promptExpanded,
            onToggle = { promptExpanded = !promptExpanded },
            badge = state.activeProvider.label
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterPillButton(
                        label = "Web search (Gemini)",
                        selected = state.aiUseWebSearch && state.activeProvider == ProviderId.GEMINI,
                        onClick = {
                            if (state.activeProvider == ProviderId.GEMINI) vm.setAiResearchSource(true)
                            else vm.showToast("Live web search requires Gemini provider", isError = true)
                        }
                    )
                    FilterPillButton(
                        label = "CSV details",
                        selected = !state.aiUseWebSearch || state.activeProvider != ProviderId.GEMINI,
                        onClick = { vm.setAiResearchSource(false) }
                    )
                }

                OutlinedTextField(
                    value = state.outreachSenderName,
                    onValueChange = { vm.updateAiSenderName(it) },
                    label = { Text("Your Signature Name (auto-appended)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = state.aiPromptText,
                    onValueChange = { vm.updateAiPromptText(it) },
                    label = { Text("AI Outreach Prompt") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CompactOutlinedButton("Reset to default", onClick = { vm.resetAiPromptToDefault() })
                    ActionButton(
                        text = if (state.aiLoading) "Drafting…" else "Generate email",
                        enabled = !state.aiLoading && selectedRow != null,
                        color = p.sky,
                        onClick = { selectedRow?.let { vm.generateAiOutreachForRow(it) } }
                    )
                }
                if (state.aiLoading) {
                    Text(
                        text = "Researching & drafting with ${state.activeProvider.label}…",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        color = p.sky
                    )
                    GlowProgressBar(
                        color = p.sky,
                        trackColor = p.surface1
                    )
                    GlowSkeletonBox(height = 12.dp)
                    GlowSkeletonBox(height = 12.dp, modifier = Modifier.fillMaxWidth(0.85f))
                    GlowSkeletonBox(height = 12.dp, modifier = Modifier.fillMaxWidth(0.60f))
                }
            }
        }

        if (state.aiDraftOutput.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = state.aiDraftOutput,
                onValueChange = { vm.updateAiDraftOutput(it) },
                label = { Text("Editable AI Output (<subject> / <body>)") },
                minLines = 5,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            val parsed = AiClients.parseSubjectAndBody(state.aiDraftOutput)
            val sender = state.outreachSenderName.trim()
            val previewBody = if (sender.isNotEmpty()) "${parsed.body}\n\n$sender" else parsed.body
            val toAddr = selectedRow?.let { r ->
                TemplateEngine.cleanEmails(
                    r.data[camp.targetEmailHeader] ?: TemplateEngine.extractContactEmail(state.aiDraftOutput),
                    camp.restrictRecipientsToFilter,
                    camp.targetEmailHeader,
                    camp.filters
                )
            } ?: ""

            Surface(
                color = p.surface2,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, p.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("To: ${toAddr.ifBlank { "(none)" }}", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = p.textPrimary)
                    Text("Subject: ${parsed.subject}", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = p.amber)
                    Divider(color = p.borderSubtle)
                    Text(previewBody, fontSize = 12.sp, color = p.textPrimary)
                }
            }
            Spacer(Modifier.height(8.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CompactOutlinedButton("Skip", onClick = { selectedRow?.let { vm.skipLead(it.rowIndex) } })
                ActionButton(
                    text = "Send current",
                    icon = Icons.AutoMirrored.Filled.Send,
                    enabled = selectedRow != null,
                    onClick = { selectedRow?.let { vm.sendAiOutreachDraft(context, it) } }
                )
            }
        }
    }
}
