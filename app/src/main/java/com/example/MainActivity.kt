package com.example

import android.content.Intent
import android.graphics.Color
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
import com.example.data.ChatNotificationHelper
import com.example.data.LocalPrefsRepository
import com.example.data.configureAppCheck
import com.example.model.LocalPrefs
import com.example.ui.BerryApp
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
    private var pendingPartnerUid by mutableStateOf<String?>(null)
    private var pendingGroupId by mutableStateOf<String?>(null)

    private fun captureNotificationTarget(launchIntent: Intent?) {
        val partnerUid = launchIntent?.getStringExtra(ChatNotificationHelper.EXTRA_PARTNER_UID)
            ?.takeIf { it.isNotBlank() }
        val groupId = launchIntent?.getStringExtra(ChatNotificationHelper.EXTRA_GROUP_ID)
            ?.takeIf { it.isNotBlank() }
        if (partnerUid != null) {
            pendingPartnerUid = partnerUid
            pendingGroupId = null
            launchIntent.removeExtra(ChatNotificationHelper.EXTRA_PARTNER_UID)
        } else if (groupId != null) {
            pendingGroupId = groupId
            pendingPartnerUid = null
            launchIntent.removeExtra(ChatNotificationHelper.EXTRA_GROUP_ID)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        captureNotificationTarget(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before any UI, ViewModels, or Firebase calls.
        configureAppCheck(this, intent)
        captureNotificationTarget(intent)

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
                    pendingPartnerUid = pendingPartnerUid,
                    pendingGroupId = pendingGroupId,
                    onConsumeNotificationTarget = {
                        pendingPartnerUid = null
                        pendingGroupId = null
                    },
                    onSystemBarsChanged = { statusDark, navDark ->
                        darkStatusBar = statusDark
                        darkNavBar = navDark
                    },
                )
            }
        }
    }
}
