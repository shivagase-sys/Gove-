package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.MonetizationOn
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Videocam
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.GeminiAiRepository
import com.example.data.MilapRepository
import com.example.data.authStateFlow
import com.example.data.signOut
import com.example.ui.AuthScreen
import com.example.ui.HomeLoungeScreen
import com.example.ui.LiveVideoChatScreen
import com.example.ui.ProfileSettingsScreen
import com.example.ui.SafetyCenterScreen
import com.example.ui.WalletStoreScreen
import com.example.ui.theme.LoungeSurface
import com.example.ui.theme.MilapLiveTheme
import com.example.util.AppLanguage
import com.example.util.configureAppCheck
import com.example.util.localizedStrings
import com.example.viewmodel.MilapViewModel
import com.example.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class MainTab(
    val routeId: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    LOUNGE("lounge", Icons.Rounded.Videocam, Icons.Outlined.Videocam),
    WALLET("wallet", Icons.Rounded.MonetizationOn, Icons.Outlined.MonetizationOn),
    SAFETY("safety", Icons.Rounded.Shield, Icons.Outlined.Shield),
    PROFILE("profile", Icons.Rounded.AccountCircle, Icons.Outlined.AccountCircle)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            MilapLiveTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MilapAppRoot()
                }
            }
        }
    }
}

@Composable
private fun MilapAppRoot() {
    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            MilapAuthenticatedShell(user = user)
        }
    }
}

@Composable
private fun MilapAuthenticatedShell(user: FirebaseUser) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: MilapViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                MilapViewModel(
                    repository = MilapRepository(db),
                    aiRepository = GeminiAiRepository(),
                    currentUserId = user.uid,
                    initialDisplayName = user.displayName ?: "Milap Friend",
                    initialPhotoUrl = user.photoUrl?.toString()
                )
            }
        }
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val transactionsState by viewModel.transactionsState.collectAsStateWithLifecycle()
    val blockedUsersState by viewModel.blockedUsersState.collectAsStateWithLifecycle()
    val safetyReportsState by viewModel.safetyReportsState.collectAsStateWithLifecycle()
    val matchHistoryState by viewModel.matchHistoryState.collectAsStateWithLifecycle()
    val activeRoomId by viewModel.activeRoomId.collectAsStateWithLifecycle()
    val activeRoomState by viewModel.activeRoomState.collectAsStateWithLifecycle()
    val activeMessagesState by viewModel.activeMessagesState.collectAsStateWithLifecycle()
    val callControls by viewModel.callControls.collectAsStateWithLifecycle()
    val giftBursts by viewModel.giftBursts.collectAsStateWithLifecycle()
    val isMatching by viewModel.isMatching.collectAsStateWithLifecycle()
    val isWalletBusy by viewModel.isWalletBusy.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    var selectedTab by rememberSaveable { mutableStateOf(MainTab.LOUNGE) }
    var inCallScreen by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(activeRoomId) {
        if (activeRoomId == null && inCallScreen) {
            inCallScreen = false
        }
    }

    val profile = (profileState as? UiState.Success)?.data
    val lang = AppLanguage.fromCode(profile?.preferredLanguage)
    val copy = localizedStrings(lang)

    fun tabLabel(tab: MainTab): String = when (tab) {
        MainTab.LOUNGE -> copy.navLounge
        MainTab.WALLET -> copy.navWallet
        MainTab.SAFETY -> copy.navSafety
        MainTab.PROFILE -> copy.navProfile
    }

    if (inCallScreen && activeRoomId != null) {
        Box(modifier = Modifier.fillMaxSize()) {
            LiveVideoChatScreen(
                currentUserId = user.uid,
                profile = profile,
                roomState = activeRoomState,
                messagesState = activeMessagesState,
                callControls = callControls,
                giftBursts = giftBursts,
                onToggleCameraFacing = viewModel::toggleCameraFacing,
                onToggleMic = viewModel::toggleMic,
                onToggleCameraEnabled = viewModel::toggleCameraEnabled,
                onToggleVoiceOnly = viewModel::toggleVoiceOnlyMode,
                onSelectFilter = viewModel::selectBeautyFilter,
                onSendChatText = viewModel::sendChatText,
                onSendGift = viewModel::sendGift,
                onSendSticker = viewModel::sendSticker,
                onTranslateMessage = viewModel::translateRoomMessage,
                onFetchIcebreaker = viewModel::fetchIcebreaker,
                onNotifyGiftMessages = viewModel::notifyIncomingGiftIfNew,
                onNextMatch = {
                    viewModel.endActiveCall {
                        viewModel.startRandomMatch { inCallScreen = true }
                    }
                },
                onEndCall = {
                    viewModel.endActiveCall {
                        inCallScreen = false
                    }
                },
                onReportAndBlock = { reason, details ->
                    viewModel.reportAndBlockActivePartner(reason, details) {
                        inCallScreen = false
                        selectedTab = MainTab.SAFETY
                    }
                },
                onOpenCoinStore = {
                    inCallScreen = false
                    selectedTab = MainTab.WALLET
                }
            )
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 68.dp, start = 16.dp, end = 16.dp)
            )
        }
    } else {
        if (selectedTab != MainTab.LOUNGE) {
            BackHandler {
                selectedTab = MainTab.LOUNGE
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!useNavRail) {
                        NavigationBar(
                            containerColor = LoungeSurface,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            MainTab.entries.forEach { tab ->
                                val isSelected = tab == selectedTab
                                NavigationBarItem(
                                    selected = isSelected,
                                    onClick = { selectedTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tabLabel(tab)
                                        )
                                    },
                                    label = { Text(tabLabel(tab)) },
                                    modifier = Modifier.testTag("nav_${tab.routeId}")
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
                        NavigationRail(containerColor = LoungeSurface) {
                            MainTab.entries.forEach { tab ->
                                val isSelected = tab == selectedTab
                                NavigationRailItem(
                                    selected = isSelected,
                                    onClick = { selectedTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tabLabel(tab)
                                        )
                                    },
                                    label = { Text(tabLabel(tab)) },
                                    modifier = Modifier.testTag("nav_${tab.routeId}")
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        when (selectedTab) {
                            MainTab.LOUNGE -> HomeLoungeScreen(
                                profileState = profileState,
                                matchHistoryState = matchHistoryState,
                                selectedFilter = callControls.activeFilter,
                                isMatching = isMatching,
                                onLanguageChange = viewModel::switchLanguage,
                                onSelectFilter = viewModel::selectBeautyFilter,
                                onStartRandomMatch = {
                                    viewModel.startRandomMatch {
                                        inCallScreen = true
                                    }
                                },
                                onStartAiLounge = {
                                    viewModel.startAiLounge {
                                        inCallScreen = true
                                    }
                                },
                                onOpenRoom = { roomId ->
                                    viewModel.openExistingRoom(roomId)
                                    inCallScreen = true
                                },
                                onOpenWallet = { selectedTab = MainTab.WALLET },
                                onClaimDailyBonus = viewModel::claimDailyBonus,
                                onClaimSafetyPledge = viewModel::confirm18PlusAndClaimPledge
                            )

                            MainTab.WALLET -> WalletStoreScreen(
                                profileState = profileState,
                                transactionsState = transactionsState,
                                isWalletBusy = isWalletBusy,
                                onClaimDailyBonus = viewModel::claimDailyBonus,
                                onClaimSafetyPledge = viewModel::confirm18PlusAndClaimPledge,
                                onClaimIcebreakerReward = viewModel::claimIcebreakerEarnReward,
                                onPurchasePack = viewModel::purchaseDemoCoinPack
                            )

                            MainTab.SAFETY -> SafetyCenterScreen(
                                blockedUsersState = blockedUsersState,
                                safetyReportsState = safetyReportsState,
                                onUnblockUser = viewModel::unblockUser
                            )

                            MainTab.PROFILE -> ProfileSettingsScreen(
                                profileState = profileState,
                                onSaveProfile = viewModel::saveProfile,
                                onSignOut = {
                                    signOut(credentialManager, scope)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
