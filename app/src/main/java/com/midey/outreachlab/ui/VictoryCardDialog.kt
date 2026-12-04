package com.midey.outreachlab.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.midey.outreachlab.ui.components.ActionButton
import com.midey.outreachlab.ui.components.CompactOutlinedButton
import com.midey.outreachlab.ui.components.FilterPillButton
import com.midey.outreachlab.ui.components.GlowCard
import com.midey.outreachlab.ui.components.MonoBadge
import com.midey.outreachlab.ui.theme.LocalGlowPalette
import com.midey.outreachlab.utils.EmailIntentHelper
import com.midey.outreachlab.utils.LifetimeTier
import com.midey.outreachlab.utils.VictoryCardRenderer

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WeeklyVictorySummarySection(
    userName: String,
    analyticsTimestamps: List<Long>,
    lifetimeTotal: Int,
    onOpenVictoryModal: () -> Unit
) {
    val p = LocalGlowPalette.current
    val weekRange = remember { VictoryCardRenderer.getCurrentWeekRangeLabel() }
    val weeklyCount = remember(analyticsTimestamps) { VictoryCardRenderer.getWeeklySendCount(analyticsTimestamps) }
    val tier = remember(lifetimeTotal) { LifetimeTier.calculateTier(lifetimeTotal) }
    val displayName = userName.trim().ifEmpty { "Champion" }
    var expanded by remember { mutableStateOf(true) }

    GlowCard(glowColor = p.amber.copy(alpha = 0.28f)) {
        Row(
            modifier = Modifier.fillMaxWidth().clickable { expanded = !expanded },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Weekly Victory · $weekRange",
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = p.sky,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                tint = p.textMuted
            )
        }
        if (expanded) {
            Spacer(Modifier.height(6.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.widthIn(min = 180.dp)) {
                    Text(
                        text = "$displayName · $weeklyCount leads contacted",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = p.textPrimary
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Rank Lvl ${tier.level} · ${tier.title}",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        color = p.amber
                    )
                }
                ActionButton(
                    text = "Victory Card",
                    color = p.amber,
                    onClick = onOpenVictoryModal
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LifetimeTierFooter(
    lifetimeTotal: Int,
    onCelebrate: () -> Unit
) {
    val p = LocalGlowPalette.current
    val tier = remember(lifetimeTotal) { LifetimeTier.calculateTier(lifetimeTotal) }
    var expanded by remember { mutableStateOf(true) }

    GlowCard(glowColor = p.sky.copy(alpha = 0.25f)) {
        Row(
            modifier = Modifier.fillMaxWidth().clickable { expanded = !expanded },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            FlowRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                MonoBadge("LVL ${tier.level}", p.amber, filled = true)
                Text(
                    text = tier.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = p.textPrimary
                )
            }
            Icon(
                imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                tint = p.textMuted
            )
        }
        if (expanded) {
            Spacer(Modifier.height(8.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "${tier.currentSends} total sends · ${tier.remaining} left to ${tier.nextTitle}",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    color = p.textMuted,
                    modifier = Modifier.widthIn(min = 180.dp)
                )
                CompactOutlinedButton(
                    text = "Celebrate",
                    textColor = p.amber,
                    borderColor = p.amber.copy(alpha = 0.6f),
                    onClick = onCelebrate
                )
            }
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(p.surface2)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(tier.progress.coerceIn(0.02f, 1f))
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(4.dp))
                        .background(Brush.horizontalGradient(listOf(p.sky, p.amber)))
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VictoryCardDialog(
    userName: String,
    weeklyCount: Int = 0,
    totalSends: Int,
    onDismiss: () -> Unit,
    onToast: (String) -> Unit = {}
) {
    val p = LocalGlowPalette.current
    val context = LocalContext.current
    var darkCard by remember { mutableStateOf(p.isDark) }
    val tierInfo = remember(totalSends) { LifetimeTier.calculateTier(totalSends) }
    val nameStr = if (userName.isBlank()) "Champion" else userName

    val bitmap = remember(nameStr, weeklyCount, totalSends, darkCard, p.sky, p.amber) {
        VictoryCardRenderer.renderVictoryBitmap(
            userName = nameStr,
            weeklyCount = weeklyCount,
            lifetimeTotal = totalSends,
            darkCard = darkCard,
            primaryHex = p.sky.toArgb(),
            actionHex = p.amber.toArgb()
        )
    }

    val savePngLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri: Uri? ->
        uri?.let {
            runCatching {
                context.contentResolver.openOutputStream(it)?.use { out ->
                    VictoryCardRenderer.writePng(bitmap, out)
                }
                onToast("Victory Card PNG saved!")
            }.onFailure { err ->
                onToast("Save failed: ${err.message}")
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = p.surface1,
            border = BorderStroke(1.dp, p.borderStrong),
            modifier = Modifier.fillMaxWidth(0.94f).widthIn(max = 460.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Victory Card (1200×630)", color = p.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterPillButton("Light", !darkCard, { darkCard = false })
                        FilterPillButton("Dark", darkCard, { darkCard = true })
                    }
                }

                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "Weekly Victory Card",
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1200f / 630f)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, p.borderStrong, RoundedCornerShape(12.dp))
                )

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CompactOutlinedButton("Download PNG", onClick = { savePngLauncher.launch("midey_victory_card.png") })
                    CompactOutlinedButton("Copy text", onClick = {
                        val txt = "🏆 $nameStr engaged $weeklyCount leads this week on Midey Outreach Lab! Rank Lvl ${tierInfo.level} (${tierInfo.title}) · ${tierInfo.currentSends} lifetime sends."
                        EmailIntentHelper.copyPlainText(context, "Victory Summary", txt)
                        onToast("Summary copied")
                    })
                    ActionButton(
                        text = "Share PNG",
                        icon = Icons.Default.Share,
                        color = p.amber,
                        onClick = {
                            val shareText = "🏆 $nameStr engaged $weeklyCount leads this week on Midey Outreach Lab · Level ${tierInfo.level} (${tierInfo.title})!"
                            runCatching {
                                VictoryCardRenderer.shareVictoryCard(context, bitmap, shareText)
                            }.onFailure {
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                }
                                context.startActivity(Intent.createChooser(intent, "Share Victory"))
                            }
                        }
                    )
                    TextButton(onClick = onDismiss) { Text("Close", color = p.textMuted) }
                }
            }
        }
    }
}
