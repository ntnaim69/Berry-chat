package com.example.admin.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.admin.BuildConfig
import com.example.admin.R
import com.example.admin.data.AdminGoogleAuthHelper
import com.example.admin.data.AdminRepository
import com.example.admin.model.ADMIN_WEB_URL
import com.example.admin.model.AdminAppConfig
import com.example.admin.model.AdminTab
import com.example.admin.model.AdminUserProfile
import com.example.admin.model.BERRY_ADMIN_PACKAGE
import com.example.admin.model.BERRY_CHAT_PACKAGE
import com.example.admin.model.FIREBASE_SETTINGS_URL
import com.example.admin.model.LoadState
import com.example.admin.ui.components.AdminCardSurface
import com.example.admin.ui.components.AdminOfflineBanner
import com.example.admin.ui.components.AdminUserAvatar
import com.example.admin.ui.components.AdminWordmark
import com.example.admin.ui.components.Sha1InfoCard
import com.example.admin.ui.components.openSafeHttpsUrl
import com.example.admin.ui.theme.AdminAmber
import com.example.admin.ui.theme.AdminBlue
import com.example.admin.ui.theme.AdminBlueStart
import com.example.admin.ui.theme.AdminCardBorder
import com.example.admin.ui.theme.AdminDanger
import com.example.admin.ui.theme.AdminDangerSoft
import com.example.admin.ui.theme.AdminGold
import com.example.admin.ui.theme.AdminNavy
import com.example.admin.ui.theme.AdminObsidian
import com.example.admin.ui.theme.AdminOnline
import com.example.admin.ui.theme.AdminTextMuted
import com.example.admin.viewmodel.AdminViewModel
import com.google.firebase.auth.FirebaseUser

private fun tabIcon(tab: AdminTab): ImageVector = when (tab) {
    AdminTab.Overview -> Icons.Rounded.Dashboard
    AdminTab.Config -> Icons.Rounded.Tune
    AdminTab.Users -> Icons.Rounded.Group
    AdminTab.Account -> Icons.Rounded.VerifiedUser
}

@Composable
fun AdminDashboardScreen(
    user: FirebaseUser,
    repository: AdminRepository,
    isOnline: Boolean,
) {
    val context = LocalContext.current
    val vm: AdminViewModel = viewModel(
        key = user.uid,
        factory = AdminViewModel.Factory(user.uid, repository),
    )

    val appConfig by vm.appConfig.collectAsStateWithLifecycle()
    val usersState by vm.usersState.collectAsStateWithLifecycle()
    val isSaving by vm.isSaving.collectAsStateWithLifecycle()
    val updatingIds by vm.updatingUserIds.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var currentTab by remember { mutableStateOf(AdminTab.Overview) }
    var selectedUserUid by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = currentTab != AdminTab.Overview) {
        currentTab = AdminTab.Overview
    }

    LaunchedEffect(Unit) {
        vm.snackbar.collect { snackbarHostState.showSnackbar(it) }
    }

    val allUsers = (usersState as? LoadState.Success)?.data.orEmpty()
    val selectedUser = selectedUserUid?.let { uid -> allUsers.firstOrNull { it.uid == uid } }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(AdminObsidian)) {
        val useRail = maxWidth >= 840.dp

        Scaffold(
            containerColor = AdminObsidian,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (!useRail) {
                    Surface(color = AdminNavy, border = BorderStroke(1.dp, AdminCardBorder.copy(alpha = 0.6f))) {
                        NavigationBar(
                            containerColor = Color.Transparent,
                            tonalElevation = 0.dp,
                            modifier = Modifier.navigationBarsPadding(),
                        ) {
                            AdminTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = { Icon(tabIcon(tab), contentDescription = tab.label) },
                                    label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = Color.White,
                                        selectedTextColor = AdminBlueStart,
                                        indicatorColor = AdminBlue,
                                        unselectedIconColor = AdminTextMuted,
                                        unselectedTextColor = AdminTextMuted,
                                    ),
                                    modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
                                )
                            }
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                if (useRail) {
                    NavigationRail(
                        containerColor = AdminNavy,
                        modifier = Modifier.fillMaxHeight().statusBarsPadding().navigationBarsPadding(),
                    ) {
                        Spacer(modifier = Modifier.height(16.dp))
                        AdminTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = { Icon(tabIcon(tab), contentDescription = tab.label) },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = Color.White,
                                    selectedTextColor = AdminBlueStart,
                                    indicatorColor = AdminBlue,
                                    unselectedIconColor = AdminTextMuted,
                                    unselectedTextColor = AdminTextMuted,
                                ),
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f).fillMaxHeight().statusBarsPadding()) {
                    AdminOfflineBanner(visible = !isOnline)

                    // Top bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            AdminWordmark(fontSize = 23.sp)
                            Text(
                                text = currentTab.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = AdminTextMuted,
                            )
                        }
                        IconButton(
                            onClick = {
                                vm.refreshAll()
                                vm.emitMessage("Refreshing live data…")
                            },
                            modifier = Modifier.testTag("admin_refresh_all"),
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.cd_refresh), tint = Color.White)
                        }
                    }
                    HorizontalDivider(color = AdminCardBorder.copy(alpha = 0.55f))

                    when (currentTab) {
                        AdminTab.Overview -> OverviewTab(
                            appConfig = appConfig,
                            users = allUsers,
                            onGoToConfig = { currentTab = AdminTab.Config },
                            onGoToUsers = { currentTab = AdminTab.Users },
                            onSelectUser = { selectedUserUid = it.uid },
                            onToast = vm::emitMessage,
                        )
                        AdminTab.Config -> AdminConfigTab(
                            appConfig = appConfig,
                            isSaving = isSaving,
                            onReload = vm::refreshAll,
                            onSave = vm::saveAppConfig,
                            onToast = vm::emitMessage,
                        )
                        AdminTab.Users -> AdminUsersTab(
                            usersState = usersState,
                            updatingIds = updatingIds,
                            onRetry = vm::refreshUsers,
                            onToggleDiscoverable = vm::setUserDiscoverable,
                            onSelectUser = { selectedUserUid = it.uid },
                        )
                        AdminTab.Account -> AccountTab(
                            user = user,
                            onSignOut = { vm.signOut(context) },
                            onToast = vm::emitMessage,
                        )
                    }
                }
            }
        }
    }

    selectedUser?.let { profile ->
        AdminUserDetailSheet(
            user = profile,
            isSelf = profile.uid == user.uid,
            isUpdating = updatingIds.contains(profile.uid),
            onDismiss = { selectedUserUid = null },
            onToggleDiscoverable = { vm.setUserDiscoverable(profile.uid, it) },
            onSetBanned = { banned, reason -> vm.setUserBanned(profile.uid, banned, reason) },
            onToast = vm::emitMessage,
        )
    }
}

@Composable
private fun OverviewTab(
    appConfig: AdminAppConfig,
    users: List<AdminUserProfile>,
    onGoToConfig: () -> Unit,
    onGoToUsers: () -> Unit,
    onSelectUser: (AdminUserProfile) -> Unit,
    onToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val onlineUsers = users.filter { it.online }
    val hiddenCount = users.count { !it.discoverable }
    val bannedCount = users.count { it.banned }
    val hasApk = appConfig.apkDownloadUrl.isNotBlank()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("admin_overview_tab"),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // KPI Grid
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            KpiCard("Total Users", users.size.toString(), Color.White, Modifier.weight(1f), onGoToUsers)
            KpiCard("Online Now", onlineUsers.size.toString(), AdminOnline, Modifier.weight(1f), onGoToUsers)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            KpiCard("Hidden Users", hiddenCount.toString(), AdminAmber, Modifier.weight(1f), onGoToUsers)
            KpiCard("Banned Users", bannedCount.toString(), if (bannedCount > 0) AdminDanger else AdminTextMuted, Modifier.weight(1f), onGoToUsers)
        }

        // Online Strip
        if (onlineUsers.isNotEmpty()) {
            AdminCardSurface {
                Column(modifier = Modifier.padding(vertical = 14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Active Right Now (${onlineUsers.size})", style = MaterialTheme.typography.titleSmall, color = Color.White)
                        Text(
                            text = "See all",
                            style = MaterialTheme.typography.labelMedium,
                            color = AdminBlueStart,
                            modifier = Modifier.clickable(onClick = onGoToUsers).padding(6.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        items(onlineUsers.take(15), key = { it.uid }) { member ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .width(62.dp)
                                    .clickable { onSelectUser(member) },
                            ) {
                                AdminUserAvatar(member.photoData, member.fullName, size = 50.dp, showOnline = true)
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = member.fullName.substringBefore(" "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFD6E4FF),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Announcement Preview
        AdminCardSurface(onClick = onGoToConfig) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Campaign, contentDescription = null, tint = AdminBlueStart, modifier = Modifier.size(24.dp))
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Global Announcement", style = MaterialTheme.typography.titleSmall, color = Color.White)
                    Text(
                        text = appConfig.announcement.ifBlank { "No active banner — tap to post one." },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (appConfig.announcement.isNotBlank()) Color(0xFFD6E4FF) else AdminTextMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = AdminTextMuted)
            }
        }

        // APK Link Card
        AdminCardSurface(onClick = onGoToConfig) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Download, contentDescription = null, tint = AdminGold, modifier = Modifier.size(24.dp))
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("APK Download URL", style = MaterialTheme.typography.titleSmall, color = Color.White)
                    Text(
                        text = appConfig.apkDownloadUrl.ifBlank { "Not configured — tap to add link." },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (hasApk) AdminBlueStart else AdminTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (hasApk) {
                    IconButton(onClick = {
                        clipboard.setText(AnnotatedString(appConfig.apkDownloadUrl))
                        onToast("APK link copied")
                    }) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = stringResource(R.string.cd_copy), tint = AdminBlueStart)
                    }
                } else {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = AdminTextMuted)
                }
            }
        }

        // Quick Actions
        AdminCardSurface {
            Column {
                ActionMenuRow(
                    icon = Icons.Rounded.Tune,
                    tint = AdminBlueStart,
                    title = "Edit Links & Announcement",
                    onClick = onGoToConfig,
                )
                HorizontalDivider(color = AdminCardBorder.copy(alpha = 0.5f))
                ActionMenuRow(
                    icon = Icons.Rounded.Group,
                    tint = AdminOnline,
                    title = "Manage Users Directory",
                    onClick = onGoToUsers,
                )
                HorizontalDivider(color = AdminCardBorder.copy(alpha = 0.5f))
                ActionMenuRow(
                    icon = Icons.AutoMirrored.Rounded.Chat,
                    tint = AdminGold,
                    title = "Open Berry Chat App",
                    onClick = {
                        val launchIntent = context.packageManager.getLaunchIntentForPackage(BERRY_CHAT_PACKAGE)
                        if (launchIntent != null) {
                            context.startActivity(launchIntent)
                        } else {
                            onToast("Berry Chat app is not installed on this device.")
                        }
                    },
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
    }
}

@Composable
private fun KpiCard(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    AdminCardSurface(modifier = modifier, onClick = onClick) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = AdminTextMuted)
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold, fontFeatureSettings = "tnum"),
                color = valueColor,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun AccountTab(
    user: FirebaseUser,
    onSignOut: () -> Unit,
    onToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val sha1 = remember { AdminGoogleAuthHelper.getSigningSha1(context) ?: "Unavailable" }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("admin_account_tab"),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        AdminCardSurface {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AdminUserAvatar(
                    photoData = user.photoUrl?.toString(),
                    displayName = user.displayName ?: user.email ?: "Admin",
                    size = 56.dp,
                    showOnline = true,
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(user.displayName?.ifBlank { "Berry Admin" } ?: "Berry Admin", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    Text(user.email.orEmpty(), style = MaterialTheme.typography.bodySmall, color = AdminBlueStart, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("UID: ${user.uid}", style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace, fontSize = 10.sp), color = AdminTextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        Sha1InfoCard(
            sha1 = sha1,
            packageName = BERRY_ADMIN_PACKAGE,
            onToast = onToast,
        )

        AdminCardSurface {
            Column {
                ActionMenuRow(
                    icon = Icons.Rounded.Language,
                    tint = AdminBlueStart,
                    title = "Open Admin Website",
                    onClick = { openSafeHttpsUrl(context, ADMIN_WEB_URL, onToast) },
                )
                HorizontalDivider(color = AdminCardBorder.copy(alpha = 0.5f))
                ActionMenuRow(
                    icon = Icons.Rounded.OpenInNew,
                    tint = AdminGold,
                    title = "Open Firebase Console",
                    onClick = { openSafeHttpsUrl(context, FIREBASE_SETTINGS_URL, onToast) },
                )
            }
        }

        Button(
            onClick = onSignOut,
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(containerColor = AdminDangerSoft, contentColor = Color(0xFFFF8FA3)),
            border = BorderStroke(1.dp, AdminDanger.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("admin_sign_out_button"),
        ) {
            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = stringResource(R.string.cd_sign_out), modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Sign Out", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
        }

        Box(modifier = Modifier.fillMaxWidth().padding(top = 6.dp), contentAlignment = Alignment.Center) {
            Text("Berry Admin v${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.labelSmall, color = AdminTextMuted)
        }
    }
}

@Composable
private fun ActionMenuRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Text(title, style = MaterialTheme.typography.titleSmall, color = Color.White, modifier = Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = AdminTextMuted)
    }
}
