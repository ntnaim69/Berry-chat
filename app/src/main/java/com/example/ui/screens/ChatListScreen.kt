package com.example.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.ChatListItem
import com.example.model.LoadState
import com.example.model.MessageType
import com.example.model.PublicProfile
import com.example.ui.components.AnnouncementBanner
import com.example.ui.components.BerryAvatar
import com.example.ui.components.BerryLogoBadge
import com.example.ui.components.OfflineBanner
import com.example.ui.components.formatChatListTime
import com.example.ui.theme.BerryTheme

@Composable
fun ChatListScreen(
    myProfile: PublicProfile,
    blockedUids: Set<String>,
    isOnline: Boolean,
    chatItemsState: LoadState<List<ChatListItem>>,
    discoverablePeople: List<PublicProfile>,
    searchQuery: String,
    searchResults: List<PublicProfile>,
    isSearching: Boolean,
    selectedPartnerUid: String? = null,
    announcement: String = "",
    onSearchQueryChange: (String) -> Unit,
    onOpenChat: (String) -> Unit,
    onOpenOwnProfile: () -> Unit,
    onOpenUserProfile: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenUserMenu: (uid: String, profile: PublicProfile?, hasConversation: Boolean) -> Unit,
    onCopyUsername: (String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val berry = BerryTheme.colors
    val searchFocus = remember { FocusRequester() }
    val clipboard = LocalClipboardManager.current

    val allChats = (chatItemsState as? LoadState.Success)?.data.orEmpty()
    val conversationPartnerIds = remember(allChats) { allChats.map { it.partnerUid }.toSet() }

    val filteredChats = remember(allChats, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) allChats
        else allChats.filter { item ->
            val name = item.partner?.fullNameLower.orEmpty()
            val handle = item.partner?.username.orEmpty()
            val preview = item.conversation.lastMessageText.lowercase()
            name.contains(q) || handle.contains(q.removePrefix("@")) || preview.contains(q)
        }
    }

    val activePeople = remember(allChats, discoverablePeople, blockedUids) {
        val merged = linkedMapOf<String, PublicProfile>()
        allChats.mapNotNull { it.partner }
            .filter { it.online && it.showOnlineStatus && !blockedUids.contains(it.uid) }
            .forEach { merged[it.uid] = it }
        discoverablePeople
            .filter { it.online && it.showOnlineStatus && !blockedUids.contains(it.uid) }
            .forEach { merged.putIfAbsent(it.uid, it) }
        merged.values.toList()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("chat_list_screen")
            .background(colors.surface)
            .statusBarsPadding(),
    ) {
        OfflineBanner(visible = !isOnline)

        var dismissedAnnouncement by remember { mutableStateOf("") }
        if (announcement.isNotBlank() && dismissedAnnouncement != announcement) {
            AnnouncementBanner(
                text = announcement,
                onDismiss = { dismissedAnnouncement = announcement },
            )
        }

        // Messenger-style Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onOpenOwnProfile)
                    .testTag("chatlist_own_avatar_button"),
                contentAlignment = Alignment.Center,
            ) {
                BerryAvatar(
                    photoData = myProfile.photoData,
                    displayName = myProfile.fullName,
                    size = 40.dp,
                    showOnline = myProfile.showOnlineStatus,
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                BerryLogoBadge(size = 28.dp, glow = false)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Chats",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = colors.onSurface,
                )
            }
            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.testTag("chatlist_settings_button"),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(berry.searchBarBg),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = stringResource(R.string.cd_settings),
                        tint = colors.onSurface,
                        modifier = Modifier.size(21.dp),
                    )
                }
            }
        }

        // Rounded Pill Search Bar
        Surface(
            color = berry.searchBarBg,
            shape = RoundedCornerShape(50),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .height(48.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = stringResource(R.string.cd_search),
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = "Search name, @username, or chats",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.onSurface),
                        cursorBrush = SolidColor(colors.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(searchFocus)
                            .testTag("chatlist_search_input"),
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { onSearchQueryChange("") },
                        modifier = Modifier.testTag("chatlist_search_clear"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_cancel),
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            if (searchQuery.isNotBlank()) {
                item(key = "people_header") {
                    SectionLabel("PEOPLE", isLoading = isSearching)
                }
                if (!isSearching && searchResults.isEmpty()) {
                    item(key = "people_empty") {
                        Text(
                            text = "No matching users found. Try an exact @username.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                        )
                    }
                } else {
                    items(searchResults, key = { "person_${it.uid}" }) { user ->
                        PersonSearchRow(
                            profile = user,
                            isBlocked = blockedUids.contains(user.uid),
                            onMessage = { onOpenChat(user.uid) },
                            onMore = {
                                onOpenUserMenu(user.uid, user, conversationPartnerIds.contains(user.uid))
                            },
                        )
                    }
                }

                if (filteredChats.isNotEmpty()) {
                    item(key = "chats_header") {
                        Spacer(modifier = Modifier.height(8.dp))
                        SectionLabel("CONVERSATIONS")
                    }
                    items(filteredChats, key = { "fchat_${it.conversation.id}" }) { item ->
                        ConversationRow(
                            item = item,
                            myUid = myProfile.uid,
                            isSelected = item.partnerUid == selectedPartnerUid,
                            onClick = { onOpenChat(item.partnerUid) },
                            onLongClick = { onOpenUserMenu(item.partnerUid, item.partner, true) },
                        )
                    }
                }
            } else {
                // Active Now Strip
                item(key = "active_strip") {
                    ActiveNowStrip(
                        myProfile = myProfile,
                        activePeople = activePeople,
                        onOpenOwnProfile = onOpenOwnProfile,
                        onOpenChat = onOpenChat,
                    )
                }

                when (chatItemsState) {
                    is LoadState.Loading -> {
                        item(key = "loading_chats") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(color = colors.primary)
                            }
                        }
                    }

                    is LoadState.Error -> {
                        item(key = "error_chats") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    text = chatItemsState.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.error,
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Button(onClick = onRetry, shape = RoundedCornerShape(50)) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Retry")
                                }
                            }
                        }
                    }

                    is LoadState.Success -> {
                        if (allChats.isEmpty()) {
                            item(key = "empty_card") {
                                EmptyChatsCard(
                                    username = myProfile.username,
                                    onCopy = {
                                        clipboard.setText(AnnotatedString("@${myProfile.username}"))
                                        onCopyUsername(myProfile.username)
                                    },
                                    onFindPeople = { runCatching { searchFocus.requestFocus() } },
                                )
                            }
                            if (discoverablePeople.isNotEmpty()) {
                                item(key = "suggested_header") {
                                    SectionLabel("PEOPLE ON BERRY CHAT")
                                }
                                items(discoverablePeople.take(10), key = { "sug_${it.uid}" }) { user ->
                                    PersonSearchRow(
                                        profile = user,
                                        isBlocked = blockedUids.contains(user.uid),
                                        onMessage = { onOpenChat(user.uid) },
                                        onMore = { onOpenUserMenu(user.uid, user, false) },
                                    )
                                }
                            }
                        } else {
                            items(allChats, key = { it.conversation.id }) { item ->
                                ConversationRow(
                                    item = item,
                                    myUid = myProfile.uid,
                                    isSelected = item.partnerUid == selectedPartnerUid,
                                    onClick = { onOpenChat(item.partnerUid) },
                                    onLongClick = { onOpenUserMenu(item.partnerUid, item.partner, true) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveNowStrip(
    myProfile: PublicProfile,
    activePeople: List<PublicProfile>,
    onOpenOwnProfile: () -> Unit,
    onOpenChat: (String) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val berry = BerryTheme.colors
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "me_story") {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(64.dp)
                    .clickable(onClick = onOpenOwnProfile),
            ) {
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .border(
                            width = 2.dp,
                            brush = Brush.linearGradient(listOf(berry.neonCyan, colors.primary)),
                            shape = CircleShape,
                        )
                        .padding(3.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    BerryAvatar(
                        photoData = myProfile.photoData,
                        displayName = myProfile.fullName,
                        size = 52.dp,
                        showOnline = myProfile.showOnlineStatus,
                    )
                }
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = "You",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        items(activePeople, key = { "act_${it.uid}" }) { person ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(64.dp)
                    .clickable { onOpenChat(person.uid) },
            ) {
                BerryAvatar(
                    photoData = person.photoData,
                    displayName = person.fullName,
                    size = 58.dp,
                    showOnline = true,
                )
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = person.fullName.substringBefore(" "),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
    HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.6f))
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ConversationRow(
    item: ChatListItem,
    myUid: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val berry = BerryTheme.colors
    val conv = item.conversation
    val partner = item.partner
    val name = partner?.fullName?.ifBlank { "Berry Member" } ?: "Berry Member"
    val unread = conv.unreadCountFor(myUid)
    val isUnread = unread > 0L
    val isTyping = conv.partnerTyping(myUid)
    val isFromMe = conv.lastSenderUid == myUid
    val isBlocked = conv.blockedByUid(myUid) || conv.blockedByUid(item.partnerUid)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isSelected) colors.primaryContainer.copy(alpha = 0.35f) else Color.Transparent)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 10.dp)
            .testTag("conversation_row_${item.partnerUid}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BerryAvatar(
            photoData = partner?.photoData,
            displayName = name,
            size = 56.dp,
            showOnline = partner?.online == true && partner.showOnlineStatus,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = if (isUnread) FontWeight.Bold else FontWeight.SemiBold,
                    ),
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = formatChatListTime(conv.lastMessageAt),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = if (isUnread) colors.primary else colors.onSurfaceVariant,
                    fontWeight = if (isUnread) FontWeight.Bold else FontWeight.Normal,
                )
            }
            Spacer(modifier = Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isTyping) {
                    Text(
                        text = "typing…",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontStyle = FontStyle.Italic,
                        ),
                        color = colors.primary,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    val icon = when (conv.lastMessageType) {
                        MessageType.IMAGE -> Icons.Rounded.Image
                        MessageType.VOICE -> Icons.Rounded.Mic
                        MessageType.FILE -> Icons.Rounded.AttachFile
                        MessageType.DELETED -> Icons.Rounded.Block
                        else -> null
                    }
                    if (icon != null) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    val prefix = if (isFromMe && conv.lastMessageType != MessageType.DELETED) "You: " else ""
                    val previewText = when {
                        isBlocked && conv.lastMessageText.isBlank() -> "Blocked conversation"
                        conv.lastMessageText.isBlank() -> "Say hello!"
                        else -> "$prefix${conv.lastMessageText}"
                    }
                    Text(
                        text = previewText,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = if (isUnread) FontWeight.SemiBold else FontWeight.Normal,
                            fontStyle = if (conv.lastMessageType == MessageType.DELETED) FontStyle.Italic else FontStyle.Normal,
                        ),
                        color = if (isUnread) colors.onSurface else colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (isUnread) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .widthIn(min = 22.dp)
                            .height(22.dp)
                            .clip(CircleShape)
                            .background(berry.unreadBadge)
                            .padding(horizontal = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (unread > 99) "99+" else unread.toString(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                            ),
                            color = Color.White,
                        )
                    }
                }
            }
        }
        IconButton(
            onClick = onLongClick,
            modifier = Modifier.testTag("conversation_menu_${item.partnerUid}"),
        ) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = stringResource(R.string.cd_more_options),
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun PersonSearchRow(
    profile: PublicProfile,
    isBlocked: Boolean,
    onMessage: () -> Unit,
    onMore: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onMessage)
            .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp)
            .testTag("person_row_${profile.uid}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BerryAvatar(
            photoData = profile.photoData,
            displayName = profile.fullName,
            size = 48.dp,
            showOnline = profile.online && profile.showOnlineStatus,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = profile.fullName,
                style = MaterialTheme.typography.titleSmall,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (isBlocked) "@${profile.username} • Blocked" else "@${profile.username}",
                style = MaterialTheme.typography.bodySmall,
                color = if (isBlocked) colors.error else colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Surface(
            color = colors.primaryContainer,
            shape = RoundedCornerShape(50),
        ) {
            Text(
                text = "Message",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = colors.primary,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
        IconButton(onClick = onMore) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = stringResource(R.string.cd_more_options),
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun EmptyChatsCard(
    username: String,
    onCopy: () -> Unit,
    onFindPeople: () -> Unit,
) {
    val berry = BerryTheme.colors
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
    ) {
        Column(
            modifier = Modifier
                .background(Brush.linearGradient(listOf(berry.heroStart, berry.heroEnd)))
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BerryLogoBadge(size = 56.dp, glow = true)
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Start your first chat",
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Share your @username with friends or search above to begin a private conversation.",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.85f),
            )
            Spacer(modifier = Modifier.height(14.dp))
            Surface(
                color = Color.White.copy(alpha = 0.14f),
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onCopy)
                    .testTag("empty_copy_username_button"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "@$username",
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = stringResource(R.string.cd_copy),
                        tint = berry.neonCyan,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Button(
                onClick = onFindPeople,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = colors.primary,
                ),
                modifier = Modifier.testTag("empty_find_people_button"),
            ) {
                Icon(Icons.Rounded.PersonSearch, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Find People", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun SectionLabel(title: String, isLoading: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
            ),
            color = colors.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        if (isLoading) {
            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
        }
    }
}
