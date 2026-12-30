package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.data.model.AppLanguage
import com.example.data.model.SweetVoicePersona
import com.example.data.remote.appCheckConfiguredStatus
import com.example.ui.components.CyberBackground
import com.example.ui.components.GlassHudCard
import com.example.ui.components.OnlineStatusBadge
import com.example.ui.components.SushmaTopBar
import com.example.ui.theme.ErrorCrimson
import com.example.ui.viewmodel.SushmaViewModel

@Composable
fun SettingsScreen(
    viewModel: SushmaViewModel,
    onBack: () -> Unit,
    onOpenPrivacy: () -> Unit
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val voices by viewModel.availableVoices.collectAsStateWithLifecycle()
    val activeVoiceStatus by viewModel.activeVoiceStatus.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    var showClearConfirm by remember { mutableStateOf(false) }

    CyberBackground(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            SushmaTopBar(
                title = "SETTINGS",
                subtitle = "Voice, Language, Memory & System",
                onBack = onBack
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Language Card
                GlassHudCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Language, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Primary Language / भाषा", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = settings.language == lang,
                                onClick = { viewModel.setLanguage(lang) },
                                label = { Text(lang.nativeLabel) },
                                modifier = Modifier.testTag("settings_lang_${lang.code}")
                            )
                        }
                    }
                }

                // Voice Card
                GlassHudCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.RecordVoiceOver, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Sweet Girl Voice / प्यारी आवाज़", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = activeVoiceStatus,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("HD Sweet AI Voice (Gemini TTS)", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Natural cute girl Hindi voice online; auto-fallback offline.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.useCloudAiVoice,
                            onCheckedChange = { viewModel.setUseCloudAiVoice(it) },
                            modifier = Modifier.testTag("settings_cloud_voice_switch")
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Voice Style / आवाज़ चुनें", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SweetVoicePersona.entries.forEach { persona ->
                            FilterChip(
                                selected = settings.sweetVoicePersona == persona,
                                onClick = { viewModel.setSweetVoicePersona(persona) },
                                label = { Text("${persona.labelHi} (${persona.voiceName})") },
                                modifier = Modifier.testTag("settings_persona_${persona.voiceName.lowercase()}")
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    if (voices.isNotEmpty()) {
                        Text("Offline Device Voice Fallback", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = settings.selectedVoiceName.isBlank(),
                                onClick = { viewModel.setSelectedVoiceName("") },
                                label = { Text("Auto (Hindi Female)") }
                            )
                            voices.take(8).forEach { v ->
                                FilterChip(
                                    selected = settings.selectedVoiceName == v.name,
                                    onClick = { viewModel.setSelectedVoiceName(v.name) },
                                    label = { Text(v.displayLabel) }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    Text("Speech Speed: ${String.format("%.1fx", settings.speechSpeed)}", style = MaterialTheme.typography.titleSmall)
                    Slider(
                        value = settings.speechSpeed,
                        onValueChange = { viewModel.setSpeechSpeed(it) },
                        valueRange = 0.5f..2.0f
                    )
                    Text("Voice Volume: ${(settings.speechVolume * 100).toInt()}%", style = MaterialTheme.typography.titleSmall)
                    Slider(
                        value = settings.speechVolume,
                        onValueChange = { viewModel.setSpeechVolume(it) },
                        valueRange = 0.1f..1.0f
                    )
                    OutlinedButton(
                        onClick = {
                            viewModel.speakText("नमस्ते! मैं सुषमा हूँ। बताओ ना, आज मैं तुम्हारी क्या मदद करूँ? तुम्हारी हर बात मेरे लिए बहुत खास है!")
                        },
                        modifier = Modifier.fillMaxWidth().testTag("settings_test_voice_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, null, Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("प्यारी आवाज़ सुनें / Test Sweet Voice")
                    }
                }

                // Toggles Card
                GlassHudCard(modifier = Modifier.fillMaxWidth()) {
                    SettingToggleRow("Dark Mode (JARVIS HUD)", Icons.Default.DarkMode, settings.darkMode) {
                        viewModel.setDarkMode(it)
                    }
                    SettingToggleRow("Reminder Notifications", Icons.Default.Notifications, settings.notificationsEnabled) {
                        viewModel.setNotificationsEnabled(it)
                    }
                    SettingToggleRow("Assistant Memory Context", Icons.Default.Memory, settings.memoryEnabled) {
                        viewModel.setMemoryEnabled(it)
                    }
                }

                // API & System Status
                GlassHudCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("SYSTEM & AI STATUS", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        OnlineStatusBadge(isOnline = isOnline)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("AI Engine: Firebase AI Logic (Gemini 4 Hydrogen / 3.5 Flash-Lite fallback)", style = MaterialTheme.typography.bodySmall)
                    Text("App Check: $appCheckConfiguredStatus", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Cloud Sync: Cloud Firestore + Offline Room DB", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Version: ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                // Privacy & Clear History
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenPrivacy() }
                        .testTag("settings_privacy_row"),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.8f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Shield, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Privacy & Data Controls", style = MaterialTheme.typography.titleSmall)
                            Text("Permissions, memory & account data", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                OutlinedButton(
                    onClick = { showClearConfirm = true },
                    modifier = Modifier.fillMaxWidth().testTag("settings_clear_history_button"),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ErrorCrimson),
                    border = BorderStroke(1.dp, ErrorCrimson.copy(alpha = 0.6f))
                ) {
                    Icon(Icons.Default.DeleteForever, null, Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Clear Conversation History")
                }

                GlassHudCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Info, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("About SUSHMA AI", style = MaterialTheme.typography.titleSmall)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Private personal AI assistant designed for Hindi, English & Hinglish conversations, natural voice interaction, smart device actions, notes, and reminders.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Clear history?") },
            text = { Text("All saved chat history will be permanently removed.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearAllHistory()
                        showClearConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorCrimson)
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(icon, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.width(12.dp))
            Text(title, style = MaterialTheme.typography.titleSmall)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
