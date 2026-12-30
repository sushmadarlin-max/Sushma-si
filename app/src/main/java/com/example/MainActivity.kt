package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalContext
import com.example.data.local.PreferencesManager
import com.example.data.remote.configureAppCheck
import com.example.ui.navigation.AuthenticatedSushmaShell
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.WelcomeScreen
import com.example.ui.theme.SushmaAITheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent BEFORE Compose UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)

        // STEP 2: Enable edge-to-edge full-bleed display with dark bar styling on frame 0
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        setContent {
            var isDarkTheme by remember { mutableStateOf(true) }
            SushmaAITheme(darkTheme = isDarkTheme) {
                SushmaRootApp(
                    onDarkModeChanged = { isDarkTheme = it }
                )
            }
        }
    }
}

@Composable
private fun SushmaRootApp(
    onDarkModeChanged: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember(context) { PreferencesManager(context.applicationContext) }

    var showSplash by remember { mutableStateOf(true) }
    var currentUser by remember { mutableStateOf<FirebaseUser?>(null) }

    // Defer FirebaseAuth disk/Binder initialization until after the initial frame renders
    LaunchedEffect(Unit) {
        withFrameNanos { }
        val auth = Firebase.auth
        currentUser = auth.currentUser
        val listener = FirebaseAuth.AuthStateListener { updatedAuth ->
            currentUser = updatedAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        try {
            awaitCancellation()
        } finally {
            auth.removeAuthStateListener(listener)
        }
    }

    when {
        showSplash -> {
            SplashScreen(
                onAuthenticated = {
                    currentUser = Firebase.auth.currentUser
                    showSplash = false
                },
                onUnauthenticated = {
                    showSplash = false
                }
            )
        }
        currentUser == null -> {
            WelcomeScreen(
                onAuthSuccess = { chosenLanguage ->
                    scope.launch {
                        prefs.setLanguage(chosenLanguage)
                        prefs.setOnboardingCompleted(true)
                    }
                    currentUser = Firebase.auth.currentUser
                }
            )
        }
        else -> {
            val uid = currentUser!!.uid
            key(uid) {
                AuthenticatedSushmaShell(
                    uid = uid,
                    onDarkModeChanged = onDarkModeChanged,
                    onSignedOut = {
                        currentUser = null
                    }
                )
            }
        }
    }
}
