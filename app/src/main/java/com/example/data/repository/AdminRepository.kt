package com.example.data.repository

import android.content.Context
import com.example.R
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
import com.example.data.model.UserProfile
import com.example.data.model.WalletTransaction
import com.example.data.model.WithdrawalRequest
import com.example.data.security.AdminCrypto
import java.util.Date
import java.util.Locale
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

sealed interface AdminGateCheckResult {
    data object Unauthorized : AdminGateCheckResult
    data object NeedsInitialSetup : AdminGateCheckResult
    data class ReadyForPassword(val config: AdminSecurityConfig) : AdminGateCheckResult
    data class Error(val message: String) : AdminGateCheckResult
}

/**
 * Authoritative Administrator Repository.
 * All operations require Firebase Auth + Firestore Security Rules isAdmin() validation.
 * Zero credentials are ever stored in source code; admin password hashes are read and updated
 * exclusively in /admin_security/config using salted PBKDF2-HMAC-SHA256.
 */
class AdminRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireAdminUid(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Admin must be signed in.")
    }

    /**
     * Verifies whether the signed-in Google account has admin authorization in Firestore rules
     * by attempting to read /admin_security/config (strictly restricted to isAdmin()).
     */
    suspend fun checkAdminGate(): AdminGateCheckResult {
        val path = "admin_security/config"
        return try {
            requireAdminUid()
            val snap = db.collection("admin_security").document("config").get().await()
            if (!snap.exists()) {
                AdminGateCheckResult.NeedsInitialSetup
            } else {
                val cfg = snap.toObject(
                    AdminSecurityConfig::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                if (cfg == null || cfg.passwordHash.isBlank()) {
                    AdminGateCheckResult.NeedsInitialSetup
                } else {
                    AdminGateCheckResult.ReadyForPassword(cfg)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                AdminGateCheckResult.Unauthorized
            } else {
                handleFirestoreError(e, OperationType.GET, path)
                AdminGateCheckResult.Error(friendlyFirestoreMessage(e, "Failed to verify admin vault."))
            }
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            AdminGateCheckResult.Error(friendlyFirestoreMessage(e, "Failed to verify admin vault."))
        }
    }

    suspend fun saveAdminPassword(
        newPassword: String,
        mustChangeAfterLogin: Boolean
    ): Result<AdminSecurityConfig> {
        val path = "admin_security/config"
        return try {
            val uid = requireAdminUid()
            require(newPassword.length in 6..64) { "Admin password must be 6 to 64 characters." }
            val hashed = AdminCrypto.hashPassword(newPassword)
            val payload = mapOf(
                "passwordHash" to hashed.hashHex,
                "passwordSalt" to hashed.saltHex,
                "iterations" to hashed.iterations.toLong(),
                "mustChangePassword" to mustChangeAfterLogin,
                "updatedBy" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("admin_security").document("config").set(payload).await()
            Result.success(
                AdminSecurityConfig(
                    passwordHash = hashed.hashHex,
                    passwordSalt = hashed.saltHex,
                    iterations = hashed.iterations.toLong(),
                    mustChangePassword = mustChangeAfterLogin,
                    updatedBy = uid
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- ADMIN REALTIME STREAMS ---

    fun observeAllUsers(adminUid: String): Flow<List<UserProfile>> = observeAdminCollection(
        collection = "users",
        adminUid = adminUid,
        clazz = UserProfile::class.java
    ) { it.sortedByDescending { u -> u.createdAt ?: Timestamp(0, 0) } }

    fun observeAllTasks(adminUid: String): Flow<List<TaskItem>> = observeAdminCollection(
        collection = "tasks",
        adminUid = adminUid,
        clazz = TaskItem::class.java
    ) { it.sortedByDescending { t -> t.createdAt ?: Timestamp(0, 0) } }

    fun observeAllSubmissions(adminUid: String): Flow<List<TaskSubmission>> = observeAdminCollection(
        collection = "task_submissions",
        adminUid = adminUid,
        clazz = TaskSubmission::class.java
    ) { it.sortedByDescending { s -> s.createdAt ?: Timestamp(0, 0) } }

    fun observeAllAdClaims(adminUid: String): Flow<List<AdClaim>> = observeAdminCollection(
        collection = "ad_claims",
        adminUid = adminUid,
        clazz = AdClaim::class.java
    ) { it.sortedByDescending { a -> a.createdAt ?: Timestamp(0, 0) } }

    fun observeAllReferrals(adminUid: String): Flow<List<ReferralRecord>> = observeAdminCollection(
        collection = "referrals",
        adminUid = adminUid,
        clazz = ReferralRecord::class.java
    ) { it.sortedByDescending { r -> r.createdAt ?: Timestamp(0, 0) } }

    fun observeAllWithdrawals(adminUid: String): Flow<List<WithdrawalRequest>> = observeAdminCollection(
        collection = "withdrawals",
        adminUid = adminUid,
        clazz = WithdrawalRequest::class.java
    ) { it.sortedByDescending { w -> w.createdAt ?: Timestamp(0, 0) } }

    fun observeAllPayoutRequests(adminUid: String): Flow<List<PayoutRequest>> = observeAdminCollection(
        collection = "payout_requests",
        adminUid = adminUid,
        clazz = PayoutRequest::class.java
    ) { it.sortedByDescending { p -> p.createdAt ?: Timestamp(0, 0) } }

    fun observeAllTransactions(adminUid: String): Flow<List<WalletTransaction>> = observeAdminCollection(
        collection = "transactions",
        adminUid = adminUid,
        clazz = WalletTransaction::class.java
    ) { it.sortedByDescending { tx -> tx.createdAt ?: Timestamp(0, 0) } }

    fun observeAllBanners(adminUid: String): Flow<List<PromoBanner>> = observeAdminCollection(
        collection = "banners",
        adminUid = adminUid,
        clazz = PromoBanner::class.java
    ) { it.sortedByDescending { b -> b.priority } }

    fun observeAllAnnouncements(adminUid: String): Flow<List<Announcement>> = observeAdminCollection(
        collection = "announcements",
        adminUid = adminUid,
        clazz = Announcement::class.java
    ) { it.sortedByDescending { a -> a.createdAt ?: Timestamp(0, 0) } }

    fun observeAllRedeemCodes(adminUid: String): Flow<List<RedeemCode>> = observeAdminCollection(
        collection = "redeem_codes",
        adminUid = adminUid,
        clazz = RedeemCode::class.java
    ) { it.sortedByDescending { c -> c.createdAt ?: Timestamp(0, 0) } }

    fun observeAllRedeemRedemptions(adminUid: String): Flow<List<RedeemRedemption>> = observeAdminCollection(
        collection = "redeem_redemptions",
        adminUid = adminUid,
        clazz = RedeemRedemption::class.java
    ) { it.sortedByDescending { r -> r.createdAt ?: Timestamp(0, 0) } }

    private fun <T : Any> observeAdminCollection(
        collection: String,
        adminUid: String,
        clazz: Class<T>,
        sorter: (List<T>) -> List<T>
    ): Flow<List<T>> = flow {
        emitAll(
            db.collection(collection)
                .snapshots()
                .map { snap ->
                    sorter(snap.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val ex = fsError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == adminUid) {
                        handleFirestoreError(ex, OperationType.LIST, collection)
                    }
                    throw error
                }
        )
    }

    // --- USER MANAGEMENT ---

    suspend fun setUserBlocked(userId: String, blocked: Boolean): Result<Unit> {
        val path = "users/$userId"
        return try {
            requireAdminUid()
            db.collection("users").document(userId).update(
                mapOf(
                    "accountBlocked" to blocked,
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

    suspend fun adjustUserWallet(
        userId: String,
        amountCoins: Long,
        credit: Boolean,
        reason: String
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            requireAdminUid()
            require(amountCoins >= 1L) { "Amount must be at least 1 coin." }
            val cleanReason = reason.trim().ifBlank { "Admin wallet adjustment" }.take(120)

            db.runTransaction { tx ->
                val userRef = db.collection("users").document(userId)
                val snap = tx.get(userRef)
                val currentBalance = snap.getLong("availableBalance") ?: 0L
                val currentTotal = snap.getLong("totalEarned") ?: 0L
                val nextBalance = if (credit) {
                    currentBalance + amountCoins
                } else {
                    require(currentBalance >= amountCoins) { "User balance too low for debit." }
                    currentBalance - amountCoins
                }
                val nextTotal = if (credit) currentTotal + amountCoins else currentTotal
                tx.update(
                    userRef,
                    mapOf(
                        "availableBalance" to nextBalance,
                        "totalEarned" to nextTotal,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                val txRef = db.collection("transactions").document()
                tx.set(
                    txRef,
                    mapOf(
                        "userId" to userId,
                        "type" to "ADMIN_ADJUSTMENT",
                        "direction" to if (credit) "CREDIT" else "DEBIT",
                        "amountCoins" to amountCoins,
                        "title" to cleanReason,
                        "referenceId" to txRef.id,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                val notifRef = userRef.collection("notifications").document()
                tx.set(
                    notifRef,
                    mapOf(
                        "title" to if (credit) "Wallet Credited" else "Wallet Adjusted",
                        "body" to "${if (credit) "+" else "-"}$amountCoins coins — $cleanReason",
                        "category" to "ANNOUNCEMENT",
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- TASK MANAGEMENT ---

    suspend fun saveTask(
        existingTaskId: String?,
        title: String,
        description: String,
        instructions: String,
        category: String,
        rewardCoins: Long,
        maxCompletions: Long,
        actionUrl: String?,
        active: Boolean
    ): Result<Unit> {
        var path = "tasks"
        return try {
            requireAdminUid()
            val cleanTitle = title.trim()
            val cleanDesc = description.trim()
            val cleanInstr = instructions.trim()
            require(cleanTitle.length in 3..100) { "Title must be 3–100 characters." }
            require(cleanDesc.length in 5..500) { "Description must be 5–500 characters." }
            require(cleanInstr.length in 5..1000) { "Instructions must be 5–1000 characters." }
            require(category in listOf("DAILY", "SOCIAL", "SPECIAL", "FEATURED")) { "Invalid category." }
            require(rewardCoins in 1..100_000) { "Reward must be 1–100,000 coins." }
            require(maxCompletions in 1..1_000_000) { "Max completions must be at least 1." }
            val cleanUrl = actionUrl?.trim()?.takeIf { it.isNotBlank() }?.take(500)

            if (existingTaskId.isNullOrBlank()) {
                val docRef = db.collection("tasks").document()
                path = docRef.path
                val payload = mapOf(
                    "title" to cleanTitle,
                    "description" to cleanDesc,
                    "instructions" to cleanInstr,
                    "category" to category,
                    "rewardCoins" to rewardCoins,
                    "maxCompletions" to maxCompletions,
                    "currentCompletions" to 0L,
                    "actionUrl" to cleanUrl,
                    "active" to active,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                path = "tasks/$existingTaskId"
                val updateMap = mutableMapOf<String, Any?>(
                    "title" to cleanTitle,
                    "description" to cleanDesc,
                    "instructions" to cleanInstr,
                    "category" to category,
                    "rewardCoins" to rewardCoins,
                    "maxCompletions" to maxCompletions,
                    "active" to active,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanUrl != null) {
                    updateMap["actionUrl"] = cleanUrl
                }
                db.collection("tasks").document(existingTaskId).update(updateMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleTaskActive(taskId: String, active: Boolean): Result<Unit> {
        val path = "tasks/$taskId"
        return try {
            requireAdminUid()
            db.collection("tasks").document(taskId).update(
                mapOf("active" to active, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTask(taskId: String): Result<Unit> {
        val path = "tasks/$taskId"
        return try {
            requireAdminUid()
            db.collection("tasks").document(taskId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- SUBMISSION APPROVAL / REJECTION ---

    suspend fun reviewTaskSubmission(
        submission: TaskSubmission,
        approve: Boolean,
        adminNote: String
    ): Result<Unit> {
        val path = "task_submissions/${submission.id}"
        return try {
            requireAdminUid()
            val cleanNote = adminNote.trim().take(300).ifBlank {
                if (approve) "Proof verified and reward credited" else "Submission did not meet task requirements"
            }

            db.runTransaction { tx ->
                val subRef = db.collection("task_submissions").document(submission.id)
                val subSnap = tx.get(subRef)
                val currentStatus = subSnap.getString("status") ?: "PENDING"
                check(currentStatus == "PENDING") { "Submission already reviewed ($currentStatus)." }

                val userRef = db.collection("users").document(submission.userId)
                val userSnap = tx.get(userRef)

                if (approve) {
                    val taskRef = db.collection("tasks").document(submission.taskId)
                    val taskSnap = tx.get(taskRef)
                    val balance = userSnap.getLong("availableBalance") ?: 0L
                    val total = userSnap.getLong("totalEarned") ?: 0L

                    tx.update(
                        userRef,
                        mapOf(
                            "availableBalance" to (balance + submission.rewardCoins),
                            "totalEarned" to (total + submission.rewardCoins),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    if (taskSnap.exists()) {
                        val comp = taskSnap.getLong("currentCompletions") ?: 0L
                        tx.update(
                            taskRef,
                            mapOf(
                                "currentCompletions" to (comp + 1L),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    val txRef = db.collection("transactions").document()
                    tx.set(
                        txRef,
                        mapOf(
                            "userId" to submission.userId,
                            "type" to "TASK_REWARD",
                            "direction" to "CREDIT",
                            "amountCoins" to submission.rewardCoins,
                            "title" to "Task: ${submission.taskTitle}".take(120),
                            "referenceId" to submission.id,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                tx.update(
                    subRef,
                    mapOf(
                        "status" to if (approve) "APPROVED" else "REJECTED",
                        "adminNote" to cleanNote,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                val notifRef = userRef.collection("notifications").document()
                tx.set(
                    notifRef,
                    mapOf(
                        "title" to if (approve) "Task Approved!" else "Task Rejected",
                        "body" to if (approve) {
                            "+${submission.rewardCoins} coins credited for ${submission.taskTitle}."
                        } else {
                            "${submission.taskTitle}: $cleanNote"
                        },
                        "category" to "TASK",
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- AD CLAIMS SETTLEMENT ---

    suspend fun reviewAdClaim(claim: AdClaim, credit: Boolean): Result<Unit> {
        val path = "ad_claims/${claim.id}"
        return try {
            requireAdminUid()
            db.runTransaction { tx ->
                val claimRef = db.collection("ad_claims").document(claim.id)
                val claimSnap = tx.get(claimRef)
                val status = claimSnap.getString("status") ?: "PENDING_VERIFICATION"
                check(status == "PENDING_VERIFICATION") { "Ad claim already processed." }

                val userRef = db.collection("users").document(claim.userId)
                val userSnap = tx.get(userRef)

                if (credit) {
                    val balance = userSnap.getLong("availableBalance") ?: 0L
                    val total = userSnap.getLong("totalEarned") ?: 0L
                    val adsCount = userSnap.getLong("adsCompletedTotal") ?: 0L
                    tx.update(
                        userRef,
                        mapOf(
                            "availableBalance" to (balance + claim.rewardCoins),
                            "totalEarned" to (total + claim.rewardCoins),
                            "adsCompletedTotal" to (adsCount + 1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    val txRef = db.collection("transactions").document()
                    tx.set(
                        txRef,
                        mapOf(
                            "userId" to claim.userId,
                            "type" to "AD_REWARD",
                            "direction" to "CREDIT",
                            "amountCoins" to claim.rewardCoins,
                            "title" to "Rewarded Ad #${claim.adIndex} (${claim.dateKey})",
                            "referenceId" to claim.id,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                tx.update(
                    claimRef,
                    mapOf(
                        "status" to if (credit) "CREDITED" else "REJECTED",
                        "verificationSource" to if (credit) "ADMOB_SSV_VERIFIED" else claim.verificationSource,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                val notifRef = userRef.collection("notifications").document()
                tx.set(
                    notifRef,
                    mapOf(
                        "title" to if (credit) "Ad Reward Credited" else "Ad Claim Rejected",
                        "body" to if (credit) {
                            "+${claim.rewardCoins} coins verified from Daily Ad #${claim.adIndex}."
                        } else {
                            "Daily Ad #${claim.adIndex} could not be verified."
                        },
                        "category" to "AD",
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- REFERRAL APPROVAL / REJECTION ---

    suspend fun reviewReferral(
        referral: ReferralRecord,
        approve: Boolean,
        bonusCoinsOverride: Long
    ): Result<Unit> {
        val path = "referrals/${referral.id}"
        return try {
            requireAdminUid()
            val bonus = bonusCoinsOverride.coerceIn(0L, 100_000L)
            db.runTransaction { tx ->
                val refDoc = db.collection("referrals").document(referral.id)
                val snap = tx.get(refDoc)
                val status = snap.getString("status") ?: "PENDING"
                check(status == "PENDING") { "Referral already finalized." }

                val referrerRef = db.collection("users").document(referral.referrerUid)
                val referrerSnap = tx.get(referrerRef)

                if (approve && bonus > 0L) {
                    val balance = referrerSnap.getLong("availableBalance") ?: 0L
                    val total = referrerSnap.getLong("totalEarned") ?: 0L
                    val refTotal = referrerSnap.getLong("totalReferralEarnings") ?: 0L
                    tx.update(
                        referrerRef,
                        mapOf(
                            "availableBalance" to (balance + bonus),
                            "totalEarned" to (total + bonus),
                            "totalReferralEarnings" to (refTotal + bonus),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    val txRef = db.collection("transactions").document()
                    tx.set(
                        txRef,
                        mapOf(
                            "userId" to referral.referrerUid,
                            "type" to "REFERRAL_BONUS",
                            "direction" to "CREDIT",
                            "amountCoins" to bonus,
                            "title" to "Referral bonus: ${referral.referredUserName}".take(120),
                            "referenceId" to referral.id,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                tx.update(
                    refDoc,
                    mapOf(
                        "status" to if (approve) "CREDITED" else "REJECTED",
                        "bonusCoins" to bonus,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                val notifRef = referrerRef.collection("notifications").document()
                tx.set(
                    notifRef,
                    mapOf(
                        "title" to if (approve) "Referral Bonus Credited!" else "Referral Declined",
                        "body" to if (approve) {
                            "+$bonus coins earned for inviting ${referral.referredUserName}."
                        } else {
                            "Referral for ${referral.referredUserName} did not qualify."
                        },
                        "category" to "REFERRAL",
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- REDEEM CODE MANAGEMENT ---

    suspend fun createRedeemCode(
        codeInput: String,
        rewardCoins: Long,
        maxUses: Long,
        expiresAtDate: Date,
        note: String?,
        active: Boolean
    ): Result<Unit> {
        var path = "redeem_codes"
        return try {
            val adminUid = requireAdminUid()
            val cleanCode = codeInput.trim().uppercase(Locale.US)
            require(REDEEM_CODE_REGEX.matches(cleanCode)) {
                "Redeem code must be 3–24 uppercase letters, numbers, underscores, or hyphens."
            }
            require(rewardCoins in 1L..100_000L) { "Reward must be 1–100,000 coins." }
            require(maxUses in 1L..1_000_000L) { "Total usage limit must be at least 1." }
            require(expiresAtDate.after(Date())) { "Expiry date must be in the future." }

            path = "redeem_codes/$cleanCode"
            val docRef = db.collection("redeem_codes").document(cleanCode)
            if (docRef.get().await().exists()) {
                return Result.failure(IllegalStateException("Redeem code $cleanCode already exists."))
            }

            val cleanNote = note?.trim()?.takeIf { it.isNotBlank() }?.take(120)
            val payload = mapOf(
                "code" to cleanCode,
                "rewardCoins" to rewardCoins,
                "maxUses" to maxUses,
                "usedCount" to 0L,
                "expiresAt" to Timestamp(expiresAtDate),
                "active" to active,
                "note" to cleanNote,
                "createdBy" to adminUid,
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

    suspend fun toggleRedeemCodeActive(code: String, active: Boolean): Result<Unit> {
        val path = "redeem_codes/$code"
        return try {
            requireAdminUid()
            db.collection("redeem_codes").document(code).update(
                mapOf(
                    "active" to active,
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

    suspend fun deleteRedeemCode(code: String): Result<Unit> {
        val path = "redeem_codes/$code"
        return try {
            requireAdminUid()
            db.collection("redeem_codes").document(code).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- MULTI-STAGE UPI WITHDRAWAL MANAGEMENT ---
    // Enforces: PENDING -> APPROVED -> PROCESSING -> PAID (manual verification only),
    // and exact-once atomic refund of reserved funds upon REJECTED.

    suspend fun updateWithdrawalStatus(
        request: WithdrawalRequest,
        nextStatus: String,
        adminNote: String,
        paymentReference: String? = null
    ): Result<Unit> {
        val path = "withdrawals/${request.id}"
        return try {
            requireAdminUid()
            require(nextStatus in listOf("APPROVED", "PROCESSING", "PAID", "REJECTED")) {
                "Unsupported withdrawal status: $nextStatus"
            }
            val cleanRef = paymentReference?.trim()?.takeIf { it.isNotBlank() }?.take(120)
            if (nextStatus == "PAID") {
                require(!cleanRef.isNullOrBlank() && cleanRef.length >= 4) {
                    "Enter the verified UPI UTR / transaction reference (min 4 chars) before marking as Paid."
                }
            }
            val cleanNote = adminNote.trim().take(300).ifBlank {
                when (nextStatus) {
                    "APPROVED" -> "Approved for UPI payout queue — awaiting transfer verification"
                    "PROCESSING" -> "UPI payout initiated via bank/payment provider"
                    "PAID" -> "UPI payment verified & completed (Ref: $cleanRef)"
                    else -> "Withdrawal request rejected"
                }
            }

            db.runTransaction { tx ->
                val wdRef = db.collection("withdrawals").document(request.id)
                val wdSnap = tx.get(wdRef)
                check(wdSnap.exists()) { "Withdrawal request not found." }

                val currentStatus = wdSnap.getString("status") ?: "PENDING"
                val amountCoins = wdSnap.getLong("amountCoins") ?: request.amountCoins
                val upiId = wdSnap.getString("upiId") ?: request.upiId
                val amountReserved = wdSnap.getBoolean("amountReserved") == true
                val reservedRefunded = wdSnap.getBoolean("reservedRefunded") == true

                val allowed = when (currentStatus) {
                    "PENDING" -> nextStatus in listOf("APPROVED", "REJECTED")
                    "APPROVED" -> nextStatus in listOf("PROCESSING", "PAID", "REJECTED")
                    "PROCESSING" -> nextStatus in listOf("PAID", "REJECTED")
                    else -> false
                }
                check(allowed) {
                    if (currentStatus == "PENDING" && nextStatus == "PAID") {
                        "Approve the withdrawal first before confirming manual UPI payment."
                    } else {
                        "Invalid status transition from $currentStatus to $nextStatus."
                    }
                }

                val userRef = db.collection("users").document(request.userId)
                val userSnap = tx.get(userRef)
                val currentBalance = userSnap.getLong("availableBalance") ?: 0L
                val currentReserved = userSnap.getLong("reservedBalance") ?: 0L
                val activeWdId = userSnap.getString("activeWithdrawalId")

                val wdUpdate = mutableMapOf<String, Any?>(
                    "status" to nextStatus,
                    "adminNote" to cleanNote,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanRef != null) {
                    wdUpdate["paymentReference"] = cleanRef
                }

                when (nextStatus) {
                    "PAID" -> {
                        wdUpdate["paidAt"] = FieldValue.serverTimestamp()
                        if (amountReserved) {
                            val userUpdate = mutableMapOf<String, Any?>(
                                "reservedBalance" to (currentReserved - amountCoins).coerceAtLeast(0L),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                            if (activeWdId == request.id) {
                                userUpdate["activeWithdrawalId"] = null
                            }
                            tx.update(userRef, userUpdate)
                        } else {
                            // Legacy pre-reservation withdrawal: debit on verified payout
                            check(currentBalance >= amountCoins) {
                                "User balance ($currentBalance) is lower than requested payout ($amountCoins)."
                            }
                            val userUpdate = mutableMapOf<String, Any?>(
                                "availableBalance" to (currentBalance - amountCoins),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                            if (activeWdId == request.id) {
                                userUpdate["activeWithdrawalId"] = null
                            }
                            tx.update(userRef, userUpdate)
                            val txRef = db.collection("transactions").document("wd_paid_${request.id}")
                            tx.set(
                                txRef,
                                mapOf(
                                    "userId" to request.userId,
                                    "type" to "WITHDRAWAL",
                                    "direction" to "DEBIT",
                                    "amountCoins" to amountCoins,
                                    "title" to "UPI Payout to $upiId (Ref: $cleanRef)".take(120),
                                    "referenceId" to request.id,
                                    "createdAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                    }

                    "REJECTED" -> {
                        if (amountReserved && !reservedRefunded) {
                            // Return reserved amount to availableBalance EXACTLY ONCE
                            wdUpdate["reservedRefunded"] = true
                            val userUpdate = mutableMapOf<String, Any?>(
                                "availableBalance" to (currentBalance + amountCoins),
                                "reservedBalance" to (currentReserved - amountCoins).coerceAtLeast(0L),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                            if (activeWdId == request.id) {
                                userUpdate["activeWithdrawalId"] = null
                            }
                            tx.update(userRef, userUpdate)

                            val refundTxRef = db.collection("transactions").document("wd_refund_${request.id}")
                            tx.set(
                                refundTxRef,
                                mapOf(
                                    "userId" to request.userId,
                                    "type" to "WITHDRAWAL_REFUND",
                                    "direction" to "CREDIT",
                                    "amountCoins" to amountCoins,
                                    "title" to "Withdrawal Refund ($upiId)".take(120),
                                    "referenceId" to request.id,
                                    "createdAt" to FieldValue.serverTimestamp()
                                )
                            )
                        } else if (activeWdId == request.id) {
                            tx.update(
                                userRef,
                                mapOf(
                                    "activeWithdrawalId" to null,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                    }
                }

                tx.update(wdRef, wdUpdate)

                val (notifTitle, notifBody) = when (nextStatus) {
                    "APPROVED" -> "Withdrawal Approved" to
                        "$amountCoins coins to $upiId approved. Payout is queued for UPI transfer."
                    "PROCESSING" -> "UPI Payout Processing" to
                        "$amountCoins coins to $upiId is currently being processed."
                    "PAID" -> "UPI Payout Paid!" to
                        "$amountCoins coins transferred to $upiId (Ref: $cleanRef)."
                    else -> "Withdrawal Rejected" to if (amountReserved && !reservedRefunded) {
                        "$amountCoins coins refunded to your available wallet. Note: $cleanNote"
                    } else {
                        "Withdrawal of $amountCoins coins rejected: $cleanNote"
                    }
                }
                val notifRef = userRef.collection("notifications").document()
                tx.set(
                    notifRef,
                    mapOf(
                        "title" to notifTitle,
                        "body" to notifBody.take(400),
                        "category" to "WITHDRAWAL",
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun reviewWithdrawal(
        request: WithdrawalRequest,
        approve: Boolean,
        adminNote: String
    ): Result<Unit> = updateWithdrawalStatus(
        request = request,
        nextStatus = if (approve) "APPROVED" else "REJECTED",
        adminNote = adminNote
    )

    // --- PAYOUT REQUESTS (GOOGLE PLAY REDEEM CODE & UPI CASH) ---

    suspend fun completeRedeemCodePayout(
        request: PayoutRequest,
        redeemCodeInput: String,
        adminNote: String = ""
    ): Result<Unit> {
        val path = "payout_requests/${request.id}"
        return try {
            requireAdminUid()
            require(request.type == "REDEEM_CODE") { "Not a Redeem Code payout request." }
            val cleanCode = redeemCodeInput.trim().uppercase(Locale.US)
            require(cleanCode.length in 4..64) {
                "Enter a valid Google Play Redeem Code (4–64 characters)."
            }
            val cleanNote = adminNote.trim().take(300).ifBlank {
                "Google Play ${request.tier} Redeem Code delivered"
            }

            db.runTransaction { tx ->
                val reqRef = db.collection("payout_requests").document(request.id)
                val reqSnap = tx.get(reqRef)
                check(reqSnap.exists()) { "Payout request not found." }
                val currentStatus = reqSnap.getString("status") ?: "PENDING"
                check(currentStatus == "PENDING") { "Payout request already finalized ($currentStatus)." }

                val coins = reqSnap.getLong("coins") ?: request.coins
                val amountReserved = reqSnap.getBoolean("amountReserved") == true
                val userRef = db.collection("users").document(request.userId)
                val userSnap = tx.get(userRef)
                val currentReserved = userSnap.getLong("reservedBalance") ?: 0L

                if (amountReserved) {
                    tx.update(
                        userRef,
                        mapOf(
                            "reservedBalance" to (currentReserved - coins).coerceAtLeast(0L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                tx.update(
                    reqRef,
                    mapOf(
                        "status" to "COMPLETED",
                        "redeemCode" to cleanCode,
                        "adminNote" to cleanNote,
                        "completedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                val notifRef = userRef.collection("notifications").document()
                tx.set(
                    notifRef,
                    mapOf(
                        "title" to "Google Play ${request.tier} Code Ready!",
                        "body" to "Your ${request.tier} Google Play Redeem Code ($cleanCode) is available in Wallet Payout History.".take(400),
                        "category" to "WITHDRAWAL",
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun completeUpiPayout(
        request: PayoutRequest,
        utrInput: String?,
        adminNote: String = ""
    ): Result<Unit> {
        val path = "payout_requests/${request.id}"
        return try {
            requireAdminUid()
            require(request.type == "UPI") { "Not a UPI Cash payout request." }
            val cleanUtr = utrInput?.trim()?.takeIf { it.isNotBlank() }?.take(120)
            val cleanNote = adminNote.trim().take(300).ifBlank {
                if (cleanUtr != null) "UPI Cash ${request.tier} paid (UTR: $cleanUtr)"
                else "UPI Cash ${request.tier} paid"
            }

            db.runTransaction { tx ->
                val reqRef = db.collection("payout_requests").document(request.id)
                val reqSnap = tx.get(reqRef)
                check(reqSnap.exists()) { "Payout request not found." }
                val currentStatus = reqSnap.getString("status") ?: "PENDING"
                check(currentStatus == "PENDING") { "Payout request already finalized ($currentStatus)." }

                val coins = reqSnap.getLong("coins") ?: request.coins
                val amountReserved = reqSnap.getBoolean("amountReserved") == true
                val userRef = db.collection("users").document(request.userId)
                val userSnap = tx.get(userRef)
                val currentReserved = userSnap.getLong("reservedBalance") ?: 0L

                if (amountReserved) {
                    tx.update(
                        userRef,
                        mapOf(
                            "reservedBalance" to (currentReserved - coins).coerceAtLeast(0L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                val updateMap = mutableMapOf<String, Any?>(
                    "status" to "COMPLETED",
                    "adminNote" to cleanNote,
                    "completedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanUtr != null) {
                    updateMap["utr"] = cleanUtr
                    updateMap["paymentReference"] = cleanUtr
                }
                tx.update(reqRef, updateMap)

                val notifRef = userRef.collection("notifications").document()
                tx.set(
                    notifRef,
                    mapOf(
                        "title" to "UPI Cash ${request.tier} Paid!",
                        "body" to ("${request.tier} sent to ${request.upiId ?: "your UPI"}" +
                            if (cleanUtr != null) " (UTR: $cleanUtr)." else ".").take(400),
                        "category" to "WITHDRAWAL",
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun rejectAndRefundPayout(
        request: PayoutRequest,
        adminNote: String = ""
    ): Result<Unit> {
        val path = "payout_requests/${request.id}"
        return try {
            requireAdminUid()
            val cleanNote = adminNote.trim().take(300).ifBlank {
                "Payout request rejected — coins refunded to your available wallet"
            }

            db.runTransaction { tx ->
                val reqRef = db.collection("payout_requests").document(request.id)
                val reqSnap = tx.get(reqRef)
                check(reqSnap.exists()) { "Payout request not found." }
                val currentStatus = reqSnap.getString("status") ?: "PENDING"
                check(currentStatus == "PENDING") { "Payout request already finalized ($currentStatus)." }

                val coins = reqSnap.getLong("coins") ?: request.coins
                val amountReserved = reqSnap.getBoolean("amountReserved") == true
                val reservedRefunded = reqSnap.getBoolean("reservedRefunded") == true
                val userRef = db.collection("users").document(request.userId)
                val userSnap = tx.get(userRef)
                val currentBalance = userSnap.getLong("availableBalance") ?: 0L
                val currentReserved = userSnap.getLong("reservedBalance") ?: 0L

                val updateMap = mutableMapOf<String, Any?>(
                    "status" to "REJECTED",
                    "adminNote" to cleanNote,
                    "updatedAt" to FieldValue.serverTimestamp()
                )

                if (amountReserved && !reservedRefunded) {
                    updateMap["reservedRefunded"] = true
                    tx.update(
                        userRef,
                        mapOf(
                            "availableBalance" to (currentBalance + coins),
                            "reservedBalance" to (currentReserved - coins).coerceAtLeast(0L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    val refundTxRef = db.collection("transactions").document("payout_refund_${request.id}")
                    tx.set(
                        refundTxRef,
                        mapOf(
                            "userId" to request.userId,
                            "type" to "WITHDRAWAL_REFUND",
                            "direction" to "CREDIT",
                            "amountCoins" to coins,
                            "title" to "Refund: ${request.tier} ${if (request.type == "UPI") "UPI Cash" else "Redeem Code"}".take(120),
                            "referenceId" to request.id,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                tx.update(reqRef, updateMap)

                val notifRef = userRef.collection("notifications").document()
                tx.set(
                    notifRef,
                    mapOf(
                        "title" to "Payout Rejected & Refunded",
                        "body" to "$coins coins returned to your available balance. Note: $cleanNote".take(400),
                        "category" to "WITHDRAWAL",
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- BANNERS, ANNOUNCEMENTS & GLOBAL SETTINGS ---

    suspend fun saveBanner(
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
    ): Result<Unit> {
        var path = "banners"
        return try {
            requireAdminUid()
            require(title.trim().length in 2..80) { "Banner title must be 2–80 chars." }
            require(subtitle.trim().length in 2..200) { "Banner subtitle must be 2–200 chars." }
            val cleanUrl = actionUrl?.trim()?.takeIf { it.isNotBlank() }?.take(500)

            if (existingId.isNullOrBlank()) {
                val docRef = db.collection("banners").document()
                path = docRef.path
                val payload = mapOf(
                    "title" to title.trim(),
                    "subtitle" to subtitle.trim(),
                    "badge" to badge.trim().ifBlank { "FEATURED" }.take(30),
                    "actionLabel" to actionLabel.trim().ifBlank { "Explore" }.take(30),
                    "actionUrl" to cleanUrl,
                    "bannerType" to if (bannerType in listOf("PROMO", "ANNOUNCEMENT")) bannerType else "PROMO",
                    "themeStyle" to if (themeStyle in listOf("VAULT", "REWARDS", "CYAN")) themeStyle else "VAULT",
                    "active" to active,
                    "priority" to priority.coerceIn(0L, 100L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                path = "banners/$existingId"
                val update = mutableMapOf<String, Any?>(
                    "title" to title.trim(),
                    "subtitle" to subtitle.trim(),
                    "badge" to badge.trim().ifBlank { "FEATURED" }.take(30),
                    "actionLabel" to actionLabel.trim().ifBlank { "Explore" }.take(30),
                    "bannerType" to if (bannerType in listOf("PROMO", "ANNOUNCEMENT")) bannerType else "PROMO",
                    "themeStyle" to if (themeStyle in listOf("VAULT", "REWARDS", "CYAN")) themeStyle else "VAULT",
                    "active" to active,
                    "priority" to priority.coerceIn(0L, 100L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanUrl != null) update["actionUrl"] = cleanUrl
                db.collection("banners").document(existingId).update(update).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteBanner(bannerId: String): Result<Unit> {
        val path = "banners/$bannerId"
        return try {
            requireAdminUid()
            db.collection("banners").document(bannerId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun publishAnnouncement(
        title: String,
        body: String,
        category: String
    ): Result<Unit> {
        var path = "announcements"
        return try {
            requireAdminUid()
            require(title.trim().length in 2..100) { "Announcement title must be 2–100 chars." }
            require(body.trim().length in 2..500) { "Announcement message must be 2–500 chars." }
            val docRef = db.collection("announcements").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "title" to title.trim(),
                    "body" to body.trim(),
                    "category" to if (category in listOf("ANNOUNCEMENT", "NEW_TASK", "PROMO")) category else "ANNOUNCEMENT",
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAnnouncement(announcementId: String): Result<Unit> {
        val path = "announcements/$announcementId"
        return try {
            requireAdminUid()
            db.collection("announcements").document(announcementId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveAppSettings(settings: AppSettings): Result<Unit> {
        val path = "app_settings/global"
        return try {
            requireAdminUid()
            val cleanAppId = settings.admobAppId.trim()
            val cleanUnitId = settings.rewardedAdUnitId.trim()
            val cleanUnityGameId = settings.effectiveUnityGameId()
            val cleanUnityPlacementId = settings.effectiveUnityPlacementId()
            val cleanUnityInterstitialId = settings.effectiveUnityInterstitialPlacementId()
            val cleanUnityBannerId = settings.effectiveUnityBannerPlacementId()
            val cleanProvider = settings.normalizedAdProvider()
            val resolvedUnityTestMode = settings.effectiveUnityTestMode()
            require(ADMOB_APP_ID_REGEX.matches(cleanAppId)) {
                "Invalid ADMOB_APP_ID format. Expected ca-app-pub-XXXXXXXXXXXXXXXX~XXXXXXXXXX."
            }
            require(ADMOB_AD_UNIT_REGEX.matches(cleanUnitId)) {
                "Invalid REWARDED_AD_UNIT_ID format. Expected ca-app-pub-XXXXXXXXXXXXXXXX/XXXXXXXXXX."
            }
            require(UNITY_GAME_ID_REGEX.matches(cleanUnityGameId)) {
                "Invalid Unity Game ID format (3–40 alphanumeric/dash characters)."
            }
            require(cleanUnityPlacementId.length in 2..80) {
                "Invalid Unity Rewarded Placement ID (2–80 characters)."
            }
            require(cleanUnityInterstitialId.length in 2..80) {
                "Invalid Unity Interstitial Placement ID (2–80 characters)."
            }
            require(cleanUnityBannerId.length in 2..80) {
                "Invalid Unity Banner Placement ID (2–80 characters)."
            }
            val minWd = settings.minWithdrawalCoins.coerceIn(1L, 1_000_000L)
            val maxWd = settings.maxWithdrawalCoins.coerceIn(minWd, 10_000_000L)
            val payload = mapOf(
                "adsEnabled" to settings.adsEnabled,
                "dailyAdLimit" to settings.dailyAdLimit.coerceIn(0L, 100L),
                "rewardPerAd" to settings.rewardPerAd.coerceIn(0L, 10_000L),
                "adPlacement" to settings.adPlacement.trim().ifBlank { "DAILY_ADS_HUB" }.take(60),
                "adFrequencyMinutes" to settings.adFrequencyMinutes.coerceIn(0L, 1440L),
                "admobAppId" to cleanAppId.take(120),
                "rewardedAdUnitId" to cleanUnitId.take(120),
                "admobTestMode" to settings.admobTestMode,
                "unityGameId" to cleanUnityGameId.take(40),
                "unityRewardedPlacementId" to cleanUnityPlacementId.take(80),
                "unityInterstitialPlacementId" to cleanUnityInterstitialId.take(80),
                "unityBannerPlacementId" to cleanUnityBannerId.take(80),
                "activeAdProvider" to cleanProvider,
                "adTestMode" to resolvedUnityTestMode,
                "enableUnityBanner" to settings.enableUnityBanner,
                "enableUnityInterstitial" to settings.enableUnityInterstitial,
                "referralsEnabled" to settings.referralsEnabled,
                "referralBonusCoins" to settings.referralBonusCoins.coerceIn(0L, 100_000L),
                "referralConditionText" to settings.referralConditionText.trim().ifBlank { "Complete first approved task" }.take(240),
                "maxReferralRewards" to settings.maxReferralRewards.coerceIn(0L, 10_000L),
                "redeemEnabled" to settings.redeemEnabled,
                "defaultRedeemExpiryDays" to settings.defaultRedeemExpiryDays.coerceIn(1L, 365L),
                "maxRedeemRewardCoins" to settings.maxRedeemRewardCoins.coerceIn(1L, 100_000L),
                "minWithdrawalCoins" to minWd,
                "maxWithdrawalCoins" to maxWd,
                "withdrawalRulesText" to settings.withdrawalRulesText.trim().ifBlank {
                    "One active UPI request at a time. Funds are reserved and paid after admin verification."
                }.take(400),
                "tasksEnabled" to settings.tasksEnabled,
                "withdrawalsEnabled" to settings.withdrawalsEnabled,
                "maintenanceMode" to settings.maintenanceMode,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("app_settings").document("global").set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private companion object {
        val ADMOB_APP_ID_REGEX = Regex("^ca-app-pub-[0-9]+~[0-9]+$")
        val ADMOB_AD_UNIT_REGEX = Regex("^ca-app-pub-[0-9]+/[0-9]+$")
        val UNITY_GAME_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]{3,40}$")
        val REDEEM_CODE_REGEX = Regex("^[A-Z0-9_\\-]{3,24}$")
    }
}
