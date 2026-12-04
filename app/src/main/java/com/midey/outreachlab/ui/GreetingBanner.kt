package com.midey.outreachlab.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.midey.outreachlab.ui.theme.LocalGlowPalette
import kotlinx.coroutines.delay

@Composable
fun GreetingBanner(
    visible: Boolean,
    greetingText: String,
    autoVanishSeconds: Int,
    onDismiss: () -> Unit
) {
    val p = LocalGlowPalette.current

    LaunchedEffect(visible, autoVanishSeconds, greetingText) {
        if (visible && autoVanishSeconds > 0) {
            delay(autoVanishSeconds * 1000L)
            onDismiss()
        }
    }

    AnimatedVisibility(
        visible = visible && greetingText.isNotBlank(),
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically()
    ) {
        Surface(
            color = p.sky.copy(alpha = 0.11f),
            border = BorderStroke(1.dp, p.sky.copy(alpha = 0.35f)),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = greetingText,
                    color = p.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Dismiss greeting",
                        tint = p.textMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
