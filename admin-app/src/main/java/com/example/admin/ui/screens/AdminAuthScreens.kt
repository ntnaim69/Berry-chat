package com.example.admin.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.SettingsSuggest
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.admin.R
import com.example.admin.data.AdminGoogleAuthHelper
import com.example.admin.model.ADMIN_EMAIL
import com.example.admin.model.BERRY_ADMIN_PACKAGE
import com.example.admin.ui.components.AdminCardSurface
import com.example.admin.ui.components.AdminLogoMark
import com.example.admin.ui.components.AdminOfflineBanner
import com.example.admin.ui.components.AdminWordmark
import com.example.admin.ui.components.GoogleGIcon
import com.example.admin.ui.components.Sha1InfoCard
import com.example.admin.ui.theme.AdminBlue
import com.example.admin.ui.theme.AdminCardBorder
import com.example.admin.ui.theme.AdminDanger
import com.example.admin.ui.theme.AdminDangerSoft
import com.example.admin.ui.theme.AdminGold
import com.example.admin.ui.theme.AdminNavy
import com.example.admin.ui.theme.AdminObsidian
import com.example.admin.ui.theme.AdminTextMuted

private val AdminHeroBrush = Brush.verticalGradient(
    colors = listOf(Color(0xFF030816), Color(0xFF071636), AdminObsidian),
)

@Composable
fun AdminSplashScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AdminHeroBrush)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("admin_splash_screen"),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            AdminLogoMark(size = 116.dp)
            Spacer(modifier = Modifier.height(18.dp))
            AdminWordmark(fontSize = 34.sp)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.admin_tagline),
                style = MaterialTheme.typography.bodyMedium,
                color = AdminTextMuted,
            )
            Spacer(modifier = Modifier.height(42.dp))
            CircularProgressIndicator(
                color = AdminGold,
                trackColor = AdminBlue.copy(alpha = 0.22f),
                strokeWidth = 3.dp,
                modifier = Modifier.size(34.dp),
            )
        }
    }
}

@Composable
fun AdminSetupRequiredScreen(onToast: (String) -> Unit) {
    val context = LocalContext.current
    val sha1 = AdminGoogleAuthHelper.getSigningSha1(context) ?: "Unavailable"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AdminHeroBrush)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(22.dp)
            .testTag("admin_setup_screen"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        AdminLogoMark(size = 80.dp)
        Spacer(modifier = Modifier.height(10.dp))
        AdminWordmark(fontSize = 26.sp)
        Spacer(modifier = Modifier.height(22.dp))

        AdminCardSurface(modifier = Modifier.widthIn(max = 500.dp)) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.SettingsSuggest, contentDescription = null, tint = AdminGold, modifier = Modifier.size(22.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("One-Time Firebase Setup", style = MaterialTheme.typography.titleLarge, color = Color.White)
                }
                Text(
                    text = "Register this standalone Admin app inside the same Berry Chat Firebase project so Google Sign-In works securely:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AdminTextMuted,
                )
                Sha1InfoCard(
                    sha1 = sha1,
                    packageName = BERRY_ADMIN_PACKAGE,
                    onToast = onToast,
                )
                SetupStepRow("1", "Open Firebase Console → Project settings → Add app → Android.")
                SetupStepRow("2", "Paste the Package Name and SHA-1 above, then download the updated google-services.json.")
                SetupStepRow("3", "Update GitHub Secret GOOGLE_SERVICES_JSON (or ADMIN_GOOGLE_SERVICES_JSON) and re-run Build Berry Admin APK.")
            }
        }
    }
}

@Composable
private fun SetupStepRow(number: String, text: String) {
    Row(verticalAlignment = Alignment.Top, modifier = Modifier.fillMaxWidth()) {
        Surface(
            color = AdminBlue.copy(alpha = 0.24f),
            shape = RoundedCornerShape(50),
            modifier = Modifier.size(24.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(number, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = AdminGold)
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = Color(0xFFD6E4FF), modifier = Modifier.weight(1f))
    }
}

@Composable
fun AdminLoginScreen(
    isOnline: Boolean,
    isSigningIn: Boolean,
    unauthorizedEmail: String?,
    errorMessage: String?,
    signingSha1: String?,
    onSignInClicked: () -> Unit,
    onSignOutClicked: () -> Unit,
    onToast: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AdminHeroBrush)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("admin_login_screen"),
    ) {
        AdminOfflineBanner(visible = !isOnline)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            AdminLogoMark(size = 96.dp)
            Spacer(modifier = Modifier.height(14.dp))
            AdminWordmark(fontSize = 30.sp)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Private Admin Companion for Berry Chat",
                style = MaterialTheme.typography.bodyMedium,
                color = AdminTextMuted,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(26.dp))

            AdminCardSurface(modifier = Modifier.widthIn(max = 460.dp)) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Surface(
                        color = if (unauthorizedEmail != null) AdminDangerSoft else Color(0x28F59E0B),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(
                            1.dp,
                            if (unauthorizedEmail != null) AdminDanger.copy(alpha = 0.45f) else AdminGold.copy(alpha = 0.4f),
                        ),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = if (unauthorizedEmail != null) Icons.Rounded.Lock else Icons.Rounded.VerifiedUser,
                                contentDescription = null,
                                tint = if (unauthorizedEmail != null) Color(0xFFFF8FA3) else AdminGold,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (unauthorizedEmail != null) "ACCESS DENIED" else "RESTRICTED ACCESS",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (unauthorizedEmail != null) Color(0xFFFFB3C0) else AdminGold,
                            )
                        }
                    }

                    Text(
                        text = if (unauthorizedEmail != null) {
                            "Signed in as $unauthorizedEmail.\nOnly verified $ADMIN_EMAIL is authorized to control Berry Chat."
                        } else {
                            "Sign in with the verified admin Gmail account ($ADMIN_EMAIL) to manage app links, announcements, and users."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFD7E4FF),
                        textAlign = TextAlign.Center,
                    )

                    if (!errorMessage.isNullOrBlank()) {
                        Surface(
                            color = AdminDangerSoft,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, AdminDanger.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFFFB3C0),
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }

                    if (!signingSha1.isNullOrBlank()) {
                        Sha1InfoCard(
                            sha1 = signingSha1,
                            packageName = BERRY_ADMIN_PACKAGE,
                            onToast = onToast,
                        )
                    }

                    Button(
                        onClick = onSignInClicked,
                        enabled = !isSigningIn,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = Color(0xFF111827),
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("admin_google_signin_button"),
                    ) {
                        if (isSigningIn) {
                            CircularProgressIndicator(color = AdminNavy, strokeWidth = 2.4.dp, modifier = Modifier.size(22.dp))
                        } else {
                            GoogleGIcon(size = 20.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = if (unauthorizedEmail != null) "Switch Gmail Account" else stringResource(R.string.continue_with_gmail),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            )
                        }
                    }

                    if (unauthorizedEmail != null) {
                        OutlinedButton(
                            onClick = onSignOutClicked,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, AdminCardBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("admin_gate_signout_button"),
                        ) {
                            Text("Sign Out", color = Color.White)
                        }
                    }
                }
            }
        }
    }
}
