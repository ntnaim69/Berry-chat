package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.model.AppConfig
import com.example.model.PrivateUser
import com.example.model.PublicProfile
import com.example.ui.components.BerryAvatar
import com.example.ui.components.SocialLinksList
import com.example.ui.components.openSafeHttpsUrl

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    myProfile: PublicProfile,
    myPrivate: PrivateUser?,
    darkMode: Boolean,
    rememberSession: Boolean,
    blockedProfiles: List<Pair<String, PublicProfile?>>,
    appConfig: AppConfig = AppConfig.Default,
    isAdmin: Boolean = false,
    onBack: () -> Unit,
    onEditProfile: () -> Unit,
    onOpenAdminPanel: () -> Unit = {},
    onToggleDarkMode: (Boolean) -> Unit,
    onToggleRememberSession: (Boolean) -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onToggleShowOnline: (Boolean) -> Unit,
    onToggleDiscoverable: (Boolean) -> Unit,
    onToggleReadReceipts: (Boolean) -> Unit,
    onUnblockUser: (String) -> Unit,
    onLogout: () -> Unit,
    onDeleteAccount: () -> Unit,
    onToast: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme

    var showBlockedSheet by remember { mutableStateOf(false) }
    var showSecuritySheet by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            onToggleNotifications(true)
        } else {
            onToast("Notification permission denied. Enable it in system settings.")
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_screen")
            .background(colors.background)
            .statusBarsPadding(),
    ) {
        Surface(color = colors.surface, shadowElevation = 1.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("settings_back_button"),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = colors.primary)
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text("Settings", style = MaterialTheme.typography.titleLarge, color = colors.onSurface)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .widthIn(max = 580.dp),
        ) {
            // Profile Header Card
            Surface(
                color = colors.surface,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .clickable(onClick = onEditProfile)
                    .testTag("settings_profile_card"),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BerryAvatar(
                        photoData = myProfile.photoData,
                        displayName = myProfile.fullName,
                        size = 58.dp,
                        showOnline = myProfile.showOnlineStatus,
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(myProfile.fullName, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                        Text("@${myProfile.username}", style = MaterialTheme.typography.bodySmall, color = colors.primary)
                        if (!myPrivate?.email.isNullOrBlank()) {
                            Text(myPrivate?.email.orEmpty(), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                        }
                    }
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = colors.onSurfaceVariant)
                }
            }

            if (isAdmin) {
                SettingsSectionTitle("ADMIN")
                SettingsCard {
                    SettingsNavRow(
                        icon = Icons.Rounded.AdminPanelSettings,
                        title = "Admin Panel (/naim)",
                        subtitle = "Manage users, social links, notices, and APK link",
                        tint = colors.primary,
                        tag = "settings_admin_panel_row",
                        onClick = onOpenAdminPanel,
                    )
                }
            }

            SettingsSectionTitle("PREFERENCES")
            SettingsCard {
                SettingsSwitchRow(
                    icon = Icons.Rounded.DarkMode,
                    title = "Dark Navy Mode",
                    subtitle = "Switch between light and dark navy theme",
                    checked = darkMode,
                    tag = "settings_dark_mode_switch",
                    onCheckedChange = onToggleDarkMode,
                )
                HorizontalDivider(color = colors.outlineVariant)
                SettingsSwitchRow(
                    icon = Icons.Rounded.Lock,
                    title = "Remember Me",
                    subtitle = "Sign in automatically on this device",
                    checked = rememberSession,
                    tag = "settings_remember_switch",
                    onCheckedChange = onToggleRememberSession,
                )
                HorizontalDivider(color = colors.outlineVariant)
                SettingsNavRow(
                    icon = Icons.Rounded.Edit,
                    title = "Edit Profile",
                    subtitle = "Update name, @username, bio, and photo",
                    tag = "settings_edit_profile_row",
                    onClick = onEditProfile,
                )
            }

            SettingsSectionTitle("NOTIFICATIONS")
            SettingsCard {
                SettingsSwitchRow(
                    icon = Icons.Rounded.Notifications,
                    title = "Chat Notifications",
                    subtitle = "Show local alerts for new messages while app is active",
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
            }

            SettingsSectionTitle("PRIVACY & SAFETY")
            SettingsCard {
                SettingsSwitchRow(
                    icon = Icons.Rounded.Visibility,
                    title = "Show Online Status",
                    subtitle = "Let others see when you are active",
                    checked = myProfile.showOnlineStatus,
                    tag = "settings_online_status_switch",
                    onCheckedChange = onToggleShowOnline,
                )
                HorizontalDivider(color = colors.outlineVariant)
                SettingsSwitchRow(
                    icon = Icons.Rounded.PersonSearch,
                    title = "Appear in User Search",
                    subtitle = "Allow people to discover you by name",
                    checked = myProfile.discoverable,
                    tag = "settings_discoverable_switch",
                    onCheckedChange = onToggleDiscoverable,
                )
                HorizontalDivider(color = colors.outlineVariant)
                SettingsSwitchRow(
                    icon = Icons.Rounded.DoneAll,
                    title = "Read Receipts",
                    subtitle = "Show seen ticks when you read a message",
                    checked = myPrivate?.readReceipts ?: true,
                    tag = "settings_read_receipts_switch",
                    onCheckedChange = onToggleReadReceipts,
                )
                HorizontalDivider(color = colors.outlineVariant)
                SettingsNavRow(
                    icon = Icons.Rounded.Block,
                    title = "Blocked Users",
                    subtitle = if (blockedProfiles.isEmpty()) "No blocked users" else "${blockedProfiles.size} blocked",
                    tag = "settings_blocked_users_row",
                    onClick = { showBlockedSheet = true },
                )
            }

            if (appConfig.apkDownloadUrl.isNotBlank()) {
                SettingsSectionTitle("APP & UPDATES")
                SettingsCard {
                    SettingsNavRow(
                        icon = Icons.Rounded.Download,
                        title = "Download Latest APK",
                        subtitle = "Open the official Berry Chat APK download link",
                        tint = colors.primary,
                        tag = "settings_download_apk_row",
                        onClick = { openSafeHttpsUrl(context, appConfig.apkDownloadUrl, onToast) },
                    )
                }
            }

            SettingsSectionTitle("CONNECT & SOCIAL")
            SettingsCard {
                SocialLinksList(config = appConfig, onError = onToast)
            }

            SettingsSectionTitle("SECURITY & ACCOUNT")
            SettingsCard {
                SettingsNavRow(
                    icon = Icons.Rounded.Security,
                    title = "Account Security & Sign-In",
                    subtitle = "Google Sign-In protection and privacy info",
                    tag = "settings_security_row",
                    onClick = { showSecuritySheet = true },
                )
                HorizontalDivider(color = colors.outlineVariant)
                SettingsNavRow(
                    icon = Icons.AutoMirrored.Rounded.Logout,
                    title = "Logout",
                    subtitle = "Sign out of Berry Chat on this device",
                    tint = colors.primary,
                    tag = "settings_logout_row",
                    onClick = onLogout,
                )
                HorizontalDivider(color = colors.outlineVariant)
                SettingsNavRow(
                    icon = Icons.Rounded.DeleteForever,
                    title = "Delete Account",
                    subtitle = "Permanently remove your profile and @username",
                    tint = colors.error,
                    tag = "settings_delete_account_row",
                    onClick = { showDeleteDialog = true },
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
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
                    text = "• Berry Chat signs you in securely through your verified Google Account. No passwords are stored in the app or database.\n\n" +
                        "• To change your password or enable 2-Step Verification, visit your Google Account security settings.\n\n" +
                        "• Your email address, phone number, and blocked list are saved privately and can only be read by your account.\n\n" +
                        "• Every 1-to-1 conversation is restricted strictly to its two participants.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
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
private fun SettingsSectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 8.dp, top = 18.dp, bottom = 8.dp),
    )
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column { content() }
    }
}

@Composable
private fun SettingsSwitchRow(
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
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SettingsIconBadge(icon, colors.primary)
        Spacer(modifier = Modifier.width(12.dp))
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

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    tag: String,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SettingsIconBadge(icon, if (tint == colors.onSurface) colors.primary else tint)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = tint)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = colors.onSurfaceVariant)
    }
}

@Composable
private fun SettingsIconBadge(icon: ImageVector, tint: Color) {
    Surface(
        color = tint.copy(alpha = 0.12f),
        shape = CircleShape,
        modifier = Modifier.size(38.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.padding(9.dp),
        )
    }
}
