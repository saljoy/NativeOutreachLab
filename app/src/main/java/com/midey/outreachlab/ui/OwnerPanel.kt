package com.midey.outreachlab.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.midey.outreachlab.data.RowState
import com.midey.outreachlab.ui.components.ActionButton
import com.midey.outreachlab.ui.components.CompactButton
import com.midey.outreachlab.ui.components.CompactOutlinedButton
import com.midey.outreachlab.ui.components.FilterPillButton
import com.midey.outreachlab.ui.components.GlowCard
import com.midey.outreachlab.ui.components.GlowProgressBar
import com.midey.outreachlab.ui.components.MonoBadge
import com.midey.outreachlab.ui.theme.LocalGlowPalette
import com.midey.outreachlab.ui.theme.parseHexColorOrNull
import com.midey.outreachlab.utils.EmailIntentHelper
import com.midey.outreachlab.utils.TemplateEngine

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OwnerModeModal(
    vm: OutreachViewModel,
    state: WorkspaceUiState,
    onDismiss: () -> Unit
) {
    val p = LocalGlowPalette.current
    val context = LocalContext.current
    var pasteInput by remember { mutableStateOf("") }
    var importReport by remember { mutableStateOf<String?>(null) }
    var showUnmatched by remember { mutableStateOf(false) }
    var lookupQuery by remember { mutableStateOf("") }
    var confirmClear by remember { mutableStateOf(false) }
    var isImportingOwner by remember { mutableStateOf(false) }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let {
            val txt = runCatching {
                context.contentResolver.openInputStream(it)?.bufferedReader()?.use { r -> r.readText() }
            }.getOrNull()
            if (txt != null) pasteInput = txt
        }
    }

    val entriesList = state.ownerEmails.values.toList()
    val emailH = state.activeCampaign.targetEmailHeader
    val csvEmails = remember(state.allRows, emailH) {
        state.allRows.mapNotNull { it.data[emailH]?.trim()?.lowercase() }.toHashSet()
    }
    val matchedCount = entriesList.count { it.email in csvEmails }
    val unmatchedEntries = entriesList.filter { it.email !in csvEmails }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = p.surface1,
            border = BorderStroke(1.dp, p.borderStrong),
            modifier = Modifier.fillMaxWidth(0.94f).widthIn(max = 460.dp).heightIn(max = 620.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Owner Mode", style = MaterialTheme.typography.titleMedium, color = p.amber, fontWeight = FontWeight.Bold)
                    MonoBadge("${entriesList.size} imported", p.sky)
                }
                Spacer(Modifier.height(10.dp))

                Column(
                    modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Import custom emails (CSV, JSON, or LEAD / Email: / Subject: / Body: / PARAGRAPH):", fontSize = 11.sp, color = p.textMuted)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        CompactOutlinedButton("Upload .csv/.json/.txt", enabled = !isImportingOwner, onClick = { filePicker.launch("*/*") })
                        CompactButton(
                            text = if (isImportingOwner) "Importing…" else "Import",
                            enabled = !isImportingOwner,
                            containerColor = p.amber,
                            onClick = {
                                isImportingOwner = true
                                vm.importOwnerEmails(pasteInput) { stored, replaced, skipped, err ->
                                    isImportingOwner = false
                                    importReport = err ?: "Stored $stored, replaced $replaced, skipped ${skipped.size}${if (skipped.isNotEmpty()) " (${skipped.take(3).joinToString { "${it.email}: ${it.reason}" }})" else ""}"
                                }
                            }
                        )
                    }
                    if (isImportingOwner) {
                        Text("Parsing & saving owner emails…", fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = p.amber)
                        GlowProgressBar(color = p.amber, trackColor = p.surface2)
                    }
                    OutlinedTextField(
                        value = pasteInput,
                        onValueChange = { pasteInput = it },
                        label = { Text("Paste email batch here") },
                        minLines = 3,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth()
                    )
                    importReport?.let {
                        Text(it, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = p.sky)
                    }

                    Text("Matched to CSV leads: $matchedCount · Unmatched: ${unmatchedEntries.size}", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = p.textPrimary)
                    if (unmatchedEntries.isNotEmpty()) {
                        TextButton(onClick = { showUnmatched = !showUnmatched }) {
                            Text(if (showUnmatched) "Hide unmatched (${unmatchedEntries.size})" else "Show unmatched (${unmatchedEntries.size})", fontSize = 11.sp)
                        }
                        if (showUnmatched) {
                            unmatchedEntries.take(20).forEach { entry ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(entry.email, fontSize = 11.sp, color = p.textMuted, modifier = Modifier.weight(1f))
                                    CompactOutlinedButton("Open draft", textColor = p.sky, onClick = {
                                        EmailIntentHelper.launchMailto(context, entry.email, entry.subject, entry.body)
                                    })
                                }
                            }
                        }
                    }

                    Divider()
                    val oc = state.ownerConfig
                    OwnerToggleRow("Use imported emails for matching lead-list rows", oc.useImportedForMatchingRows) {
                        vm.updateOwnerConfig { c -> c.copy(useImportedForMatchingRows = it) }
                    }
                    OwnerToggleRow("Use movable Send/Skip for imported emails", oc.useMovableSendQueue) {
                        vm.updateOwnerConfig { c -> c.copy(useMovableSendQueue = it) }
                    }
                    OwnerToggleRow("Use owner-mode sending in normal mode", oc.useOwnerQueueInNormalMode) {
                        vm.updateOwnerConfig { c -> c.copy(useOwnerQueueInNormalMode = it) }
                    }
                    OwnerToggleRow("Quick Owner-Mode Access in Reset dialog", oc.ownerQuickAccess) {
                        vm.updateOwnerConfig { c -> c.copy(ownerQuickAccess = it) }
                    }
                    OwnerToggleRow("Keep custom send colour in normal mode", oc.keepSendColorInNormalMode) {
                        vm.updateOwnerConfig { c -> c.copy(keepSendColorInNormalMode = it) }
                    }

                    var colorInput by remember(oc.sendColorHex) { mutableStateOf(oc.sendColorHex) }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = colorInput,
                            onValueChange = {
                                colorInput = it
                                if (parseHexColorOrNull(it) != null) vm.updateOwnerConfig { c -> c.copy(sendColorHex = it) }
                            },
                            label = { Text("Send Colour Hex") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(parseHexColorOrNull(colorInput) ?: p.amber)
                                .border(1.dp, p.borderStrong, RoundedCornerShape(8.dp))
                        )
                    }

                    Text("Owner Email Signatures:", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = p.textPrimary)
                    oc.signatures.forEachIndexed { idx, sig ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(
                                value = sig,
                                onValueChange = { txt ->
                                    val list = oc.signatures.toMutableList()
                                    list[idx] = txt
                                    vm.updateOwnerConfig { c -> c.copy(signatures = list) }
                                },
                                label = { Text("Sig ${idx + 1}") },
                                modifier = Modifier.weight(1f)
                            )
                            CompactOutlinedButton("Del", textColor = p.error, onClick = {
                                vm.updateOwnerConfig { c -> c.copy(signatures = c.signatures.filterIndexed { i, _ -> i != idx }) }
                            })
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        CompactOutlinedButton("+ Add signature", onClick = {
                            vm.updateOwnerConfig { c -> c.copy(signatures = c.signatures + "") }
                        })
                        FilterPillButton(
                            label = if (oc.rotateSignatures) "Rotate: ${oc.signatureRotationMode}" else "Rotate off",
                            selected = oc.rotateSignatures,
                            onClick = { vm.updateOwnerConfig { c -> c.copy(rotateSignatures = !c.rotateSignatures) } }
                        )
                    }

                    OutlinedTextField(
                        value = lookupQuery,
                        onValueChange = { lookupQuery = it },
                        label = { Text("Check a Lead (email or #row)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (lookupQuery.isNotBlank()) {
                        val found = if (lookupQuery.startsWith("#")) {
                            val rowIdx = lookupQuery.removePrefix("#").toIntOrNull()
                            val rowEmail = rowIdx?.let { state.rowByIndex[it] }?.data?.get(emailH)?.lowercase()
                            rowEmail?.let { state.ownerEmails[it] }
                        } else {
                            state.ownerEmails[lookupQuery.trim().lowercase()]
                        }
                        if (found != null) {
                            val mailtoLen = TemplateEngine.buildMailto(found.email, found.subject, found.body).length
                            Text("Found: ${found.subject} (mailto: $mailtoLen chars${if (mailtoLen > 2000) " ⚠ >2000" else ""})", fontSize = 11.sp, color = p.sky, fontFamily = FontFamily.Monospace)
                        }
                    }

                    if (!confirmClear) {
                        CompactOutlinedButton("Clear imported emails", textColor = p.error, onClick = { confirmClear = true })
                    } else {
                        CompactButton("Confirm Clear All Imported Emails", containerColor = p.error, onClick = {
                            vm.clearOwnerEmails()
                            confirmClear = false
                        })
                    }
                }

                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    CompactButton("Done", onClick = onDismiss)
                }
            }
        }
    }
}

@Composable
private fun OwnerToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val p = LocalGlowPalette.current
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, fontSize = 12.sp, color = p.textPrimary, modifier = Modifier.weight(1f).padding(end = 8.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OwnerQueuePreviewSection(
    vm: OutreachViewModel,
    state: WorkspaceUiState
) {
    val p = LocalGlowPalette.current
    val context = LocalContext.current
    val pending = state.ownerEmails.values.filter { it.rowState == RowState.PENDING }
    val doneCount = state.ownerEmails.values.count { it.rowState == RowState.PROCESSED }
    val nextEntry = pending.firstOrNull()
    val sendColor = parseHexColorOrNull(state.ownerConfig.sendColorHex) ?: p.amber
    var expanded by remember { mutableStateOf(true) }

    GlowCard(glowColor = sendColor.copy(alpha = 0.45f)) {
        Row(
            modifier = Modifier.fillMaxWidth().clickable { expanded = !expanded },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Owner Queue Preview", fontWeight = FontWeight.Bold, color = p.textPrimary, fontSize = 14.sp)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MonoBadge("$doneCount / ${state.ownerEmails.size} sent", sendColor)
                Icon(
                    imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    tint = p.textMuted
                )
            }
        }
        if (expanded) {
            Spacer(Modifier.height(10.dp))
            if (nextEntry == null) {
                Text("All imported owner emails have been processed.", color = p.textMuted, fontSize = 12.sp)
            } else {
                Surface(
                    color = Color.White,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, p.borderStrong),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("To: ${nextEntry.email}", fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = Color(0xFF161E2E))
                        Text("Subject: ${nextEntry.subject}", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFFD97706))
                        Divider()
                        Text(nextEntry.body, fontSize = 12.sp, color = Color(0xFF161E2E))
                    }
                }
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CompactOutlinedButton("Skip", onClick = { vm.skipOwnerQueueEmail(nextEntry.email) })
                    ActionButton(
                        text = "Send current",
                        icon = Icons.AutoMirrored.Filled.Send,
                        color = sendColor,
                        onClick = { vm.sendOwnerQueueEmail(context, nextEntry) }
                    )
                }
            }
        }
    }
}
