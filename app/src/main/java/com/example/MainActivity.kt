package com.example

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.data.PreferencesStore
import com.example.core.data.configureAppCheck
import com.example.data.model.ThemePreference
import com.example.data.remote.GitHubUpdateService
import com.example.data.remote.TamiraRepository
import com.example.notifications.NotificationHelper
import com.example.ui.NotificationDeepLink
import com.example.ui.TamiraAppShell
import com.example.ui.auth.AuthScreen
import com.example.ui.components.YaddaSplashScreen
import com.example.ui.theme.TamiraTheme
import com.example.ui.viewmodel.TamiraViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {

    private var deepLinkState by mutableStateOf<NotificationDeepLink?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        deepLinkState = parseDeepLink(intent)

        setContent {
            val context = LocalContext.current
            val prefs = remember(context) { PreferencesStore(context.applicationContext) }
            val themePref by prefs.themePreferenceFlow.collectAsStateWithLifecycle(initialValue = ThemePreference.SYSTEM)
            var showLaunchSplash by rememberSaveable { mutableStateOf(true) }

            TamiraTheme(themePreference = themePref) {
                Box(modifier = Modifier.fillMaxSize()) {
                    AppContent(
                        deepLink = deepLinkState,
                        onDeepLinkConsumed = { deepLinkState = null }
                    )

                    if (!showLaunchSplash) {
                        NotificationPermissionGate()
                    }

                    AnimatedVisibility(
                        visible = showLaunchSplash,
                        exit = fadeOut(animationSpec = tween(durationMillis = 280))
                    ) {
                        YaddaSplashScreen(
                            onSplashFinished = { showLaunchSplash = false }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        deepLinkState = parseDeepLink(intent)
    }

    private fun parseDeepLink(intent: Intent?): NotificationDeepLink? {
        if (intent == null) return null
        val category = intent.getStringExtra(NotificationHelper.EXTRA_NAV_CATEGORY).orEmpty()
        val itemId = intent.getStringExtra(NotificationHelper.EXTRA_NAV_ITEM_ID).orEmpty()
        val openUpdate = intent.getBooleanExtra(NotificationHelper.EXTRA_OPEN_UPDATE, false)
        if (category.isBlank() && itemId.isBlank() && !openUpdate) return null
        return NotificationDeepLink(
            category = category,
            itemId = itemId,
            openUpdate = openUpdate,
            token = System.currentTimeMillis()
        )
    }
}

@Composable
private fun NotificationPermissionGate() {
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !NotificationHelper.hasNotificationPermission(context)
        ) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

@Composable
fun AppContent(
    deepLink: NotificationDeepLink?,
    onDeepLinkConsumed: () -> Unit
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val uid = user.uid
        key(uid) {
            val viewModel: TamiraViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val dbId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(dbId)
                        TamiraViewModel(
                            repository = TamiraRepository(db),
                            preferencesStore = PreferencesStore(app),
                            updateService = GitHubUpdateService(),
                            appContext = app,
                            currentUserId = uid
                        )
                    }
                }
            )

            TamiraAppShell(
                viewModel = viewModel,
                deepLink = deepLink,
                onDeepLinkConsumed = onDeepLinkConsumed,
                onSignedOut = { currentUser = null }
            )
        }
    }
}
