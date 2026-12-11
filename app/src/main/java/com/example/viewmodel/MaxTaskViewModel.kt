package com.example.viewmodel

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ads.RewardedAdLoadState
import com.example.data.ads.RewardedAdManager
import com.example.data.model.AdClaim
import com.example.data.model.Announcement
import com.example.data.model.AppSettings
import com.example.data.model.PayoutRequest
import com.example.data.model.PayoutTier
import com.example.data.model.PromoBanner
import com.example.data.model.RedeemRedemption
import com.example.data.model.ReferralRecord
import com.example.data.model.TaskItem
import com.example.data.model.TaskSubmission
import com.example.data.model.UiState
import com.example.data.model.UserNotification
import com.example.data.model.UserProfile
import com.example.data.model.WalletTransaction
import com.example.data.model.WithdrawalRequest
import com.example.data.repository.MaxTaskRepository
import com.example.data.repository.friendlyFirestoreMessage
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface WalletSuccessEvent {
    data class CodeRedeemed(val code: String, val rewardCoins: Long) : WalletSuccessEvent
    data class WithdrawalSubmitted(val upiId: String, val amountCoins: Long) : WalletSuccessEvent
    data class PayoutSubmitted(
        val type: String,
        val tierLabel: String,
        val coins: Long,
        val destination: String
    ) : WalletSuccessEvent
}

class MaxTaskViewModel(
    private val repository: MaxTaskRepository,
    val currentUserId: String,
    val adManager: RewardedAdManager
) : ViewModel() {

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _errorToast = MutableStateFlow<String?>(null)
    val errorToast: StateFlow<String?> = _errorToast.asStateFlow()

    private val _actionBusy = MutableStateFlow(false)
    val actionBusy: StateFlow<Boolean> = _actionBusy.asStateFlow()

    private val _walletSuccessEvent = MutableStateFlow<WalletSuccessEvent?>(null)
    val walletSuccessEvent: StateFlow<WalletSuccessEvent?> = _walletSuccessEvent.asStateFlow()

    val adLoadState: StateFlow<RewardedAdLoadState> = adManager.state

    val profileState: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId).toSafeUiState("Failed to load profile")

    val settingsState: StateFlow<UiState<AppSettings>> =
        repository.observeAppSettings(currentUserId).toSafeUiState("Failed to load app settings")

    val tasksState: StateFlow<UiState<List<TaskItem>>> =
        repository.observeActiveTasks(currentUserId).toSafeUiState("Failed to load tasks")

    val submissionsState: StateFlow<UiState<List<TaskSubmission>>> =
        repository.observeUserSubmissions(currentUserId).toSafeUiState("Failed to load task submissions")

    val adClaimsState: StateFlow<UiState<List<AdClaim>>> =
        repository.observeUserAdClaims(currentUserId).toSafeUiState("Failed to load daily ads")

    val referralsState: StateFlow<UiState<List<ReferralRecord>>> =
        repository.observeUserReferrals(currentUserId).toSafeUiState("Failed to load referrals")

    val myReferralClaimState: StateFlow<UiState<ReferralRecord?>> =
        repository.observeMyReferralClaim(currentUserId).toSafeUiState("Failed to load referral status")

    val withdrawalsState: StateFlow<UiState<List<WithdrawalRequest>>> =
        repository.observeUserWithdrawals(currentUserId).toSafeUiState("Failed to load withdrawals")

    val payoutRequestsState: StateFlow<UiState<List<PayoutRequest>>> =
        repository.observeUserPayoutRequests(currentUserId).toSafeUiState("Failed to load payout history")

    val transactionsState: StateFlow<UiState<List<WalletTransaction>>> =
        repository.observeUserTransactions(currentUserId).toSafeUiState("Failed to load transactions")

    val redemptionsState: StateFlow<UiState<List<RedeemRedemption>>> =
        repository.observeUserRedemptions(currentUserId).toSafeUiState("Failed to load redeem history")

    val bannersState: StateFlow<UiState<List<PromoBanner>>> =
        repository.observeActiveBanners(currentUserId).toSafeUiState("Failed to load banners")

    val announcementsState: StateFlow<UiState<List<Announcement>>> =
        repository.observeActiveAnnouncements(currentUserId).toSafeUiState("Failed to load announcements")

    val notificationsState: StateFlow<UiState<List<UserNotification>>> =
        repository.observeUserNotifications(currentUserId).toSafeUiState("Failed to load notifications")

    init {
        viewModelScope.launch {
            val result = repository.ensureUserProfileExists()
            result.onFailure { err ->
                val message = friendlyFirestoreMessage(
                    err,
                    "Signed in, but could not sync your profile with Firestore."
                )
                _statusBanner.value = message
                _errorToast.value = message
            }
        }
    }

    fun todayDateKey(): String = repository.currentDateKeyUtc()

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun clearErrorToast() {
        _errorToast.value = null
    }

    fun clearWalletSuccessEvent() {
        _walletSuccessEvent.value = null
    }

    fun showMessage(message: String) {
        _statusBanner.value = message
    }

    fun syncUnityConfiguration(context: Context, settings: AppSettings) {
        if (settingsState.value is UiState.Loading) return
        val cleanGameId = settings.effectiveUnityGameId().trim().ifBlank {
            com.example.data.model.DEFAULT_UNITY_GAME_ID
        }
        val cleanInterstitialId = settings.effectiveUnityInterstitialPlacementId().trim().ifBlank {
            com.example.data.model.DEFAULT_UNITY_INTERSTITIAL_PLACEMENT_ID
        }
        adManager.syncUnityConfiguration(
            context = context,
            gameId = cleanGameId,
            testMode = settings.effectiveUnityTestMode()
        )
        if (settings.enableUnityInterstitial) {
            adManager.preloadUnityInterstitial(
                context = context,
                gameId = cleanGameId,
                placementId = cleanInterstitialId,
                testMode = settings.effectiveUnityTestMode()
            )
        }
    }

    fun showUnityInterstitialIfEnabled(
        activity: Activity,
        onFinished: (() -> Unit)? = null
    ) {
        val settings = (settingsState.value as? UiState.Success)?.data ?: AppSettings()
        adManager.showUnityInterstitialIfEnabled(
            activity = activity,
            enabled = settings.enableUnityInterstitial,
            gameId = settings.effectiveUnityGameId(),
            placementId = settings.effectiveUnityInterstitialPlacementId(),
            testMode = settings.effectiveUnityTestMode(),
            onFinished = onFinished
        )
    }

    fun preloadRewardedAd(
        context: Context,
        allowFallbackWhileLoading: Boolean = false
    ) {
        val currentSettingsState = settingsState.value
        if (!allowFallbackWhileLoading && currentSettingsState is UiState.Loading) {
            return
        }
        val settings = (currentSettingsState as? UiState.Success)?.data ?: AppSettings()
        if (!settings.adsEnabled) return
        val today = todayDateKey()
        val claims = (adClaimsState.value as? UiState.Success)?.data.orEmpty()
        val todayCount = claims.count { it.dateKey == today }
        val customData = "${today}_${todayCount + 1}"
        val cleanUnityGameId = settings.effectiveUnityGameId().trim().ifBlank {
            com.example.data.model.DEFAULT_UNITY_GAME_ID
        }
        val cleanUnityPlacement = settings.effectiveUnityPlacementId().trim().ifBlank {
            com.example.data.model.DEFAULT_UNITY_REWARDED_PLACEMENT_ID
        }
        adManager.loadRewardedAd(
            context = context,
            activeProvider = settings.normalizedAdProvider(),
            admobAdUnitId = settings.effectiveRewardedAdUnitId(),
            unityGameId = cleanUnityGameId,
            unityPlacementId = cleanUnityPlacement,
            unityTestMode = settings.effectiveUnityTestMode(),
            admobTestMode = settings.admobTestMode,
            userId = currentUserId,
            customSessionData = customData
        )
    }

    fun watchRewardedAd(activity: Activity) {
        val profile = (profileState.value as? UiState.Success)?.data
        if (profile?.accountBlocked == true) {
            _statusBanner.value = "Account restricted. Contact support."
            return
        }
        val settings = (settingsState.value as? UiState.Success)?.data ?: AppSettings()
        if (!settings.adsEnabled) {
            _statusBanner.value = "Daily rewarded ads are currently paused by admin."
            return
        }
        val today = todayDateKey()
        val todayCount = (adClaimsState.value as? UiState.Success)?.data
            ?.count { it.dateKey == today } ?: 0
        if (todayCount >= settings.dailyAdLimit) {
            _statusBanner.value = "Daily ad limit reached (${settings.dailyAdLimit}/${settings.dailyAdLimit}). Resets at midnight UTC."
            return
        }

        adManager.showRewardedAd(
            activity = activity,
            onEarnedReward = { unitOrPlacementId, verificationSource ->
                viewModelScope.launch {
                    _actionBusy.value = true
                    val result = repository.recordVerifiedAdCompletion(
                        adUnitId = unitOrPlacementId,
                        verificationSource = verificationSource,
                        settings = settings,
                        completedTodayCount = todayCount
                    )
                    _actionBusy.value = false
                    result.onSuccess { claim ->
                        val creditMsg = "+${claim.rewardCoins} Coins credited to your wallet!"
                        _statusBanner.value = creditMsg
                        _errorToast.value = creditMsg
                        preloadRewardedAd(activity)
                    }.onFailure { err ->
                        val errMsg = friendlyFirestoreMessage(err, "Could not credit ad reward.")
                        _statusBanner.value = errMsg
                        _errorToast.value = errMsg
                    }
                }
            },
            onDismissedWithoutReward = {
                _statusBanner.value = "Ad closed before completion — watch the full rewarded ad to earn coins."
                preloadRewardedAd(activity)
            },
            onFailedToShow = { reason ->
                _statusBanner.value = reason
                preloadRewardedAd(activity)
            }
        )
    }

    fun submitTask(task: TaskItem, proofText: String, proofUrl: String?) {
        val profile = (profileState.value as? UiState.Success)?.data
        if (profile == null) {
            _statusBanner.value = "Profile still loading. Please retry."
            return
        }
        viewModelScope.launch {
            _actionBusy.value = true
            val result = repository.submitTaskProof(task, profile, proofText, proofUrl)
            _actionBusy.value = false
            result.onSuccess {
                _statusBanner.value = "Proof submitted for \"${task.title}\" — awaiting admin review."
            }.onFailure { err ->
                _statusBanner.value = friendlyFirestoreMessage(err, "Task submission failed.")
            }
        }
    }

    fun applyReferralCode(code: String) {
        val profile = (profileState.value as? UiState.Success)?.data
        val settings = (settingsState.value as? UiState.Success)?.data ?: AppSettings()
        if (profile == null) {
            _statusBanner.value = "Profile still loading. Please retry."
            return
        }
        viewModelScope.launch {
            _actionBusy.value = true
            val result = repository.applyReferralCode(code, profile, settings)
            _actionBusy.value = false
            result.onSuccess {
                _statusBanner.value = "Referral code applied! Bonus will credit after verification."
            }.onFailure { err ->
                _statusBanner.value = friendlyFirestoreMessage(err, "Could not apply referral code.")
            }
        }
    }

    fun redeemCode(codeInput: String) {
        val profile = (profileState.value as? UiState.Success)?.data
        val settings = (settingsState.value as? UiState.Success)?.data ?: AppSettings()
        if (profile == null) {
            _statusBanner.value = "Profile still loading. Please retry."
            return
        }
        viewModelScope.launch {
            _actionBusy.value = true
            val result = repository.redeemCode(codeInput, profile, settings)
            _actionBusy.value = false
            result.onSuccess { record ->
                _walletSuccessEvent.value = WalletSuccessEvent.CodeRedeemed(
                    code = record.code,
                    rewardCoins = record.rewardCoins
                )
            }.onFailure { err ->
                _statusBanner.value = friendlyFirestoreMessage(err, "Redeem code could not be verified.")
            }
        }
    }

    fun requestWithdrawal(upiId: String, amountText: String) {
        val profile = (profileState.value as? UiState.Success)?.data
        val settings = (settingsState.value as? UiState.Success)?.data ?: AppSettings()
        if (profile == null) {
            _statusBanner.value = "Profile still loading. Please retry."
            return
        }
        val amount = amountText.trim().toLongOrNull()
        if (amount == null || amount <= 0L) {
            _statusBanner.value = "Enter a valid coin amount to withdraw."
            return
        }
        viewModelScope.launch {
            _actionBusy.value = true
            val result = repository.requestWithdrawal(upiId, amount, profile, settings)
            _actionBusy.value = false
            result.onSuccess { req ->
                _walletSuccessEvent.value = WalletSuccessEvent.WithdrawalSubmitted(
                    upiId = req.upiId,
                    amountCoins = req.amountCoins
                )
            }.onFailure { err ->
                _statusBanner.value = friendlyFirestoreMessage(err, "Withdrawal request failed.")
            }
        }
    }

    fun submitRedeemCodePayout(tier: PayoutTier, deliveryContact: String) {
        val profile = (profileState.value as? UiState.Success)?.data
        val settings = (settingsState.value as? UiState.Success)?.data ?: AppSettings()
        if (profile == null) {
            _statusBanner.value = "Profile still loading. Please retry."
            return
        }
        viewModelScope.launch {
            _actionBusy.value = true
            val result = repository.submitRedeemCodePayout(tier, deliveryContact, profile, settings)
            _actionBusy.value = false
            result.onSuccess { req ->
                _walletSuccessEvent.value = WalletSuccessEvent.PayoutSubmitted(
                    type = req.type,
                    tierLabel = req.tier,
                    coins = req.coins,
                    destination = req.deliveryContact ?: req.userEmail
                )
            }.onFailure { err ->
                _statusBanner.value = friendlyFirestoreMessage(err, "Redeem Code withdrawal failed.")
            }
        }
    }

    fun submitUpiPayout(tier: PayoutTier, upiId: String) {
        val profile = (profileState.value as? UiState.Success)?.data
        val settings = (settingsState.value as? UiState.Success)?.data ?: AppSettings()
        if (profile == null) {
            _statusBanner.value = "Profile still loading. Please retry."
            return
        }
        viewModelScope.launch {
            _actionBusy.value = true
            val result = repository.submitUpiPayout(tier, upiId, profile, settings)
            _actionBusy.value = false
            result.onSuccess { req ->
                _walletSuccessEvent.value = WalletSuccessEvent.PayoutSubmitted(
                    type = req.type,
                    tierLabel = req.tier,
                    coins = req.coins,
                    destination = req.upiId.orEmpty()
                )
            }.onFailure { err ->
                _statusBanner.value = friendlyFirestoreMessage(err, "UPI Cash withdrawal failed.")
            }
        }
    }

    fun updateDisplayName(newName: String) {
        viewModelScope.launch {
            _actionBusy.value = true
            val result = repository.updateDisplayName(newName)
            _actionBusy.value = false
            result.onSuccess {
                _statusBanner.value = "Profile display name updated."
            }.onFailure { err ->
                _statusBanner.value = friendlyFirestoreMessage(err, "Failed to update display name.")
            }
        }
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch {
            repository.markNotificationRead(notificationId)
        }
    }

    /**
     * Two-tier Flow error unwrapping: preserves true coroutine CancellationException
     * while unwrapping Firestore snapshot cancellation into UiState.Error.
     */
    private fun <T> Flow<T>.toSafeUiState(fallbackError: String): StateFlow<UiState<T>> {
        return map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, fallbackError, rootError)
                emit(UiState.Error(friendlyFirestoreMessage(rootError, fallbackError)))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )
    }

    private companion object {
        const val TAG = "MaxTaskVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
