package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ADMIN_DEEP_LINK
import com.example.model.ADMIN_EMAIL
import com.example.model.AppConfig
import com.example.model.LoadState
import com.example.model.PublicProfile
import com.example.model.normalizeHttpsOrEmpty
import com.example.ui.components.BerryAvatar
import com.example.ui.components.formatLastSeen
import com.example.ui.theme.BerryTheme

@Composable
fun AdminAccessGateScreen(
    signedInEmail: String?,
    isSigningIn: Boolean,
    errorMessage: String?,
    onBack: () -> Unit,
    onSignInOrSwitch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler { onBack() }
    val colors = MaterialTheme.colorScheme
    val berry = BerryTheme.colors

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("admin_gate_screen")
            .background(Brush.verticalGradient(listOf(berry.heroStart, berry.heroEnd)))
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        IconButton(onClick = onBack, modifier = Modifier.padding(6.dp)) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = Color.White)
        }
        Box(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                color = colors.surface,
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier.fillMaxWidth().widthIn(max = 460.dp),
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(colors.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (signedInEmail == null) Icons.Rounded.AdminPanelSettings else Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(34.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = if (signedInEmail == null) "Admin Panel (/naim)" else "Admin Access Restricted",
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (signedInEmail == null) {
                            "Only verified Google Sign-In with $ADMIN_EMAIL can open the Admin Panel. Passwords are never stored inside the app."
                        } else {
                            "Signed in as $signedInEmail. Only verified $ADMIN_EMAIL is authorized to access the Admin Panel."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    if (!errorMessage.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(errorMessage, style = MaterialTheme.typography.bodySmall, color = colors.error, textAlign = TextAlign.Center)
                    }
                    Spacer(modifier = Modifier.height(22.dp))
                    Button(
                        onClick = onSignInOrSwitch,
                        enabled = !isSigningIn,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("admin_gate_signin_button"),
                    ) {
                        if (isSigningIn) {
                            CircularProgressIndicator(color = colors.onPrimary, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                        } else {
                            Text(if (signedInEmail == null) "Sign in with Google" else "Sign out & Switch Account")
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onBack,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Text("Back to Berry Chat")
                    }
                }
            }
        }
    }
}

@Composable
fun AdminPanelScreen(
    isAuthorized: Boolean,
    signedInEmail: String?,
    appConfig: AppConfig,
    usersState: LoadState<List<PublicProfile>>,
    isSaving: Boolean,
    onBack: () -> Unit,
    onSwitchAccount: () -> Unit,
    onRefreshUsers: () -> Unit,
    onSaveConfig: (AppConfig) -> Unit,
    onToggleUserDiscoverable: (uid: String, discoverable: Boolean) -> Unit,
    onOpenUserProfile: (String) -> Unit,
    onToast: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!isAuthorized) {
        AdminAccessGateScreen(
            signedInEmail = signedInEmail,
            isSigningIn = false,
            errorMessage = null,
            onBack = onBack,
            onSignInOrSwitch = onSwitchAccount,
            modifier = modifier,
        )
        return
    }

    BackHandler { onBack() }

    val colors = MaterialTheme.colorScheme
    val berry = BerryTheme.colors
    val clipboard = LocalClipboardManager.current

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Config, 1 = Users
    var userSearch by remember { mutableStateOf("") }

    var fb by remember(appConfig) { mutableStateOf(appConfig.facebookUrl) }
    var ig by remember(appConfig) { mutableStateOf(appConfig.instagramUrl) }
    var tt by remember(appConfig) { mutableStateOf(appConfig.tiktokUrl) }
    var yt by remember(appConfig) { mutableStateOf(appConfig.youtubeUrl) }
    var tg by remember(appConfig) { mutableStateOf(appConfig.telegramUrl) }
    var wa by remember(appConfig) { mutableStateOf(appConfig.whatsappNumber) }
    var ms by remember(appConfig) { mutableStateOf(appConfig.messengerUrl) }
    var apk by remember(appConfig) { mutableStateOf(appConfig.apkDownloadUrl) }
    var announcement by remember(appConfig) { mutableStateOf(appConfig.announcement) }
    var formError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        onRefreshUsers()
    }

    val allUsers = (usersState as? LoadState.Success)?.data.orEmpty()
    val onlineCount = allUsers.count { it.online }
    val hiddenCount = allUsers.count { !it.discoverable }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("admin_panel_screen")
            .background(colors.background)
            .statusBarsPadding()
            .imePadding(),
    ) {
        // Header
        Surface(color = Color.Transparent) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(berry.heroStart, berry.heroEnd)))
                    .padding(horizontal = 6.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("admin_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = Color.White)
                }
                Spacer(modifier = Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, tint = berry.neonCyan, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Admin Panel", style = MaterialTheme.typography.titleLarge, color = Color.White)
                    }
                    Text(
                        text = "$ADMIN_EMAIL • Verified",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.8f),
                    )
                }
                IconButton(onClick = onRefreshUsers, modifier = Modifier.testTag("admin_refresh_button")) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh users", tint = Color.White)
                }
            }
        }

        // Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FilterChip(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                label = { Text("Links & App") },
                leadingIcon = { Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("admin_tab_config"),
            )
            FilterChip(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                label = { Text("Users (${allUsers.size})") },
                leadingIcon = { Icon(Icons.Rounded.Group, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("admin_tab_users"),
            )
        }
        HorizontalDivider(color = colors.outlineVariant)

        if (selectedTab == 0) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // KPI Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AdminStatCard("Total Users", allUsers.size.toString(), colors.primary, Modifier.weight(1f))
                    AdminStatCard("Online", onlineCount.toString(), berry.onlineDot, Modifier.weight(1f))
                    AdminStatCard("Hidden", hiddenCount.toString(), berry.warning, Modifier.weight(1f))
                }

                // Deep Link Shortcut Card
                Surface(color = colors.surface, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Admin Deep Link", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                            Text(ADMIN_DEEP_LINK, style = MaterialTheme.typography.titleSmall, color = colors.primary)
                        }
                        IconButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(ADMIN_DEEP_LINK))
                                onToast("Copied $ADMIN_DEEP_LINK")
                            },
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = stringResource(R.string.cd_copy), tint = colors.primary)
                        }
                    }
                }

                // Social Links Editor
                Surface(color = colors.surface, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Social & Contact Links", style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                        Text(
                            text = "Shown to users in Settings & Login. Only https:// URLs are accepted.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                        AdminUrlField("Facebook URL", fb) { fb = it }
                        AdminUrlField("Instagram URL", ig) { ig = it }
                        AdminUrlField("TikTok URL", tt) { tt = it }
                        AdminUrlField("YouTube Channel URL", yt) { yt = it }
                        AdminUrlField("Telegram URL", tg) { tg = it }
                        OutlinedTextField(
                            value = wa,
                            onValueChange = { if (it.length <= 24) wa = it },
                            label = { Text("WhatsApp Number") },
                            placeholder = { Text("+8801710498589") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        AdminUrlField("Messenger URL", ms) { ms = it }
                    }
                }

                // APK Download Link
                Surface(color = colors.surface, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Download, contentDescription = null, tint = colors.primary, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("APK Download Link", style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                        }
                        Text(
                            text = "Export the APK from AI Studio ⚙️ Settings, upload it to Google Drive or GitHub Releases, and paste the https:// link here to show a Download APK button inside Settings for users.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                        AdminUrlField("Hosted APK URL (Optional)", apk) { apk = it }
                    }
                }

                // Announcement Banner
                Surface(color = colors.surface, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Campaign, contentDescription = null, tint = colors.primary, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Global Announcement", style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                        }
                        OutlinedTextField(
                            value = announcement,
                            onValueChange = { if (it.length <= 240) announcement = it },
                            label = { Text("Notice Banner (leave blank to hide)") },
                            maxLines = 3,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("admin_announcement_input"),
                        )
                    }
                }

                if (!formError.isNullOrBlank()) {
                    Text(formError!!, style = MaterialTheme.typography.bodySmall, color = colors.error)
                }

                Button(
                    onClick = {
                        val validated = run {
                            val fbR = normalizeHttpsOrEmpty(fb).getOrElse { formError = "Facebook: ${it.message}"; return@run null }
                            val igR = normalizeHttpsOrEmpty(ig).getOrElse { formError = "Instagram: ${it.message}"; return@run null }
                            val ttR = normalizeHttpsOrEmpty(tt).getOrElse { formError = "TikTok: ${it.message}"; return@run null }
                            val ytR = normalizeHttpsOrEmpty(yt).getOrElse { formError = "YouTube: ${it.message}"; return@run null }
                            val tgR = normalizeHttpsOrEmpty(tg).getOrElse { formError = "Telegram: ${it.message}"; return@run null }
                            val msR = normalizeHttpsOrEmpty(ms).getOrElse { formError = "Messenger: ${it.message}"; return@run null }
                            val apkR = normalizeHttpsOrEmpty(apk).getOrElse { formError = "APK URL: ${it.message}"; return@run null }
                            AppConfig(
                                facebookUrl = fbR,
                                instagramUrl = igR,
                                tiktokUrl = ttR,
                                youtubeUrl = ytR,
                                telegramUrl = tgR,
                                whatsappNumber = wa.trim().take(24),
                                messengerUrl = msR,
                                apkDownloadUrl = apkR,
                                announcement = announcement.trim().take(240),
                            )
                        }
                        if (validated != null) {
                            formError = null
                            onSaveConfig(validated)
                        }
                    },
                    enabled = !isSaving,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.primary),
                    modifier = Modifier.fillMaxWidth().height(54.dp).testTag("admin_save_config_button"),
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(color = colors.onPrimary, strokeWidth = 2.5.dp, modifier = Modifier.size(22.dp))
                    } else {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Save Changes to Cloud", style = MaterialTheme.typography.labelLarge)
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        } else {
            // Users Tab
            Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
                OutlinedTextField(
                    value = userSearch,
                    onValueChange = { userSearch = it },
                    placeholder = { Text("Filter users by name or @username") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                )
                when (usersState) {
                    is LoadState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                    is LoadState.Error -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(usersState.message, color = colors.error, textAlign = TextAlign.Center)
                    }
                    is LoadState.Success -> {
                        val q = userSearch.trim().lowercase()
                        val filtered = if (q.isEmpty()) allUsers else allUsers.filter {
                            it.fullNameLower.contains(q) || it.username.contains(q.removePrefix("@"))
                        }
                        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                            items(filtered, key = { it.uid }) { user ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenUserProfile(user.uid) }
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    BerryAvatar(
                                        photoData = user.photoData,
                                        displayName = user.fullName,
                                        size = 46.dp,
                                        showOnline = user.online,
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(user.fullName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            text = "@${user.username} • ${formatLastSeen(user.online, true, user.lastSeen)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = if (user.discoverable) "Public" else "Hidden",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (user.discoverable) berry.onlineDot else berry.warning,
                                        )
                                        Switch(
                                            checked = user.discoverable,
                                            onCheckedChange = { onToggleUserDiscoverable(user.uid, it) },
                                        )
                                    }
                                }
                                HorizontalDivider(color = colors.outlineVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminStatCard(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(18.dp), modifier = modifier) {
        Column(modifier = Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold, fontFeatureSettings = "tnum"),
                color = accent,
            )
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AdminUrlField(label: String, value: String, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { if (it.length <= 300) onValueChange(it) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth(),
    )
}
