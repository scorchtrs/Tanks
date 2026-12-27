package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.correspondence.DiscordWebhookConfig
import com.example.correspondence.DiscordWebhookManager
import kotlinx.coroutines.launch

@Composable
fun DiscordSettingsDialog(
    onDismiss: () -> Unit,
    onSaved: (DiscordWebhookConfig) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val currentConfig = remember { DiscordWebhookManager.loadConfig(context) }
    var webhookUrl by remember { mutableStateOf(currentConfig.webhookUrl) }
    var enabled by remember { mutableStateOf(currentConfig.enabled) }
    var notifyTurns by remember { mutableStateOf(currentConfig.notifyTurnChanges) }
    var notifyWinners by remember { mutableStateOf(currentConfig.notifyWinners) }
    var includeLocalModes by remember { mutableStateOf(currentConfig.includeLocalModes) }

    var urlVisible by remember { mutableStateOf(false) }
    var isTesting by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    val isUrlValid = remember(webhookUrl) {
        DiscordWebhookManager.isValidWebhookUrl(webhookUrl)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 520.dp)
                .padding(12.dp)
                .testTag("discord_settings_dialog"),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A)),
            border = BorderStroke(1.dp, Color(0xFF5865F2))
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    Icons.Default.NotificationsActive,
                    contentDescription = "Discord Notifications",
                    tint = Color(0xFF5865F2),
                    modifier = Modifier.size(34.dp)
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "DISCORD WEBHOOK",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    letterSpacing = 0.8.sp
                )

                Text(
                    text = "Post turn alerts and match winners to a Discord channel using its webhook URL. Stored only on this device.",
                    fontSize = 12.sp,
                    color = Color(0xFF94A3B8),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)
                )

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = webhookUrl,
                    onValueChange = {
                        webhookUrl = it
                        statusMessage = null
                    },
                    label = { Text("Discord Webhook URL", fontSize = 11.sp) },
                    placeholder = { Text("https://discord.com/api/webhooks/...", fontSize = 11.sp, color = Color(0xFF64748B)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("discord_webhook_url_input"),
                    shape = RoundedCornerShape(10.dp),
                    singleLine = true,
                    isError = webhookUrl.isNotBlank() && !isUrlValid,
                    visualTransformation = if (urlVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    trailingIcon = {
                        IconButton(onClick = { urlVisible = !urlVisible }) {
                            Icon(
                                imageVector = if (urlVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (urlVisible) "Hide URL" else "Show URL",
                                tint = Color(0xFF94A3B8)
                            )
                        }
                    },
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color(0xFF1E293B),
                        unfocusedContainerColor = Color(0xFF1E293B),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        errorContainerColor = Color(0xFF2B141C),
                        errorTextColor = Color.White
                    )
                )

                if (webhookUrl.isNotBlank() && !isUrlValid) {
                    Text(
                        text = "Must be an https://discord.com/api/webhooks/... URL",
                        fontSize = 10.sp,
                        color = Color(0xFFFCA5A5),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp, start = 4.dp)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF131B2E), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    DiscordToggleRow(
                        label = "Enable Discord Alerts",
                        subtitle = "Send embeds when enabled events happen",
                        checked = enabled,
                        onCheckedChange = { enabled = it },
                        testTag = "discord_enabled_switch"
                    )
                    DiscordToggleRow(
                        label = "Turn Notifications",
                        subtitle = "Announce whose turn is up next",
                        checked = notifyTurns,
                        onCheckedChange = { notifyTurns = it },
                        enabled = enabled,
                        testTag = "discord_turns_switch"
                    )
                    DiscordToggleRow(
                        label = "Winner Notifications",
                        subtitle = "Announce round and match winners",
                        checked = notifyWinners,
                        onCheckedChange = { notifyWinners = it },
                        enabled = enabled,
                        testTag = "discord_winners_switch"
                    )
                    DiscordToggleRow(
                        label = "Include Local Games",
                        subtitle = "Also notify VS AI and Pass & Play matches",
                        checked = includeLocalModes,
                        onCheckedChange = { includeLocalModes = it },
                        enabled = enabled,
                        testTag = "discord_local_modes_switch"
                    )
                }

                if (statusMessage != null) {
                    val (ok, msg) = statusMessage!!
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                if (ok) Color(0xFF052E16) else Color(0xFF3B0712),
                                RoundedCornerShape(10.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (ok) Icons.Default.CheckCircle else Icons.Default.Error,
                            contentDescription = if (ok) "Success" else "Error",
                            tint = if (ok) Color(0xFF22C55E) else Color(0xFFEF4444),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = msg,
                            fontSize = 11.sp,
                            color = if (ok) Color(0xFFBBF7D0) else Color(0xFFFECACA)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedButton(
                    onClick = {
                        isTesting = true
                        statusMessage = null
                        scope.launch {
                            val result = DiscordWebhookManager.sendTestNotification(webhookUrl)
                            isTesting = false
                            statusMessage = result.fold(
                                onSuccess = { true to "Test message sent to Discord!" },
                                onFailure = { false to (it.message ?: "Test failed") }
                            )
                        }
                    },
                    enabled = !isTesting && isUrlValid,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("discord_test_button"),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (isUrlValid) Color(0xFF5865F2) else Color(0xFF334155)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF818CF8))
                ) {
                    if (isTesting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = Color(0xFF818CF8),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isTesting) "SENDING..." else "SEND TEST MESSAGE",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (webhookUrl.isNotBlank()) {
                        TextButton(
                            onClick = {
                                webhookUrl = ""
                                enabled = false
                                statusMessage = null
                            }
                        ) {
                            Text("CLEAR", color = Color(0xFFFCA5A5), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("CANCEL", color = Color(0xFFCBD5E1), fontSize = 12.sp)
                    }
                    Button(
                        onClick = {
                            if (enabled && !isUrlValid) {
                                statusMessage = false to "Enter a valid Discord webhook URL before enabling."
                                return@Button
                            }
                            val cfg = DiscordWebhookConfig(
                                webhookUrl = webhookUrl.trim(),
                                enabled = enabled && isUrlValid,
                                notifyTurnChanges = notifyTurns,
                                notifyWinners = notifyWinners,
                                includeLocalModes = includeLocalModes
                            )
                            DiscordWebhookManager.saveConfig(context, cfg)
                            onSaved(cfg)
                            onDismiss()
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF5865F2)),
                        modifier = Modifier.testTag("discord_save_button")
                    ) {
                        Text("SAVE", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun DiscordToggleRow(
    label: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = if (enabled) Color.White else Color(0xFF64748B)
            )
            Text(
                text = subtitle,
                fontSize = 10.sp,
                color = Color(0xFF94A3B8)
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = Color(0xFF5865F2),
                uncheckedThumbColor = Color(0xFF94A3B8),
                uncheckedTrackColor = Color(0xFF1E293B)
            )
        )
    }
}
