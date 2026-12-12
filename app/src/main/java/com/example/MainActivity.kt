package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoMode
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.auth.GoogleAuthHelper
import com.example.data.AppThemeMode
import com.example.data.RelayRepository
import com.example.data.ThemePreferences
import com.example.model.ChatTarget
import com.example.model.UiState
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.AutomationsScreen
import com.example.ui.screens.ChatDetailScreen
import com.example.ui.screens.FirebaseSetupScreen
import com.example.ui.screens.InboxScreen
import com.example.ui.screens.LogsAndAccountScreen
import com.example.ui.screens.PlatformWebPortalScreen
import com.example.ui.screens.PlatformsScreen
import com.example.ui.screens.StartupLoadingScreen
import com.example.ui.screens.GuestModeScreen
import com.example.ui.theme.RelayPulseTheme
import com.example.viewmodel.RelayViewModel
import com.example.worker.PulseNotificationHelper
import com.example.worker.ScheduledPulseWorker
import com.google.firebase.FirebaseApp
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

const val ROUTE_INBOX = "inbox"
const val ROUTE_AUTOMATIONS = "automations"
const val ROUTE_PLATFORMS = "platforms"
const val ROUTE_LOGS = "logs"

private data class RelayDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val topLevelDestinations = listOf(
    RelayDestination(
        route = ROUTE_INBOX,
        labelRes = R.string.nav_inbox,
        selectedIcon = Icons.Rounded.Forum,
        unselectedIcon = Icons.Outlined.Forum,
        testTag = "nav_inbox",
    ),
    RelayDestination(
        route = ROUTE_AUTOMATIONS,
        labelRes = R.string.nav_automations,
        selectedIcon = Icons.Rounded.AutoMode,
        unselectedIcon = Icons.Outlined.AutoMode,
        testTag = "nav_automations",
    ),
    RelayDestination(
        route = ROUTE_PLATFORMS,
        labelRes = R.string.nav_platforms,
        selectedIcon = Icons.Rounded.Hub,
        unselectedIcon = Icons.Outlined.Hub,
        testTag = "nav_platforms",
    ),
    RelayDestination(
        route = ROUTE_LOGS,
        labelRes = R.string.nav_logs,
        selectedIcon = Icons.Rounded.History,
        unselectedIcon = Icons.Outlined.History,
        testTag = "nav_logs",
    ),
)

class MainActivity : ComponentActivity() {
    private var pendingAutoDispatch by mutableStateOf<Pair<String, String?>?>(null)
    private var firebaseConfigured by mutableStateOf(false)
    private var guestMode by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        firebaseConfigured = initializeFirebaseIfConfigured(this)
        PulseNotificationHelper.ensureChannel(this)
        extractDispatchExtra(intent)
        setContent {
            val appContext = applicationContext
            val scope = rememberCoroutineScope()
            val themeMode by ThemePreferences.observeThemeMode(appContext)
                .collectAsStateWithLifecycle(initialValue = AppThemeMode.DARK)

            RelayPulseTheme(themeMode = themeMode) {
                if (guestMode) {
                    GuestModeScreen(
                        onExitGuestMode = { guestMode = false },
                    )
                } else if (firebaseConfigured) {
                    RelayPulseApp(
                        themeMode = themeMode,
                        onSelectThemeMode = { mode ->
                            scope.launch { ThemePreferences.setThemeMode(appContext, mode) }
                        },
                        onCycleThemeMode = {
                            scope.launch { ThemePreferences.setThemeMode(appContext, themeMode.next()) }
                        },
                        pendingAutoDispatch = pendingAutoDispatch,
                        onConsumeAutoDispatch = { pendingAutoDispatch = null },
                        onEnterGuestMode = { guestMode = true },
                        guestMode = guestMode,
                        onExitGuestMode = { guestMode = false },
                    )
                } else {
                    FirebaseSetupScreen(
                        onContinueOffline = { guestMode = true },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        extractDispatchExtra(intent)
    }

    private fun extractDispatchExtra(intent: Intent?) {
        val chatId = intent?.getStringExtra(PulseNotificationHelper.EXTRA_AUTO_DISPATCH_CHAT_ID)
        if (!chatId.isNullOrBlank()) {
            val msg = intent.getStringExtra(PulseNotificationHelper.EXTRA_AUTO_DISPATCH_MESSAGE)
            pendingAutoDispatch = chatId to msg
        }
    }
}

internal fun initializeFirebaseIfConfigured(context: android.content.Context): Boolean {
    return try {
        val defaultAppExists = FirebaseApp.getApps(context)
            .any { it.name == FirebaseApp.DEFAULT_APP_NAME }
        defaultAppExists ||
            FirebaseApp.initializeApp(context)?.name == FirebaseApp.DEFAULT_APP_NAME
    } catch (_: IllegalStateException) {
        false
    } catch (_: Exception) {
        false
    }
}

@Composable
fun RelayPulseApp(
    themeMode: AppThemeMode,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onCycleThemeMode: () -> Unit,
    pendingAutoDispatch: Pair<String, String?>?,
    onConsumeAutoDispatch: () -> Unit,
    onEnterGuestMode: () -> Unit,
    guestMode: Boolean = false,
    onExitGuestMode: () -> Unit = {},
) {
    if (guestMode) {
        GuestModeScreen(onExitGuestMode = onExitGuestMode)
        return
    }

    val auth = Firebase.auth
    var currentUser by remember(auth) { mutableStateOf(auth.currentUser) }
    var authStateResolved by remember(auth) { mutableStateOf(false) }
    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { authState ->
            currentUser = authState.currentUser
            authStateResolved = true
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    if (!authStateResolved) {
        StartupLoadingScreen()
    } else {
        AnimatedContent(
            targetState = currentUser,
            transitionSpec = {
                (fadeIn(tween(380)) + scaleIn(initialScale = 0.96f, animationSpec = spring(stiffness = Spring.StiffnessMediumLow)))
                    .togetherWith(fadeOut(tween(240)))
            },
            label = "auth_root_transition",
        ) { user ->
            if (user == null) {
                AuthScreen(
                    themeMode = themeMode,
                    onCycleTheme = onCycleThemeMode,
                    onAuthSuccess = { currentUser = auth.currentUser },
                    onContinueAsGuest = onEnterGuestMode,
                )
            } else {
                key(user.uid) {
                    AuthenticatedRelayShell(
                        currentUser = user,
                        themeMode = themeMode,
                        onSelectThemeMode = onSelectThemeMode,
                        onCycleThemeMode = onCycleThemeMode,
                        pendingAutoDispatch = pendingAutoDispatch,
                        onConsumeAutoDispatch = onConsumeAutoDispatch,
                    )
                }
            }
        }
    }
}

private enum class ShellLayer { MAIN, DETAIL, WEB_PORTAL }

@Composable
private fun AuthenticatedRelayShell(
    currentUser: FirebaseUser,
    themeMode: AppThemeMode,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onCycleThemeMode: () -> Unit,
    pendingAutoDispatch: Pair<String, String?>?,
    onConsumeAutoDispatch: () -> Unit,
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val appContext = context.applicationContext
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: RelayViewModel = viewModel(
        key = currentUser.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                RelayViewModel(RelayRepository(db), currentUser.uid)
            }
        }
    )

    val platformsState by viewModel.platformsState.collectAsStateWithLifecycle()
    val chatsState by viewModel.chatsState.collectAsStateWithLifecycle()
    val logsState by viewModel.logsState.collectAsStateWithLifecycle()
    val isBusy by viewModel.busy.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val webPortalRequest by viewModel.webPortalRequest.collectAsStateWithLifecycle()
    val isOnline by com.example.data.NetworkMonitor.observe(appContext)
        .collectAsStateWithLifecycle(initialValue = com.example.data.NetworkMonitor.isCurrentlyOnline(appContext))

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    LaunchedEffect(isOnline) {
        if (!isOnline) {
            snackbarHostState.showSnackbar("لا يوجد اتصال بالإنترنت — سيتم استئناف العمليات عند عودة الشبكة")
        }
    }

    LaunchedEffect(chatsState) {
        val chats = (chatsState as? UiState.Success)?.data ?: return@LaunchedEffect
        if (chats.any { it.autoSendEnabled }) {
            ScheduledPulseWorker.enqueuePeriodicScheduler(appContext, currentUser.uid)
        }
    }

    LaunchedEffect(pendingAutoDispatch, chatsState) {
        val pending = pendingAutoDispatch ?: return@LaunchedEffect
        if (chatsState is UiState.Success) {
            viewModel.openWebDispatchByChatId(pending.first, pending.second)
            onConsumeAutoDispatch()
        }
    }

    var selectedChatId by remember { mutableStateOf<String?>(null) }
    val selectedChat: ChatTarget? = remember(selectedChatId, chatsState) {
        val chats = (chatsState as? UiState.Success)?.data ?: return@remember null
        chats.firstOrNull { it.id == selectedChatId }
    }

    val activeWebPortal = webPortalRequest
    val activeLayer = when {
        activeWebPortal != null -> ShellLayer.WEB_PORTAL
        selectedChat != null -> ShellLayer.DETAIL
        else -> ShellLayer.MAIN
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_INBOX

    AnimatedContent(
        targetState = activeLayer,
        transitionSpec = {
            if (targetState != ShellLayer.MAIN) {
                (slideInHorizontally(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)) { -it / 2 } +
                    scaleIn(initialScale = 0.94f) + fadeIn(tween(260)))
                    .togetherWith(fadeOut(tween(200)) + scaleOut(targetScale = 0.96f))
            } else {
                (scaleIn(initialScale = 0.95f) + fadeIn(tween(260)))
                    .togetherWith(
                        slideOutHorizontally(tween(240, easing = FastOutSlowInEasing)) { -it / 2 } + fadeOut(tween(200))
                    )
            }
        },
        label = "shell_layer_transition",
    ) { layer ->
        when (layer) {
            ShellLayer.WEB_PORTAL -> {
                if (activeWebPortal != null) {
                    PlatformWebPortalScreen(
                        platformType = activeWebPortal.platformType,
                        dispatchTarget = activeWebPortal.dispatchTarget,
                        pendingMessage = activeWebPortal.pendingMessage,
                        onBack = { viewModel.closeWebPortal() },
                        onSessionDetected = { type -> viewModel.onWebSessionDetected(type) },
                        onThreadsImported = { type, threads -> viewModel.importWebThreads(type, threads) },
                        onDispatchCompleted = { target, msg, ok, detail ->
                            viewModel.onWebDispatchCompleted(target, msg, ok, detail)
                        },
                    )
                }
            }

            ShellLayer.DETAIL -> {
                if (selectedChat != null) {
                    val logs = (logsState as? UiState.Success)?.data ?: emptyList()
                    ChatDetailScreen(
                        chat = selectedChat,
                        logs = logs,
                        isBusy = isBusy,
                        snackbarHostState = snackbarHostState,
                        onBack = { selectedChatId = null },
                        onSaveAutomation = { enabled, template, hours, type ->
                            viewModel.saveChatAutomationDetails(
                                chat = selectedChat,
                                enabled = enabled,
                                messageTemplate = template,
                                intervalHours = hours,
                                chatType = type,
                                appContext = appContext,
                            )
                        },
                        onSendNow = { msg ->
                            viewModel.sendNow(selectedChat, customMessage = msg, appContext = appContext)
                        },
                        onDeleteChat = {
                            viewModel.deleteChat(selectedChat.id)
                            selectedChatId = null
                        },
                    )
                }
            }

            ShellLayer.MAIN -> {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useRail = maxWidth >= 600.dp

                    Scaffold(
                        contentWindowInsets = WindowInsets.safeDrawing,
                        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                        bottomBar = {
                            if (!useRail) {
                                NavigationBar {
                                    topLevelDestinations.forEach { dest ->
                                        val selected = currentRoute == dest.route
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                navController.navigate(dest.route) {
                                                    popUpTo(ROUTE_INBOX) { saveState = true }
                                                    launchSingleTop = true
                                                    restoreState = true
                                                }
                                            },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                    contentDescription = stringResource(dest.labelRes),
                                                )
                                            },
                                            label = {
                                                Text(
                                                    text = stringResource(dest.labelRes),
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            },
                                            modifier = Modifier.testTag(dest.testTag),
                                        )
                                    }
                                }
                            }
                        },
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding),
                        ) {
                            if (useRail) {
                                NavigationRail {
                                    topLevelDestinations.forEach { dest ->
                                        val selected = currentRoute == dest.route
                                        NavigationRailItem(
                                            selected = selected,
                                            onClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                navController.navigate(dest.route) {
                                                    popUpTo(ROUTE_INBOX) { saveState = true }
                                                    launchSingleTop = true
                                                    restoreState = true
                                                }
                                            },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                    contentDescription = stringResource(dest.labelRes),
                                                )
                                            },
                                            label = {
                                                Text(
                                                    text = stringResource(dest.labelRes),
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            },
                                            modifier = Modifier.testTag(dest.testTag),
                                        )
                                    }
                                }
                            }

                            Box(modifier = Modifier.weight(1f)) {
                                NavHost(
                                    navController = navController,
                                    startDestination = ROUTE_INBOX,
                                    enterTransition = {
                                        slideInHorizontally(
                                            animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
                                            initialOffsetX = { it / 6 },
                                        ) + fadeIn(tween(260)) + scaleIn(initialScale = 0.97f)
                                    },
                                    exitTransition = {
                                        fadeOut(tween(180)) + scaleOut(targetScale = 0.97f)
                                    },
                                    popEnterTransition = {
                                        slideInHorizontally(
                                            animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
                                            initialOffsetX = { -it / 6 },
                                        ) + fadeIn(tween(260)) + scaleIn(initialScale = 0.97f)
                                    },
                                    popExitTransition = {
                                        fadeOut(tween(180)) + scaleOut(targetScale = 0.97f)
                                    },
                                ) {
                                    composable(ROUTE_INBOX) {
                                        InboxScreen(
                                            chatsState = chatsState,
                                            platformsState = platformsState,
                                            isBusy = isBusy,
                                            themeMode = themeMode,
                                            onCycleTheme = onCycleThemeMode,
                                            onSyncPlatforms = { viewModel.syncAllPlatforms() },
                                            onOpenChatDetail = { chat -> selectedChatId = chat.id },
                                            onToggleAuto8h = { chat, enabled ->
                                                viewModel.toggleChatAutomation(chat, enabled, appContext)
                                            },
                                            onSendNow = { chat ->
                                                viewModel.sendNow(chat, appContext = appContext)
                                            },
                                            onAddManualChat = { plat, extId, title, type, handle, template, auto8h ->
                                                viewModel.addManualChatTarget(
                                                    platform = plat,
                                                    externalChatId = extId,
                                                    title = title,
                                                    chatType = type,
                                                    handleOrSubtitle = handle,
                                                    messageTemplate = template,
                                                    autoSendEnabled = auto8h,
                                                    appContext = appContext,
                                                )
                                            },
                                            onOpenWebLogin = { platType -> viewModel.openWebLogin(platType) },
                                            onGoToPlatforms = {
                                                navController.navigate(ROUTE_PLATFORMS) {
                                                    popUpTo(ROUTE_INBOX) { saveState = true }
                                                    launchSingleTop = true
                                                }
                                            },
                                        )
                                    }

                                    composable(ROUTE_AUTOMATIONS) {
                                        AutomationsScreen(
                                            chatsState = chatsState,
                                            onOpenChatDetail = { chat -> selectedChatId = chat.id },
                                            onToggleAuto8h = { chat, enabled ->
                                                viewModel.toggleChatAutomation(chat, enabled, appContext)
                                            },
                                            onSendNow = { chat ->
                                                viewModel.sendNow(chat, appContext = appContext)
                                            },
                                            onRunAllPulsesNow = {
                                                viewModel.runAllDueOrActiveNow(appContext, forceAllActive = true)
                                            },
                                            onSetAllAutomation = { enabled ->
                                                viewModel.setAllChatAutomation(enabled, appContext)
                                            },
                                        )
                                    }

                                    composable(ROUTE_PLATFORMS) {
                                        PlatformsScreen(
                                            platformsState = platformsState,
                                            isBusy = isBusy,
                                            onOpenWebLogin = { platType -> viewModel.openWebLogin(platType) },
                                            onConnectPlatform = { type, mode, label, token, secondary ->
                                                viewModel.connectPlatform(type, mode, label, token, secondary)
                                            },
                                            onEnableAllBridges = { viewModel.enableDeviceBridgeForAllPlatforms() },
                                            onTogglePlatformActive = { plat -> viewModel.togglePlatformActive(plat) },
                                            onSetPrimaryPlatform = { id -> viewModel.setPrimaryPlatform(id) },
                                            onDeletePlatform = { id -> viewModel.deletePlatform(id) },
                                        )
                                    }

                                    composable(ROUTE_LOGS) {
                                        LogsAndAccountScreen(
                                            currentUser = currentUser,
                                            logsState = logsState,
                                            themeMode = themeMode,
                                            onSelectThemeMode = onSelectThemeMode,
                                            onSignOut = {
                                                GoogleAuthHelper.signOut(
                                                    context = context,
                                                    credentialManager = credentialManager,
                                                    scope = scope,
                                                )
                                            },
                                            onDeleteCloudData = {
                                                viewModel.deleteAllUserData()
                                            },
                                            onClearLogs = { viewModel.clearDeliveryLogs() },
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
