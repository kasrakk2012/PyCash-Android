package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.viewmodel.initializer
import com.example.auth.attemptAutoSignIn
import com.example.auth.onGoogleSignInClicked
import com.example.auth.signOutUser
import com.example.data.PreferencesRepository
import com.example.data.PyCashRepository
import com.example.data.UserPrefs
import com.example.firebase.configureAppCheck
import com.example.model.AppLanguage
import com.example.ui.MainAppShell
import com.example.ui.PyCashViewModel
import com.example.ui.screens.AuthScreen
import com.example.ui.theme.PyCashTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // CRITICAL: Initialize Firebase App Check BEFORE setContent / any ViewModels or Firebase calls.
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        val prefsRepo = PreferencesRepository(applicationContext)

        setContent {
            val context = LocalContext.current
            val scope = rememberCoroutineScope()
            val credentialManager = remember { CredentialManager.create(context) }

            val prefs by prefsRepo.prefsFlow.collectAsStateWithLifecycle(initialValue = UserPrefs())
            val layoutDirection = if (prefs.language == AppLanguage.FA) LayoutDirection.Rtl else LayoutDirection.Ltr

            var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

            DisposableEffect(Unit) {
                val listener = FirebaseAuth.AuthStateListener { auth ->
                    currentUser = auth.currentUser
                }
                Firebase.auth.addAuthStateListener(listener)
                onDispose { Firebase.auth.removeAuthStateListener(listener) }
            }

            CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
                PyCashTheme(darkTheme = prefs.isDarkTheme) {
                    Surface(modifier = Modifier.fillMaxSize()) {
                        val user = currentUser
                        if (user == null) {
                            AuthScreen(
                                language = prefs.language,
                                isDarkTheme = prefs.isDarkTheme,
                                onToggleLanguage = {
                                    scope.launch { prefsRepo.setLanguage(prefs.language.next()) }
                                },
                                onToggleTheme = {
                                    scope.launch { prefsRepo.setDarkTheme(!prefs.isDarkTheme) }
                                },
                                onAuthSuccess = {
                                    currentUser = Firebase.auth.currentUser
                                }
                            )
                        } else {
                            // key(uid) ensures complete ViewModel teardown & clean memory on account switch (fixes Python BUG #11)
                            key(user.uid) {
                                val appContext = context.applicationContext
                                val vm: PyCashViewModel = viewModel(
                                    key = user.uid,
                                    factory = viewModelFactory {
                                        initializer {
                                            PyCashViewModel(
                                                userId = user.uid,
                                                userEmail = user.email,
                                                repository = PyCashRepository(appContext)
                                            )
                                        }
                                    }
                                )
                                MainAppShell(
                                    viewModel = vm,
                                    userEmail = user.email,
                                    prefs = prefs,
                                    onLanguageChange = { lang ->
                                        scope.launch { prefsRepo.setLanguage(lang) }
                                    },
                                    onThemeToggle = {
                                        scope.launch { prefsRepo.setDarkTheme(!prefs.isDarkTheme) }
                                    },
                                    onCurrencyChange = { cur ->
                                        scope.launch { prefsRepo.setDisplayCurrency(cur) }
                                    },
                                    onSignOut = {
                                        signOutUser(
                                            credentialManager = credentialManager,
                                            scope = scope,
                                            onSignOutComplete = {
                                                currentUser = null
                                            }
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
