package com.example

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.ai.GeminiService
import com.example.data.export.ProjectFileStorage
import com.example.data.firebase.AstroCloudRepository
import com.example.data.firebase.AstroDataSource
import com.example.data.firebase.signOut
import com.example.data.local.AstroDatabase
import com.example.data.local.AstroLocalRepository
import com.example.data.local.SecureKeyStore
import com.example.data.model.AccentColorOption
import com.example.data.model.AppThemePreset
import com.example.data.model.Conversation
import com.example.data.model.ConversationMode
import com.example.data.model.StudioProject
import com.example.data.model.ThemeMode
import com.example.ui.components.AstroBrandMark
import com.example.ui.i18n.ArabicStrings
import com.example.ui.i18n.EnglishStrings
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.CodeEditorScreen
import com.example.ui.screens.NameOnboardingScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.screens.WebPreviewScreen
import com.example.ui.theme.AstroAITheme
import com.example.ui.theme.AstroDisplayFamily
import com.example.ui.viewmodel.AstroViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch
import java.util.Locale

private sealed interface StudioOverlay {
    data object None : StudioOverlay
    data class Preview(val project: StudioProject) : StudioOverlay
    data class Editor(val project: StudioProject) : StudioOverlay
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Required: Configure Firebase App Check with launch intent before any UI or Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            AstroAIRoot()
        }
    }
}

@Composable
private fun AstroAIRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val sessionPrefs = remember(context) {
        context.getSharedPreferences("astroai_session_prefs", Context.MODE_PRIVATE)
    }
    var isGuestMode by remember {
        mutableStateOf(sessionPrefs.getBoolean("is_guest_mode", false))
    }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            if (auth.currentUser != null && isGuestMode) {
                sessionPrefs.edit().putBoolean("is_guest_mode", false).apply()
                isGuestMode = false
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val systemIsArabic = remember {
        Locale.getDefault().language.equals("ar", ignoreCase = true)
    }

    if (currentUser == null && !isGuestMode) {
        val strings = if (systemIsArabic) ArabicStrings else EnglishStrings
        CompositionLocalProvider(LocalAppStrings provides strings) {
            AstroAITheme(
                themeMode = ThemeMode.DARK,
                accentColor = AccentColorOption.MONOCHROME,
                preset = AppThemePreset.OBSIDIAN,
                isRtl = strings.isArabic
            ) {
                AuthScreen(
                    onAuthSuccess = {
                        sessionPrefs.edit().putBoolean("is_guest_mode", false).apply()
                        isGuestMode = false
                        currentUser = Firebase.auth.currentUser
                    },
                    onContinueAsGuest = {
                        sessionPrefs.edit().putBoolean("is_guest_mode", true).apply()
                        isGuestMode = true
                    }
                )
            }
        }
    } else {
        val activeGuest = currentUser == null && isGuestMode
        val uid = currentUser?.uid ?: "guest_local"
        val userEmail = currentUser?.email
        val userDisplayName = currentUser?.displayName

        key(uid) {
            val db = remember(context) { AstroDatabase.getInstance(context) }
            val cacheDao = remember(db) { db.astroCacheDao() }
            val secureKeyStore = remember(context) { SecureKeyStore(context) }
            val geminiService = remember(secureKeyStore) { GeminiService(secureKeyStore) }
            val projectStorage = remember(context) { ProjectFileStorage(context) }
            val dataSource: AstroDataSource = remember(uid, activeGuest, context, cacheDao) {
                if (activeGuest) AstroLocalRepository(uid, cacheDao)
                else AstroCloudRepository(context, cacheDao)
            }

            val vm: AstroViewModel = viewModel(
                key = uid,
                factory = AstroViewModel.provideFactory(
                    userId = uid,
                    appContext = context,
                    repository = dataSource,
                    cacheDao = cacheDao,
                    secureKeyStore = secureKeyStore,
                    geminiService = geminiService,
                    projectFileStorage = projectStorage,
                    isGuestMode = activeGuest
                )
            )

            AstroAppShell(
                viewModel = vm,
                userEmail = userEmail,
                userDisplayName = userDisplayName,
                systemIsArabic = systemIsArabic,
                isGuestMode = activeGuest,
                onGuestSignInSuccess = {
                    sessionPrefs.edit().putBoolean("is_guest_mode", false).apply()
                    isGuestMode = false
                    currentUser = Firebase.auth.currentUser
                },
                onAccountSwitched = {
                    sessionPrefs.edit().putBoolean("is_guest_mode", false).apply()
                    isGuestMode = false
                    currentUser = Firebase.auth.currentUser
                },
                onSwitchToGuestMode = {
                    sessionPrefs.edit().putBoolean("is_guest_mode", true).apply()
                    isGuestMode = true
                    signOut(credentialManager, scope) {
                        currentUser = null
                    }
                },
                onSignOut = {
                    if (activeGuest) {
                        sessionPrefs.edit().putBoolean("is_guest_mode", false).apply()
                        isGuestMode = false
                    } else {
                        signOut(credentialManager, scope) {
                            currentUser = null
                        }
                    }
                }
            )
        }
    }
}

@Composable
private fun AstroAppShell(
    viewModel: AstroViewModel,
    userEmail: String?,
    userDisplayName: String?,
    systemIsArabic: Boolean,
    isGuestMode: Boolean,
    onGuestSignInSuccess: () -> Unit,
    onAccountSwitched: () -> Unit,
    onSwitchToGuestMode: () -> Unit,
    onSignOut: () -> Unit
) {
    val profile by viewModel.userProfile.collectAsStateWithLifecycle()
    val profileLoaded by viewModel.profileLoaded.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val errorBanner by viewModel.errorBanner.collectAsStateWithLifecycle()

    val isArabic = when (profile?.languageCode) {
        "ar" -> true
        "en" -> false
        else -> systemIsArabic
    }
    val strings = if (isArabic) ArabicStrings else EnglishStrings

    val themeMode = profile?.theme ?: ThemeMode.DARK
    val accent = profile?.accent ?: AccentColorOption.MONOCHROME
    val preset = profile?.preset ?: AppThemePreset.OBSIDIAN

    CompositionLocalProvider(LocalAppStrings provides strings) {
        AstroAITheme(
            themeMode = themeMode,
            accentColor = accent,
            preset = preset,
            isRtl = isArabic
        ) {
            if (!profileLoaded) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            AstroBrandMark(tint = MaterialTheme.colorScheme.onBackground, size = 40.dp)
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                        }
                    }
                }
                return@AstroAITheme
            }

            if (profile != null && profile?.hasCompletedOnboarding == false) {
                NameOnboardingScreen(
                    onContinue = { name -> viewModel.savePreferredName(name, markOnboarded = true) },
                    onSkip = { viewModel.skipOnboarding() }
                )
                return@AstroAITheme
            }

            var selectedNavTab by remember { mutableIntStateOf(0) } // 0=Workspace, 1=Settings
            var studioOverlay by remember { mutableStateOf<StudioOverlay>(StudioOverlay.None) }
            val pagerState = rememberPagerState(initialPage = 0, pageCount = { 2 })
            val coroutineScope = rememberCoroutineScope()
            val snackbarHostState = remember { SnackbarHostState() }
            val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

            val chatConversations by viewModel.chatConversations.collectAsStateWithLifecycle()
            val studioConversations by viewModel.studioConversations.collectAsStateWithLifecycle()
            val activeChatConvId by viewModel.activeChatConversationId.collectAsStateWithLifecycle()
            val activeStudioConvId by viewModel.activeStudioConversationId.collectAsStateWithLifecycle()
            val projects by viewModel.projects.collectAsStateWithLifecycle()

            LaunchedEffect(statusBanner) {
                statusBanner?.let { msg ->
                    snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
                    viewModel.clearBanners()
                }
            }
            LaunchedEffect(errorBanner) {
                errorBanner?.let { msg ->
                    snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Long)
                    viewModel.clearBanners()
                }
            }

            when (val overlay = studioOverlay) {
                is StudioOverlay.Preview -> {
                    WebPreviewScreen(
                        project = overlay.project,
                        viewModel = viewModel,
                        onBack = { studioOverlay = StudioOverlay.None },
                        onOpenCodeEditor = { studioOverlay = StudioOverlay.Editor(overlay.project) },
                        onExport = {
                            viewModel.exportProjectZip(overlay.project, isArabic)
                        }
                    )
                }
                is StudioOverlay.Editor -> {
                    CodeEditorScreen(
                        project = overlay.project,
                        viewModel = viewModel,
                        onBack = { studioOverlay = StudioOverlay.None },
                        onRunPreview = { studioOverlay = StudioOverlay.Preview(overlay.project) }
                    )
                }
                StudioOverlay.None -> {
                    val isImeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0

                    ModalNavigationDrawer(
                        drawerState = drawerState,
                        gesturesEnabled = !isImeVisible,
                        drawerContent = {
                            HistoryDrawerContent(
                                chatConversations = chatConversations,
                                studioConversations = studioConversations,
                                projects = projects,
                                activeChatId = activeChatConvId,
                                activeStudioId = activeStudioConvId,
                                onNewChat = {
                                    viewModel.startNewChat()
                                    selectedNavTab = 0
                                    coroutineScope.launch {
                                        pagerState.animateScrollToPage(0)
                                        drawerState.close()
                                    }
                                },
                                onSelectChat = { conv ->
                                    viewModel.selectChatConversation(conv.id)
                                    selectedNavTab = 0
                                    coroutineScope.launch {
                                        pagerState.animateScrollToPage(0)
                                        drawerState.close()
                                    }
                                },
                                onDeleteChat = { conv ->
                                    viewModel.deleteConversation(conv.id, ConversationMode.CHAT)
                                },
                                onNewStudio = {
                                    viewModel.startNewStudioProject()
                                    selectedNavTab = 0
                                    coroutineScope.launch {
                                        pagerState.animateScrollToPage(1)
                                        drawerState.close()
                                    }
                                },
                                onSelectStudio = { conv ->
                                    val linked = projects.firstOrNull {
                                        it.id == conv.projectId || it.conversationId == conv.id
                                    }
                                    viewModel.selectStudioConversation(conv.id, linked?.id)
                                    selectedNavTab = 0
                                    coroutineScope.launch {
                                        pagerState.animateScrollToPage(1)
                                        drawerState.close()
                                    }
                                },
                                onDeleteStudio = { conv ->
                                    viewModel.deleteConversation(conv.id, ConversationMode.STUDIO)
                                }
                            )
                        }
                    ) {
                        Scaffold(
                            contentWindowInsets = WindowInsets(0, 0, 0, 0),
                            snackbarHost = {
                                SnackbarHost(
                                    hostState = snackbarHostState,
                                    modifier = Modifier.imePadding()
                                )
                            },
                            topBar = {
                                if (selectedNavTab == 0) {
                                    TopModeSwitcherHeader(
                                        currentPage = pagerState.currentPage,
                                        chatLabel = strings.modeChat,
                                        studioLabel = strings.modeStudio,
                                        onOpenHistoryDrawer = {
                                            coroutineScope.launch { drawerState.open() }
                                        },
                                        onSelectPage = { page ->
                                            coroutineScope.launch { pagerState.animateScrollToPage(page) }
                                        }
                                    )
                                } else {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surface,
                                        modifier = Modifier.fillMaxWidth().statusBarsPadding()
                                    ) {
                                        Spacer(Modifier.height(8.dp))
                                    }
                                }
                            },
                            bottomBar = {
                                if (!isImeVisible) {
                                    NavigationBar(
                                        containerColor = MaterialTheme.colorScheme.surface,
                                        tonalElevation = 0.dp
                                    ) {
                                        NavigationBarItem(
                                            selected = selectedNavTab == 0,
                                            onClick = { selectedNavTab = 0 },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selectedNavTab == 0) Icons.Filled.AutoAwesome else Icons.Outlined.AutoAwesome,
                                                    contentDescription = strings.appName
                                                )
                                            },
                                            label = { Text(if (pagerState.currentPage == 0) strings.modeChat else "Studio") },
                                            modifier = Modifier.testTag("nav_workspace")
                                        )
                                        NavigationBarItem(
                                            selected = selectedNavTab == 1,
                                            onClick = { selectedNavTab = 1 },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selectedNavTab == 1) Icons.Filled.Settings else Icons.Outlined.Settings,
                                                    contentDescription = strings.tabSettings
                                                )
                                            },
                                            label = { Text(strings.tabSettings) },
                                            modifier = Modifier.testTag("nav_settings")
                                        )
                                    }
                                }
                            }
                        ) { innerPadding ->
                            val contentModifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                                .consumeWindowInsets(innerPadding)
                                .imePadding()

                            when (selectedNavTab) {
                                0 -> {
                                    // Swipeable top switcher between Chat and HTML Studio
                                    HorizontalPager(
                                        state = pagerState,
                                        modifier = contentModifier
                                    ) { page ->
                                        if (page == 0) {
                                            ChatScreen(viewModel = viewModel)
                                        } else {
                                            StudioScreen(
                                                viewModel = viewModel,
                                                onOpenPreview = { proj ->
                                                    viewModel.selectProject(proj)
                                                    studioOverlay = StudioOverlay.Preview(proj)
                                                },
                                                onOpenCodeEditor = { proj ->
                                                    viewModel.selectProject(proj)
                                                    studioOverlay = StudioOverlay.Editor(proj)
                                                }
                                            )
                                        }
                                    }
                                }
                                1 -> SettingsScreen(
                                    userEmail = userEmail,
                                    userDisplayName = userDisplayName,
                                    viewModel = viewModel,
                                    onSignOut = onSignOut,
                                    isGuestMode = isGuestMode,
                                    onGuestSignInSuccess = onGuestSignInSuccess,
                                    onAccountSwitched = onAccountSwitched,
                                    onSwitchToGuestMode = onSwitchToGuestMode,
                                    modifier = contentModifier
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
private fun HistoryDrawerContent(
    chatConversations: List<Conversation>,
    studioConversations: List<Conversation>,
    projects: List<StudioProject>,
    activeChatId: String?,
    activeStudioId: String?,
    onNewChat: () -> Unit,
    onSelectChat: (Conversation) -> Unit,
    onDeleteChat: (Conversation) -> Unit,
    onNewStudio: () -> Unit,
    onSelectStudio: (Conversation) -> Unit,
    onDeleteStudio: (Conversation) -> Unit
) {
    val strings = LocalAppStrings.current
    ModalDrawerSheet(
        modifier = Modifier.widthIn(max = 320.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AstroBrandMark(tint = MaterialTheme.colorScheme.onSurface, size = 26.dp)
                    Text(
                        text = "AstroAI",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = AstroDisplayFamily,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
                IconButton(
                    onClick = onNewChat,
                    modifier = Modifier.testTag("drawer_new_chat_button")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = strings.newChat)
                }
            }

            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(8.dp))

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Section 1: Chat History
                item(key = "header_chat") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Outlined.ChatBubbleOutline,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = strings.chatHistorySection,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        TextButton(onClick = onNewChat) {
                            Text(strings.newChat, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                if (chatConversations.isEmpty()) {
                    item(key = "empty_chat") {
                        Text(
                            text = strings.noChatsYet,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)
                        )
                    }
                } else {
                    items(chatConversations, key = { "chat_${it.id}" }) { conv ->
                        DrawerHistoryRow(
                            title = conv.title,
                            subtitle = null,
                            selected = conv.id == activeChatId,
                            onSelect = { onSelectChat(conv) },
                            onDelete = { onDeleteChat(conv) },
                            deleteLabel = strings.delete
                        )
                    }
                }

                item(key = "divider_mid") {
                    Spacer(Modifier.height(8.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(8.dp))
                }

                // Section 2: HTML Studio History
                item(key = "header_studio") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Outlined.Code,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = strings.studioHistorySection,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        TextButton(onClick = onNewStudio) {
                            Text(strings.newProject, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                if (studioConversations.isEmpty()) {
                    item(key = "empty_studio") {
                        Text(
                            text = strings.noStudioHistoryYet,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)
                        )
                    }
                } else {
                    items(studioConversations, key = { "studio_${it.id}" }) { conv ->
                        val linked = projects.firstOrNull {
                            it.id == conv.projectId || it.conversationId == conv.id
                        }
                        DrawerHistoryRow(
                            title = linked?.name ?: conv.title,
                            subtitle = linked?.let { "v${it.currentVersion}" },
                            selected = conv.id == activeStudioId,
                            onSelect = { onSelectStudio(conv) },
                            onDelete = { onDeleteStudio(conv) },
                            deleteLabel = strings.delete
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerHistoryRow(
    title: String,
    subtitle: String?,
    selected: Boolean,
    onSelect: () -> Unit,
    onDelete: () -> Unit,
    deleteLabel: String
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                RoundedCornerShape(10.dp)
            )
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onSelect),
        color = if (selected) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 4.dp, bottom = 4.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = deleteLabel,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun TopModeSwitcherHeader(
    currentPage: Int,
    chatLabel: String,
    studioLabel: String,
    onOpenHistoryDrawer: () -> Unit,
    onSelectPage: (Int) -> Unit
) {
    val strings = LocalAppStrings.current
    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                // 3-dots history drawer button at top-start (top-right in Arabic RTL)
                IconButton(
                    onClick = onOpenHistoryDrawer,
                    modifier = Modifier.testTag("top_history_drawer_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MoreVert,
                        contentDescription = strings.historyTitle,
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                AstroBrandMark(tint = MaterialTheme.colorScheme.onSurface, size = 22.dp)
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "AstroAI",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = AstroDisplayFamily,
                        fontWeight = FontWeight.Bold
                    )
                )
            }

            Spacer(Modifier.width(10.dp))

            // Segmented draggable mode switcher pill
            Row(
                modifier = Modifier
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                ModePill(
                    label = chatLabel,
                    selected = currentPage == 0,
                    onClick = { onSelectPage(0) },
                    testTag = "top_switch_chat"
                )
                ModePill(
                    label = studioLabel,
                    selected = currentPage == 1,
                    onClick = { onSelectPage(1) },
                    testTag = "top_switch_studio"
                )
            }
        }
    }
}

@Composable
private fun ModePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(9.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}
