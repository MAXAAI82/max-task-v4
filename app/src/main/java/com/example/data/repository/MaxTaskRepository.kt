package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.AdClaim
import com.example.data.model.Announcement
import com.example.data.model.AppSettings
import com.example.data.model.DEFAULT_TEST_REWARDED_AD_UNIT_ID
import com.example.data.model.PAYOUT_TIERS
import com.example.data.model.PayoutRequest
import com.example.data.model.PayoutTier
import com.example.data.model.PromoBanner
import com.example.data.model.RedeemRedemption
import com.example.data.model.ReferralRecord
import com.example.data.model.TaskItem
import com.example.data.model.TaskSubmission
import com.example.data.model.UserNotification
import com.example.data.model.UserProfile
import com.example.data.model.WalletTransaction
import com.example.data.model.WithdrawalRequest
import com.example.data.security.AdminCrypto
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class MaxTaskRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun currentDateKeyUtc(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return sdf.format(Date())
    }

    /**
     * Ensures the authenticated Google user has a Firestore profile at /users/{uid}
     * and a public referral lookup document at /referral_codes/{code}.
     */
    suspend fun ensureUserProfileExists(): Result<UserProfile> {
        var path = "users/unauthenticated"
        return try {
            val user = auth.currentUser
                ?: throw IllegalStateException("User must be signed in with Google.")
            val uid = user.uid
            path = "users/$uid"
            val userRef = db.collection("users").document(uid)
            val snap = userRef.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: UserProfile(userId = uid)
                val latestName = user.displayName?.trim()?.take(60)?.takeIf { it.isNotBlank() }
                val latestPhoto = user.photoUrl?.toString()?.take(500)
                if (!existing.accountBlocked) {
                    val updates = mutableMapOf<String, Any>()
                    if (latestName != null && latestName != existing.displayName) {
                        updates["displayName"] = latestName
                    }
                    if (latestPhoto != null && latestPhoto != existing.photoUrl) {
                        updates["photoUrl"] = latestPhoto
                    }
                    if (updates.isNotEmpty()) {
                        updates["updatedAt"] = FieldValue.serverTimestamp()
                        try {
                            userRef.update(updates).await()
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            handleFirestoreError(e, OperationType.UPDATE, path)
                        }
                    }
                }
                // Ensure referral code lookup exists
                if (existing.referralCode.isNotBlank()) {
                    ensureReferralLookup(existing.referralCode, uid, latestName ?: existing.displayName)
                }
                return Result.success(existing)
            }

            val displayName = (user.displayName?.trim()?.take(60))
                ?.takeIf { it.isNotBlank() } ?: "MaxTask Member"
            val email = (user.email?.trim()?.take(120))
                ?.takeIf { it.length >= 3 } ?: "$uid@maxtask.app"
            val photoUrl = user.photoUrl?.toString()?.take(500)
            val referralCode = AdminCrypto.generateReferralCode(uid)

            val payload = mapOf(
                "userId" to uid,
                "displayName" to displayName,
                "email" to email,
                "photoUrl" to photoUrl,
                "referralCode" to referralCode,
                "availableBalance" to 0L,
                "reservedBalance" to 0L,
                "totalEarned" to 0L,
                "totalReferralEarnings" to 0L,
                "adsCompletedTotal" to 0L,
                "accountBlocked" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            userRef.set(payload).await()
            ensureReferralLookup(referralCode, uid, displayName)

            val created = UserProfile(
                id = uid,
                userId = uid,
                displayName = displayName,
                email = email,
                photoUrl = photoUrl,
                referralCode = referralCode
            )
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    private suspend fun ensureReferralLookup(code: String, uid: String, ownerName: String) {
        val codeRef = db.collection("referral_codes").document(code)
        try {
            val snap = codeRef.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "code" to code,
                    "ownerUid" to uid,
                    "ownerName" to ownerName.take(60).ifBlank { "Member" },
                    "createdAt" to FieldValue.serverTimestamp()
                )
                codeRef.set(payload).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "referral_codes/$code")
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    logStreamErrorIfAuthenticated(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    fun observeAppSettings(userId: String): Flow<AppSettings> = flow {
        val path = "app_settings/global"
        emitAll(
            db.collection("app_settings").document("global")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            AppSettings::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: AppSettings()
                    } else AppSettings()
                }
                .catch { error ->
                    logStreamErrorIfAuthenticated(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    fun observeActiveTasks(userId: String): Flow<List<TaskItem>> = flow {
        val path = "tasks"
        emitAll(
            db.collection("tasks")
                .whereEqualTo("active", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        TaskItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfAuthenticated(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeUserSubmissions(userId: String): Flow<List<TaskSubmission>> = flow {
        val path = "task_submissions"
        emitAll(
            db.collection("task_submissions")
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        TaskSubmission::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfAuthenticated(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeUserAdClaims(userId: String): Flow<List<AdClaim>> = flow {
        val path = "ad_claims"
        emitAll(
            db.collection("ad_claims")
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        AdClaim::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfAuthenticated(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeUserReferrals(userId: String): Flow<List<ReferralRecord>> = flow {
        val path = "referrals"
        emitAll(
            db.collection("referrals")
                .whereEqualTo("referrerUid", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        ReferralRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfAuthenticated(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeMyReferralClaim(userId: String): Flow<ReferralRecord?> = flow {
        val path = "referrals/$userId"
        emitAll(
            db.collection("referrals").document(userId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            ReferralRecord::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    logStreamErrorIfAuthenticated(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    fun observeUserWithdrawals(userId: String): Flow<List<WithdrawalRequest>> = flow {
        val path = "withdrawals"
        emitAll(
            db.collection("withdrawals")
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        WithdrawalRequest::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfAuthenticated(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeUserPayoutRequests(userId: String): Flow<List<PayoutRequest>> = flow {
        val path = "payout_requests"
        emitAll(
            db.collection("payout_requests")
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        PayoutRequest::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfAuthenticated(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeUserTransactions(userId: String): Flow<List<WalletTransaction>> = flow {
        val path = "transactions"
        emitAll(
            db.collection("transactions")
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        WalletTransaction::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfAuthenticated(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeUserRedemptions(userId: String): Flow<List<RedeemRedemption>> = flow {
        val path = "redeem_redemptions"
        emitAll(
            db.collection("redeem_redemptions")
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        RedeemRedemption::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfAuthenticated(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeActiveBanners(userId: String): Flow<List<PromoBanner>> = flow {
        val path = "banners"
        emitAll(
            db.collection("banners")
                .whereEqualTo("active", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        PromoBanner::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.priority }
                }
                .catch { error ->
                    logStreamErrorIfAuthenticated(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeActiveAnnouncements(userId: String): Flow<List<Announcement>> = flow {
        val path = "announcements"
        emitAll(
            db.collection("announcements")
                .whereEqualTo("active", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        Announcement::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfAuthenticated(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeUserNotifications(userId: String): Flow<List<UserNotification>> = flow {
        val path = "users/$userId/notifications"
        emitAll(
            db.collection("users").document(userId).collection("notifications")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        UserNotification::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfAuthenticated(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    suspend fun updateDisplayName(newName: String): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            val cleaned = newName.trim()
            require(cleaned.length in 1..60) { "Display name must be 1 to 60 characters." }
            path = "users/$uid"
            db.collection("users").document(uid)
                .update(
                    mapOf(
                        "displayName" to cleaned,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitTaskProof(
        task: TaskItem,
        profile: UserProfile,
        proofText: String,
        proofUrl: String?
    ): Result<Unit> {
        var path = "task_submissions"
        return try {
            val uid = requireUserId()
            require(!profile.accountBlocked) { "Your account is currently restricted." }
            val trimmedProof = proofText.trim()
            require(trimmedProof.length in 3..1000) { "Proof description must be 3 to 1000 characters." }
            val cleanedUrl = proofUrl?.trim()?.takeIf { it.isNotBlank() }?.take(500)
            if (cleanedUrl != null) {
                require(
                    cleanedUrl.startsWith("https://") ||
                        cleanedUrl.startsWith("http://") ||
                        cleanedUrl.startsWith("photo_picker:")
                ) { "Proof link must be a valid https:// URL or selected image reference." }
            }

            val submissionId = "${task.id}_$uid"
            path = "task_submissions/$submissionId"
            val docRef = db.collection("task_submissions").document(submissionId)
            val existing = docRef.get().await()
            if (existing.exists()) {
                return Result.failure(IllegalStateException("You already submitted proof for this task."))
            }

            val proofHash = AdminCrypto.sha256Hex("${task.id}|$trimmedProof|${cleanedUrl ?: ""}")
            val payload = mapOf(
                "userId" to uid,
                "userEmail" to profile.email.ifBlank { "$uid@maxtask.app" },
                "userName" to profile.displayName.ifBlank { "Member" },
                "taskId" to task.id,
                "taskTitle" to task.title.take(100),
                "rewardCoins" to task.rewardCoins,
                "proofText" to trimmedProof,
                "proofUrl" to cleanedUrl,
                "proofHash" to proofHash,
                "status" to "PENDING",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    /**
     * Atomically records a completed Google AdMob Rewarded Ad (OnUserEarnedReward) with a
     * deterministic daily slot ID ({uid}_{YYYY-MM-DD}_{adIndex}), marks it VERIFIED, immediately
     * credits availableBalance & totalEarned, increments adsCompletedTotal, and inserts a
     * verified AD_REWARD transaction ledger entry.
     */
    suspend fun recordVerifiedAdCompletion(
        adUnitId: String,
        verificationSource: String = "ADMOB_REWARDED_SDK",
        settings: AppSettings,
        completedTodayCount: Int
    ): Result<AdClaim> {
        var path = "ad_claims"
        return try {
            val uid = requireUserId()
            require(settings.adsEnabled) { "Daily rewarded ads are currently paused by admin." }
            val nextIndex = completedTodayCount + 1
            require(nextIndex <= settings.dailyAdLimit) { "Daily ad limit reached. Resets at midnight UTC." }
            require(settings.rewardPerAd >= 1) { "Ad reward amount is not configured." }

            val resolvedSource = when (verificationSource) {
                "UNITY_REWARDED_SDK" -> "UNITY_REWARDED_SDK"
                else -> "ADMOB_REWARDED_SDK"
            }
            val dateKey = currentDateKeyUtc()
            val claimId = "${uid}_${dateKey}_$nextIndex"
            path = "ad_claims/$claimId"

            val userRef = db.collection("users").document(uid)
            val claimRef = db.collection("ad_claims").document(claimId)
            val txRef = db.collection("transactions").document("ad_$claimId")
            val settingsRef = db.collection("app_settings").document("global")
            val resolvedUnit = adUnitId.ifBlank { DEFAULT_TEST_REWARDED_AD_UNIT_ID }.take(120)

            val creditedClaim = db.runTransaction { tx ->
                val userSnap = tx.get(userRef)
                check(userSnap.exists()) { "User profile not found. Please wait a moment and try again." }
                check(userSnap.getBoolean("accountBlocked") != true) {
                    "Your account is restricted from earning ad rewards."
                }

                val existingClaim = tx.get(claimRef)
                if (existingClaim.exists()) {
                    throw IllegalStateException("Reward for Daily Ad #$nextIndex was already credited.")
                }

                val settingsSnap = tx.get(settingsRef)
                val liveAdsEnabled = if (settingsSnap.exists()) {
                    settingsSnap.getBoolean("adsEnabled") != false
                } else {
                    true
                }
                val liveDailyLimit = if (settingsSnap.exists()) {
                    settingsSnap.getLong("dailyAdLimit") ?: 10L
                } else {
                    10L
                }
                val liveRewardCoins = if (settingsSnap.exists()) {
                    settingsSnap.getLong("rewardPerAd") ?: 20L
                } else {
                    20L
                }

                check(liveAdsEnabled) { "Daily rewarded ads are currently paused by admin." }
                check(nextIndex.toLong() <= liveDailyLimit) {
                    "Daily ad limit reached ($liveDailyLimit/$liveDailyLimit). Resets at midnight UTC."
                }
                check(liveRewardCoins >= 1L) { "Ad reward amount is not configured." }

                val currentBalance = userSnap.getLong("availableBalance") ?: 0L
                val currentTotalEarned = userSnap.getLong("totalEarned") ?: 0L
                val currentAdsCompleted = userSnap.getLong("adsCompletedTotal") ?: 0L

                val claimPayload = mapOf(
                    "userId" to uid,
                    "dateKey" to dateKey,
                    "adIndex" to nextIndex.toLong(),
                    "rewardCoins" to liveRewardCoins,
                    "adUnitId" to resolvedUnit,
                    "verificationSource" to resolvedSource,
                    "status" to "VERIFIED",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )

                val txPayload = mapOf(
                    "userId" to uid,
                    "type" to "AD_REWARD",
                    "direction" to "CREDIT",
                    "amountCoins" to liveRewardCoins,
                    "title" to "Daily Rewarded Ad #$nextIndex",
                    "referenceId" to claimId,
                    "createdAt" to FieldValue.serverTimestamp()
                )

                tx.set(claimRef, claimPayload)
                tx.update(
                    userRef,
                    mapOf(
                        "availableBalance" to (currentBalance + liveRewardCoins),
                        "totalEarned" to (currentTotalEarned + liveRewardCoins),
                        "adsCompletedTotal" to (currentAdsCompleted + 1L),
                        "lastAdClaimId" to claimId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(txRef, txPayload)

                AdClaim(
                    id = claimId,
                    userId = uid,
                    dateKey = dateKey,
                    adIndex = nextIndex.toLong(),
                    rewardCoins = liveRewardCoins,
                    adUnitId = resolvedUnit,
                    verificationSource = resolvedSource,
                    status = "VERIFIED"
                )
            }.await()

            Result.success(creditedClaim)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    /**
     * Applies a friend's referral code once per user (keyed by referredUserId).
     * Looks up /referral_codes/{code} without exposing PII and blocks self-referral.
     */
    suspend fun applyReferralCode(
        codeInput: String,
        profile: UserProfile,
        settings: AppSettings
    ): Result<Unit> {
        var path = "referrals"
        return try {
            val uid = requireUserId()
            require(settings.referralsEnabled) { "Referral program is currently disabled by admin." }
            val code = codeInput.trim().uppercase(Locale.US)
            require(code.length in 6..16 && code.matches(Regex("^[A-Z0-9]+$"))) {
                "Enter a valid 6–16 character alphanumeric referral code."
            }
            require(code != profile.referralCode) { "You cannot apply your own referral code." }

            path = "referral_codes/$code"
            val lookupSnap = db.collection("referral_codes").document(code).get().await()
            if (!lookupSnap.exists()) {
                return Result.failure(IllegalArgumentException("Referral code not found."))
            }
            val referrerUid = lookupSnap.getString("ownerUid")
                ?: return Result.failure(IllegalStateException("Invalid referral record."))
            if (referrerUid == uid) {
                return Result.failure(IllegalArgumentException("You cannot refer yourself."))
            }

            path = "referrals/$uid"
            val refDoc = db.collection("referrals").document(uid)
            if (refDoc.get().await().exists()) {
                return Result.failure(IllegalStateException("A referral code has already been applied to your account."))
            }

            val payload = mapOf(
                "referrerUid" to referrerUid,
                "referredUserId" to uid,
                "referredUserName" to profile.displayName.ifBlank { "Member" },
                "referralCode" to code,
                "bonusCoins" to settings.referralBonusCoins,
                "status" to "PENDING",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            refDoc.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    /**
     * Atomically verifies and redeems a code against Cloud Firestore:
     * 1. Verifies active status, server-checked expiry, remaining uses, and one-use-per-user lock.
     * 2. Increments redeem_codes/{code}.usedCount by 1.
     * 3. Writes deterministic /redeem_redemptions/{code}_{uid}.
     * 4. Credits exact configured rewardCoins to /users/{uid} (verified server-side by firestore.rules).
     * 5. Appends immutable /transactions/redeem_{code}_{uid} ledger record.
     */
    suspend fun redeemCode(
        codeInput: String,
        profile: UserProfile,
        settings: AppSettings
    ): Result<RedeemRedemption> {
        var path = "redeem_codes"
        return try {
            val uid = requireUserId()
            require(!profile.accountBlocked) { "Your account is restricted from redeeming codes." }
            require(settings.redeemEnabled) { "Redeem code system is temporarily paused by admin." }

            val code = codeInput.trim().uppercase(Locale.US)
            require(code.length in 3..24 && code.matches(Regex("^[A-Z0-9_\\-]+$"))) {
                "Enter a valid redeem code (3–24 letters or numbers)."
            }
            path = "redeem_codes/$code"

            val redemptionId = "${code}_$uid"
            val userRef = db.collection("users").document(uid)
            val codeRef = db.collection("redeem_codes").document(code)
            val redemptionRef = db.collection("redeem_redemptions").document(redemptionId)
            val txRef = db.collection("transactions").document("redeem_$redemptionId")

            val resultRecord = db.runTransaction { tx ->
                val userSnap = tx.get(userRef)
                check(userSnap.exists()) { "User profile not found." }
                check(userSnap.getBoolean("accountBlocked") != true) {
                    "Your account is restricted from redeeming codes."
                }

                val codeSnap = tx.get(codeRef)
                if (!codeSnap.exists()) {
                    throw IllegalArgumentException("Invalid redeem code. Please check the code and try again.")
                }

                val active = codeSnap.getBoolean("active") == true
                if (!active) {
                    throw IllegalStateException("This redeem code is currently disabled.")
                }

                val expiresAt = codeSnap.getTimestamp("expiresAt")
                    ?: throw IllegalStateException("Redeem code expiry is invalid.")
                if (expiresAt.toDate().before(Date())) {
                    throw IllegalStateException("This redeem code has expired.")
                }

                val maxUses = codeSnap.getLong("maxUses") ?: 0L
                val usedCount = codeSnap.getLong("usedCount") ?: 0L
                if (usedCount >= maxUses) {
                    throw IllegalStateException("This redeem code has reached its maximum usage limit.")
                }

                val existingRedemption = tx.get(redemptionRef)
                if (existingRedemption.exists()) {
                    throw IllegalStateException("You have already redeemed $code.")
                }

                val rewardCoins = codeSnap.getLong("rewardCoins") ?: 0L
                check(rewardCoins >= 1L) { "Redeem code reward is misconfigured." }
                if (settings.maxRedeemRewardCoins > 0L && rewardCoins > settings.maxRedeemRewardCoins) {
                    throw IllegalStateException("This code exceeds the configured reward cap.")
                }

                val currentBalance = userSnap.getLong("availableBalance") ?: 0L
                val currentTotal = userSnap.getLong("totalEarned") ?: 0L
                val userName = (userSnap.getString("displayName") ?: profile.displayName).ifBlank { "Member" }.take(60)
                val userEmail = (userSnap.getString("email") ?: profile.email).ifBlank { "$uid@maxtask.app" }.take(120)

                tx.update(
                    codeRef,
                    mapOf(
                        "usedCount" to (usedCount + 1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                tx.set(
                    redemptionRef,
                    mapOf(
                        "code" to code,
                        "userId" to uid,
                        "userName" to userName,
                        "userEmail" to userEmail,
                        "rewardCoins" to rewardCoins,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )

                tx.update(
                    userRef,
                    mapOf(
                        "availableBalance" to (currentBalance + rewardCoins),
                        "totalEarned" to (currentTotal + rewardCoins),
                        "lastRedeemCode" to code,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                tx.set(
                    txRef,
                    mapOf(
                        "userId" to uid,
                        "type" to "REDEEM_CODE",
                        "direction" to "CREDIT",
                        "amountCoins" to rewardCoins,
                        "title" to "Redeem Code: $code".take(120),
                        "referenceId" to redemptionId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )

                RedeemRedemption(
                    id = redemptionId,
                    code = code,
                    userId = uid,
                    userName = userName,
                    userEmail = userEmail,
                    rewardCoins = rewardCoins
                )
            }.await()

            Result.success(resultRecord)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    /**
     * Atomically creates a UPI withdrawal request while reserving funds from availableBalance,
     * blocking duplicate concurrent requests via activeWithdrawalId, and recording an immutable debit ledger entry.
     */
    suspend fun requestWithdrawal(
        upiIdInput: String,
        amountCoins: Long,
        profile: UserProfile,
        settings: AppSettings
    ): Result<WithdrawalRequest> {
        var path = "withdrawals"
        return try {
            val uid = requireUserId()
            require(!profile.accountBlocked) { "Your account is restricted from withdrawals." }
            require(settings.withdrawalsEnabled) { "UPI withdrawals are temporarily paused by admin." }
            val upiId = upiIdInput.trim()
            require(upiId.length in 5..100 && upiId.matches(Regex("^[a-zA-Z0-9._\\-]+@[a-zA-Z0-9]+$"))) {
                "Enter a valid UPI ID (e.g. name@okaxis)."
            }
            require(amountCoins >= settings.minWithdrawalCoins) {
                "Minimum withdrawal is ${settings.minWithdrawalCoins} coins."
            }
            require(amountCoins <= settings.maxWithdrawalCoins) {
                "Maximum withdrawal is ${settings.maxWithdrawalCoins} coins per request."
            }

            val userRef = db.collection("users").document(uid)
            val wdRef = db.collection("withdrawals").document()
            val wid = wdRef.id
            path = wdRef.path
            val txRef = db.collection("transactions").document("wd_req_$wid")

            val createdRequest = db.runTransaction { tx ->
                val userSnap = tx.get(userRef)
                check(userSnap.exists()) { "User profile not found." }
                check(userSnap.getBoolean("accountBlocked") != true) {
                    "Your account is restricted from withdrawals."
                }
                val activeWd = userSnap.getString("activeWithdrawalId")
                if (!activeWd.isNullOrBlank()) {
                    throw IllegalStateException(
                        "You already have an active UPI withdrawal request in progress. Please wait until it is Paid or Rejected."
                    )
                }

                val currentBalance = userSnap.getLong("availableBalance") ?: 0L
                val currentReserved = userSnap.getLong("reservedBalance") ?: 0L
                if (amountCoins > currentBalance) {
                    throw IllegalArgumentException(
                        "Insufficient available balance ($currentBalance coins)."
                    )
                }

                val userName = (userSnap.getString("displayName") ?: profile.displayName).ifBlank { "Member" }.take(60)
                val userEmail = (userSnap.getString("email") ?: profile.email).ifBlank { "$uid@maxtask.app" }.take(120)

                tx.set(
                    wdRef,
                    mapOf(
                        "userId" to uid,
                        "userEmail" to userEmail,
                        "userName" to userName,
                        "upiId" to upiId,
                        "amountCoins" to amountCoins,
                        "status" to "PENDING",
                        "amountReserved" to true,
                        "reservedRefunded" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                tx.update(
                    userRef,
                    mapOf(
                        "availableBalance" to (currentBalance - amountCoins),
                        "reservedBalance" to (currentReserved + amountCoins),
                        "activeWithdrawalId" to wid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                tx.set(
                    txRef,
                    mapOf(
                        "userId" to uid,
                        "type" to "WITHDRAWAL",
                        "direction" to "DEBIT",
                        "amountCoins" to amountCoins,
                        "title" to "UPI Withdrawal Reserved ($upiId)".take(120),
                        "referenceId" to wid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )

                WithdrawalRequest(
                    id = wid,
                    userId = uid,
                    userEmail = userEmail,
                    userName = userName,
                    upiId = upiId,
                    amountCoins = amountCoins,
                    status = "PENDING",
                    amountReserved = true,
                    reservedRefunded = false
                )
            }.await()

            Result.success(createdRequest)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitRedeemCodePayout(
        tier: PayoutTier,
        deliveryContactInput: String,
        profile: UserProfile,
        settings: AppSettings
    ): Result<PayoutRequest> {
        var path = "payout_requests"
        return try {
            val uid = requireUserId()
            require(!profile.accountBlocked) { "Your account is restricted from withdrawals." }
            require(settings.withdrawalsEnabled && !settings.maintenanceMode) {
                "Payout withdrawals are temporarily paused by admin."
            }
            require(PAYOUT_TIERS.any { it.tierLabel == tier.tierLabel && it.amountInr == tier.amountInr && it.coins == tier.coins }) {
                "Invalid payout tier selected."
            }
            val cleanContact = deliveryContactInput.trim().take(120)
                .ifBlank { profile.email.ifBlank { "$uid@maxtask.app" } }

            val userRef = db.collection("users").document(uid)
            val reqRef = db.collection("payout_requests").document()
            val reqId = reqRef.id
            path = reqRef.path
            val txRef = db.collection("transactions").document("payout_req_$reqId")

            val created = db.runTransaction { tx ->
                val userSnap = tx.get(userRef)
                check(userSnap.exists()) { "User profile not found." }
                check(userSnap.getBoolean("accountBlocked") != true) {
                    "Your account is restricted from withdrawals."
                }
                val currentBalance = userSnap.getLong("availableBalance") ?: 0L
                val currentReserved = userSnap.getLong("reservedBalance") ?: 0L
                if (tier.coins > currentBalance) {
                    val needed = tier.coins - currentBalance
                    throw IllegalArgumentException(
                        "Insufficient balance. You need $needed more coins for ${tier.tierLabel} Redeem Code."
                    )
                }

                val userName = (userSnap.getString("displayName") ?: profile.displayName).ifBlank { "Member" }.take(60)
                val userEmail = (userSnap.getString("email") ?: profile.email).ifBlank { "$uid@maxtask.app" }.take(120)

                tx.set(
                    reqRef,
                    mapOf(
                        "userId" to uid,
                        "userEmail" to userEmail,
                        "userName" to userName,
                        "type" to "REDEEM_CODE",
                        "tier" to tier.tierLabel,
                        "amountInr" to tier.amountInr,
                        "coins" to tier.coins,
                        "deliveryContact" to cleanContact,
                        "status" to "PENDING",
                        "amountReserved" to true,
                        "reservedRefunded" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                tx.update(
                    userRef,
                    mapOf(
                        "availableBalance" to (currentBalance - tier.coins),
                        "reservedBalance" to (currentReserved + tier.coins),
                        "lastPayoutRequestId" to reqId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                tx.set(
                    txRef,
                    mapOf(
                        "userId" to uid,
                        "type" to "WITHDRAWAL",
                        "direction" to "DEBIT",
                        "amountCoins" to tier.coins,
                        "title" to "Google Play ${tier.tierLabel} Redeem Code".take(120),
                        "referenceId" to reqId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )

                PayoutRequest(
                    id = reqId,
                    userId = uid,
                    userEmail = userEmail,
                    userName = userName,
                    type = "REDEEM_CODE",
                    tier = tier.tierLabel,
                    amountInr = tier.amountInr,
                    coins = tier.coins,
                    deliveryContact = cleanContact,
                    status = "PENDING",
                    amountReserved = true,
                    reservedRefunded = false
                )
            }.await()

            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitUpiPayout(
        tier: PayoutTier,
        upiIdInput: String,
        profile: UserProfile,
        settings: AppSettings
    ): Result<PayoutRequest> {
        var path = "payout_requests"
        return try {
            val uid = requireUserId()
            require(!profile.accountBlocked) { "Your account is restricted from withdrawals." }
            require(settings.withdrawalsEnabled && !settings.maintenanceMode) {
                "Payout withdrawals are temporarily paused by admin."
            }
            require(PAYOUT_TIERS.any { it.tierLabel == tier.tierLabel && it.amountInr == tier.amountInr && it.coins == tier.coins }) {
                "Invalid payout tier selected."
            }
            val upiId = upiIdInput.trim()
            require(upiId.length in 5..100 && upiId.matches(Regex("^[a-zA-Z0-9._\\-]+@[a-zA-Z0-9]+$"))) {
                "Enter a valid UPI ID (e.g. name@upi or mobile@ybl)."
            }

            val userRef = db.collection("users").document(uid)
            val reqRef = db.collection("payout_requests").document()
            val reqId = reqRef.id
            path = reqRef.path
            val txRef = db.collection("transactions").document("payout_req_$reqId")

            val created = db.runTransaction { tx ->
                val userSnap = tx.get(userRef)
                check(userSnap.exists()) { "User profile not found." }
                check(userSnap.getBoolean("accountBlocked") != true) {
                    "Your account is restricted from withdrawals."
                }
                val currentBalance = userSnap.getLong("availableBalance") ?: 0L
                val currentReserved = userSnap.getLong("reservedBalance") ?: 0L
                if (tier.coins > currentBalance) {
                    val needed = tier.coins - currentBalance
                    throw IllegalArgumentException(
                        "Insufficient balance. You need $needed more coins for ${tier.tierLabel} UPI Cash."
                    )
                }

                val userName = (userSnap.getString("displayName") ?: profile.displayName).ifBlank { "Member" }.take(60)
                val userEmail = (userSnap.getString("email") ?: profile.email).ifBlank { "$uid@maxtask.app" }.take(120)

                tx.set(
                    reqRef,
                    mapOf(
                        "userId" to uid,
                        "userEmail" to userEmail,
                        "userName" to userName,
                        "type" to "UPI",
                        "tier" to tier.tierLabel,
                        "amountInr" to tier.amountInr,
                        "coins" to tier.coins,
                        "upiId" to upiId,
                        "status" to "PENDING",
                        "amountReserved" to true,
                        "reservedRefunded" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                tx.update(
                    userRef,
                    mapOf(
                        "availableBalance" to (currentBalance - tier.coins),
                        "reservedBalance" to (currentReserved + tier.coins),
                        "lastPayoutRequestId" to reqId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                tx.set(
                    txRef,
                    mapOf(
                        "userId" to uid,
                        "type" to "WITHDRAWAL",
                        "direction" to "DEBIT",
                        "amountCoins" to tier.coins,
                        "title" to "UPI Cash ${tier.tierLabel} ($upiId)".take(120),
                        "referenceId" to reqId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )

                PayoutRequest(
                    id = reqId,
                    userId = uid,
                    userEmail = userEmail,
                    userName = userName,
                    type = "UPI",
                    tier = tier.tierLabel,
                    amountInr = tier.amountInr,
                    coins = tier.coins,
                    upiId = upiId,
                    status = "PENDING",
                    amountReserved = true,
                    reservedRefunded = false
                )
            }.await()

            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        var path = "users/unknown/notifications/$notificationId"
        return try {
            val uid = requireUserId()
            path = "users/$uid/notifications/$notificationId"
            db.collection("users").document(uid)
                .collection("notifications").document(notificationId)
                .update(mapOf("read" to true))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun logStreamErrorIfAuthenticated(
        error: Throwable,
        op: OperationType,
        path: String,
        expectedUid: String
    ) {
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) throw error
        val exceptionToLog = fsError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }
}
