package com.midey.outreachlab.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.midey.outreachlab.ui.components.MonoBadge
import com.midey.outreachlab.ui.theme.LocalGlowPalette

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StickyTopHeader(
    userName: String,
    processedCount: Int,
    totalCount: Int,
    isDarkMode: Boolean,
    dragUnlocked: Boolean,
    onOpenDrawer: () -> Unit,
    onToggleTheme: () -> Unit,
    onDoubleTapTheme: () -> Unit,
    onDoubleTapTitle: () -> Unit,
    onOpenProfile: () -> Unit,
    onRequestWipe: () -> Unit
) {
    val p = LocalGlowPalette.current

    Surface(
        color = p.surface1,
        border = BorderStroke(1.dp, p.borderSubtle),
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .combinedClickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                    onDoubleClick = onDoubleTapTitle
                )
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Left: Menu + Theme Toggle
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onOpenDrawer, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.Menu, contentDescription = "Settings & Tools", tint = p.textPrimary, modifier = Modifier.size(21.dp))
                    }
                    Spacer(Modifier.width(2.dp))
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(p.surface2)
                            .border(1.dp, p.borderSubtle, RoundedCornerShape(8.dp))
                            .combinedClickable(
                                onClick = onToggleTheme,
                                onDoubleClick = onDoubleTapTheme
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isDarkMode) "☀" else "☾",
                            fontSize = 14.sp,
                            color = p.amber
                        )
                    }
                }

                // Center: Glowing Icon Badge + Title + Counter
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp)
                        .combinedClickable(
                            onClick = {},
                            onDoubleClick = onDoubleTapTitle
                        )
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(p.sky.copy(alpha = 0.14f))
                            .border(1.dp, p.sky.copy(alpha = 0.55f), RoundedCornerShape(9.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.MailOutline,
                            contentDescription = null,
                            tint = p.sky,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Outreach Lab",
                            color = p.textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$processedCount / $totalCount processed",
                            color = p.textMuted,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            maxLines = 1
                        )
                    }
                }

                // Right: Profile + Trash
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (userName.isNotBlank()) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(18.dp))
                                .background(p.surface2)
                                .border(1.dp, p.borderSubtle, RoundedCornerShape(18.dp))
                                .clickable(onClick = onOpenProfile)
                                .padding(horizontal = 7.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Person, contentDescription = "Profile", tint = p.sky, modifier = Modifier.size(12.dp))
                            Spacer(Modifier.width(3.dp))
                            Text(
                                text = userName,
                                color = p.textPrimary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 58.dp)
                            )
                        }
                        Spacer(Modifier.width(2.dp))
                    }
                    IconButton(
                        onClick = onRequestWipe,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Wipe local data",
                            tint = p.error,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            if (dragUnlocked) {
                Spacer(Modifier.height(4.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    MonoBadge(text = "DRAG UNLOCKED · double-tap title to lock", color = p.amber)
                }
            }
        }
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
