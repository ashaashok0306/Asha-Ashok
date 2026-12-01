package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.local.ApniSawariDatabase
import com.example.data.local.PreferencesManager
import com.example.data.local.UserPreferences
import com.example.data.remote.ApniSawariMessagingService
import com.example.data.remote.AppCheckInitializer
import com.example.data.remote.GoogleAuthHelper
import com.example.data.remote.GoogleSignInOutcome
import com.example.model.AppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.i18n.stringsFor
import com.example.ui.navigation.ApniSawariNavigation
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.ApniSawariTheme
import com.example.ui.viewmodel.ApniSawariUiState
import com.example.ui.viewmodel.ApniSawariViewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        AppCheckInitializer.configureAppCheck(applicationContext, intent)
        ApniSawariMessagingService.ensureRideNotificationChannel(applicationContext)

        val prefsManager = PreferencesManager(applicationContext)
        val localDb = ApniSawariDatabase.getInstance(applicationContext)
        val auth = FirebaseAuth.getInstance()
        val databaseId = applicationContext.getString(R.string.firestore_database_id)

        setContent {
            val scope = rememberCoroutineScope()
            val prefs by prefsManager.preferencesFlow.collectAsStateWithLifecycle(initialValue = UserPreferences())
            val authUser by remember(auth) {
                GoogleAuthHelper.authStateFlow(auth)
            }.collectAsStateWithLifecycle(initialValue = auth.currentUser)

            var showSplash by remember { mutableStateOf(true) }
            var isSigningIn by remember { mutableStateOf(false) }
            var authError by remember { mutableStateOf<String?>(null) }

            val isUrdu = prefs.language == AppLanguage.URDU
            val strings = remember(isUrdu) { stringsFor(prefs.language) }
            val layoutDirection = if (isUrdu) LayoutDirection.Rtl else LayoutDirection.Ltr

            LaunchedEffect(Unit) {
                delay(1400L)
                showSplash = false
            }

            // Attempt silent Google Credential Manager sign-in once when unauthenticated
            LaunchedEffect(authUser) {
                if (authUser == null) {
                    GoogleAuthHelper.attemptAutoSignIn(this@MainActivity, auth)
                }
            }

            if (authUser == null) {
                CompositionLocalProvider(
                    LocalLayoutDirection provides layoutDirection,
                    LocalAppStrings provides strings
                ) {
                    ApniSawariTheme(
                        darkTheme = prefs.darkTheme,
                        isUrdu = isUrdu,
                        largeText = prefs.largeSimpleMode
                    ) {
                        if (showSplash) {
                            SplashScreen(
                                onSkip = { showSplash = false },
                                onSecretOwnerAccess = { showSplash = false }
                            )
                        } else {
                            AuthScreen(
                                selectedLanguage = prefs.language,
                                isSigningIn = isSigningIn,
                                errorMessage = authError,
                                onClearError = { authError = null },
                                onSelectLanguage = { lang ->
                                    scope.launch { prefsManager.setLanguage(lang) }
                                },
                                onGoogleSignInClick = {
                                    if (!isSigningIn) {
                                        isSigningIn = true
                                        authError = null
                                        scope.launch {
                                            val outcome = GoogleAuthHelper.signInWithGoogleOutcome(this@MainActivity, auth)
                                            isSigningIn = false
                                            authError = when (outcome) {
                                                is GoogleSignInOutcome.Success -> null
                                                is GoogleSignInOutcome.Cancelled -> strings.signInCancelledMsg
                                                is GoogleSignInOutcome.NoGoogleAccount -> strings.signInNoAccountMsg
                                                is GoogleSignInOutcome.Failed -> {
                                                    val detail = outcome.reason?.takeIf { it.isNotBlank() }
                                                    if (detail != null) "${strings.signInFailedMsg} ($detail)" else strings.signInFailedMsg
                                                }
                                            }
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            } else {
                val signedInUser = authUser!!
                key(signedInUser.uid) {
                    val firestoreDb = remember(signedInUser.uid) {
                        FirebaseFirestore.getInstance(databaseId)
                    }
                    val viewModel: ApniSawariViewModel = viewModel(
                        key = signedInUser.uid,
                        factory = viewModelFactory {
                            initializer {
                                ApniSawariViewModel(
                                    user = signedInUser,
                                    localDb = localDb,
                                    prefs = prefsManager,
                                    firestoreDb = firestoreDb,
                                    auth = auth
                                )
                            }
                        }
                    )
                    val state by viewModel.uiState.collectAsStateWithLifecycle()
                    ApniSawariRoot(
                        state = state,
                        viewModel = viewModel,
                        onSignOut = {
                            scope.launch {
                                prefsManager.setOwnerSessionUid(null)
                                GoogleAuthHelper.signOut(this@MainActivity, auth)
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun ApniSawariRoot(
    state: ApniSawariUiState,
    viewModel: ApniSawariViewModel,
    onSignOut: () -> Unit = {}
) {
    val isUrdu = state.preferences.language == AppLanguage.URDU
    val strings = remember(isUrdu) { stringsFor(state.preferences.language) }
    val layoutDirection = if (isUrdu) LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(
        LocalLayoutDirection provides layoutDirection,
        LocalAppStrings provides strings
    ) {
        ApniSawariTheme(
            darkTheme = state.preferences.darkTheme,
            isUrdu = isUrdu,
            largeText = state.preferences.largeSimpleMode
        ) {
            ApniSawariNavigation(
                state = state,
                viewModel = viewModel,
                onSignOut = onSignOut
            )
        }
    }
}
