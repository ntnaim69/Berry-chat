package com.example.viewmodel

import android.content.Context
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.BerryRepository
import com.example.data.ChatNotificationHelper
import com.example.data.GoogleAuthHelper
import com.example.data.LocalPrefsRepository
import com.example.model.AppConfig
import com.example.model.ChatListItem
import com.example.model.ChatMessage
import com.example.model.Conversation
import com.example.model.EncodedMedia
import com.example.model.LoadState
import com.example.model.LoginSession
import com.example.model.MessageType
import com.example.model.PrivateUser
import com.example.model.PublicProfile
import com.example.model.buildConversationId
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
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
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class BerryViewModel(
    val myUid: String,
    private val appContext: Context,
    private val repository: BerryRepository,
    private val localPrefs: LocalPrefsRepository,
) : ViewModel() {

    private val _snackbar = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbar: SharedFlow<String> = _snackbar.asSharedFlow()

    private val _profileCache = MutableStateFlow<Map<String, PublicProfile>>(emptyMap())
    val profileCache: StateFlow<Map<String, PublicProfile>> = _profileCache.asStateFlow()

    private val profileListeners = mutableMapOf<String, Job>()

    private val _activePartnerUid = MutableStateFlow<String?>(null)
    val activePartnerUid: StateFlow<String?> = _activePartnerUid.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchResults = MutableStateFlow<List<PublicProfile>>(emptyList())
    val searchResults: StateFlow<List<PublicProfile>> = _searchResults.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    private val _discoverablePeople = MutableStateFlow<List<PublicProfile>>(emptyList())
    val discoverablePeople: StateFlow<List<PublicProfile>> = _discoverablePeople.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    val appConfig: StateFlow<AppConfig> = repository.observeAppConfig()
        .catch { e ->
            if (e is CancellationException && e.cause == null) throw e
            emit(AppConfig.Default)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppConfig.Default)

    private var typingClearJob: Job? = null
    private var lastTypingPartnerUid: String? = null
    private var lastTypingSent: Boolean = false
    private var lastTypingSentAtMs: Long = 0L
    private val inFlightReadMsgIds = mutableSetOf<String>()
    private var inFlightUnreadConvId: String? = null
    private var lastObservedMessagesPartner: String? = null
    private var initialConvLoaded = false
    private val lastNotifiedStamp = mutableMapOf<String, Long>()
    private val lastNotifiedText = mutableMapOf<String, String>()
    private var isAppForeground = true

    private val _retryTick = MutableStateFlow(0)
    private var fcmSyncedForSession = false
    private var sessionRegistered = false
    private var lastReconnectAtMs = 0L

    private val _currentSessionId = MutableStateFlow("")
    val currentSessionId: StateFlow<String> = _currentSessionId.asStateFlow()

    val sessions: StateFlow<List<LoginSession>> = _retryTick
        .flatMapLatest {
            repository.observeSessions(myUid)
                .onEach { list ->
                    val cid = _currentSessionId.value
                    if (cid.isNotBlank() && list.any { it.id == cid && it.revoked }) {
                        emitMessage("This session was signed out remotely.")
                        signOut(appContext)
                    }
                }
                .catch { e ->
                    if (e is CancellationException && e.cause == null) throw e
                    emit(emptyList())
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setAppForeground(foreground: Boolean) {
        isAppForeground = foreground
    }

    private fun isTransientError(e: Throwable): Boolean {
        val fs = (e as? FirebaseFirestoreException) ?: (e.cause as? FirebaseFirestoreException) ?: return false
        return fs.code == FirebaseFirestoreException.Code.UNAVAILABLE ||
            fs.code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ||
            fs.code == FirebaseFirestoreException.Code.ABORTED ||
            fs.code == FirebaseFirestoreException.Code.INTERNAL ||
            fs.code == FirebaseFirestoreException.Code.UNKNOWN
    }

    val myProfileState: StateFlow<LoadState<PublicProfile?>> = _retryTick
        .flatMapLatest {
            repository.observePublicProfile(myUid)
                .map<PublicProfile?, LoadState<PublicProfile?>> { LoadState.Success(it) }
                .catch { e ->
                    if (e is CancellationException) {
                        val root = e.cause
                        if (root == null) throw e
                        emit(LoadState.Error(root.message ?: "Unable to load profile."))
                    } else {
                        emit(LoadState.Error(e.message ?: "Unable to load profile."))
                    }
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LoadState.Loading)

    val myPrivateState: StateFlow<PrivateUser?> = _retryTick
        .flatMapLatest {
            repository.observePrivateUser(myUid)
                .onEach { user ->
                    if (user != null) {
                        localPrefs.setDarkMode(user.darkMode)
                        localPrefs.setRememberSession(user.rememberSession)
                        user.blockedUids.forEach { ensureProfileObserved(it) }
                        if (!fcmSyncedForSession) {
                            fcmSyncedForSession = true
                            syncFcmToken()
                        }
                        if (!sessionRegistered) {
                            sessionRegistered = true
                            registerCurrentSession()
                        }
                    }
                }
                .catch { e ->
                    if (e is CancellationException && e.cause == null) throw e
                    emit(null)
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val conversationsState: StateFlow<LoadState<List<Conversation>>> = _retryTick
        .flatMapLatest {
            repository.observeConversations(myUid)
                .retryWhen { cause, attempt ->
                    if (isTransientError(cause) && attempt < 6) {
                        delay(1_500L * (attempt + 1))
                        true
                    } else {
                        false
                    }
                }
                .onEach { list ->
                    list.forEach { conv ->
                        val partner = conv.partnerUid(myUid)
                        if (partner.isNotEmpty()) ensureProfileObserved(partner)
                    }
                    handleIncomingNotifications(list)
                }
                .map<List<Conversation>, LoadState<List<Conversation>>> { LoadState.Success(it) }
                .catch { e ->
                    if (e is CancellationException) {
                        val root = e.cause
                        if (root == null) throw e
                        emit(LoadState.Error(root.message ?: "Unable to load conversations."))
                    } else {
                        emit(LoadState.Error(e.message ?: "Unable to load conversations."))
                    }
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LoadState.Loading)

    val chatListItems: StateFlow<LoadState<List<ChatListItem>>> = combine(
        conversationsState,
        profileCache,
    ) { state, cache ->
        when (state) {
            is LoadState.Loading -> LoadState.Loading
            is LoadState.Error -> state
            is LoadState.Success -> LoadState.Success(
                state.data.map { conv ->
                    val partnerUid = conv.partnerUid(myUid)
                    ChatListItem(
                        conversation = conv,
                        partner = cache[partnerUid],
                        partnerUid = partnerUid,
                    )
                },
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LoadState.Loading)

    val activeConversation: StateFlow<Conversation?> = combine(
        activePartnerUid,
        conversationsState,
    ) { partnerUid, state ->
        if (partnerUid.isNullOrBlank()) null
        else (state as? LoadState.Success)?.data?.firstOrNull { it.partnerUid(myUid) == partnerUid }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val activePartner: StateFlow<PublicProfile?> = combine(
        activePartnerUid,
        profileCache,
    ) { partnerUid, cache ->
        partnerUid?.let { cache[it] }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val activeMessages: StateFlow<LoadState<List<ChatMessage>>> = combine(
        activePartnerUid,
        _retryTick,
    ) { partnerUid, _ -> partnerUid }
        .flatMapLatest { partnerUid ->
            if (partnerUid.isNullOrBlank()) {
                lastObservedMessagesPartner = null
                flowOf(LoadState.Success(emptyList()))
            } else {
                val convId = buildConversationId(myUid, partnerUid)
                val partnerChanged = lastObservedMessagesPartner != partnerUid
                lastObservedMessagesPartner = partnerUid
                repository.observeMessages(myUid, convId)
                    .retryWhen { cause, attempt ->
                        if (isTransientError(cause) && attempt < 6) {
                            delay(1_500L * (attempt + 1))
                            true
                        } else {
                            false
                        }
                    }
                    .map<List<ChatMessage>, LoadState<List<ChatMessage>>> { LoadState.Success(it) }
                    .onStart { if (partnerChanged) emit(LoadState.Loading) }
                    .catch { e ->
                        if (e is CancellationException) {
                            val root = e.cause
                            if (root == null) throw e
                            emit(LoadState.Error(root.message ?: "Unable to load messages."))
                        } else {
                            emit(LoadState.Error(e.message ?: "Unable to load messages."))
                        }
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LoadState.Loading)

    init {
        refreshDiscoverable()
        viewModelScope.launch {
            _currentSessionId.value = localPrefs.getOrCreateSessionId()
        }
        viewModelScope.launch {
            _searchQuery
                .debounce(260)
                .distinctUntilChanged()
                .collect { query ->
                    if (query.isBlank()) {
                        _searchResults.value = emptyList()
                        _isSearching.value = false
                    } else {
                        _isSearching.value = true
                        val result = repository.searchUsers(myUid, query)
                        result.onSuccess { list ->
                            _searchResults.value = list
                            _profileCache.update { cache ->
                                cache + list.associateBy { it.uid }
                            }
                        }.onFailure { err ->
                            emitMessage(err.message ?: "Search failed.")
                        }
                        _isSearching.value = false
                    }
                }
        }
    }

    fun retry() {
        _retryTick.update { it + 1 }
        refreshDiscoverable()
    }

    fun reconnectNetwork(showToast: Boolean = false) {
        val now = System.currentTimeMillis()
        val cooldownMs = if (showToast) 2_000L else 10_000L
        if (now - lastReconnectAtMs < cooldownMs) return
        lastReconnectAtMs = now
        viewModelScope.launch {
            if (showToast) emitMessage("Reconnecting to send pending messages…")
            repository.forceReconnect()
            val flushed = repository.waitForPendingWrites(timeoutMs = 10_000L)
            if (showToast) {
                if (flushed) {
                    emitMessage("Connected — pending messages synced.")
                } else {
                    emitMessage("Still waiting for server. Check your internet or try reopening the app.")
                }
            }
        }
    }

    fun hasPendingActiveMessages(): Boolean {
        return (activeMessages.value as? LoadState.Success)?.data?.any { it.isPending } == true
    }

    fun refreshDiscoverable() {
        viewModelScope.launch {
            val list = repository.loadDiscoverablePeople(myUid)
            _discoverablePeople.value = list
            _profileCache.update { it + list.associateBy { p -> p.uid } }
        }
    }

    fun emitMessage(text: String) {
        _snackbar.tryEmit(text)
    }

    fun ensureProfileObserved(uid: String) {
        if (uid.isBlank() || uid == myUid || profileListeners.containsKey(uid)) return
        profileListeners[uid] = viewModelScope.launch {
            repository.observePublicProfile(uid)
                .catch { e ->
                    if (e is CancellationException && e.cause == null) throw e
                }
                .collect { profile ->
                    if (profile != null) {
                        _profileCache.update { it + (uid to profile) }
                    }
                }
        }
    }

    fun setActivePartner(partnerUid: String?) {
        val previous = _activePartnerUid.value
        if (previous != null && previous != partnerUid) {
            setTyping(previous, false)
        }
        _activePartnerUid.value = partnerUid
        if (partnerUid != null) {
            ensureProfileObserved(partnerUid)
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    suspend fun checkUsernameAvailable(handle: String): Boolean {
        return repository.isUsernameAvailable(handle, myUid).getOrDefault(false)
    }

    fun createProfile(
        email: String,
        fullName: String,
        username: String,
        phone: String?,
        bio: String,
        photoData: String?,
        darkMode: Boolean,
        rememberSession: Boolean,
        onSuccess: () -> Unit,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.createUserProfileAtomic(
                uid = myUid,
                email = email,
                fullName = fullName,
                rawUsername = username,
                phone = phone,
                bio = bio,
                photoData = photoData,
                darkMode = darkMode,
                rememberSession = rememberSession,
            )
            _isBusy.value = false
            res.onSuccess {
                refreshDiscoverable()
                onSuccess()
            }.onFailure {
                emitMessage(it.message ?: "Failed to create profile.")
            }
        }
    }

    fun updateProfile(
        fullName: String,
        username: String,
        bio: String,
        phone: String?,
        photoChanged: Boolean,
        photoData: String?,
        onSuccess: () -> Unit,
    ) {
        val current = (myProfileState.value as? LoadState.Success)?.data ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateProfile(
                uid = myUid,
                oldUsername = current.username,
                fullName = fullName,
                rawNewUsername = username,
                bio = bio,
                phone = phone,
                photoChanged = photoChanged,
                newPhotoData = photoData,
            )
            _isBusy.value = false
            res.onSuccess {
                emitMessage("Profile updated")
                onSuccess()
            }.onFailure {
                emitMessage(it.message ?: "Could not update profile.")
            }
        }
    }

    fun updateCoverBackground(
        coverPreset: String,
        coverData: String?,
        coverOffsetX: Float = 0f,
        coverOffsetY: Float = 0f,
        coverScale: Float = 1f,
        onDone: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateCoverBackground(
                uid = myUid,
                coverPreset = coverPreset,
                coverData = coverData,
                coverOffsetX = coverOffsetX,
                coverOffsetY = coverOffsetY,
                coverScale = coverScale,
            )
            _isBusy.value = false
            res.onSuccess {
                emitMessage("Background updated")
                onDone()
            }.onFailure {
                emitMessage(it.message ?: "Could not update background.")
            }
        }
    }

    fun setPresence(online: Boolean) {
        val profile = (myProfileState.value as? LoadState.Success)?.data ?: return
        if (profile.banned) return
        viewModelScope.launch {
            repository.updatePresence(myUid, online)
        }
    }

    fun setDarkMode(enabled: Boolean) {
        viewModelScope.launch {
            localPrefs.setDarkMode(enabled)
            if (myPrivateState.value != null) {
                repository.updatePrivateSettings(myUid, darkMode = enabled)
            }
        }
    }

    fun setRememberSession(enabled: Boolean) {
        viewModelScope.launch {
            localPrefs.setRememberSession(enabled)
            if (myPrivateState.value != null) {
                repository.updatePrivateSettings(myUid, rememberSession = enabled)
            }
        }
    }

    fun setNotifyMessages(enabled: Boolean) {
        viewModelScope.launch {
            repository.updatePrivateSettings(myUid, notifyMessages = enabled)
                .onFailure { emitMessage(it.message ?: "Failed to update notification setting.") }
        }
    }

    fun setReadReceipts(enabled: Boolean) {
        viewModelScope.launch {
            repository.updatePrivateSettings(myUid, readReceipts = enabled)
                .onFailure { emitMessage(it.message ?: "Failed to update privacy setting.") }
        }
    }

    fun setShowOnlineStatus(enabled: Boolean) {
        viewModelScope.launch {
            repository.updatePublicPrivacy(myUid, showOnlineStatus = enabled)
                .onFailure { emitMessage(it.message ?: "Failed to update privacy setting.") }
        }
    }

    fun setShowLastSeen(enabled: Boolean) {
        viewModelScope.launch {
            repository.updatePublicPrivacy(myUid, showLastSeen = enabled)
                .onFailure { emitMessage(it.message ?: "Failed to update privacy setting.") }
        }
    }

    fun setProfileVisibility(visibility: String) {
        viewModelScope.launch {
            repository.updatePublicPrivacy(myUid, profileVisibility = visibility)
                .onFailure { emitMessage(it.message ?: "Failed to update privacy setting.") }
        }
    }

    fun setDiscoverable(enabled: Boolean) {
        viewModelScope.launch {
            repository.updatePublicPrivacy(myUid, discoverable = enabled)
                .onFailure { emitMessage(it.message ?: "Failed to update privacy setting.") }
        }
    }

    fun togglePinChat(chatId: String, pin: Boolean) {
        viewModelScope.launch {
            repository.setPinnedChat(myUid, chatId, pin)
                .onSuccess { emitMessage(if (pin) "Chat pinned" else "Chat unpinned") }
                .onFailure { emitMessage(it.message ?: "Could not update pin status.") }
        }
    }

    fun toggleArchiveChat(chatId: String, archive: Boolean) {
        viewModelScope.launch {
            repository.setArchivedChat(myUid, chatId, archive)
                .onSuccess { emitMessage(if (archive) "Chat archived" else "Chat unarchived") }
                .onFailure { emitMessage(it.message ?: "Could not update archive status.") }
        }
    }

    fun submitReport(targetUid: String, reason: String, details: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.submitReport(myUid, targetUid, reason, details)
                .onSuccess {
                    emitMessage("Report submitted. Thank you for keeping My Chat safe.")
                    onDone()
                }
                .onFailure { emitMessage(it.message ?: "Could not submit report.") }
        }
    }

    fun revokeSession(sessionId: String) {
        viewModelScope.launch {
            repository.revokeSession(myUid, sessionId)
                .onSuccess { emitMessage("Session signed out") }
                .onFailure { emitMessage(it.message ?: "Could not sign out session.") }
        }
    }

    fun deleteSession(sessionId: String) {
        viewModelScope.launch {
            repository.deleteSession(myUid, sessionId)
                .onSuccess { emitMessage("Session removed") }
                .onFailure { emitMessage(it.message ?: "Could not remove session.") }
        }
    }

    private fun syncFcmToken() {
        viewModelScope.launch {
            runCatching {
                val token = FirebaseMessaging.getInstance().token.await()
                if (token.isNotBlank()) {
                    repository.addFcmToken(myUid, token)
                }
            }
        }
    }

    private fun registerCurrentSession() {
        viewModelScope.launch {
            val sid = localPrefs.getOrCreateSessionId()
            _currentSessionId.value = sid
            val manufacturer = Build.MANUFACTURER.orEmpty().replaceFirstChar { it.uppercase() }
            val model = Build.MODEL.orEmpty()
            val label = listOf(manufacturer, model).filter { it.isNotBlank() }.joinToString(" ").ifBlank { "Android device" }
            repository.upsertSession(myUid, sid, label)
        }
    }

    fun sendTextMessage(
        partnerUid: String,
        text: String,
        replyTo: ChatMessage? = null,
        onSent: () -> Unit = {},
    ) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        typingClearJob?.cancel()
        lastTypingSent = false
        val replySender = replyTo?.let { resolveSenderName(it.senderUid) }
        val knownConv = activeConversation.value?.takeIf { it.partnerUid(myUid) == partnerUid }
        viewModelScope.launch {
            val watchdog = launch {
                delay(8_000L)
                reconnectNetwork(showToast = false)
                delay(8_000L)
                emitMessage("Still sending — tap the clock icon to retry.")
            }
            val res = try {
                repository.sendMessage(
                    myUid = myUid,
                    partnerUid = partnerUid,
                    messageType = MessageType.TEXT,
                    text = clean,
                    replyTo = replyTo,
                    replySenderName = replySender,
                    knownConversation = knownConv,
                )
            } finally {
                watchdog.cancel()
            }
            res.onSuccess { onSent() }
                .onFailure { emitMessage(it.message ?: "Failed to send message.") }
        }
    }

    fun sendMediaMessage(
        partnerUid: String,
        messageType: String,
        media: EncodedMedia,
        caption: String = "",
        voiceDurationSec: Int? = null,
        replyTo: ChatMessage? = null,
        onDone: () -> Unit = {},
    ) {
        typingClearJob?.cancel()
        lastTypingSent = false
        val replySender = replyTo?.let { resolveSenderName(it.senderUid) }
        val knownConv = activeConversation.value?.takeIf { it.partnerUid(myUid) == partnerUid }
        viewModelScope.launch {
            _isBusy.value = true
            val watchdog = launch {
                delay(10_000L)
                reconnectNetwork(showToast = false)
            }
            val res = try {
                repository.sendMessage(
                    myUid = myUid,
                    partnerUid = partnerUid,
                    messageType = messageType,
                    text = caption,
                    media = media,
                    voiceDurationSec = voiceDurationSec,
                    replyTo = replyTo,
                    replySenderName = replySender,
                    knownConversation = knownConv,
                )
            } finally {
                watchdog.cancel()
            }
            _isBusy.value = false
            res.onSuccess { onDone() }
                .onFailure { emitMessage(it.message ?: "Failed to send attachment.") }
        }
    }

    fun forwardMessage(targetPartnerUid: String, original: ChatMessage, onDone: () -> Unit) {
        if (original.deleted) {
            emitMessage("Cannot forward an unsent message.")
            return
        }
        val media = original.mediaData?.let {
            EncodedMedia(
                base64 = it,
                mimeType = original.mediaMime ?: "application/octet-stream",
                fileName = original.fileName ?: "attachment",
                sizeBytes = original.fileSizeBytes ?: 0L,
            )
        }
        viewModelScope.launch {
            val res = repository.sendMessage(
                myUid = myUid,
                partnerUid = targetPartnerUid,
                messageType = original.messageType,
                text = original.text,
                media = media,
                voiceDurationSec = original.voiceDurationSec,
                forwarded = true,
            )
            res.onSuccess {
                emitMessage("Message forwarded")
                onDone()
            }.onFailure {
                emitMessage(it.message ?: "Failed to forward message.")
            }
        }
    }

    fun editMessage(partnerUid: String, message: ChatMessage, newText: String, isLatest: Boolean) {
        val convId = buildConversationId(myUid, partnerUid)
        viewModelScope.launch {
            repository.editMessage(convId, message.id, newText, isLatest)
                .onFailure { emitMessage(it.message ?: "Failed to edit message.") }
        }
    }

    fun unsendMessage(partnerUid: String, message: ChatMessage, isLatest: Boolean) {
        val convId = buildConversationId(myUid, partnerUid)
        viewModelScope.launch {
            repository.unsendMessage(convId, message.id, isLatest)
                .onFailure { emitMessage(it.message ?: "Failed to unsend message.") }
        }
    }

    fun toggleReaction(partnerUid: String, message: ChatMessage, emoji: String) {
        val convId = buildConversationId(myUid, partnerUid)
        viewModelScope.launch {
            repository.toggleReaction(convId, message.id, message.reactions, myUid, emoji)
                .onFailure { emitMessage(it.message ?: "Failed to react.") }
        }
    }

    fun markActiveChatRead(partnerUid: String, messages: List<ChatMessage>) {
        val convId = buildConversationId(myUid, partnerUid)
        val conv = activeConversation.value?.takeIf { it.id == convId }
        val sendReceipts = myPrivateState.value?.readReceipts ?: true
        val needUnreadClear = (conv?.unreadCountFor(myUid) ?: 0L) > 0L && inFlightUnreadConvId != convId
        val scopedMessages = messages.filter { msg ->
            !msg.isPending &&
                msg.conversationId == convId &&
                msg.senderUid != myUid &&
                !inFlightReadMsgIds.contains(msg.id) && (
                !msg.deliveredTo.contains(myUid) ||
                    (sendReceipts && !msg.seenBy.contains(myUid))
                )
        }
        if (scopedMessages.isEmpty() && !needUnreadClear) return

        val markedIds = scopedMessages.takeLast(40).map { it.id }
        inFlightReadMsgIds.addAll(markedIds)
        if (needUnreadClear) inFlightUnreadConvId = convId

        viewModelScope.launch {
            try {
                repository.markMessagesDeliveredAndSeen(
                    conversationId = convId,
                    myUid = myUid,
                    partnerUid = partnerUid,
                    messages = scopedMessages,
                    sendReadReceipts = sendReceipts,
                    hasUnread = needUnreadClear,
                )
            } finally {
                inFlightReadMsgIds.removeAll(markedIds.toSet())
                if (needUnreadClear && inFlightUnreadConvId == convId) {
                    inFlightUnreadConvId = null
                }
            }
        }
    }

    fun onComposerTextChanged(partnerUid: String, hasText: Boolean) {
        if (activeConversation.value == null) return
        val now = System.currentTimeMillis()
        typingClearJob?.cancel()
        if (hasText) {
            val shouldSend = lastTypingPartnerUid != partnerUid || !lastTypingSent || (now - lastTypingSentAtMs) > 2_500L
            if (shouldSend) {
                lastTypingPartnerUid = partnerUid
                lastTypingSent = true
                lastTypingSentAtMs = now
                setTyping(partnerUid, true)
            }
            typingClearJob = viewModelScope.launch {
                delay(3_200)
                if (lastTypingSent && lastTypingPartnerUid == partnerUid) {
                    lastTypingSent = false
                    setTyping(partnerUid, false)
                }
            }
        } else if (lastTypingSent && lastTypingPartnerUid == partnerUid) {
            lastTypingSent = false
            setTyping(partnerUid, false)
        }
    }

    private fun setTyping(partnerUid: String, typing: Boolean) {
        val convId = buildConversationId(myUid, partnerUid)
        viewModelScope.launch {
            repository.setTyping(convId, myUid, typing)
        }
    }

    fun toggleBlockUser(targetUid: String, block: Boolean, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.setBlockedUser(myUid, targetUid, block)
                .onSuccess {
                    emitMessage(if (block) "User blocked" else "User unblocked")
                    onDone()
                }
                .onFailure { emitMessage(it.message ?: "Could not update block status.") }
        }
    }

    fun deleteConversation(partnerUid: String, onDone: () -> Unit = {}) {
        val convId = buildConversationId(myUid, partnerUid)
        viewModelScope.launch {
            repository.deleteConversation(convId, myUid)
                .onSuccess {
                    emitMessage("Conversation deleted")
                    onDone()
                }
                .onFailure { emitMessage(it.message ?: "Could not delete conversation.") }
        }
    }

    fun signOut(context: Context) {
        viewModelScope.launch {
            withContext(NonCancellable) {
                runCatching { repository.updatePresence(myUid, false) }
                GoogleAuthHelper.signOutGoogle(context)
            }
        }
    }

    fun deleteAccount(context: Context, onError: (String) -> Unit) {
        val username = (myProfileState.value as? LoadState.Success)?.data?.username
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.deleteAccountData(myUid, username)
            if (res.isFailure) {
                _isBusy.value = false
                onError(res.exceptionOrNull()?.message ?: "Could not delete account data.")
                return@launch
            }
            withContext(NonCancellable) {
                runCatching { Firebase.auth.currentUser?.delete()?.await() }
                GoogleAuthHelper.signOutGoogle(context)
            }
            _isBusy.value = false
        }
    }

    private fun resolveSenderName(uid: String): String {
        if (uid == myUid) {
            return (myProfileState.value as? LoadState.Success)?.data?.fullName
                ?.takeIf { it.isNotBlank() } ?: "You"
        }
        return _profileCache.value[uid]?.fullName?.takeIf { it.isNotBlank() } ?: "Member"
    }

    private suspend fun handleIncomingNotifications(list: List<Conversation>) {
        if (!initialConvLoaded) {
            initialConvLoaded = true
            list.forEach { conv ->
                val stamp = conv.lastMessageAt?.toDate()?.time ?: 0L
                lastNotifiedStamp[conv.id] = stamp
                lastNotifiedText[conv.id] = conv.lastMessageText
            }
            return
        }
        val priv = myPrivateState.value
        if (priv?.notifyMessages == false) return
        val blocked = priv?.blockedUids?.toSet().orEmpty()

        for (conv in list) {
            val stamp = conv.lastMessageAt?.toDate()?.time ?: 0L
            val prev = lastNotifiedStamp[conv.id] ?: 0L
            val prevText = lastNotifiedText[conv.id]
            val isNewer = stamp > prev || (stamp > 0L && stamp == prev && conv.lastMessageText != prevText)
            if (!isNewer) continue
            lastNotifiedStamp[conv.id] = stamp
            lastNotifiedText[conv.id] = conv.lastMessageText

            val partnerUid = conv.partnerUid(myUid)
            if (conv.lastSenderUid == myUid ||
                conv.unreadCountFor(myUid) <= 0L ||
                partnerUid == _activePartnerUid.value ||
                blocked.contains(partnerUid)
            ) {
                continue
            }
            val senderName = conv.displayNameFor(
                partnerUid,
                _profileCache.value[partnerUid]?.fullName
                    ?: repository.getPublicProfileOnce(partnerUid)?.fullName
                    ?: "My Chat",
            )
            val preview = conv.lastMessageText.ifBlank { "New message" }
            val posted = ChatNotificationHelper.showMessageNotification(
                context = appContext,
                conversationId = conv.id,
                partnerUid = partnerUid,
                senderName = senderName,
                preview = preview,
            )
            if (!posted || isAppForeground) {
                emitMessage("$senderName: ${preview.take(60)}")
            }
        }
    }

    class Factory(
        private val uid: String,
        private val appContext: Context,
        private val repository: BerryRepository,
        private val localPrefs: LocalPrefsRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return BerryViewModel(uid, appContext, repository, localPrefs) as T
        }
    }
}
