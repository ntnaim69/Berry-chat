package com.example.viewmodel

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.CallSignalingRepository
import com.example.data.ChatNotificationHelper
import com.example.data.RingtonePlayer
import com.example.data.SocialGroupRepository
import com.example.data.VideoMediaHelper
import com.example.data.WebRtcCallManager
import com.example.model.CallSession
import com.example.model.CallStatus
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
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
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.ConcurrentHashMap

@OptIn(ExperimentalCoroutinesApi::class)
class BerrySocialViewModel(
    val myUid: String,
    private val appContext: Context,
    private val socialRepo: SocialGroupRepository,
    private val callRepo: CallSignalingRepository,
) : ViewModel() {

    companion object {
        private const val INCOMING_CALL_FRESH_MS = 90_000L
    }

    private val _snackbar = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbar: SharedFlow<String> = _snackbar.asSharedFlow()

    private val _retryTick = MutableStateFlow(0)
    private var initialGroupsLoaded = false
    private val lastGroupNotifiedStamp = mutableMapOf<String, Long>()
    private val lastGroupNotifiedText = mutableMapOf<String, String>()
    private var notifyMessagesEnabled = true
    private var blockedUidsSet: Set<String> = emptySet()
    private var isAppForeground = true
    private var callerNameResolver: (String) -> String = { "Berry Chat user" }
    private val ringtonePlayer = RingtonePlayer(appContext)
    private var lastRingingCallId: String? = null

    fun setCallerNameResolver(resolver: (String) -> String) {
        callerNameResolver = resolver
    }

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

    // --- Call state ---
    private val _activeCall = MutableStateFlow<CallSession?>(null)
    val activeCall: StateFlow<CallSession?> = _activeCall.asStateFlow()

    private val _callManager = MutableStateFlow<WebRtcCallManager?>(null)
    val callManager: StateFlow<WebRtcCallManager?> = _callManager.asStateFlow()

    private val _callElapsedSec = MutableStateFlow(0)
    val callElapsedSec: StateFlow<Int> = _callElapsedSec.asStateFlow()

    private val _callHistory = MutableStateFlow<List<CallSession>>(emptyList())
    val callHistory: StateFlow<List<CallSession>> = _callHistory.asStateFlow()

    private val dismissedCallIds = ConcurrentHashMap.newKeySet<String>()
    private var currentCallId: String? = null
    private var callDocReady: Boolean = false
    private val pendingLocalCandidates = mutableListOf<Triple<String, String, Int>>()
    private var callDocJob: Job? = null
    private var remoteCandJob: Job? = null
    private var callTimerJob: Job? = null

    init {
        viewModelScope.launch {
            _retryTick.flatMapLatest {
                callRepo.observeCalls(myUid)
                    .retryWhen { cause, attempt ->
                        if (isTransientError(cause) && attempt < 6) {
                            delay(1_500L * (attempt + 1))
                            true
                        } else false
                    }
                    .catch { e -> if (e is CancellationException && e.cause == null) throw e }
            }.collect { sessions ->
                _callHistory.value = sessions.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                if (currentCallId != null) return@collect
                val now = System.currentTimeMillis()
                val incoming = sessions.firstOrNull { call ->
                    call.calleeUid == myUid &&
                        call.status == CallStatus.RINGING &&
                        !dismissedCallIds.contains(call.id) &&
                        !blockedUidsSet.contains(call.callerUid) &&
                        isCallFresh(call, now)
                }
                if (incoming != null) {
                    _activeCall.value = incoming
                    if (lastRingingCallId != incoming.id) {
                        lastRingingCallId = incoming.id
                        ringtonePlayer.start()
                        ChatNotificationHelper.showIncomingCallNotification(
                            context = appContext,
                            callId = incoming.id,
                            callerName = callerNameResolver(incoming.callerUid),
                            isVideo = incoming.isVideo(),
                        )
                    }
                } else if (_activeCall.value?.calleeUid == myUid && _activeCall.value?.status == CallStatus.RINGING) {
                    stopIncomingAlerts()
                    _activeCall.value = null
                }
            }
        }
    }

    private fun stopIncomingAlerts() {
        lastRingingCallId?.let { ChatNotificationHelper.cancelCallNotification(appContext, it) }
        lastRingingCallId = null
        ringtonePlayer.stop()
    }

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

    private fun isCallFresh(call: CallSession, nowMs: Long): Boolean {
        val stamp = call.createdAt?.toDate()?.time ?: return true
        return (nowMs - stamp) <= INCOMING_CALL_FRESH_MS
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

    // --- WebRTC Call Actions ---

    fun startCall(partnerUid: String, callType: String) {
        if (partnerUid.isBlank() || partnerUid == myUid || currentCallId != null) return
        val callId = CallSignalingRepository.generateCallId()
        val members = listOf(myUid, partnerUid).sorted()
        val isVideo = callType == com.example.model.CallType.VIDEO

        currentCallId = callId
        callDocReady = false
        synchronized(pendingLocalCandidates) { pendingLocalCandidates.clear() }
        val manager = WebRtcCallManager(appContext)
        _callManager.value = manager
        _callElapsedSec.value = 0
        _activeCall.value = CallSession(
            id = callId,
            memberUids = members,
            callerUid = myUid,
            calleeUid = partnerUid,
            callType = callType,
            status = CallStatus.RINGING,
        )

        manager.startAsCaller(
            isVideo = isVideo,
            onOfferReady = { offerSdp ->
                viewModelScope.launch {
                    val res = callRepo.createCall(callId, myUid, partnerUid, callType, offerSdp)
                    if (currentCallId != callId) return@launch
                    if (res.isFailure) {
                        emit(res.exceptionOrNull()?.message ?: "Could not start call.")
                        cleanupCallLocally()
                    } else {
                        callDocReady = true
                        flushLocalCandidates(callId, isCaller = true, members = members)
                        watchCallLifecycle(callId, isCaller = true)
                    }
                }
            },
            onIceCandidate = { cand, mid, idx ->
                queueOrSendLocalCandidate(callId, isCaller = true, members = members, cand = cand, mid = mid, idx = idx)
            },
            onError = { err ->
                viewModelScope.launch {
                    if (currentCallId == callId) {
                        emit(err)
                        endActiveCall()
                    }
                }
            },
        )
    }

    fun acceptIncomingCall(call: CallSession) {
        if (currentCallId != null) return
        stopIncomingAlerts()
        val offer = call.offer
        if (offer.isNullOrBlank()) {
            emit("Call offer unavailable.")
            declineIncomingCall(call)
            return
        }
        currentCallId = call.id
        callDocReady = false
        synchronized(pendingLocalCandidates) { pendingLocalCandidates.clear() }
        val manager = WebRtcCallManager(appContext)
        _callManager.value = manager
        _callElapsedSec.value = 0
        _activeCall.value = call.copy(status = CallStatus.ACTIVE)

        watchCallLifecycle(call.id, isCaller = false)
        manager.startAsCallee(
            isVideo = call.isVideo(),
            offerSdp = offer,
            onAnswerReady = { answerSdp ->
                viewModelScope.launch {
                    val res = callRepo.answerCall(call.id, answerSdp)
                    if (currentCallId != call.id) return@launch
                    if (res.isFailure) {
                        emit(res.exceptionOrNull()?.message ?: "Could not answer call.")
                        cleanupCallLocally()
                    } else {
                        callDocReady = true
                        flushLocalCandidates(call.id, isCaller = false, members = call.memberUids)
                        startCallTimer()
                    }
                }
            },
            onIceCandidate = { cand, mid, idx ->
                queueOrSendLocalCandidate(call.id, isCaller = false, members = call.memberUids, cand = cand, mid = mid, idx = idx)
            },
            onError = { err ->
                viewModelScope.launch {
                    if (currentCallId == call.id) {
                        emit(err)
                        endActiveCall()
                    }
                }
            },
        )
    }

    private fun queueOrSendLocalCandidate(
        callId: String,
        isCaller: Boolean,
        members: List<String>,
        cand: String,
        mid: String,
        idx: Int,
    ) {
        if (currentCallId != callId) return
        val shouldSendNow = synchronized(pendingLocalCandidates) {
            if (callDocReady) {
                true
            } else {
                if (pendingLocalCandidates.size < 64) {
                    pendingLocalCandidates.add(Triple(cand, mid, idx))
                }
                false
            }
        }
        if (shouldSendNow) {
            viewModelScope.launch {
                callRepo.addIceCandidate(callId, isCaller, members, myUid, cand, mid, idx)
            }
        }
    }

    private fun flushLocalCandidates(callId: String, isCaller: Boolean, members: List<String>) {
        val buffered = synchronized(pendingLocalCandidates) {
            val copy = pendingLocalCandidates.toList()
            pendingLocalCandidates.clear()
            copy
        }
        if (buffered.isEmpty()) return
        viewModelScope.launch {
            buffered.forEach { (cand, mid, idx) ->
                if (currentCallId != callId) return@launch
                callRepo.addIceCandidate(callId, isCaller, members, myUid, cand, mid, idx)
            }
        }
    }

    fun declineIncomingCall(call: CallSession) {
        stopIncomingAlerts()
        dismissedCallIds.add(call.id)
        if (_activeCall.value?.id == call.id) {
            _activeCall.value = null
        }
        viewModelScope.launch {
            callRepo.updateCallStatus(call.id, CallStatus.DECLINED)
        }
    }

    fun handleCallNotificationAction(callId: String, action: String?) {
        val target = _callHistory.value.firstOrNull { it.id == callId }
            ?: _activeCall.value?.takeIf { it.id == callId }
            ?: return
        when (action) {
            ChatNotificationHelper.CALL_ACTION_DECLINE -> declineIncomingCall(target)
            ChatNotificationHelper.CALL_ACTION_ANSWER -> acceptIncomingCall(target)
        }
    }

    fun endActiveCall() {
        val call = _activeCall.value
        val id = currentCallId ?: call?.id
        if (id != null) {
            dismissedCallIds.add(id)
            val nextStatus = if (call?.status == CallStatus.RINGING && call.callerUid == myUid) {
                CallStatus.MISSED
            } else {
                CallStatus.ENDED
            }
            viewModelScope.launch {
                callRepo.updateCallStatus(id, nextStatus)
            }
        }
        cleanupCallLocally()
    }

    private fun watchCallLifecycle(callId: String, isCaller: Boolean) {
        callDocJob?.cancel()
        callDocJob = viewModelScope.launch {
            callRepo.observeCall(callId)
                .catch { e -> if (e is CancellationException && e.cause == null) throw e }
                .collect { session ->
                    if (session == null) {
                        cleanupCallLocally()
                        return@collect
                    }
                    _activeCall.value = session
                    if (CallStatus.isTerminal(session.status)) {
                        dismissedCallIds.add(callId)
                        cleanupCallLocally()
                        return@collect
                    }
                    if (isCaller && !session.answer.isNullOrBlank()) {
                        _callManager.value?.setRemoteAnswer(session.answer)
                        if (callTimerJob == null) startCallTimer()
                    }
                }
        }

        remoteCandJob?.cancel()
        remoteCandJob = viewModelScope.launch {
            callRepo.observeRemoteCandidates(callId, isCaller, myUid)
                .catch { e -> if (e is CancellationException && e.cause == null) throw e }
                .collect { cand ->
                    _callManager.value?.addRemoteIceCandidate(cand)
                }
        }
    }

    private fun startCallTimer() {
        callTimerJob?.cancel()
        callTimerJob = viewModelScope.launch {
            var sec = 0
            while (isActive) {
                _callElapsedSec.value = sec
                delay(1_000L)
                sec++
            }
        }
    }

    private fun cleanupCallLocally(releaseAsync: Boolean = true) {
        stopIncomingAlerts()
        callDocJob?.cancel()
        callDocJob = null
        remoteCandJob?.cancel()
        remoteCandJob = null
        callTimerJob?.cancel()
        callTimerJob = null
        callDocReady = false
        synchronized(pendingLocalCandidates) { pendingLocalCandidates.clear() }
        val mgr = _callManager.value
        _callManager.value = null
        currentCallId = null
        _activeCall.value = null
        _callElapsedSec.value = 0
        if (mgr != null) {
            if (releaseAsync) {
                viewModelScope.launch(Dispatchers.Default) { mgr.release() }
            } else {
                mgr.release()
            }
        }
    }

    fun toggleMute() = _callManager.value?.toggleMute()
    fun toggleSpeaker() = _callManager.value?.toggleSpeaker()
    fun toggleCamera() = _callManager.value?.toggleCamera()
    fun switchCamera() = _callManager.value?.switchCamera()

    fun startScreenShare(projectionData: Intent) {
        _callManager.value?.startScreenShare(projectionData) { err -> emit(err) }
    }

    fun stopScreenShare() {
        _callManager.value?.stopScreenShare()
    }

    override fun onCleared() {
        stopIncomingAlerts()
        cleanupCallLocally(releaseAsync = false)
        super.onCleared()
    }

    class Factory(
        private val uid: String,
        private val appContext: Context,
        private val socialRepo: SocialGroupRepository,
        private val callRepo: CallSignalingRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return BerrySocialViewModel(uid, appContext, socialRepo, callRepo) as T
        }
    }
}
