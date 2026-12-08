package com.example.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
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
import com.example.R
import com.example.data.KisanRepository
import com.example.data.authStateFlow
import com.example.data.signOutUser
import com.example.localization.AppLanguage
import com.example.localization.LanguageStore
import com.example.localization.LocalStrings
import com.example.localization.stringsFor
import com.example.model.FarmerChat
import com.example.model.PublicFarmer
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ChatDetailScreen
import com.example.ui.screens.ConnectScreen
import com.example.ui.screens.FarmerOnboardingScreen
import com.example.ui.screens.KisanFeedScreen
import com.example.ui.screens.MandiMapScreen
import com.example.ui.screens.ProfileScreen
import com.example.viewmodel.KisanViewModel
import com.example.viewmodel.UiEvent
import com.example.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

const val ROUTE_FEED = "feed"
const val ROUTE_CONNECT = "connect"
const val ROUTE_MANDI = "mandi"
const val ROUTE_PROFILE = "profile"

@Composable
fun KisanAppRoot(auth: FirebaseAuth = Firebase.auth) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val languageStore = remember(context) { LanguageStore(context) }
    val currentLanguage by languageStore.languageFlow.collectAsStateWithLifecycle(initialValue = AppLanguage.ENGLISH)
    val strings = remember(currentLanguage) { stringsFor(currentLanguage) }

    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

    CompositionLocalProvider(LocalStrings provides strings) {
        val user = currentUser
        if (user == null) {
            AuthScreen(
                currentLanguage = currentLanguage,
                onSelectLanguage = { lang ->
                    scope.launch { languageStore.setLanguage(lang) }
                },
                onAuthSuccess = { }
            )
        } else {
            val uid = user.uid
            key(uid) {
                val viewModel: KisanViewModel = viewModel(
                    key = uid,
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY]) {
                                "APPLICATION_KEY missing from CreationExtras"
                            }
                            val dbId = app.getString(R.string.firestore_database_id)
                            val db = FirebaseFirestore.getInstance(dbId)
                            KisanViewModel(KisanRepository(db), uid)
                        }
                    }
                )
                AuthenticatedKisanShell(
                    viewModel = viewModel,
                    initialDisplayName = user.displayName.orEmpty(),
                    currentLanguage = currentLanguage,
                    onSelectLanguage = { lang ->
                        scope.launch {
                            languageStore.setLanguage(lang)
                            viewModel.syncLanguageToProfile(lang.code)
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedKisanShell(
    viewModel: KisanViewModel,
    initialDisplayName: String,
    currentLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val strings = LocalStrings.current

    val myProfileState by viewModel.myProfileState.collectAsStateWithLifecycle()
    val isActionLoading by viewModel.isActionLoading.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var activeChat by remember { mutableStateOf<FarmerChat?>(null) }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowMessage -> snackbarHostState.showSnackbar(event.text)
                is UiEvent.OpenChat -> activeChat = event.chat
            }
        }
    }

    val onSignOut: () -> Unit = {
        activeChat = null
        signOutUser(credentialManager, scope)
    }

    when (val state = myProfileState) {
        is UiState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator()
                    Text(strings.appBrandTitle, style = MaterialTheme.typography.titleMedium)
                }
            }
        }
        is UiState.Error -> {
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(state.message, color = MaterialTheme.colorScheme.error)
            }
        }
        is UiState.Success -> {
            val profile = state.data
            if (profile == null) {
                Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { padding ->
                    Box(modifier = Modifier.padding(padding)) {
                        FarmerOnboardingScreen(
                            initialName = initialDisplayName,
                            currentLanguage = currentLanguage,
                            isLoading = isActionLoading,
                            onSelectLanguage = onSelectLanguage,
                            onSubmitProfile = { name, digits10, st, dist, vill, crops, acres, type, bio ->
                                viewModel.completeOnboarding(
                                    displayName = name,
                                    digits10 = digits10,
                                    state = st,
                                    district = dist,
                                    village = vill,
                                    crops = crops,
                                    farmSizeAcres = acres,
                                    farmingType = type,
                                    preferredLanguage = currentLanguage.code,
                                    bio = bio,
                                    duplicateMobileMessage = strings.errorMobileAlreadyRegistered,
                                    successMessage = strings.profileSavedMsg
                                )
                            },
                            onSignOut = onSignOut
                        )
                    }
                }
            } else {
                val chat = activeChat
                if (chat != null) {
                    val chatMessagesState by viewModel.chatMessagesState.collectAsStateWithLifecycle()
                    ChatDetailScreen(
                        chat = chat,
                        myProfile = profile,
                        messagesState = chatMessagesState,
                        onSendMessage = { text -> viewModel.sendChatMessage(chat, profile, text) },
                        onBack = {
                            viewModel.closeChat()
                            activeChat = null
                        }
                    )
                } else {
                    MainKisanTabsScaffold(
                        profile = profile,
                        viewModel = viewModel,
                        snackbarHostState = snackbarHostState,
                        currentLanguage = currentLanguage,
                        isActionLoading = isActionLoading,
                        onSelectLanguage = onSelectLanguage,
                        onOpenChat = { openedChat ->
                            viewModel.openExistingChat(openedChat)
                            activeChat = openedChat
                        },
                        onSignOut = onSignOut
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainKisanTabsScaffold(
    profile: PublicFarmer,
    viewModel: KisanViewModel,
    snackbarHostState: SnackbarHostState,
    currentLanguage: AppLanguage,
    isActionLoading: Boolean,
    onSelectLanguage: (AppLanguage) -> Unit,
    onOpenChat: (FarmerChat) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_FEED
    var showComposePostSheet by remember { mutableStateOf(false) }

    val postsState by viewModel.postsState.collectAsStateWithLifecycle()
    val likedPostIds by viewModel.likedPostIds.collectAsStateWithLifecycle()
    val selectedPostForComments by viewModel.selectedPostForComments.collectAsStateWithLifecycle()
    val commentsState by viewModel.commentsState.collectAsStateWithLifecycle()
    val chatsState by viewModel.chatsState.collectAsStateWithLifecycle()
    val farmersState by viewModel.farmersState.collectAsStateWithLifecycle()
    val mandiRatesState by viewModel.mandiRatesState.collectAsStateWithLifecycle()
    val myPrivateState by viewModel.myPrivateState.collectAsStateWithLifecycle()

    val navItems = listOf(
        Triple(ROUTE_FEED, strings.navFeed, Pair(Icons.Filled.Home, Icons.Outlined.Home)),
        Triple(ROUTE_CONNECT, strings.navConnect, Pair(Icons.AutoMirrored.Filled.Chat, Icons.AutoMirrored.Outlined.Chat)),
        Triple(ROUTE_MANDI, strings.navMandi, Pair(Icons.Filled.Storefront, Icons.Outlined.Storefront)),
        Triple(ROUTE_PROFILE, strings.navProfile, Pair(Icons.Filled.Person, Icons.Outlined.Person))
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = strings.appBrandTitle,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = androidx.compose.foundation.shape.RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = currentLanguage.shortBadge,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                )
            },
            floatingActionButton = {
                if (currentRoute == ROUTE_FEED) {
                    FloatingActionButton(
                        onClick = { showComposePostSheet = true },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("fab_new_post")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = strings.newPostTitle
                        )
                    }
                }
            },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(windowInsets = WindowInsets.navigationBars) {
                        navItems.forEach { (route, label, icons) ->
                            val selected = currentRoute == route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    if (currentRoute != route) {
                                        navController.navigate(route) {
                                            popUpTo(ROUTE_FEED) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) icons.first else icons.second,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag("nav_$route")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        navItems.forEach { (route, label, icons) ->
                            val selected = currentRoute == route
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    if (currentRoute != route) {
                                        navController.navigate(route) {
                                            popUpTo(ROUTE_FEED) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) icons.first else icons.second,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag("rail_$route")
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_FEED,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(ROUTE_FEED) {
                        KisanFeedScreen(
                            myProfile = profile,
                            postsState = postsState,
                            likedPostIds = likedPostIds,
                            selectedPostForComments = selectedPostForComments,
                            commentsState = commentsState,
                            isActionLoading = isActionLoading,
                            showComposeSheet = showComposePostSheet,
                            onOpenCompose = { showComposePostSheet = true },
                            onDismissCompose = { showComposePostSheet = false },
                            onCreatePost = { category, cropTag, content, uri ->
                                viewModel.createPost(
                                    context = context,
                                    authorProfile = profile,
                                    category = category,
                                    cropTag = cropTag,
                                    content = content,
                                    pickedImageUri = uri,
                                    successMessage = strings.postPublishedMsg,
                                    onComplete = { showComposePostSheet = false }
                                )
                            },
                            onToggleLike = { postId -> viewModel.toggleLike(postId) },
                            onCheckLiked = { postId -> viewModel.checkPostLiked(postId) },
                            onOpenComments = { post -> viewModel.openComments(post) },
                            onCloseComments = { viewModel.closeComments() },
                            onAddComment = { postId, text -> viewModel.addComment(postId, profile, text) },
                            onDeletePost = { postId -> viewModel.deletePost(postId) }
                        )
                    }
                    composable(ROUTE_CONNECT) {
                        ConnectScreen(
                            myProfile = profile,
                            chatsState = chatsState,
                            farmersState = farmersState,
                            onOpenChat = onOpenChat,
                            onStartChatWithFarmer = { peer ->
                                viewModel.startChatWithFarmer(profile, peer)
                            }
                        )
                    }
                    composable(ROUTE_MANDI) {
                        MandiMapScreen(
                            myProfile = profile,
                            mandiRatesState = mandiRatesState,
                            isActionLoading = isActionLoading,
                            onReportMandiRate = { crop, mandi, st, dist, minP, modalP, maxP, lat, lon, onDone ->
                                viewModel.reportMandiRate(
                                    cropName = crop,
                                    mandiName = mandi,
                                    state = st,
                                    district = dist,
                                    minPrice = minP,
                                    modalPrice = modalP,
                                    maxPrice = maxP,
                                    latitude = lat,
                                    longitude = lon,
                                    successMessage = strings.mandiRateSavedMsg,
                                    onComplete = onDone
                                )
                            }
                        )
                    }
                    composable(ROUTE_PROFILE) {
                        ProfileScreen(
                            myProfile = profile,
                            myPrivateState = myPrivateState,
                            postsState = postsState,
                            currentLanguage = currentLanguage,
                            isActionLoading = isActionLoading,
                            onSelectLanguage = onSelectLanguage,
                            onUpdateProfile = { name, st, dist, vill, crops, size, type, bio, onDone ->
                                viewModel.updateProfile(
                                    displayName = name,
                                    state = st,
                                    district = dist,
                                    village = vill,
                                    crops = crops,
                                    farmSizeAcres = size,
                                    farmingType = type,
                                    preferredLanguage = currentLanguage.code,
                                    bio = bio,
                                    successMessage = strings.profileSavedMsg,
                                    onComplete = onDone
                                )
                            },
                            onDeletePost = { postId -> viewModel.deletePost(postId) },
                            onSignOut = onSignOut
                        )
                    }
                }
            }
        }
    }
}
