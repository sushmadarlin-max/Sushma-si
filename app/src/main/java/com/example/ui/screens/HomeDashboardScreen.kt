package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.NoteAlt
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.AiModule
import com.example.ui.components.CoreVisualState
import com.example.ui.components.CyberBackground
import com.example.ui.components.GlassHudCard
import com.example.ui.components.HolographicCore
import com.example.ui.components.OnlineStatusBadge
import com.example.ui.components.SoundWaveVisualizer
import com.example.ui.theme.ListeningViolet
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.OfflineAmber
import com.example.ui.theme.SpeakingTeal
import com.example.ui.viewmodel.SushmaViewModel
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeDashboardScreen(
    viewModel: SushmaViewModel,
    onOpenChat: () -> Unit,
    onOpenVoice: () -> Unit,
    onOpenTools: () -> Unit,
    onOpenNotes: () -> Unit,
    onOpenReminders: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenProfile: () -> Unit
) {
    val context = LocalContext.current
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val isListening by viewModel.isListening.collectAsStateWithLifecycle()
    val isThinking by viewModel.isThinking.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
    val amplitude by viewModel.voiceAmplitude.collectAsStateWithLifecycle()
    val partialText by viewModel.voicePartialText.collectAsStateWithLifecycle()
    val lastAiReply by viewModel.lastAiReply.collectAsStateWithLifecycle()
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val reminders by viewModel.reminders.collectAsStateWithLifecycle()

    var quickInput by remember { mutableStateOf("") }
    var currentDateTime by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        val fmt = SimpleDateFormat("EEE, dd MMM yyyy  •  hh:mm a", Locale.getDefault())
        while (true) {
            currentDateTime = fmt.format(Date())
            delay(15_000L)
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.startVoiceCommand(speakReply = true)
    }

    val toggleVoice = {
        when {
            isSpeaking -> viewModel.stopSpeaking()
            isListening -> viewModel.stopVoiceListening()
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED ->
                viewModel.startVoiceCommand(speakReply = true)
            else -> micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val coreState = when {
        isListening -> CoreVisualState.LISTENING
        isThinking -> CoreVisualState.THINKING
        isSpeaking -> CoreVisualState.SPEAKING
        !isOnline -> CoreVisualState.OFFLINE
        else -> CoreVisualState.IDLE
    }

    val coreStatusText = when (coreState) {
        CoreVisualState.LISTENING -> "LISTENING... / सुन रही हूँ"
        CoreVisualState.THINKING -> "THINKING... / सोच रही हूँ"
        CoreVisualState.SPEAKING -> "SPEAKING... / बोल रही हूँ"
        CoreVisualState.OFFLINE -> "OFFLINE MODE ACTIVE"
        CoreVisualState.IDLE -> "READY • TAP CORE TO SPEAK"
    }

    val pendingReminderCount = remember(reminders) { reminders.count { !it.completed } }

    CyberBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .widthIn(max = 640.dp)
                .align(Alignment.TopCenter),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top HUD Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clickable { onOpenProfile() }
                        .testTag("home_logo_thumbnail"),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(R.drawable.user_logo_thumbnail),
                        contentDescription = "Sushma AI logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape)
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "SUSHMA AI",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.CalendarToday,
                            contentDescription = null,
                            modifier = Modifier.size(12.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = currentDateTime,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                OnlineStatusBadge(isOnline = isOnline)
                IconButton(
                    onClick = onOpenProfile,
                    modifier = Modifier.testTag("home_profile_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = "Profile",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("home_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "Settings",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!isOnline) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = OfflineAmber.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, OfflineAmber.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Offline Mode • Saved notes, history & local reminders work without internet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = OfflineAmber,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Central Hologram Sphere
            HolographicCore(
                state = coreState,
                coreSize = 236.dp,
                amplitude = amplitude,
                onClick = toggleVoice,
                modifier = Modifier.testTag("holographic_core_button")
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = coreStatusText,
                style = MaterialTheme.typography.labelMedium,
                color = when (coreState) {
                    CoreVisualState.LISTENING -> ListeningViolet
                    CoreVisualState.SPEAKING -> SpeakingTeal
                    CoreVisualState.OFFLINE -> OfflineAmber
                    else -> NeonCyan
                }
            )

            if (isListening || isSpeaking) {
                Spacer(modifier = Modifier.height(8.dp))
                SoundWaveVisualizer(
                    active = true,
                    amplitude = if (isListening) amplitude.coerceAtLeast(0.35f) else 0.72f,
                    barColor = if (isListening) ListeningViolet else SpeakingTeal,
                    modifier = Modifier
                        .fillMaxWidth(0.7f)
                        .height(32.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Live AI Reply / Transcript Card
            GlassHudCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenChat() },
                glowAccent = isThinking || isSpeaking
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isListening && partialText.isNotBlank()) "LIVE TRANSCRIPT" else "SUSHMA RESPONSE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Tap to open chat →",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (isListening && partialText.isNotBlank()) partialText else lastAiReply,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Text & Mic Quick Command Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = quickInput,
                    onValueChange = { quickInput = it },
                    placeholder = {
                        Text(
                            "SUSHMA AI से पूछें...",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_quick_input"),
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (quickInput.isNotBlank()) {
                                viewModel.sendMessage(quickInput, AiModule.CHAT, speakReply = true)
                                quickInput = ""
                                onOpenChat()
                            }
                        }
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f),
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.5f)
                    )
                )

                Surface(
                    modifier = Modifier
                        .size(52.dp)
                        .testTag("home_mic_button"),
                    shape = CircleShape,
                    color = when {
                        isListening -> ListeningViolet
                        isSpeaking -> SpeakingTeal
                        else -> MaterialTheme.colorScheme.primary
                    },
                    onClick = toggleVoice
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = when {
                                isSpeaking -> Icons.Default.Stop
                                isListening -> Icons.Default.MicOff
                                else -> Icons.Default.Mic
                            },
                            contentDescription = "Voice Assistant",
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }

                if (quickInput.isNotBlank()) {
                    Surface(
                        modifier = Modifier
                            .size(52.dp)
                            .testTag("home_send_button"),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondary,
                        onClick = {
                            viewModel.sendMessage(quickInput, AiModule.CHAT, speakReply = false)
                            quickInput = ""
                            onOpenChat()
                        }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send prompt",
                                tint = MaterialTheme.colorScheme.onSecondary
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Quick Command Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val quickCommands = listOf(
                    "आज की तारीख बताओ",
                    "Hello SUSHMA AI",
                    "मुझे एक कहानी लिखकर दो",
                    "Open Wi-Fi",
                    "मेरे लिए एक ऐप का कोड बनाओ"
                )
                quickCommands.forEach { cmd ->
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        onClick = {
                            viewModel.sendMessage(cmd, AiModule.CHAT, speakReply = true)
                            onOpenChat()
                        }
                    ) {
                        Text(
                            text = cmd,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Quick Module Tiles Grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DashboardQuickTile(
                    title = "Voice Mode",
                    subtitle = "Hindi Female TTS",
                    icon = Icons.Default.GraphicEq,
                    modifier = Modifier.weight(1f).testTag("tile_voice"),
                    onClick = onOpenVoice
                )
                DashboardQuickTile(
                    title = "AI Tools",
                    subtitle = "12 Smart Modules",
                    icon = Icons.Default.AutoAwesome,
                    modifier = Modifier.weight(1f).testTag("tile_tools"),
                    onClick = onOpenTools
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DashboardQuickTile(
                    title = "Notes",
                    subtitle = "${notes.size} saved",
                    icon = Icons.Default.NoteAlt,
                    modifier = Modifier.weight(1f).testTag("tile_notes"),
                    onClick = onOpenNotes
                )
                DashboardQuickTile(
                    title = "Reminders",
                    subtitle = "$pendingReminderCount pending",
                    icon = Icons.Default.NotificationsActive,
                    modifier = Modifier.weight(1f).testTag("tile_reminders"),
                    onClick = onOpenReminders
                )
            }

            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}

@Composable
private fun DashboardQuickTile(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.8f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(40.dp),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
