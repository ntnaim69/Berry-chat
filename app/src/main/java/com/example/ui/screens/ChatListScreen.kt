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
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.TextButton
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
import com.example.model.FriendRelation
import com.example.model.FriendRequest
import com.example.model.GroupChat
import com.example.model.LoadState
import com.example.model.MessageType
import com.example.model.PublicProfile
import com.example.model.StoryItem
import com.example.model.UserNote
import com.example.ui.components.AnnouncementBanner
import com.example.ui.components.BerryAvatar
import com.example.ui.components.BerryLogoMark
import com.example.ui.components.BerryWordmark
import com.example.ui.components.CreateGroupSheet
import com.example.ui.components.LiquidGlassBottomNav
import com.example.ui.components.LiquidGlassIconButton
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.LiquidNavItem
import com.example.ui.components.NaimAiOrb
import com.example.ui.components.NoteComposerDialog
import com.example.ui.components.NoteViewerSheet
import com.example.ui.components.OfflineBanner
import com.example.ui.components.StoriesStrip
import com.example.ui.components.StoryComposerDialog
import com.example.ui.components.StoryViewerDialog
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

private enum class HomeSubTab { CHATS, GROUPS, ACTIVE }
private enum class HomeBottomTab { HOME, PEOPLE, CHATS }

private sealed interface UnifiedChatEntry {
    val sortMs: Long
    data class Dm(val item: ChatListItem) : UnifiedChatEntry {
        override val sortMs: Long = item.conversation.lastMessageAt?.toDate()?.time
            ?: item.conversation.updatedAt?.toDate()?.time ?: 0L
    }
    data class Group(val group: GroupChat) : UnifiedChatEntry {
        override val sortMs: Long = group.lastMessageAt?.toDate()?.time
            ?: group.updatedAt?.toDate()?.time ?: 0L
    }
}

@Composable
fun ChatListScreen(
    myProfile: PublicProfile,
    blockedUids: Set<String>,
    isOnline: Boolean,
    chatItemsState: LoadState<List<ChatListItem>>,
    groups: List<GroupChat> = emptyList(),
    notes: Map<String, UserNote> = emptyMap(),
    stories: List<StoryItem> = emptyList(),
    pinnedChatIds: Set<String> = emptySet(),
    archivedChatIds: Set<String> = emptySet(),
    friendRequests: List<FriendRequest> = emptyList(),
    friendUids: Set<String> = emptySet(),
    incomingRequests: List<FriendRequest> = emptyList(),
    profileCache: Map<String, PublicProfile> = emptyMap(),
    isSocialBusy: Boolean = false,
    discoverablePeople: List<PublicProfile>,
    searchQuery: String,
    searchResults: List<PublicProfile>,
    isSearching: Boolean,
    selectedPartnerUid: String? = null,
    announcement: String = "",
    onSearchQueryChange: (String) -> Unit,
    onOpenChat: (String) -> Unit,
    onOpenGroup: (String) -> Unit = {},
    onOpenNaimAi: () -> Unit = {},
    onOpenNovels: () -> Unit = {},
    onOpenCallHistory: () -> Unit = {},
    onSaveNote: (String) -> Unit = {},
    onDeleteNote: () -> Unit = {},
    onReplyToNote: (authorUid: String, noteText: String, reply: String) -> Unit = { _, _, _ -> },
    onCreateStory: (mediaType: String, text: String, imageData: String?, bgPreset: String) -> Unit = { _, _, _, _ -> },
    onStoryViewed: (StoryItem) -> Unit = {},
    onDeleteStory: (String) -> Unit = {},
    onCreateGroup: (name: String, photoData: String?, memberUids: List<String>) -> Unit = { _, _, _ -> },
    onSendFriendRequest: (String) -> Unit = {},
    onAcceptFriendRequest: (String) -> Unit = {},
    onRemoveFriendOrRequest: (String, String) -> Unit = { _, _ -> },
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
    var showAddMenu by remember { mutableStateOf(false) }
    var showNoteComposer by remember { mutableStateOf(false) }
    var viewingNote by remember { mutableStateOf<Pair<PublicProfile?, UserNote>?>(null) }
    var showCreateGroup by remember { mutableStateOf(false) }
    var showArchived by remember { mutableStateOf(false) }
    var showUnreadOnly by remember { mutableStateOf(false) }
    var showStoryComposer by remember { mutableStateOf(false) }
    var viewingStories by remember { mutableStateOf<List<StoryItem>?>(null) }
    var showStoryNoteChooser by remember { mutableStateOf(false) }

    LaunchedEffect(searchOpen) {
        if (searchOpen) {
            runCatching { searchFocus.requestFocus() }
        }
    }

    val allChats = (chatItemsState as? LoadState.Success)?.data.orEmpty()
    val conversationPartnerIds = remember(allChats) { allChats.map { it.partnerUid }.toSet() }
    val totalUnread = remember(allChats, groups, myProfile.uid) {
        allChats.sumOf { it.conversation.unreadCountFor(myProfile.uid) } +
            groups.sumOf { it.unreadCountFor(myProfile.uid) }
    }
    val incomingCount = incomingRequests.size.toLong()

    val allEntries = remember(allChats, groups) {
        allChats.map { UnifiedChatEntry.Dm(it) } + groups.map { UnifiedChatEntry.Group(it) }
    }
    val archivedCount = remember(allEntries, archivedChatIds) {
        allEntries.count { entry ->
            val id = when (entry) {
                is UnifiedChatEntry.Dm -> entry.item.conversation.id
                is UnifiedChatEntry.Group -> entry.group.id
            }
            archivedChatIds.contains(id)
        }
    }
    val unreadChatCount = remember(allEntries, archivedChatIds, myProfile.uid) {
        allEntries.count { entry ->
            when (entry) {
                is UnifiedChatEntry.Dm -> !archivedChatIds.contains(entry.item.conversation.id) &&
                    entry.item.conversation.unreadCountFor(myProfile.uid) > 0L
                is UnifiedChatEntry.Group -> !archivedChatIds.contains(entry.group.id) &&
                    entry.group.unreadCountFor(myProfile.uid) > 0L
            }
        }
    }
    val unifiedEntries = remember(allEntries, pinnedChatIds, archivedChatIds, showArchived, showUnreadOnly, myProfile.uid) {
        allEntries
            .filter { entry ->
                val id = when (entry) {
                    is UnifiedChatEntry.Dm -> entry.item.conversation.id
                    is UnifiedChatEntry.Group -> entry.group.id
                }
                val inBucket = if (showArchived) archivedChatIds.contains(id) else !archivedChatIds.contains(id)
                if (!inBucket) return@filter false
                if (!showArchived && showUnreadOnly) {
                    val unread = when (entry) {
                        is UnifiedChatEntry.Dm -> entry.item.conversation.unreadCountFor(myProfile.uid)
                        is UnifiedChatEntry.Group -> entry.group.unreadCountFor(myProfile.uid)
                    }
                    unread > 0L
                } else {
                    true
                }
            }
            .sortedWith(
                compareByDescending<UnifiedChatEntry> { entry ->
                    val id = when (entry) {
                        is UnifiedChatEntry.Dm -> entry.item.conversation.id
                        is UnifiedChatEntry.Group -> entry.group.id
                    }
                    pinnedChatIds.contains(id)
                }.thenByDescending { it.sortMs },
            )
    }

    val filteredChats = remember(allChats, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) allChats
        else allChats.filter { item ->
            val name = item.partner?.fullNameLower.orEmpty()
            val nick = item.conversation.nicknames[item.partnerUid]?.lowercase().orEmpty()
            val handle = item.partner?.username.orEmpty()
            val preview = item.conversation.lastMessageText.lowercase()
            name.contains(q) || nick.contains(q) || handle.contains(q.removePrefix("@")) || preview.contains(q)
        }
    }

    val filteredGroups = remember(groups, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) groups
        else groups.filter { g ->
            g.name.lowercase().contains(q) || g.lastMessageText.lowercase().contains(q)
        }
    }

    val groupCandidates = remember(friendUids, allChats, discoverablePeople, profileCache, blockedUids, myProfile.uid) {
        val map = linkedMapOf<String, PublicProfile>()
        friendUids.forEach { uid ->
            profileCache[uid]?.let { if (!blockedUids.contains(uid)) map[uid] = it }
        }
        allChats.mapNotNull { it.partner }
            .filter { !blockedUids.contains(it.uid) }
            .forEach { map.putIfAbsent(it.uid, it) }
        discoverablePeople
            .filter { !blockedUids.contains(it.uid) }
            .forEach { map.putIfAbsent(it.uid, it) }
        map.values.filter { it.uid != myProfile.uid }
    }

    val friendProfiles = remember(friendUids, profileCache, allChats, discoverablePeople, blockedUids) {
        val lookup = buildMap<String, PublicProfile> {
            discoverablePeople.forEach { put(it.uid, it) }
            allChats.mapNotNull { it.partner }.forEach { put(it.uid, it) }
            putAll(profileCache)
        }
        friendUids.filter { !blockedUids.contains(it) }
            .mapNotNull { lookup[it] }
            .sortedByDescending { it.online }
    }

    fun relationFor(uid: String): FriendRelation {
        val req = friendRequests.firstOrNull { it.otherUid(myProfile.uid) == uid } ?: return FriendRelation.NONE
        return when {
            req.status == com.example.model.FriendStatus.ACCEPTED -> FriendRelation.FRIENDS
            req.toUid == myProfile.uid -> FriendRelation.INCOMING
            else -> FriendRelation.OUTGOING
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

    val stripPeople = remember(notes, activePeople, allChats, discoverablePeople, blockedUids, profileCache, myProfile.uid) {
        val merged = linkedMapOf<String, PublicProfile>()
        notes.values.filter { it.uid != myProfile.uid && it.isActive() && !blockedUids.contains(it.uid) }
            .forEach { n ->
                val p = profileCache[n.uid]
                    ?: allChats.firstOrNull { it.partnerUid == n.uid }?.partner
                    ?: discoverablePeople.firstOrNull { it.uid == n.uid }
                if (p != null) merged[p.uid] = p
            }
        activePeople.forEach { merged.putIfAbsent(it.uid, it) }
        allChats.mapNotNull { it.partner }
            .filter { !blockedUids.contains(it.uid) }
            .forEach { merged.putIfAbsent(it.uid, it) }
        discoverablePeople
            .filter { !blockedUids.contains(it.uid) }
            .forEach { merged.putIfAbsent(it.uid, it) }
        merged.values.take(15)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("chat_list_screen")
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to Color(0xFF061634),
                        0.32f to ObsidianNavy,
                        0.72f to Color(0xFF050F26),
                        1.0f to Color(0xFF030A18),
                    ),
                ),
            ),
    ) {
        // Subtle ambient cyan glow behind header & floating dock for liquid glass depth
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(260.dp)
                .offset(x = 60.dp, y = (-60).dp)
                .background(
                    Brush.radialGradient(
                        listOf(
                            BerryNeonCyan.copy(alpha = 0.14f),
                            Color.Transparent,
                        ),
                    ),
                ),
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(170.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Transparent,
                            BerryNeonBlue.copy(alpha = 0.16f),
                            Color(0xFF020714).copy(alpha = 0.90f),
                        ),
                    ),
                ),
        )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        OfflineBanner(visible = !isOnline)

        if (announcement.isNotBlank() && dismissedAnnouncement != announcement) {
            AnnouncementBanner(
                text = announcement,
                onDismiss = { dismissedAnnouncement = announcement },
            )
        }

        // Top Bar: "Berry Chat" with golden crown + Liquid Glass Search & Add buttons
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 10.dp, top = 8.dp, bottom = 6.dp),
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
            LiquidGlassIconButton(
                icon = Icons.Rounded.History,
                contentDescription = "Call history",
                onClick = onOpenCallHistory,
                modifier = Modifier.testTag("chatlist_call_history_button"),
            )
            LiquidGlassIconButton(
                icon = Icons.Rounded.Search,
                contentDescription = stringResource(R.string.cd_search),
                onClick = {
                    if (searchOpen && searchQuery.isEmpty()) {
                        searchOpen = false
                    } else {
                        searchOpen = true
                    }
                },
                modifier = Modifier.testTag("chatlist_search_toggle"),
            )
            Box {
                LiquidGlassIconButton(
                    icon = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.cd_new_chat),
                    iconSize = 24.dp,
                    onClick = { showAddMenu = true },
                    modifier = Modifier.testTag("chatlist_new_chat_button"),
                )
                DropdownMenu(
                    expanded = showAddMenu,
                    onDismissRequest = { showAddMenu = false },
                    containerColor = Color(0xFF0C1B3B),
                ) {
                    DropdownMenuItem(
                        text = { Text("New Chat", color = Color.White) },
                        leadingIcon = { Icon(Icons.Rounded.PersonSearch, contentDescription = null, tint = BerryNeonCyan) },
                        onClick = {
                            showAddMenu = false
                            bottomTab = HomeBottomTab.PEOPLE
                            searchOpen = true
                        },
                        modifier = Modifier.testTag("menu_new_chat"),
                    )
                    DropdownMenuItem(
                        text = { Text("Create Group", color = Color.White) },
                        leadingIcon = { Icon(Icons.Rounded.GroupAdd, contentDescription = stringResource(R.string.cd_create_group), tint = BerryNeonCyan) },
                        onClick = {
                            showAddMenu = false
                            showCreateGroup = true
                        },
                        modifier = Modifier.testTag("menu_create_group"),
                    )
                }
            }
        }

        // Expandable Liquid Glass Search Pill
        AnimatedVisibility(visible = searchOpen || searchQuery.isNotBlank()) {
            LiquidGlassSurface(
                shape = RoundedCornerShape(50),
                tintColor = Color(0xFF0D2047),
                tintAlpha = 0.72f,
                borderAlpha = 0.38f,
                elevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .height(48.dp),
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
                        tint = BerryNeonCyan,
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

        // Liquid Glass Segmented Sub-Tabs: Chats | Groups | Active (N) •
        if (bottomTab != HomeBottomTab.PEOPLE && searchQuery.isBlank()) {
            LiquidGlassSurface(
                shape = RoundedCornerShape(22.dp),
                tintColor = Color(0xFF0A1B3E),
                tintAlpha = 0.56f,
                borderAlpha = 0.28f,
                elevation = 2.dp,
                highlightTop = false,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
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
                        label = if (groups.isNotEmpty()) "Groups (${groups.size})" else "Groups",
                        selected = subTab == HomeSubTab.GROUPS,
                        showGreenDot = false,
                        onClick = { subTab = HomeSubTab.GROUPS },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tab_groups"),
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
            }
        }

        // Main Scrollable Content (scrolls behind floating liquid glass dock)
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(top = 6.dp, bottom = 112.dp),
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
                    if (filteredGroups.isNotEmpty()) {
                        item(key = "groups_search_header") {
                            Spacer(modifier = Modifier.height(6.dp))
                            DarkSectionLabel("GROUPS")
                        }
                        items(filteredGroups, key = { "fgrp_${it.id}" }) { group ->
                            DarkGroupRow(
                                group = group,
                                myUid = myProfile.uid,
                                onClick = { onOpenGroup(group.id) },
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
                                isPinned = pinnedChatIds.contains(item.conversation.id),
                                onClick = { onOpenChat(item.partnerUid) },
                                onLongClick = { onOpenUserMenu(item.partnerUid, item.partner, true) },
                            )
                        }
                    }
                }

                bottomTab == HomeBottomTab.PEOPLE -> {
                    if (incomingRequests.isNotEmpty()) {
                        item(key = "incoming_req_header") {
                            DarkSectionLabel("FRIEND REQUESTS (${incomingRequests.size})")
                        }
                        items(incomingRequests, key = { "req_${it.id}" }) { req ->
                            val senderUid = req.fromUid
                            val sender = profileCache[senderUid]
                                ?: discoverablePeople.firstOrNull { it.uid == senderUid }
                                ?: allChats.firstOrNull { it.partnerUid == senderUid }?.partner
                            DarkFriendRequestRow(
                                uid = senderUid,
                                profile = sender,
                                onAccept = { onAcceptFriendRequest(senderUid) },
                                onDecline = { onRemoveFriendOrRequest(senderUid, "Friend request declined") },
                                onOpenProfile = { onOpenUserProfile(senderUid) },
                            )
                        }
                    }
                    if (friendProfiles.isNotEmpty()) {
                        item(key = "friends_header") {
                            DarkSectionLabel("FRIENDS (${friendProfiles.size})")
                        }
                        items(friendProfiles, key = { "fr_${it.uid}" }) { user ->
                            DarkPersonRow(
                                profile = user,
                                isBlocked = false,
                                relation = FriendRelation.FRIENDS,
                                onFriendAction = { onOpenChat(user.uid) },
                                onMessage = { onOpenChat(user.uid) },
                                onMore = { onOpenUserMenu(user.uid, user, conversationPartnerIds.contains(user.uid)) },
                            )
                        }
                    }
                    val discoverOthers = discoverablePeople.filter { !friendUids.contains(it.uid) }
                    item(key = "people_title") {
                        DarkSectionLabel("PEOPLE ON MY CHAT (${discoverOthers.size})")
                    }
                    if (discoverOthers.isEmpty()) {
                        item(key = "people_none") {
                            Text(
                                text = "No new discoverable users yet. Search by exact @username above or invite friends with your @${myProfile.username}.",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkMutedBlue,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                            )
                        }
                    } else {
                        items(discoverOthers, key = { "dir_${it.uid}" }) { user ->
                            val rel = relationFor(user.uid)
                            DarkPersonRow(
                                profile = user,
                                isBlocked = blockedUids.contains(user.uid),
                                relation = rel,
                                onFriendAction = {
                                    when (rel) {
                                        FriendRelation.NONE -> onSendFriendRequest(user.uid)
                                        FriendRelation.INCOMING -> onAcceptFriendRequest(user.uid)
                                        FriendRelation.OUTGOING -> onRemoveFriendOrRequest(user.uid, "Request cancelled")
                                        FriendRelation.FRIENDS -> onOpenChat(user.uid)
                                    }
                                },
                                onMessage = { onOpenChat(user.uid) },
                                onMore = { onOpenUserMenu(user.uid, user, conversationPartnerIds.contains(user.uid)) },
                            )
                        }
                    }
                }

                subTab == HomeSubTab.GROUPS -> {
                    if (groups.isEmpty()) {
                        item(key = "groups_empty") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 28.dp, vertical = 56.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    text = "No groups yet. Create one to chat with friends together.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = InkMutedBlue,
                                )
                                Button(
                                    onClick = { showCreateGroup = true },
                                    shape = RoundedCornerShape(50),
                                    colors = ButtonDefaults.buttonColors(containerColor = BerryBlue),
                                    modifier = Modifier.testTag("empty_create_group_button"),
                                ) {
                                    Icon(Icons.Rounded.GroupAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Create Group")
                                }
                            }
                        }
                    } else {
                        items(groups, key = { "grp_${it.id}" }) { group ->
                            DarkGroupRow(
                                group = group,
                                myUid = myProfile.uid,
                                onClick = { onOpenGroup(group.id) },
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
                    // Unified 24h Notes & Stories Strip
                    if (bottomTab == HomeBottomTab.HOME) {
                        item(key = "unified_stories_notes_strip") {
                            StoriesAndNotesStrip(
                                myProfile = myProfile,
                                myNote = notes[myProfile.uid]?.takeIf { it.isActive() },
                                notes = notes,
                                stories = stories,
                                people = stripPeople,
                                profileCache = profileCache,
                                onEditMyNote = { showNoteComposer = true },
                                onOpenMyChooser = { showStoryNoteChooser = true },
                                onViewNote = { profile, note -> viewingNote = profile to note },
                                onViewStories = { list -> viewingStories = list },
                                onOpenChat = onOpenChat,
                            )
                        }
                    }

                    // Quick filter chips: Unread & Archived
                    if (unreadChatCount > 0 || showUnreadOnly || archivedCount > 0 || showArchived) {
                        item(key = "chat_filter_chips") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (!showArchived && (unreadChatCount > 0 || showUnreadOnly)) {
                                    FilterChip(
                                        selected = showUnreadOnly,
                                        onClick = { showUnreadOnly = !showUnreadOnly },
                                        label = {
                                            Text(
                                                if (unreadChatCount > 0) "Unread ($unreadChatCount)" else "Unread",
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = CardNavy,
                                            labelColor = InkMutedBlue,
                                            selectedContainerColor = BerryBlue.copy(alpha = 0.30f),
                                            selectedLabelColor = Color.White,
                                        ),
                                        modifier = Modifier.testTag("toggle_unread_chats_chip"),
                                    )
                                }
                                if (archivedCount > 0 || showArchived) {
                                    FilterChip(
                                        selected = showArchived,
                                        onClick = {
                                            showArchived = !showArchived
                                            if (showArchived) showUnreadOnly = false
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Rounded.Archive,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        },
                                        label = {
                                            Text(
                                                if (showArchived) "Back to Chats ($archivedCount archived)"
                                                else "Archived ($archivedCount)",
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = CardNavy,
                                            labelColor = InkMutedBlue,
                                            iconColor = BerryNeonCyan,
                                            selectedContainerColor = BerryBlue.copy(alpha = 0.25f),
                                            selectedLabelColor = Color.White,
                                            selectedLeadingIconColor = BerryNeonCyan,
                                        ),
                                        modifier = Modifier.testTag("toggle_archived_chats_chip"),
                                    )
                                }
                            }
                        }
                    }

                    // Pinned Naim AI Assistant Row
                    if (!showArchived) {
                        item(key = "pinned_naim_ai") {
                            DarkNaimAiRow(onClick = onOpenNaimAi)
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
                            if (unifiedEntries.isEmpty()) {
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
                                        DarkSectionLabel("PEOPLE ON MY CHAT")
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
                                items(
                                    items = unifiedEntries,
                                    key = { entry ->
                                        when (entry) {
                                            is UnifiedChatEntry.Dm -> "dm_${entry.item.conversation.id}"
                                            is UnifiedChatEntry.Group -> "grp_${entry.group.id}"
                                        }
                                    },
                                ) { entry ->
                                    when (entry) {
                                        is UnifiedChatEntry.Dm -> DarkConversationRow(
                                            item = entry.item,
                                            myUid = myProfile.uid,
                                            isSelected = entry.item.partnerUid == selectedPartnerUid,
                                            isPinned = pinnedChatIds.contains(entry.item.conversation.id),
                                            onClick = { onOpenChat(entry.item.partnerUid) },
                                            onLongClick = { onOpenUserMenu(entry.item.partnerUid, entry.item.partner, true) },
                                        )
                                        is UnifiedChatEntry.Group -> DarkGroupRow(
                                            group = entry.group,
                                            myUid = myProfile.uid,
                                            onClick = { onOpenGroup(entry.group.id) },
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

        // Floating Naim AI Orb FAB with liquid glass rim above dock
        LiquidGlassSurface(
            shape = CircleShape,
            tintColor = Color(0xFF0A1D42),
            tintAlpha = 0.80f,
            borderAlpha = 0.60f,
            elevation = 14.dp,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 18.dp, bottom = 92.dp)
                .size(58.dp)
                .clickable(onClick = onOpenNaimAi)
                .testTag("naim_ai_fab"),
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                NaimAiOrb(size = 44.dp)
            }
        }

        // Floating Liquid Glass Bottom Navigation Dock
        val navItems = listOf(
            LiquidNavItem(
                label = "Home",
                icon = Icons.Rounded.Home,
                selectedIcon = Icons.Rounded.Home,
                badgeCount = totalUnread,
                testTag = "nav_home",
                onClick = {
                    bottomTab = HomeBottomTab.HOME
                    subTab = HomeSubTab.CHATS
                    searchOpen = false
                },
            ),
            LiquidNavItem(
                label = "People",
                icon = Icons.Rounded.Group,
                selectedIcon = Icons.Rounded.Groups,
                badgeCount = incomingCount,
                testTag = "nav_people",
                onClick = { bottomTab = HomeBottomTab.PEOPLE },
            ),
            LiquidNavItem(
                label = "Novel",
                icon = Icons.Rounded.MenuBook,
                selectedIcon = Icons.Rounded.AutoStories,
                badgeCount = 0L,
                testTag = "nav_novels",
                onClick = onOpenNovels,
            ),
            LiquidNavItem(
                label = "Settings",
                icon = Icons.Rounded.Settings,
                selectedIcon = Icons.Rounded.Settings,
                badgeCount = 0L,
                testTag = "chatlist_settings_button",
                onClick = onOpenSettings,
            ),
        )
        val selectedNavIndex = when (bottomTab) {
            HomeBottomTab.HOME -> 0
            HomeBottomTab.PEOPLE -> 1
            HomeBottomTab.CHATS -> 0
        }
        LiquidGlassBottomNav(
            items = navItems,
            selectedIndex = selectedNavIndex,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }

    if (showNoteComposer) {
        val currentText = notes[myProfile.uid]?.takeIf { it.isActive() }?.text.orEmpty()
        NoteComposerDialog(
            currentText = currentText,
            onSave = onSaveNote,
            onDelete = if (currentText.isNotBlank()) onDeleteNote else null,
            onDismiss = { showNoteComposer = false },
        )
    }

    viewingNote?.let { (author, note) ->
        NoteViewerSheet(
            author = author,
            note = note,
            onSendReply = { reply -> onReplyToNote(note.uid, note.text, reply) },
            onDismiss = { viewingNote = null },
        )
    }

    if (showCreateGroup) {
        CreateGroupSheet(
            candidates = groupCandidates,
            isBusy = isSocialBusy,
            onCreate = { name, photo, members ->
                showCreateGroup = false
                onCreateGroup(name, photo, members)
            },
            onDismiss = { showCreateGroup = false },
        )
    }

    if (showStoryComposer) {
        StoryComposerDialog(
            isBusy = isSocialBusy,
            onDismiss = { showStoryComposer = false },
            onPostStory = { mediaType, text, imageData, bgPreset ->
                showStoryComposer = false
                onCreateStory(mediaType, text, imageData, bgPreset)
            },
        )
    }

    viewingStories?.let { list ->
        val ownerUid = list.firstOrNull()?.uid.orEmpty()
        val owner = if (ownerUid == myProfile.uid) myProfile else profileCache[ownerUid]
        StoryViewerDialog(
            myUid = myProfile.uid,
            stories = list,
            ownerProfile = owner,
            onViewed = onStoryViewed,
            onDeleteStory = { id ->
                onDeleteStory(id)
                val remaining = list.filterNot { it.id == id }
                viewingStories = remaining.ifEmpty { null }
            },
            onDismiss = { viewingStories = null },
        )
    }

    if (showStoryNoteChooser) {
        val myStories = stories.filter { it.uid == myProfile.uid }
        val hasNote = notes[myProfile.uid]?.takeIf { it.isActive() } != null
        AlertDialog(
            onDismissRequest = { showStoryNoteChooser = false },
            containerColor = Color(0xFF0C1B3B),
            title = { Text("Share a moment", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (myStories.isNotEmpty()) {
                        Surface(
                            onClick = {
                                showStoryNoteChooser = false
                                viewingStories = myStories
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFF152955),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(Icons.Rounded.AutoStories, contentDescription = null, tint = Color(0xFFF472B6))
                                Text("View my story (${myStories.size})", color = Color.White, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                    Surface(
                        onClick = {
                            showStoryNoteChooser = false
                            showStoryComposer = true
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF152955),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("chooser_add_story"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = BerryNeonCyan)
                            Text("Add 24h Story", color = Color.White, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Surface(
                        onClick = {
                            showStoryNoteChooser = false
                            showNoteComposer = true
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF152955),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("chooser_edit_note"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Rounded.EditNote, contentDescription = null, tint = Color(0xFFA855F7))
                            Text(if (hasNote) "Edit 24h Note" else "Post 24h Note", color = Color.White, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showStoryNoteChooser = false }) {
                    Text("Close", color = InkMutedBlue)
                }
            },
        )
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
    val bgModifier = if (selected) {
        Modifier
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.verticalGradient(
                    listOf(
                        BerryNeonCyan.copy(alpha = 0.28f),
                        BerryNeonBlue.copy(alpha = 0.24f),
                    ),
                ),
            )
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = 0.35f),
                shape = RoundedCornerShape(18.dp),
            )
    } else {
        Modifier.clip(RoundedCornerShape(18.dp))
    }

    Box(
        modifier = modifier
            .heightIn(min = 42.dp)
            .then(bgModifier)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
                color = if (selected) Color.White else InkMutedBlue,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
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
    }
}

@Composable
private fun StoriesAndNotesStrip(
    myProfile: PublicProfile,
    myNote: UserNote?,
    notes: Map<String, UserNote>,
    stories: List<StoryItem>,
    people: List<PublicProfile>,
    profileCache: Map<String, PublicProfile>,
    onEditMyNote: () -> Unit,
    onOpenMyChooser: () -> Unit,
    onViewNote: (PublicProfile, UserNote) -> Unit,
    onViewStories: (List<StoryItem>) -> Unit,
    onOpenChat: (String) -> Unit,
) {
    val storiesByUid = remember(stories) { stories.groupBy { it.uid } }
    val myStories = storiesByUid[myProfile.uid].orEmpty()

    // Merge everyone who has a story, an active note, or is in the active strip
    val combinedUsers = remember(people, storiesByUid, notes, profileCache, myProfile.uid) {
        val map = linkedMapOf<String, PublicProfile?>()
        // Story owners first so new stories are easy to spot
        storiesByUid.keys.filter { it != myProfile.uid }.forEach { uid ->
            map[uid] = profileCache[uid] ?: people.firstOrNull { it.uid == uid }
        }
        // Active note authors next
        notes.values.filter { it.isActive() && it.uid != myProfile.uid }.forEach { n ->
            if (!map.containsKey(n.uid)) {
                map[n.uid] = profileCache[n.uid] ?: people.firstOrNull { it.uid == n.uid }
            }
        }
        // Active/discoverable people last
        people.filter { it.uid != myProfile.uid }.forEach { p ->
            map.putIfAbsent(p.uid, p)
        }
        map.entries.toList()
    }

    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "me_unified") {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(76.dp)
                    .testTag("strip_my_story_note"),
            ) {
                Box(modifier = Modifier.clickable(onClick = onEditMyNote)) {
                    NoteBubblePill(
                        text = myNote?.text ?: "Note…",
                        isPlaceholder = myNote == null,
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                Box(
                    contentAlignment = Alignment.BottomEnd,
                    modifier = Modifier.clickable(onClick = onOpenMyChooser),
                ) {
                    Box(
                        modifier = Modifier
                            .size(62.dp)
                            .border(
                                width = if (myStories.isNotEmpty()) 2.5.dp else 1.5.dp,
                                brush = Brush.linearGradient(
                                    if (myStories.isNotEmpty()) {
                                        listOf(Color(0xFFEC4899), Color(0xFFA855F7), BerryNeonCyan)
                                    } else {
                                        listOf(BerryNeonCyan.copy(alpha = 0.55f), BerryBlue.copy(alpha = 0.55f))
                                    },
                                ),
                                shape = CircleShape,
                            )
                            .padding(3.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        BerryAvatar(
                            photoData = myProfile.photoData,
                            displayName = myProfile.fullName,
                            size = 54.dp,
                            showOnline = false,
                            borderColor = ObsidianNavy,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(21.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(BerryBlue, Color(0xFFEC4899))))
                            .border(2.dp, ObsidianNavy, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Add story or note",
                            tint = Color.White,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = if (myStories.isNotEmpty()) "Your story" else "You",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        items(combinedUsers, key = { "unified_${it.key}" }) { (uid, maybePerson) ->
            val person = maybePerson
            val name = person?.fullName?.ifBlank { "Friend" } ?: "Friend"
            val isOnlineNow = person?.online == true && person.showOnlineStatus
            val activeNote = notes[uid]?.takeIf { it.isActive() }
            val userStories = storiesByUid[uid].orEmpty()
            val hasUnseenStory = userStories.any { !it.viewerUids.contains(myProfile.uid) }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.width(76.dp),
            ) {
                if (activeNote != null && person != null) {
                    Box(modifier = Modifier.clickable { onViewNote(person, activeNote) }) {
                        NoteBubblePill(text = activeNote.text, isPlaceholder = false)
                    }
                } else {
                    Spacer(modifier = Modifier.height(26.dp))
                }
                Spacer(modifier = Modifier.height(3.dp))
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .border(
                            width = if (userStories.isNotEmpty()) 2.5.dp else 2.dp,
                            brush = Brush.linearGradient(
                                when {
                                    hasUnseenStory -> listOf(Color(0xFFEC4899), Color(0xFFA855F7), BerryNeonCyan)
                                    userStories.isNotEmpty() -> listOf(InkMutedBlue.copy(alpha = 0.7f), DarkBorder)
                                    activeNote != null -> listOf(Color(0xFFA855F7), BerryNeonCyan)
                                    isOnlineNow -> listOf(BerryNeonCyan, BerryBlue)
                                    else -> listOf(DarkBorder, DarkBorder)
                                },
                            ),
                            shape = CircleShape,
                        )
                        .padding(3.dp)
                        .clickable {
                            when {
                                userStories.isNotEmpty() -> onViewStories(userStories)
                                activeNote != null && person != null -> onViewNote(person, activeNote)
                                else -> onOpenChat(uid)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    BerryAvatar(
                        photoData = person?.photoData,
                        displayName = name,
                        size = 54.dp,
                        showOnline = isOnlineNow,
                        borderColor = ObsidianNavy,
                    )
                }
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = name.substringBefore(" "),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = when {
                        userStories.isNotEmpty() -> if (userStories.size > 1) "${userStories.size} stories" else "Story"
                        isOnlineNow -> "Now"
                        person != null -> formatLastSeen(false, person.showOnlineStatus, person.lastSeen)
                            .removePrefix("Active ")
                            .removeSuffix(" ago")
                            .take(8)
                        else -> ""
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = if (hasUnseenStory) Color(0xFFF472B6) else InkMutedBlue,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun NoteBubblePill(text: String, isPlaceholder: Boolean) {
    Surface(
        color = if (isPlaceholder) CardNavy else Color(0xFF1A2F5A),
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(
            width = 1.dp,
            color = if (isPlaceholder) DarkBorder else BerryNeonCyan.copy(alpha = 0.45f),
        ),
        modifier = Modifier
            .heightIn(min = 24.dp)
            .widthIn(max = 74.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = if (isPlaceholder) InkMutedBlue else Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DarkConversationRow(
    item: ChatListItem,
    myUid: String,
    isSelected: Boolean,
    isPinned: Boolean = false,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val conv = item.conversation
    val partner = item.partner
    val rawName = partner?.fullName?.ifBlank { "My Chat Member" } ?: "My Chat Member"
    val name = conv.displayNameFor(item.partnerUid, rawName)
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
                if (isPinned) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = "Pinned",
                        tint = BerryNeonCyan,
                        modifier = Modifier.size(14.dp),
                    )
                }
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
                        MessageType.VIDEO -> Icons.Rounded.Videocam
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
    relation: FriendRelation? = null,
    onFriendAction: (() -> Unit)? = null,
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
        val pillLabel = when {
            isBlocked -> "Blocked"
            relation == FriendRelation.NONE -> "Add"
            relation == FriendRelation.INCOMING -> "Accept"
            relation == FriendRelation.OUTGOING -> "Requested"
            else -> "Message"
        }
        val pillBg = when {
            relation == FriendRelation.NONE || relation == FriendRelation.INCOMING -> BerryBlue
            relation == FriendRelation.OUTGOING -> CardNavy
            else -> BerryBlue.copy(alpha = 0.2f)
        }
        val pillFg = when {
            relation == FriendRelation.NONE || relation == FriendRelation.INCOMING -> Color.White
            relation == FriendRelation.OUTGOING -> InkMutedBlue
            else -> BerryNeonCyan
        }
        Surface(
            onClick = {
                if (!isBlocked) {
                    if (onFriendAction != null && relation != null && relation != FriendRelation.FRIENDS) {
                        onFriendAction()
                    } else {
                        onMessage()
                    }
                }
            },
            color = pillBg,
            shape = RoundedCornerShape(50),
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Text(
                    text = pillLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = pillFg,
                )
            }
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
private fun DarkFriendRequestRow(
    uid: String,
    profile: PublicProfile?,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onOpenProfile: () -> Unit,
) {
    val name = profile?.fullName?.ifBlank { "My Chat Member" } ?: "My Chat Member"
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenProfile)
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("friend_request_row_$uid"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BerryAvatar(
            photoData = profile?.photoData,
            displayName = name,
            size = 48.dp,
            showOnline = profile?.online == true && profile.showOnlineStatus,
            borderColor = ObsidianNavy,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (!profile?.username.isNullOrBlank()) "@${profile?.username}" else "Wants to be friends",
                style = MaterialTheme.typography.bodySmall,
                color = InkMutedBlue,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Surface(
                onClick = onAccept,
                color = BerryBlue,
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("accept_friend_$uid"),
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                    Text(
                        text = "Accept",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                    )
                }
            }
            Surface(
                onClick = onDecline,
                color = CardNavy,
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("decline_friend_$uid"),
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                    Text(
                        text = "Decline",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = InkMutedBlue,
                    )
                }
            }
        }
    }
}

@Composable
private fun DarkNaimAiRow(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("pinned_naim_ai_row"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(54.dp),
            contentAlignment = Alignment.Center,
        ) {
            NaimAiOrb(size = 48.dp)
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Naim AI",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                )
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = stringResource(R.string.cd_naim_ai),
                    tint = BerryNeonCyan,
                    modifier = Modifier.size(15.dp),
                )
            }
            Text(
                text = "Ask anything or share a photo ✨",
                style = MaterialTheme.typography.bodySmall,
                color = InkMutedBlue,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Surface(
            color = BerryNeonCyan.copy(alpha = 0.14f),
            shape = RoundedCornerShape(50),
        ) {
            Text(
                text = "AI",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = BerryNeonCyan,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
            )
        }
    }
}

@Composable
private fun DarkGroupRow(
    group: GroupChat,
    myUid: String,
    onClick: () -> Unit,
) {
    val unread = group.unreadCountFor(myUid)
    val isUnread = unread > 0L
    val senderPrefix = when {
        group.lastMessageType == MessageType.DELETED -> ""
        group.lastSenderUid == myUid -> "You: "
        !group.lastSenderName.isNullOrBlank() -> "${group.lastSenderName.substringBefore(" ")}: "
        else -> ""
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("group_row_${group.id}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BerryAvatar(
            photoData = group.photoData,
            displayName = group.name.ifBlank { "Group" },
            size = 54.dp,
            showOnline = false,
            borderColor = ObsidianNavy,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = group.name.ifBlank { "Group Chat" },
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
                    text = formatChatListTime(group.lastMessageAt ?: group.updatedAt),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = InkMutedBlue,
                )
            }
            Spacer(modifier = Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                val icon = when (group.lastMessageType) {
                    MessageType.IMAGE -> Icons.Rounded.Image
                    MessageType.VIDEO -> Icons.Rounded.Videocam
                    MessageType.VOICE -> Icons.Rounded.Mic
                    MessageType.FILE -> Icons.Rounded.AttachFile
                    MessageType.DELETED -> Icons.Rounded.Block
                    else -> null
                }
                if (icon != null) {
                    Icon(icon, contentDescription = null, tint = InkMutedBlue, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                }
                val preview = if (group.lastMessageText.isBlank()) {
                    "${group.memberUids.size} members"
                } else {
                    "$senderPrefix${group.lastMessageText}"
                }
                Text(
                    text = preview,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontWeight = if (isUnread) FontWeight.SemiBold else FontWeight.Normal,
                    ),
                    color = if (isUnread) Color.White.copy(alpha = 0.94f) else InkMutedBlue,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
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
