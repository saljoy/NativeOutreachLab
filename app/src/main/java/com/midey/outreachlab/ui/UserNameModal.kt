package com.midey.outreachlab.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.midey.outreachlab.ui.theme.LocalGlowPalette

@Composable
fun UserNameModal(
    initialName: String = "",
    onDismiss: () -> Unit,
    onSaveName: (String) -> Unit
) {
    val p = LocalGlowPalette.current
    var nameInput by remember { mutableStateOf(initialName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.surface1,
        title = { Text("What should we call you?", color = p.textPrimary) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "Your name is used in the daily greeting banner, your profile card, and Weekly Victory Card PNGs.",
                    color = p.textMuted,
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Name or nickname") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSaveName(nameInput.trim()) },
                colors = ButtonDefaults.buttonColors(containerColor = p.amber)
            ) {
                Text("Save Name")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Skip for now", color = p.textMuted)
            }
        }
    )
}
