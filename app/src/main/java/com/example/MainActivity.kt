package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.auth.signOutUser
import com.example.data.AppLanguage
import com.example.data.CallRecord
import com.example.data.ChatRepository
import com.example.data.MemberProfile
import com.example.data.SocialPost
import com.example.data.SocialRepository
import com.example.data.ThemeMode
import com.example.data.ThemePreferences
import com.example.data.UiState
import com.example.notifications.HtzkAppState
import com.example.notifications.HtzkBackgroundService
import com.example.notifications.HtzkNotificationHelper
import com.example.notifications.IncomingCallOverlayWindow
import com.example.ui.ChatViewModel
import com.example.ui.SocialViewModel
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.trText
import com.example.ui.screens.ActivityScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CallOverlay
import com.example.ui.screens.ChatDetailScreen
import com.example.ui.screens.ComposePostSheet
import com.example.ui.screens.ConversationsScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.FeedScreen
import com.example.ui.screens.PostDetailScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.HtzkCoral
import com.example.ui.theme.HtzkCyan
import com.example.ui.theme.HtzkTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private const val ROUTE_FEED = "feed"
private const val ROUTE_EXPLORE = "explore"
private const val ROUTE_CHATS = "chats"
private const val ROUTE_ACTIVITY = "activity"
private const val ROUTE_PROFILE = "profile"
private const val ROUTE_POST_DETAIL = "post/{postId}"
private const val ROUTE_MEMBER_PROFILE = "member/{userId}"
private const val ROUTE_CHAT_DETAIL = "chat/{userId}"
private const val ROUTE_SETTINGS = "settings"

private data class NavDestination(
    val route: String,
    val labelVi: String,
    val labelEn: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private data class PendingIntentAction(
    val navType: String = "",
    val targetId: String = "",
    val callId: String = "",
    val callAction: String = ""
)

private val MAIN_DESTINATIONS = listOf(
    NavDestination(ROUTE_FEED, "Bảng tin", "Feed", Icons.Filled.Home, Icons.Outlined.Home),
    NavDestination(ROUTE_EXPLORE, "Khám phá", "Explore", Icons.Filled.Explore, Icons.Outlined.Explore),
    NavDestination(ROUTE_CHATS, "Tin nhắn", "Chats", Icons.AutoMirrored.Filled.Chat, Icons.AutoMirrored.Outlined.Chat),
    NavDestination(ROUTE_ACTIVITY, "Thông báo", "Alerts", Icons.Filled.Notifications, Icons.Outlined.Notifications),
    NavDestination(ROUTE_PROFILE, "Hồ sơ", "Profile", Icons.Filled.Person, Icons.Outlined.Person)
)

class MainActivity : ComponentActivity() {
    private val pendingActionState = mutableStateOf<PendingIntentAction?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        HtzkNotificationHelper.ensureChannels(this)
        handleLaunchIntent(intent)

        setContent {
            val context = LocalContext.current
            val themePrefs = remember(context) { ThemePreferences(context) }
            val themeMode by themePrefs.themeModeFlow.collectAsStateWithLifecycle(initialValue = ThemeMode.DARK)
            val appLanguage by themePrefs.languageFlow.collectAsStateWithLifecycle(initialValue = AppLanguage.VI)
            LaunchedEffect(appLanguage) {
                HtzkAppState.isEnglish = (appLanguage == AppLanguage.EN)
            }
            val darkTheme = when (themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            val scope = rememberCoroutineScope()

            CompositionLocalProvider(LocalAppLanguage provides appLanguage) {
                HtzkTheme(darkTheme = darkTheme) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        HtzkAppRoot(
                            themeMode = themeMode,
                            appLanguage = appLanguage,
                            pendingIntentAction = pendingActionState.value,
                            onConsumePendingAction = { pendingActionState.value = null },
                            onSetThemeMode = { mode ->
                                scope.launch { themePrefs.setThemeMode(mode) }
                            },
                            onSetLanguage = { lang ->
                                scope.launch { themePrefs.setLanguage(lang) }
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleLaunchIntent(intent)
    }

    private fun handleLaunchIntent(intent: Intent?) {
        if (intent == null) return
        val navType = intent.getStringExtra(HtzkNotificationHelper.EXTRA_NAV_TYPE).orEmpty()
        val targetId = intent.getStringExtra(HtzkNotificationHelper.EXTRA_TARGET_ID).orEmpty()
        val callId = intent.getStringExtra(HtzkNotificationHelper.EXTRA_CALL_ID).orEmpty()
        val callAction = intent.getStringExtra(HtzkNotificationHelper.EXTRA_CALL_ACTION).orEmpty()
        if (navType.isNotBlank() || callId.isNotBlank()) {
            pendingActionState.value = PendingIntentAction(navType, targetId, callId, callAction)
        }
    }
}

@Composable
private fun HtzkAppRoot(
    themeMode: ThemeMode,
    appLanguage: AppLanguage,
    pendingIntentAction: PendingIntentAction?,
    onConsumePendingAction: () -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetLanguage: (AppLanguage) -> Unit
) {
    val auth = remember { Firebase.auth }
    var currentUser by remember { mutableStateOf<FirebaseUser?>(auth.currentUser) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = auth.currentUser })
    } else {
        key(user.uid) {
            HtzkMainShell(
                currentUser = user,
                themeMode = themeMode,
                appLanguage = appLanguage,
                pendingIntentAction = pendingIntentAction,
                onConsumePendingAction = onConsumePendingAction,
                onSetThemeMode = onSetThemeMode,
                onSetLanguage = onSetLanguage
            )
        }
    }
}

@Composable
private fun HtzkMainShell(
    currentUser: FirebaseUser,
    themeMode: ThemeMode,
    appLanguage: AppLanguage,
    pendingIntentAction: PendingIntentAction?,
    onConsumePendingAction: () -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetLanguage: (AppLanguage) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var isAppInForeground by remember { mutableStateOf(true) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            val fg = event.targetState.isAtLeast(Lifecycle.State.STARTED)
            isAppInForeground = fg
            HtzkAppState.isAppInForeground = fg
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            HtzkAppState.isAppInForeground = false
        }
    }

    // Request POST_NOTIFICATIONS once on Android 13+ after login, and start background listener service
    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        HtzkBackgroundService.startIfEnabled(context)
    }
    LaunchedEffect(currentUser.uid) {
        HtzkAppState.resetForUser(currentUser.uid)
        HtzkBackgroundService.startIfEnabled(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !HtzkNotificationHelper.hasNotificationPermission(context)
        ) {
            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val viewModel: SocialViewModel = viewModel(
        key = "social_${currentUser.uid}",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                SocialViewModel(
                    repository = SocialRepository(db),
                    currentUserId = currentUser.uid,
                    currentUser = currentUser
                )
            }
        }
    )

    val chatViewModel: ChatViewModel = viewModel(
        key = "chat_${currentUser.uid}",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                ChatViewModel(
                    chatRepository = ChatRepository(db),
                    currentUserId = currentUser.uid,
                    appContext = app.applicationContext
                )
            }
        }
    )

    val postsState by viewModel.postsState.collectAsStateWithLifecycle()
    val profilesState by viewModel.profilesState.collectAsStateWithLifecycle()
    val myProfileState by viewModel.myProfileState.collectAsStateWithLifecycle()
    val likedPostIds by viewModel.likedPostIds.collectAsStateWithLifecycle()
    val bookmarkedPostIds by viewModel.bookmarkedPostIds.collectAsStateWithLifecycle()
    val followingList by viewModel.followingState.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
    val activeCommentsState by viewModel.activeCommentsState.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val feedbackMessage by viewModel.feedbackMessage.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val conversationsState by chatViewModel.conversationsState.collectAsStateWithLifecycle()
    val activeMessagesState by chatViewModel.activeMessagesState.collectAsStateWithLifecycle()
    val calls by chatViewModel.callsState.collectAsStateWithLifecycle()
    val activeCallOverride by chatViewModel.activeCallOverride.collectAsStateWithLifecycle()
    val isChatSending by chatViewModel.isSending.collectAsStateWithLifecycle()
    val chatFeedback by chatViewModel.chatFeedback.collectAsStateWithLifecycle()

    val callConnectionLabel by chatViewModel.callConnectionLabel.collectAsStateWithLifecycle()
    val isCallAudioConnected by chatViewModel.isCallAudioConnected.collectAsStateWithLifecycle()
    val eglContext by chatViewModel.eglContext.collectAsStateWithLifecycle()
    val localVideoTrack by chatViewModel.localVideoTrack.collectAsStateWithLifecycle()
    val remoteVideoTrack by chatViewModel.remoteVideoTrack.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_FEED
    val isMainTab = MAIN_DESTINATIONS.any { it.route == currentRoute }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(feedbackMessage) {
        val msg = feedbackMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearFeedback()
    }
    LaunchedEffect(chatFeedback) {
        val msg = chatFeedback ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        chatViewModel.clearChatFeedback()
    }

    var showComposeSheet by remember { mutableStateOf(false) }
    var editingPost by remember { mutableStateOf<SocialPost?>(null) }

    // Runtime permission gate for real WebRTC voice & video calling
    var pendingStartCall by remember { mutableStateOf<Pair<MemberProfile, String>?>(null) }
    var pendingAcceptCall by remember { mutableStateOf<CallRecord?>(null) }
    val callPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val micOk = result[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (!micOk) {
            chatViewModel.showFeedback("Cần cấp quyền Micro để nói chuyện khi gọi điện.")
            pendingStartCall = null
            pendingAcceptCall = null
            return@rememberLauncherForActivityResult
        }
        val toStart = pendingStartCall
        val toAccept = pendingAcceptCall
        pendingStartCall = null
        pendingAcceptCall = null
        if (toStart != null) {
            chatViewModel.startCall(
                me = (myProfileState as? UiState.Success)?.data ?: viewModel.currentProfileOrFallback(),
                other = toStart.first,
                callType = toStart.second
            )
        } else if (toAccept != null) {
            HtzkNotificationHelper.cancelCallNotification(context, toAccept.id)
            IncomingCallOverlayWindow.dismiss()
            chatViewModel.acceptCall(toAccept)
        }
    }

    val ensureCallPermissionsAndRun: (Boolean, () -> Unit, () -> Unit) -> Unit = { isVideo, onReady, onSetPending ->
        val needAudio = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED
        val needCamera = isVideo && ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED
        if (!needAudio && !needCamera) {
            onReady()
        } else {
            onSetPending()
            val perms = buildList {
                if (needAudio) add(Manifest.permission.RECORD_AUDIO)
                if (needCamera) add(Manifest.permission.CAMERA)
            }.toTypedArray()
            callPermissionsLauncher.launch(perms)
        }
    }

    val allPosts = (postsState as? UiState.Success)?.data ?: emptyList()
    val allProfiles = (profilesState as? UiState.Success)?.data ?: emptyList()
    val myProfile = (myProfileState as? UiState.Success)?.data ?: viewModel.currentProfileOrFallback()
    val notificationsList = (notificationsState as? UiState.Success)?.data ?: emptyList()
    val unreadCount = notificationsList.count { !it.read }
    val followingIds = remember(followingList) { followingList.map { it.targetUserId }.toSet() }

    val navigateToTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(ROUTE_FEED) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    val openPost: (String) -> Unit = { postId ->
        if (postId.isNotBlank()) {
            viewModel.openComments(postId)
            navController.navigate("post/$postId") { launchSingleTop = true }
        }
    }

    val openProfile: (String) -> Unit = { userId ->
        if (userId == currentUser.uid) {
            navigateToTab(ROUTE_PROFILE)
        } else if (userId.isNotBlank()) {
            navController.navigate("member/$userId") { launchSingleTop = true }
        }
    }

    val openChat: (String) -> Unit = { userId ->
        if (userId.isNotBlank() && userId != currentUser.uid) {
            chatViewModel.openConversation(userId)
            navController.navigate("chat/$userId") { launchSingleTop = true }
        } else {
            navigateToTab(ROUTE_CHATS)
        }
    }

    val startCall: (MemberProfile, String) -> Unit = { target, callType ->
        if (target.userId.isNotBlank() && target.userId != currentUser.uid) {
            ensureCallPermissionsAndRun(
                callType == "video",
                { chatViewModel.startCall(myProfile, target, callType) },
                { pendingStartCall = target to callType }
            )
        }
    }

    val acceptCall: (CallRecord) -> Unit = { call ->
        ensureCallPermissionsAndRun(
            call.callType == "video",
            {
                HtzkNotificationHelper.cancelCallNotification(context, call.id)
                IncomingCallOverlayWindow.dismiss()
                chatViewModel.acceptCall(call)
            },
            { pendingAcceptCall = call }
        )
    }

    val openComposer: (SocialPost?) -> Unit = { post ->
        editingPost = post
        showComposeSheet = true
    }

    val openSettings: () -> Unit = {
        navController.navigate(ROUTE_SETTINGS) { launchSingleTop = true }
    }

    // Track already-seen notifications via shared HtzkAppState so Activity & Service never duplicate
    LaunchedEffect(notificationsState) {
        if (notificationsState is UiState.Success) {
            val items = (notificationsState as UiState.Success).data
            if (!HtzkAppState.hasBaseline(currentUser.uid)) {
                HtzkAppState.captureBaseline(currentUser.uid, items.map { it.id })
            } else {
                items.filter { !it.read && HtzkAppState.markNotificationSeen(currentUser.uid, it.id) }
                    .forEach { notif ->
                        if (notif.type == "message") {
                            HtzkNotificationHelper.showMessageNotification(
                                context = context,
                                senderId = notif.actorId,
                                senderName = notif.actorName,
                                previewText = notif.message
                            )
                        } else if (notif.type != "call") {
                            HtzkNotificationHelper.showActivityNotification(context, notif)
                        }
                    }
            }
        }
    }

    // Track incoming ringing calls: trigger device notification + optional SYSTEM_ALERT_WINDOW overlay
    val incomingRinging = calls.firstOrNull { it.status == "ringing" && it.calleeId == currentUser.uid }
    LaunchedEffect(incomingRinging?.id, isAppInForeground) {
        if (incomingRinging != null) {
            if (HtzkAppState.lastNotifiedCallId != incomingRinging.id) {
                HtzkAppState.lastNotifiedCallId = incomingRinging.id
                HtzkNotificationHelper.showIncomingCallNotification(context, incomingRinging)
            }
            if (!isAppInForeground && IncomingCallOverlayWindow.canDrawOverlays(context)) {
                IncomingCallOverlayWindow.show(
                    context = context,
                    call = incomingRinging,
                    onAccept = { acceptCall(incomingRinging) },
                    onDecline = {
                        HtzkNotificationHelper.cancelCallNotification(context, incomingRinging.id)
                        chatViewModel.declineCall(incomingRinging)
                    }
                )
            } else if (isAppInForeground) {
                IncomingCallOverlayWindow.dismiss()
            }
        } else {
            HtzkAppState.lastNotifiedCallId?.let { HtzkNotificationHelper.cancelCallNotification(context, it) }
            HtzkAppState.lastNotifiedCallId = null
            IncomingCallOverlayWindow.dismiss()
        }
    }

    // Handle taps on device notifications or floating call overlay buttons
    LaunchedEffect(pendingIntentAction, calls) {
        val action = pendingIntentAction ?: return@LaunchedEffect
        when {
            action.callId.isNotBlank() && action.callAction == HtzkNotificationHelper.ACTION_ACCEPT_CALL -> {
                val targetCall = calls.firstOrNull { it.id == action.callId }
                if (targetCall != null) {
                    onConsumePendingAction()
                    acceptCall(targetCall)
                }
            }
            action.navType == HtzkNotificationHelper.NAV_CHAT -> {
                onConsumePendingAction()
                openChat(action.targetId)
            }
            action.navType == HtzkNotificationHelper.NAV_ACTIVITY -> {
                onConsumePendingAction()
                navigateToTab(ROUTE_ACTIVITY)
            }
            else -> onConsumePendingAction()
        }
    }

    val liveCall = remember(calls, activeCallOverride, currentUser.uid) {
        val override = activeCallOverride
        if (override != null) {
            val latest = calls.firstOrNull { it.id == override.id }
            if (latest == null || latest.status == "ringing" || latest.status == "accepted") {
                latest ?: override
            } else {
                null
            }
        } else {
            incomingRinging
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val isImeVisible = WindowInsets.ime.getBottom(density) > 0

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 720.dp

            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    if (!useRail && isMainTab && !isImeVisible) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp
                        ) {
                            MAIN_DESTINATIONS.forEach { dest ->
                                val selected = currentRoute == dest.route
                                val label = trText(appLanguage, dest.labelVi, dest.labelEn)
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToTab(dest.route) },
                                    icon = {
                                        if (dest.route == ROUTE_ACTIVITY && unreadCount > 0) {
                                            BadgedBox(
                                                badge = {
                                                    Badge(containerColor = HtzkCoral) {
                                                        Text(unreadCount.coerceAtMost(99).toString())
                                                    }
                                                }
                                            ) {
                                                Icon(
                                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                    contentDescription = label
                                                )
                                            }
                                        } else {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = label
                                            )
                                        }
                                    },
                                    label = { Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag("nav_${dest.route}")
                                )
                            }
                        }
                    }
                },
                floatingActionButton = {
                    if (!isImeVisible && (currentRoute == ROUTE_FEED || currentRoute == ROUTE_PROFILE)) {
                        FloatingActionButton(
                            onClick = { openComposer(null) },
                            shape = CircleShape,
                            containerColor = HtzkCyan,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.testTag("create_post_fab")
                        ) {
                            Icon(
                                Icons.Filled.Add,
                                contentDescription = trText(appLanguage, "Tạo bài viết mới", "Create new post")
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .consumeWindowInsets(innerPadding)
                ) {
                    if (useRail && isMainTab) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            MAIN_DESTINATIONS.forEach { dest ->
                                val selected = currentRoute == dest.route
                                val label = trText(appLanguage, dest.labelVi, dest.labelEn)
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateToTab(dest.route) },
                                    icon = {
                                        if (dest.route == ROUTE_ACTIVITY && unreadCount > 0) {
                                            BadgedBox(badge = { Badge(containerColor = HtzkCoral) { Text("$unreadCount") } }) {
                                                Icon(
                                                    if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                    contentDescription = label
                                                )
                                            }
                                        } else {
                                            Icon(
                                                if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = label
                                            )
                                        }
                                    },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = ROUTE_FEED,
                            modifier = Modifier
                                .widthIn(max = 680.dp)
                                .fillMaxSize()
                        ) {
                            composable(ROUTE_FEED) {
                                FeedScreen(
                                    currentUserId = currentUser.uid,
                                    postsState = postsState,
                                    profilesState = profilesState,
                                    likedPostIds = likedPostIds,
                                    bookmarkedPostIds = bookmarkedPostIds,
                                    selectedCategory = selectedCategory,
                                    unreadNotificationCount = unreadCount,
                                    onOpenSettings = openSettings,
                                    onSelectCategory = viewModel::selectCategory,
                                    onOpenSearch = { navigateToTab(ROUTE_EXPLORE) },
                                    onOpenNotifications = { navigateToTab(ROUTE_ACTIVITY) },
                                    onCreatePost = { openComposer(null) },
                                    onOpenPost = { openPost(it.id) },
                                    onEditPost = { openComposer(it) },
                                    onDeletePost = viewModel::deletePost,
                                    onToggleLike = viewModel::toggleLike,
                                    onToggleBookmark = viewModel::toggleBookmark,
                                    onOpenProfile = openProfile
                                )
                            }

                            composable(ROUTE_EXPLORE) {
                                ExploreScreen(
                                    currentUserId = currentUser.uid,
                                    searchQuery = searchQuery,
                                    onSearchQueryChange = viewModel::updateSearchQuery,
                                    postsState = postsState,
                                    profilesState = profilesState,
                                    followingIds = followingIds,
                                    likedPostIds = likedPostIds,
                                    bookmarkedPostIds = bookmarkedPostIds,
                                    onToggleFollow = viewModel::toggleFollow,
                                    onStartChat = openChat,
                                    onOpenProfile = openProfile,
                                    onOpenPost = { openPost(it.id) },
                                    onEditPost = { openComposer(it) },
                                    onDeletePost = viewModel::deletePost,
                                    onToggleLike = viewModel::toggleLike,
                                    onToggleBookmark = viewModel::toggleBookmark
                                )
                            }

                            composable(ROUTE_CHATS) {
                                ConversationsScreen(
                                    currentUserId = currentUser.uid,
                                    conversationsState = conversationsState,
                                    calls = calls,
                                    allProfiles = allProfiles,
                                    onOpenChat = openChat,
                                    onStartCall = startCall,
                                    onOpenProfile = openProfile
                                )
                            }

                            composable(ROUTE_ACTIVITY) {
                                ActivityScreen(
                                    notificationsState = notificationsState,
                                    onMarkRead = viewModel::markNotificationRead,
                                    onMarkAllRead = viewModel::markAllNotificationsRead,
                                    onOpenPostId = openPost,
                                    onOpenActorProfile = openProfile,
                                    onOpenChat = openChat
                                )
                            }

                            composable(ROUTE_PROFILE) {
                                ProfileScreen(
                                    currentUserId = currentUser.uid,
                                    targetUserId = currentUser.uid,
                                    isNestedRoute = false,
                                    profile = myProfile,
                                    postsState = postsState,
                                    allProfiles = allProfiles,
                                    likedPostIds = likedPostIds,
                                    bookmarkedPostIds = bookmarkedPostIds,
                                    followingList = followingList,
                                    isBusy = isBusy,
                                    onBack = { navController.popBackStack() },
                                    onOpenSettings = openSettings,
                                    onCreatePost = { openComposer(null) },
                                    onStartChat = openChat,
                                    onStartCall = startCall,
                                    onUpdateProfile = viewModel::updateProfile,
                                    onToggleFollow = viewModel::toggleFollow,
                                    onOpenPost = { openPost(it.id) },
                                    onEditPost = { openComposer(it) },
                                    onDeletePost = viewModel::deletePost,
                                    onToggleLike = viewModel::toggleLike,
                                    onToggleBookmark = viewModel::toggleBookmark,
                                    onOpenProfile = openProfile,
                                    onShowFeedback = chatViewModel::showFeedback
                                )
                            }

                            composable(ROUTE_SETTINGS) {
                                SettingsScreen(
                                    profile = myProfile,
                                    themeMode = themeMode,
                                    language = appLanguage,
                                    onBack = { navController.popBackStack() },
                                    onSetThemeMode = onSetThemeMode,
                                    onSetLanguage = onSetLanguage,
                                    onSignOut = {
                                        HtzkBackgroundService.stop(context)
                                        IncomingCallOverlayWindow.dismiss()
                                        signOutUser(credentialManager, scope)
                                    },
                                    onShowFeedback = chatViewModel::showFeedback
                                )
                            }

                            composable(
                                route = ROUTE_POST_DETAIL,
                                arguments = listOf(navArgument("postId") { type = NavType.StringType })
                            ) { entry ->
                                val postId = entry.arguments?.getString("postId") ?: ""
                                LaunchedEffect(postId) { viewModel.openComments(postId) }
                                val post = allPosts.firstOrNull { it.id == postId }
                                PostDetailScreen(
                                    currentUserId = currentUser.uid,
                                    post = post,
                                    isLiked = likedPostIds.contains(postId),
                                    isBookmarked = bookmarkedPostIds.contains(postId),
                                    commentsState = activeCommentsState,
                                    isBusy = isBusy,
                                    onBack = { navController.popBackStack() },
                                    onToggleLike = viewModel::toggleLike,
                                    onToggleBookmark = viewModel::toggleBookmark,
                                    onEditPost = { openComposer(it) },
                                    onDeletePost = viewModel::deletePost,
                                    onAddComment = viewModel::addComment,
                                    onDeleteComment = viewModel::deleteComment,
                                    onOpenProfile = openProfile
                                )
                            }

                            composable(
                                route = ROUTE_MEMBER_PROFILE,
                                arguments = listOf(navArgument("userId") { type = NavType.StringType })
                            ) { entry ->
                                val targetUid = entry.arguments?.getString("userId") ?: ""
                                val member = allProfiles.firstOrNull { it.userId == targetUid }
                                ProfileScreen(
                                    currentUserId = currentUser.uid,
                                    targetUserId = targetUid,
                                    isNestedRoute = true,
                                    profile = member,
                                    postsState = postsState,
                                    allProfiles = allProfiles,
                                    likedPostIds = likedPostIds,
                                    bookmarkedPostIds = bookmarkedPostIds,
                                    followingList = followingList,
                                    isBusy = isBusy,
                                    onBack = { navController.popBackStack() },
                                    onOpenSettings = openSettings,
                                    onCreatePost = { openComposer(null) },
                                    onStartChat = openChat,
                                    onStartCall = startCall,
                                    onUpdateProfile = viewModel::updateProfile,
                                    onToggleFollow = viewModel::toggleFollow,
                                    onOpenPost = { openPost(it.id) },
                                    onEditPost = { openComposer(it) },
                                    onDeletePost = viewModel::deletePost,
                                    onToggleLike = viewModel::toggleLike,
                                    onToggleBookmark = viewModel::toggleBookmark,
                                    onOpenProfile = openProfile,
                                    onShowFeedback = chatViewModel::showFeedback
                                )
                            }

                            composable(
                                route = ROUTE_CHAT_DETAIL,
                                arguments = listOf(navArgument("userId") { type = NavType.StringType })
                            ) { entry ->
                                val otherUid = entry.arguments?.getString("userId") ?: ""
                                LaunchedEffect(otherUid) { chatViewModel.openConversation(otherUid) }
                                val otherProfile = allProfiles.firstOrNull { it.userId == otherUid }
                                    ?: MemberProfile(
                                        userId = otherUid,
                                        displayName = "Thành viên HTZK",
                                        handle = "htzk_${otherUid.take(6).lowercase()}",
                                        role = "Thành viên"
                                    )
                                ChatDetailScreen(
                                    currentUserId = currentUser.uid,
                                    myProfile = myProfile,
                                    otherProfile = otherProfile,
                                    conversationId = chatViewModel.conversationIdFor(otherUid),
                                    messagesState = activeMessagesState,
                                    isSending = isChatSending,
                                    onBack = { navController.popBackStack() },
                                    onOpenProfile = openProfile,
                                    onStartCall = startCall,
                                    onSendMessage = { type, text, url, name, size, mime, data, onSuccess ->
                                        chatViewModel.sendMessage(
                                            me = myProfile,
                                            other = otherProfile,
                                            type = type,
                                            text = text,
                                            attachmentUrl = url,
                                            attachmentName = name,
                                            attachmentSize = size,
                                            attachmentMime = mime,
                                            attachmentData = data,
                                            onSuccess = onSuccess
                                        )
                                    },
                                    onDeleteMessage = chatViewModel::deleteMessage,
                                    onShowFeedback = chatViewModel::showFeedback
                                )
                            }
                        }
                    }
                }
            }
        }

        // Live two-way WebRTC call overlay
        if (liveCall != null) {
            val otherUid = liveCall.otherId(currentUser.uid)
            val otherMember = allProfiles.firstOrNull { it.userId == otherUid }
            CallOverlay(
                currentUserId = currentUser.uid,
                call = liveCall,
                otherProfile = otherMember,
                connectionLabel = callConnectionLabel,
                isAudioConnected = isCallAudioConnected,
                eglContext = eglContext,
                localVideoTrack = localVideoTrack,
                remoteVideoTrack = remoteVideoTrack,
                onSetMuted = chatViewModel::setCallMuted,
                onSetSpeaker = chatViewModel::setCallSpeaker,
                onSetCameraEnabled = chatViewModel::setCallCameraEnabled,
                onSwitchCamera = chatViewModel::switchCallCamera,
                onAccept = acceptCall,
                onDecline = { call ->
                    HtzkNotificationHelper.cancelCallNotification(context, call.id)
                    IncomingCallOverlayWindow.dismiss()
                    chatViewModel.declineCall(call)
                },
                onEnd = { call, dur ->
                    HtzkNotificationHelper.cancelCallNotification(context, call.id)
                    IncomingCallOverlayWindow.dismiss()
                    chatViewModel.endCall(call, dur)
                }
            )
        }
    }

    if (showComposeSheet) {
        ComposePostSheet(
            editingPost = editingPost,
            isBusy = isBusy,
            onDismiss = {
                showComposeSheet = false
                editingPost = null
            },
            onSubmit = { content, category, coverKey, mediaUrl, tags ->
                val target = editingPost
                if (target == null) {
                    viewModel.createPost(content, category, coverKey, mediaUrl, tags) {
                        showComposeSheet = false
                    }
                } else {
                    viewModel.updatePost(target.id, content, category, coverKey, mediaUrl, tags) {
                        showComposeSheet = false
                        editingPost = null
                    }
                }
            }
        )
    }
}
