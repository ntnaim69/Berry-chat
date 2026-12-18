package com.example.admin.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.admin.R
import com.example.admin.model.AdminAppConfig
import com.example.admin.model.AdminUserProfile
import com.example.admin.model.LoadState
import com.example.admin.model.UserFilter
import com.example.admin.model.normalizeHttpsOrEmpty
import com.example.admin.ui.components.AdminCardSurface
import com.example.admin.ui.components.AdminGradientButton
import com.example.admin.ui.components.AdminUserAvatar
import com.example.admin.ui.components.formatLastSeen
import com.example.admin.ui.components.formatTimestamp
import com.example.admin.ui.components.openSafeHttpsUrl
import com.example.admin.ui.theme.AdminAmber
import com.example.admin.ui.theme.AdminBlue
import com.example.admin.ui.theme.AdminBlueStart
import com.example.admin.ui.theme.AdminCard
import com.example.admin.ui.theme.AdminCardBorder
import com.example.admin.ui.theme.AdminDanger
import com.example.admin.ui.theme.AdminDangerSoft
import com.example.admin.ui.theme.AdminInputBg
import com.example.admin.ui.theme.AdminNavy
import com.example.admin.ui.theme.AdminOnline
import com.example.admin.ui.theme.AdminTextMuted

@Composable
private fun adminTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = AdminInputBg,
    unfocusedContainerColor = AdminInputBg,
    focusedBorderColor = AdminBlueStart,
    unfocusedBorderColor = AdminCardBorder,
    focusedLabelColor = AdminBlueStart,
    unfocusedLabelColor = AdminTextMuted,
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    cursorColor = AdminBlueStart,
)

@Composable
fun AdminConfigTab(
    appConfig: AdminAppConfig,
    isSaving: Boolean,
    onReload: () -> Unit,
    onSave: (AdminAppConfig) -> Unit,
    onToast: (String) -> Unit,
) {
    val context = LocalContext.current
    var announcement by remember(appConfig) { mutableStateOf(appConfig.announcement) }
    var apkUrl by remember(appConfig) { mutableStateOf(appConfig.apkDownloadUrl) }
    var fb by remember(appConfig) { mutableStateOf(appConfig.facebookUrl) }
    var ig by remember(appConfig) { mutableStateOf(appConfig.instagramUrl) }
    var tt by remember(appConfig) { mutableStateOf(appConfig.tiktokUrl) }
    var yt by remember(appConfig) { mutableStateOf(appConfig.youtubeUrl) }
    var tg by remember(appConfig) { mutableStateOf(appConfig.telegramUrl) }
    var ms by remember(appConfig) { mutableStateOf(appConfig.messengerUrl) }
    var wa by remember(appConfig) { mutableStateOf(appConfig.whatsappNumber) }
    var formError by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("admin_config_tab"),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Announcement card
        AdminCardSurface {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Campaign, contentDescription = null, tint = AdminBlueStart, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Global Announcement", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    }
                    Text("${announcement.length} / 240", style = MaterialTheme.typography.labelSmall, color = AdminTextMuted)
                }
                OutlinedTextField(
                    value = announcement,
                    onValueChange = { if (it.length <= 240) announcement = it },
                    placeholder = { Text("Shown at top of Chats (blank to hide)", color = AdminTextMuted) },
                    maxLines = 3,
                    trailingIcon = if (announcement.isNotEmpty()) {
                        {
                            IconButton(onClick = { announcement = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_clear), tint = AdminTextMuted)
                            }
                        }
                    } else null,
                    shape = RoundedCornerShape(14.dp),
                    colors = adminTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("cfg_announcement_input"),
                )
            }
        }

        // APK URL card
        AdminCardSurface {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Download, contentDescription = null, tint = AdminBlueStart, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("APK Download Link", style = MaterialTheme.typography.titleMedium, color = Color.White)
                }
                OutlinedTextField(
                    value = apkUrl,
                    onValueChange = { if (it.length <= 300) apkUrl = it },
                    label = { Text("Hosted APK URL (https://)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    trailingIcon = if (apkUrl.trim().startsWith("https://")) {
                        {
                            IconButton(onClick = { openSafeHttpsUrl(context, apkUrl, onToast) }) {
                                Icon(Icons.Rounded.OpenInNew, contentDescription = stringResource(R.string.cd_open_link), tint = AdminBlueStart)
                            }
                        }
                    } else null,
                    shape = RoundedCornerShape(14.dp),
                    colors = adminTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("cfg_apk_input"),
                )
            }
        }

        // Social Links card
        AdminCardSurface {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Link, contentDescription = null, tint = AdminBlueStart, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Social & Contact Links", style = MaterialTheme.typography.titleMedium, color = Color.White)
                }
                Text(
                    text = "Synced live to Berry Chat Login & Settings. Use https:// URLs only.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AdminTextMuted,
                )
                UrlInputField("Facebook URL", fb) { fb = it }
                UrlInputField("Instagram URL", ig) { ig = it }
                UrlInputField("TikTok URL", tt) { tt = it }
                UrlInputField("YouTube URL", yt) { yt = it }
                UrlInputField("Telegram URL", tg) { tg = it }
                UrlInputField("Messenger URL", ms) { ms = it }
                OutlinedTextField(
                    value = wa,
                    onValueChange = { if (it.length <= 24) wa = it },
                    label = { Text("WhatsApp Number") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    shape = RoundedCornerShape(14.dp),
                    colors = adminTextFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        Text(
            text = if (appConfig.existsInCloud) "Last updated: ${formatTimestamp(appConfig.updatedAt)}" else "Using default values (not saved to cloud yet)",
            style = MaterialTheme.typography.labelSmall,
            color = AdminTextMuted,
            modifier = Modifier.padding(horizontal = 4.dp),
        )

        if (!formError.isNullOrBlank()) {
            Surface(
                color = AdminDangerSoft,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, AdminDanger.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(formError!!, style = MaterialTheme.typography.bodySmall, color = Color(0xFFFFB3C0), modifier = Modifier.padding(12.dp))
            }
        }

        AdminGradientButton(
            text = "Save Changes to Cloud",
            loading = isSaving,
            onClick = {
                val validated = run {
                    val fbR = normalizeHttpsOrEmpty(fb).getOrElse { formError = "Facebook: ${it.message}"; return@run null }
                    val igR = normalizeHttpsOrEmpty(ig).getOrElse { formError = "Instagram: ${it.message}"; return@run null }
                    val ttR = normalizeHttpsOrEmpty(tt).getOrElse { formError = "TikTok: ${it.message}"; return@run null }
                    val ytR = normalizeHttpsOrEmpty(yt).getOrElse { formError = "YouTube: ${it.message}"; return@run null }
                    val tgR = normalizeHttpsOrEmpty(tg).getOrElse { formError = "Telegram: ${it.message}"; return@run null }
                    val msR = normalizeHttpsOrEmpty(ms).getOrElse { formError = "Messenger: ${it.message}"; return@run null }
                    val apkR = normalizeHttpsOrEmpty(apkUrl).getOrElse { formError = "APK URL: ${it.message}"; return@run null }
                    AdminAppConfig(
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
                    onSave(validated)
                }
            },
            modifier = Modifier.testTag("cfg_save_button"),
        )

        OutlinedButton(
            onClick = {
                formError = null
                onReload()
            },
            shape = RoundedCornerShape(50),
            border = BorderStroke(1.dp, AdminCardBorder),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("cfg_reload_button"),
        ) {
            Text("Reload from Cloud", color = Color.White)
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun UrlInputField(label: String, value: String, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { if (it.length <= 300) onValueChange(it) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        shape = RoundedCornerShape(14.dp),
        colors = adminTextFieldColors(),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
fun AdminUsersTab(
    usersState: LoadState<List<AdminUserProfile>>,
    updatingIds: Set<String>,
    onRetry: () -> Unit,
    onToggleDiscoverable: (uid: String, discoverable: Boolean) -> Unit,
    onSelectUser: (AdminUserProfile) -> Unit,
) {
    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(UserFilter.All) }

    Column(modifier = Modifier.fillMaxSize().testTag("admin_users_tab")) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search name or @username…", color = AdminTextMuted) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = stringResource(R.string.cd_search), tint = AdminTextMuted) },
                trailingIcon = if (search.isNotEmpty()) {
                    {
                        IconButton(onClick = { search = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_clear), tint = AdminTextMuted)
                        }
                    }
                } else null,
                singleLine = true,
                shape = RoundedCornerShape(50),
                colors = adminTextFieldColors(),
                modifier = Modifier.fillMaxWidth().testTag("users_search_input"),
            )

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                UserFilter.entries.forEach { item ->
                    val selected = filter == item
                    FilterChip(
                        selected = selected,
                        onClick = { filter = item },
                        label = { Text(item.label) },
                        shape = RoundedCornerShape(50),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AdminBlue,
                            selectedLabelColor = Color.White,
                            containerColor = AdminCard,
                            labelColor = AdminTextMuted,
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = AdminCardBorder,
                            selectedBorderColor = AdminBlueStart,
                        ),
                    )
                }
            }
        }

        when (usersState) {
            is LoadState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = AdminBlueStart)
            }
            is LoadState.Error -> Column(
                modifier = Modifier.fillMaxSize().padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(usersState.message, color = Color(0xFFFFB3C0), textAlign = TextAlign.Center)
                Spacer(modifier = Modifier.height(12.dp))
                Button(onClick = onRetry, shape = RoundedCornerShape(50)) {
                    Text("Retry")
                }
            }
            is LoadState.Success -> {
                val term = search.trim().lowercase().removePrefix("@")
                val filtered = usersState.data.filter { u ->
                    val matchesFilter = when (filter) {
                        UserFilter.All -> true
                        UserFilter.Online -> u.online
                        UserFilter.Visible -> u.discoverable
                        UserFilter.Hidden -> !u.discoverable
                        UserFilter.Banned -> u.banned
                    }
                    val matchesTerm = term.isEmpty() || u.fullNameLower.contains(term) || u.username.lowercase().contains(term)
                    matchesFilter && matchesTerm
                }

                if (filtered.isEmpty()) {
                    Box(Modifier.fillMaxSize().padding(28.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = if (usersState.data.isEmpty()) "No registered profiles yet." else "No users match your filter.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = AdminTextMuted,
                            textAlign = TextAlign.Center,
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(filtered, key = { it.uid }) { user ->
                            AdminCardSurface(onClick = { onSelectUser(user) }) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 72.dp)
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    AdminUserAvatar(
                                        photoData = user.photoData,
                                        displayName = user.fullName,
                                        size = 46.dp,
                                        showOnline = user.online,
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(
                                                text = user.fullName,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false),
                                            )
                                            if (user.banned) {
                                                Surface(
                                                    color = AdminDangerSoft,
                                                    shape = RoundedCornerShape(50),
                                                    border = BorderStroke(1.dp, AdminDanger.copy(alpha = 0.55f)),
                                                ) {
                                                    Text(
                                                        text = "BANNED",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.ExtraBold),
                                                        color = Color(0xFFFF8FA3),
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                    )
                                                }
                                            }
                                        }
                                        if (user.username.isNotBlank()) {
                                            Text(
                                                text = "@${user.username}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = AdminBlueStart,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        Text(
                                            text = formatLastSeen(user.online, user.lastSeen),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (user.online) AdminOnline else AdminTextMuted,
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = if (user.discoverable) "Visible" else "Hidden",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (user.discoverable) AdminOnline else AdminAmber,
                                        )
                                        Switch(
                                            checked = user.discoverable,
                                            enabled = !updatingIds.contains(user.uid),
                                            onCheckedChange = { onToggleDiscoverable(user.uid, it) },
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = Color.White,
                                                checkedTrackColor = AdminBlue,
                                                uncheckedThumbColor = AdminTextMuted,
                                                uncheckedTrackColor = AdminInputBg,
                                            ),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminUserDetailSheet(
    user: AdminUserProfile,
    isSelf: Boolean = false,
    isUpdating: Boolean,
    onDismiss: () -> Unit,
    onToggleDiscoverable: (Boolean) -> Unit,
    onSetBanned: (Boolean, String?) -> Unit = { _, _ -> },
    onToast: (String) -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showBanDialog by remember { mutableStateOf(false) }
    var banReasonDraft by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = AdminNavy,
        contentColor = Color.White,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AdminUserAvatar(
                photoData = user.photoData,
                displayName = user.fullName,
                size = 84.dp,
                showOnline = user.online,
            )
            Text(user.fullName, style = MaterialTheme.typography.headlineSmall, color = Color.White)
            if (user.username.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clickable {
                            clipboard.setText(AnnotatedString("@${user.username}"))
                            onToast("Copied @${user.username}")
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Text("@${user.username}", style = MaterialTheme.typography.bodyMedium, color = AdminBlueStart)
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(Icons.Rounded.ContentCopy, contentDescription = stringResource(R.string.cd_copy), tint = AdminBlueStart, modifier = Modifier.size(16.dp))
                }
            }
            if (user.bio.isNotBlank()) {
                Text(user.bio, style = MaterialTheme.typography.bodyMedium, color = Color(0xFFD6E4FF), textAlign = TextAlign.Center)
            }
            HorizontalDivider(color = AdminCardBorder)
            DetailRow("Presence", formatLastSeen(user.online, user.lastSeen), if (user.online) AdminOnline else Color.White)
            DetailRow("Show Online Status", if (user.showOnlineStatus) "Enabled" else "Hidden", Color.White)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Discoverable in Search", style = MaterialTheme.typography.titleSmall, color = Color.White)
                    Text("Allow users to find this account", style = MaterialTheme.typography.bodySmall, color = AdminTextMuted)
                }
                Switch(
                    checked = user.discoverable,
                    enabled = !isUpdating,
                    onCheckedChange = onToggleDiscoverable,
                )
            }
            if (user.banned) {
                Surface(
                    color = AdminDangerSoft,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, AdminDanger.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "Account Banned",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFFFF8FA3),
                        )
                        if (!user.banReason.isNullOrBlank()) {
                            Text(
                                text = "Reason: ${user.banReason}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White,
                            )
                        }
                    }
                }
            }
            if (!isSelf) {
                if (user.banned) {
                    OutlinedButton(
                        onClick = { onSetBanned(false, null) },
                        enabled = !isUpdating,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, AdminOnline.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("admin_unban_user_button"),
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = AdminOnline, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Unban User", color = AdminOnline, fontWeight = FontWeight.Bold)
                    }
                } else {
                    Button(
                        onClick = {
                            banReasonDraft = ""
                            showBanDialog = true
                        },
                        enabled = !isUpdating,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AdminDanger,
                            contentColor = Color.White,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("admin_ban_user_button"),
                    ) {
                        Icon(Icons.Rounded.Block, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Ban User", fontWeight = FontWeight.Bold)
                    }
                }
            }
            Surface(
                color = AdminInputBg,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, AdminCardBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("User UID", style = MaterialTheme.typography.labelSmall, color = AdminTextMuted)
                        Text(user.uid, style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, fontSize = 11.sp), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = {
                        clipboard.setText(AnnotatedString(user.uid))
                        onToast("UID copied")
                    }) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = stringResource(R.string.cd_copy), tint = AdminBlueStart)
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }

    if (showBanDialog) {
        AlertDialog(
            onDismissRequest = { showBanDialog = false },
            containerColor = AdminNavy,
            titleContentColor = Color.White,
            textContentColor = Color.White,
            title = { Text("Ban ${user.fullName}?", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "This user will be blocked from sending or reading messages until you unban them.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AdminTextMuted,
                    )
                    OutlinedTextField(
                        value = banReasonDraft,
                        onValueChange = { if (it.length <= 200) banReasonDraft = it },
                        label = { Text("Reason (optional)") },
                        placeholder = { Text("Shown on the suspended screen", color = AdminTextMuted) },
                        supportingText = { Text("${banReasonDraft.length}/200", color = AdminTextMuted) },
                        maxLines = 3,
                        shape = RoundedCornerShape(14.dp),
                        colors = adminTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_ban_reason_input"),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showBanDialog = false
                        onSetBanned(true, banReasonDraft.trim().take(200).ifEmpty { null })
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AdminDanger, contentColor = Color.White),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.testTag("admin_confirm_ban_button"),
                ) {
                    Text("Ban User", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showBanDialog = false }) {
                    Text("Cancel", color = AdminTextMuted)
                }
            },
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String, valueColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = AdminTextMuted)
        Text(value, style = MaterialTheme.typography.titleSmall, color = valueColor)
    }
}
