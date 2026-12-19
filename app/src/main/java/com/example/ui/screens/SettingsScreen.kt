package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.example.R
import com.example.data.GoogleAuthHelper
import com.example.model.AppConfig
import com.example.model.LoginSession
import com.example.model.PrivateUser
import com.example.model.ProfileVisibility
import com.example.model.PublicProfile
import com.example.ui.components.ActiveSessionsSheet
import com.example.ui.components.BerryAvatar
import com.example.ui.components.Sha1DiagnosticBanner
import com.example.ui.components.SocialLinksSheet
import com.example.ui.components.openSafeHttpsUrl
import com.example.ui.theme.BerryBlue
import com.example.ui.theme.BerryTheme
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.CrimsonSoftPill
import com.example.ui.theme.EmeraldOnline

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    myProfile: PublicProfile,
    myPrivate: PrivateUser?,
    darkMode: Boolean,
    rememberSession: Boolean,
    blockedProfiles: List<Pair<String, PublicProfile?>>,
    sessions: List<LoginSession> = emptyList(),
    currentSessionId: String = "",
    appConfig: AppConfig = AppConfig.Default,
    onBack: () -> Unit,
    onEditProfile: () -> Unit,
    onOpenProfile: () -> Unit = onEditProfile,
    onToggleDarkMode: (Boolean) -> Unit,
    onToggleRememberSession: (Boolean) -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onToggleShowOnline: (Boolean) -> Unit,
    onToggleShowLastSeen: (Boolean) -> Unit = {},
    onSetProfileVisibility: (String) -> Unit = {},
    onToggleDiscoverable: (Boolean) -> Unit,
    onToggleReadReceipts: (Boolean) -> Unit,
    onUnblockUser: (String) -> Unit,
    onRevokeSession: (String) -> Unit = {},
    onDeleteSession: (String) -> Unit = {},
    onLogout: () -> Unit,
    onDeleteAccount: () -> Unit,
    onToast: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val berry = BerryTheme.colors
    val signingSha1 = remember(context) { GoogleAuthHelper.getSigningSha1(context) }

    var showPrivacySheet by remember { mutableStateOf(false) }
    var showNotifSheet by remember { mutableStateOf(false) }
    var showBlockedSheet by remember { mutableStateOf(false) }
    var showSecuritySheet by remember { mutableStateOf(false) }
    var showSessionsSheet by remember { mutableStateOf(false) }
    var showSocialSheet by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) onToggleNotifications(true)
        else onToast("Notification permission denied. Enable it in system settings.")
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_screen")
            .background(colors.background)
            .statusBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Centered Settings Top Bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .testTag("settings_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = colors.onSurface,
                    modifier = Modifier.size(30.dp),
                )
            }
            Text(
                text = "Settings",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                color = colors.onSurface,
                modifier = Modifier.align(Alignment.Center),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 6.dp)
                .widthIn(max = 560.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Elevated Profile Header Card matching mockup
            Surface(
                color = colors.surface,
                shape = RoundedCornerShape(22.dp),
                shadowElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .clickable(onClick = onOpenProfile)
                    .testTag("settings_profile_card"),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BerryAvatar(
                        photoData = myProfile.photoData,
                        displayName = myProfile.fullName,
                        size = 62.dp,
                        showOnline = myProfile.showOnlineStatus,
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = myProfile.fullName,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = colors.onSurface,
                        )
                        Text(
                            text = "@${myProfile.username}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(if (myProfile.showOnlineStatus) EmeraldOnline else colors.onSurfaceVariant),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (myProfile.showOnlineStatus) "Online" else "Hidden",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onSurfaceVariant,
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = colors.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Clean grouped menu rows matching mockup
            Surface(
                color = colors.surface,
                shape = RoundedCornerShape(22.dp),
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                    SettingsCleanRow(
                        icon = Icons.Rounded.ManageAccounts,
                        title = "Edit Profile",
                        iconTint = BerryBlue,
                        tag = "settings_edit_profile_row",
                        onClick = onEditProfile,
                    )
                    HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.6f), modifier = Modifier.padding(horizontal = 16.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleDarkMode(!darkMode) }
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.DarkMode, contentDescription = null, tint = BerryBlue, modifier = Modifier.size(22.dp))
                        Spacer(modifier = Modifier.width(16.dp))
                        Text(
                            text = "Dark Navy Mode",
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                            color = colors.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        Switch(
                            checked = darkMode,
                            onCheckedChange = onToggleDarkMode,
                            colors = SwitchDefaults.colors(checkedTrackColor = colors.primary),
                            modifier = Modifier.testTag("settings_dark_mode_switch"),
                        )
                    }
                    HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.6f), modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsCleanRow(
                        icon = Icons.Rounded.Lock,
                        title = "Privacy Settings",
                        iconTint = BerryBlue,
                        tag = "settings_privacy_row",
                        onClick = { showPrivacySheet = true },
                    )
                    HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.6f), modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsCleanRow(
                        icon = Icons.Rounded.Notifications,
                        title = "Notification Settings",
                        iconTint = BerryBlue,
                        tag = "settings_notif_row",
                        onClick = { showNotifSheet = true },
                    )
                    HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.6f), modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsCleanRow(
                        icon = Icons.Rounded.Block,
                        title = if (blockedProfiles.isEmpty()) "Blocked Users" else "Blocked Users (${blockedProfiles.size})",
                        iconTint = CrimsonError,
                        tag = "settings_blocked_users_row",
                        onClick = { showBlockedSheet = true },
                    )
                    if (appConfig.apkDownloadUrl.isNotBlank()) {
                        HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.6f), modifier = Modifier.padding(horizontal = 16.dp))
                        SettingsCleanRow(
                            icon = Icons.Rounded.Download,
                            title = "Download Latest APK",
                            iconTint = BerryBlue,
                            tag = "settings_download_apk_row",
                            onClick = { openSafeHttpsUrl(context, appConfig.apkDownloadUrl, onToast) },
                        )
                    }
                    HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.6f), modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsCleanRow(
                        icon = Icons.Rounded.Link,
                        title = "Follow Us & Social",
                        iconTint = BerryBlue,
                        tag = "settings_social_row",
                        onClick = { showSocialSheet = true },
                    )
                    HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.6f), modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsCleanRow(
                        icon = Icons.Rounded.PhoneAndroid,
                        title = "Active Login Sessions",
                        iconTint = BerryBlue,
                        tag = "settings_sessions_row",
                        onClick = { showSessionsSheet = true },
                    )
                    HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.6f), modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsCleanRow(
                        icon = Icons.Rounded.Security,
                        title = "Account Security",
                        iconTint = BerryBlue,
                        tag = "settings_security_row",
                        onClick = { showSecuritySheet = true },
                    )
                    HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.6f), modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsCleanRow(
                        icon = Icons.Rounded.Delete,
                        title = "Delete Account",
                        iconTint = CrimsonError,
                        textTint = colors.onSurface,
                        tag = "settings_delete_account_row",
                        onClick = { showDeleteDialog = true },
                    )
                }
            }

            Spacer(modifier = Modifier.height(26.dp))

            // Soft pink Logout pill button matching mockup
            Surface(
                color = if (berry.isDark) CrimsonError.copy(alpha = 0.22f) else CrimsonSoftPill,
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onLogout)
                    .testTag("settings_logout_row"),
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = null,
                        tint = CrimsonError,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Logout",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = CrimsonError,
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            Text(
                text = "Berry Chat v${BuildConfig.VERSION_NAME} 💙",
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(20.dp))
        }
    }

    if (showPrivacySheet) {
        ModalBottomSheet(
            onDismissRequest = { showPrivacySheet = false },
            containerColor = colors.surface,
            shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 22.dp),
            ) {
                Text(
                    text = "Privacy Settings",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                )
                HorizontalDivider(color = colors.outlineVariant)
                SheetSwitchRow(
                    icon = Icons.Rounded.Visibility,
                    title = "Show Online Status",
                    subtitle = "Let others see when you are active",
                    checked = myProfile.showOnlineStatus,
                    tag = "settings_online_status_switch",
                    onCheckedChange = onToggleShowOnline,
                )
                SheetSwitchRow(
                    icon = Icons.Rounded.Schedule,
                    title = "Show Last Seen",
                    subtitle = "Display when you were last active",
                    checked = myProfile.showLastSeen,
                    tag = "settings_last_seen_switch",
                    onCheckedChange = onToggleShowLastSeen,
                )
                SheetSwitchRow(
                    icon = Icons.Rounded.PersonSearch,
                    title = "Appear in User Search",
                    subtitle = "Allow people to discover you by name",
                    checked = myProfile.discoverable,
                    tag = "settings_discoverable_switch",
                    onCheckedChange = onToggleDiscoverable,
                )
                SheetSwitchRow(
                    icon = Icons.Rounded.DoneAll,
                    title = "Read Receipts",
                    subtitle = "Show seen ticks when you read a message",
                    checked = myPrivate?.readReceipts ?: true,
                    tag = "settings_read_receipts_switch",
                    onCheckedChange = onToggleReadReceipts,
                )
                HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.5f), modifier = Modifier.padding(vertical = 8.dp))
                Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) {
                    Text(
                        text = "Who can see my full profile",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.onSurface,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            ProfileVisibility.EVERYONE to "Everyone",
                            ProfileVisibility.FRIENDS to "Friends",
                            ProfileVisibility.NOBODY to "Nobody",
                        ).forEach { (value, label) ->
                            FilterChip(
                                selected = myProfile.profileVisibility == value,
                                onClick = { onSetProfileVisibility(value) },
                                label = { Text(label) },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showNotifSheet) {
        ModalBottomSheet(
            onDismissRequest = { showNotifSheet = false },
            containerColor = colors.surface,
            shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 22.dp),
            ) {
                Text(
                    text = "Notification & Session",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                )
                HorizontalDivider(color = colors.outlineVariant)
                SheetSwitchRow(
                    icon = Icons.Rounded.Notifications,
                    title = "Chat Notifications",
                    subtitle = "Show alerts for new messages while app is active",
                    checked = myPrivate?.notifyMessages ?: true,
                    tag = "settings_notifications_switch",
                    onCheckedChange = { enable ->
                        if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.POST_NOTIFICATIONS,
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) onToggleNotifications(true)
                            else notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            onToggleNotifications(enable)
                        }
                    },
                )
                SheetSwitchRow(
                    icon = Icons.Rounded.Lock,
                    title = "Remember Me",
                    subtitle = "Stay signed in automatically on this device",
                    checked = rememberSession,
                    tag = "settings_remember_switch",
                    onCheckedChange = onToggleRememberSession,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Custom Berry message sound & call ringtone are active for incoming alerts.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }
        }
    }

    if (showSessionsSheet) {
        ActiveSessionsSheet(
            sessions = sessions,
            currentSessionId = currentSessionId,
            onRevoke = onRevokeSession,
            onDelete = onDeleteSession,
            onDismiss = { showSessionsSheet = false },
        )
    }

    if (showSocialSheet) {
        SocialLinksSheet(
            config = appConfig,
            onDismiss = { showSocialSheet = false },
            onError = onToast,
        )
    }

    if (showBlockedSheet) {
        ModalBottomSheet(
            onDismissRequest = { showBlockedSheet = false },
            containerColor = colors.surface,
            shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 20.dp),
            ) {
                Text(
                    text = "Blocked Users",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                )
                HorizontalDivider(color = colors.outlineVariant)
                if (blockedProfiles.isEmpty()) {
                    Text(
                        text = "You haven't blocked anyone.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(22.dp),
                    )
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                        items(blockedProfiles, key = { it.first }) { (uid, profile) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                BerryAvatar(
                                    photoData = profile?.photoData,
                                    displayName = profile?.fullName ?: "Member",
                                    size = 44.dp,
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(profile?.fullName ?: "Berry Member", style = MaterialTheme.typography.titleSmall)
                                    Text("@${profile?.username ?: uid.take(8)}", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                                }
                                TextButton(onClick = { onUnblockUser(uid) }) {
                                    Text("Unblock")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSecuritySheet) {
        ModalBottomSheet(
            onDismissRequest = { showSecuritySheet = false },
            containerColor = colors.surface,
            shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 22.dp, vertical = 12.dp),
            ) {
                Text("Account Security", style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "• Berry Chat signs you in through your verified Gmail / Google Account. No passwords are stored in the app.\n\n" +
                        "• To update your password or 2-Step Verification, manage your Google Account security settings.\n\n" +
                        "• Your email, phone number, and blocked list are private and readable only by your account.\n\n" +
                        "• Every 1-to-1 conversation is strictly restricted to its two participants.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
                if (!signingSha1.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Sha1DiagnosticBanner(
                        sha1 = signingSha1,
                        onCopied = { onToast("SHA-1 copied") },
                    )
                }
                Spacer(modifier = Modifier.height(18.dp))
            }
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete account?") },
            text = { Text("This deletes your Berry Chat profile, private settings, and releases @${myProfile.username}. You will be signed out immediately.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        onDeleteAccount()
                    },
                ) {
                    Text("Delete", color = colors.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun SettingsCleanRow(
    icon: ImageVector,
    title: String,
    iconTint: Color,
    textTint: Color = MaterialTheme.colorScheme.onSurface,
    tag: String,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 16.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
            color = textTint,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = colors.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun SheetSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    tag: String,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = colors.primary, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedTrackColor = colors.primary),
            modifier = Modifier.testTag(tag),
        )
    }
}
