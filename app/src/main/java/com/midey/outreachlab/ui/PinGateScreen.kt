package com.midey.outreachlab.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.midey.outreachlab.ui.theme.LocalGlowPalette

@Composable
fun PinGateScreen(
    showPinPad: Boolean = true,
    expectedLength: Int = 5,
    isBiometricAvailable: Boolean,
    onVerifyPin: (String) -> Boolean,
    onBiometricClick: () -> Unit,
    onUnlockSuccess: () -> Unit
) {
    val p = LocalGlowPalette.current
    val targetLen = expectedLength.coerceIn(4, 8)
    var enteredPin by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf("") }
    var forceShowPin by remember { mutableStateOf(showPinPad) }

    LaunchedEffect(showPinPad, isBiometricAvailable) {
        if (!showPinPad && isBiometricAvailable) {
            onBiometricClick()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(p.bgApp)
            .systemBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = p.surface1,
            border = BorderStroke(1.dp, p.sky.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 380.dp)
                .shadow(16.dp, RoundedCornerShape(20.dp), ambientColor = p.sky.copy(alpha = 0.25f), spotColor = p.sky.copy(alpha = 0.25f))
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(p.sky.copy(alpha = 0.14f))
                        .border(1.dp, p.sky.copy(alpha = 0.5f), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Lock",
                        tint = p.sky,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Midey Outreach Lab",
                    style = MaterialTheme.typography.titleLarge,
                    color = p.textPrimary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (forceShowPin || !isBiometricAvailable) "Enter authorization passcode to unlock" else "Verify with biometrics to unlock",
                    style = MaterialTheme.typography.bodySmall,
                    color = p.textMuted
                )

                Spacer(Modifier.height(22.dp))

                if (forceShowPin || !isBiometricAvailable) {
                    // Masked PIN dots
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for (i in 0 until targetLen) {
                            val filled = i < enteredPin.length
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(if (filled) p.sky else p.surface2)
                                    .border(1.dp, if (filled) p.sky else p.borderStrong, CircleShape)
                            )
                        }
                    }

                    if (errorMessage.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = errorMessage,
                            color = p.error,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }

                    Spacer(Modifier.height(24.dp))

                    val keys = listOf(
                        listOf("1", "2", "3"),
                        listOf("4", "5", "6"),
                        listOf("7", "8", "9"),
                        listOf("C", "0", "⌫")
                    )

                    for (row in keys) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.padding(vertical = 5.dp)
                        ) {
                            for (key in row) {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .background(p.surface2)
                                        .border(1.dp, p.borderSubtle, CircleShape)
                                        .clickable {
                                            when (key) {
                                                "C" -> {
                                                    enteredPin = ""
                                                    errorMessage = ""
                                                }
                                                "⌫" -> {
                                                    if (enteredPin.isNotEmpty()) {
                                                        enteredPin = enteredPin.dropLast(1)
                                                        errorMessage = ""
                                                    }
                                                }
                                                else -> {
                                                    if (enteredPin.length < targetLen) {
                                                        enteredPin += key
                                                        errorMessage = ""
                                                        if (enteredPin.length >= 4 && onVerifyPin(enteredPin)) {
                                                            onUnlockSuccess()
                                                        } else if (enteredPin.length == targetLen) {
                                                            errorMessage = "Incorrect passcode. Try again."
                                                            enteredPin = ""
                                                        }
                                                    }
                                                }
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = key,
                                        color = if (key == "C") p.amber else p.textPrimary,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 20.sp
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Text(
                        text = "PIN login is turned off. Tap below to unlock with biometrics.",
                        style = MaterialTheme.typography.bodySmall,
                        color = p.textMuted
                    )
                    Spacer(Modifier.height(10.dp))
                    TextButton(onClick = { forceShowPin = true }) {
                        Text("Use Passcode Instead", color = p.sky, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                    }
                }

                if (isBiometricAvailable) {
                    Spacer(Modifier.height(18.dp))
                    OutlinedButton(
                        onClick = onBiometricClick,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, p.sky.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = p.sky, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Use Biometrics", color = p.sky, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
