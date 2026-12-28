package com.example.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.BerryRepository
import com.example.data.CallSignalingRepository
import com.example.data.ChatNotificationHelper
import com.example.data.GoogleAuthHelper
import com.example.data.GoogleSignInOutcome
import com.example.data.LocalPrefsRepository
import com.example.data.NaimAiRepository
import com.example.data.NetworkMonitor
import com.example.data.SocialGroupRepository
import com.example.model.AppConfig
import com.example.model.AuthRoute
import com.example.model.BerryRoute
import com.example.model.CallSession
import com.example.model.CallType
import com.example.model.FriendRelation
import com.example.model.LoadState
import com.example.model.LocalPrefs
import com.example.model.PendingSignUpDraft
import com.example.model.PublicProfile
import com.example.model.UserActionTarget
import com.example.model.buildConversationId
import com.example.model.suggestUsername
import com.example.ui.components.BerryLogoBadge
import com.example.ui.components.CallHistorySheet
import com.example.ui.components.FullScreenVideoDialog
import com.example.ui.screens.BannedAccountScreen
import com.example.ui.screens.CallScreen
import com.example.ui.screens.ChatListScreen
import com.example.ui.screens.GroupChatScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.NaimAiScreen
import com.example.ui.screens.NovelsScreen
import com.example.ui.screens.PrivateChatScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SignUpScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.UserActionMenuSheet
import com.example.ui.screens.UserProfileScreen
import com.example.viewmodel.BerrySocialViewModel
import com.example.viewmodel.BerryViewModel
import com.example.viewmodel.NaimAiViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private sealed interface PendingCallAction {
    val isVideo: Boolean
    data class Start(val partnerUid: String, val callType: String) : PendingCallAction {
        override val isVideo: Boolean get() = callType == CallType.VIDEO
    }
    data class Accept(val session: CallSession) : PendingCallAction {
        override val isVideo: Boolean get() = session.isVideo()
    }
}

@Composable
fun BerryApp(
    localPrefs: LocalPrefsRepository,
    prefs: LocalPrefs,
    pendingPartnerUid: String? = null,
    pendingGroupId: String? = null,
    pendingCallId: String? = null,
    pendingCallAction: String? = null,
    onConsumeNotificationTarget: () -> Unit = {},
    onConsumeCallNotificationAction: () -> Unit = {},
    onSystemBarsChanged: (darkStatusBar: Boolean, darkNavBar: Boolean) -> Unit = { _, _ -> },
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val repository = remember { BerryRepository.create(context.applicationContext) }
    val networkMonitor = remember { NetworkMonitor(context.applicationContext) }
    val isOnline by networkMonitor.online.collectAsStateWithLifecycle()
    val publicConfigFlow = remember(repository) { repository.observeAppConfig() }
    val publicConfig by publicConfigFlow.collectAsStateWithLifecycle(initialValue = AppConfig.Default)

    var currentUser by remember { mutableStateOf<FirebaseUser?>(Firebase.auth.currentUser) }
    var splashDone by remember { mutableStateOf(false) }
    var authRoute by remember { mutableStateOf<AuthRoute>(AuthRoute.Login) }
    var isSigningIn by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }
    var authSha1 by remember { mutableStateOf<String?>(null) }
    var pendingDraft by remember { mutableStateOf<PendingSignUpDraft?>(null) }

    DisposableEffect(Unit) {
        ChatNotificationHelper.ensureChannel(context.applicationContext)
        networkMonitor.start()
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            networkMonitor.stop()
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    LaunchedEffect(Unit) {
        val start = System.currentTimeMillis()
        val persisted = runCatching { localPrefs.prefs.first() }.getOrDefault(prefs)
        if (persisted.rememberSession && Firebase.auth.currentUser == null) {
            GoogleAuthHelper.attemptAutoSignIn(context)
        }
        val elapsed = System.currentTimeMillis() - start
        val remaining = (1_350L - elapsed).coerceAtLeast(0L)
        if (remaining > 0L) delay(remaining)
        splashDone = true
    }

    LaunchedEffect(splashDone, currentUser?.uid, authRoute) {
        if (!splashDone) {
            onSystemBarsChanged(true, true)
        } else if (currentUser == null) {
            onSystemBarsChanged(false, false)
        }
    }

    fun launchGoogleSignIn() {
        scope.launch {
            isSigningIn = true
            authError = null
            authSha1 = null
            when (val outcome = GoogleAuthHelper.onGoogleSignInClicked(context)) {
                is GoogleSignInOutcome.Success -> currentUser = outcome.user
                GoogleSignInOutcome.Cancelled -> Unit
                is GoogleSignInOutcome.Failure -> {
                    authError = outcome.message
                    authSha1 = outcome.signingSha1
                }
            }
            isSigningIn = false
        }
    }

    when {
        !splashDone -> SplashScreen()

        currentUser == null -> {
            AnimatedContent(
                targetState = authRoute,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "authNav",
            ) { route ->
                when (route) {
                    AuthRoute.Login -> LoginScreen(
                        isOnline = isOnline,
                        isSigningIn = isSigningIn,
                        rememberSession = prefs.rememberSession,
                        errorMessage = authError,
                        signingSha1 = authSha1,
                        appConfig = publicConfig,
                        onRememberChanged = { enabled ->
                            scope.launch { localPrefs.setRememberSession(enabled) }
                        },
                        onContinueWithGoogle = { launchGoogleSignIn() },
                        onNavigateToSignUp = {
                            authError = null
                            authSha1 = null
                            authRoute = AuthRoute.SignUp
                        },
                    )

                    AuthRoute.SignUp -> SignUpScreen(
                        isOnline = isOnline,
                        isBusy = isSigningIn,
                        verifiedEmail = null,
                        initialDraft = pendingDraft ?: PendingSignUpDraft(),
                        errorMessage = authError,
                        signingSha1 = authSha1,
                        onBack = {
                            authError = null
                            authSha1 = null
                            authRoute = AuthRoute.Login
                        },
                        onSubmit = { draft ->
                            pendingDraft = draft
                            launchGoogleSignIn()
                        },
                    )
                }
            }
        }

        else -> {
            val user = currentUser!!
            key(user.uid) {
                BerrySignedInApp(
                    user = user,
                    repository = repository,
                    localPrefs = localPrefs,
                    prefs = prefs,
                    isOnline = isOnline,
                    pendingDraft = pendingDraft,
                    onConsumeDraft = { pendingDraft = null },
                    pendingPartnerUid = pendingPartnerUid,
                    pendingGroupId = pendingGroupId,
                    pendingCallId = pendingCallId,
                    pendingCallAction = pendingCallAction,
                    onConsumeNotificationTarget = onConsumeNotificationTarget,
                    onConsumeCallNotificationAction = onConsumeCallNotificationAction,
                    onSystemBarsChanged = onSystemBarsChanged,
                )
            }
        }
    }
}

@Composable
private fun BerrySignedInApp(
    user: FirebaseUser,
    repository: BerryRepository,
    localPrefs: LocalPrefsRepository,
    prefs: LocalPrefs,
    isOnline: Boolean,
    pendingDraft: PendingSignUpDraft?,
    onConsumeDraft: () -> Unit,
    pendingPartnerUid: String?,
    pendingGroupId: String?,
    pendingCallId: String?,
    pendingCallAction: String?,
    onConsumeNotificationTarget: () -> Unit,
    onConsumeCallNotificationAction: () -> Unit,
    onSystemBarsChanged: (darkStatusBar: Boolean, darkNavBar: Boolean) -> Unit,
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val lifecycleOwner = LocalLifecycleOwner.current

    val socialRepo = remember { SocialGroupRepository.create(appContext) }
    val callRepo = remember { CallSignalingRepository.create(appContext) }
    val aiRepo = remember { NaimAiRepository.create(appContext) }

    val vm: BerryViewModel = viewModel(
        key = "berry_${user.uid}",
        factory = BerryViewModel.Factory(user.uid, appContext, repository, localPrefs),
    )
    val socialVm: BerrySocialViewModel = viewModel(
        key = "social_${user.uid}",
        factory = BerrySocialViewModel.Factory(user.uid, appContext, socialRepo, callRepo),
    )
    val aiVm: NaimAiViewModel = viewModel(
        key = "ai_${user.uid}",
        factory = NaimAiViewModel.Factory(user.uid, appContext, aiRepo),
    )

    val myProfileState by vm.myProfileState.collectAsStateWithLifecycle()
    val myPrivate by vm.myPrivateState.collectAsStateWithLifecycle()
    val chatItemsState by vm.chatListItems.collectAsStateWithLifecycle()
    val profileCache by vm.profileCache.collectAsStateWithLifecycle()
    val discoverablePeople by vm.discoverablePeople.collectAsStateWithLifecycle()
    val searchQuery by vm.searchQuery.collectAsStateWithLifecycle()
    val searchResults by vm.searchResults.collectAsStateWithLifecycle()
    val isSearching by vm.isSearching.collectAsStateWithLifecycle()
    val activePartnerUid by vm.activePartnerUid.collectAsStateWithLifecycle()
    val activePartner by vm.activePartner.collectAsStateWithLifecycle()
    val activeConversation by vm.activeConversation.collectAsStateWithLifecycle()
    val activeMessages by vm.activeMessages.collectAsStateWithLifecycle()
    val isBusy by vm.isBusy.collectAsStateWithLifecycle()
    val appConfig by vm.appConfig.collectAsStateWithLifecycle()
    val sessions by vm.sessions.collectAsStateWithLifecycle()
    val currentSessionId by vm.currentSessionId.collectAsStateWithLifecycle()

    val friendRequests by socialVm.friendRequests.collectAsStateWithLifecycle()
    val friendUids by socialVm.friendUids.collectAsStateWithLifecycle()
    val incomingRequests by socialVm.incomingRequests.collectAsStateWithLifecycle()
    val notes by socialVm.notes.collectAsStateWithLifecycle()
    val stories by socialVm.stories.collectAsStateWithLifecycle()
    val groups by socialVm.groups.collectAsStateWithLifecycle()
    val activeGroup by socialVm.activeGroup.collectAsStateWithLifecycle()
    val activeGroupMessages by socialVm.activeGroupMessages.collectAsStateWithLifecycle()
    val isSocialBusy by socialVm.isBusy.collectAsStateWithLifecycle()
    val isUploadingVideo by socialVm.isUploadingVideo.collectAsStateWithLifecycle()
    val loadingVideoId by socialVm.loadingVideoId.collectAsStateWithLifecycle()
    val playingVideoFile by socialVm.playingVideoFile.collectAsStateWithLifecycle()
    val activeCall by socialVm.activeCall.collectAsStateWithLifecycle()
    val callHistory by socialVm.callHistory.collectAsStateWithLifecycle()
    val callManager by socialVm.callManager.collectAsStateWithLifecycle()
    val callElapsedSec by socialVm.callElapsedSec.collectAsStateWithLifecycle()

    val aiMessages by aiVm.messages.collectAsStateWithLifecycle()
    val aiStreamingText by aiVm.streamingText.collectAsStateWithLifecycle()
    val aiGenerating by aiVm.isGenerating.collectAsStateWithLifecycle()
    val aiError by aiVm.errorMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var route by remember { mutableStateOf<BerryRoute>(BerryRoute.ChatList) }
    var profileReturnRoute by remember { mutableStateOf<BerryRoute>(BerryRoute.ChatList) }
    var actionTarget by remember { mutableStateOf<UserActionTarget?>(null) }
    var pendingCall by remember { mutableStateOf<PendingCallAction?>(null) }
    var showCallHistory by remember { mutableStateOf(false) }

    val screenShareLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            socialVm.startScreenShare(data)
        } else {
            vm.emitMessage("Screen sharing cancelled")
        }
    }

    val callPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val action = pendingCall
        pendingCall = null
        if (action == null) return@rememberLauncherForActivityResult
        val micOk = grants[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        val camOk = !action.isVideo || grants[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        if (micOk && camOk) {
            when (action) {
                is PendingCallAction.Start -> socialVm.startCall(action.partnerUid, action.callType)
                is PendingCallAction.Accept -> socialVm.acceptIncomingCall(action.session)
            }
        } else {
            val needed = if (action.isVideo) "Microphone and camera" else "Microphone"
            vm.emitMessage("$needed permission is required for this call.")
        }
    }

    fun requestCallAction(action: PendingCallAction) {
        val needed = buildList {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                add(Manifest.permission.RECORD_AUDIO)
            }
            if (action.isVideo && ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                add(Manifest.permission.CAMERA)
            }
        }
        if (needed.isEmpty()) {
            when (action) {
                is PendingCallAction.Start -> socialVm.startCall(action.partnerUid, action.callType)
                is PendingCallAction.Accept -> socialVm.acceptIncomingCall(action.session)
            }
        } else {
            pendingCall = action
            callPermLauncher.launch(needed.toTypedArray())
        }
    }

    LaunchedEffect(myProfileState, route, prefs.darkMode, activeCall != null) {
        val loadedProfile = (myProfileState as? LoadState.Success)?.data
        val isOnboarding = myProfileState is LoadState.Success && loadedProfile == null
        when {
            activeCall != null -> onSystemBarsChanged(true, true)
            loadedProfile?.banned == true -> onSystemBarsChanged(true, true)
            isOnboarding -> onSystemBarsChanged(false, false)
            myProfileState !is LoadState.Success -> onSystemBarsChanged(prefs.darkMode, prefs.darkMode)
            route is BerryRoute.ChatList || route is BerryRoute.NaimAi || route is BerryRoute.Novels -> onSystemBarsChanged(true, true)
            route is BerryRoute.UserProfile -> onSystemBarsChanged(true, prefs.darkMode)
            else -> onSystemBarsChanged(prefs.darkMode, prefs.darkMode)
        }
    }

    LaunchedEffect(Unit) {
        vm.snackbar.collect { msg -> snackbarHostState.showSnackbar(msg) }
    }
    LaunchedEffect(Unit) {
        socialVm.snackbar.collect { msg -> snackbarHostState.showSnackbar(msg) }
    }

    LaunchedEffect(myProfileState) {
        val loaded = (myProfileState as? LoadState.Success)?.data
        if (loaded != null && !loaded.banned) {
            vm.setPresence(true)
        }
    }

    // Keep social/group/call/note/story profiles cached for avatars and names
    LaunchedEffect(friendRequests, notes.keys, stories, activeGroup?.memberUids, activeCall?.id, callHistory) {
        val uids = buildSet {
            friendRequests.forEach { add(it.otherUid(user.uid)) }
            addAll(notes.keys)
            stories.forEach { add(it.uid) }
            activeGroup?.memberUids?.let { addAll(it) }
            activeCall?.let { add(it.peerUid(user.uid)) }
            callHistory.forEach { add(it.peerUid(user.uid)) }
        }
        uids.filter { it.isNotBlank() && it != user.uid }.forEach { vm.ensureProfileObserved(it) }
    }

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { _ -> Unit }

    LaunchedEffect(myProfileState, myPrivate?.notifyMessages, prefs.notifPrompted) {
        val loaded = (myProfileState as? LoadState.Success)?.data
        if (loaded == null || loaded.banned) return@LaunchedEffect
        if (myPrivate?.notifyMessages == false) return@LaunchedEffect
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !ChatNotificationHelper.hasNotificationPermission(context)
        ) {
            val latestPrefs = runCatching { localPrefs.prefs.first() }.getOrDefault(prefs)
            if (!latestPrefs.notifPrompted) {
                localPrefs.setNotifPrompted(true)
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val blockedSetForNotif = remember(myPrivate?.blockedUids) {
        myPrivate?.blockedUids?.toSet().orEmpty()
    }
    LaunchedEffect(myPrivate?.notifyMessages, blockedSetForNotif) {
        socialVm.updateNotificationPrefs(
            enabled = myPrivate?.notifyMessages ?: true,
            blocked = blockedSetForNotif,
        )
    }

    var wasOnline by remember { mutableStateOf(isOnline) }
    LaunchedEffect(isOnline) {
        if (!wasOnline && isOnline) {
            vm.reconnectNetwork(showToast = false)
            vm.retry()
            socialVm.retry()
        }
        wasOnline = isOnline
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    vm.setPresence(true)
                    vm.setAppForeground(true)
                    socialVm.setAppForeground(true)
                    if (vm.hasPendingActiveMessages()) {
                        vm.reconnectNetwork(showToast = false)
                    }
                }
                Lifecycle.Event.ON_PAUSE -> {
                    vm.setPresence(false)
                    vm.setAppForeground(false)
                    socialVm.setAppForeground(false)
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun openChat(partnerUid: String) {
        socialVm.setActiveGroup(null)
        vm.setActivePartner(partnerUid)
        route = BerryRoute.PrivateChat(partnerUid)
    }

    fun openGroup(groupId: String) {
        vm.setActivePartner(null)
        socialVm.setActiveGroup(groupId)
        route = BerryRoute.GroupChat(groupId)
    }

    fun openProfile(targetUid: String, startInEdit: Boolean = false) {
        if (targetUid != user.uid) vm.ensureProfileObserved(targetUid)
        profileReturnRoute = when (val cur = route) {
            is BerryRoute.PrivateChat, is BerryRoute.GroupChat, BerryRoute.Settings -> cur
            else -> BerryRoute.ChatList
        }
        route = BerryRoute.UserProfile(targetUid, startInEdit)
    }

    LaunchedEffect(myProfileState, pendingPartnerUid, pendingGroupId) {
        val loaded = (myProfileState as? LoadState.Success)?.data
        if (loaded == null || loaded.banned) return@LaunchedEffect
        val targetPartner = pendingPartnerUid?.takeIf { it.isNotBlank() }
        val targetGroup = pendingGroupId?.takeIf { it.isNotBlank() }
        if (targetPartner != null) {
            openChat(targetPartner)
            onConsumeNotificationTarget()
        } else if (targetGroup != null) {
            openGroup(targetGroup)
            onConsumeNotificationTarget()
        }
    }

    LaunchedEffect(myProfileState, pendingCallId, pendingCallAction) {
        val loaded = (myProfileState as? LoadState.Success)?.data
        if (loaded == null || loaded.banned) return@LaunchedEffect
        val callId = pendingCallId?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        socialVm.handleCallNotificationAction(callId, pendingCallAction)
        onConsumeCallNotificationAction()
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            when (val state = myProfileState) {
                is LoadState.Loading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            BerryLogoBadge(size = 64.dp, glow = true)
                            Spacer(modifier = Modifier.height(16.dp))
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }

                is LoadState.Error -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background)
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(state.message, color = MaterialTheme.colorScheme.error)
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(onClick = { vm.retry() }, shape = RoundedCornerShape(50)) {
                            Text("Retry")
                        }
                        TextButton(onClick = { vm.signOut(context) }) {
                            Text("Sign out")
                        }
                    }
                }

                is LoadState.Success -> {
                    val myProfile = state.data
                    if (myProfile == null) {
                        val initial = remember(pendingDraft, user.uid) {
                            pendingDraft ?: PendingSignUpDraft(
                                fullName = user.displayName.orEmpty(),
                                username = suggestUsername(user.displayName, user.email),
                                photoData = user.photoUrl?.toString(),
                            )
                        }
                        SignUpScreen(
                            isOnline = isOnline,
                            isBusy = isBusy,
                            verifiedEmail = user.email.orEmpty(),
                            initialDraft = initial,
                            errorMessage = null,
                            onBack = null,
                            onSwitchAccount = { vm.signOut(context) },
                            onCheckUsername = { handle -> vm.checkUsernameAvailable(handle) },
                            onSubmit = { draft ->
                                vm.createProfile(
                                    email = user.email.orEmpty(),
                                    fullName = draft.fullName,
                                    username = draft.username,
                                    phone = draft.phone.takeIf { it.isNotBlank() },
                                    bio = draft.bio,
                                    photoData = draft.photoData,
                                    darkMode = prefs.darkMode,
                                    rememberSession = prefs.rememberSession,
                                ) {
                                    onConsumeDraft()
                                    route = BerryRoute.ChatList
                                }
                            },
                        )
                    } else if (myProfile.banned) {
                        BannedAccountScreen(
                            reason = myProfile.banReason,
                            onSignOut = { vm.signOut(context) },
                        )
                    } else {
                        val blockedSet = remember(myPrivate?.blockedUids) {
                            myPrivate?.blockedUids?.toSet().orEmpty()
                        }
                        val pinnedChatIds = remember(myPrivate?.pinnedChatIds) {
                            myPrivate?.pinnedChatIds?.toSet().orEmpty()
                        }
                        val archivedChatIds = remember(myPrivate?.archivedChatIds) {
                            myPrivate?.archivedChatIds?.toSet().orEmpty()
                        }
                        val allChats = (chatItemsState as? LoadState.Success)?.data.orEmpty()
                        val convPartnerIds = remember(allChats) { allChats.map { it.partnerUid }.toSet() }
                        val forwardCandidates = remember(allChats, discoverablePeople, friendUids, profileCache, blockedSet) {
                            val map = linkedMapOf<String, PublicProfile>()
                            friendUids.forEach { uid ->
                                profileCache[uid]?.let { if (!blockedSet.contains(uid)) map[uid] = it }
                            }
                            allChats.mapNotNull { it.partner }
                                .filter { !blockedSet.contains(it.uid) }
                                .forEach { map.putIfAbsent(it.uid, it) }
                            discoverablePeople
                                .filter { !blockedSet.contains(it.uid) }
                                .forEach { map.putIfAbsent(it.uid, it) }
                            map.values.filter { it.uid != user.uid }
                        }
                        val mergedProfileCache = remember(profileCache, discoverablePeople, allChats) {
                            buildMap {
                                discoverablePeople.forEach { put(it.uid, it) }
                                allChats.mapNotNull { it.partner }.forEach { put(it.uid, it) }
                                putAll(profileCache)
                            }
                        }
                        LaunchedEffect(mergedProfileCache) {
                            socialVm.setCallerNameResolver { uid ->
                                mergedProfileCache[uid]?.fullName?.ifBlank { "My Chat user" }
                                    ?: "My Chat user"
                            }
                        }

                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val isExpanded = maxWidth >= 840.dp
                            val currentRoute = route

                            if (isExpanded && (currentRoute is BerryRoute.ChatList || currentRoute is BerryRoute.PrivateChat)) {
                                Row(modifier = Modifier.fillMaxSize()) {
                                    ChatListScreen(
                                        myProfile = myProfile,
                                        blockedUids = blockedSet,
                                        isOnline = isOnline,
                                        chatItemsState = chatItemsState,
                                        groups = groups,
                                        notes = notes,
                                        stories = stories,
                                        pinnedChatIds = pinnedChatIds,
                                        archivedChatIds = archivedChatIds,
                                        friendRequests = friendRequests,
                                        friendUids = friendUids,
                                        incomingRequests = incomingRequests,
                                        profileCache = mergedProfileCache,
                                        isSocialBusy = isSocialBusy,
                                        discoverablePeople = discoverablePeople,
                                        searchQuery = searchQuery,
                                        searchResults = searchResults,
                                        isSearching = isSearching,
                                        selectedPartnerUid = activePartnerUid,
                                        announcement = appConfig.announcement,
                                        onSearchQueryChange = vm::updateSearchQuery,
                                        onOpenChat = ::openChat,
                                        onOpenGroup = ::openGroup,
                                        onOpenNaimAi = { route = BerryRoute.NaimAi },
                                        onOpenNovels = { route = BerryRoute.Novels },
                                        onOpenCallHistory = { showCallHistory = true },
                                        onSaveNote = socialVm::saveMyNote,
                                        onDeleteNote = socialVm::deleteMyNote,
                                        onReplyToNote = { authorUid, noteText, reply ->
                                            vm.sendTextMessage(authorUid, "Replying to note \"$noteText\": $reply", null)
                                            vm.emitMessage("Reply sent")
                                        },
                                        onCreateStory = { mediaType, text, imageData, bgPreset ->
                                            socialVm.createStory(mediaType, text, imageData, bgPreset)
                                        },
                                        onStoryViewed = socialVm::markStoryViewed,
                                        onDeleteStory = { id -> socialVm.deleteStory(id) },
                                        onCreateGroup = { name, photo, members ->
                                            socialVm.createGroup(myProfile.fullName, name, photo, members, ::openGroup)
                                        },
                                        onSendFriendRequest = socialVm::sendFriendRequest,
                                        onAcceptFriendRequest = socialVm::acceptFriendRequest,
                                        onRemoveFriendOrRequest = socialVm::removeFriendOrRequest,
                                        onOpenOwnProfile = { openProfile(user.uid) },
                                        onOpenUserProfile = { openProfile(it) },
                                        onOpenSettings = { route = BerryRoute.Settings },
                                        onOpenUserMenu = { uid, prof, hasConv ->
                                            actionTarget = UserActionTarget(uid, prof, hasConv)
                                        },
                                        onCopyUsername = { vm.emitMessage("Copied @$it") },
                                        onRetry = vm::retry,
                                        modifier = Modifier.width(360.dp).fillMaxHeight(),
                                    )
                                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    val selectedUid = (currentRoute as? BerryRoute.PrivateChat)?.partnerUid ?: activePartnerUid
                                    if (selectedUid != null) {
                                        val selectedPartner = activePartner ?: mergedProfileCache[selectedUid]
                                        val convId = activeConversation?.id?.ifBlank { buildConversationId(user.uid, selectedUid) }
                                            ?: buildConversationId(user.uid, selectedUid)
                                        PrivateChatScreen(
                                            myUid = user.uid,
                                            myProfile = myProfile,
                                            partnerUid = selectedUid,
                                            partner = selectedPartner,
                                            conversation = activeConversation,
                                            messagesState = activeMessages,
                                            forwardCandidates = forwardCandidates,
                                            isBlockedByMe = blockedSet.contains(selectedUid),
                                            isOnline = isOnline,
                                            isUploadingVideo = isUploadingVideo,
                                            loadingVideoId = loadingVideoId,
                                            showBackButton = false,
                                            onBack = {
                                                vm.setActivePartner(null)
                                                route = BerryRoute.ChatList
                                            },
                                            onOpenPartnerProfile = { openProfile(selectedUid) },
                                            onOpenUserMenu = {
                                                actionTarget = UserActionTarget(
                                                    uid = selectedUid,
                                                    profile = selectedPartner,
                                                    hasConversation = convPartnerIds.contains(selectedUid),
                                                )
                                            },
                                            onAudioCall = { requestCallAction(PendingCallAction.Start(selectedUid, CallType.AUDIO)) },
                                            onVideoCall = { requestCallAction(PendingCallAction.Start(selectedUid, CallType.VIDEO)) },
                                            onUnblockPartner = { vm.toggleBlockUser(selectedUid, false) },
                                            onSendText = { text, reply -> vm.sendTextMessage(selectedUid, text, reply) },
                                            onSendMedia = { type, media, cap, sec, reply ->
                                                vm.sendMediaMessage(selectedUid, type, media, cap, sec, reply)
                                            },
                                            onSendVideoUri = { uri, cap, reply ->
                                                val replyName = reply?.let {
                                                    if (it.senderUid == user.uid) myProfile.fullName else selectedPartner?.fullName
                                                }
                                                socialVm.sendDmVideoFromUri(selectedUid, uri, cap, reply, replyName)
                                            },
                                            onPlayVideo = { msg -> socialVm.openVideoMessage(false, convId, msg) },
                                            onSaveCustomization = { t, wp, wpData, clearWp, nicks ->
                                                socialVm.saveDmCustomization(selectedUid, t, wp, wpData, clearWp, nicks)
                                            },
                                            onEditMessage = { msg, text, latest -> vm.editMessage(selectedUid, msg, text, latest) },
                                            onUnsendMessage = { msg, latest -> vm.unsendMessage(selectedUid, msg, latest) },
                                            onToggleReaction = { msg, emoji -> vm.toggleReaction(selectedUid, msg, emoji) },
                                            onForwardMessage = vm::forwardMessage,
                                            onTypingChanged = { hasText -> vm.onComposerTextChanged(selectedUid, hasText) },
                                            onMarkRead = { msgs -> vm.markActiveChatRead(selectedUid, msgs) },
                                            onRetryPending = { vm.reconnectNetwork(showToast = true) },
                                            onToast = vm::emitMessage,
                                            modifier = Modifier.weight(1f).fillMaxHeight(),
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier.weight(1f).fillMaxHeight().background(MaterialTheme.colorScheme.background),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                BerryLogoBadge(size = 72.dp, glow = true)
                                                Spacer(modifier = Modifier.height(14.dp))
                                                Text("Select a conversation", style = MaterialTheme.typography.titleLarge)
                                                Text(
                                                    "Choose a chat on the left or search by @username.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    }
                                }
                            } else {
                                AnimatedContent(
                                    targetState = currentRoute,
                                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                                    label = "mainNav",
                                ) { screen ->
                                    when (screen) {
                                        BerryRoute.ChatList -> ChatListScreen(
                                            myProfile = myProfile,
                                            blockedUids = blockedSet,
                                            isOnline = isOnline,
                                            chatItemsState = chatItemsState,
                                            groups = groups,
                                            notes = notes,
                                            stories = stories,
                                            pinnedChatIds = pinnedChatIds,
                                            archivedChatIds = archivedChatIds,
                                            friendRequests = friendRequests,
                                            friendUids = friendUids,
                                            incomingRequests = incomingRequests,
                                            profileCache = mergedProfileCache,
                                            isSocialBusy = isSocialBusy,
                                            discoverablePeople = discoverablePeople,
                                            searchQuery = searchQuery,
                                            searchResults = searchResults,
                                            isSearching = isSearching,
                                            announcement = appConfig.announcement,
                                            onSearchQueryChange = vm::updateSearchQuery,
                                            onOpenChat = ::openChat,
                                            onOpenGroup = ::openGroup,
                                            onOpenNaimAi = { route = BerryRoute.NaimAi },
                                            onOpenNovels = { route = BerryRoute.Novels },
                                            onOpenCallHistory = { showCallHistory = true },
                                            onSaveNote = socialVm::saveMyNote,
                                            onDeleteNote = socialVm::deleteMyNote,
                                            onReplyToNote = { authorUid, noteText, reply ->
                                                vm.sendTextMessage(authorUid, "Replying to note \"$noteText\": $reply", null)
                                                vm.emitMessage("Reply sent")
                                            },
                                            onCreateStory = { mediaType, text, imageData, bgPreset ->
                                                socialVm.createStory(mediaType, text, imageData, bgPreset)
                                            },
                                            onStoryViewed = socialVm::markStoryViewed,
                                            onDeleteStory = { id -> socialVm.deleteStory(id) },
                                            onCreateGroup = { name, photo, members ->
                                                socialVm.createGroup(myProfile.fullName, name, photo, members, ::openGroup)
                                            },
                                            onSendFriendRequest = socialVm::sendFriendRequest,
                                            onAcceptFriendRequest = socialVm::acceptFriendRequest,
                                            onRemoveFriendOrRequest = socialVm::removeFriendOrRequest,
                                            onOpenOwnProfile = { openProfile(user.uid) },
                                            onOpenUserProfile = { openProfile(it) },
                                            onOpenSettings = { route = BerryRoute.Settings },
                                            onOpenUserMenu = { uid, prof, hasConv ->
                                                actionTarget = UserActionTarget(uid, prof, hasConv)
                                            },
                                            onCopyUsername = { vm.emitMessage("Copied @$it") },
                                            onRetry = vm::retry,
                                        )

                                        is BerryRoute.PrivateChat -> {
                                            val partner = activePartner ?: mergedProfileCache[screen.partnerUid]
                                            val convId = activeConversation?.id?.ifBlank { buildConversationId(user.uid, screen.partnerUid) }
                                                ?: buildConversationId(user.uid, screen.partnerUid)
                                            PrivateChatScreen(
                                                myUid = user.uid,
                                                myProfile = myProfile,
                                                partnerUid = screen.partnerUid,
                                                partner = partner,
                                                conversation = activeConversation,
                                                messagesState = activeMessages,
                                                forwardCandidates = forwardCandidates,
                                                isBlockedByMe = blockedSet.contains(screen.partnerUid),
                                                isOnline = isOnline,
                                                isUploadingVideo = isUploadingVideo,
                                                loadingVideoId = loadingVideoId,
                                                onBack = {
                                                    vm.setActivePartner(null)
                                                    route = BerryRoute.ChatList
                                                },
                                                onOpenPartnerProfile = { openProfile(screen.partnerUid) },
                                                onOpenUserMenu = {
                                                    actionTarget = UserActionTarget(
                                                        uid = screen.partnerUid,
                                                        profile = partner,
                                                        hasConversation = convPartnerIds.contains(screen.partnerUid),
                                                    )
                                                },
                                                onAudioCall = { requestCallAction(PendingCallAction.Start(screen.partnerUid, CallType.AUDIO)) },
                                                onVideoCall = { requestCallAction(PendingCallAction.Start(screen.partnerUid, CallType.VIDEO)) },
                                                onUnblockPartner = { vm.toggleBlockUser(screen.partnerUid, false) },
                                                onSendText = { text, reply -> vm.sendTextMessage(screen.partnerUid, text, reply) },
                                                onSendMedia = { type, media, cap, sec, reply ->
                                                    vm.sendMediaMessage(screen.partnerUid, type, media, cap, sec, reply)
                                                },
                                                onSendVideoUri = { uri, cap, reply ->
                                                    val replyName = reply?.let {
                                                        if (it.senderUid == user.uid) myProfile.fullName else partner?.fullName
                                                    }
                                                    socialVm.sendDmVideoFromUri(screen.partnerUid, uri, cap, reply, replyName)
                                                },
                                                onPlayVideo = { msg -> socialVm.openVideoMessage(false, convId, msg) },
                                                onSaveCustomization = { t, wp, wpData, clearWp, nicks ->
                                                    socialVm.saveDmCustomization(screen.partnerUid, t, wp, wpData, clearWp, nicks)
                                                },
                                                onEditMessage = { msg, text, latest -> vm.editMessage(screen.partnerUid, msg, text, latest) },
                                                onUnsendMessage = { msg, latest -> vm.unsendMessage(screen.partnerUid, msg, latest) },
                                                onToggleReaction = { msg, emoji -> vm.toggleReaction(screen.partnerUid, msg, emoji) },
                                                onForwardMessage = vm::forwardMessage,
                                                onTypingChanged = { hasText -> vm.onComposerTextChanged(screen.partnerUid, hasText) },
                                                onMarkRead = { msgs -> vm.markActiveChatRead(screen.partnerUid, msgs) },
                                                onRetryPending = { vm.reconnectNetwork(showToast = true) },
                                                onToast = vm::emitMessage,
                                            )
                                        }

                                        is BerryRoute.GroupChat -> {
                                            val grp = activeGroup ?: groups.firstOrNull { it.id == screen.groupId }
                                            if (grp == null) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .background(MaterialTheme.colorScheme.background),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                                }
                                            } else {
                                                GroupChatScreen(
                                                    myUid = user.uid,
                                                    myProfile = myProfile,
                                                    group = grp,
                                                    messagesState = activeGroupMessages,
                                                    profileCache = mergedProfileCache,
                                                    addCandidates = forwardCandidates,
                                                    isOnline = isOnline,
                                                    isUploadingVideo = isUploadingVideo,
                                                    loadingVideoId = loadingVideoId,
                                                    onBack = {
                                                        socialVm.setActiveGroup(null)
                                                        route = BerryRoute.ChatList
                                                    },
                                                    onOpenUserProfile = { uid -> openProfile(uid) },
                                                    onSendText = { text, reply, replyName ->
                                                        socialVm.sendGroupText(myProfile.fullName, grp, text, reply, replyName)
                                                    },
                                                    onSendMedia = { type, media, cap, sec, reply, replyName ->
                                                        socialVm.sendGroupMedia(myProfile.fullName, grp, type, media, cap, sec, reply, replyName)
                                                    },
                                                    onSendVideoUri = { uri, cap, reply, replyName ->
                                                        socialVm.sendGroupVideoFromUri(myProfile.fullName, grp, uri, cap, reply, replyName)
                                                    },
                                                    onPlayVideo = { msg -> socialVm.openVideoMessage(true, grp.id, msg) },
                                                    onEditMessage = { msg, text, latest -> socialVm.editGroupMessage(grp.id, msg, text, latest) },
                                                    onUnsendMessage = { msg, latest -> socialVm.unsendGroupMessage(grp.id, msg, latest) },
                                                    onToggleReaction = { msg, emoji -> socialVm.toggleGroupReaction(grp.id, msg, emoji) },
                                                    onMarkRead = { socialVm.markGroupRead(grp) },
                                                    onRename = { newName -> socialVm.renameGroup(grp.id, newName) },
                                                    onUpdateDescription = { desc -> socialVm.updateGroupDescription(grp.id, desc) },
                                                    onChangePhoto = { photo -> socialVm.changeGroupPhoto(grp.id, photo) },
                                                    onAddMembers = { uids -> socialVm.addGroupMembers(grp, uids) },
                                                    onRemoveMember = { uid -> socialVm.removeGroupMember(grp, uid) },
                                                    onToggleAdmin = { uid, makeAdmin -> socialVm.setGroupAdmin(grp, uid, makeAdmin) },
                                                    onLeaveGroup = {
                                                        socialVm.removeGroupMember(grp, user.uid) {
                                                            socialVm.setActiveGroup(null)
                                                            route = BerryRoute.ChatList
                                                        }
                                                    },
                                                    onSaveCustomization = { t, wp, wpData, clearWp, nicks ->
                                                        socialVm.saveGroupCustomization(grp, t, wp, wpData, clearWp, nicks)
                                                    },
                                                    onRetryPending = { vm.reconnectNetwork(showToast = true) },
                                                    onToast = vm::emitMessage,
                                                )
                                            }
                                        }

                                        BerryRoute.NaimAi -> NaimAiScreen(
                                            messages = aiMessages,
                                            streamingText = aiStreamingText,
                                            isGenerating = aiGenerating,
                                            errorMessage = aiError,
                                            onBack = { route = BerryRoute.ChatList },
                                            onSend = { text, imageUri -> aiVm.sendPrompt(text, imageUri) },
                                            onRetry = aiVm::retryLast,
                                            onClearChat = aiVm::clearChat,
                                            onDismissError = aiVm::dismissError,
                                            onToast = vm::emitMessage,
                                        )

                                        BerryRoute.Novels -> NovelsScreen(
                                            myUid = user.uid,
                                            myName = myProfile.fullName,
                                            onBack = { route = BerryRoute.ChatList },
                                            onToast = vm::emitMessage,
                                        )

                                        is BerryRoute.UserProfile -> {
                                            val isSelf = screen.userUid == user.uid
                                            val activeCount = remember(allChats, discoverablePeople, blockedSet) {
                                                (allChats.mapNotNull { it.partner } + discoverablePeople)
                                                    .distinctBy { it.uid }
                                                    .count { it.online && it.showOnlineStatus && !blockedSet.contains(it.uid) }
                                            }
                                            val relation = remember(friendRequests, screen.userUid) {
                                                socialVm.relationWith(screen.userUid, friendRequests)
                                            }
                                            UserProfileScreen(
                                                profile = if (isSelf) myProfile else mergedProfileCache[screen.userUid],
                                                privateUser = if (isSelf) myPrivate else null,
                                                isSelf = isSelf,
                                                isBlocked = blockedSet.contains(screen.userUid),
                                                isBusy = isBusy,
                                                startInEdit = screen.startInEdit,
                                                chatCount = allChats.size,
                                                activeCount = activeCount,
                                                blockedCount = blockedSet.size,
                                                friendCount = friendUids.size,
                                                friendRelation = relation,
                                                onBack = { route = profileReturnRoute },
                                                onOpenSettings = { route = BerryRoute.Settings },
                                                onMessageUser = { openChat(screen.userUid) },
                                                onFriendAction = {
                                                    when (relation) {
                                                        FriendRelation.NONE -> socialVm.sendFriendRequest(screen.userUid)
                                                        FriendRelation.INCOMING -> socialVm.acceptFriendRequest(screen.userUid)
                                                        FriendRelation.OUTGOING -> socialVm.removeFriendOrRequest(screen.userUid, "Request cancelled")
                                                        FriendRelation.FRIENDS -> socialVm.removeFriendOrRequest(screen.userUid, "Removed from friends")
                                                    }
                                                },
                                                onAudioCall = { requestCallAction(PendingCallAction.Start(screen.userUid, CallType.AUDIO)) },
                                                onVideoCall = { requestCallAction(PendingCallAction.Start(screen.userUid, CallType.VIDEO)) },
                                                onToggleBlock = { block -> vm.toggleBlockUser(screen.userUid, block) },
                                                onOpenUserMenu = {
                                                    actionTarget = UserActionTarget(
                                                        uid = screen.userUid,
                                                        profile = mergedProfileCache[screen.userUid],
                                                        hasConversation = convPartnerIds.contains(screen.userUid),
                                                    )
                                                },
                                                onCheckUsername = vm::checkUsernameAvailable,
                                                onSaveProfile = vm::updateProfile,
                                                onSaveCoverBackground = vm::updateCoverBackground,
                                                onReportUser = { reason, details ->
                                                    vm.submitReport(screen.userUid, reason, details)
                                                },
                                                onToast = vm::emitMessage,
                                            )
                                        }

                                        BerryRoute.Settings -> {
                                            val blockedList = blockedSet.map { uid -> uid to mergedProfileCache[uid] }
                                            SettingsScreen(
                                                myProfile = myProfile,
                                                myPrivate = myPrivate,
                                                darkMode = prefs.darkMode,
                                                rememberSession = prefs.rememberSession,
                                                blockedProfiles = blockedList,
                                                sessions = sessions,
                                                currentSessionId = currentSessionId,
                                                appConfig = appConfig,
                                                onBack = { route = BerryRoute.ChatList },
                                                onOpenProfile = { openProfile(user.uid, startInEdit = false) },
                                                onEditProfile = { openProfile(user.uid, startInEdit = true) },
                                                onToggleDarkMode = vm::setDarkMode,
                                                onToggleRememberSession = vm::setRememberSession,
                                                onToggleNotifications = vm::setNotifyMessages,
                                                onToggleShowOnline = vm::setShowOnlineStatus,
                                                onToggleShowLastSeen = vm::setShowLastSeen,
                                                onSetProfileVisibility = vm::setProfileVisibility,
                                                onToggleDiscoverable = vm::setDiscoverable,
                                                onToggleReadReceipts = vm::setReadReceipts,
                                                onUnblockUser = { uid -> vm.toggleBlockUser(uid, false) },
                                                onRevokeSession = vm::revokeSession,
                                                onDeleteSession = vm::deleteSession,
                                                onLogout = { vm.signOut(context) },
                                                onDeleteAccount = {
                                                    vm.deleteAccount(context) { err -> vm.emitMessage(err) }
                                                },
                                                onToast = vm::emitMessage,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // User Action Menu Bottom Sheet
                        actionTarget?.let { target ->
                            val targetConvId = buildConversationId(user.uid, target.uid)
                            UserActionMenuSheet(
                                target = target,
                                isBlocked = blockedSet.contains(target.uid),
                                isPinned = pinnedChatIds.contains(targetConvId),
                                isArchived = archivedChatIds.contains(targetConvId),
                                onDismiss = { actionTarget = null },
                                onSendMessage = { openChat(target.uid) },
                                onViewProfile = { openProfile(target.uid) },
                                onCopyUsername = { vm.emitMessage("Copied @$it") },
                                onToggleBlock = { block -> vm.toggleBlockUser(target.uid, block) },
                                onTogglePin = { pin -> vm.togglePinChat(targetConvId, pin) },
                                onToggleArchive = { archive -> vm.toggleArchiveChat(targetConvId, archive) },
                                onReportUser = { reason, details ->
                                    vm.submitReport(target.uid, reason, details)
                                },
                                onAudioCall = { requestCallAction(PendingCallAction.Start(target.uid, CallType.AUDIO)) },
                                onVideoCall = { requestCallAction(PendingCallAction.Start(target.uid, CallType.VIDEO)) },
                                onDeleteConversation = {
                                    vm.deleteConversation(target.uid) {
                                        if ((route as? BerryRoute.PrivateChat)?.partnerUid == target.uid) {
                                            vm.setActivePartner(null)
                                            route = BerryRoute.ChatList
                                        }
                                    }
                                },
                            )
                        }

                        // Call History Bottom Sheet
                        if (showCallHistory) {
                            CallHistorySheet(
                                myUid = user.uid,
                                calls = callHistory,
                                profileCache = mergedProfileCache,
                                onCallBack = { targetUid, callType ->
                                    showCallHistory = false
                                    requestCallAction(PendingCallAction.Start(targetUid, callType))
                                },
                                onDismiss = { showCallHistory = false },
                            )
                        }

                        // Full-Screen Video Player Dialog
                        playingVideoFile?.let { file ->
                            FullScreenVideoDialog(
                                videoFile = file,
                                onDismiss = socialVm::closeVideoPlayer,
                            )
                        }

                        // Full-Screen Active / Incoming WebRTC Call Overlay
                        activeCall?.let { call ->
                            val peerUid = call.peerUid(user.uid)
                            CallScreen(
                                call = call,
                                myUid = user.uid,
                                peerProfile = mergedProfileCache[peerUid],
                                callManager = callManager,
                                elapsedSec = callElapsedSec,
                                onAccept = { requestCallAction(PendingCallAction.Accept(call)) },
                                onDecline = { socialVm.declineIncomingCall(call) },
                                onEnd = socialVm::endActiveCall,
                                onToggleMute = socialVm::toggleMute,
                                onToggleSpeaker = socialVm::toggleSpeaker,
                                onToggleCamera = socialVm::toggleCamera,
                                onSwitchCamera = socialVm::switchCamera,
                                onToggleScreenShare = {
                                    if (callManager?.isScreenSharing?.value == true) {
                                        socialVm.stopScreenShare()
                                    } else {
                                        val mpm = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as? MediaProjectionManager
                                        if (mpm != null) {
                                            screenShareLauncher.launch(mpm.createScreenCaptureIntent())
                                        } else {
                                            vm.emitMessage("Screen sharing is unavailable on this device.")
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
