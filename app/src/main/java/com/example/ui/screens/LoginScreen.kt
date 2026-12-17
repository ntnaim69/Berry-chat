package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GoogleAuthHelper
import com.example.model.AppConfig
import com.example.ui.components.AuthWaveBackground
import com.example.ui.components.BerryLogoMark
import com.example.ui.components.BerryPrimaryGradientButton
import com.example.ui.components.BerryWordmark
import com.example.ui.components.GoogleGLogo
import com.example.ui.components.OfflineBanner
import com.example.ui.components.Sha1DiagnosticBanner
import com.example.ui.components.SocialLinksSheet
import com.example.ui.components.openSafeHttpsUrl
import com.example.ui.theme.BerryBlue
import com.example.ui.theme.InkNavy
import com.example.ui.theme.InkSlate
import com.example.ui.theme.LightBorder

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(
    isOnline: Boolean,
    isSigningIn: Boolean,
    rememberSession: Boolean,
    errorMessage: String?,
    signingSha1: String? = null,
    appConfig: AppConfig = AppConfig.Default,
    onRememberChanged: (Boolean) -> Unit,
    onContinueWithGoogle: () -> Unit,
    onNavigateToSignUp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var showSocialSheet by remember { mutableStateOf(false) }
    var showDownloadSheet by remember { mutableStateOf(false) }
    var showShaSheet by remember { mutableStateOf(false) }
    var linkError by remember { mutableStateOf<String?>(null) }
    var shaCopiedNote by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("login_screen"),
    ) {
        AuthWaveBackground()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            OfflineBanner(visible = !isOnline)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 28.dp, vertical = 20.dp)
                    .widthIn(max = 460.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Spacer(modifier = Modifier.height(24.dp))

                BerryLogoMark(size = 104.dp, glow = true)

                Spacer(modifier = Modifier.height(10.dp))

                BerryWordmark(fontSize = 36.sp, darkSurface = false)

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Welcome Back! 👋",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = InkNavy,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(28.dp))

                // Verified Gmail account selector pill (matches mockup's rounded field aesthetic without dead-end inputs)
                Surface(
                    color = Color.White,
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, LightBorder),
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .clickable(enabled = !isSigningIn && isOnline, onClick = onContinueWithGoogle)
                        .testTag("login_gmail_pill"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MailOutline,
                            contentDescription = null,
                            tint = InkNavy,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Continue with Gmail Account",
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = InkNavy,
                            )
                            Text(
                                text = "Instant, verified Google Sign-In",
                                style = MaterialTheme.typography.labelSmall,
                                color = InkSlate,
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            tint = BerryBlue,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Remember Me Checkbox row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onRememberChanged(!rememberSession) }
                            .padding(end = 8.dp),
                    ) {
                        Checkbox(
                            checked = rememberSession,
                            onCheckedChange = onRememberChanged,
                            colors = CheckboxDefaults.colors(
                                checkedColor = BerryBlue,
                                uncheckedColor = InkSlate,
                                checkmarkColor = Color.White,
                            ),
                            modifier = Modifier.testTag("remember_me_switch"),
                        )
                        Text(
                            text = "Remember Me",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = InkNavy,
                        )
                    }
                    Text(
                        text = "Google Protected",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = BerryBlue,
                    )
                }

                if (!errorMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        color = Color(0xFFFEE2E2),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF991B1B),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        )
                    }
                    if (!signingSha1.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Sha1DiagnosticBanner(
                            sha1 = signingSha1,
                            onCopied = { shaCopiedNote = true },
                        )
                        if (shaCopiedNote) {
                            Text(
                                text = "SHA-1 copied! Paste it in Firebase Console → Add fingerprint.",
                                style = MaterialTheme.typography.labelSmall,
                                color = BerryBlue,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Primary bright blue Login pill button with arrow
                BerryPrimaryGradientButton(
                    text = "Login",
                    loading = isSigningIn,
                    loadingText = "Signing in…",
                    enabled = !isSigningIn && isOnline,
                    showArrow = true,
                    onClick = onContinueWithGoogle,
                    modifier = Modifier.testTag("login_google_button"),
                )

                Spacer(modifier = Modifier.height(22.dp))

                // Divider + centered Google "G" circle button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HorizontalDivider(modifier = Modifier.weight(1f), color = LightBorder)
                    Text(
                        text = "or continue with",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = InkSlate,
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                    HorizontalDivider(modifier = Modifier.weight(1f), color = LightBorder)
                }

                Spacer(modifier = Modifier.height(16.dp))

                Surface(
                    color = Color.White,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, LightBorder),
                    modifier = Modifier
                        .size(56.dp)
                        .shadow(4.dp, CircleShape, ambientColor = BerryBlue.copy(alpha = 0.16f))
                        .clip(CircleShape)
                        .clickable(enabled = !isSigningIn && isOnline, onClick = onContinueWithGoogle)
                        .testTag("login_google_circle_button"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        GoogleGLogo(size = 24.dp)
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Sign Up prompt
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = "Don't have an account?",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkNavy,
                    )
                    TextButton(
                        onClick = onNavigateToSignUp,
                        enabled = !isSigningIn,
                        modifier = Modifier.testTag("create_account_button"),
                    ) {
                        Text(
                            text = "Sign Up",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = BerryBlue,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Follow Us | Download (kept right beside each other as requested)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = { showSocialSheet = true },
                        modifier = Modifier.testTag("login_social_links_button"),
                    ) {
                        Icon(Icons.Rounded.Link, contentDescription = null, tint = BerryBlue, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Follow Us", color = BerryBlue, maxLines = 1)
                    }
                    VerticalDivider(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .height(18.dp),
                        color = LightBorder,
                    )
                    TextButton(
                        onClick = {
                            if (appConfig.apkDownloadUrl.isNotBlank()) {
                                linkError = null
                                openSafeHttpsUrl(context, appConfig.apkDownloadUrl) { msg -> linkError = msg }
                            } else {
                                showDownloadSheet = true
                            }
                        },
                        modifier = Modifier.testTag("login_download_apk_button"),
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, tint = BerryBlue, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Download", color = BerryBlue, maxLines = 1)
                    }
                    VerticalDivider(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .height(18.dp),
                        color = LightBorder,
                    )
                    TextButton(
                        onClick = { showShaSheet = true },
                        modifier = Modifier.testTag("login_sha_help_button"),
                    ) {
                        Icon(Icons.Rounded.Key, contentDescription = null, tint = BerryBlue, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("SHA-1", color = BerryBlue, maxLines = 1)
                    }
                }

                if (!linkError.isNullOrBlank()) {
                    Text(
                        text = linkError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFB91C1C),
                        textAlign = TextAlign.Center,
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }

    if (showSocialSheet) {
        SocialLinksSheet(
            config = appConfig,
            onDismiss = { showSocialSheet = false },
            onError = { linkError = it },
        )
    }

    if (showDownloadSheet) {
        ModalBottomSheet(
            onDismissRequest = { showDownloadSheet = false },
            containerColor = Color.White,
            shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
            modifier = Modifier.testTag("download_apk_info_sheet"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFDDEBFF)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        tint = BerryBlue,
                        modifier = Modifier.size(28.dp),
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Download Berry Chat APK",
                    style = MaterialTheme.typography.titleLarge,
                    color = InkNavy,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "A direct APK download link has not been published yet. The admin can upload the APK (e.g., Google Drive or GitHub Releases) and save the https:// link from the Admin Website or Admin Panel.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSlate,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(18.dp))
                Button(
                    onClick = { showDownloadSheet = false },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                ) {
                    Text("Got it")
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    if (showShaSheet) {
        val currentSha1 = remember { GoogleAuthHelper.getSigningSha1(context) ?: "Unavailable" }
        var sheetCopied by remember { mutableStateOf(false) }
        ModalBottomSheet(
            onDismissRequest = { showShaSheet = false },
            containerColor = Color.White,
            shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
            modifier = Modifier.testTag("login_sha_help_sheet"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "Google Sign-In SHA-1",
                    style = MaterialTheme.typography.titleLarge,
                    color = InkNavy,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "If Google Sign-In closes after picking an account, copy this APK's SHA-1 and add it in Firebase Console → Project settings → Your apps → Add fingerprint.",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSlate,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(14.dp))
                Sha1DiagnosticBanner(
                    sha1 = currentSha1,
                    onCopied = { sheetCopied = true },
                )
                if (sheetCopied) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("SHA-1 copied!", style = MaterialTheme.typography.labelMedium, color = BerryBlue)
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}
