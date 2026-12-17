package com.example.admin

import android.graphics.Color
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.admin.data.AdminGoogleAuthHelper
import com.example.admin.data.AdminNetworkMonitor
import com.example.admin.data.AdminRepository
import com.example.admin.data.AdminSignInOutcome
import com.example.admin.model.isAuthorizedAdmin
import com.example.admin.ui.screens.AdminDashboardScreen
import com.example.admin.ui.screens.AdminLoginScreen
import com.example.admin.ui.screens.AdminSetupRequiredScreen
import com.example.admin.ui.screens.AdminSplashScreen
import com.example.admin.ui.theme.BerryAdminTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class AdminMainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            BerryAdminTheme {
                BerryAdminRoot()
            }
        }
    }
}

@Composable
private fun BerryAdminRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val showToast: (String) -> Unit = { msg ->
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
    }

    val firebaseReady = remember { AdminGoogleAuthHelper.isFirebaseConfigured(context) }
    var splashDone by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        delay(850L)
        splashDone = true
    }

    if (!splashDone) {
        AdminSplashScreen()
        return
    }

    if (!firebaseReady) {
        AdminSetupRequiredScreen(onToast = showToast)
        return
    }

    val repository = remember { AdminRepository.create(context.applicationContext) }
    val networkMonitor = remember { AdminNetworkMonitor(context.applicationContext) }
    val isOnline by networkMonitor.online.collectAsStateWithLifecycle()

    var currentUser by remember { mutableStateOf<FirebaseUser?>(Firebase.auth.currentUser) }
    var isSigningIn by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }
    var authSha1 by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        networkMonitor.start()
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            networkMonitor.stop()
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    fun launchSignIn() {
        scope.launch {
            isSigningIn = true
            authError = null
            authSha1 = null
            if (currentUser != null) {
                AdminGoogleAuthHelper.signOutGoogle(context)
                currentUser = null
            }
            when (val outcome = AdminGoogleAuthHelper.onGoogleSignInClicked(context)) {
                is AdminSignInOutcome.Success -> currentUser = outcome.user
                AdminSignInOutcome.Cancelled -> Unit
                is AdminSignInOutcome.Failure -> {
                    authError = outcome.message
                    authSha1 = outcome.signingSha1
                }
            }
            isSigningIn = false
        }
    }

    val user = currentUser
    val isAdmin = user != null && isAuthorizedAdmin(user.email, user.isEmailVerified)

    if (isAdmin && user != null) {
        key(user.uid) {
            AdminDashboardScreen(
                user = user,
                repository = repository,
                isOnline = isOnline,
            )
        }
    } else {
        AdminLoginScreen(
            isOnline = isOnline,
            isSigningIn = isSigningIn,
            unauthorizedEmail = user?.email,
            errorMessage = authError,
            signingSha1 = authSha1,
            onSignInClicked = { launchSignIn() },
            onSignOutClicked = {
                scope.launch {
                    AdminGoogleAuthHelper.signOutGoogle(context)
                    currentUser = null
                    authError = null
                }
            },
            onToast = showToast,
        )
    }
}
