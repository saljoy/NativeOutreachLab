package com.midey.outreachlab.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.midey.outreachlab.ui.components.ActionButton
import com.midey.outreachlab.ui.components.CompactOutlinedButton
import com.midey.outreachlab.ui.theme.LocalGlowPalette

@Composable
fun DisclaimerScreen(
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    val p = LocalGlowPalette.current
    var acknowledged by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(p.bgApp)
            .systemBarsPadding()
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = p.surface1,
            border = BorderStroke(1.dp, p.amber.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth().widthIn(max = 460.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(p.amber.copy(alpha = 0.14f))
                            .border(1.dp, p.amber.copy(alpha = 0.5f), RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = p.amber)
                    }
                    Column {
                        Text("Welcome to Outreach Lab", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = p.textPrimary)
                        Text("Important Disclaimer & User Responsibility", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = p.amber)
                    }
                }

                Surface(
                    color = p.surface2,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, p.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Please read and accept before continuing:",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            color = p.textPrimary
                        )
                        Text(
                            "1. Local Utility Only: Midey Outreach Lab runs 100% locally on your device as an email drafting and workflow console. It does not send emails silently or operate any central server.",
                            fontSize = 12.sp,
                            color = p.textMuted,
                            lineHeight = 17.sp
                        )
                        Text(
                            "2. Sole Legal & Compliance Responsibility: You are solely responsible for the lead lists you import, the messages you compose, and full compliance with all applicable laws and regulations (including CAN-SPAM, GDPR, CASL, PECR, and anti-spam policies of your email provider).",
                            fontSize = 12.sp,
                            color = p.textMuted,
                            lineHeight = 17.sp
                        )
                        Text(
                            "3. Third-Party Services & Keys: Any AI provider API keys, prompts, or email clients you connect are used entirely at your own discretion, cost, and risk.",
                            fontSize = 12.sp,
                            color = p.textMuted,
                            lineHeight = 17.sp
                        )
                        Text(
                            "4. No Liability: This software is provided \"AS IS\" without warranty of any kind. The creator and developer (Midey) assume zero responsibility or liability for how anyone uses this app, any account restrictions, or any direct or indirect damages arising from its use.",
                            fontSize = 12.sp,
                            color = p.textMuted,
                            lineHeight = 17.sp
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { acknowledged = !acknowledged }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = acknowledged, onCheckedChange = { acknowledged = it })
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "I have read and accept full responsibility for my use of this app.",
                        fontSize = 12.sp,
                        color = p.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CompactOutlinedButton(
                        text = "Decline & Exit",
                        textColor = p.error,
                        onClick = onDecline,
                        modifier = Modifier.weight(1f)
                    )
                    ActionButton(
                        text = "Accept & Continue",
                        enabled = acknowledged,
                        color = p.amber,
                        onClick = onAccept,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
