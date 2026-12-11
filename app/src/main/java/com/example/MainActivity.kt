package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOutUser
import com.example.data.ads.RewardedAdManager
import com.example.data.model.AppSettings
import com.example.data.model.DEFAULT_UNITY_GAME_ID
import com.example.data.model.UiState
import com.example.data.repository.AdminRepository
import com.example.data.repository.MaxTaskRepository
import com.example.ui.components.GlassBottomNavigationBar
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassPrimaryButton
import com.example.ui.components.GlassSecondaryButton
import com.example.ui.components.GlassWaterBackground
import com.example.ui.components.NavItem
import com.example.ui.components.OfflineStatusBanner
import com.example.ui.components.rememberIsOnline
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.AdminGateScreen
import com.example.ui.screens.AdsScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.GlassSplashScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.TasksScreen
import com.example.ui.screens.WalletScreen
import com.example.ui.theme.MaxTaskTheme
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SkyBlueSoft
import com.example.ui.theme.TelegramBlue
import com.example.ui.theme.ThemePreferenceStore
import com.example.viewmodel.AdminSessionState
import com.example.viewmodel.AdminViewModel
import com.example.viewmodel.MaxTaskViewModel
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private const val TAG_MAIN = "MaxTaskMain"
private const val FALLBACK_FIRESTORE_DATABASE_ID =
    "ai-studio-android-maxtask-adaa1981-407d-43dd-ac28-9966703ed916"

private fun safeGetFirestore(context: android.content.Context): FirebaseFirestore? {
    val appContext = context.applicationContext
    try {
        if (FirebaseApp.getApps(appContext).isEmpty()) {
            FirebaseApp.initializeApp(appContext)
        }
    } catch (t: Throwable) {
        Log.e(TAG_MAIN, "FirebaseApp initialization warning", t)
    }
    val databaseId = try {
        appContext.getString(R.string.firestore_database_id).trim()
            .ifBlank { FALLBACK_FIRESTORE_DATABASE_ID }
    } catch (t: Throwable) {
        Log.e(TAG_MAIN, "Failed to read firestore_database_id string resource", t)
        FALLBACK_FIRESTORE_DATABASE_ID
    }
    return try {
        FirebaseFirestore.getInstance(databaseId)
    } catch (primaryError: Throwable) {
        Log.e(TAG_MAIN, "FirebaseFirestore.getInstance($databaseId) failed: ${primaryError.message}", primaryError)
        try {
            val app = FirebaseApp.getInstance()
            FirebaseFirestore.getInstance(app, databaseId)
        } catch (secondaryError: Throwable) {
            Log.e(TAG_MAIN, "Secondary Firestore init failed for $databaseId", secondaryError)
            Handler(Looper.getMainLooper()).post {
                Toast.makeText(
                    appContext,
                    "Firestore startup error: ${secondaryError.localizedMessage ?: primaryError.localizedMessage ?: "unable to initialize database"}",
                    Toast.LENGTH_LONG
                ).show()
            }
            null
        }
    }
}

class MainActivity : ComponentActivity() {
    private val adManager by lazy { RewardedAdManager() }

    private fun applyEdgeToEdgeStyle(darkMode: Boolean) {
        if (darkMode) {
            enableEdgeToEdge(
                statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
                navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
            )
        } else {
            enableEdgeToEdge(
                statusBarStyle = SystemBarStyle.light(
                    AndroidColor.TRANSPARENT,
                    AndroidColor.TRANSPARENT
                ),
                navigationBarStyle = SystemBarStyle.light(
                    AndroidColor.TRANSPARENT,
                    AndroidColor.TRANSPARENT
                )
            )
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Safe startup initialization so Firebase is always initialized before setContent
        try {
            val initializedApp = if (FirebaseApp.getApps(this).isEmpty()) {
                FirebaseApp.initializeApp(this)
            } else {
                FirebaseApp.getInstance()
            }
            if (initializedApp == null && FirebaseApp.getApps(this).isEmpty()) {
                Log.e(
                    TAG_MAIN,
                    "FirebaseApp.initializeApp(this) returned null — google-services.json resources are missing from this APK."
                )
                Toast.makeText(
                    this,
                    "Firebase not initialized: ensure app/google-services.json is present when building the APK.",
                    Toast.LENGTH_LONG
                ).show()
            }
        } catch (t: Throwable) {
            Log.e(TAG_MAIN, "FirebaseApp.initializeApp failed on startup", t)
            Toast.makeText(
                this,
                "Firebase startup warning: ${t.localizedMessage ?: "check app/google-services.json"}",
                Toast.LENGTH_LONG
            ).show()
        }

        // Unity Ads is initialized once live Firestore app_settings resolves (or falls back to
        // defaults "800523393" / adTestMode = false) so SDK init never races with cloud settings.

        val initialDarkMode = ThemePreferenceStore.isDarkModeEnabled(this)
        applyEdgeToEdgeStyle(initialDarkMode)

        setContent {
            var isDarkMode by rememberSaveable { mutableStateOf(initialDarkMode) }
            LaunchedEffect(isDarkMode) {
                applyEdgeToEdgeStyle(isDarkMode)
            }
            MaxTaskTheme(darkTheme = isDarkMode) {
                MaxTaskAppRoot(
                    adManager = adManager,
                    isDarkMode = isDarkMode,
                    onToggleDarkMode = { enabled ->
                        isDarkMode = enabled
                        ThemePreferenceStore.setDarkModeEnabled(applicationContext, enabled)
                    }
                )
            }
        }
    }
}

@Composable
fun MaxTaskAppRoot(
    adManager: RewardedAdManager,
    isDarkMode: Boolean,
    onToggleDarkMode: (Boolean) -> Unit
) {
    var splashFinished by rememberSaveable { mutableStateOf(false) }
    var signedInUid by rememberSaveable {
        mutableStateOf(runCatching { Firebase.auth.currentUser?.uid }.getOrNull())
    }
    val lifecycleOwner = LocalLifecycleOwner.current

    // Single source of truth: stays active even while Google Account Chooser pauses the Activity
    DisposableEffect(Unit) {
        val mainHandler = Handler(Looper.getMainLooper())
        val syncUid: (FirebaseAuth) -> Unit = { firebaseAuth ->
            val uid = firebaseAuth.currentUser?.uid
            if (Looper.myLooper() == Looper.getMainLooper()) {
                if (signedInUid != uid) signedInUid = uid
            } else {
                mainHandler.post {
                    if (signedInUid != uid) signedInUid = uid
                }
            }
        }
        val authInstance = runCatching { Firebase.auth }.getOrNull()
        val authListener = FirebaseAuth.AuthStateListener(syncUid)
        val idTokenListener = FirebaseAuth.IdTokenListener(syncUid)
        if (authInstance != null) {
            authInstance.addAuthStateListener(authListener)
            authInstance.addIdTokenListener(idTokenListener)
            syncUid(authInstance)
        }
        onDispose {
            authInstance?.removeAuthStateListener(authListener)
            authInstance?.removeIdTokenListener(idTokenListener)
        }
    }

    // Re-check FirebaseAuth when returning from the Google Account Chooser overlay
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val liveUid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
                if (liveUid != signedInUid) {
                    signedInUid = liveUid
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (!splashFinished) {
        GlassSplashScreen(onFinished = { splashFinished = true })
        return
    }

    val activeUid = signedInUid ?: runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
    if (activeUid.isNullOrBlank()) {
        AuthScreen(
            onAuthSuccess = { user ->
                signedInUid = user.uid
            }
        )
    } else {
        key(activeUid) {
            AuthenticatedMaxTaskShell(
                currentUserId = activeUid,
                adManager = adManager,
                isDarkMode = isDarkMode,
                onToggleDarkMode = onToggleDarkMode,
                onSignedOut = { signedInUid = null }
            )
        }
    }
}

@Composable
private fun AuthenticatedMaxTaskShell(
    currentUserId: String,
    adManager: RewardedAdManager,
    isDarkMode: Boolean,
    onToggleDarkMode: (Boolean) -> Unit,
    onSignedOut: () -> Unit
) {
    val colors = MaxTaskTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) {
        runCatching { CredentialManager.create(context) }.getOrNull()
    }
    val isOnline by rememberIsOnline()
    val snackbarHostState = remember { SnackbarHostState() }
    var firestoreRetryKey by remember { mutableIntStateOf(0) }
    val firestoreDb = remember(currentUserId, firestoreRetryKey) {
        safeGetFirestore(context)
    }

    if (firestoreDb == null) {
        GlassWaterBackground {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                GlassCard(
                    modifier = Modifier
                        .widthIn(max = 460.dp)
                        .fillMaxWidth(),
                    elevated = true,
                    accentGlow = TelegramBlue
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Unable to Connect to Vault",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = colors.textPrimary,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Firebase Firestore could not initialize on this device. Check your network and Firebase configuration, then tap Retry.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(4.dp))
                        GlassPrimaryButton(
                            text = "Retry Connection",
                            pillShape = true,
                            testTagName = "retry_firestore_button",
                            onClick = { firestoreRetryKey++ },
                            modifier = Modifier.fillMaxWidth()
                        )
                        GlassSecondaryButton(
                            text = "Sign Out",
                            accentColor = colors.textPrimary,
                            testTagName = "recovery_sign_out_button",
                            onClick = {
                                signOutUser(
                                    credentialManager = credentialManager,
                                    scope = scope,
                                    onSignOutComplete = onSignedOut
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
        return
    }

    val viewModel: MaxTaskViewModel = viewModel(
        key = "user_${currentUserId}_$firestoreRetryKey",
        factory = viewModelFactory {
            initializer {
                MaxTaskViewModel(
                    repository = MaxTaskRepository(firestoreDb),
                    currentUserId = currentUserId,
                    adManager = adManager
                )
            }
        }
    )

    var selectedTab by rememberSaveable { mutableStateOf("home") }
    var showAdminFlow by remember { mutableStateOf(false) }

    // Android back button returns from secondary tabs to Home cleanly
    BackHandler(enabled = selectedTab != "home" && !showAdminFlow) {
        selectedTab = "home"
    }

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val settingsState by viewModel.settingsState.collectAsStateWithLifecycle()
    val tasksState by viewModel.tasksState.collectAsStateWithLifecycle()
    val submissionsState by viewModel.submissionsState.collectAsStateWithLifecycle()
    val adClaimsState by viewModel.adClaimsState.collectAsStateWithLifecycle()
    val referralsState by viewModel.referralsState.collectAsStateWithLifecycle()
    val myReferralClaimState by viewModel.myReferralClaimState.collectAsStateWithLifecycle()
    val withdrawalsState by viewModel.withdrawalsState.collectAsStateWithLifecycle()
    val payoutRequestsState by viewModel.payoutRequestsState.collectAsStateWithLifecycle()
    val redemptionsState by viewModel.redemptionsState.collectAsStateWithLifecycle()
    val transactionsState by viewModel.transactionsState.collectAsStateWithLifecycle()
    val bannersState by viewModel.bannersState.collectAsStateWithLifecycle()
    val announcementsState by viewModel.announcementsState.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
    val adLoadState by viewModel.adLoadState.collectAsStateWithLifecycle()
    val walletSuccessEvent by viewModel.walletSuccessEvent.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val errorToast by viewModel.errorToast.collectAsStateWithLifecycle()
    val actionBusy by viewModel.actionBusy.collectAsStateWithLifecycle()

    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusBanner()
        }
    }

    LaunchedEffect(errorToast) {
        val err = errorToast
        if (!err.isNullOrBlank()) {
            Toast.makeText(context, err, Toast.LENGTH_LONG).show()
            viewModel.clearErrorToast()
        }
    }

    val profile = (profileState as? UiState.Success)?.data
    val settings = (settingsState as? UiState.Success)?.data ?: AppSettings()
    val tasks = (tasksState as? UiState.Success)?.data.orEmpty()
    val submissions = (submissionsState as? UiState.Success)?.data.orEmpty()
    val adClaims = (adClaimsState as? UiState.Success)?.data.orEmpty()
    val referrals = (referralsState as? UiState.Success)?.data.orEmpty()
    val myReferralClaim = (myReferralClaimState as? UiState.Success)?.data
    val withdrawals = (withdrawalsState as? UiState.Success)?.data.orEmpty()
    val payoutRequests = (payoutRequestsState as? UiState.Success)?.data.orEmpty()
    val transactions = (transactionsState as? UiState.Success)?.data.orEmpty()
    val banners = (bannersState as? UiState.Success)?.data.orEmpty()
    val announcements = (announcementsState as? UiState.Success)?.data.orEmpty()
    val notifications = (notificationsState as? UiState.Success)?.data.orEmpty()

    val settingsLoaded = settingsState !is UiState.Loading

    LaunchedEffect(
        settingsLoaded,
        settings.unityGameId,
        settings.unityInterstitialPlacementId,
        settings.adTestMode,
        settings.enableUnityInterstitial
    ) {
        if (settingsLoaded) {
            viewModel.syncUnityConfiguration(context, settings)
        }
    }

    if (showAdminFlow) {
        // Render Admin Command Center in crisp Light theme for guaranteed contrast across all 12 admin consoles
        MaxTaskTheme(darkTheme = false) {
            AdminFlowContainer(
                currentUserId = currentUserId,
                currentSettings = settings,
                todayDateKey = viewModel.todayDateKey(),
                adManager = adManager,
                onExit = { showAdminFlow = false }
            )
        }
        return
    }

    val navItems = remember {
        listOf(
            NavItem("home", "Home", Icons.Rounded.Home, Icons.Outlined.Home),
            NavItem("tasks", "Tasks", Icons.Rounded.TaskAlt, Icons.Outlined.TaskAlt),
            NavItem("ads", "Ads", Icons.Rounded.PlayCircle, Icons.Outlined.PlayCircle),
            NavItem("wallet", "Wallet", Icons.Rounded.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet),
            NavItem("profile", "Profile", Icons.Rounded.Person, Icons.Outlined.Person)
        )
    }

    GlassWaterBackground {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWideScreen = maxWidth >= 720.dp

            Row(modifier = Modifier.fillMaxSize()) {
                if (isWideScreen) {
                    NavigationRail(
                        containerColor = colors.pillBarBg,
                        modifier = Modifier
                            .fillMaxHeight()
                            .statusBarsPadding()
                            .border(1.dp, colors.border, RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp))
                    ) {
                        navItems.forEach { item ->
                            val selected = selectedTab == item.id
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectedTab = item.id },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = colors.accent,
                                    selectedTextColor = colors.accent,
                                    indicatorColor = colors.accentTint,
                                    unselectedIconColor = colors.textSecondary,
                                    unselectedTextColor = colors.textSecondary
                                )
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .widthIn(max = 760.dp)
                            .align(Alignment.TopCenter)
                    ) {
                        AnimatedVisibility(visible = !isOnline, enter = fadeIn(), exit = fadeOut()) {
                            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                                OfflineStatusBanner(isOnline = isOnline)
                            }
                        }

                        // Instant 180ms Telegram-feel tab transitions
                        AnimatedContent(
                            targetState = selectedTab,
                            transitionSpec = {
                                fadeIn(animationSpec = tween(180, easing = FastOutSlowInEasing)) togetherWith
                                    fadeOut(animationSpec = tween(140, easing = FastOutSlowInEasing))
                            },
                            label = "tab_content_transition",
                            modifier = Modifier.weight(1f)
                        ) { tab ->
                            when (tab) {
                                "home" -> HomeScreen(
                                    profile = profile,
                                    settings = settings,
                                    tasks = tasks,
                                    submissions = submissions,
                                    adClaims = adClaims,
                                    transactions = transactions,
                                    banners = banners,
                                    announcements = announcements,
                                    notifications = notifications,
                                    todayDateKey = viewModel.todayDateKey(),
                                    onNavigateTab = { selectedTab = it },
                                    onMarkNotificationRead = viewModel::markNotificationRead,
                                    onCopyReferralCode = { code ->
                                        viewModel.showMessage("Copied referral code: $code")
                                    },
                                    onSecretAdminTriggered = { showAdminFlow = true },
                                    onStatusMessage = viewModel::showMessage
                                )

                                "tasks" -> TasksScreen(
                                    tasks = tasks,
                                    submissions = submissions,
                                    settings = settings,
                                    actionBusy = actionBusy,
                                    onSubmitTask = viewModel::submitTask
                                )

                                "ads" -> AdsScreen(
                                    settings = settings,
                                    settingsReady = settingsLoaded,
                                    adClaims = adClaims,
                                    adLoadState = adLoadState,
                                    todayDateKey = viewModel.todayDateKey(),
                                    actionBusy = actionBusy,
                                    onPreloadAd = { viewModel.preloadRewardedAd(context) },
                                    onRetryLoadAd = {
                                        viewModel.preloadRewardedAd(
                                            context = context,
                                            allowFallbackWhileLoading = true
                                        )
                                    },
                                    onWatchAd = { activity -> viewModel.watchRewardedAd(activity) }
                                )

                                "wallet" -> WalletScreen(
                                    profile = profile,
                                    settings = settings,
                                    submissions = submissions,
                                    adClaims = adClaims,
                                    payoutRequests = payoutRequests,
                                    withdrawals = withdrawals,
                                    transactions = transactions,
                                    successEvent = walletSuccessEvent,
                                    actionBusy = actionBusy,
                                    onSubmitRedeemCodePayout = viewModel::submitRedeemCodePayout,
                                    onSubmitUpiPayout = viewModel::submitUpiPayout,
                                    onShowMessage = viewModel::showMessage,
                                    onDismissSuccessEvent = viewModel::clearWalletSuccessEvent
                                )

                                "profile" -> ProfileScreen(
                                    profile = profile,
                                    settings = settings,
                                    referrals = referrals,
                                    myReferralClaim = myReferralClaim,
                                    actionBusy = actionBusy,
                                    isDarkMode = isDarkMode,
                                    onToggleDarkMode = onToggleDarkMode,
                                    onNavigateToWallet = { selectedTab = "wallet" },
                                    onUpdateDisplayName = viewModel::updateDisplayName,
                                    onApplyReferralCode = viewModel::applyReferralCode,
                                    onCopyCode = { code ->
                                        viewModel.showMessage("Copied: $code")
                                    },
                                    onSignOut = {
                                        signOutUser(
                                            credentialManager = credentialManager,
                                            scope = scope,
                                            onSignOutComplete = onSignedOut
                                        )
                                    }
                                )
                            }
                        }
                    }

                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = if (isWideScreen) 24.dp else 94.dp, start = 16.dp, end = 16.dp)
                    ) { data ->
                        Snackbar(
                            snackbarData = data,
                            containerColor = colors.cardElevated,
                            contentColor = colors.textPrimary,
                            actionColor = SkyBlueSoft,
                            shape = RoundedCornerShape(16.dp)
                        )
                    }

                    if (!isWideScreen) {
                        GlassBottomNavigationBar(
                            items = navItems,
                            selectedId = selectedTab,
                            onSelect = { selectedTab = it },
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminFlowContainer(
    currentUserId: String,
    currentSettings: AppSettings,
    todayDateKey: String,
    adManager: RewardedAdManager,
    onExit: () -> Unit
) {
    val context = LocalContext.current
    val firestoreDb = remember(currentUserId) { safeGetFirestore(context) }
    if (firestoreDb == null) {
        LaunchedEffect(Unit) {
            Toast.makeText(
                context,
                "Admin panel unavailable: Firestore failed to initialize.",
                Toast.LENGTH_LONG
            ).show()
            onExit()
        }
        return
    }
    val adminViewModel: AdminViewModel = viewModel(
        key = "admin_$currentUserId",
        factory = viewModelFactory {
            initializer {
                AdminViewModel(
                    adminRepository = AdminRepository(firestoreDb),
                    adminUid = currentUserId
                )
            }
        }
    )

    val sessionState by adminViewModel.sessionState.collectAsStateWithLifecycle()
    val feedback by adminViewModel.feedback.collectAsStateWithLifecycle()
    val busy by adminViewModel.busy.collectAsStateWithLifecycle()
    val adConfigTestState by adManager.configTestState.collectAsStateWithLifecycle()

    if (sessionState is AdminSessionState.Unlocked) {
        val usersState by adminViewModel.allUsers.collectAsStateWithLifecycle()
        val tasksState by adminViewModel.allTasks.collectAsStateWithLifecycle()
        val subsState by adminViewModel.allSubmissions.collectAsStateWithLifecycle()
        val adsState by adminViewModel.allAdClaims.collectAsStateWithLifecycle()
        val refsState by adminViewModel.allReferrals.collectAsStateWithLifecycle()
        val redeemCodesState by adminViewModel.allRedeemCodes.collectAsStateWithLifecycle()
        val redeemRedemptionsState by adminViewModel.allRedeemRedemptions.collectAsStateWithLifecycle()
        val payoutRequestsState by adminViewModel.allPayoutRequests.collectAsStateWithLifecycle()
        val wdState by adminViewModel.allWithdrawals.collectAsStateWithLifecycle()
        val txState by adminViewModel.allTransactions.collectAsStateWithLifecycle()
        val bannersState by adminViewModel.allBanners.collectAsStateWithLifecycle()
        val annState by adminViewModel.allAnnouncements.collectAsStateWithLifecycle()

        AdminDashboardScreen(
            users = (usersState as? UiState.Success)?.data.orEmpty(),
            tasks = (tasksState as? UiState.Success)?.data.orEmpty(),
            submissions = (subsState as? UiState.Success)?.data.orEmpty(),
            adClaims = (adsState as? UiState.Success)?.data.orEmpty(),
            referrals = (refsState as? UiState.Success)?.data.orEmpty(),
            redeemCodes = (redeemCodesState as? UiState.Success)?.data.orEmpty(),
            redeemRedemptions = (redeemRedemptionsState as? UiState.Success)?.data.orEmpty(),
            payoutRequests = (payoutRequestsState as? UiState.Success)?.data.orEmpty(),
            withdrawals = (wdState as? UiState.Success)?.data.orEmpty(),
            transactions = (txState as? UiState.Success)?.data.orEmpty(),
            banners = (bannersState as? UiState.Success)?.data.orEmpty(),
            announcements = (annState as? UiState.Success)?.data.orEmpty(),
            settings = currentSettings,
            todayDateKey = todayDateKey,
            adConfigTestState = adConfigTestState,
            feedback = feedback,
            busy = busy,
            onClearFeedback = adminViewModel::clearFeedback,
            onShowMessage = adminViewModel::showFeedback,
            onToggleUserBlocked = adminViewModel::toggleUserBlocked,
            onAdjustWallet = adminViewModel::adjustWallet,
            onSaveTask = adminViewModel::saveTask,
            onToggleTaskActive = adminViewModel::toggleTaskActive,
            onDeleteTask = adminViewModel::deleteTask,
            onReviewSubmission = adminViewModel::reviewSubmission,
            onReviewAdClaim = adminViewModel::reviewAdClaim,
            onReviewReferral = adminViewModel::reviewReferral,
            onCreateRedeemCode = adminViewModel::createRedeemCode,
            onToggleRedeemCodeActive = adminViewModel::toggleRedeemCodeActive,
            onDeleteRedeemCode = adminViewModel::deleteRedeemCode,
            onCompleteRedeemPayout = adminViewModel::completeRedeemCodePayout,
            onCompleteUpiPayout = adminViewModel::completeUpiPayout,
            onRejectPayout = adminViewModel::rejectAndRefundPayout,
            onUpdateWithdrawalStatus = adminViewModel::updateWithdrawalStatus,
            onSaveBanner = adminViewModel::saveBanner,
            onDeleteBanner = adminViewModel::deleteBanner,
            onPublishAnnouncement = adminViewModel::publishAnnouncement,
            onDeleteAnnouncement = adminViewModel::deleteAnnouncement,
            onSaveSettings = adminViewModel::saveAppSettings,
            onTestAdConfig = { adUnitId, isTestMode ->
                adManager.testAdConfiguration(context, adUnitId, isTestMode)
            },
            onResetAdConfigTest = adManager::resetConfigTestState,
            onExit = onExit
        )
    } else {
        AdminGateScreen(
            sessionState = sessionState,
            feedback = feedback,
            busy = busy,
            onRetryCheck = adminViewModel::verifyAdminGate,
            onInitializePassword = adminViewModel::initializeAdminVaultPassword,
            onUnlock = adminViewModel::unlockAdminVault,
            onRotatePassword = adminViewModel::rotateAdminPassword,
            onExit = onExit
        )
    }
}
