package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AdClaim
import com.example.data.model.AdminSecurityConfig
import com.example.data.model.Announcement
import com.example.data.model.AppSettings
import com.example.data.model.PayoutRequest
import com.example.data.model.PromoBanner
import com.example.data.model.RedeemCode
import com.example.data.model.RedeemRedemption
import com.example.data.model.ReferralRecord
import com.example.data.model.TaskItem
import com.example.data.model.TaskSubmission
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.WalletTransaction
import com.example.data.model.WithdrawalRequest
import com.example.data.repository.AdminGateCheckResult
import com.example.data.repository.AdminRepository
import com.example.data.repository.friendlyFirestoreMessage
import com.example.data.security.AdminCrypto
import com.google.firebase.firestore.FirebaseFirestoreException
import java.util.Date
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface AdminSessionState {
    data object Checking : AdminSessionState
    data object Unauthorized : AdminSessionState
    data object NeedsInitialPasswordSetup : AdminSessionState
    data class Locked(val config: AdminSecurityConfig) : AdminSessionState
    data class MustChangePassword(val config: AdminSecurityConfig) : AdminSessionState
    data object Unlocked : AdminSessionState
    data class Error(val message: String) : AdminSessionState
}

class AdminViewModel(
    private val adminRepository: AdminRepository,
    private val adminUid: String
) : ViewModel() {

    private val _sessionState = MutableStateFlow<AdminSessionState>(AdminSessionState.Checking)
    val sessionState: StateFlow<AdminSessionState> = _sessionState.asStateFlow()

    private val _feedback = MutableStateFlow<String?>(null)
    val feedback: StateFlow<String?> = _feedback.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    val allUsers: StateFlow<UiState<List<UserProfile>>> =
        adminRepository.observeAllUsers(adminUid).toSafeAdminState("Failed to load users")

    val allTasks: StateFlow<UiState<List<TaskItem>>> =
        adminRepository.observeAllTasks(adminUid).toSafeAdminState("Failed to load tasks")

    val allSubmissions: StateFlow<UiState<List<TaskSubmission>>> =
        adminRepository.observeAllSubmissions(adminUid).toSafeAdminState("Failed to load submissions")

    val allAdClaims: StateFlow<UiState<List<AdClaim>>> =
        adminRepository.observeAllAdClaims(adminUid).toSafeAdminState("Failed to load ad claims")

    val allReferrals: StateFlow<UiState<List<ReferralRecord>>> =
        adminRepository.observeAllReferrals(adminUid).toSafeAdminState("Failed to load referrals")

    val allWithdrawals: StateFlow<UiState<List<WithdrawalRequest>>> =
        adminRepository.observeAllWithdrawals(adminUid).toSafeAdminState("Failed to load withdrawals")

    val allPayoutRequests: StateFlow<UiState<List<PayoutRequest>>> =
        adminRepository.observeAllPayoutRequests(adminUid).toSafeAdminState("Failed to load payout requests")

    val allTransactions: StateFlow<UiState<List<WalletTransaction>>> =
        adminRepository.observeAllTransactions(adminUid).toSafeAdminState("Failed to load transactions")

    val allBanners: StateFlow<UiState<List<PromoBanner>>> =
        adminRepository.observeAllBanners(adminUid).toSafeAdminState("Failed to load banners")

    val allAnnouncements: StateFlow<UiState<List<Announcement>>> =
        adminRepository.observeAllAnnouncements(adminUid).toSafeAdminState("Failed to load announcements")

    val allRedeemCodes: StateFlow<UiState<List<RedeemCode>>> =
        adminRepository.observeAllRedeemCodes(adminUid).toSafeAdminState("Failed to load redeem codes")

    val allRedeemRedemptions: StateFlow<UiState<List<RedeemRedemption>>> =
        adminRepository.observeAllRedeemRedemptions(adminUid).toSafeAdminState("Failed to load redeem history")

    init {
        verifyAdminGate()
    }

    fun clearFeedback() {
        _feedback.value = null
    }

    fun showFeedback(message: String) {
        _feedback.value = message
    }

    fun verifyAdminGate() {
        viewModelScope.launch {
            _sessionState.value = AdminSessionState.Checking
            when (val res = adminRepository.checkAdminGate()) {
                AdminGateCheckResult.Unauthorized -> _sessionState.value = AdminSessionState.Unauthorized
                AdminGateCheckResult.NeedsInitialSetup -> _sessionState.value = AdminSessionState.NeedsInitialPasswordSetup
                is AdminGateCheckResult.ReadyForPassword -> _sessionState.value = AdminSessionState.Locked(res.config)
                is AdminGateCheckResult.Error -> _sessionState.value = AdminSessionState.Error(res.message)
            }
        }
    }

    /**
     * One-time authorized admin vault initialization: stores a salted PBKDF2-HMAC-SHA256 hash
     * in Firestore /admin_security/config with mustChangePassword = true so first login enforces rotation.
     */
    fun initializeAdminVaultPassword(initialPassword: String, confirmPassword: String) {
        if (initialPassword.length < 6) {
            _feedback.value = "Password must be at least 6 characters."
            return
        }
        if (initialPassword != confirmPassword) {
            _feedback.value = "Passwords do not match."
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val res = withContext(Dispatchers.Default) {
                adminRepository.saveAdminPassword(initialPassword, mustChangeAfterLogin = true)
            }
            _busy.value = false
            res.onSuccess { cfg ->
                _feedback.value = "Admin vault initialized securely. Sign in with your password to rotate and unlock."
                _sessionState.value = AdminSessionState.Locked(cfg)
            }.onFailure { err ->
                _feedback.value = friendlyFirestoreMessage(err, "Failed to initialize admin vault.")
            }
        }
    }

    fun unlockAdminVault(candidatePassword: String) {
        val current = _sessionState.value as? AdminSessionState.Locked ?: return
        if (candidatePassword.isBlank()) {
            _feedback.value = "Enter your admin password."
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val valid = withContext(Dispatchers.Default) {
                AdminCrypto.verifyPassword(
                    candidate = candidatePassword,
                    expectedHashHex = current.config.passwordHash,
                    saltHex = current.config.passwordSalt,
                    iterations = current.config.iterations.toInt()
                )
            }
            _busy.value = false
            if (!valid) {
                _feedback.value = "Incorrect admin password."
            } else if (current.config.mustChangePassword) {
                _feedback.value = "First login verified — please set a new permanent admin password."
                _sessionState.value = AdminSessionState.MustChangePassword(current.config)
            } else {
                _feedback.value = null
                _sessionState.value = AdminSessionState.Unlocked
            }
        }
    }

    fun rotateAdminPassword(newPassword: String, confirmPassword: String) {
        if (newPassword.length < 8) {
            _feedback.value = "New permanent password must be at least 8 characters."
            return
        }
        if (newPassword != confirmPassword) {
            _feedback.value = "Confirmation password does not match."
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val res = withContext(Dispatchers.Default) {
                adminRepository.saveAdminPassword(newPassword, mustChangeAfterLogin = false)
            }
            _busy.value = false
            res.onSuccess {
                _feedback.value = "Admin password updated! Command Center unlocked."
                _sessionState.value = AdminSessionState.Unlocked
            }.onFailure { err ->
                _feedback.value = friendlyFirestoreMessage(err, "Failed to update password.")
            }
        }
    }

    // --- ADMIN CONTROLS ---

    fun toggleUserBlocked(user: UserProfile) {
        runAdminAction(if (user.accountBlocked) "User unblocked." else "User blocked.") {
            adminRepository.setUserBlocked(user.id, !user.accountBlocked)
        }
    }

    fun adjustWallet(userId: String, amountCoins: Long, credit: Boolean, reason: String) {
        runAdminAction(if (credit) "+$amountCoins coins credited." else "-$amountCoins coins deducted.") {
            adminRepository.adjustUserWallet(userId, amountCoins, credit, reason)
        }
    }

    fun saveTask(
        existingTaskId: String?,
        title: String,
        description: String,
        instructions: String,
        category: String,
        rewardCoins: Long,
        maxCompletions: Long,
        actionUrl: String?,
        active: Boolean
    ) {
        runAdminAction(if (existingTaskId == null) "Task created." else "Task updated.") {
            adminRepository.saveTask(
                existingTaskId = existingTaskId,
                title = title,
                description = description,
                instructions = instructions,
                category = category,
                rewardCoins = rewardCoins,
                maxCompletions = maxCompletions,
                actionUrl = actionUrl,
                active = active
            )
        }
    }

    fun toggleTaskActive(task: TaskItem) {
        runAdminAction(if (task.active) "Task disabled." else "Task enabled.") {
            adminRepository.toggleTaskActive(task.id, !task.active)
        }
    }

    fun deleteTask(taskId: String) {
        runAdminAction("Task deleted.") { adminRepository.deleteTask(taskId) }
    }

    fun reviewSubmission(submission: TaskSubmission, approve: Boolean, note: String = "") {
        runAdminAction(if (approve) "Submission approved & wallet credited!" else "Submission rejected.") {
            adminRepository.reviewTaskSubmission(submission, approve, note)
        }
    }

    fun reviewAdClaim(claim: AdClaim, credit: Boolean) {
        runAdminAction(if (credit) "Ad reward verified & credited." else "Ad claim rejected.") {
            adminRepository.reviewAdClaim(claim, credit)
        }
    }

    fun reviewReferral(referral: ReferralRecord, approve: Boolean, bonusCoins: Long) {
        runAdminAction(if (approve) "Referral approved & bonus credited!" else "Referral declined.") {
            adminRepository.reviewReferral(referral, approve, bonusCoins)
        }
    }

    fun createRedeemCode(
        code: String,
        rewardCoins: Long,
        maxUses: Long,
        expiresAt: Date,
        note: String?,
        active: Boolean
    ) {
        runAdminAction("Redeem code ${code.trim().uppercase()} created!") {
            adminRepository.createRedeemCode(code, rewardCoins, maxUses, expiresAt, note, active)
        }
    }

    fun toggleRedeemCodeActive(item: RedeemCode) {
        runAdminAction(if (item.active) "Code ${item.code} disabled." else "Code ${item.code} enabled.") {
            adminRepository.toggleRedeemCodeActive(item.code, !item.active)
        }
    }

    fun deleteRedeemCode(code: String) {
        runAdminAction("Redeem code $code deleted.") {
            adminRepository.deleteRedeemCode(code)
        }
    }

    fun updateWithdrawalStatus(
        request: WithdrawalRequest,
        nextStatus: String,
        note: String = "",
        paymentReference: String? = null
    ) {
        val msg = when (nextStatus) {
            "APPROVED" -> "Withdrawal approved — queued for manual UPI transfer."
            "PROCESSING" -> "Withdrawal marked as Processing."
            "PAID" -> "UPI payout confirmed as Paid!"
            else -> "Withdrawal rejected and reserved coins refunded."
        }
        runAdminAction(msg) {
            adminRepository.updateWithdrawalStatus(request, nextStatus, note, paymentReference)
        }
    }

    fun reviewWithdrawal(request: WithdrawalRequest, approve: Boolean, note: String = "") {
        updateWithdrawalStatus(
            request = request,
            nextStatus = if (approve) "APPROVED" else "REJECTED",
            note = note
        )
    }

    fun completeRedeemCodePayout(request: PayoutRequest, redeemCode: String, note: String = "") {
        runAdminAction("Redeem Code sent & ${request.tier} payout marked COMPLETED!") {
            adminRepository.completeRedeemCodePayout(request, redeemCode, note)
        }
    }

    fun completeUpiPayout(request: PayoutRequest, utr: String?, note: String = "") {
        runAdminAction("UPI Cash ${request.tier} marked Paid & COMPLETED!") {
            adminRepository.completeUpiPayout(request, utr, note)
        }
    }

    fun rejectAndRefundPayout(request: PayoutRequest, note: String = "") {
        runAdminAction("Payout rejected & ${request.coins} coins refunded to user!") {
            adminRepository.rejectAndRefundPayout(request, note)
        }
    }

    fun saveBanner(
        existingId: String?,
        title: String,
        subtitle: String,
        badge: String,
        actionLabel: String,
        actionUrl: String?,
        bannerType: String,
        themeStyle: String,
        active: Boolean,
        priority: Long
    ) {
        runAdminAction(if (existingId == null) "Banner published." else "Banner updated.") {
            adminRepository.saveBanner(
                existingId = existingId,
                title = title,
                subtitle = subtitle,
                badge = badge,
                actionLabel = actionLabel,
                actionUrl = actionUrl,
                bannerType = bannerType,
                themeStyle = themeStyle,
                active = active,
                priority = priority
            )
        }
    }

    fun deleteBanner(bannerId: String) {
        runAdminAction("Banner removed.") { adminRepository.deleteBanner(bannerId) }
    }

    fun publishAnnouncement(title: String, body: String, category: String) {
        runAdminAction("Announcement broadcast to all users!") {
            adminRepository.publishAnnouncement(title, body, category)
        }
    }

    fun deleteAnnouncement(id: String) {
        runAdminAction("Announcement deleted.") { adminRepository.deleteAnnouncement(id) }
    }

    fun saveAppSettings(settings: AppSettings) {
        runAdminAction("Global app settings saved live!") {
            adminRepository.saveAppSettings(settings)
        }
    }

    private fun runAdminAction(successMsg: String, block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            _busy.value = true
            val res = block()
            _busy.value = false
            res.onSuccess {
                _feedback.value = successMsg
            }.onFailure { err ->
                _feedback.value = friendlyFirestoreMessage(err, "Admin action failed.")
            }
        }
    }

    private fun <T> Flow<T>.toSafeAdminState(fallback: String): StateFlow<UiState<T>> {
        return map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, fallback, rootError)
                emit(UiState.Error(friendlyFirestoreMessage(rootError, fallback)))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )
    }

    private companion object {
        const val TAG = "AdminVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
