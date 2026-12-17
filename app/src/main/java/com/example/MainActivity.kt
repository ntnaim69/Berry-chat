package com.example

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.LocalPrefsRepository
import com.example.model.LocalPrefs
import com.example.ui.BerryApp
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
    private var openAdminFromLink by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIncomingIntent(intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            val localPrefs = remember { LocalPrefsRepository(applicationContext) }
            val prefs by localPrefs.prefs.collectAsStateWithLifecycle(initialValue = LocalPrefs())
            var darkStatusBar by remember { mutableStateOf(true) }
            var darkNavBar by remember { mutableStateOf(true) }

            LaunchedEffect(darkStatusBar, darkNavBar) {
                val statusStyle = if (darkStatusBar) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                val navStyle = if (darkNavBar) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(
                    statusBarStyle = statusStyle,
                    navigationBarStyle = navStyle,
                )
            }

            MyApplicationTheme(darkTheme = prefs.darkMode) {
                BerryApp(
                    localPrefs = localPrefs,
                    prefs = prefs,
                    openAdminFromLink = openAdminFromLink,
                    onAdminLinkConsumed = { openAdminFromLink = false },
                    onSystemBarsChanged = { statusDark, navDark ->
                        darkStatusBar = statusDark
                        darkNavBar = navDark
                    },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val data: Uri = intent?.data ?: return
        val isAdminLink = (data.scheme.equals("berrychat", ignoreCase = true) &&
            (data.host.equals("naim", ignoreCase = true) || data.path?.trimEnd('/') == "/naim")) ||
            data.path?.trimEnd('/') == "/naim"
        if (isAdminLink) {
            openAdminFromLink = true
        }
    }
}
