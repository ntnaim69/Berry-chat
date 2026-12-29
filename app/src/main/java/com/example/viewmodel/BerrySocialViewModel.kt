package com.example.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.ChatNotificationHelper
import com.example.data.SocialGroupRepository
import com.example.data.VideoMediaHelper
import com.example.model.ChatMessage
import com.example.model.EncodedMedia
import com.example.model.EncodedVideo
import com.example.model.FriendRelation
import com.example.model.FriendRequest
import com.example.model.FriendStatus
import com.example.model.GroupChat
import com.example.model.LoadState
import com.example.model.MessageType
import com.example.model.StoryItem
import com.example.model.UserNote
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class BerrySocialViewModel(
    val myUid: String,
    private val appContext: Context,
    private val socialRepo: SocialGroupRepository,
) : ViewModel() {

    private val _snackbar = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbar: SharedFlow<String> = _snackbar.asSharedFlow()

    private val _retryTick = MutableStateFlow(0)
    private var initialGroupsLoaded = false
    private val lastGroupNotifiedStamp = mutableMapOf<String, Long>()
    private val lastGroupNotifiedText = mutableMapOf<String, String>()
    private var notifyMessagesEnabled = true
    private var blockedUidsSet: Set<String> = emptySet()
    private var isAppForeground = true

    fun updateNotificationPrefs(enabled: Boolean, blocked: Set<String>) {
        notifyMessagesEnabled = enabled
        blockedUidsSet = blocked
    }

    fun setAppForeground(foreground: Boolean) {
        isAppForeground = foreground
    }

    fun retry() {
        _retryTick.update { it + 1 }
    }

    private fun isTransientError(e: Throwable): Boolean {
        val fs = (e as? FirebaseFirestoreException) ?: (e.cause as? FirebaseFirestoreException) ?: return false
        return fs.code == FirebaseFirestoreException.Code.UNAVAILABLE ||
            fs.code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ||
            fs.code == FirebaseFirestoreException.Code.ABORTED ||
            fs.code == FirebaseFirestoreException.Code.INTERNAL ||
            fs.code == FirebaseFirestoreException.Code.UNKNOWN
    }

    val friendRequests: StateFlow<List<FriendRequest>> = _retryTick
        .flatMapLatest {
            socialRepo.observeFriendRequests(myUid)
                .retryWhen { cause, attempt ->
                    if (isTransientError(cause) && attempt < 6) {
                        delay(1_500L * (attempt + 1))
                        true
                    } else false
                }
                .catch { e -> if (e is CancellationException && e.cause == null) throw e }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val friendUids: StateFlow<Set<String>> = friendRequests
        .map { list ->
            list.filter { it.status == FriendStatus.ACCEPTED }
                .map { it.otherUid(myUid) }
                .filter { it.isNotEmpty() }
                .toSet()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val incomingRequests: StateFlow<List<FriendRequest>> = friendRequests
        .map { list -> list.filter { it.status == FriendStatus.PENDING && it.toUid == myUid } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val outgoingRequests: StateFlow<List<FriendRequest>> = friendRequests
        .map { list -> list.filter { it.status == FriendStatus.PENDING && it.fromUid == myUid } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val notes: StateFlow<Map<String, UserNote>> = _retryTick
        .flatMapLatest {
            socialRepo.observeRecentNotes()
                .retryWhen { cause, attempt ->
                    if (isTransientError(cause) && attempt < 6) {
                        delay(1_500L * (attempt + 1))
                        true
                    } else false
                }
                .catch { e -> if (e is CancellationException && e.cause == null) throw e }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val stories: StateFlow<List<StoryItem>> = _retryTick
        .flatMapLatest {
            socialRepo.observeStories()
                .retryWhen { cause, attempt ->
                    if (isTransientError(cause) && attempt < 6) {
                        delay(1_500L * (attempt + 1))
                        true
                    } else false
                }
                .catch { e -> if (e is CancellationException && e.cause == null) throw e }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val groups: StateFlow<List<GroupChat>> = _retryTick
        .flatMapLatest {
            socialRepo.observeGroups(myUid)
                .retryWhen { cause, attempt ->
                    if (isTransientError(cause) && attempt < 6) {
                        delay(1_500L * (attempt + 1))
                        true
                    } else false
                }
                .onEach { list -> handleIncomingGroupNotifications(list) }
                .catch { e -> if (e is CancellationException && e.cause == null) throw e }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _activeGroupId = MutableStateFlow<String?>(null)
    val activeGroupId: StateFlow<String?> = _activeGroupId.asStateFlow()

    val activeGroup: StateFlow<GroupChat?> = combine(activeGroupId, groups) { id, list ->
        if (id.isNullOrBlank()) null else list.firstOrNull { it.id == id }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val activeGroupMessages: StateFlow<LoadState<List<ChatMessage>>> = combine(
        activeGroupId,
        _retryTick,
    ) { groupId, _ -> groupId }
        .flatMapLatest { groupId ->
            if (groupId.isNullOrBlank()) {
                flowOf(LoadState.Success(emptyList()))
            } else {
                socialRepo.observeGroupMessages(myUid, groupId)
                    .retryWhen { cause, attempt ->
                        if (isTransientError(cause) && attempt < 6) {
                            delay(1_500L * (attempt + 1))
                            true
                        } else false
                    }
                    .map<List<ChatMessage>, LoadState<List<ChatMessage>>> { LoadState.Success(it) }
                    .onStart { emit(LoadState.Loading) }
                    .catch { e ->
                        if (e is CancellationException && e.cause == null) throw e
                        emit(LoadState.Error(e.message ?: "Unable to load group messages."))
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LoadState.Loading)

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _isUploadingVideo = MutableStateFlow(false)
    val isUploadingVideo: StateFlow<Boolean> = _isUploadingVideo.asStateFlow()

    private val _loadingVideoId = MutableStateFlow<String?>(null)
    val loadingVideoId: StateFlow<String?> = _loadingVideoId.asStateFlow()

    private val _playingVideoFile = MutableStateFlow<File?>(null)
    val playingVideoFile: StateFlow<File?> = _playingVideoFile.asStateFlow()

    private fun handleIncomingGroupNotifications(list: List<GroupChat>) {
        if (!initialGroupsLoaded) {
            initialGroupsLoaded = true
            list.forEach { grp ->
                lastGroupNotifiedStamp[grp.id] = grp.lastMessageAt?.toDate()?.time ?: 0L
                lastGroupNotifiedText[grp.id] = grp.lastMessageText
            }
            return
        }
        if (!notifyMessagesEnabled) return

        for (grp in list) {
            val stamp = grp.lastMessageAt?.toDate()?.time ?: 0L
            val prev = lastGroupNotifiedStamp[grp.id] ?: 0L
            val prevText = lastGroupNotifiedText[grp.id]
            val isNewer = stamp > prev || (stamp > 0L && stamp == prev && grp.lastMessageText != prevText)
            if (!isNewer) continue
            lastGroupNotifiedStamp[grp.id] = stamp
            lastGroupNotifiedText[grp.id] = grp.lastMessageText

            if (grp.lastSenderUid == myUid ||
                grp.unreadCountFor(myUid) <= 0L ||
                grp.id == _activeGroupId.value ||
                blockedUidsSet.contains(grp.lastSenderUid)
            ) {
                continue
            }
            val senderName = grp.lastSenderName?.takeIf { it.isNotBlank() } ?: "Member"
            val preview = grp.lastMessageText.ifBlank { "New message" }
            val posted = ChatNotificationHelper.showGroupMessageNotification(
                context = appContext,
                groupId = grp.id,
                groupName = grp.name,
                senderName = senderName,
                preview = preview,
            )
            if (!posted || isAppForeground) {
                val grpLabel = grp.name.ifBlank { "Group" }
                emit("$grpLabel • $senderName: ${preview.take(48)}")
            }
        }
    }

    private fun emit(msg: String) {
        _snackbar.tryEmit(msg)
    }

    fun relationWith(uid: String, requests: List<FriendRequest> = friendRequests.value): FriendRelation {
        val req = requests.firstOrNull { it.otherUid(myUid) == uid } ?: return FriendRelation.NONE
        return when {
            req.status == FriendStatus.ACCEPTED -> FriendRelation.FRIENDS
            req.toUid == myUid -> FriendRelation.INCOMING
            else -> FriendRelation.OUTGOING
        }
    }

    // --- Friend Actions ---

    fun sendFriendRequest(targetUid: String) {
        viewModelScope.launch {
            socialRepo.sendFriendRequest(myUid, targetUid)
                .onSuccess { emit("Friend request sent") }
                .onFailure { emit(it.message ?: "Could not send friend request.") }
        }
    }

    fun acceptFriendRequest(otherUid: String) {
        viewModelScope.launch {
            socialRepo.acceptFriendRequest(myUid, otherUid)
                .onSuccess { emit("Friend request accepted") }
                .onFailure { emit(it.message ?: "Could not accept request.") }
        }
    }

    fun removeFriendOrRequest(otherUid: String, message: String) {
        viewModelScope.launch {
            socialRepo.deleteFriendRequest(myUid, otherUid)
                .onSuccess { emit(message) }
                .onFailure { emit(it.message ?: "Action failed.") }
        }
    }

    // --- Note Actions ---

    fun saveMyNote(text: String) {
        viewModelScope.launch {
            socialRepo.saveMyNote(myUid, text)
                .onSuccess { emit("Note shared for 24 hours") }
                .onFailure { emit(it.message ?: "Could not post note.") }
        }
    }

    fun deleteMyNote() {
        viewModelScope.launch {
            socialRepo.deleteMyNote(myUid)
                .onSuccess { emit("Note removed") }
                .onFailure { emit(it.message ?: "Could not delete note.") }
        }
    }

    // --- Story Actions ---

    fun createStory(
        mediaType: String,
        text: String,
        imageData: String?,
        bgPreset: String,
        onDone: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            socialRepo.createStory(myUid, mediaType, text, imageData, bgPreset)
                .onSuccess {
                    emit("Story posted for 24 hours")
                    onDone()
                }
                .onFailure { emit(it.message ?: "Could not post story.") }
            _isBusy.value = false
        }
    }

    fun markStoryViewed(story: StoryItem) {
        if (story.uid == myUid || story.viewerUids.contains(myUid)) return
        viewModelScope.launch {
            socialRepo.markStoryViewed(story.id, myUid)
        }
    }

    fun deleteStory(storyId: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            socialRepo.deleteStory(storyId)
                .onSuccess {
                    emit("Story deleted")
                    onDone()
                }
                .onFailure { emit(it.message ?: "Could not delete story.") }
        }
    }

    // --- DM Customization & Video ---

    fun saveDmCustomization(
        partnerUid: String,
        themeId: String,
        wallpaperId: String,
        wallpaperData: String?,
        clearWallpaperData: Boolean,
        nicknames: Map<String, String>,
    ) {
        viewModelScope.launch {
            socialRepo.updateConversationCustomization(
                myUid = myUid,
                partnerUid = partnerUid,
                themeId = themeId,
                wallpaperId = wallpaperId,
                wallpaperData = wallpaperData,
                clearWallpaperData = clearWallpaperData,
                nicknames = nicknames,
            ).onSuccess { emit("Chat updated") }
                .onFailure { emit(it.message ?: "Could not update chat.") }
        }
    }

    fun sendDmVideoFromUri(
        partnerUid: String,
        uri: Uri,
        caption: String = "",
        replyTo: ChatMessage? = null,
        replySenderName: String? = null,
        onDone: () -> Unit = {},
    ) {
        if (_isUploadingVideo.value) return
        viewModelScope.launch {
            _isUploadingVideo.value = true
            val encoded = VideoMediaHelper.encodeVideoUri(appContext, uri)
            val video = encoded.getOrNull()
            if (video == null) {
                _isUploadingVideo.value = false
                emit(encoded.exceptionOrNull()?.message ?: "Could not process video.")
                return@launch
            }
            sendDmVideo(partnerUid, video, caption, replyTo, replySenderName, onDone)
        }
    }

    fun sendDmVideo(
        partnerUid: String,
        video: EncodedVideo,
        caption: String = "",
        replyTo: ChatMessage? = null,
        replySenderName: String? = null,
        onDone: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _isUploadingVideo.value = true
            socialRepo.sendDmVideo(myUid, partnerUid, video, caption, replyTo, replySenderName)
                .onSuccess { onDone() }
                .onFailure { emit(it.message ?: "Could not send video.") }
            _isUploadingVideo.value = false
        }
    }

    fun openVideoMessage(isGroup: Boolean, parentId: String, message: ChatMessage) {
        if (_loadingVideoId.value != null) return
        viewModelScope.launch {
            _loadingVideoId.value = message.id
            val inline = message.mediaData
            val chunks = if (!inline.isNullOrEmpty() || message.chunkCount <= 0) {
                emptyList()
            } else {
                socialRepo.loadMessageChunks(isGroup, parentId, message.id, myUid)
                    .getOrElse { err ->
                        _loadingVideoId.value = null
                        emit(err.message ?: "Could not load video.")
                        return@launch
                    }
            }
            val fileRes = VideoMediaHelper.decodeChunksToCacheFile(
                context = appContext,
                messageId = message.id,
                inlineBase64 = inline,
                chunks = chunks,
            )
            _loadingVideoId.value = null
            fileRes.onSuccess { _playingVideoFile.value = it }
                .onFailure { emit(it.message ?: "Could not open video.") }
        }
    }

    fun closeVideoPlayer() {
        _playingVideoFile.value = null
    }

    // --- Group Actions ---

    fun setActiveGroup(groupId: String?) {
        _activeGroupId.value = groupId
    }

    fun createGroup(
        myName: String,
        name: String,
        photoData: String?,
        memberUids: List<String>,
        onCreated: (String) -> Unit,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = socialRepo.createGroup(myUid, myName, name, memberUids, photoData)
            _isBusy.value = false
            res.onSuccess { id ->
                emit("Group created")
                onCreated(id)
            }.onFailure { emit(it.message ?: "Could not create group.") }
        }
    }

    fun addGroupMembers(group: GroupChat, newUids: List<String>) {
        if (newUids.isEmpty()) return
        viewModelScope.launch {
            socialRepo.addGroupMembers(group.id, group.memberUids, newUids)
                .onSuccess { emit("Members added") }
                .onFailure { emit(it.message ?: "Could not add members.") }
        }
    }

    fun removeGroupMember(group: GroupChat, targetUid: String, onLeftGroup: () -> Unit = {}) {
        viewModelScope.launch {
            socialRepo.removeGroupMember(group.id, group.memberUids, targetUid)
                .onSuccess { deleted ->
                    if (targetUid == myUid || deleted) {
                        emit(if (deleted) "Group deleted" else "Left group")
                        onLeftGroup()
                    } else {
                        emit("Member removed")
                    }
                }
                .onFailure { emit(it.message ?: "Could not update group members.") }
        }
    }

    fun renameGroup(groupId: String, newName: String) {
        viewModelScope.launch {
            socialRepo.updateGroupInfo(groupId, name = newName, photoChanged = false, photoData = null)
                .onSuccess { emit("Group renamed") }
                .onFailure { emit(it.message ?: "Could not rename group.") }
        }
    }

    fun changeGroupPhoto(groupId: String, photoData: String?) {
        viewModelScope.launch {
            socialRepo.updateGroupInfo(groupId, name = null, photoChanged = true, photoData = photoData)
                .onSuccess { emit("Group photo updated") }
                .onFailure { emit(it.message ?: "Could not update group photo.") }
        }
    }

    fun updateGroupDescription(groupId: String, description: String) {
        viewModelScope.launch {
            socialRepo.updateGroupDescription(groupId, description)
                .onSuccess { emit("Group description updated") }
                .onFailure { emit(it.message ?: "Could not update group description.") }
        }
    }

    fun setGroupAdmin(group: GroupChat, targetUid: String, makeAdmin: Boolean) {
        viewModelScope.launch {
            socialRepo.setGroupAdmin(group.id, group.adminUids, targetUid, makeAdmin)
                .onSuccess { emit(if (makeAdmin) "Promoted to admin" else "Removed admin role") }
                .onFailure { emit(it.message ?: "Could not update admin role.") }
        }
    }

    fun saveGroupCustomization(
        group: GroupChat,
        themeId: String,
        wallpaperId: String,
        wallpaperData: String?,
        clearWallpaperData: Boolean,
        nicknames: Map<String, String>,
    ) {
        viewModelScope.launch {
            socialRepo.updateGroupCustomization(
                groupId = group.id,
                memberUids = group.memberUids,
                themeId = themeId,
                wallpaperId = wallpaperId,
                wallpaperData = wallpaperData,
                clearWallpaperData = clearWallpaperData,
                nicknames = nicknames,
            ).onSuccess { emit("Group theme updated") }
                .onFailure { emit(it.message ?: "Could not update group theme.") }
        }
    }

    fun sendGroupText(
        myName: String,
        group: GroupChat,
        text: String,
        replyTo: ChatMessage? = null,
        replySenderName: String? = null,
        onSent: () -> Unit = {},
    ) {
        if (text.trim().isEmpty()) return
        viewModelScope.launch {
            socialRepo.sendGroupMessage(
                myUid = myUid,
                myName = myName,
                group = group,
                messageType = MessageType.TEXT,
                text = text,
                replyTo = replyTo,
                replySenderName = replySenderName,
            ).onSuccess { onSent() }
                .onFailure { emit(it.message ?: "Failed to send message.") }
        }
    }

    fun sendGroupMedia(
        myName: String,
        group: GroupChat,
        messageType: String,
        media: EncodedMedia,
        caption: String = "",
        voiceDurationSec: Int? = null,
        replyTo: ChatMessage? = null,
        replySenderName: String? = null,
        onDone: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            socialRepo.sendGroupMessage(
                myUid = myUid,
                myName = myName,
                group = group,
                messageType = messageType,
                text = caption,
                media = media,
                voiceDurationSec = voiceDurationSec,
                replyTo = replyTo,
                replySenderName = replySenderName,
            ).onSuccess { onDone() }
                .onFailure { emit(it.message ?: "Failed to send attachment.") }
            _isBusy.value = false
        }
    }

    fun sendGroupVideoFromUri(
        myName: String,
        group: GroupChat,
        uri: Uri,
        caption: String = "",
        replyTo: ChatMessage? = null,
        replySenderName: String? = null,
        onDone: () -> Unit = {},
    ) {
        if (_isUploadingVideo.value) return
        viewModelScope.launch {
            _isUploadingVideo.value = true
            val encoded = VideoMediaHelper.encodeVideoUri(appContext, uri)
            val video = encoded.getOrNull()
            if (video == null) {
                _isUploadingVideo.value = false
                emit(encoded.exceptionOrNull()?.message ?: "Could not process video.")
                return@launch
            }
            socialRepo.sendGroupVideo(myUid, myName, group, video, caption, replyTo, replySenderName)
                .onSuccess { onDone() }
                .onFailure { emit(it.message ?: "Failed to send video.") }
            _isUploadingVideo.value = false
        }
    }

    fun editGroupMessage(groupId: String, message: ChatMessage, newText: String, isLatest: Boolean) {
        viewModelScope.launch {
            socialRepo.editGroupMessage(groupId, message.id, newText, isLatest)
                .onFailure { emit(it.message ?: "Failed to edit message.") }
        }
    }

    fun unsendGroupMessage(groupId: String, message: ChatMessage, isLatest: Boolean) {
        viewModelScope.launch {
            socialRepo.unsendGroupMessage(groupId, message.id, isLatest)
                .onFailure { emit(it.message ?: "Failed to unsend message.") }
        }
    }

    fun toggleGroupReaction(groupId: String, message: ChatMessage, emoji: String) {
        viewModelScope.launch {
            socialRepo.toggleGroupReaction(groupId, message.id, message.reactions, myUid, emoji)
                .onFailure { emit(it.message ?: "Failed to react.") }
        }
    }

    fun markGroupRead(group: GroupChat) {
        if (group.unreadCountFor(myUid) <= 0L) return
        viewModelScope.launch {
            socialRepo.markGroupRead(group.id, myUid)
        }
    }

    class Factory(
        private val uid: String,
        private val appContext: Context,
        private val socialRepo: SocialGroupRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return BerrySocialViewModel(uid, appContext, socialRepo) as T
        }
    }
}
