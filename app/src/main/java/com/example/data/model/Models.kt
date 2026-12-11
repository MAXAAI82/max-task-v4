package com.example.data.model

import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val DEFAULT_ADMOB_APP_ID = "ca-app-pub-2737340319782301~5895687759"
const val DEFAULT_REWARDED_AD_UNIT_ID = "ca-app-pub-2737340319782301/6812862804"
const val DEFAULT_TEST_REWARDED_AD_UNIT_ID = "ca-app-pub-3940256099942544/5224354917"

const val DEFAULT_UNITY_GAME_ID = "800523393"
const val DEFAULT_UNITY_REWARDED_PLACEMENT_ID = "BP_Rewarded_Android"
const val DEFAULT_UNITY_INTERSTITIAL_PLACEMENT_ID = "BP_Interstitial_Android"
const val DEFAULT_UNITY_BANNER_PLACEMENT_ID = "BP_Banner_Android"
const val AD_PROVIDER_UNITY = "UNITY"
const val AD_PROVIDER_ADMOB = "ADMOB"
const val AD_PROVIDER_AUTO_FALLBACK = "AUTO_FALLBACK"

@Immutable
@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    val referralCode: String = "",
    val referredByCode: String? = null,
    val availableBalance: Long = 0L,
    val reservedBalance: Long = 0L,
    val totalEarned: Long = 0L,
    val totalReferralEarnings: Long = 0L,
    val adsCompletedTotal: Long = 0L,
    val accountBlocked: Boolean = false,
    val activeWithdrawalId: String? = null,
    val lastPayoutRequestId: String? = null,
    val lastRedeemCode: String? = null,
    val lastAdClaimId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Immutable
@Keep
@IgnoreExtraProperties
data class AppSettings(
    @DocumentId val id: String = "global",
    val adsEnabled: Boolean = true,
    val dailyAdLimit: Long = 10L,
    val rewardPerAd: Long = 20L,
    val adPlacement: String = "DAILY_ADS_HUB",
    val adFrequencyMinutes: Long = 1L,
    val admobAppId: String = DEFAULT_ADMOB_APP_ID,
    val rewardedAdUnitId: String = DEFAULT_REWARDED_AD_UNIT_ID,
    val admobTestMode: Boolean = true,
    val unityGameId: String = DEFAULT_UNITY_GAME_ID,
    val unityRewardedPlacementId: String = DEFAULT_UNITY_REWARDED_PLACEMENT_ID,
    val unityInterstitialPlacementId: String = DEFAULT_UNITY_INTERSTITIAL_PLACEMENT_ID,
    val unityBannerPlacementId: String = DEFAULT_UNITY_BANNER_PLACEMENT_ID,
    val activeAdProvider: String = AD_PROVIDER_UNITY,
    val adTestMode: Boolean = false,
    val enableUnityBanner: Boolean = false,
    val enableUnityInterstitial: Boolean = false,
    val referralsEnabled: Boolean = true,
    val referralBonusCoins: Long = 100L,
    val referralConditionText: String = "Invited friend signs in and completes their first approved task",
    val maxReferralRewards: Long = 100L,
    val redeemEnabled: Boolean = true,
    val defaultRedeemExpiryDays: Long = 30L,
    val maxRedeemRewardCoins: Long = 10_000L,
    val minWithdrawalCoins: Long = 100L,
    val maxWithdrawalCoins: Long = 50_000L,
    val withdrawalRulesText: String = "One active UPI request at a time. Funds are reserved on request, paid manually after admin verification, and refunded automatically if rejected.",
    val tasksEnabled: Boolean = true,
    val withdrawalsEnabled: Boolean = true,
    val maintenanceMode: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun effectiveRewardedAdUnitId(): String {
        return if (admobTestMode) {
            DEFAULT_TEST_REWARDED_AD_UNIT_ID
        } else {
            rewardedAdUnitId.trim().ifBlank { DEFAULT_REWARDED_AD_UNIT_ID }
        }
    }

    fun effectiveUnityGameId(): String =
        unityGameId.trim().ifBlank { DEFAULT_UNITY_GAME_ID }

    fun effectiveUnityPlacementId(): String =
        unityRewardedPlacementId.trim().ifBlank { DEFAULT_UNITY_REWARDED_PLACEMENT_ID }

    fun effectiveUnityInterstitialPlacementId(): String =
        unityInterstitialPlacementId.trim().ifBlank { DEFAULT_UNITY_INTERSTITIAL_PLACEMENT_ID }

    fun effectiveUnityBannerPlacementId(): String =
        unityBannerPlacementId.trim().ifBlank { DEFAULT_UNITY_BANNER_PLACEMENT_ID }

    fun normalizedAdProvider(): String = when (activeAdProvider.trim().uppercase()) {
        AD_PROVIDER_ADMOB -> AD_PROVIDER_ADMOB
        AD_PROVIDER_AUTO_FALLBACK -> AD_PROVIDER_AUTO_FALLBACK
        else -> AD_PROVIDER_UNITY
    }

    fun effectiveUnityTestMode(): Boolean = adTestMode
}

@Immutable
@Keep
@IgnoreExtraProperties
data class AdminSecurityConfig(
    @DocumentId val id: String = "config",
    val passwordHash: String = "",
    val passwordSalt: String = "",
    val iterations: Long = 120_000L,
    val mustChangePassword: Boolean = true,
    val updatedBy: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Immutable
@Keep
@IgnoreExtraProperties
data class TaskItem(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val instructions: String = "",
    val category: String = "DAILY", // DAILY, SOCIAL, SPECIAL, FEATURED
    val rewardCoins: Long = 50L,
    val maxCompletions: Long = 1000L,
    val currentCompletions: Long = 0L,
    val actionUrl: String? = null,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Immutable
@Keep
@IgnoreExtraProperties
data class TaskSubmission(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userEmail: String = "",
    val userName: String = "",
    val taskId: String = "",
    val taskTitle: String = "",
    val rewardCoins: Long = 0L,
    val proofText: String = "",
    val proofUrl: String? = null,
    val proofHash: String = "",
    val status: String = "PENDING", // PENDING, APPROVED, REJECTED
    val adminNote: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Immutable
@Keep
@IgnoreExtraProperties
data class AdClaim(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateKey: String = "",
    val adIndex: Long = 1L,
    val rewardCoins: Long = 0L,
    val adUnitId: String = DEFAULT_TEST_REWARDED_AD_UNIT_ID,
    val verificationSource: String = "ADMOB_REWARDED_SDK",
    val status: String = "VERIFIED", // VERIFIED, CREDITED, PENDING_VERIFICATION, REJECTED
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Immutable
@Keep
@IgnoreExtraProperties
data class ReferralRecord(
    @DocumentId val id: String = "",
    val referrerUid: String = "",
    val referredUserId: String = "",
    val referredUserName: String = "",
    val referralCode: String = "",
    val bonusCoins: Long = 0L,
    val status: String = "PENDING", // PENDING, CREDITED, REJECTED
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Immutable
@Keep
@IgnoreExtraProperties
data class RedeemCode(
    @DocumentId val id: String = "",
    val code: String = "",
    val rewardCoins: Long = 0L,
    val maxUses: Long = 1L,
    val usedCount: Long = 0L,
    val expiresAt: Timestamp? = null,
    val active: Boolean = true,
    val note: String? = null,
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val remainingUses: Long
        get() = (maxUses - usedCount).coerceAtLeast(0L)
}

@Immutable
@Keep
@IgnoreExtraProperties
data class RedeemRedemption(
    @DocumentId val id: String = "",
    val code: String = "",
    val userId: String = "",
    val userName: String = "",
    val userEmail: String = "",
    val rewardCoins: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Immutable
@Keep
@IgnoreExtraProperties
data class WithdrawalRequest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userEmail: String = "",
    val userName: String = "",
    val upiId: String = "",
    val amountCoins: Long = 0L,
    val status: String = "PENDING", // PENDING, APPROVED, PROCESSING, PAID, REJECTED
    val amountReserved: Boolean = false,
    val reservedRefunded: Boolean = false,
    val paymentReference: String? = null,
    val adminNote: String? = null,
    val paidAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Immutable
data class PayoutTier(
    val id: String,
    val amountInr: Long,
    val tierLabel: String,
    val coins: Long
)

val PAYOUT_TIERS = listOf(
    PayoutTier(id = "tier_10", amountInr = 10L, tierLabel = "₹10", coins = 1_250L),
    PayoutTier(id = "tier_30", amountInr = 30L, tierLabel = "₹30", coins = 3_599L),
    PayoutTier(id = "tier_50", amountInr = 50L, tierLabel = "₹50", coins = 5_999L),
    PayoutTier(id = "tier_80", amountInr = 80L, tierLabel = "₹80", coins = 10_000L)
)

@Immutable
@Keep
@IgnoreExtraProperties
data class PayoutRequest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userEmail: String = "",
    val userName: String = "",
    val type: String = "REDEEM_CODE", // REDEEM_CODE, UPI
    val tier: String = "₹10",
    val amountInr: Long = 10L,
    val coins: Long = 1_250L,
    val upiId: String? = null,
    val deliveryContact: String? = null,
    val redeemCode: String? = null,
    val utr: String? = null,
    val paymentReference: String? = null,
    val adminNote: String? = null,
    val status: String = "PENDING", // PENDING, COMPLETED, REJECTED
    val amountReserved: Boolean = false,
    val reservedRefunded: Boolean = false,
    val completedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Immutable
@Keep
@IgnoreExtraProperties
data class WalletTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val type: String = "TASK_REWARD", // TASK_REWARD, AD_REWARD, REFERRAL_BONUS, REDEEM_CODE, WITHDRAWAL, WITHDRAWAL_REFUND, ADMIN_ADJUSTMENT
    val direction: String = "CREDIT", // CREDIT, DEBIT
    val amountCoins: Long = 0L,
    val title: String = "",
    val referenceId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Immutable
@Keep
@IgnoreExtraProperties
data class PromoBanner(
    @DocumentId val id: String = "",
    val title: String = "",
    val subtitle: String = "",
    val badge: String = "FEATURED",
    val actionLabel: String = "Explore",
    val actionUrl: String? = null,
    val bannerType: String = "PROMO", // PROMO, ANNOUNCEMENT
    val themeStyle: String = "VAULT", // VAULT, REWARDS, CYAN
    val active: Boolean = true,
    val priority: Long = 10L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Immutable
@Keep
@IgnoreExtraProperties
data class UserNotification(
    @DocumentId val id: String = "",
    val title: String = "",
    val body: String = "",
    val category: String = "ANNOUNCEMENT", // TASK, AD, REFERRAL, REDEEM, WITHDRAWAL, ANNOUNCEMENT
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Immutable
@Keep
@IgnoreExtraProperties
data class Announcement(
    @DocumentId val id: String = "",
    val title: String = "",
    val body: String = "",
    val category: String = "ANNOUNCEMENT", // ANNOUNCEMENT, NEW_TASK, PROMO
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Immutable
sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    @Immutable
    data class Success<T>(val data: T) : UiState<T>
    @Immutable
    data class Error(val message: String) : UiState<Nothing>
}
