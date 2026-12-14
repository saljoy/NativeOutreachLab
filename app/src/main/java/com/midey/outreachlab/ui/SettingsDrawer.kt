package com.midey.outreachlab.ui

import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.midey.outreachlab.data.*
import com.midey.outreachlab.ui.components.ActionButton
import com.midey.outreachlab.ui.components.CollapsibleSubSection
import com.midey.outreachlab.ui.components.CompactButton
import com.midey.outreachlab.ui.components.CompactOutlinedButton
import com.midey.outreachlab.ui.components.FilterPillButton
import com.midey.outreachlab.ui.components.GlowProgressBar
import com.midey.outreachlab.ui.components.MonoBadge
import com.midey.outreachlab.ui.theme.ACCENT_PRESETS
import com.midey.outreachlab.ui.theme.LocalGlowPalette
import com.midey.outreachlab.utils.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SettingsDrawerSheet(
    vm: OutreachViewModel,
    state: WorkspaceUiState,
    initialExpandedSection: Int? = null,
    embedded: Boolean = false,
    modifier: Modifier = Modifier,
    onCloseDrawer: () -> Unit,
    onOpenVictoryCard: () -> Unit,
    onOpenDisclaimer: () -> Unit = {},
    onPickLeadFile: () -> Unit,
    onBackupExport: () -> Unit,
    onBackupRestore: () -> Unit,
    onDetailStateChanged: (Boolean) -> Unit = {}
) {
    val p = LocalGlowPalette.current
    var expandedIdx by remember(initialExpandedSection) { mutableStateOf(initialExpandedSection) }
    var workspaceGroupExpanded by remember(initialExpandedSection) {
        mutableStateOf(initialExpandedSection == null || initialExpandedSection in 1..6)
    }
    var appSettingsGroupExpanded by remember(initialExpandedSection) {
        mutableStateOf(initialExpandedSection == null || initialExpandedSection >= 7)
    }
    fun toggle(i: Int) { expandedIdx = if (expandedIdx == i) null else i }
    fun selectSettingsItem(i: Int) {
        expandedIdx = i
        workspaceGroupExpanded = i in 1..6
        appSettingsGroupExpanded = i >= 7
    }

    LaunchedEffect(expandedIdx) {
        onDetailStateChanged(expandedIdx != null)
    }

    BackHandler(enabled = embedded && expandedIdx != null) {
        expandedIdx = null
    }

    val drawerContent: @Composable () -> Unit = {
        if (embedded && expandedIdx == null) {
            SettingsMenuPage(
                vm = vm,
                state = state,
                onSelect = ::selectSettingsItem
            )
        } else {
            Column(
            modifier = if (embedded) {
                modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 10.dp)
            } else {
                modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            }
        ) {
            if (embedded && expandedIdx != null) {
                TopAppBar(
                    title = {
                        Text(
                            text = settingsDetailTitle(expandedIdx ?: 0),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = { expandedIdx = null }) {
                            Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = p.surface1)
                )
            } else if (!embedded) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onCloseDrawer, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close drawer", tint = p.textMuted)
                    }
                }
            }
            Divider(color = p.borderSubtle, modifier = Modifier.padding(vertical = 8.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DrawerMajorGroupHeader(
                    title = "OUTREACH WORKSPACE",
                    badge = "6 tools",
                    expanded = workspaceGroupExpanded,
                    onToggle = { workspaceGroupExpanded = !workspaceGroupExpanded }
                )

                AnimatedVisibility(visible = workspaceGroupExpanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        // 1. Campaign, Send Mode & Batch Limit
                        if (!embedded || expandedIdx == 1) SettingsDetailSection(
                            title = "1. Campaign & Send Mode",
                            expanded = expandedIdx == 1,
                            onToggle = { toggle(1) },
                            badge = state.activeCampaign.name
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (state.isBusyOperation) {
                                    Text(
                                        text = state.busyOperationLabel.ifBlank { "Working…" },
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        color = p.sky
                                    )
                                    GlowProgressBar(progress = state.busyOperationFraction)
                                }
                                CampaignSwitcherBar(vm = vm, state = state)
                                UseHtmlTemplateToggle(htmlMode = state.htmlMode, onToggle = { vm.setHtmlMode(it) })
                                Divider(color = p.borderSubtle)
                                Text(
                                    text = "Send Limit (${state.sendLimit.sentInBatch} / ${state.sendLimit.limitCount})",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = p.amber
                                )
                                SendLimitContent(vm = vm, state = state)
                            }
                        }

                        // 2. Queue & Filters
                        if (!embedded || expandedIdx == 2) SettingsDetailSection(
                            title = "2. Queue & Filters",
                            expanded = expandedIdx == 2,
                            onToggle = { toggle(2) },
                            badge = "${state.totalPendingCount} pending · ${state.totalProcessedCount} done"
                        ) {
                            QueueAndFiltersContent(vm = vm, state = state)
                        }

                        // 3. Test Sandbox
                        if (!embedded || expandedIdx == 3) SettingsDetailSection(
                            title = "3. Test Sandbox",
                            expanded = expandedIdx == 3,
                            onToggle = { toggle(3) },
                            badge = "Does not advance queue"
                        ) {
                            TestSandboxContent(vm = vm, state = state)
                        }

                        // 4. Active Template & Rotation
                        val activeTplName = state.templates.firstOrNull { it.id == state.activeTemplateId }?.name
                        if (!embedded || expandedIdx == 4) SettingsDetailSection(
                            title = "4. Active Template & Rotation",
                            expanded = expandedIdx == 4,
                            onToggle = { toggle(4) },
                            badge = activeTplName
                        ) {
                            ActiveTemplateRotationBlock(vm = vm, state = state)
                        }
                        if (embedded && expandedIdx == 4) {
                            SettingsDetailSection(
                                title = "Templates library",
                                expanded = true,
                                onToggle = {},
                                badge = "${state.templates.size} saved"
                            ) {
                                DrawerTemplatesSection(vm, state)
                            }
                        }

                        // 5. Look up by email
                        if (!embedded || expandedIdx == 5) SettingsDetailSection("5. Look up by email", expandedIdx == 5, { toggle(5) }) {
                            LeadLookupContent(state = state, onToast = { vm.showToast(it) })
                        }

                        // 6. Spam & Link Health
                        if (!embedded || expandedIdx == 6) SettingsDetailSection("6. Spam & Link Health", expandedIdx == 6, { toggle(6) }) {
                            val subTxt = vm.subjectField.collectAsState().value.text
                            val bodyTxt = if (state.htmlMode) {
                                vm.htmlCodeField.collectAsState().value.text
                            } else {
                                vm.plainBodyField.collectAsState().value.text
                            }
                            SpamLinkHealthContent(vm = vm, state = state, subject = subTxt, body = bodyTxt)
                        }
                    }

                }

                Divider(color = p.borderSubtle, modifier = Modifier.padding(vertical = 4.dp))
                DrawerMajorGroupHeader(
                    title = "APP & SETTINGS",
                    badge = "15 modules",
                    expanded = appSettingsGroupExpanded,
                    onToggle = { appSettingsGroupExpanded = !appSettingsGroupExpanded }
                )

                AnimatedVisibility(visible = appSettingsGroupExpanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        // 7. Notifications
                        if (!embedded || expandedIdx == 7) SettingsDetailSection("7. Notifications", expandedIdx == 7, { toggle(7) }) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Show or mute all success, error & info popups",
                                    fontSize = 12.sp,
                                    color = p.textPrimary,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                )
                                Switch(checked = state.notificationsEnabled, onCheckedChange = { vm.setNotificationsEnabled(it) })
                            }
                        }

                        // 8. Your Profile & Lock
                        if (!embedded || expandedIdx == 8) SettingsDetailSection("8. Your Profile & Lock", expandedIdx == 8, { toggle(8) }) {
                            DrawerProfileSection(vm, state, onOpenVictoryCard, onOpenDisclaimer, onCloseDrawer)
                        }

                        // 9. Templates
                        if (!embedded || expandedIdx == 9) SettingsDetailSection("9. Templates (${state.templates.size})", expandedIdx == 9, { toggle(9) }) {
                            DrawerTemplatesSection(vm, state)
                        }

                        // 10. Lead List / CSV
                        if (!embedded || expandedIdx == 10) SettingsDetailSection("10. Lead List / CSV", expandedIdx == 10, { toggle(10) }) {
                            DrawerLeadIngestSection(vm, state, onPickLeadFile)
                        }

                        // 11. AI Provider & Keys
                        if (!embedded || expandedIdx == 11) SettingsDetailSection("11. AI Provider & Keys", expandedIdx == 11, { toggle(11) }, badge = state.activeProvider.label) {
                            DrawerAiProviderSection(vm, state)
                        }

                        // 12. Prompt Settings
                        if (!embedded || expandedIdx == 12) SettingsDetailSection("12. Prompt Settings", expandedIdx == 12, { toggle(12) }) {
                            DrawerPromptSettingsSection(vm, state)
                        }

                        // 13. Appearance
                        if (!embedded || expandedIdx == 13) SettingsDetailSection("13. Appearance", expandedIdx == 13, { toggle(13) }) {
                            DrawerAppearanceSection(vm, state)
                        }

                        // 14. Homepage Layout
                        if (!embedded || expandedIdx == 14) SettingsDetailSection("14. Homepage Layout", expandedIdx == 14, { toggle(14) }) {
                            DrawerLayoutSection(vm, state)
                        }

                        // 15. Backup & Migrate
                        if (!embedded || expandedIdx == 15) SettingsDetailSection("15. Backup & Migrate", expandedIdx == 15, { toggle(15) }) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (state.isBusyOperation) {
                                    Text(
                                        text = state.busyOperationLabel.ifBlank { "Processing backup…" },
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        color = p.sky
                                    )
                                    GlowProgressBar(progress = state.busyOperationFraction)
                                }
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CompactOutlinedButton("Export .json", enabled = !state.isBusyOperation, onClick = onBackupExport)
                                    CompactOutlinedButton("Restore .json", enabled = !state.isBusyOperation, onClick = onBackupRestore)
                                }
                            }
                        }

                        // 16. Merge CSV Files
                        if (!embedded || expandedIdx in 16..18) SettingsDetailSection("16. Merge CSV Files", expandedIdx == 16, { toggle(16) }) {
                            DrawerMergeCsvSection(vm)
                        }

                        // 17. Split CSV/Excel
                        if (!embedded || expandedIdx in 16..18) SettingsDetailSection("17. Split CSV / Excel", expandedIdx == 17, { toggle(17) }) {
                            DrawerSplitCsvSection(vm, state)
                        }

                        // 18. Dedupe & Validation
                        if (!embedded || expandedIdx in 16..18) SettingsDetailSection("18. Dedupe & Validation", expandedIdx == 18, { toggle(18) }) {
                            DrawerDedupeValidationSection(vm, state)
                        }

                        // 19. Upcoming Leads Preview
                        if (!embedded || expandedIdx == 19) SettingsDetailSection("19. Upcoming Leads Preview", expandedIdx == 19, { toggle(19) }) {
                            DrawerUpcomingSection(vm, state)
                        }

                        // 20. Request Feature / Report Bug
                        if (!embedded || expandedIdx == 20) SettingsDetailSection("20. Request Feature / Report Bug", expandedIdx == 20, { toggle(20) }) {
                            DrawerFeedbackSection(vm)
                        }

                        // 21. Floating Paste & Auto-Clicker
                        if (!embedded || expandedIdx == 21) SettingsDetailSection("21. Floating Paste & Auto-Clicker", expandedIdx == 21, { toggle(21) }) {
                            DrawerFloatingPasteSection(vm)
                        }
                    }
                    }
                }

                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (embedded) {
        drawerContent()
    } else {
        ModalDrawerSheet(
            drawerContainerColor = p.surface1,
            windowInsets = WindowInsets(0, 0, 0, 0),
            modifier = modifier.widthIn(min = 240.dp, max = 336.dp)
        ) {
            drawerContent()
        }
    }
}

@Composable
private fun SettingsMenuPage(
    vm: OutreachViewModel,
    state: WorkspaceUiState,
    onSelect: (Int) -> Unit
) {
    val p = LocalGlowPalette.current
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val outreachItems = listOf(
        SettingsMenuItem(1, "Campaign & send mode", state.activeCampaign.name, Icons.Default.MailOutline),
        SettingsMenuItem(2, "Queue & filters", "${state.totalPendingCount} pending · ${state.totalProcessedCount} done", Icons.Default.Search),
        SettingsMenuItem(
            index = 3,
            title = "Test sandbox",
            value = if (state.testAutoPaste) "On" else "Off",
            icon = Icons.Default.Info,
            toggleChecked = state.testAutoPaste,
            onToggle = { vm.setTestOptions(it, state.testRandomizePerSend) }
        ),
        SettingsMenuItem(4, "Templates & notation", "${state.templates.size} templates", Icons.Default.Info),
        SettingsMenuItem(5, "CSV lookup", "Search any CSV cell", Icons.Default.Search),
        SettingsMenuItem(6, "Spam & link health", "All checks", Icons.Default.Info)
    )
    val dataItems = listOf(
        SettingsMenuItem(10, "Lead list / CSV", "${state.allRows.size} leads", Icons.Default.MailOutline),
        SettingsMenuItem(16, "Merge, split & dedupe", "CSV and Excel tools", Icons.Default.Add),
        SettingsMenuItem(15, "Backup & migrate", "Export or restore", Icons.Default.Settings)
    )
    val appItems = listOf(
        SettingsMenuItem(
            index = 7,
            title = "Notifications",
            value = if (state.notificationsEnabled) "On" else "Off",
            icon = Icons.Default.Info,
            toggleChecked = state.notificationsEnabled,
            onToggle = vm::setNotificationsEnabled
        ),
        SettingsMenuItem(8, "Profile & lock", state.userName.ifBlank { "Set your name" }, Icons.Default.Person),
        SettingsMenuItem(11, "AI provider & keys", state.activeProvider.label, Icons.Default.Settings),
        SettingsMenuItem(12, "Prompt settings", "AI prompts", Icons.Default.Info),
        SettingsMenuItem(13, "Appearance", "Dark theme", Icons.Default.Settings),
        SettingsMenuItem(14, "Homepage layout", "Card visibility", Icons.Default.Settings),
        SettingsMenuItem(19, "Upcoming leads preview", "Next queue items", Icons.Default.Info),
        SettingsMenuItem(20, "Feedback", "Request or report", Icons.Default.Info),
        SettingsMenuItem(21, "Floating paste", "Auto-clicker", Icons.Default.Info)
    )
    val query = searchQuery.trim()
    fun filter(items: List<SettingsMenuItem>) = if (query.isEmpty()) items else items.filter {
        it.title.contains(query, ignoreCase = true) || it.value.contains(query, ignoreCase = true)
    }
    val filteredOutreach = filter(outreachItems)
    val filteredData = filter(dataItems)
    val filteredApp = filter(appItems)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = p.textPrimary
            )
            Text(
                text = "Choose a menu to customize your workspace",
                style = MaterialTheme.typography.bodySmall,
                color = p.textMuted
            )
        }

        TextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = p.textMuted) },
            placeholder = { Text("Search settings", color = p.textMuted) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = p.surface1,
                unfocusedContainerColor = p.surface1,
                focusedIndicatorColor = p.surface1,
                unfocusedIndicatorColor = p.surface1,
                cursorColor = p.sky,
                focusedTextColor = p.textPrimary,
                unfocusedTextColor = p.textPrimary
            ),
            modifier = Modifier.fillMaxWidth()
        )

        if (filteredOutreach.isNotEmpty()) {
            SettingsMenuGroup(title = "Outreach", items = filteredOutreach, onSelect = onSelect)
        }
        if (filteredData.isNotEmpty()) {
            SettingsMenuGroup(title = "Data tools", items = filteredData, onSelect = onSelect)
        }
        if (filteredApp.isNotEmpty()) {
            SettingsMenuGroup(title = "App", items = filteredApp, onSelect = onSelect)
        }
        if (filteredOutreach.isEmpty() && filteredData.isEmpty() && filteredApp.isEmpty()) {
            Text(
                text = "No settings match \"$searchQuery\"",
                style = MaterialTheme.typography.bodyMedium,
                color = p.textMuted,
                modifier = Modifier.padding(vertical = 24.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
    }
}

private fun settingsDetailTitle(index: Int): String = when (index) {
    1 -> "Campaign & send mode"
    2 -> "Queue & filters"
    3 -> "Test sandbox"
    4 -> "Templates & notation"
    5 -> "CSV lookup"
    6 -> "Spam & link health"
    7 -> "Notifications"
    8 -> "Profile & lock"
    9 -> "Templates"
    10 -> "Lead list / CSV"
    11 -> "AI provider & keys"
    12 -> "Prompt settings"
    13 -> "Appearance"
    14 -> "Homepage layout"
    15 -> "Backup & migrate"
    16, 17, 18 -> "Merge, split & dedupe"
    19 -> "Upcoming leads preview"
    20 -> "Feedback"
    21 -> "Floating paste"
    else -> "Settings"
}

@Composable
private fun SettingsDetailSection(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    badge: String? = null,
    accent: Color? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val p = LocalGlowPalette.current
    Surface(
        color = p.surface1,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = p.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                if (!badge.isNullOrBlank()) {
                    MonoBadge(text = badge, color = accent ?: p.sky)
                }
            }
            content()
        }
    }
}

private data class SettingsMenuItem(
    val index: Int,
    val title: String,
    val value: String,
    val icon: ImageVector,
    val toggleChecked: Boolean? = null,
    val onToggle: ((Boolean) -> Unit)? = null
)

@Composable
private fun SettingsMenuGroup(
    title: String,
    items: List<SettingsMenuItem>,
    onSelect: (Int) -> Unit
) {
    val p = LocalGlowPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = p.sky,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Surface(
            color = p.surface1,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                items.forEachIndexed { index, item ->
                    SettingsMenuRow(item = item, onClick = { onSelect(item.index) })
                    if (index < items.lastIndex) {
                        Divider(
                            color = p.borderSubtle,
                            modifier = Modifier.padding(horizontal = 14.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsMenuRow(
    item: SettingsMenuItem,
    onClick: () -> Unit
) {
    val p = LocalGlowPalette.current
    val hasToggle = item.toggleChecked != null && item.onToggle != null
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 72.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            color = p.surface2,
            shape = CircleShape,
            modifier = Modifier.size(40.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(item.icon, contentDescription = null, tint = p.sky, modifier = Modifier.size(20.dp))
            }
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = item.title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = p.textPrimary,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = item.value,
            style = MaterialTheme.typography.bodySmall,
            color = p.textMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 96.dp).padding(start = 8.dp)
        )
        if (hasToggle) {
            Switch(
                checked = item.toggleChecked ?: false,
                onCheckedChange = item.onToggle,
                modifier = Modifier.padding(start = 8.dp)
            )
        } else {
            Text(
                text = "›",
                fontSize = 22.sp,
                color = p.textMuted,
                modifier = Modifier.padding(start = 8.dp)
            )
        }
    }
}

@Composable
private fun DrawerMajorGroupHeader(
    title: String,
    badge: String,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    val p = LocalGlowPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(p.surface2)
            .border(1.dp, if (expanded) p.sky.copy(alpha = 0.45f) else p.borderSubtle, RoundedCornerShape(10.dp))
            .clickable(onClick = onToggle)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = title,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = p.sky
            )
            MonoBadge(badge, p.sky)
        }
        Icon(
            imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
            contentDescription = if (expanded) "Collapse $title" else "Expand $title",
            tint = p.sky,
            modifier = Modifier.size(18.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DrawerProfileSection(
    vm: OutreachViewModel,
    state: WorkspaceUiState,
    onOpenVictoryCard: () -> Unit,
    onOpenDisclaimer: () -> Unit,
    onCloseDrawer: () -> Unit
) {
    val p = LocalGlowPalette.current
    val context = LocalContext.current
    var nameInput by remember(state.userName) { mutableStateOf(state.userName) }
    var pinInput by remember { mutableStateOf("") }
    var pinEnabled by remember(state.pinGateEnabled) { mutableStateOf(state.pinGateEnabled) }
    var bioEnabled by remember(state.biometricEnabled) { mutableStateOf(state.biometricEnabled) }
    var crashReport by remember { mutableStateOf(CrashRecoveryManager.getLastCrashReport(context)) }
    val tier = LifetimeTier.calculateTier(state.lifetimeTierCount)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = nameInput,
                onValueChange = { nameInput = it },
                label = { Text("Name / Nickname") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            CompactButton("Save", onClick = { vm.saveUserName(nameInput); vm.showToast("Profile updated") })
        }
        Text("Rank Lvl ${tier.level} · ${tier.title} (${tier.currentSends} sends)", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = p.amber)
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CompactOutlinedButton(
                text = "Victory Card",
                textColor = p.sky,
                onClick = { onCloseDrawer(); onOpenVictoryCard() }
            )
            CompactOutlinedButton(
                text = "App Disclaimer",
                textColor = p.amber,
                onClick = { onCloseDrawer(); onOpenDisclaimer() }
            )
        }
        Divider()
        LayoutToggle("Require passcode on launch", pinEnabled) { pinEnabled = it; vm.updateSecurityPin(pinInput, it, bioEnabled) }
        LayoutToggle("Allow Biometric unlock", bioEnabled) { bioEnabled = it; vm.updateSecurityPin(pinInput, pinEnabled, it) }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = pinInput,
                onValueChange = { pinInput = it.filter { c -> c.isDigit() }.take(8) },
                label = { Text("New Passcode (4-8 digits)") },
                placeholder = { Text("Leave blank to keep current") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            CompactButton("Set PIN", onClick = {
                if (pinInput.length < 4) {
                    vm.showToast("Enter at least 4 digits", isError = true)
                } else {
                    vm.updateSecurityPin(pinInput, pinEnabled, bioEnabled)
                    pinInput = ""
                }
            })
        }
        Divider()
        Text("Crash Recovery & Diagnostics", fontFamily = FontFamily.Monospace, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = p.textPrimary)
        val rep = crashReport
        if (rep == null) {
            Text("No crashes recorded · Workspace healthy", fontSize = 11.sp, color = p.success)
        } else {
            Surface(
                color = p.surface2,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, p.error.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(CrashRecoveryManager.formatTimestamp(rep.timestamp), fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = p.error)
                    Text(rep.summary, fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = p.textPrimary, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        CompactOutlinedButton("Copy Log", onClick = {
                            EmailIntentHelper.copyPlainText(context, "Crash Log", "${rep.summary}\n\n${rep.stackTrace}")
                            vm.showToast("Crash log copied")
                        })
                        CompactOutlinedButton("Clear Log", textColor = p.error, onClick = {
                            CrashRecoveryManager.clearCrashLogs(context)
                            crashReport = null
                            vm.showToast("Crash log cleared")
                        })
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DrawerTemplatesSection(vm: OutreachViewModel, state: WorkspaceUiState) {
    val p = LocalGlowPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CompactButton(
            text = "+ Save Current Draft as New Template",
            onClick = { vm.createTemplateFromDraft("Template ${state.templates.size + 1}") },
            modifier = Modifier.fillMaxWidth()
        )
        state.templates.forEach { t ->
            var name by remember(t.id, t.name) { mutableStateOf(t.name) }
            var subj by remember(t.id, t.subject) { mutableStateOf(t.subject) }
            var body by remember(t.id, t.plainTextBody) { mutableStateOf(t.plainTextBody) }
            var html by remember(t.id, t.htmlBody) { mutableStateOf(t.htmlBody) }

            Surface(
                color = p.surface1,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, if (t.id == state.activeTemplateId) p.sky else p.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Template Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = subj, onValueChange = { subj = it }, label = { Text("Subject") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Plain Body") }, minLines = 2, maxLines = 4, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = html, onValueChange = { html = it }, label = { Text("HTML Body") }, minLines = 2, maxLines = 4, modifier = Modifier.fillMaxWidth())
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CompactOutlinedButton("Use", textColor = p.sky, onClick = { vm.selectTemplate(t.id) })
                        CompactButton("Sync", onClick = {
                            vm.updateTemplateInLibrary(t.copy(name = name, subject = subj, plainTextBody = body, htmlBody = html))
                            vm.showToast("Synced \"$name\"")
                        })
                        CompactOutlinedButton("Delete", textColor = p.error, onClick = { vm.deleteTemplate(t.id) })
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DrawerLeadIngestSection(
    vm: OutreachViewModel,
    state: WorkspaceUiState,
    onPickLeadFile: () -> Unit
) {
    val p = LocalGlowPalette.current
    var showPasteModal by remember { mutableStateOf(false) }
    var pasteText by remember { mutableStateOf("") }

    val camp = state.activeCampaign
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ActionButton(
                text = if (state.isParsingFile) "Importing…" else "Upload .csv / .xlsx",
                enabled = !state.isParsingFile,
                color = p.sky,
                onClick = onPickLeadFile
            )
            CompactOutlinedButton(
                text = "Paste emails",
                enabled = !state.isParsingFile,
                onClick = { showPasteModal = true }
            )
        }
        if (state.isParsingFile) {
            Text(state.parseProgressLabel, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = p.sky)
            GlowProgressBar(progress = state.parseProgressFraction)
        }
        if (camp.headers.isNotEmpty()) {
            var emailMenu by remember { mutableStateOf(false) }
            var domMenu by remember { mutableStateOf(false) }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    CompactOutlinedButton(
                        text = "Email column: ${camp.targetEmailHeader.ifBlank { "Pick" }}",
                        onClick = { emailMenu = true },
                        modifier = Modifier.fillMaxWidth()
                    )
                    DropdownMenu(expanded = emailMenu, onDismissRequest = { emailMenu = false }) {
                        camp.headers.forEach { h ->
                            DropdownMenuItem(text = { Text(h) }, onClick = {
                                vm.updateActiveCampaign { it.copy(targetEmailHeader = h) }
                                emailMenu = false
                            })
                        }
                    }
                }
                Box(modifier = Modifier.fillMaxWidth()) {
                    CompactOutlinedButton(
                        text = "Domain column: ${camp.domainHeader.ifBlank { "Pick" }}",
                        onClick = { domMenu = true },
                        modifier = Modifier.fillMaxWidth()
                    )
                    DropdownMenu(expanded = domMenu, onDismissRequest = { domMenu = false }) {
                        camp.headers.forEach { h ->
                            DropdownMenuItem(text = { Text(h) }, onClick = {
                                vm.updateActiveCampaign { it.copy(domainHeader = h) }
                                domMenu = false
                            })
                        }
                    }
                }
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                camp.headers.forEach { h -> MonoBadge("{$h}", p.sky) }
            }
        }
    }

    if (showPasteModal) {
        Dialog(onDismissRequest = { showPasteModal = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = p.surface1,
                border = BorderStroke(1.dp, p.borderStrong),
                modifier = Modifier.fillMaxWidth(0.92f).widthIn(max = 420.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Paste Emails", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = p.textPrimary)
                    OutlinedTextField(
                        value = pasteText,
                        onValueChange = { pasteText = it },
                        label = { Text("Paste email addresses or list") },
                        minLines = 5,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showPasteModal = false }) { Text("Cancel") }
                        Spacer(Modifier.width(8.dp))
                        CompactButton("Import", onClick = { vm.ingestPastedEmails(pasteText); showPasteModal = false; pasteText = "" })
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DrawerAiProviderSection(vm: OutreachViewModel, state: WorkspaceUiState) {
    val p = LocalGlowPalette.current
    val context = LocalContext.current
    val activeProv = state.activeProvider
    val cfg = state.providerConfigs[activeProv] ?: ProviderConfig(selectedModel = activeProv.defaultModel)
    var newKeyVal by remember { mutableStateOf("") }
    var newKeyLabel by remember { mutableStateOf("") }
    var importKeysDialog by remember { mutableStateOf(false) }
    var importTxt by remember { mutableStateOf("") }
    var modelMenuOpen by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ProviderId.entries.forEach { pid ->
                FilterPillButton(pid.label, activeProv == pid, { vm.setActiveProvider(pid) })
            }
        }
        Text(activeProv.freeNote, fontSize = 11.sp, color = p.textMuted)

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(modifier = Modifier.weight(1f)) {
                CompactOutlinedButton(
                    text = cfg.selectedModel.ifBlank { activeProv.defaultModel },
                    onClick = { modelMenuOpen = true },
                    modifier = Modifier.fillMaxWidth()
                )
                DropdownMenu(expanded = modelMenuOpen, onDismissRequest = { modelMenuOpen = false }) {
                    val models = cfg.cachedModels.ifEmpty {
                        if (activeProv == ProviderId.GEMINI) AiClients.FALLBACK_GEMINI_MODELS else listOf(ModelOption(activeProv.defaultModel, activeProv.defaultModel))
                    }
                    models.forEach { m ->
                        DropdownMenuItem(text = { Text(m.label, fontSize = 12.sp) }, onClick = {
                            vm.updateProviderConfig(activeProv) { it.copy(selectedModel = m.id) }
                            modelMenuOpen = false
                        })
                    }
                }
            }
            CompactOutlinedButton("Refresh", onClick = { vm.refreshProviderModels(activeProv) })
        }

        cfg.keys.forEach { k ->
            val masked = if (k.value.length > 10) "${k.value.take(6)}…${k.value.takeLast(4)}" else "••••"
            val stCol = when (k.status) {
                KeyStatus.ACTIVE -> p.success
                KeyStatus.QUOTA -> p.amber
                KeyStatus.INVALID -> p.error
                else -> p.textMuted
            }
            Column(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(p.surface1).padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Checkbox(checked = k.enabled, onCheckedChange = { en ->
                        vm.updateProviderConfig(activeProv) { c -> c.copy(keys = c.keys.map { if (it.id == k.id) it.copy(enabled = en) else it }) }
                    })
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${k.label.ifBlank { "Key" }} · $masked", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = p.textPrimary)
                        Text(k.status.label, fontSize = 10.sp, color = stCol)
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    CompactOutlinedButton("Test", onClick = { vm.testProviderKey(activeProv, k.id) })
                    CompactOutlinedButton("Delete", textColor = p.error, onClick = {
                        vm.updateProviderConfig(activeProv) { c -> c.copy(keys = c.keys.filterNot { it.id == k.id }) }
                    })
                }
            }
        }

        OutlinedTextField(value = newKeyVal, onValueChange = { newKeyVal = it }, label = { Text("Add API Key (${activeProv.keyHint})") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(value = newKeyLabel, onValueChange = { newKeyLabel = it }, label = { Text("Label") }, singleLine = true, modifier = Modifier.weight(1f))
            CompactButton("Add key", onClick = {
                if (newKeyVal.isNotBlank()) {
                    vm.updateProviderConfig(activeProv) { c ->
                        c.copy(keys = c.keys + ApiKeyEntry(label = newKeyLabel.trim(), value = newKeyVal.trim()))
                    }
                    newKeyVal = ""
                    newKeyLabel = ""
                }
            })
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CompactOutlinedButton("Test all keys", enabled = !state.isTestingAiKeys, onClick = { vm.testAllProviderKeys(activeProv) })
            CompactOutlinedButton("Export .txt", onClick = {
                EmailIntentHelper.copyPlainText(context, "Keys", AiClients.exportKeysText(cfg.keys))
                vm.showToast("Exported ${cfg.keys.size} keys to clipboard")
            })
            CompactOutlinedButton("Import .txt", onClick = { importKeysDialog = true })
        }
        if (state.isTestingAiKeys) {
            Text(
                text = state.aiKeyProgressLabel.ifBlank { "Working…" },
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                color = p.sky
            )
            GlowProgressBar(progress = state.aiKeyProgressFraction)
        }
    }

    if (importKeysDialog) {
        Dialog(onDismissRequest = { importKeysDialog = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = p.surface1,
                border = BorderStroke(1.dp, p.borderStrong),
                modifier = Modifier.fillMaxWidth(0.92f).widthIn(max = 420.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Import Keys (KEY (Label))", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = p.textPrimary)
                    OutlinedTextField(value = importTxt, onValueChange = { importTxt = it }, minLines = 4, modifier = Modifier.fillMaxWidth())
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { importKeysDialog = false }) { Text("Cancel") }
                        Spacer(Modifier.width(8.dp))
                        CompactButton("Import", onClick = {
                            val parsed = AiClients.importKeysText(importTxt)
                            vm.updateProviderConfig(activeProv) { c -> c.copy(keys = c.keys + parsed) }
                            importTxt = ""
                            importKeysDialog = false
                        })
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DrawerPromptSettingsSection(vm: OutreachViewModel, state: WorkspaceUiState) {
    var outreach by remember(state.prompts) { mutableStateOf(state.prompts.outreach) }
    var fallback by remember(state.prompts) { mutableStateOf(state.prompts.outreachFallback) }
    var spam by remember(state.prompts) { mutableStateOf(state.prompts.spamCheck) }
    var spintax by remember(state.prompts) { mutableStateOf(state.prompts.spintax) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(value = outreach, onValueChange = { outreach = it }, label = { Text("AI Outreach Prompt") }, minLines = 3, maxLines = 5, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = fallback, onValueChange = { fallback = it }, label = { Text("AI Outreach Fallback Prompt") }, minLines = 3, maxLines = 5, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = spam, onValueChange = { spam = it }, label = { Text("Spam/Deliverability Check Prompt") }, minLines = 3, maxLines = 5, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = spintax, onValueChange = { spintax = it }, label = { Text("Spintax Prompt") }, minLines = 3, maxLines = 5, modifier = Modifier.fillMaxWidth())
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CompactOutlinedButton("Reset all", onClick = {
                val def = DefaultPrompts.defaults()
                outreach = def.outreach; fallback = def.outreachFallback; spam = def.spamCheck; spintax = def.spintax
                vm.savePrompts(def)
            })
            CompactButton("Save prompts", onClick = { vm.savePrompts(PromptSettings(outreach, fallback, spam, spintax)) })
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DrawerAppearanceSection(vm: OutreachViewModel, state: WorkspaceUiState) {
    val p = LocalGlowPalette.current
    val ap = state.appearance
    var customPri by remember(ap.customPrimaryHex) { mutableStateOf(ap.customPrimaryHex) }
    var customAct by remember(ap.customActionHex) { mutableStateOf(ap.customActionHex) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Theme mode", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = p.textMuted)
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ThemeMode.entries.forEach { mode ->
                FilterPillButton(
                    label = mode.label,
                    selected = ap.themeMode == mode,
                    onClick = { vm.setThemeMode(mode) },
                    accent = p.sky
                )
            }
        }

        val supportsDynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            LayoutToggle(
                label = "Material You (Dynamic Colors)",
                checked = ap.materialYouEnabled,
                onChange = { enabled ->
                    if (!supportsDynamic && enabled) {
                        vm.showToast("Dynamic wallpaper colors require Android 12+", isError = false)
                    }
                    vm.setMaterialYouEnabled(enabled)
                }
            )
            Text(
                text = if (supportsDynamic) {
                    if (ap.materialYouEnabled) "Active — pulling palette from your Android wallpaper"
                    else "Adapts surfaces & accents to your wallpaper palette"
                } else {
                    "Requires Android 12+ (falls back to preset colors on this device)"
                },
                fontSize = 10.sp,
                color = if (ap.materialYouEnabled && supportsDynamic) p.sky else p.textMuted
            )
        }

        Divider(color = p.borderSubtle)
        Text("Accent presets", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = p.textMuted)
        ACCENT_PRESETS.forEachIndexed { idx, preset ->
            val selected = !ap.materialYouEnabled && idx == ap.presetIndex && ap.customPrimaryHex.isBlank()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (selected) p.sky.copy(alpha = 0.14f) else p.surface1)
                    .clickable { vm.setAccentPreset(idx) }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(preset.name, fontSize = 12.sp, color = p.textPrimary, modifier = Modifier.weight(1f))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(16.dp).clip(CircleShape).background(preset.primaryLight))
                    Box(Modifier.size(16.dp).clip(CircleShape).background(preset.actionDark))
                }
            }
        }
        OutlinedTextField(value = customPri, onValueChange = { customPri = it }, label = { Text("Primary #Hex") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = customAct, onValueChange = { customAct = it }, label = { Text("Action #Hex") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CompactButton("Apply Hex", onClick = { vm.setCustomAccents(customPri, customAct) })
            CompactOutlinedButton("Reset", onClick = { vm.setAccentPreset(0) })
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DrawerLayoutSection(vm: OutreachViewModel, state: WorkspaceUiState) {
    val l = state.layout
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        LayoutToggle("Header greeting banner", l.showGreetingHeader) { vm.updateLayoutConfig(l.copy(showGreetingHeader = it)) }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(20 to "20s", 30 to "30s", 60 to "1m", 120 to "2m").forEach { (sec, lbl) ->
                FilterPillButton(lbl, l.greetingDurationSeconds == sec, { vm.updateLayoutConfig(l.copy(greetingDurationSeconds = sec)) })
            }
        }
        LayoutToggle("Weekly victory card", l.showWeeklyVictoryCard) { vm.updateLayoutConfig(l.copy(showWeeklyVictoryCard = it)) }
        LayoutToggle("Lifetime rank & tier footer", l.showLifetimeTierFooter) { vm.updateLayoutConfig(l.copy(showLifetimeTierFooter = it)) }
        LayoutToggle("Analytics board", l.showAnalyticsBoard) { vm.updateLayoutConfig(l.copy(showAnalyticsBoard = it)) }
        LayoutToggle("Main Send Console card", l.showSectionACard) { vm.updateLayoutConfig(l.copy(showSectionACard = it)) }
        LayoutToggle("Upcoming leads preview", l.showUpcomingPreview) { vm.updateLayoutConfig(l.copy(showUpcomingPreview = it)) }
        LayoutToggle("Block: Subject & body", l.showBlockSubjectBody) { vm.updateLayoutConfig(l.copy(showBlockSubjectBody = it)) }
        LayoutToggle("HTML Code / Visual buttons", l.showHtmlModeTabs) { showTabs ->
            vm.updateLayoutConfig(
                l.copy(
                    showHtmlModeTabs = showTabs,
                    preferVisualHtmlEditor = if (!showTabs) true else l.preferVisualHtmlEditor
                )
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterPillButton("Default: Code", !l.preferVisualHtmlEditor, { vm.updateLayoutConfig(l.copy(preferVisualHtmlEditor = false)) })
            FilterPillButton("Default: Visual", l.preferVisualHtmlEditor, { vm.updateLayoutConfig(l.copy(preferVisualHtmlEditor = true)) })
        }
        LayoutToggle("HTML Formatting tools", l.showFormattingTools) { vm.updateLayoutConfig(l.copy(showFormattingTools = it)) }
        LayoutToggle("Block: Signatures", l.showSignaturesSection) { vm.updateLayoutConfig(l.copy(showSignaturesSection = it)) }
        LayoutToggle("Block: Live HTML Preview", l.showLiveHtmlPreview) { vm.updateLayoutConfig(l.copy(showLiveHtmlPreview = it)) }
        LayoutToggle("Block: Column tags", l.showBlockColumnTags) { vm.updateLayoutConfig(l.copy(showBlockColumnTags = it)) }
        LayoutToggle("Filter Commons (popular values)", l.showFilterCommons) { vm.updateLayoutConfig(l.copy(showFilterCommons = it)) }
    }
}

@Composable
private fun LayoutToggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val p = LocalGlowPalette.current
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 12.sp, color = p.textPrimary, modifier = Modifier.weight(1f).padding(end = 8.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DrawerMergeCsvSection(vm: OutreachViewModel) {
    val p = LocalGlowPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var cachedTables by remember { mutableStateOf<List<Pair<String, ParsedCsv>>>(emptyList()) }
    var isMerging by remember { mutableStateOf(false) }
    var mergeProgressLabel by remember { mutableStateOf("") }
    var mergeProgressFraction by remember { mutableStateOf<Float?>(null) }

    val addPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        if (uris.isNotEmpty()) {
            isMerging = true
            mergeProgressFraction = 0f
            mergeProgressLabel = "Preparing ${uris.size} file(s)…"
            scope.launch(Dispatchers.IO) {
                val added = mutableListOf<Pair<String, ParsedCsv>>()
                uris.forEachIndexed { idx, u ->
                    withContext(Dispatchers.Main) {
                        mergeProgressLabel = "Parsing file ${idx + 1} / ${uris.size}…"
                        mergeProgressFraction = idx.toFloat() / uris.size.toFloat()
                    }
                    runCatching {
                        val name = runCatching {
                            context.contentResolver.query(u, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                                val idxCol = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                                if (c.moveToFirst() && idxCol >= 0) c.getString(idxCol) else null
                            }
                        }.getOrNull() ?: u.lastPathSegment?.substringAfterLast('/') ?: "file.csv"
                        val parsed = context.contentResolver.openInputStream(u)?.use { stream ->
                            if (name.endsWith(".xlsx", true) || name.endsWith(".xls", true)) SpreadsheetParser.parseXlsxStream(stream)
                            else SpreadsheetParser.parseCsvStream(stream)
                        }
                        if (parsed != null && parsed.rows.isNotEmpty()) added.add(name to parsed)
                    }
                }
                withContext(Dispatchers.Main) {
                    cachedTables = cachedTables + added
                    isMerging = false
                    mergeProgressLabel = ""
                    mergeProgressFraction = null
                    vm.showToast("Added ${added.size} file(s) to merge queue")
                }
            }
        }
    }

    val saveMergedLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        uri?.let {
            isMerging = true
            mergeProgressLabel = "Merging tables & writing CSV…"
            mergeProgressFraction = null
            scope.launch(Dispatchers.IO) {
                try {
                    val merged = SpreadsheetParser.mergeTables(cachedTables.map { it.second })
                    context.contentResolver.openOutputStream(it)?.use { out ->
                        SpreadsheetParser.writeCsv(merged.headers, merged.rows, out, includeHeader = true)
                    }
                    withContext(Dispatchers.Main) { vm.showToast("Merged ${merged.rows.size} rows exported!") }
                } finally {
                    withContext(Dispatchers.Main) {
                        isMerging = false
                        mergeProgressLabel = ""
                        mergeProgressFraction = null
                    }
                }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Files staged: ${cachedTables.size} (${cachedTables.sumOf { it.second.rows.size }} total rows)", fontSize = 11.sp, color = p.textMuted)
        if (isMerging) {
            Text(mergeProgressLabel, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = p.sky)
            GlowProgressBar(progress = mergeProgressFraction)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CompactOutlinedButton("Add files", enabled = !isMerging, onClick = { addPicker.launch("*/*") })
            CompactButton("Download merged", enabled = !isMerging && cachedTables.isNotEmpty(), onClick = { saveMergedLauncher.launch("merged_leads.csv") })
            if (cachedTables.isNotEmpty()) {
                CompactOutlinedButton("Clear cache", textColor = p.error, enabled = !isMerging, onClick = { cachedTables = emptyList() })
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DrawerSplitCsvSection(vm: OutreachViewModel, state: WorkspaceUiState) {
    val p = LocalGlowPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var byRowsMode by remember { mutableStateOf(true) }
    var countInput by remember { mutableStateOf("500") }
    var repeatHeader by remember { mutableStateOf(true) }
    var prefix by remember { mutableStateOf("leads_part") }
    var progressText by remember { mutableStateOf("") }
    var progressFraction by remember { mutableStateOf(0f) }
    var cancelFlag by remember { mutableStateOf(false) }

    val saveZipLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        uri?.let {
            cancelFlag = false
            scope.launch(Dispatchers.IO) {
                val headers = state.activeCampaign.headers
                val rows = state.allRows.map { it.data }
                if (rows.isEmpty()) {
                    withContext(Dispatchers.Main) { vm.showToast("Load a lead list first", isError = true) }
                    return@launch
                }
                val num = (countInput.toIntOrNull() ?: 500).coerceAtLeast(1)
                val rowsPerFile = if (byRowsMode) num else ((rows.size + num - 1) / num).coerceAtLeast(1)
                context.contentResolver.openOutputStream(it)?.use { out ->
                    val parts = SpreadsheetParser.splitToZip(
                        headers = headers,
                        rows = rows,
                        rowsPerFile = rowsPerFile,
                        repeatHeader = repeatHeader,
                        prefix = prefix,
                        zipOutStream = out,
                        onProgress = { done, tot ->
                            val frac = if (tot > 0) done.toFloat() / tot.toFloat() else 0f
                            progressFraction = frac
                            progressText = "$done / $tot rows (${(frac * 100).toInt()}%)"
                        },
                        isCancelled = { cancelFlag }
                    )
                    withContext(Dispatchers.Main) {
                        progressText = ""
                        progressFraction = 0f
                        vm.showToast("Exported $parts CSV files in ZIP!")
                    }
                }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterPillButton("Rows per file", byRowsMode, { byRowsMode = true })
            FilterPillButton("Number of files", !byRowsMode, { byRowsMode = false })
        }
        OutlinedTextField(value = countInput, onValueChange = { countInput = it.filter { c -> c.isDigit() } }, label = { Text(if (byRowsMode) "Rows per file" else "Number of files") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = prefix, onValueChange = { prefix = it }, label = { Text("Output prefix") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        LayoutToggle("Repeat header row in every file", repeatHeader) { repeatHeader = it }
        if (progressText.isNotBlank()) {
            GlowProgressBar(progress = progressFraction.coerceIn(0f, 1f))
            Row(horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(progressText, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = p.sky)
                CompactOutlinedButton("Cancel", textColor = p.error, onClick = { cancelFlag = true })
            }
        }
        CompactButton("Split loaded list & export .zip", onClick = { saveZipLauncher.launch("${prefix.ifBlank { "leads" }}.zip") }, modifier = Modifier.fillMaxWidth())
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DrawerDedupeValidationSection(vm: OutreachViewModel, state: WorkspaceUiState) {
    val p = LocalGlowPalette.current
    var confirmClear by remember { mutableStateOf(false) }

    val validCount = state.allRows.count { it.validityStatus == ValidityStatus.VALID.dbValue }
    val noMxCount = state.allRows.count { it.validityStatus == ValidityStatus.NO_MAIL_SERVER.dbValue }
    val badSyntaxCount = state.allRows.count { it.validityStatus == ValidityStatus.INVALID_SYNTAX.dbValue }
    val noDomCount = state.allRows.count { it.validityStatus == ValidityStatus.INVALID_DOMAIN.dbValue }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LayoutToggle("Cross-campaign dedupe", state.dedupeEnabled) { vm.setDedupeConfig(it, state.dedupeMatchDomains) }
        LayoutToggle("Also match by domain", state.dedupeMatchDomains) { vm.setDedupeConfig(state.dedupeEnabled, it) }
        Text("History: ${state.sentEmailHistory.size} emails · ${state.sentDomainHistory.size} domains", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = p.textMuted)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CompactOutlinedButton("Skip contacted", enabled = !state.isBusyOperation, onClick = { vm.skipAllPreviouslyContacted() })
            if (!confirmClear) {
                CompactOutlinedButton("Clear history", enabled = !state.isBusyOperation, textColor = p.error, onClick = { confirmClear = true })
            } else {
                CompactButton("Confirm wipe", enabled = !state.isBusyOperation, containerColor = p.error, onClick = { vm.clearContactHistory(); confirmClear = false })
            }
        }
        Divider()
        LayoutToggle("Email validity check (DoH MX/A)", state.validityEnabled) { vm.setValidityEnabled(it) }
        CompactButton(
            text = if (state.isCheckingValidity) "Stop (${state.validityProgress})" else "Check email validity",
            onClick = { if (state.isCheckingValidity) vm.cancelValidityCheck() else vm.runValidityCheck() },
            modifier = Modifier.fillMaxWidth()
        )
        if (state.isCheckingValidity) {
            val parts = state.validityProgress.split("/").map { it.trim().toFloatOrNull() }
            val frac = if (parts.size == 2 && parts[0] != null && parts[1] != null && parts[1]!! > 0f) {
                (parts[0]!! / parts[1]!!).coerceIn(0f, 1f)
            } else null
            Text("Checking DNS MX/A: ${state.validityProgress}", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = p.sky)
            GlowProgressBar(progress = frac)
        } else if (state.isBusyOperation) {
            Text(state.busyOperationLabel.ifBlank { "Updating lead history…" }, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = p.sky)
            GlowProgressBar(progress = null)
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MonoBadge("Valid: $validCount", p.success)
            MonoBadge("No MX: $noMxCount", p.amber)
            MonoBadge("Bad syntax: $badSyntaxCount", p.error)
            MonoBadge("No domain: $noDomCount", p.error)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DrawerUpcomingSection(vm: OutreachViewModel, state: WorkspaceUiState) {
    val uc = state.upcomingConfig
    var cntInput by remember(uc.count) { mutableStateOf(uc.count.toString()) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LayoutToggle("Enable Upcoming Leads Preview", uc.enabled) { vm.updateUpcomingConfig(uc.copy(enabled = it)) }
        OutlinedTextField(
            value = cntInput,
            onValueChange = {
                cntInput = it.filter { c -> c.isDigit() }
                val n = cntInput.toIntOrNull()
                if (n != null && n >= 2) vm.updateUpcomingConfig(uc.copy(count = n))
            },
            label = { Text("Lead count (>=2)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        if (state.activeCampaign.headers.isNotEmpty()) {
            Text("Visible columns:", fontSize = 11.sp)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                state.activeCampaign.headers.forEach { h ->
                    val sel = h in uc.columns
                    FilterPillButton(h, sel, {
                        val next = if (sel) uc.columns - h else uc.columns + h
                        vm.updateUpcomingConfig(uc.copy(columns = next))
                    })
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DrawerFeedbackSection(vm: OutreachViewModel) {
    val context = LocalContext.current
    var isBug by remember { mutableStateOf(false) }
    var topic by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterPillButton("Feature Request", !isBug, { isBug = false })
            FilterPillButton("Bug Report", isBug, { isBug = true })
        }
        OutlinedTextField(value = topic, onValueChange = { topic = it }, label = { Text("Topic (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Message") }, minLines = 3, modifier = Modifier.fillMaxWidth())
        CompactButton(
            text = "Send via Email",
            onClick = {
                val typeLbl = if (isBug) "Bug Report" else "Feature Request"
                val subj = "[$typeLbl] ${topic.ifBlank { "Midey Outreach Lab Android" }}"
                val fullBody = "$body\n\n---\nDevice: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE})"
                val ok = EmailIntentHelper.launchMailto(context, "workfromthespace@gmail.com", subj, fullBody)
                if (!ok) vm.showToast("No email app found", isError = true)
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}
