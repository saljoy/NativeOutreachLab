package com.midey.outreachlab.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.midey.outreachlab.ui.theme.LocalGlowPalette

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun StickyTopHeader(
    screenTitle: String,
    isDarkMode: Boolean,
    onToggleTheme: () -> Unit,
    onDoubleTapTitle: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenAi: () -> Unit = {},
    aiEnabled: Boolean = false,
    showAiControls: Boolean = true
) {
    val p = LocalGlowPalette.current
    var overflowExpanded by remember { mutableStateOf(false) }

    Surface(
        color = p.surface1,
        modifier = Modifier.fillMaxWidth()
    ) {
        TopAppBar(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .combinedClickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                    onDoubleClick = onDoubleTapTitle
                ),
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = p.surface1,
                titleContentColor = p.textPrimary,
                actionIconContentColor = p.textPrimary
            ),
            title = {
                Column {
                    Text(
                        text = screenTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            },
            actions = {
                if (screenTitle == "Send" && showAiControls) {
                    IconButton(onClick = onOpenAi) {
                        Icon(
                            Icons.Default.AutoAwesome,
                            contentDescription = if (aiEnabled) "Close AI Outreach" else "Open AI Outreach",
                            tint = if (aiEnabled) p.amber else p.textPrimary
                        )
                    }
                }
                IconButton(onClick = onOpenProfile) {
                    Icon(Icons.Default.Person, contentDescription = "Profile")
                }
                Box {
                    IconButton(onClick = { overflowExpanded = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = "More actions")
                    }
                    DropdownMenu(
                        expanded = overflowExpanded,
                        onDismissRequest = { overflowExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(if (isDarkMode) "Use light theme" else "Use dark theme") },
                            leadingIcon = { Icon(Icons.Default.Settings, contentDescription = null) },
                            onClick = {
                                overflowExpanded = false
                                onToggleTheme()
                            }
                        )
                    }
                }
            }
        )
    }
}

@Composable
fun WipeWorkspaceDialog(
    onDismiss: () -> Unit,
    onConfirmWipe: () -> Unit
) {
    val p = LocalGlowPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.surface1,
        title = { Text("Wipe local data?", color = p.textPrimary) },
        text = {
            Text(
                "This deletes loaded CSV leads, campaigns, templates, and processed-row states.\n\nAnalytics history, Lifetime Rank & Tier, Appearance accents, and Cross-Campaign Dedupe history remain safe.",
                color = p.textMuted,
                style = MaterialTheme.typography.bodySmall
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirmWipe,
                colors = ButtonDefaults.buttonColors(containerColor = p.error)
            ) {
                Text("Wipe Data")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = p.textMuted)
            }
        }
    )
}
