package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.example.ui.components.BerryLogoMark
import com.example.ui.components.BerryWordmark
import com.example.ui.components.OfflineBanner
import com.example.ui.components.formatChatListTime
import com.example.ui.components.formatLastSeen
import com.example.ui.theme.BadgeRed
import com.example.ui.theme.BerryBlue
import com.example.ui.theme.BerryMessengerEnd
import com.example.ui.theme.BerryMessengerStart
import com.example.ui.theme.BerryNeonBlue
import com.example.ui.theme.BerryNeonCyan
import com.example.ui.theme.CardNavy
import com.example.ui.theme.DarkBorder
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.InkMutedBlue
import com.example.ui.theme.ObsidianNavy

private enum class HomeSubTab { CHATS, ACTIVE }
private enum class HomeBottomTab { HOME, PEOPLE, CHATS }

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
    val searchFocus = remember { FocusRequester() }
    val clipboard = LocalClipboardManager.current

    var subTab by remember { mutableStateOf(HomeSubTab.CHATS) }
    var bottomTab by remember { mutableStateOf(HomeBottomTab.HOME) }
    var searchOpen by remember { mutableStateOf(searchQuery.isNotBlank()) }
    var dismissedAnnouncement by remember { mutableStateOf("") }

    LaunchedEffect(searchOpen) {
        if (searchOpen) {
            runCatching { searchFocus.requestFocus() }
        }
    }

    val allChats = (chatItemsState as? LoadState.Success)?.data.orEmpty()
    val conversationPartnerIds = remember(allChats) { allChats.map { it.partnerUid }.toSet() }
    val totalUnread = remember(allChats, myProfile.uid) {
        allChats.sumOf { it.conversation.unreadCountFor(myProfile.uid) }
    }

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

    val stripPeople = remember(activePeople, allChats, discoverablePeople, blockedUids) {
        val merged = linkedMapOf<String, PublicProfile>()
        activePeople.forEach { merged[it.uid] = it }
        allChats.mapNotNull { it.partner }
            .filter { !blockedUids.contains(it.uid) }
            .forEach { merged.putIfAbsent(it.uid, it) }
        discoverablePeople
            .filter { !blockedUids.contains(it.uid) }
            .forEach { merged.putIfAbsent(it.uid, it) }
        merged.values.take(15)
    }

    val navBg = Color(0xFF061124)

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("chat_list_screen")
            .background(ObsidianNavy)
            .statusBarsPadding(),
    ) {
        OfflineBanner(visible = !isOnline)

        if (announcement.isNotBlank() && dismissedAnnouncement != announcement) {
            AnnouncementBanner(
                text = announcement,
                onDismiss = { dismissedAnnouncement = announcement },
            )
        }

        // Top Bar: "Berry Chat" with golden crown + Search + Add icons
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 6.dp, top = 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BerryWordmark(
                fontSize = 24.sp,
                darkSurface = true,
                showCrown = true,
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onOpenOwnProfile)
                    .testTag("chatlist_own_avatar_button"),
            )
            IconButton(
                onClick = {
                    if (searchOpen && searchQuery.isEmpty()) {
                        searchOpen = false
                    } else {
                        searchOpen = true
                    }
                },
                modifier = Modifier.testTag("chatlist_search_toggle"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = stringResource(R.string.cd_search),
                    tint = Color.White,
                    modifier = Modifier.size(24.dp),
                )
            }
            IconButton(
                onClick = {
                    bottomTab = HomeBottomTab.PEOPLE
                    searchOpen = true
                },
                modifier = Modifier.testTag("chatlist_new_chat_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.cd_new_chat),
                    tint = Color.White,
                    modifier = Modifier.size(26.dp),
                )
            }
        }

        // Expandable Dark Search Pill
        AnimatedVisibility(visible = searchOpen || searchQuery.isNotBlank()) {
            Surface(
                color = CardNavy,
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .height(46.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 14.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = InkMutedBlue,
                        modifier = Modifier.size(19.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "Search name, @username, or chats",
                                style = MaterialTheme.typography.bodyMedium,
                                color = InkMutedBlue,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = onSearchQueryChange,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = Color.White),
                            cursorBrush = SolidColor(BerryNeonCyan),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(searchFocus)
                                .testTag("chatlist_search_input"),
                        )
                    }
                    IconButton(
                        onClick = {
                            onSearchQueryChange("")
                            searchOpen = false
                        },
                        modifier = Modifier.testTag("chatlist_search_clear"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_cancel),
                            tint = InkMutedBlue,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        // Underline Tabs: Chats | Active (N) •
        if (bottomTab != HomeBottomTab.PEOPLE && searchQuery.isBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            ) {
                SubTabItem(
                    label = "Chats",
                    selected = subTab == HomeSubTab.CHATS,
                    showGreenDot = false,
                    onClick = { subTab = HomeSubTab.CHATS },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tab_chats"),
                )
                SubTabItem(
                    label = "Active (${activePeople.size})",
                    selected = subTab == HomeSubTab.ACTIVE,
                    showGreenDot = true,
                    onClick = { subTab = HomeSubTab.ACTIVE },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tab_active"),
                )
            }
            HorizontalDivider(color = DarkBorder.copy(alpha = 0.55f))
        }

        // Main Scrollable Content
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(top = 6.dp, bottom = 18.dp),
        ) {
            when {
                searchQuery.isNotBlank() -> {
                    item(key = "people_header") {
                        DarkSectionLabel("PEOPLE", isLoading = isSearching)
                    }
                    if (!isSearching && searchResults.isEmpty()) {
                        item(key = "people_empty") {
                            Text(
                                text = "No matching users found. Try an exact @username.",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkMutedBlue,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                            )
                        }
                    } else {
                        items(searchResults, key = { "person_${it.uid}" }) { user ->
                            DarkPersonRow(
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
                            Spacer(modifier = Modifier.height(6.dp))
                            DarkSectionLabel("CONVERSATIONS")
                        }
                        items(filteredChats, key = { "fchat_${it.conversation.id}" }) { item ->
                            DarkConversationRow(
                                item = item,
                                myUid = myProfile.uid,
                                isSelected = item.partnerUid == selectedPartnerUid,
                                onClick = { onOpenChat(item.partnerUid) },
                                onLongClick = { onOpenUserMenu(item.partnerUid, item.partner, true) },
                            )
                        }
                    }
                }

                bottomTab == HomeBottomTab.PEOPLE -> {
                    item(key = "people_title") {
                        DarkSectionLabel("PEOPLE ON BERRY CHAT (${discoverablePeople.size})")
                    }
                    if (discoverablePeople.isEmpty()) {
                        item(key = "people_none") {
                            Text(
                                text = "No discoverable users yet. Search by exact @username above or invite friends with your @${myProfile.username}.",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkMutedBlue,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                            )
                        }
                    } else {
                        items(discoverablePeople, key = { "dir_${it.uid}" }) { user ->
                            DarkPersonRow(
                                profile = user,
                                isBlocked = blockedUids.contains(user.uid),
                                onMessage = { onOpenChat(user.uid) },
                                onMore = { onOpenUserMenu(user.uid, user, conversationPartnerIds.contains(user.uid)) },
                            )
                        }
                    }
                }

                subTab == HomeSubTab.ACTIVE -> {
                    if (activePeople.isEmpty()) {
                        item(key = "active_empty") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 28.dp, vertical = 56.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "No friends are active right now.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = InkMutedBlue,
                                )
                            }
                        }
                    } else {
                        items(activePeople, key = { "actrow_${it.uid}" }) { user ->
                            DarkPersonRow(
                                profile = user,
                                isBlocked = blockedUids.contains(user.uid),
                                onMessage = { onOpenChat(user.uid) },
                                onMore = { onOpenUserMenu(user.uid, user, conversationPartnerIds.contains(user.uid)) },
                            )
                        }
                    }
                }

                else -> {
                    // Active/Contacts Horizontal Strip on Home tab (matching mockup)
                    if (bottomTab == HomeBottomTab.HOME) {
                        item(key = "active_strip") {
                            DarkActiveStrip(
                                people = stripPeople,
                                onAddOrProfile = onOpenOwnProfile,
                                onOpenChat = onOpenChat,
                            )
                        }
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
                                    CircularProgressIndicator(color = BerryNeonBlue)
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
                                        color = Color(0xFFFCA5A5),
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
                                    DarkEmptyChatsCard(
                                        username = myProfile.username,
                                        onCopy = {
                                            clipboard.setText(AnnotatedString("@${myProfile.username}"))
                                            onCopyUsername(myProfile.username)
                                        },
                                        onFindPeople = {
                                            bottomTab = HomeBottomTab.PEOPLE
                                            searchOpen = true
                                        },
                                    )
                                }
                                if (discoverablePeople.isNotEmpty()) {
                                    item(key = "suggested_header") {
                                        DarkSectionLabel("PEOPLE ON BERRY CHAT")
                                    }
                                    items(discoverablePeople.take(10), key = { "sug_${it.uid}" }) { user ->
                                        DarkPersonRow(
                                            profile = user,
                                            isBlocked = blockedUids.contains(user.uid),
                                            onMessage = { onOpenChat(user.uid) },
                                            onMore = { onOpenUserMenu(user.uid, user, false) },
                                        )
                                    }
                                }
                            } else {
                                items(allChats, key = { it.conversation.id }) { item ->
                                    DarkConversationRow(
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

        // 4-tab Bottom Navigation Bar (Home, People, Chats with red badge, Settings)
        HorizontalDivider(color = DarkBorder.copy(alpha = 0.6f))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(navBg)
                .navigationBarsPadding()
                .heightIn(min = 64.dp)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BottomNavTab(
                label = "Home",
                icon = Icons.Rounded.Home,
                selected = bottomTab == HomeBottomTab.HOME,
                badgeCount = 0,
                onClick = {
                    bottomTab = HomeBottomTab.HOME
                    subTab = HomeSubTab.CHATS
                    searchOpen = false
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("nav_home"),
            )
            BottomNavTab(
                label = "People",
                icon = if (bottomTab == HomeBottomTab.PEOPLE) Icons.Rounded.Groups else Icons.Rounded.Group,
                selected = bottomTab == HomeBottomTab.PEOPLE,
                badgeCount = 0,
                onClick = { bottomTab = HomeBottomTab.PEOPLE },
                modifier = Modifier
                    .weight(1f)
                    .testTag("nav_people"),
            )
            BottomNavTab(
                label = "Chats",
                icon = if (bottomTab == HomeBottomTab.CHATS) Icons.Rounded.ChatBubble else Icons.Rounded.ChatBubbleOutline,
                selected = bottomTab == HomeBottomTab.CHATS,
                badgeCount = totalUnread,
                onClick = {
                    bottomTab = HomeBottomTab.CHATS
                    subTab = HomeSubTab.CHATS
                    searchOpen = false
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("nav_chats"),
            )
            BottomNavTab(
                label = "Settings",
                icon = Icons.Rounded.Settings,
                selected = false,
                badgeCount = 0,
                onClick = onOpenSettings,
                modifier = Modifier
                    .weight(1f)
                    .testTag("chatlist_settings_button"),
            )
        }
    }
}

@Composable
private fun SubTabItem(
    label: String,
    selected: Boolean,
    showGreenDot: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Bottom,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(vertical = 10.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
                color = if (selected) Color.White else InkMutedBlue,
                maxLines = 1,
            )
            if (showGreenDot) {
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(EmeraldOnline),
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth(0.72f)
                .height(2.5.dp)
                .clip(RoundedCornerShape(50))
                .background(if (selected) BerryNeonBlue else Color.Transparent),
        )
    }
}

@Composable
private fun DarkActiveStrip(
    people: List<PublicProfile>,
    onAddOrProfile: () -> Unit,
    onOpenChat: (String) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "me_plus") {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(66.dp)
                    .clickable(onClick = onAddOrProfile)
                    .testTag("strip_my_profile"),
            ) {
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .shadow(12.dp, CircleShape, ambientColor = BerryNeonCyan, spotColor = BerryBlue)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(BerryMessengerStart, BerryMessengerEnd)))
                        .border(2.dp, BerryNeonCyan.copy(alpha = 0.7f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.92f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Your profile",
                            tint = BerryBlue,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Your Profile",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        items(people, key = { "strip_${it.uid}" }) { person ->
            val isOnlineNow = person.online && person.showOnlineStatus
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(64.dp)
                    .clickable { onOpenChat(person.uid) },
            ) {
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .border(
                            width = 2.dp,
                            brush = Brush.linearGradient(
                                if (isOnlineNow) listOf(BerryNeonCyan, BerryBlue)
                                else listOf(DarkBorder, DarkBorder),
                            ),
                            shape = CircleShape,
                        )
                        .padding(3.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    BerryAvatar(
                        photoData = person.photoData,
                        displayName = person.fullName,
                        size = 54.dp,
                        showOnline = isOnlineNow,
                        borderColor = ObsidianNavy,
                    )
                }
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = person.fullName.substringBefore(" "),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (isOnlineNow) "Now" else formatLastSeen(false, person.showOnlineStatus, person.lastSeen)
                        .removePrefix("Active ")
                        .removeSuffix(" ago")
                        .take(8),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = InkMutedBlue,
                    maxLines = 1,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DarkConversationRow(
    item: ChatListItem,
    myUid: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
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
            .background(if (isSelected) CardNavy else Color.Transparent)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 10.dp)
            .testTag("conversation_row_${item.partnerUid}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BerryAvatar(
            photoData = partner?.photoData,
            displayName = name,
            size = 54.dp,
            showOnline = partner?.online == true && partner.showOnlineStatus,
            borderColor = ObsidianNavy,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = if (isUnread) FontWeight.Bold else FontWeight.SemiBold,
                    ),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = formatChatListTime(conv.lastMessageAt),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = InkMutedBlue,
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
                        color = BerryNeonCyan,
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
                            tint = InkMutedBlue,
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
                        color = if (isUnread) Color.White.copy(alpha = 0.94f) else InkMutedBlue,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (isUnread) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .widthIn(min = 20.dp)
                            .height(20.dp)
                            .clip(CircleShape)
                            .background(BerryBlue)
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
                tint = InkMutedBlue.copy(alpha = 0.7f),
                modifier = Modifier.size(19.dp),
            )
        }
    }
}

@Composable
private fun DarkPersonRow(
    profile: PublicProfile,
    isBlocked: Boolean,
    onMessage: () -> Unit,
    onMore: () -> Unit,
) {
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
            size = 50.dp,
            showOnline = profile.online && profile.showOnlineStatus,
            borderColor = ObsidianNavy,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = profile.fullName,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (isBlocked) "@${profile.username} • Blocked" else "@${profile.username}",
                style = MaterialTheme.typography.bodySmall,
                color = if (isBlocked) Color(0xFFFCA5A5) else InkMutedBlue,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Surface(
            color = BerryBlue.copy(alpha = 0.2f),
            shape = RoundedCornerShape(50),
        ) {
            Text(
                text = "Message",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = BerryNeonCyan,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
        IconButton(onClick = onMore) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = stringResource(R.string.cd_more_options),
                tint = InkMutedBlue,
                modifier = Modifier.size(19.dp),
            )
        }
    }
}

@Composable
private fun BottomNavTab(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    badgeCount: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tint = if (selected) BerryNeonBlue else InkMutedBlue
    Column(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(24.dp),
            )
            if (badgeCount > 0L) {
                Box(
                    modifier = Modifier
                        .offset(x = 7.dp, y = (-5).dp)
                        .widthIn(min = 17.dp)
                        .height(17.dp)
                        .clip(CircleShape)
                        .background(BadgeRed)
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (badgeCount > 99) "99" else badgeCount.toString(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                        ),
                        color = Color.White,
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            ),
            color = tint,
            maxLines = 1,
        )
    }
}

@Composable
private fun DarkEmptyChatsCard(
    username: String,
    onCopy: () -> Unit,
    onFindPeople: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = CardNavy,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Column(
            modifier = Modifier
                .background(Brush.linearGradient(listOf(Color(0xFF0A1D42), Color(0xFF0F3578))))
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BerryLogoMark(size = 56.dp, glow = true, invertedOnDark = true)
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Start your first chat",
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Share your @username with friends or tap Search above to start messaging.",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.82f),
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
                        tint = BerryNeonCyan,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Button(
                onClick = onFindPeople,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = BerryBlue),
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
private fun DarkSectionLabel(title: String, isLoading: Boolean = false) {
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
            color = InkMutedBlue,
            modifier = Modifier.weight(1f),
        )
        if (isLoading) {
            CircularProgressIndicator(strokeWidth = 2.dp, color = BerryNeonCyan, modifier = Modifier.size(14.dp))
        }
    }
}
