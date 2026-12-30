package com.example.ui.screens

import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AlarmAdd
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.ImageSearch
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NoteAlt
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AiModule
import com.example.data.model.NoteCategory
import com.example.data.model.UiState
import com.example.service.SmartPhoneActions
import com.example.ui.components.CyberBackground
import com.example.ui.components.GlassHudCard
import com.example.ui.components.SushmaTopBar
import com.example.ui.theme.ErrorCrimson
import com.example.ui.viewmodel.PendingDeviceAction
import com.example.ui.viewmodel.SushmaViewModel
import com.example.ui.viewmodel.ToolsViewModel

private data class ToolCardEntry(
    val id: String,
    val title: String,
    val titleHi: String,
    val subtitle: String,
    val icon: ImageVector,
    val module: AiModule? = null,
    val isNotes: Boolean = false,
    val isReminders: Boolean = false
)

@Composable
fun AiToolsScreen(
    viewModel: SushmaViewModel,
    onBack: () -> Unit,
    onOpenChat: () -> Unit,
    onOpenVoice: () -> Unit,
    onOpenNotes: () -> Unit,
    onOpenReminders: () -> Unit,
    onOpenModuleWorkspace: (AiModule) -> Unit
) {
    val context = LocalContext.current
    val installedApps = remember(context) { SmartPhoneActions.listLaunchableApps(context).take(8) }

    val toolEntries = remember {
        listOf(
            ToolCardEntry("chat", "AI Chat", "एआई चैट", "Multi-turn assistant", Icons.AutoMirrored.Filled.Chat, module = AiModule.CHAT),
            ToolCardEntry("voice", "Voice Assistant", "वॉइस असिस्टेंट", "Female Hindi TTS", Icons.Default.Mic, module = AiModule.VOICE),
            ToolCardEntry("vision", "Image Analysis", "इमेज विश्लेषण", "Understand photos", Icons.Default.ImageSearch, module = AiModule.VISION),
            ToolCardEntry("writing", "Writing Studio", "लेखन सहायक", "Emails & stories", Icons.Default.EditNote, module = AiModule.WRITING),
            ToolCardEntry("coding", "Coding Helper", "कोडिंग सहायक", "Write & debug code", Icons.Default.Code, module = AiModule.CODING),
            ToolCardEntry("translate", "Translation", "अनुवाद", "Hindi ↔ English", Icons.Default.Translate, module = AiModule.TRANSLATE),
            ToolCardEntry("study", "Study Tutor", "अध्ययन सहायक", "Explain & quiz", Icons.Default.School, module = AiModule.STUDY),
            ToolCardEntry("search", "Smart Search", "सर्च सहायक", "Research topics", Icons.Default.Search, module = AiModule.SEARCH),
            ToolCardEntry("notes", "Notes Manager", "नोट्स", "Offline + Cloud", Icons.Default.NoteAlt, isNotes = true),
            ToolCardEntry("reminders", "Reminders", "रिमाइंडर", "Alerts & alarms", Icons.Default.AlarmAdd, isReminders = true),
            ToolCardEntry("docs", "Doc Assistant", "डॉक्यूमेंट", "Summarize & plan", Icons.Default.Description, module = AiModule.DOCS),
            ToolCardEntry("builder", "App Builder", "ऐप बिल्डर", "Plan mobile apps", Icons.Default.Build, module = AiModule.APP_BUILDER)
        )
    }

    CyberBackground(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            SushmaTopBar(
                title = "AI TOOLS",
                subtitle = "12 Intelligent Modules & Smart Phone Actions",
                onBack = onBack
            )

            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 156.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(toolEntries, key = { it.id }) { entry ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tool_card_${entry.id}"),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.82f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)),
                        onClick = {
                            when {
                                entry.isNotes -> onOpenNotes()
                                entry.isReminders -> onOpenReminders()
                                entry.module == AiModule.CHAT -> onOpenChat()
                                entry.module == AiModule.VOICE -> onOpenVoice()
                                entry.module != null -> onOpenModuleWorkspace(entry.module)
                            }
                        }
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Surface(
                                modifier = Modifier.size(40.dp),
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = entry.icon,
                                        contentDescription = entry.title,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = entry.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = entry.titleHi,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = entry.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Smart Phone Actions Dock
            GlassHudCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Text(
                    text = "SMART PHONE ACTIONS (CONFIRMED)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SmartActionChip("Wi-Fi", Icons.Default.Wifi) {
                        viewModel.requestDeviceAction(PendingDeviceAction.OpenSetting("Wi-Fi Settings", Settings.ACTION_WIFI_SETTINGS))
                    }
                    SmartActionChip("SMS Draft", Icons.Default.Sms) {
                        viewModel.requestDeviceAction(PendingDeviceAction.DraftSms("", "नमस्ते!"))
                    }
                    SmartActionChip("Web Search", Icons.Default.Search) {
                        viewModel.requestDeviceAction(PendingDeviceAction.WebSearch("Sushma AI Android"))
                    }
                    SmartActionChip("Settings", Icons.Default.Apps) {
                        viewModel.requestDeviceAction(PendingDeviceAction.OpenSetting("Device Settings", Settings.ACTION_SETTINGS))
                    }
                    installedApps.take(4).forEach { appInfo ->
                        SmartActionChip(appInfo.label.take(12), Icons.Default.Apps) {
                            viewModel.requestDeviceAction(PendingDeviceAction.OpenApp(appInfo.label, appInfo.packageName))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SmartActionChip(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.background.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onBackground)
        }
    }
}

@Composable
fun ToolWorkspaceScreen(
    module: AiModule,
    sushmaViewModel: SushmaViewModel,
    toolsViewModel: ToolsViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val settings by sushmaViewModel.settings.collectAsStateWithLifecycle()
    val memories by sushmaViewModel.memories.collectAsStateWithLifecycle()
    val isOnline by sushmaViewModel.isOnline.collectAsStateWithLifecycle()
    val resultState by toolsViewModel.resultState.collectAsStateWithLifecycle()
    val selectedBitmap by toolsViewModel.selectedBitmap.collectAsStateWithLifecycle()

    var prompt by remember { mutableStateOf("") }

    LaunchedEffect(module) {
        toolsViewModel.reset()
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            toolsViewModel.loadImageFromUri(context, uri)
        }
    }

    CyberBackground(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            SushmaTopBar(
                title = module.title.uppercase(),
                subtitle = module.titleHi,
                onBack = onBack
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = module.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (module == AiModule.VISION) {
                    GlassHudCard(modifier = Modifier.fillMaxWidth()) {
                        if (selectedBitmap != null) {
                            Image(
                                bitmap = selectedBitmap!!.asImageBitmap(),
                                contentDescription = "Selected image for AI analysis",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(210.dp)
                                    .clip(RoundedCornerShape(14.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier.weight(1f).testTag("pick_image_button")
                            ) {
                                Icon(Icons.Default.ImageSearch, null, Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (selectedBitmap == null) "Pick Photo" else "Change Photo")
                            }
                            if (selectedBitmap != null) {
                                OutlinedButton(onClick = { toolsViewModel.clearImage() }) {
                                    Text("Clear")
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    label = { Text(module.promptHint) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .testTag("tool_prompt_input"),
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                    )
                )

                Button(
                    onClick = {
                        toolsViewModel.runTool(
                            module = module,
                            prompt = prompt,
                            language = settings.language,
                            memories = memories,
                            memoryEnabled = settings.memoryEnabled,
                            isOnline = isOnline
                        )
                    },
                    enabled = resultState !is UiState.Loading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("tool_generate_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.AutoAwesome, null, Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Generate with SUSHMA AI")
                }

                when (val state = resultState) {
                    is UiState.Idle -> Unit
                    is UiState.Loading -> {
                        GlassHudCard(modifier = Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(12.dp))
                                Text("Gemini AI analyzing request...", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                    is UiState.Streaming -> {
                        GlassHudCard(modifier = Modifier.fillMaxWidth(), glowAccent = true) {
                            Text("STREAMING OUTPUT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(state.partialText, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                    is UiState.Success -> {
                        GlassHudCard(modifier = Modifier.fillMaxWidth(), glowAccent = true) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("SUSHMA AI RESULT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                Row {
                                    IconButton(onClick = { sushmaViewModel.speakText(state.data) }) {
                                        Icon(Icons.AutoMirrored.Filled.VolumeUp, "Speak", tint = MaterialTheme.colorScheme.primary)
                                    }
                                    IconButton(onClick = { clipboard.setText(AnnotatedString(state.data)) }) {
                                        Icon(Icons.Default.ContentCopy, "Copy")
                                    }
                                    IconButton(onClick = {
                                        sushmaViewModel.saveNote(
                                            title = "${module.title}: ${prompt.take(28)}",
                                            content = state.data,
                                            category = NoteCategory.STUDY
                                        )
                                    }) {
                                        Icon(Icons.Default.BookmarkAdd, "Save note")
                                    }
                                    IconButton(onClick = { SmartPhoneActions.shareText(context, state.data) }) {
                                        Icon(Icons.Default.Share, "Share")
                                    }
                                }
                            }
                            Text(
                                text = state.data,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                    is UiState.Error -> {
                        GlassHudCard(
                            modifier = Modifier.fillMaxWidth(),
                            borderColor = ErrorCrimson
                        ) {
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = ErrorCrimson
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}
