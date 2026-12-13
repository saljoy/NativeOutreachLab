package com.midey.outreachlab.ui

import android.annotation.SuppressLint
import android.webkit.WebView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.midey.outreachlab.data.LeadRowItem
import com.midey.outreachlab.data.RowState
import com.midey.outreachlab.ui.components.ActionButton
import com.midey.outreachlab.ui.components.CompactOutlinedButton
import com.midey.outreachlab.ui.components.GlowCard
import com.midey.outreachlab.ui.components.GlowProgressBar
import com.midey.outreachlab.ui.components.GlowSkeletonBox
import com.midey.outreachlab.ui.components.MonoBadge
import com.midey.outreachlab.ui.theme.LocalGlowPalette
import com.midey.outreachlab.ui.theme.parseHexColorOrNull
import com.midey.outreachlab.utils.EmailIntentHelper
import com.midey.outreachlab.utils.LeadDeduplicator
import com.midey.outreachlab.utils.TemplateEngine
import com.midey.outreachlab.utils.ValidityStatus
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun NextRowPreviewSection(
    vm: OutreachViewModel,
    state: WorkspaceUiState
) {
    val p = LocalGlowPalette.current
    val context = LocalContext.current
    val nextIdx = state.activeQueueIndices.firstOrNull()
    val nextRow = if (nextIdx != null) state.rowByIndex[nextIdx] else null

    if (nextRow == null) {
        GlowCard(glowColor = p.borderSubtle) {
            Text(
                text = if (state.allRows.isEmpty()) "No leads loaded yet. Open Menu → Lead List / CSV to import your list." else "Queue complete — no pending rows match your current filters.",
                color = p.textMuted,
                style = MaterialTheme.typography.bodySmall
            )
        }
        return
    }

    val camp = state.activeCampaign
    val emailH = camp.targetEmailHeader
    val toAddr = TemplateEngine.cleanEmails(
        nextRow.data[emailH] ?: "",
        camp.restrictRecipientsToFilter,
        emailH,
        camp.filters
    )

    val dedupeLabel = vm.contactedDaysAgoLabel(nextRow)
    val validity = ValidityStatus.fromDb(nextRow.validityStatus)
    val limitBlocked = state.sendLimit.enabled && state.sendLimit.stopAtLimit && state.sendLimit.sentInBatch >= state.sendLimit.limitCount

    val (_, bccAddrs) = remember(nextRow.rowIndex, state.autoBcc, state.activeQueueIndices) {
        if (state.autoBcc.isVisible && state.autoBcc.queueEnabled) {
            vm.pickBccLeads(nextRow.rowIndex, LeadDeduplicator.splitAddresses(toAddr))
        } else emptyList<Int>() to emptyList()
    }

    var previewExpanded by remember { mutableStateOf(true) }
    var previewZoom by remember { mutableIntStateOf(100) }
    var previewRenderKey by remember { mutableIntStateOf(0) }
    var bccExpanded by remember { mutableStateOf(true) }
    var upNextExpanded by remember { mutableStateOf(false) }

    GlowCard(glowColor = p.sky.copy(alpha = 0.35f)) {
        // Collapsible Header row with dynamic wrapping badges
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { previewExpanded = !previewExpanded },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            FlowRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = if (nextRow.state == RowState.PROCESSED) "Resend · row #${nextRow.rowIndex}" else "Next up · row #${nextRow.rowIndex}",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = p.textPrimary
                )
                if (nextRow.state == RowState.PROCESSED) {
                    MonoBadge("processed", p.sky)
                }
                if (dedupeLabel != null) {
                    MonoBadge(dedupeLabel, p.amber)
                }
                if (state.validityEnabled && validity != ValidityStatus.UNCHECKED) {
                    val vCol = when (validity) {
                        ValidityStatus.VALID -> p.success
                        ValidityStatus.NO_MAIL_SERVER -> p.amber
                        else -> p.error
                    }
                    MonoBadge(validity.label, vCol)
                }
            }
            Icon(
                imageVector = if (previewExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                contentDescription = if (previewExpanded) "Collapse preview" else "Expand preview",
                tint = p.textMuted
            )
        }

        if (previewExpanded) {
            // Auto-BCC Panel (if unlocked)
            if (state.autoBcc.isVisible) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    color = p.surface2,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, p.sky.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { bccExpanded = !bccExpanded },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Auto-BCC${if (state.autoBcc.queueEnabled) " · ${state.autoBcc.count} leads" else ""}",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = p.sky,
                                modifier = Modifier.weight(1f)
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = { vm.hideBccControls() }, contentPadding = PaddingValues(horizontal = 6.dp)) {
                                    Text("Hide", fontSize = 11.sp, color = p.textMuted)
                                }
                                Icon(
                                    imageVector = if (bccExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = p.textMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        if (bccExpanded) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                Checkbox(
                                    checked = state.autoBcc.queueEnabled,
                                    onCheckedChange = { vm.updateAutoBcc(state.autoBcc.copy(queueEnabled = it)) }
                                )
                                Text("BCC next leads from list", fontSize = 12.sp, color = p.textPrimary)
                            }
                            if (state.autoBcc.queueEnabled) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Count:", fontSize = 11.sp, color = p.textMuted)
                                    var bccStr by remember(state.autoBcc.count) { mutableStateOf(state.autoBcc.count.toString()) }
                                    OutlinedTextField(
                                        value = bccStr,
                                        onValueChange = {
                                            bccStr = it.filter { c -> c.isDigit() }
                                            val n = bccStr.toIntOrNull()?.coerceIn(1, 200)
                                            if (n != null) vm.updateAutoBcc(state.autoBcc.copy(count = n))
                                        },
                                        singleLine = true,
                                        modifier = Modifier.width(80.dp)
                                    )
                                    Text(
                                        text = if (bccAddrs.isEmpty()) "No pending BCC" else "BCC (${bccAddrs.size}): ${bccAddrs.take(2).joinToString(", ")}",
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp,
                                        color = p.textMuted,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

        Spacer(Modifier.height(10.dp))

        // Preview Box (scoped & debounced on composer keystrokes)
        NextRowPreviewBox(
            vm = vm,
            state = state,
            nextRow = nextRow,
            toAddr = toAddr,
            previewZoom = previewZoom,
            onZoomChange = { previewZoom = it },
            previewRenderKey = previewRenderKey,
            onIncrementRenderKey = { previewRenderKey++ }
        )

        Spacer(Modifier.height(10.dp))

        if (limitBlocked) {
            Surface(
                color = p.error.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, p.error),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
            ) {
                Text(
                    text = "Batch limit reached (${state.sendLimit.sentInBatch} / ${state.sendLimit.limitCount}). Tap 'New batch' to resume sending.",
                    color = p.error,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.padding(8.dp)
                )
            }
        }

        // Responsive wrapping Copy + Skip + Send buttons (zero cropping!)
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CompactOutlinedButton(
                text = "Copy subject & body",
                onClick = {
                    val (subj, body) = vm.resolveNextSubjectAndBodyForRow(nextRow, toAddr)
                    val plain = if (state.htmlMode) TemplateEngine.htmlToPlainText(body) else body
                    EmailIntentHelper.copyPlainText(context, "Email Draft", "Subject: $subj\n\n$plain")
                    vm.showToast("Subject & body copied")
                }
            )

            if (!state.dragSendUnlocked && !state.hasCustomDragPos) {
                CompactOutlinedButton(
                    text = "Skip",
                    enabled = !state.isPreparingSend,
                    onClick = { vm.skipLead(nextRow.rowIndex) }
                )
                ActionButton(
                    text = if (state.isPreparingSend) "Preparing…" else "Send current",
                    icon = Icons.AutoMirrored.Filled.Send,
                    enabled = !limitBlocked && !state.isPreparingSend,
                    color = if (state.ownerConfig.keepSendColorInNormalMode) {
                        parseHexColorOrNull(state.ownerConfig.sendColorHex) ?: p.amber
                    } else p.amber,
                    onClick = { vm.sendCurrentLead(context, nextRow.rowIndex) }
                )
            }
        }
        if (state.isPreparingSend && !state.dragSendUnlocked && !state.hasCustomDragPos) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (state.htmlMode) "Flattening HTML & preparing email…" else "Preparing email…",
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                color = p.sky
            )
            Spacer(Modifier.height(4.dp))
            GlowProgressBar(color = p.sky, trackColor = p.surface1)
        }

        // Upcoming Leads Preview ("Up next (N)")
        if (state.layout.showUpcomingPreview && state.upcomingConfig.enabled) {
            val upcomingIndices = state.activeQueueIndices.drop(1).take(state.upcomingConfig.count)
            if (upcomingIndices.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Divider(color = p.borderSubtle)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { upNextExpanded = !upNextExpanded }
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Up next (${upcomingIndices.size})",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = p.sky
                    )
                    Icon(
                        imageVector = if (upNextExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = null,
                        tint = p.textMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
                if (upNextExpanded) {
                    Spacer(Modifier.height(4.dp))
                    val cols = state.upcomingConfig.columns.ifEmpty { listOfNotNull(emailH.takeIf { it.isNotBlank() }, camp.domainHeader.takeIf { it.isNotBlank() }) }
                    upcomingIndices.forEach { idx ->
                        val r = state.rowByIndex[idx] ?: return@forEach
                        val summary = cols.mapNotNull { c -> r.data[c]?.takeIf { it.isNotBlank() } }.joinToString(" · ")
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(p.surface2)
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("#${r.rowIndex}", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = p.sky)
                            Text(summary.ifBlank { r.data.values.firstOrNull().orEmpty() }, fontSize = 11.sp, color = p.textPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
fun DraggableFloatingSendOverlay(
    visible: Boolean,
    isDragUnlocked: Boolean,
    savedOffsetX: Float,
    savedOffsetY: Float,
    resetSignal: Int,
    sendEnabled: Boolean,
    isSending: Boolean = false,
    sendColor: Color,
    onPositionChange: (Float, Float) -> Unit,
    onSkip: () -> Unit,
    onSend: () -> Unit,
    onReset: () -> Unit
) {
    if (!visible) return
    val p = LocalGlowPalette.current
    val density = LocalDensity.current
    var offsetX by remember(resetSignal) { mutableFloatStateOf(savedOffsetX) }
    var offsetY by remember(resetSignal) { mutableFloatStateOf(savedOffsetY) }
    var barWidthPx by remember { mutableIntStateOf(0) }
    var barHeightPx by remember { mutableIntStateOf(0) }

    LaunchedEffect(savedOffsetX, savedOffsetY, resetSignal) {
        if (!isDragUnlocked) {
            offsetX = savedOffsetX
            offsetY = savedOffsetY
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(16.dp),
        contentAlignment = Alignment.BottomEnd
    ) {
        val maxW = with(density) { maxWidth.toPx() }
        val maxH = with(density) { maxHeight.toPx() }
        val minX = -(maxW - barWidthPx).coerceAtLeast(0f)
        val minY = -(maxH - barHeightPx).coerceAtLeast(0f)

        val clampedX = if (barWidthPx > 0) offsetX.coerceIn(minX, 0f) else offsetX
        val clampedY = if (barHeightPx > 0) offsetY.coerceIn(minY, 0f) else offsetY

        val dragMod = if (isDragUnlocked) {
            Modifier.pointerInput(minX, minY, resetSignal) {
                detectDragGestures(
                    onDragEnd = { onPositionChange(offsetX, offsetY) },
                    onDragCancel = { onPositionChange(offsetX, offsetY) }
                ) { change, dragAmount ->
                    change.consume()
                    offsetX = (offsetX + dragAmount.x).coerceIn(minX, 0f)
                    offsetY = (offsetY + dragAmount.y).coerceIn(minY, 0f)
                    onPositionChange(offsetX, offsetY)
                }
            }
        } else {
            Modifier
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = p.surface1,
            border = BorderStroke(1.dp, if (isDragUnlocked) p.amber else p.borderStrong),
            shadowElevation = if (isDragUnlocked) 12.dp else 8.dp,
            modifier = Modifier
                .onSizeChanged {
                    barWidthPx = it.width
                    barHeightPx = it.height
                }
                .offset { IntOffset(clampedX.roundToInt(), clampedY.roundToInt()) }
                .then(dragMod)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (isDragUnlocked) {
                    Text(
                        text = "⋮⋮",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = p.amber
                    )
                    TextButton(onClick = onReset, contentPadding = PaddingValues(horizontal = 6.dp)) {
                        Text("Reset", fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = p.textMuted)
                    }
                }
                CompactOutlinedButton("Skip", enabled = !isSending, onClick = onSkip)
                ActionButton(
                    text = if (isSending) "Sending…" else "Send",
                    icon = Icons.AutoMirrored.Filled.Send,
                    enabled = sendEnabled && !isSending,
                    color = sendColor,
                    onClick = onSend
                )
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun NextRowPreviewBox(
    vm: OutreachViewModel,
    state: WorkspaceUiState,
    nextRow: LeadRowItem,
    toAddr: String,
    previewZoom: Int,
    onZoomChange: (Int) -> Unit,
    previewRenderKey: Int,
    onIncrementRenderKey: () -> Unit
) {
    val p = LocalGlowPalette.current
    val subjectTfv by vm.subjectField.collectAsState()
    val bodyTfv by (if (state.htmlMode) vm.htmlCodeField else vm.plainBodyField).collectAsState()
    var debouncedSubject by remember { mutableStateOf(subjectTfv.text) }
    var debouncedBody by remember { mutableStateOf(bodyTfv.text) }
    LaunchedEffect(state.htmlMode) {
        debouncedBody = bodyTfv.text
    }
    LaunchedEffect(subjectTfv.text, bodyTfv.text) {
        if (debouncedSubject != subjectTfv.text || debouncedBody != bodyTfv.text) {
            delay(180)
            debouncedSubject = subjectTfv.text
            debouncedBody = bodyTfv.text
        }
    }

    val camp = state.activeCampaign
    val (renderedSubject, renderedBody) = remember(
        nextRow.rowIndex,
        state.sendCounter,
        state.htmlMode,
        debouncedSubject,
        debouncedBody,
        state.templates,
        state.rotateSubjects,
        state.rotateBodies,
        state.normalSignatures,
        state.dropTwoLetterParts,
        camp.filters
    ) {
        vm.resolveNextSubjectAndBodyForRow(nextRow, toAddr)
    }

    Surface(
        color = p.surface2,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, p.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "To: ${toAddr.ifBlank { "(missing)" }}",
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                color = p.textPrimary
            )
            Text(
                text = "Subject: $renderedSubject",
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                color = p.amber,
                fontWeight = FontWeight.SemiBold
            )
            Divider(color = p.borderSubtle)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Preview (${previewZoom}%)",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    color = p.textMuted
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    CompactOutlinedButton("-", onClick = { onZoomChange((previewZoom - 10).coerceAtLeast(60)) })
                    CompactOutlinedButton("${previewZoom}%", textColor = if (previewZoom != 100) p.sky else p.textMuted, onClick = { onZoomChange(100) })
                    CompactOutlinedButton("+", onClick = { onZoomChange((previewZoom + 10).coerceAtMost(200)) })
                }
            }
            if (state.htmlMode) {
                val docHtml = remember(renderedBody, previewZoom) {
                    "<!doctype html><html><head><meta charset=\"utf-8\"><style>body{margin:0;padding:10px;background:#fff;color:#111827;font-family:-apple-system,sans-serif;zoom:${previewZoom}%;}</style></head><body>$renderedBody</body></html>"
                }
                var isPreviewWebLoading by remember(previewRenderKey) { mutableStateOf(true) }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White)
                ) {
                    key(previewRenderKey) {
                        AndroidView(
                            factory = { ctx ->
                                WebView(ctx).apply {
                                    settings.javaScriptEnabled = false
                                    installSafeWebViewClient(
                                        this,
                                        onPageLoading = { l -> post { isPreviewWebLoading = l } }
                                    ) {
                                        post { onIncrementRenderKey() }
                                    }
                                }
                            },
                            update = { wv ->
                                if (wv.tag != docHtml) {
                                    wv.tag = docHtml
                                    isPreviewWebLoading = true
                                    wv.loadDataWithBaseURL(null, docHtml, "text/html", "UTF-8", null)
                                }
                            },
                            onRelease = { safelyDestroyWebView(it) },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    if (isPreviewWebLoading) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(p.surface2.copy(alpha = 0.9f))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GlowSkeletonBox(height = 12.dp, modifier = Modifier.fillMaxWidth(0.55f))
                            GlowSkeletonBox(height = 12.dp)
                            GlowSkeletonBox(height = 12.dp, modifier = Modifier.fillMaxWidth(0.85f))
                        }
                        GlowProgressBar(
                            height = 2.5.dp,
                            color = p.sky,
                            trackColor = Color.Transparent,
                            modifier = Modifier.align(Alignment.TopCenter)
                        )
                    }
                }
            } else {
                val scale = previewZoom / 100f
                Text(
                    text = renderedBody,
                    fontFamily = FontFamily.Monospace,
                    fontSize = (12f * scale).sp,
                    color = p.textPrimary,
                    lineHeight = (17f * scale).sp
                )
            }
        }
    }
}
