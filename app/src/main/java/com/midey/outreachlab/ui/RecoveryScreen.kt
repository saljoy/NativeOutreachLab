package com.midey.outreachlab.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.midey.outreachlab.ui.components.ActionButton
import com.midey.outreachlab.ui.components.CompactOutlinedButton
import com.midey.outreachlab.ui.theme.LocalGlowPalette
import com.midey.outreachlab.utils.CrashReport
import com.midey.outreachlab.utils.CrashRecoveryManager
import com.midey.outreachlab.utils.EmailIntentHelper

@Composable
fun RecoveryScreen(
    report: CrashReport,
    onResetTransientUi: () -> Unit,
    onContinue: () -> Unit
) {
    val p = LocalGlowPalette.current
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(p.bgApp)
            .systemBarsPadding()
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = p.surface1,
            border = BorderStroke(1.dp, p.error.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth().widthIn(max = 460.dp)
        ) {
            Column(
                modifier = Modifier.padding(18.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Safe Recovery Mode", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = p.error)
                Text(
                    "Outreach Lab detected a startup/system crash (${CrashRecoveryManager.formatTimestamp(report.timestamp)}). Your leads, templates, analytics, and history are safely preserved.",
                    fontSize = 12.sp,
                    color = p.textMuted
                )
                Surface(
                    color = p.surface2,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, p.borderSubtle),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp)
                ) {
                    Column(modifier = Modifier.padding(10.dp).verticalScroll(rememberScrollState())) {
                        Text(report.summary, fontFamily = FontFamily.Monospace, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = p.error)
                        Spacer(Modifier.height(6.dp))
                        Text(report.stackTrace, fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = p.textMuted)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    CompactOutlinedButton(
                        text = if (copied) "Copied!" else "Copy Crash Log",
                        onClick = {
                            EmailIntentHelper.copyPlainText(context, "Crash Log", "${report.summary}\n\n${report.stackTrace}")
                            copied = true
                        },
                        modifier = Modifier.weight(1f)
                    )
                    CompactOutlinedButton(
                        text = "Reset UI State",
                        textColor = p.amber,
                        onClick = onResetTransientUi,
                        modifier = Modifier.weight(1f)
                    )
                }
                ActionButton(
                    text = "Recover & Continue",
                    color = p.sky,
                    onClick = onContinue,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
