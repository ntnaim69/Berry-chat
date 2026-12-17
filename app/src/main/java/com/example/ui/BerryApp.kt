package com.example.ui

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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.BerryRepository
import com.example.data.ChatNotificationHelper
import com.example.data.GoogleAuthHelper
import com.example.data.GoogleSignInOutcome
import com.example.data.LocalPrefsRepository
import com.example.data.NetworkMonitor
import com.example.model.AppConfig
import com.example.model.AuthRoute
import com.example.model.BerryRoute
import com.example.model.LoadState
import com.example.model.LocalPrefs
import com.example.model.PendingSignUpDraft
import com.example.model.UserActionTarget
import com.example.model.isAuthorizedAdmin
import com.example.model.suggestUsername
import com.example.ui.components.BerryLogoBadge
import com.example.ui.screens.AdminAccessGateScreen
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.ChatListScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.PrivateChatScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SignUpScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.UserActionMenuSheet
import com.example.ui.screens.UserProfileScreen
import com.example.viewmodel.BerryViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Composable
fun BerryApp(
    localPrefs: LocalPrefsRepository,
    prefs: LocalPrefs,
    openAdminFromLink: Boolean = false,
    onAdminLinkConsumed: () -> Unit = {},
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
    var openAdminAfterSignIn by remember { mutableStateOf(false) }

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

    LaunchedEffect(openAdminFromLink, splashDone, currentUser) {
        if (openAdminFromLink && splashDone && currentUser == null) {
            authRoute = AuthRoute.AdminGate
            onAdminLinkConsumed()
        }
    }

    LaunchedEffect(splashDone, currentUser?.uid, authRoute, prefs.darkMode) {
        if (!splashDone) {
            onSystemBarsChanged(true, true)
        } else if (currentUser == null) {
            when (authRoute) {
                AuthRoute.Login, AuthRoute.SignUp -> onSystemBarsChanged(false, false)
                AuthRoute.AdminGate -> onSystemBarsChanged(prefs.darkMode, prefs.darkMode)
            }
        }
    }

    fun launchGoogleSignIn(forAdmin: Boolean = false) {
        scope.launch {
            isSigningIn = true
            authError = null
            authSha1 = null
            if (forAdmin) openAdminAfterSignIn = true
            when (val outcome = GoogleAuthHelper.onGoogleSignInClicked(context)) {
                is GoogleSignInOutcome.Success -> {
                    currentUser = outcome.user
                }
                GoogleSignInOutcome.Cancelled -> {
                    if (forAdmin) openAdminAfterSignIn = false
                }
                is GoogleSignInOutcome.Failure -> {
                    if (forAdmin) openAdminAfterSignIn = false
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

                    AuthRoute.AdminGate -> AdminAccessGateScreen(
                        signedInEmail = null,
                        isSigningIn = isSigningIn,
                        errorMessage = authError,
                        onBack = {
                            authError = null
                            authSha1 = null
                            authRoute = AuthRoute.Login
                        },
                        onSignInOrSwitch = { launchGoogleSignIn(forAdmin = true) },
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
                    openAdminRequested = openAdminFromLink || openAdminAfterSignIn,
                    onConsumeAdminRequest = {
                        openAdminAfterSignIn = false
                        onAdminLinkConsumed()
                    },
                    onConsumeDraft = { pendingDraft = null },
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
    openAdminRequested: Boolean,
    onConsumeAdminRequest: () -> Unit,
    onConsumeDraft: () -> Unit,
    onSystemBarsChanged: (darkStatusBar: Boolean, darkNavBar: Boolean) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val vm: BerryViewModel = viewModel(
        key = user.uid,
        factory = BerryViewModel.Factory(user.uid, context.applicationContext, repository, localPrefs),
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
    val adminUsersState by vm.adminUsersState.collectAsStateWithLifecycle()
    val isAdmin = isAuthorizedAdmin(user.email, user.isEmailVerified)

    val snackbarHostState = remember { SnackbarHostState() }
    var route by remember { mutableStateOf<BerryRoute>(if (openAdminRequested) BerryRoute.AdminPanel else BerryRoute.ChatList) }
    var profileReturnRoute by remember { mutableStateOf<BerryRoute>(BerryRoute.ChatList) }
    var actionTarget by remember { mutableStateOf<UserActionTarget?>(null) }

    LaunchedEffect(openAdminRequested) {
        if (openAdminRequested) {
            route = BerryRoute.AdminPanel
            onConsumeAdminRequest()
        }
    }

    LaunchedEffect(myProfileState, route, prefs.darkMode) {
        val loadedProfile = (myProfileState as? LoadState.Success)?.data
        val isOnboarding = myProfileState is LoadState.Success && loadedProfile == null && route != BerryRoute.AdminPanel
        when {
            isOnboarding -> onSystemBarsChanged(false, false)
            myProfileState !is LoadState.Success -> onSystemBarsChanged(prefs.darkMode, prefs.darkMode)
            route is BerryRoute.ChatList -> onSystemBarsChanged(true, true)
            route is BerryRoute.UserProfile -> onSystemBarsChanged(true, prefs.darkMode)
            else -> onSystemBarsChanged(prefs.darkMode, prefs.darkMode)
        }
    }

    LaunchedEffect(Unit) {
        vm.snackbar.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect((myProfileState as? LoadState.Success)?.data != null) {
        if ((myProfileState as? LoadState.Success)?.data != null) {
            vm.setPresence(true)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> vm.setPresence(true)
                Lifecycle.Event.ON_PAUSE -> vm.setPresence(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun openChat(partnerUid: String) {
        vm.setActivePartner(partnerUid)
        route = BerryRoute.PrivateChat(partnerUid)
    }

    fun openProfile(targetUid: String, startInEdit: Boolean = false) {
        if (targetUid != user.uid) vm.ensureProfileObserved(targetUid)
        profileReturnRoute = when (val cur = route) {
            is BerryRoute.PrivateChat, BerryRoute.Settings, BerryRoute.AdminPanel -> cur
            else -> BerryRoute.ChatList
        }
        route = BerryRoute.UserProfile(targetUid, startInEdit)
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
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
                    if (myProfile == null && route == BerryRoute.AdminPanel) {
                        AdminPanelScreen(
                            isAuthorized = isAdmin,
                            signedInEmail = user.email,
                            appConfig = appConfig,
                            usersState = adminUsersState,
                            isSaving = isBusy,
                            onBack = { route = BerryRoute.ChatList },
                            onSwitchAccount = { vm.signOut(context) },
                            onRefreshUsers = vm::refreshAdminUsers,
                            onSaveConfig = vm::saveAppConfig,
                            onToggleUserDiscoverable = vm::adminSetUserDiscoverable,
                            onOpenUserProfile = { vm.emitMessage("Finish your profile setup to open user profiles.") },
                            onToast = vm::emitMessage,
                        )
                    } else if (myProfile == null) {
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
                    } else {
                        val blockedSet = remember(myPrivate?.blockedUids) {
                            myPrivate?.blockedUids?.toSet().orEmpty()
                        }
                        val allChats = (chatItemsState as? LoadState.Success)?.data.orEmpty()
                        val convPartnerIds = remember(allChats) { allChats.map { it.partnerUid }.toSet() }
                        val forwardCandidates = remember(allChats, discoverablePeople, profileCache) {
                            val map = linkedMapOf<String, com.example.model.PublicProfile>()
                            allChats.mapNotNull { it.partner }.forEach { map[it.uid] = it }
                            discoverablePeople.forEach { map.putIfAbsent(it.uid, it) }
                            map.values.filter { it.uid != user.uid }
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
                                        discoverablePeople = discoverablePeople,
                                        searchQuery = searchQuery,
                                        searchResults = searchResults,
                                        isSearching = isSearching,
                                        selectedPartnerUid = activePartnerUid,
                                        announcement = appConfig.announcement,
                                        onSearchQueryChange = vm::updateSearchQuery,
                                        onOpenChat = ::openChat,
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
                                        PrivateChatScreen(
                                            myUid = user.uid,
                                            partnerUid = selectedUid,
                                            partner = activePartner ?: profileCache[selectedUid],
                                            conversation = activeConversation,
                                            messagesState = activeMessages,
                                            forwardCandidates = forwardCandidates,
                                            isBlockedByMe = blockedSet.contains(selectedUid),
                                            isOnline = isOnline,
                                            showBackButton = false,
                                            onBack = {
                                                vm.setActivePartner(null)
                                                route = BerryRoute.ChatList
                                            },
                                            onOpenPartnerProfile = { openProfile(selectedUid) },
                                            onOpenUserMenu = {
                                                actionTarget = UserActionTarget(
                                                    uid = selectedUid,
                                                    profile = activePartner ?: profileCache[selectedUid],
                                                    hasConversation = convPartnerIds.contains(selectedUid),
                                                )
                                            },
                                            onUnblockPartner = { vm.toggleBlockUser(selectedUid, false) },
                                            onSendText = { text, reply -> vm.sendTextMessage(selectedUid, text, reply) },
                                            onSendMedia = { type, media, cap, sec, reply ->
                                                vm.sendMediaMessage(selectedUid, type, media, cap, sec, reply)
                                            },
                                            onEditMessage = { msg, text, latest -> vm.editMessage(selectedUid, msg, text, latest) },
                                            onUnsendMessage = { msg, latest -> vm.unsendMessage(selectedUid, msg, latest) },
                                            onToggleReaction = { msg, emoji -> vm.toggleReaction(selectedUid, msg, emoji) },
                                            onForwardMessage = vm::forwardMessage,
                                            onTypingChanged = { hasText -> vm.onComposerTextChanged(selectedUid, hasText) },
                                            onMarkRead = { msgs -> vm.markActiveChatRead(selectedUid, msgs) },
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
                                            discoverablePeople = discoverablePeople,
                                            searchQuery = searchQuery,
                                            searchResults = searchResults,
                                            isSearching = isSearching,
                                            announcement = appConfig.announcement,
                                            onSearchQueryChange = vm::updateSearchQuery,
                                            onOpenChat = ::openChat,
                                            onOpenOwnProfile = { openProfile(user.uid) },
                                            onOpenUserProfile = { openProfile(it) },
                                            onOpenSettings = { route = BerryRoute.Settings },
                                            onOpenUserMenu = { uid, prof, hasConv ->
                                                actionTarget = UserActionTarget(uid, prof, hasConv)
                                            },
                                            onCopyUsername = { vm.emitMessage("Copied @$it") },
                                            onRetry = vm::retry,
                                        )

                                        is BerryRoute.PrivateChat -> PrivateChatScreen(
                                            myUid = user.uid,
                                            partnerUid = screen.partnerUid,
                                            partner = activePartner ?: profileCache[screen.partnerUid],
                                            conversation = activeConversation,
                                            messagesState = activeMessages,
                                            forwardCandidates = forwardCandidates,
                                            isBlockedByMe = blockedSet.contains(screen.partnerUid),
                                            isOnline = isOnline,
                                            onBack = {
                                                vm.setActivePartner(null)
                                                route = BerryRoute.ChatList
                                            },
                                            onOpenPartnerProfile = { openProfile(screen.partnerUid) },
                                            onOpenUserMenu = {
                                                actionTarget = UserActionTarget(
                                                    uid = screen.partnerUid,
                                                    profile = activePartner ?: profileCache[screen.partnerUid],
                                                    hasConversation = convPartnerIds.contains(screen.partnerUid),
                                                )
                                            },
                                            onUnblockPartner = { vm.toggleBlockUser(screen.partnerUid, false) },
                                            onSendText = { text, reply -> vm.sendTextMessage(screen.partnerUid, text, reply) },
                                            onSendMedia = { type, media, cap, sec, reply ->
                                                vm.sendMediaMessage(screen.partnerUid, type, media, cap, sec, reply)
                                            },
                                            onEditMessage = { msg, text, latest -> vm.editMessage(screen.partnerUid, msg, text, latest) },
                                            onUnsendMessage = { msg, latest -> vm.unsendMessage(screen.partnerUid, msg, latest) },
                                            onToggleReaction = { msg, emoji -> vm.toggleReaction(screen.partnerUid, msg, emoji) },
                                            onForwardMessage = vm::forwardMessage,
                                            onTypingChanged = { hasText -> vm.onComposerTextChanged(screen.partnerUid, hasText) },
                                            onMarkRead = { msgs -> vm.markActiveChatRead(screen.partnerUid, msgs) },
                                            onToast = vm::emitMessage,
                                        )

                                        is BerryRoute.UserProfile -> {
                                            val isSelf = screen.userUid == user.uid
                                            val activeCount = remember(allChats, discoverablePeople, blockedSet) {
                                                (allChats.mapNotNull { it.partner } + discoverablePeople)
                                                    .distinctBy { it.uid }
                                                    .count { it.online && it.showOnlineStatus && !blockedSet.contains(it.uid) }
                                            }
                                            UserProfileScreen(
                                                profile = if (isSelf) myProfile else profileCache[screen.userUid],
                                                privateUser = if (isSelf) myPrivate else null,
                                                isSelf = isSelf,
                                                isBlocked = blockedSet.contains(screen.userUid),
                                                isBusy = isBusy,
                                                startInEdit = screen.startInEdit,
                                                chatCount = allChats.size,
                                                activeCount = activeCount,
                                                blockedCount = blockedSet.size,
                                                onBack = { route = profileReturnRoute },
                                                onOpenSettings = { route = BerryRoute.Settings },
                                                onMessageUser = { openChat(screen.userUid) },
                                                onToggleBlock = { block -> vm.toggleBlockUser(screen.userUid, block) },
                                                onOpenUserMenu = {
                                                    actionTarget = UserActionTarget(
                                                        uid = screen.userUid,
                                                        profile = profileCache[screen.userUid],
                                                        hasConversation = convPartnerIds.contains(screen.userUid),
                                                    )
                                                },
                                                onCheckUsername = vm::checkUsernameAvailable,
                                                onSaveProfile = vm::updateProfile,
                                                onToast = vm::emitMessage,
                                            )
                                        }

                                        BerryRoute.Settings -> {
                                            val blockedList = blockedSet.map { uid -> uid to profileCache[uid] }
                                            SettingsScreen(
                                                myProfile = myProfile,
                                                myPrivate = myPrivate,
                                                darkMode = prefs.darkMode,
                                                rememberSession = prefs.rememberSession,
                                                blockedProfiles = blockedList,
                                                appConfig = appConfig,
                                                isAdmin = isAdmin,
                                                onBack = { route = BerryRoute.ChatList },
                                                onOpenProfile = { openProfile(user.uid, startInEdit = false) },
                                                onEditProfile = { openProfile(user.uid, startInEdit = true) },
                                                onOpenAdminPanel = { route = BerryRoute.AdminPanel },
                                                onToggleDarkMode = vm::setDarkMode,
                                                onToggleRememberSession = vm::setRememberSession,
                                                onToggleNotifications = vm::setNotifyMessages,
                                                onToggleShowOnline = vm::setShowOnlineStatus,
                                                onToggleDiscoverable = vm::setDiscoverable,
                                                onToggleReadReceipts = vm::setReadReceipts,
                                                onUnblockUser = { uid -> vm.toggleBlockUser(uid, false) },
                                                onLogout = { vm.signOut(context) },
                                                onDeleteAccount = {
                                                    vm.deleteAccount(context) { err -> vm.emitMessage(err) }
                                                },
                                                onToast = vm::emitMessage,
                                            )
                                        }

                                        BerryRoute.AdminPanel -> AdminPanelScreen(
                                            isAuthorized = isAdmin,
                                            signedInEmail = user.email,
                                            appConfig = appConfig,
                                            usersState = adminUsersState,
                                            isSaving = isBusy,
                                            onBack = { route = BerryRoute.Settings },
                                            onSwitchAccount = { vm.signOut(context) },
                                            onRefreshUsers = vm::refreshAdminUsers,
                                            onSaveConfig = vm::saveAppConfig,
                                            onToggleUserDiscoverable = vm::adminSetUserDiscoverable,
                                            onOpenUserProfile = { uid -> openProfile(uid) },
                                            onToast = vm::emitMessage,
                                        )
                                    }
                                }
                            }
                        }

                        // Screen 8: User Action Menu Bottom Sheet
                        actionTarget?.let { target ->
                            UserActionMenuSheet(
                                target = target,
                                isBlocked = blockedSet.contains(target.uid),
                                onDismiss = { actionTarget = null },
                                onSendMessage = { openChat(target.uid) },
                                onViewProfile = { openProfile(target.uid) },
                                onCopyUsername = { vm.emitMessage("Copied @$it") },
                                onToggleBlock = { block -> vm.toggleBlockUser(target.uid, block) },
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
                    }
                }
            }
        }
    }
}
