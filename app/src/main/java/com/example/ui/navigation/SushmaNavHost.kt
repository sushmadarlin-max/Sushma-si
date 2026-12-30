package com.example.ui.navigation

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.model.AiModule
import com.example.ui.screens.AiToolsScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.NotesScreen
import com.example.ui.screens.PrivacyScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.RemindersScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ToolWorkspaceScreen
import com.example.ui.screens.VoiceAssistantScreen
import com.example.ui.theme.ErrorCrimson
import com.example.ui.viewmodel.PendingDeviceAction
import com.example.ui.viewmodel.SushmaViewModel
import com.example.ui.viewmodel.ToolsViewModel

private data class NavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val primaryTabs = listOf(
    NavTab(Routes.HOME, "Home", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    NavTab(Routes.CHAT, "Chat", Icons.AutoMirrored.Filled.Chat, Icons.AutoMirrored.Outlined.Chat, "nav_chat"),
    NavTab(Routes.VOICE, "Voice", Icons.Filled.Mic, Icons.Outlined.Mic, "nav_voice"),
    NavTab(Routes.TOOLS, "Tools", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_tools"),
    NavTab(Routes.HISTORY, "History", Icons.Filled.History, Icons.Outlined.History, "nav_history")
)

@Composable
fun AuthenticatedSushmaShell(
    uid: String,
    onDarkModeChanged: (Boolean) -> Unit,
    onSignedOut: () -> Unit
) {
    val app = LocalContext.current.applicationContext as Application
    val sushmaViewModel: SushmaViewModel = viewModel(
        key = "sushma_$uid",
        factory = viewModelFactory {
            initializer { SushmaViewModel(app, uid) }
        }
    )
    val toolsViewModel: ToolsViewModel = viewModel(
        key = "tools_$uid",
        factory = viewModelFactory {
            initializer { ToolsViewModel(sushmaViewModel.geminiService) }
        }
    )

    val settings by sushmaViewModel.settings.collectAsStateWithLifecycle()
    val statusMessage by sushmaViewModel.statusMessage.collectAsStateWithLifecycle()
    val errorMessage by sushmaViewModel.errorMessage.collectAsStateWithLifecycle()
    val pendingAction by sushmaViewModel.pendingAction.collectAsStateWithLifecycle()

    LaunchedEffect(settings.darkMode) {
        onDarkModeChanged(settings.darkMode)
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusMessage) {
        statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            sushmaViewModel.clearStatus()
        }
    }
    LaunchedEffect(errorMessage) {
        errorMessage?.let {
            snackbarHostState.showSnackbar(it)
            sushmaViewModel.clearError()
        }
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: Routes.HOME
    val showTabChrome = currentRoute in primaryTabs.map { it.route }

    val navigateToTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(Routes.HOME) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = if (data.visuals.message.startsWith("Error", ignoreCase = true)) {
                            ErrorCrimson
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        },
                        contentColor = MaterialTheme.colorScheme.onBackground
                    )
                }
            },
            bottomBar = {
                if (showTabChrome && !useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                        contentColor = MaterialTheme.colorScheme.primary
                    ) {
                        primaryTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag(tab.testTag),
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showTabChrome && useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets(0, 0, 0, 0))
                    ) {
                        primaryTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    NavHost(
                        navController = navController,
                        startDestination = Routes.HOME
                    ) {
                        composable(Routes.HOME) {
                            HomeDashboardScreen(
                                viewModel = sushmaViewModel,
                                onOpenChat = { navigateToTab(Routes.CHAT) },
                                onOpenVoice = { navigateToTab(Routes.VOICE) },
                                onOpenTools = { navigateToTab(Routes.TOOLS) },
                                onOpenNotes = { navController.navigate(Routes.NOTES) },
                                onOpenReminders = { navController.navigate(Routes.REMINDERS) },
                                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                                onOpenProfile = { navController.navigate(Routes.PROFILE) }
                            )
                        }
                        composable(Routes.CHAT) {
                            ChatScreen(
                                viewModel = sushmaViewModel,
                                onBack = { navigateToTab(Routes.HOME) }
                            )
                        }
                        composable(Routes.VOICE) {
                            VoiceAssistantScreen(
                                viewModel = sushmaViewModel,
                                onBack = { navigateToTab(Routes.HOME) }
                            )
                        }
                        composable(Routes.TOOLS) {
                            AiToolsScreen(
                                viewModel = sushmaViewModel,
                                onBack = { navigateToTab(Routes.HOME) },
                                onOpenChat = { navigateToTab(Routes.CHAT) },
                                onOpenVoice = { navigateToTab(Routes.VOICE) },
                                onOpenNotes = { navController.navigate(Routes.NOTES) },
                                onOpenReminders = { navController.navigate(Routes.REMINDERS) },
                                onOpenModuleWorkspace = { mod ->
                                    navController.navigate(Routes.toolWorkspace(mod.name))
                                }
                            )
                        }
                        composable(
                            route = Routes.TOOL_WORKSPACE,
                            arguments = listOf(navArgument("moduleName") { type = NavType.StringType })
                        ) { entry ->
                            val mod = AiModule.fromName(entry.arguments?.getString("moduleName"))
                            ToolWorkspaceScreen(
                                module = mod,
                                sushmaViewModel = sushmaViewModel,
                                toolsViewModel = toolsViewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable(Routes.NOTES) {
                            NotesScreen(
                                viewModel = sushmaViewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable(Routes.REMINDERS) {
                            RemindersScreen(
                                viewModel = sushmaViewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable(Routes.HISTORY) {
                            HistoryScreen(
                                viewModel = sushmaViewModel,
                                onBack = { navigateToTab(Routes.HOME) }
                            )
                        }
                        composable(Routes.SETTINGS) {
                            SettingsScreen(
                                viewModel = sushmaViewModel,
                                onBack = { navController.popBackStack() },
                                onOpenPrivacy = { navController.navigate(Routes.PRIVACY) }
                            )
                        }
                        composable(Routes.PROFILE) {
                            ProfileScreen(
                                viewModel = sushmaViewModel,
                                onBack = { navController.popBackStack() },
                                onSignedOut = onSignedOut
                            )
                        }
                        composable(Routes.PRIVACY) {
                            PrivacyScreen(
                                viewModel = sushmaViewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    }

    // Confirmation Dialog for Sensitive Smart Phone Actions
    pendingAction?.let { action ->
        val (title, description) = when (action) {
            is PendingDeviceAction.OpenApp -> "Open ${action.label}?" to "SUSHMA AI will launch ${action.label} on your device."
            is PendingDeviceAction.OpenWebsite -> "Open Website?" to "Open ${action.url} in your browser."
            is PendingDeviceAction.WebSearch -> "Search the Web?" to "Search Google for \"${action.query}\"."
            is PendingDeviceAction.DraftSms -> "Create SMS Draft?" to "Open your messaging app with the prepared draft message."
            is PendingDeviceAction.OpenSetting -> "Open ${action.label}?" to "Open the official Android settings screen for ${action.label}."
            is PendingDeviceAction.CalendarEvent -> "Add Calendar Event?" to "Open Calendar with \"${action.title}\" pre-filled."
        }
        AlertDialog(
            onDismissRequest = { sushmaViewModel.dismissPendingAction() },
            title = { Text(title) },
            text = { Text(description) },
            confirmButton = {
                Button(
                    onClick = { sushmaViewModel.confirmPendingAction() },
                    modifier = Modifier.testTag("confirm_device_action_button")
                ) {
                    Text("Confirm")
                }
            },
            dismissButton = {
                TextButton(onClick = { sushmaViewModel.dismissPendingAction() }) {
                    Text("Cancel")
                }
            }
        )
    }
}
