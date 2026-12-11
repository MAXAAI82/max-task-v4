package com.example.data.ads

import android.app.Activity
import android.content.Context
import android.util.Log
import com.example.data.model.AD_PROVIDER_ADMOB
import com.example.data.model.AD_PROVIDER_AUTO_FALLBACK
import com.example.data.model.AD_PROVIDER_UNITY
import com.example.data.model.DEFAULT_TEST_REWARDED_AD_UNIT_ID
import com.example.data.model.DEFAULT_UNITY_GAME_ID
import com.example.data.model.DEFAULT_UNITY_INTERSTITIAL_PLACEMENT_ID
import com.example.data.model.DEFAULT_UNITY_REWARDED_PLACEMENT_ID
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.gms.ads.rewarded.ServerSideVerificationOptions
import com.unity3d.ads.IUnityAdsInitializationListener
import com.unity3d.ads.IUnityAdsLoadListener
import com.unity3d.ads.IUnityAdsShowListener
import com.unity3d.ads.UnityAds
import com.unity3d.ads.UnityAdsShowOptions
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class RewardedAdProvider {
    UNITY,
    ADMOB
}

sealed interface RewardedAdLoadState {
    data object Idle : RewardedAdLoadState
    data class Loading(
        val provider: RewardedAdProvider = RewardedAdProvider.UNITY,
        val statusMessage: String = "Loading Unity Rewarded Ad..."
    ) : RewardedAdLoadState
    data class Ready(
        val provider: RewardedAdProvider,
        val adUnitId: String,
        val isTestUnit: Boolean
    ) : RewardedAdLoadState
    data class Unavailable(
        val reason: String,
        val provider: RewardedAdProvider? = null
    ) : RewardedAdLoadState
}

sealed interface AdConfigTestState {
    data object Idle : AdConfigTestState
    data class Testing(val adUnitId: String, val isTestMode: Boolean) : AdConfigTestState
    data class Success(
        val adUnitId: String,
        val isTestMode: Boolean,
        val adapterSummary: String,
        val responseId: String
    ) : AdConfigTestState
    data class Failed(
        val adUnitId: String,
        val isTestMode: Boolean,
        val errorCode: Int,
        val message: String
    ) : AdConfigTestState
}

/**
 * Unified Dual-Network Rewarded Video Manager supporting Unity Ads & Google AdMob
 * with live Firestore configuration & automatic waterfall fallback.
 *
 * Rewards are strictly triggered from genuine SDK completion callbacks:
 * - Unity Ads: IUnityAdsShowListener.onUnityAdsShowComplete(COMPLETED)
 * - AdMob: OnUserEarnedRewardListener
 */
class RewardedAdManager {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // --- AdMob SDK State ---
    private val admobSdkInitialized = AtomicBoolean(false)
    private val admobSdkInitializing = AtomicBoolean(false)
    private val admobInitLock = Any()
    private val pendingAdmobReadyCallbacks = mutableListOf<() -> Unit>()
    private val pendingAdmobErrorCallbacks = mutableListOf<(String) -> Unit>()

    private var admobRewardedAd: RewardedAd? = null
    private var loadedAdmobUnitId: String? = null
    private var loadingAdmobUnitId: String? = null

    // --- Unity Ads SDK State ---
    private val unityInitLock = Any()
    private var unityInitialized = false
    private var unityInitializing = false
    private var initializedUnityGameId: String? = null
    private var initializedUnityTestMode: Boolean? = null
    private val pendingUnityReadyCallbacks = mutableListOf<() -> Unit>()
    private val pendingUnityErrorCallbacks = mutableListOf<(String) -> Unit>()

    private var loadedUnityPlacementId: String? = null
    private var loadingUnityPlacementId: String? = null
    private var loadedUnityTestMode: Boolean = false

    private var loadedInterstitialPlacementId: String? = null
    private var loadingInterstitialPlacementId: String? = null

    private val _state = MutableStateFlow<RewardedAdLoadState>(RewardedAdLoadState.Idle)
    val state: StateFlow<RewardedAdLoadState> = _state.asStateFlow()

    private val _configTestState = MutableStateFlow<AdConfigTestState>(AdConfigTestState.Idle)
    val configTestState: StateFlow<AdConfigTestState> = _configTestState.asStateFlow()

    private fun resolveUnityGameId(raw: String?): String =
        raw?.trim().orEmpty().ifBlank { DEFAULT_UNITY_GAME_ID }

    private fun resolveUnityPlacementId(raw: String?, fallback: String): String =
        raw?.trim().orEmpty().ifBlank { fallback }

    fun initializeUnityAds(
        context: Context,
        gameId: String = DEFAULT_UNITY_GAME_ID,
        testMode: Boolean = false,
        onError: ((String) -> Unit)? = null,
        onReady: (() -> Unit)? = null
    ) {
        val resolvedGameId = resolveUnityGameId(gameId)
        if (resolvedGameId.isBlank()) {
            onError?.invoke("Unity Game ID is blank. Cannot initialize Unity Ads.")
            return
        }
        val appContext = context.applicationContext

        synchronized(unityInitLock) {
            val sameConfig = initializedUnityGameId == resolvedGameId &&
                initializedUnityTestMode == testMode
            if (UnityAds.isInitialized && (sameConfig || initializedUnityGameId == null)) {
                unityInitialized = true
                unityInitializing = false
                initializedUnityGameId = resolvedGameId
                initializedUnityTestMode = testMode
                onReady?.invoke()
                return
            }
            if (!sameConfig && !unityInitializing) {
                unityInitialized = false
                loadedUnityPlacementId = null
                loadingUnityPlacementId = null
                loadedInterstitialPlacementId = null
                loadingInterstitialPlacementId = null
            }
            if (onReady != null) pendingUnityReadyCallbacks.add(onReady)
            if (onError != null) pendingUnityErrorCallbacks.add(onError)
            if (unityInitializing) {
                return
            }
            unityInitializing = true
            initializedUnityGameId = resolvedGameId
            initializedUnityTestMode = testMode
        }

        try {
            UnityAds.initialize(
                appContext,
                resolvedGameId,
                testMode,
                object : IUnityAdsInitializationListener {
                    override fun onInitializationComplete() {
                        val isSdkReady = UnityAds.isInitialized
                        val readyCallbacks: List<() -> Unit>
                        val errorCallbacks: List<(String) -> Unit>
                        synchronized(unityInitLock) {
                            unityInitialized = isSdkReady
                            unityInitializing = false
                            if (isSdkReady) {
                                readyCallbacks = pendingUnityReadyCallbacks.toList()
                                errorCallbacks = emptyList()
                            } else {
                                readyCallbacks = emptyList()
                                errorCallbacks = pendingUnityErrorCallbacks.toList()
                            }
                            pendingUnityReadyCallbacks.clear()
                            pendingUnityErrorCallbacks.clear()
                        }
                        if (isSdkReady) {
                            Log.d(TAG, "UnityAds initialized (gameId=$resolvedGameId, testMode=$testMode)")
                            scope.launch(Dispatchers.Main) {
                                readyCallbacks.forEach { it() }
                            }
                        } else {
                            val errMsg = "Unity Ads initialization completed but SDK reported uninitialized."
                            Log.w(TAG, errMsg)
                            scope.launch(Dispatchers.Main) {
                                errorCallbacks.forEach { it(errMsg) }
                            }
                        }
                    }

                    override fun onInitializationFailed(
                        error: UnityAds.UnityAdsInitializationError,
                        message: String
                    ) {
                        val errMsg = "Unity Ads init failed ($error): $message"
                        Log.w(TAG, errMsg)
                        val errorCallbacks: List<(String) -> Unit>
                        synchronized(unityInitLock) {
                            unityInitialized = false
                            unityInitializing = false
                            errorCallbacks = pendingUnityErrorCallbacks.toList()
                            pendingUnityReadyCallbacks.clear()
                            pendingUnityErrorCallbacks.clear()
                        }
                        scope.launch(Dispatchers.Main) {
                            errorCallbacks.forEach { it(errMsg) }
                        }
                    }
                }
            )
        } catch (t: Throwable) {
            val errMsg = "Unity Ads SDK error: ${t.message ?: "unable to initialize"}"
            Log.w(TAG, errMsg, t)
            val errorCallbacks: List<(String) -> Unit>
            synchronized(unityInitLock) {
                unityInitialized = false
                unityInitializing = false
                errorCallbacks = pendingUnityErrorCallbacks.toList()
                pendingUnityReadyCallbacks.clear()
                pendingUnityErrorCallbacks.clear()
            }
            scope.launch(Dispatchers.Main) {
                errorCallbacks.forEach { it(errMsg) }
            }
        }
    }

    fun syncUnityConfiguration(
        context: Context,
        gameId: String,
        testMode: Boolean
    ) {
        val resolvedGameId = resolveUnityGameId(gameId)
        val configChanged = synchronized(unityInitLock) {
            initializedUnityGameId != resolvedGameId || initializedUnityTestMode != testMode
        }
        if (configChanged || !UnityAds.isInitialized) {
            if (_state.value is RewardedAdLoadState.Ready &&
                (_state.value as RewardedAdLoadState.Ready).provider == RewardedAdProvider.UNITY
            ) {
                _state.value = RewardedAdLoadState.Idle
            }
            initializeUnityAds(context, resolvedGameId, testMode)
        }
    }

    fun initializeAdMobSdk(
        context: Context,
        onError: ((String) -> Unit)? = null,
        onReady: (() -> Unit)? = null
    ) {
        if (admobSdkInitialized.get()) {
            onReady?.invoke()
            return
        }
        synchronized(admobInitLock) {
            if (admobSdkInitialized.get()) {
                onReady?.invoke()
                return
            }
            if (onReady != null) pendingAdmobReadyCallbacks.add(onReady)
            if (onError != null) pendingAdmobErrorCallbacks.add(onError)
            if (!admobSdkInitializing.compareAndSet(false, true)) {
                return
            }
        }
        val appContext = context.applicationContext
        scope.launch {
            try {
                MobileAds.initialize(appContext) {
                    val callbacks: List<() -> Unit>
                    synchronized(admobInitLock) {
                        admobSdkInitialized.set(true)
                        admobSdkInitializing.set(false)
                        callbacks = pendingAdmobReadyCallbacks.toList()
                        pendingAdmobReadyCallbacks.clear()
                        pendingAdmobErrorCallbacks.clear()
                    }
                    Log.d(TAG, "Google Mobile Ads SDK initialized")
                    if (callbacks.isNotEmpty()) {
                        scope.launch(Dispatchers.Main) {
                            callbacks.forEach { it() }
                        }
                    }
                }
            } catch (t: Throwable) {
                val msg = "AdMob SDK could not initialize: ${t.message ?: "check APPLICATION_ID in AndroidManifest.xml"}"
                Log.w(TAG, msg, t)
                val errorCallbacks: List<(String) -> Unit>
                val hadReadyCallbacks: Boolean
                synchronized(admobInitLock) {
                    admobSdkInitializing.set(false)
                    errorCallbacks = pendingAdmobErrorCallbacks.toList()
                    hadReadyCallbacks = pendingAdmobReadyCallbacks.isNotEmpty()
                    pendingAdmobReadyCallbacks.clear()
                    pendingAdmobErrorCallbacks.clear()
                }
                withContext(Dispatchers.Main) {
                    if (errorCallbacks.isNotEmpty()) {
                        errorCallbacks.forEach { it(msg) }
                    } else if (hadReadyCallbacks) {
                        _state.value = RewardedAdLoadState.Unavailable(
                            reason = "AdMob SDK could not initialize right now. Please try reloading.",
                            provider = RewardedAdProvider.ADMOB
                        )
                    }
                }
            }
        }
    }

    fun loadRewardedAd(
        context: Context,
        activeProvider: String = AD_PROVIDER_UNITY,
        admobAdUnitId: String = DEFAULT_TEST_REWARDED_AD_UNIT_ID,
        unityGameId: String = DEFAULT_UNITY_GAME_ID,
        unityPlacementId: String = DEFAULT_UNITY_REWARDED_PLACEMENT_ID,
        unityTestMode: Boolean = false,
        admobTestMode: Boolean = true,
        userId: String,
        customSessionData: String
    ) {
        val resolvedProvider = activeProvider.trim().uppercase()
        val resolvedAdmobUnit = admobAdUnitId.trim().ifBlank { DEFAULT_TEST_REWARDED_AD_UNIT_ID }
        val resolvedUnityGame = unityGameId.trim().ifBlank { DEFAULT_UNITY_GAME_ID }
        val resolvedUnityPlacement = unityPlacementId.trim().ifBlank { DEFAULT_UNITY_REWARDED_PLACEMENT_ID }

        when (resolvedProvider) {
            AD_PROVIDER_ADMOB -> {
                loadAdMobRewardedAd(
                    context = context,
                    adUnitId = resolvedAdmobUnit,
                    isTestUnit = admobTestMode || resolvedAdmobUnit == DEFAULT_TEST_REWARDED_AD_UNIT_ID,
                    userId = userId,
                    customSessionData = customSessionData,
                    onNoFillFallbackToUnity = {
                        Log.i(TAG, "AdMob Error 3 (No Fill) — automatically falling back to Unity Ads ($resolvedUnityPlacement)")
                        loadUnityRewardedAd(
                            context = context,
                            gameId = resolvedUnityGame,
                            placementId = resolvedUnityPlacement,
                            testMode = unityTestMode,
                            statusText = "AdMob No Fill — Loading Unity Rewarded Ad...",
                            onFallbackToAdMob = null
                        )
                    }
                )
            }

            AD_PROVIDER_AUTO_FALLBACK -> {
                loadUnityRewardedAd(
                    context = context,
                    gameId = resolvedUnityGame,
                    placementId = resolvedUnityPlacement,
                    testMode = unityTestMode,
                    statusText = "Loading Unity Rewarded Ad...",
                    onFallbackToAdMob = { unityErr ->
                        Log.i(TAG, "Unity unavailable ($unityErr) — waterfall falling back to AdMob")
                        loadAdMobRewardedAd(
                            context = context,
                            adUnitId = resolvedAdmobUnit,
                            isTestUnit = admobTestMode || resolvedAdmobUnit == DEFAULT_TEST_REWARDED_AD_UNIT_ID,
                            userId = userId,
                            customSessionData = customSessionData,
                            onNoFillFallbackToUnity = null
                        )
                    }
                )
            }

            else -> {
                loadUnityRewardedAd(
                    context = context,
                    gameId = resolvedUnityGame,
                    placementId = resolvedUnityPlacement,
                    testMode = unityTestMode,
                    statusText = "Loading Unity Rewarded Ad...",
                    onFallbackToAdMob = null
                )
            }
        }
    }

    private fun loadUnityRewardedAd(
        context: Context,
        gameId: String,
        placementId: String,
        testMode: Boolean,
        statusText: String = "Loading Unity Rewarded Ad...",
        onFallbackToAdMob: ((String) -> Unit)?
    ) {
        val resolvedGameId = resolveUnityGameId(gameId)
        val resolvedPlacement = resolveUnityPlacementId(placementId, DEFAULT_UNITY_REWARDED_PLACEMENT_ID)
        if (resolvedGameId.isBlank() || resolvedPlacement.isBlank()) {
            val errMsg = "Unity Ads configuration incomplete (blank Game ID or Placement ID)."
            if (onFallbackToAdMob != null) {
                onFallbackToAdMob(errMsg)
            } else {
                _state.value = RewardedAdLoadState.Unavailable(errMsg, RewardedAdProvider.UNITY)
            }
            return
        }

        val currentState = _state.value
        if (currentState is RewardedAdLoadState.Loading &&
            currentState.provider == RewardedAdProvider.UNITY &&
            loadingUnityPlacementId == resolvedPlacement
        ) {
            return
        }

        val sameInitializedConfig = synchronized(unityInitLock) {
            unityInitialized &&
                UnityAds.isInitialized &&
                initializedUnityGameId == resolvedGameId &&
                initializedUnityTestMode == testMode
        }
        if (sameInitializedConfig &&
            loadedUnityPlacementId == resolvedPlacement &&
            loadedUnityTestMode == testMode &&
            currentState is RewardedAdLoadState.Ready &&
            currentState.provider == RewardedAdProvider.UNITY
        ) {
            return
        }

        loadingUnityPlacementId = resolvedPlacement
        loadedUnityPlacementId = null
        _state.value = RewardedAdLoadState.Loading(
            provider = RewardedAdProvider.UNITY,
            statusMessage = statusText
        )

        val performLoad: () -> Unit = {
            if (!UnityAds.isInitialized || resolvedPlacement.isBlank()) {
                scope.launch(Dispatchers.Main) {
                    loadingUnityPlacementId = null
                    loadedUnityPlacementId = null
                    val errMsg = "Unity Ads SDK is not initialized yet. Tap Retry Loading Ad."
                    Log.w(TAG, errMsg)
                    if (onFallbackToAdMob != null) {
                        onFallbackToAdMob(errMsg)
                    } else {
                        _state.value = RewardedAdLoadState.Unavailable(
                            reason = errMsg,
                            provider = RewardedAdProvider.UNITY
                        )
                    }
                }
            } else {
                try {
                    UnityAds.load(
                        resolvedPlacement,
                        object : IUnityAdsLoadListener {
                            override fun onUnityAdsAdLoaded(loadedId: String) {
                                scope.launch(Dispatchers.Main) {
                                    loadingUnityPlacementId = null
                                    loadedUnityPlacementId = loadedId
                                    loadedUnityTestMode = testMode
                                    _state.value = RewardedAdLoadState.Ready(
                                        provider = RewardedAdProvider.UNITY,
                                        adUnitId = loadedId,
                                        isTestUnit = testMode
                                    )
                                    Log.d(TAG, "Unity Rewarded Ad loaded: $loadedId")
                                }
                            }

                            override fun onUnityAdsFailedToLoad(
                                failedId: String,
                                error: UnityAds.UnityAdsLoadError,
                                message: String
                            ) {
                                scope.launch(Dispatchers.Main) {
                                    loadingUnityPlacementId = null
                                    loadedUnityPlacementId = null
                                    val errMsg = "Unity ad unavailable ($error): $message"
                                    Log.w(TAG, errMsg)
                                    if (onFallbackToAdMob != null) {
                                        onFallbackToAdMob(errMsg)
                                    } else {
                                        _state.value = RewardedAdLoadState.Unavailable(
                                            reason = "Unity Rewarded Ad unavailable ($error). Tap Retry to load again.",
                                            provider = RewardedAdProvider.UNITY
                                        )
                                    }
                                }
                            }
                        }
                    )
                } catch (t: Throwable) {
                    scope.launch(Dispatchers.Main) {
                        loadingUnityPlacementId = null
                        loadedUnityPlacementId = null
                        val errMsg = "Unity Ads load failed: ${t.message ?: "SDK error"}"
                        if (onFallbackToAdMob != null) {
                            onFallbackToAdMob(errMsg)
                        } else {
                            _state.value = RewardedAdLoadState.Unavailable(
                                reason = errMsg,
                                provider = RewardedAdProvider.UNITY
                            )
                        }
                    }
                }
            }
        }

        if (UnityAds.isInitialized && sameInitializedConfig) {
            performLoad()
        } else {
            val appContext = context.applicationContext
            initializeUnityAds(
                context = appContext,
                gameId = resolvedGameId,
                testMode = testMode,
                onError = { err ->
                    loadingUnityPlacementId = null
                    if (onFallbackToAdMob != null) {
                        onFallbackToAdMob(err)
                    } else {
                        _state.value = RewardedAdLoadState.Unavailable(
                            reason = err,
                            provider = RewardedAdProvider.UNITY
                        )
                    }
                },
                onReady = {
                    performLoad()
                }
            )
        }
    }

    private fun loadAdMobRewardedAd(
        context: Context,
        adUnitId: String,
        isTestUnit: Boolean,
        userId: String,
        customSessionData: String,
        onNoFillFallbackToUnity: (() -> Unit)?
    ) {
        val currentState = _state.value
        if (currentState is RewardedAdLoadState.Loading &&
            currentState.provider == RewardedAdProvider.ADMOB &&
            loadingAdmobUnitId == adUnitId
        ) {
            return
        }
        if (admobRewardedAd != null && loadedAdmobUnitId == adUnitId) {
            _state.value = RewardedAdLoadState.Ready(
                provider = RewardedAdProvider.ADMOB,
                adUnitId = adUnitId,
                isTestUnit = isTestUnit
            )
            return
        }

        if (loadedAdmobUnitId != adUnitId) {
            admobRewardedAd = null
            loadedAdmobUnitId = null
        }

        loadingAdmobUnitId = adUnitId
        _state.value = RewardedAdLoadState.Loading(
            provider = RewardedAdProvider.ADMOB,
            statusMessage = "Loading AdMob Rewarded Ad..."
        )
        val appContext = context.applicationContext

        initializeAdMobSdk(
            context = appContext,
            onError = { err ->
                loadingAdmobUnitId = null
                if (onNoFillFallbackToUnity != null) {
                    onNoFillFallbackToUnity()
                } else {
                    _state.value = RewardedAdLoadState.Unavailable(err, RewardedAdProvider.ADMOB)
                }
            }
        ) {
            val adRequest = AdRequest.Builder().build()
            RewardedAd.load(
                appContext,
                adUnitId,
                adRequest,
                object : RewardedAdLoadCallback() {
                    override fun onAdLoaded(ad: RewardedAd) {
                        val ssvOptions = ServerSideVerificationOptions.Builder()
                            .setUserId(userId)
                            .setCustomData(customSessionData)
                            .build()
                        ad.setServerSideVerificationOptions(ssvOptions)
                        admobRewardedAd = ad
                        loadedAdmobUnitId = adUnitId
                        loadingAdmobUnitId = null
                        _state.value = RewardedAdLoadState.Ready(
                            provider = RewardedAdProvider.ADMOB,
                            adUnitId = adUnitId,
                            isTestUnit = isTestUnit
                        )
                        Log.d(TAG, "AdMob RewardedAd loaded for unit $adUnitId")
                    }

                    override fun onAdFailedToLoad(loadError: LoadAdError) {
                        admobRewardedAd = null
                        loadedAdmobUnitId = null
                        loadingAdmobUnitId = null
                        Log.w(TAG, "AdMob unavailable (${loadError.code}): ${loadError.message}")
                        if (loadError.code == AdRequest.ERROR_CODE_NO_FILL && onNoFillFallbackToUnity != null) {
                            onNoFillFallbackToUnity()
                        } else {
                            _state.value = RewardedAdLoadState.Unavailable(
                                reason = "No rewarded ad available right now (Error ${loadError.code}). Verify internet connection and tap Retry.",
                                provider = RewardedAdProvider.ADMOB
                            )
                        }
                    }
                }
            )
        }
    }

    /**
     * Admin diagnostic probe: performs a real Google Mobile Ads RewardedAd.load() against the
     * selected ad unit ID and reports genuine SDK response metadata or LoadAdError diagnostics.
     */
    fun testAdConfiguration(
        context: Context,
        adUnitId: String,
        isTestMode: Boolean
    ) {
        val resolvedUnitId = adUnitId.trim()
        if (!AD_UNIT_ID_REGEX.matches(resolvedUnitId)) {
            _configTestState.value = AdConfigTestState.Failed(
                adUnitId = resolvedUnitId,
                isTestMode = isTestMode,
                errorCode = -1,
                message = "Invalid Rewarded Ad Unit ID format. Expected ca-app-pub-XXXXXXXXXXXXXXXX/XXXXXXXXXX."
            )
            return
        }

        _configTestState.value = AdConfigTestState.Testing(
            adUnitId = resolvedUnitId,
            isTestMode = isTestMode
        )
        val appContext = context.applicationContext

        initializeAdMobSdk(
            context = appContext,
            onError = { err ->
                _configTestState.value = AdConfigTestState.Failed(
                    adUnitId = resolvedUnitId,
                    isTestMode = isTestMode,
                    errorCode = -2,
                    message = err
                )
            }
        ) {
            val adRequest = AdRequest.Builder().build()
            RewardedAd.load(
                appContext,
                resolvedUnitId,
                adRequest,
                object : RewardedAdLoadCallback() {
                    override fun onAdLoaded(ad: RewardedAd) {
                        val responseInfo = ad.responseInfo
                        val adapterName = responseInfo.mediationAdapterClassName
                            ?.substringAfterLast('.')
                            ?: "Google Mobile Ads SDK"
                        val responseId = responseInfo.responseId?.take(18) ?: "verified"
                        _configTestState.value = AdConfigTestState.Success(
                            adUnitId = resolvedUnitId,
                            isTestMode = isTestMode,
                            adapterSummary = adapterName,
                            responseId = responseId
                        )
                        Log.d(TAG, "Admin AdMob diagnostic succeeded for $resolvedUnitId via $adapterName")
                    }

                    override fun onAdFailedToLoad(loadError: LoadAdError) {
                        _configTestState.value = AdConfigTestState.Failed(
                            adUnitId = resolvedUnitId,
                            isTestMode = isTestMode,
                            errorCode = loadError.code,
                            message = loadError.message
                        )
                        Log.w(TAG, "Admin AdMob diagnostic failed (${loadError.code}): ${loadError.message}")
                    }
                }
            )
        }
    }

    fun resetConfigTestState() {
        _configTestState.value = AdConfigTestState.Idle
    }

    fun showRewardedAd(
        activity: Activity,
        onEarnedReward: (adUnitOrPlacementId: String, verificationSource: String) -> Unit,
        onDismissedWithoutReward: () -> Unit,
        onFailedToShow: (String) -> Unit
    ) {
        val currentState = _state.value
        val unityPlacement = loadedUnityPlacementId
        if (currentState is RewardedAdLoadState.Ready &&
            currentState.provider == RewardedAdProvider.UNITY &&
            !unityPlacement.isNullOrBlank()
        ) {
            try {
                UnityAds.show(
                    activity,
                    unityPlacement,
                    UnityAdsShowOptions(),
                    object : IUnityAdsShowListener {
                        override fun onUnityAdsShowStart(placementId: String) {
                            Log.d(TAG, "Unity Rewarded Ad started: $placementId")
                        }

                        override fun onUnityAdsShowClick(placementId: String) {
                            Log.d(TAG, "Unity Rewarded Ad clicked: $placementId")
                        }

                        override fun onUnityAdsShowComplete(
                            placementId: String,
                            completionState: UnityAds.UnityAdsShowCompletionState
                        ) {
                            scope.launch(Dispatchers.Main) {
                                loadedUnityPlacementId = null
                                _state.value = RewardedAdLoadState.Idle
                                if (completionState == UnityAds.UnityAdsShowCompletionState.COMPLETED) {
                                    onEarnedReward(placementId, "UNITY_REWARDED_SDK")
                                } else {
                                    onDismissedWithoutReward()
                                }
                            }
                        }

                        override fun onUnityAdsShowFailure(
                            placementId: String,
                            error: UnityAds.UnityAdsShowError,
                            message: String
                        ) {
                            scope.launch(Dispatchers.Main) {
                                loadedUnityPlacementId = null
                                _state.value = RewardedAdLoadState.Unavailable(
                                    reason = "Could not display Unity ad ($error): $message",
                                    provider = RewardedAdProvider.UNITY
                                )
                                onFailedToShow("Could not display Unity ad: $message")
                            }
                        }
                    }
                )
            } catch (t: Throwable) {
                loadedUnityPlacementId = null
                val msg = "Unity show error: ${t.message ?: "unable to open ad"}"
                _state.value = RewardedAdLoadState.Unavailable(msg, RewardedAdProvider.UNITY)
                onFailedToShow(msg)
            }
            return
        }

        val ad = admobRewardedAd
        val unitId = loadedAdmobUnitId ?: DEFAULT_TEST_REWARDED_AD_UNIT_ID
        if (ad == null) {
            onFailedToShow("Rewarded ad is not loaded yet. Tap Reload Ad first.")
            return
        }

        var earned = false
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                admobRewardedAd = null
                loadedAdmobUnitId = null
                _state.value = RewardedAdLoadState.Idle
                if (!earned) {
                    onDismissedWithoutReward()
                }
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                admobRewardedAd = null
                loadedAdmobUnitId = null
                _state.value = RewardedAdLoadState.Unavailable(adError.message, RewardedAdProvider.ADMOB)
                onFailedToShow("Could not display ad: ${adError.message}")
            }
        }

        ad.show(activity) { _ ->
            earned = true
            onEarnedReward(unitId, "ADMOB_REWARDED_SDK")
        }
    }

    /**
     * Preloads a Unity Interstitial Ad (e.g., "BP_Interstitial_Android") when enabled in Firestore app_settings.
     */
    fun preloadUnityInterstitial(
        context: Context,
        gameId: String = DEFAULT_UNITY_GAME_ID,
        placementId: String = DEFAULT_UNITY_INTERSTITIAL_PLACEMENT_ID,
        testMode: Boolean = false
    ) {
        val resolvedGameId = resolveUnityGameId(gameId)
        val resolvedPlacement = resolveUnityPlacementId(placementId, DEFAULT_UNITY_INTERSTITIAL_PLACEMENT_ID)
        if (resolvedGameId.isBlank() || resolvedPlacement.isBlank()) return
        if (loadedInterstitialPlacementId == resolvedPlacement ||
            loadingInterstitialPlacementId == resolvedPlacement
        ) {
            return
        }
        loadingInterstitialPlacementId = resolvedPlacement
        initializeUnityAds(
            context = context.applicationContext,
            gameId = resolvedGameId,
            testMode = testMode,
            onError = {
                loadingInterstitialPlacementId = null
            }
        ) {
            if (!UnityAds.isInitialized || resolvedPlacement.isBlank()) {
                loadingInterstitialPlacementId = null
                return@initializeUnityAds
            }
            try {
                UnityAds.load(
                    resolvedPlacement,
                    object : IUnityAdsLoadListener {
                        override fun onUnityAdsAdLoaded(loadedId: String) {
                            scope.launch(Dispatchers.Main) {
                                loadingInterstitialPlacementId = null
                                loadedInterstitialPlacementId = loadedId
                                Log.d(TAG, "Unity Interstitial Ad loaded: $loadedId")
                            }
                        }

                        override fun onUnityAdsFailedToLoad(
                            failedId: String,
                            error: UnityAds.UnityAdsLoadError,
                            message: String
                        ) {
                            scope.launch(Dispatchers.Main) {
                                loadingInterstitialPlacementId = null
                                loadedInterstitialPlacementId = null
                                Log.w(TAG, "Unity Interstitial failed to load ($error): $message")
                            }
                        }
                    }
                )
            } catch (t: Throwable) {
                loadingInterstitialPlacementId = null
                Log.w(TAG, "Unity Interstitial load error: ${t.message}", t)
            }
        }
    }

    /**
     * Shows a Unity Interstitial Ad when [enabled] is true in Firestore app_settings.
     * Safely no-ops (invoking [onFinished]) when disabled or unavailable so user flow never stalls.
     */
    fun showUnityInterstitialIfEnabled(
        activity: Activity,
        enabled: Boolean,
        gameId: String = DEFAULT_UNITY_GAME_ID,
        placementId: String = DEFAULT_UNITY_INTERSTITIAL_PLACEMENT_ID,
        testMode: Boolean = false,
        onFinished: (() -> Unit)? = null
    ) {
        if (!enabled) {
            onFinished?.invoke()
            return
        }
        val resolvedGameId = resolveUnityGameId(gameId)
        val resolvedPlacement = resolveUnityPlacementId(placementId, DEFAULT_UNITY_INTERSTITIAL_PLACEMENT_ID)
        if (resolvedGameId.isBlank() || resolvedPlacement.isBlank()) {
            onFinished?.invoke()
            return
        }

        val showNow: (String) -> Unit = { readyPlacement ->
            try {
                UnityAds.show(
                    activity,
                    readyPlacement,
                    UnityAdsShowOptions(),
                    object : IUnityAdsShowListener {
                        override fun onUnityAdsShowStart(id: String) {
                            Log.d(TAG, "Unity Interstitial started: $id")
                        }

                        override fun onUnityAdsShowClick(id: String) {
                            Log.d(TAG, "Unity Interstitial clicked: $id")
                        }

                        override fun onUnityAdsShowComplete(
                            id: String,
                            state: UnityAds.UnityAdsShowCompletionState
                        ) {
                            scope.launch(Dispatchers.Main) {
                                loadedInterstitialPlacementId = null
                                preloadUnityInterstitial(activity, resolvedGameId, resolvedPlacement, testMode)
                                onFinished?.invoke()
                            }
                        }

                        override fun onUnityAdsShowFailure(
                            id: String,
                            error: UnityAds.UnityAdsShowError,
                            message: String
                        ) {
                            scope.launch(Dispatchers.Main) {
                                loadedInterstitialPlacementId = null
                                Log.w(TAG, "Unity Interstitial show failure ($error): $message")
                                onFinished?.invoke()
                            }
                        }
                    }
                )
            } catch (t: Throwable) {
                loadedInterstitialPlacementId = null
                Log.w(TAG, "Unity Interstitial show error: ${t.message}", t)
                onFinished?.invoke()
            }
        }

        val cached = loadedInterstitialPlacementId
        if (cached == resolvedPlacement && UnityAds.isInitialized) {
            showNow(cached)
            return
        }

        loadingInterstitialPlacementId = resolvedPlacement
        initializeUnityAds(
            context = activity.applicationContext,
            gameId = resolvedGameId,
            testMode = testMode,
            onError = {
                loadingInterstitialPlacementId = null
                onFinished?.invoke()
            }
        ) {
            if (!UnityAds.isInitialized || resolvedPlacement.isBlank()) {
                loadingInterstitialPlacementId = null
                onFinished?.invoke()
                return@initializeUnityAds
            }
            try {
                UnityAds.load(
                    resolvedPlacement,
                    object : IUnityAdsLoadListener {
                        override fun onUnityAdsAdLoaded(loadedId: String) {
                            scope.launch(Dispatchers.Main) {
                                loadingInterstitialPlacementId = null
                                loadedInterstitialPlacementId = loadedId
                                showNow(loadedId)
                            }
                        }

                        override fun onUnityAdsFailedToLoad(
                            failedId: String,
                            error: UnityAds.UnityAdsLoadError,
                            message: String
                        ) {
                            scope.launch(Dispatchers.Main) {
                                loadingInterstitialPlacementId = null
                                loadedInterstitialPlacementId = null
                                Log.w(TAG, "Unity Interstitial load error ($error): $message")
                                onFinished?.invoke()
                            }
                        }
                    }
                )
            } catch (t: Throwable) {
                loadingInterstitialPlacementId = null
                onFinished?.invoke()
            }
        }
    }

    private companion object {
        const val TAG = "RewardedAdManager"
        val AD_UNIT_ID_REGEX = Regex("^ca-app-pub-[0-9]+/[0-9]+$")
    }
}
