package com.example.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun UsernamePromptDialog(
    initialUsername: String,
    allowDismiss: Boolean,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var usernameInput by remember(initialUsername) { mutableStateOf(initialUsername) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = {
            if (allowDismiss) onDismiss()
        },
        title = {
            Text(
                text = if (initialUsername.isBlank()) "Enter Correspondence Username" else "Change Username",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column {
                Text(
                    text = "Enter the username you want to use in correspondence games. No password is required yet — passwords will be added later.",
                    fontSize = 11.sp,
                    color = Color(0xFF94A3B8)
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = usernameInput,
                    onValueChange = {
                        usernameInput = it.take(24)
                        if (errorText != null) errorText = null
                    },
                    label = { Text("Username") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("correspondence_username_input"),
                    shape = RoundedCornerShape(10.dp),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color(0xFF1E293B),
                        unfocusedContainerColor = Color(0xFF1E293B),
                        focusedTextColor = Color(0xFF00E5FF),
                        unfocusedTextColor = Color(0xFF00E5FF)
                    )
                )
                if (errorText != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = errorText!!,
                        fontSize = 11.sp,
                        color = Color(0xFFF87171),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = usernameInput.trim()
                    if (trimmed.isBlank()) {
                        errorText = "Please enter a username."
                    } else {
                        onSave(trimmed)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                modifier = Modifier.testTag("save_username_button")
            ) {
                Text("CONTINUE", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = if (allowDismiss) {
            {
                OutlinedButton(onClick = onDismiss) {
                    Text("CANCEL", color = Color(0xFF94A3B8))
                }
            }
        } else null,
        containerColor = Color(0xFF0F172A),
        textContentColor = Color.White,
        titleContentColor = Color.White
    )
}
