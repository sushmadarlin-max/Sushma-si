package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AiModule
import com.example.data.model.SweetVoicePersona
import com.example.ui.components.CoreVisualState
import com.example.ui.components.CyberBackground
import com.example.ui.components.GlassHudCard
import com.example.ui.components.HolographicCore
import com.example.ui.components.SoundWaveVisualizer
import com.example.ui.components.SushmaTopBar
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.ListeningViolet
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SpeakingTeal
import com.example.ui.viewmodel.SushmaViewModel

@Composable
fun VoiceAssistantScreen(
    viewModel: SushmaViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val isListening by viewModel.isListening.collectAsStateWithLifecycle()
    val isThinking by viewModel.isThinking.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
    val amplitude by viewModel.voiceAmplitude.collectAsStateWithLifecycle()
    val partialText by viewModel.voicePartialText.collectAsStateWithLifecycle()
    val lastAiReply by viewModel.lastAiReply.collectAsStateWithLifecycle()
    val voiceError by viewModel.voiceError.collectAsStateWithLifecycle()
    val activeVoiceStatus by viewModel.activeVoiceStatus.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    val micLauncher = rememberLauncherForActivityResult(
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
            else -> micLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val coreState = when {
        isListening -> CoreVisualState.LISTENING
        isThinking -> CoreVisualState.THINKING
        isSpeaking -> CoreVisualState.SPEAKING
        !isOnline -> CoreVisualState.OFFLINE
        else -> CoreVisualState.IDLE
    }

    CyberBackground(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            SushmaTopBar(
                title = "VOICE ASSISTANT",
                subtitle = activeVoiceStatus,
                onBack = onBack
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                HolographicCore(
                    state = coreState,
                    coreSize = 250.dp,
                    amplitude = amplitude,
                    onClick = toggleVoice
                )

                Spacer(modifier = Modifier.height(10.dp))

                SoundWaveVisualizer(
                    active = isListening || isSpeaking || isThinking,
                    amplitude = when {
                        isListening -> amplitude.coerceAtLeast(0.3f)
                        isSpeaking -> 0.8f
                        isThinking -> 0.4f
                        else -> 0.08f
                    },
                    barColor = when {
                        isListening -> ListeningViolet
                        isSpeaking -> SpeakingTeal
                        else -> NeonCyan
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = when {
                        isListening -> "सुन रही हूँ... बोलिए"
                        isThinking -> "विचार कर रही हूँ..."
                        isSpeaking -> "SUSHMA AI बोल रही है"
                        else -> "माइक बटन दबाएँ और बोलें"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )

                if (!voiceError.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = voiceError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = ErrorCrimson,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                GlassHudCard(modifier = Modifier.fillMaxWidth(), glowAccent = isSpeaking || isListening) {
                    Text(
                        text = if (isListening && partialText.isNotBlank()) "YOU SAID" else "SUSHMA AI",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (isListening && partialText.isNotBlank()) partialText else lastAiReply,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Main Activation & Stop Controls
                Row(
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        modifier = Modifier
                            .size(56.dp)
                            .testTag("voice_replay_button"),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                        onClick = { viewModel.speakText(lastAiReply) }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = "Replay reply",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .size(76.dp)
                            .testTag("voice_main_mic_button"),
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
                                contentDescription = "Activate voice assistant",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .size(56.dp)
                            .testTag("voice_stop_button"),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, ErrorCrimson.copy(alpha = 0.5f)),
                        onClick = {
                            viewModel.stopVoiceListening()
                            viewModel.stopSpeaking()
                        }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Stop,
                                contentDescription = "Stop voice",
                                tint = ErrorCrimson
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Sweet Girl Voice Persona Quick Picker
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SweetVoicePersona.entries.forEach { persona ->
                        FilterChip(
                            selected = settings.sweetVoicePersona == persona,
                            onClick = {
                                viewModel.setSweetVoicePersona(persona)
                                viewModel.speakText("नमस्ते! मेरी आवाज़ अब ${persona.labelHi} है।")
                            },
                            label = { Text("${persona.labelHi} (${persona.voiceName})") },
                            modifier = Modifier.testTag("voice_persona_${persona.voiceName.lowercase()}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Speed & Volume Controls
                GlassHudCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Speed, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Voice Speed: ${String.format("%.1fx", settings.speechSpeed)}",
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                    Slider(
                        value = settings.speechSpeed,
                        onValueChange = { viewModel.setSpeechSpeed(it) },
                        valueRange = 0.5f..2.0f,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary
                        )
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Voice Volume: ${(settings.speechVolume * 100).toInt()}%",
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                    Slider(
                        value = settings.speechVolume,
                        onValueChange = { viewModel.setSpeechVolume(it) },
                        valueRange = 0.1f..1.0f,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "EXAMPLE HINDI COMMANDS",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.Start)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "Hello SUSHMA AI",
                        "आज की तारीख बताओ",
                        "मुझे एक कहानी लिखकर दो",
                        "मेरे सवाल का जवाब दो",
                        "मेरे लिए एक ऐप का कोड बनाओ"
                    ).forEach { cmd ->
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            onClick = { viewModel.sendMessage(cmd, AiModule.VOICE, speakReply = true) }
                        ) {
                            Text(
                                text = cmd,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}
