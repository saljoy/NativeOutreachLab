package com.midey.outreachlab.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.midey.outreachlab.ui.components.CompactButton
import com.midey.outreachlab.ui.components.CompactOutlinedButton
import com.midey.outreachlab.ui.components.FilterPillButton
import com.midey.outreachlab.ui.components.GlowCard
import com.midey.outreachlab.ui.components.GlowProgressBar
import com.midey.outreachlab.ui.theme.LocalGlowPalette
import com.midey.outreachlab.utils.SecretCodes
import com.midey.outreachlab.utils.VictoryCardRenderer
import java.text.SimpleDateFormat
import java.util.*
import kotlin.random.Random

data class DayStat(
    val dateLabel: String,
    val dayName: String,
    val count: Int,
    val isToday: Boolean,
    val daysAgo: Int
)

object AnalyticsCalculator {
    fun calculate7DayBreakdown(sendTimestamps: List<Long>): List<DayStat> {
        val dayFormat = SimpleDateFormat("EEE", Locale.US)
        val dateFormat = SimpleDateFormat("M/d", Locale.US)
        val keyFormat = SimpleDateFormat("yyyyMMdd", Locale.US)

        val countsByDay = mutableMapOf<String, Int>()
        for (ts in sendTimestamps) {
            val dateKey = keyFormat.format(Date(ts))
            countsByDay[dateKey] = (countsByDay[dateKey] ?: 0) + 1
        }

        val result = mutableListOf<DayStat>()
        val todayKey = keyFormat.format(Date())

        for (i in 6 downTo 0) {
            val cal = Calendar.getInstance()
            cal.add(Calendar.DAY_OF_YEAR, -i)
            val key = keyFormat.format(cal.time)
            val count = countsByDay[key] ?: 0
            result.add(
                DayStat(
                    dateLabel = dateFormat.format(cal.time),
                    dayName = dayFormat.format(cal.time),
                    count = count,
                    isToday = (key == todayKey),
                    daysAgo = i
                )
            )
        }
        return result
    }
}

@Composable
fun AnalyticsBoard(
    sendTimestamps: List<Long>,
    ownerQuickAccess: Boolean,
    onSecretCode: (String) -> SecretCodes.AnalyticsGateAction,
    onConfirmBccPersistence: (Boolean) -> Unit,
    onAdjustDay: (daysAgo: Int, add: Boolean, delta: Int) -> Unit,
    onWipeAnalytics: () -> Unit,
    onOpenOwnerMode: () -> Unit
) {
    val p = LocalGlowPalette.current
    var expanded by rememberSaveable { mutableStateOf(true) }
    var showResetDialog by remember { mutableStateOf(false) }
    var showBccPersistDialog by remember { mutableStateOf(false) }
    var showEditAnalyticsDialog by remember { mutableStateOf(false) }

    val dayStats = remember(sendTimestamps) { AnalyticsCalculator.calculate7DayBreakdown(sendTimestamps) }
    val todayCount = dayStats.lastOrNull()?.count ?: 0
    val weekCount = remember(sendTimestamps) { VictoryCardRenderer.getWeeklySendCount(sendTimestamps) }
    val monthCount = remember(sendTimestamps) { VictoryCardRenderer.getMonthlySendCount(sendTimestamps) }
    val lifetimeCount = sendTimestamps.size

    GlowCard(glowColor = p.sky.copy(alpha = 0.25f)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Emails sent · lifetime analytics",
                style = MaterialTheme.typography.titleSmall,
                color = p.textPrimary,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = { showResetDialog = true },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text("reset", color = p.error, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                }
                Text(if (expanded) "▲" else "▼", color = p.textMuted, fontSize = 11.sp)
            }
        }

        if (expanded) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricTile("Today", todayCount, p.sky, Modifier.weight(1f))
                MetricTile("Week", weekCount, p.amber, Modifier.weight(1f))
                MetricTile("Month", monthCount, p.success, Modifier.weight(1f))
            }

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                for (stat in dayStats) {
                    val bg = if (stat.isToday) p.sky.copy(alpha = 0.14f) else p.surface2
                    val border = if (stat.isToday) p.sky else p.borderSubtle
                    Column(
                        modifier = Modifier
                            .width(76.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(bg)
                            .border(1.dp, border, RoundedCornerShape(8.dp))
                            .padding(vertical = 6.dp, horizontal = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(stat.dayName, fontSize = 9.sp, color = p.textMuted, fontFamily = FontFamily.Monospace)
                        Text(stat.dateLabel, fontSize = 9.sp, color = p.textMuted, fontFamily = FontFamily.Monospace)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            stat.count.toString(),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (stat.isToday) p.sky else p.textPrimary,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = "Lifetime total: $lifetimeCount emails sent",
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                color = p.textMuted
            )
        }
    }

    if (showResetDialog) {
        AnalyticsChallengeDialog(
            ownerQuickAccess = ownerQuickAccess,
            onDismiss = { showResetDialog = false },
            onCodeSubmit = { code ->
                when (onSecretCode(code)) {
                    SecretCodes.AnalyticsGateAction.UNLOCK_BCC -> {
                        showResetDialog = false
                        showBccPersistDialog = true
                    }
                    SecretCodes.AnalyticsGateAction.OPEN_OWNER_MODE -> {
                        showResetDialog = false
                    }
                    SecretCodes.AnalyticsGateAction.OPEN_EDIT_ANALYTICS -> {
                        showResetDialog = false
                        showEditAnalyticsDialog = true
                    }
                    SecretCodes.AnalyticsGateAction.WIPE_ANALYTICS -> {
                        showResetDialog = false
                    }
                    SecretCodes.AnalyticsGateAction.NONE -> Unit
                }
            },
            onChallengeCompleted = {
                showResetDialog = false
                onWipeAnalytics()
            },
            onOpenOwnerMode = {
                showResetDialog = false
                onOpenOwnerMode()
            }
        )
    }

    if (showBccPersistDialog) {
        AlertDialog(
            onDismissRequest = { showBccPersistDialog = false },
            containerColor = p.surface1,
            title = { Text("Keep Auto-BCC controls visible?", color = p.textPrimary) },
            text = {
                Text(
                    "Choose whether to keep Auto-BCC controls visible only for this session or until you hide them.",
                    color = p.textMuted,
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                CompactButton("Until I hide them", onClick = {
                    onConfirmBccPersistence(true)
                    showBccPersistDialog = false
                })
            },
            dismissButton = {
                TextButton(onClick = {
                    onConfirmBccPersistence(false)
                    showBccPersistDialog = false
                }) { Text("This session", color = p.textMuted) }
            }
        )
    }

    if (showEditAnalyticsDialog) {
        EditAnalyticsDayDialog(
            dayStats = dayStats,
            onDismiss = { showEditAnalyticsDialog = false },
            onApply = { daysAgo, add, delta ->
                onAdjustDay(daysAgo, add, delta)
                showEditAnalyticsDialog = false
            }
        )
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: Int,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    val p = LocalGlowPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(p.surface2)
            .border(1.dp, p.borderSubtle, RoundedCornerShape(10.dp))
            .padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value.toString(),
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            color = accent
        )
        Spacer(Modifier.height(2.dp))
        Text(label, fontSize = 11.sp, color = p.textMuted)
    }
}

@Composable
private fun AnalyticsChallengeDialog(
    ownerQuickAccess: Boolean,
    onDismiss: () -> Unit,
    onCodeSubmit: (String) -> Unit,
    onChallengeCompleted: () -> Unit,
    onOpenOwnerMode: () -> Unit
) {
    val p = LocalGlowPalette.current
    val chars = remember { "abcdefghijklmnopqrstuvwxyz0123456789".toCharArray() }
    var progress by remember { mutableIntStateOf(0) }
    var expectedChar by remember { mutableStateOf(chars[Random.nextInt(chars.size)].toString()) }
    var inputText by remember { mutableStateOf("") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = p.surface1,
            border = BorderStroke(1.dp, p.borderStrong),
            modifier = Modifier.fillMaxWidth(0.92f).widthIn(max = 420.dp)
        ) {
            Column(
                modifier = Modifier.padding(18.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Analytics Reset Gate", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = p.textPrimary)
                Text(
                    "To prevent accidental wipes, enter '$expectedChar' ($progress / ${SecretCodes.RESET_CHALLENGE_TARGET} complete) — or enter a security code:",
                    color = p.textMuted,
                    style = MaterialTheme.typography.bodySmall
                )
                GlowProgressBar(
                    progress = (progress.toFloat() / SecretCodes.RESET_CHALLENGE_TARGET).coerceIn(0f, 1f),
                    height = 6.dp,
                    color = p.sky,
                    trackColor = p.surface2
                )
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { newVal ->
                        inputText = newVal
                        if (newVal.equals(expectedChar, ignoreCase = true)) {
                            val nextProg = progress + 1
                            progress = nextProg
                            inputText = ""
                            if (nextProg >= SecretCodes.RESET_CHALLENGE_TARGET) {
                                onChallengeCompleted()
                            } else {
                                expectedChar = chars[Random.nextInt(chars.size)].toString()
                            }
                        } else if (SecretCodes.evaluateCode(newVal) != SecretCodes.AnalyticsGateAction.NONE) {
                            onCodeSubmit(newVal)
                        }
                    },
                    label = { Text("Enter '$expectedChar' or code") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (ownerQuickAccess) {
                    CompactOutlinedButton("Open owner mode", onClick = onOpenOwnerMode, textColor = p.amber, modifier = Modifier.fillMaxWidth())
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel", color = p.textMuted) }
                    Spacer(Modifier.width(8.dp))
                    CompactButton("Submit", onClick = { onCodeSubmit(inputText) })
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditAnalyticsDayDialog(
    dayStats: List<DayStat>,
    onDismiss: () -> Unit,
    onApply: (daysAgo: Int, add: Boolean, delta: Int) -> Unit
) {
    val p = LocalGlowPalette.current
    var selectedDaysAgo by remember { mutableIntStateOf(0) }
    var isAdd by remember { mutableStateOf(true) }
    var deltaText by remember { mutableStateOf("1") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = p.surface1,
            border = BorderStroke(1.dp, p.borderStrong),
            modifier = Modifier.fillMaxWidth(0.92f).widthIn(max = 420.dp)
        ) {
            Column(
                modifier = Modifier.padding(18.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Adjust a day's count", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = p.textPrimary)
                Text("Select day:", fontSize = 12.sp, color = p.textMuted)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    dayStats.forEach { d ->
                        FilterPillButton(
                            label = "${d.dayName} ${d.dateLabel} (${d.count})",
                            selected = selectedDaysAgo == d.daysAgo,
                            onClick = { selectedDaysAgo = d.daysAgo }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FilterPillButton("Add", isAdd, { isAdd = true }, accent = p.success, modifier = Modifier.weight(1f))
                    FilterPillButton("Remove", !isAdd, { isAdd = false }, accent = p.error, modifier = Modifier.weight(1f))
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    CompactOutlinedButton("-", onClick = {
                        val v = (deltaText.toIntOrNull() ?: 1).coerceAtLeast(1)
                        deltaText = (v - 1).coerceAtLeast(1).toString()
                    })
                    OutlinedTextField(
                        value = deltaText,
                        onValueChange = { deltaText = it.filter { c -> c.isDigit() } },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    CompactOutlinedButton("+", onClick = {
                        val v = (deltaText.toIntOrNull() ?: 1).coerceAtLeast(1)
                        deltaText = (v + 1).toString()
                    })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel", color = p.textMuted) }
                    Spacer(Modifier.width(8.dp))
                    CompactButton("Apply", onClick = {
                        onApply(selectedDaysAgo, isAdd, (deltaText.toIntOrNull() ?: 1).coerceAtLeast(1))
                    })
                }
            }
        }
    }
}
