package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Wallet
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ads.AdConfigTestState
import com.example.data.model.AdClaim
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
import java.util.Date
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassPrimaryButton
import com.example.ui.components.GlassSecondaryButton
import com.example.ui.components.GlassStatusPill
import com.example.ui.components.GlassTextField
import com.example.ui.components.GlassWaterBackground
import com.example.ui.theme.BorderBlueSubtle
import com.example.ui.theme.BorderGrey
import com.example.ui.theme.BorderGreyStrong
import com.example.ui.theme.DarkGrey
import com.example.ui.theme.DeepBlack
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.IceBlueTint
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.MutedGrey
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SurfaceGrey

@Composable
fun AdminDashboardScreen(
    users: List<UserProfile>,
    tasks: List<TaskItem>,
    submissions: List<TaskSubmission>,
    adClaims: List<AdClaim>,
    referrals: List<ReferralRecord>,
    redeemCodes: List<RedeemCode>,
    redeemRedemptions: List<RedeemRedemption>,
    payoutRequests: List<PayoutRequest>,
    withdrawals: List<WithdrawalRequest>,
    transactions: List<WalletTransaction>,
    banners: List<PromoBanner>,
    announcements: List<Announcement>,
    settings: AppSettings,
    todayDateKey: String,
    adConfigTestState: AdConfigTestState,
    feedback: String?,
    busy: Boolean,
    onClearFeedback: () -> Unit,
    onShowMessage: (String) -> Unit,
    onToggleUserBlocked: (UserProfile) -> Unit,
    onAdjustWallet: (userId: String, amount: Long, credit: Boolean, reason: String) -> Unit,
    onSaveTask: (String?, String, String, String, String, Long, Long, String?, Boolean) -> Unit,
    onToggleTaskActive: (TaskItem) -> Unit,
    onDeleteTask: (String) -> Unit,
    onReviewSubmission: (TaskSubmission, Boolean, String) -> Unit,
    onReviewAdClaim: (AdClaim, Boolean) -> Unit,
    onReviewReferral: (ReferralRecord, Boolean, Long) -> Unit,
    onCreateRedeemCode: (String, Long, Long, Date, String?, Boolean) -> Unit,
    onToggleRedeemCodeActive: (RedeemCode) -> Unit,
    onDeleteRedeemCode: (String) -> Unit,
    onCompleteRedeemPayout: (PayoutRequest, String, String) -> Unit,
    onCompleteUpiPayout: (PayoutRequest, String?, String) -> Unit,
    onRejectPayout: (PayoutRequest, String) -> Unit,
    onUpdateWithdrawalStatus: (WithdrawalRequest, String, String, String?) -> Unit,
    onSaveBanner: (String?, String, String, String, String, String?, String, String, Boolean, Long) -> Unit,
    onDeleteBanner: (String) -> Unit,
    onPublishAnnouncement: (String, String, String) -> Unit,
    onDeleteAnnouncement: (String) -> Unit,
    onSaveSettings: (AppSettings) -> Unit,
    onTestAdConfig: (adUnitId: String, isTestMode: Boolean) -> Unit,
    onResetAdConfigTest: () -> Unit,
    onExit: () -> Unit
) {
    BackHandler { onExit() }

    val sections = remember {
        listOf(
            "OVERVIEW" to "Overview",
            "REDEEM" to "Redeem Codes",
            "WITHDRAWALS" to "UPI Payouts",
            "ADMOB" to "Ads & Unity",
            "USERS" to "Users",
            "TASKS" to "Tasks",
            "SUBMISSIONS" to "Proofs",
            "ADS" to "Ad Claims",
            "REFERRALS" to "Referrals",
            "BANNERS" to "Banners",
            "LEDGER" to "Ledger",
            "SETTINGS" to "Settings"
        )
    }
    var selectedSection by remember { mutableStateOf("OVERVIEW") }
    var editingTask by remember { mutableStateOf<TaskItem?>(null) }
    var showCreateTaskDialog by remember { mutableStateOf(false) }
    var walletAdjustUser by remember { mutableStateOf<UserProfile?>(null) }

    val totalUsers = users.size
    val activeUsers = users.count { !it.accountBlocked }
    val totalTasks = tasks.size
    val pendingSubmissions = submissions.count { it.status == "PENDING" }
    val totalAdsCompleted = adClaims.count { it.status == "VERIFIED" || it.status == "CREDITED" }
    val totalRewardsDistributed = transactions.filter { it.direction == "CREDIT" }.sumOf { it.amountCoins }
    val pendingWithdrawals = payoutRequests.count { it.status == "PENDING" } +
        withdrawals.count { it.status == "PENDING" }
    val totalReferralEarnings = users.sumOf { it.totalReferralEarnings }

    GlassWaterBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
            // Admin Command Center Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onExit,
                        modifier = Modifier.testTag("admin_exit_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Exit Admin Panel",
                            tint = DeepBlack
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.AdminPanelSettings,
                                contentDescription = null,
                                tint = ElectricBlue
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "ADMIN COMMAND CENTER",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = DeepBlack
                            )
                        }
                        Text(
                            text = "Live Firestore Backend Control",
                            style = MaterialTheme.typography.bodySmall,
                            color = DarkGrey
                        )
                    }
                }
                GlassStatusPill(label = "ADMIN", statusType = "ACTIVE")
            }

            // Feedback Banner
            if (!feedback.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(IceBlueTint)
                        .border(1.dp, BorderBlueSubtle, RoundedCornerShape(12.dp))
                        .clickable { onClearFeedback() }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = feedback,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = DeepBlack,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Dismiss",
                        tint = ElectricBlue
                    )
                }
            }

            // Section Selector Ribbon
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(sections, key = { it.first }, contentType = { "admin_tab" }) { (id, label) ->
                    val selected = id == selectedSection
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (selected) ElectricBlue else PureWhite)
                            .border(
                                1.dp,
                                if (selected) ElectricBlue else BorderGrey,
                                RoundedCornerShape(50)
                            )
                            .clickable { selectedSection = id }
                            .padding(horizontal = 14.dp, vertical = 9.dp)
                            .testTag("admin_tab_$id")
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (selected) PureWhite else DarkGrey
                        )
                    }
                }
            }

            // Content Area
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("admin_content_list"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (selectedSection) {
                    "OVERVIEW" -> {
                        item(key = "kpi_row_1") {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                AdminKpiCard("Total Users", "$totalUsers", ElectricBlue, Modifier.weight(1f))
                                AdminKpiCard("Active Users", "$activeUsers", DeepBlack, Modifier.weight(1f))
                            }
                        }
                        item(key = "kpi_row_2") {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                AdminKpiCard("Total Tasks", "$totalTasks", DeepBlack, Modifier.weight(1f))
                                AdminKpiCard("Pending Proofs", "$pendingSubmissions", ElectricBlue, Modifier.weight(1f))
                            }
                        }
                        item(key = "kpi_row_3") {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                AdminKpiCard("Ads Completed", "$totalAdsCompleted", ElectricBlue, Modifier.weight(1f))
                                AdminKpiCard("Rewards Paid", "$totalRewardsDistributed", DeepBlack, Modifier.weight(1f))
                            }
                        }
                        item(key = "kpi_row_4") {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                AdminKpiCard("Pending Payouts", "$pendingWithdrawals", DeepBlack, Modifier.weight(1f))
                                AdminKpiCard("Referral Earnings", "$totalReferralEarnings", ElectricBlue, Modifier.weight(1f))
                            }
                        }
                        item(key = "quick_actions") {
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(
                                        "Quick Actions",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = DeepBlack
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        GlassPrimaryButton(
                                            text = "New Task",
                                            icon = Icons.Rounded.Add,
                                            testTagName = "admin_quick_new_task",
                                            onClick = { showCreateTaskDialog = true },
                                            modifier = Modifier.weight(1f)
                                        )
                                        GlassSecondaryButton(
                                            text = "Review Proofs ($pendingSubmissions)",
                                            accentColor = ElectricBlue,
                                            testTagName = "admin_quick_proofs",
                                            onClick = { selectedSection = "SUBMISSIONS" },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        GlassSecondaryButton(
                                            text = "Payouts ($pendingWithdrawals)",
                                            accentColor = DeepBlack,
                                            testTagName = "admin_quick_payouts",
                                            onClick = { selectedSection = "WITHDRAWALS" },
                                            modifier = Modifier.weight(1f)
                                        )
                                        GlassSecondaryButton(
                                            text = "Ads & Unity",
                                            accentColor = ElectricBlue,
                                            testTagName = "admin_quick_admob",
                                            onClick = { selectedSection = "ADMOB" },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        GlassSecondaryButton(
                                            text = "Redeem Codes (${redeemCodes.size})",
                                            accentColor = ElectricBlue,
                                            testTagName = "admin_quick_redeem",
                                            onClick = { selectedSection = "REDEEM" },
                                            modifier = Modifier.weight(1f)
                                        )
                                        GlassSecondaryButton(
                                            text = "Global Settings",
                                            accentColor = DeepBlack,
                                            testTagName = "admin_quick_settings",
                                            onClick = { selectedSection = "SETTINGS" },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    "REDEEM" -> {
                        item(key = "admin_redeem_codes_panel") {
                            AdminRedeemCodesSection(
                                redeemCodes = redeemCodes,
                                redemptions = redeemRedemptions,
                                settings = settings,
                                busy = busy,
                                onCreateRedeemCode = onCreateRedeemCode,
                                onToggleRedeemCodeActive = onToggleRedeemCodeActive,
                                onDeleteRedeemCode = onDeleteRedeemCode,
                                onNotify = onShowMessage
                            )
                        }
                    }

                    "ADMOB" -> {
                        item(key = "admob_settings_panel") {
                            AdminAdMobSettingsSection(
                                settings = settings,
                                adClaims = adClaims,
                                todayDateKey = todayDateKey,
                                busy = busy,
                                configTestState = adConfigTestState,
                                onSaveSettings = onSaveSettings,
                                onTestAdConfig = onTestAdConfig,
                                onResetTestState = onResetAdConfigTest,
                                onNotify = onShowMessage
                            )
                        }
                    }

                    "USERS" -> {
                        items(users, key = { "usr_${it.id}" }, contentType = { "admin_user" }) { user ->
                            GlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                accentGlow = if (user.accountBlocked) DeepBlack else BorderGrey
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                user.displayName,
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                color = DeepBlack
                                            )
                                            Text(user.email, style = MaterialTheme.typography.bodySmall, color = DarkGrey)
                                        }
                                        GlassStatusPill(
                                            label = if (user.accountBlocked) "BLOCKED" else "ACTIVE",
                                            statusType = if (user.accountBlocked) "BLOCKED" else "ACTIVE"
                                        )
                                    }
                                    Text(
                                        text = "Balance: ${user.availableBalance} • Earned: ${user.totalEarned} • Ref: ${user.referralCode}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = ElectricBlue
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        GlassSecondaryButton(
                                            text = if (user.accountBlocked) "Unblock" else "Block",
                                            icon = Icons.Rounded.Block,
                                            accentColor = if (user.accountBlocked) ElectricBlue else DeepBlack,
                                            enabled = !busy,
                                            testTagName = "admin_block_${user.id}",
                                            onClick = { onToggleUserBlocked(user) },
                                            modifier = Modifier.weight(1f)
                                        )
                                        GlassSecondaryButton(
                                            text = "Adjust Wallet",
                                            icon = Icons.Rounded.Wallet,
                                            accentColor = ElectricBlue,
                                            enabled = !busy,
                                            testTagName = "admin_wallet_${user.id}",
                                            onClick = { walletAdjustUser = user },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    "TASKS" -> {
                        item(key = "create_task_cta") {
                            GlassPrimaryButton(
                                text = "Create New Task",
                                icon = Icons.Rounded.Add,
                                testTagName = "admin_create_task_button",
                                onClick = { showCreateTaskDialog = true },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        items(tasks, key = { "adm_task_${it.id}" }, contentType = { "admin_task" }) { task ->
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                task.title,
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                color = DeepBlack
                                            )
                                            Text(
                                                "${task.category} • +${task.rewardCoins} coins • ${task.currentCompletions}/${task.maxCompletions}",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = ElectricBlue
                                            )
                                        }
                                        Switch(
                                            checked = task.active,
                                            onCheckedChange = { onToggleTaskActive(task) },
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = PureWhite,
                                                checkedTrackColor = ElectricBlue,
                                                uncheckedThumbColor = PureWhite,
                                                uncheckedTrackColor = SurfaceGrey,
                                                uncheckedBorderColor = BorderGreyStrong
                                            )
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        GlassSecondaryButton(
                                            text = "Edit",
                                            icon = Icons.Rounded.Edit,
                                            accentColor = ElectricBlue,
                                            onClick = { editingTask = task },
                                            testTagName = "admin_edit_task_${task.id}",
                                            modifier = Modifier.weight(1f)
                                        )
                                        GlassSecondaryButton(
                                            text = "Delete",
                                            icon = Icons.Rounded.Delete,
                                            accentColor = DeepBlack,
                                            onClick = { onDeleteTask(task.id) },
                                            testTagName = "admin_delete_task_${task.id}",
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    "SUBMISSIONS" -> {
                        if (submissions.isEmpty()) {
                            item(key = "no_subs") {
                                GlassCard(modifier = Modifier.fillMaxWidth()) {
                                    Text("No task submissions yet.", color = DarkGrey)
                                }
                            }
                        } else {
                            items(submissions, key = { "sub_${it.id}" }, contentType = { "admin_submission" }) { sub ->
                                GlassCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    accentGlow = if (sub.status == "APPROVED") ElectricBlue else BorderGrey
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                sub.taskTitle,
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                color = DeepBlack,
                                                modifier = Modifier.weight(1f)
                                            )
                                            GlassStatusPill(label = sub.status, statusType = sub.status)
                                        }
                                        Text(
                                            "${sub.userName} (${sub.userEmail}) • +${sub.rewardCoins} coins",
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = ElectricBlue
                                        )
                                        Text("Proof: ${sub.proofText}", style = MaterialTheme.typography.bodySmall, color = DeepBlack)
                                        if (!sub.proofUrl.isNullOrBlank()) {
                                            Text("Ref: ${sub.proofUrl}", style = MaterialTheme.typography.labelSmall, color = MutedGrey)
                                        }
                                        if (sub.status == "PENDING") {
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                GlassPrimaryButton(
                                                    text = "Approve & Pay",
                                                    icon = Icons.Rounded.Check,
                                                    enabled = !busy,
                                                    testTagName = "admin_approve_sub_${sub.id}",
                                                    onClick = { onReviewSubmission(sub, true, "Proof verified") },
                                                    modifier = Modifier.weight(1f)
                                                )
                                                GlassSecondaryButton(
                                                    text = "Reject",
                                                    icon = Icons.Rounded.Close,
                                                    accentColor = DeepBlack,
                                                    enabled = !busy,
                                                    testTagName = "admin_reject_sub_${sub.id}",
                                                    onClick = { onReviewSubmission(sub, false, "Proof invalid") },
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    "ADS" -> {
                        item(key = "ads_summary") {
                            GlassCard(modifier = Modifier.fillMaxWidth(), accentGlow = ElectricBlue) {
                                Text(
                                    text = "Pending Ad Claims: ${adClaims.count { it.status == "PENDING_VERIFICATION" }} • Verified: $totalAdsCompleted • Daily Limit: ${settings.dailyAdLimit} • Reward: ${settings.rewardPerAd} coins",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = ElectricBlue
                                )
                            }
                        }
                        items(adClaims, key = { "ad_${it.id}" }, contentType = { "admin_ad_claim" }) { claim ->
                            val isAutoVerified = claim.status == "VERIFIED" || claim.status == "CREDITED"
                            GlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                accentGlow = if (isAutoVerified) ElectricBlue else BorderGrey
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            "Ad #${claim.adIndex} (${claim.dateKey})",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = DeepBlack
                                        )
                                        GlassStatusPill(label = claim.status.replace('_', ' '), statusType = claim.status)
                                    }
                                    Text(
                                        "User: ${claim.userId.take(12)}... • +${claim.rewardCoins} coins${if (claim.status == "VERIFIED") " • Auto-Credited" else ""}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = DarkGrey
                                    )
                                    if (claim.status == "PENDING_VERIFICATION") {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            GlassPrimaryButton(
                                                text = "Verify & Credit",
                                                enabled = !busy,
                                                testTagName = "admin_credit_ad_${claim.id}",
                                                onClick = { onReviewAdClaim(claim, true) },
                                                modifier = Modifier.weight(1f)
                                            )
                                            GlassSecondaryButton(
                                                text = "Reject",
                                                accentColor = DeepBlack,
                                                enabled = !busy,
                                                testTagName = "admin_reject_ad_${claim.id}",
                                                onClick = { onReviewAdClaim(claim, false) },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    "REFERRALS" -> {
                        items(referrals, key = { "ref_${it.id}" }, contentType = { "admin_referral" }) { ref ->
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            "Code ${ref.referralCode} -> ${ref.referredUserName}",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = DeepBlack,
                                            modifier = Modifier.weight(1f)
                                        )
                                        GlassStatusPill(label = ref.status, statusType = ref.status)
                                    }
                                    Text(
                                        "Bonus: +${ref.bonusCoins} coins",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = ElectricBlue
                                    )
                                    if (ref.status == "PENDING") {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            GlassPrimaryButton(
                                                text = "Approve & Credit",
                                                enabled = !busy,
                                                testTagName = "admin_approve_ref_${ref.id}",
                                                onClick = { onReviewReferral(ref, true, settings.referralBonusCoins) },
                                                modifier = Modifier.weight(1f)
                                            )
                                            GlassSecondaryButton(
                                                text = "Reject",
                                                accentColor = DeepBlack,
                                                enabled = !busy,
                                                testTagName = "admin_reject_ref_${ref.id}",
                                                onClick = { onReviewReferral(ref, false, 0L) },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    "WITHDRAWALS" -> {
                        item(key = "admin_withdrawals_panel") {
                            AdminWithdrawalsSection(
                                payoutRequests = payoutRequests,
                                withdrawals = withdrawals,
                                busy = busy,
                                onCompleteRedeemPayout = onCompleteRedeemPayout,
                                onCompleteUpiPayout = onCompleteUpiPayout,
                                onRejectPayout = onRejectPayout,
                                onUpdateWithdrawalStatus = onUpdateWithdrawalStatus,
                                onNotify = onShowMessage
                            )
                        }
                    }

                    "BANNERS" -> {
                        item(key = "banners_and_announce") {
                            AdminBannersAndAnnouncementsPanel(
                                banners = banners,
                                announcements = announcements,
                                busy = busy,
                                onSaveBanner = onSaveBanner,
                                onDeleteBanner = onDeleteBanner,
                                onPublishAnnouncement = onPublishAnnouncement,
                                onDeleteAnnouncement = onDeleteAnnouncement
                            )
                        }
                    }

                    "LEDGER" -> {
                        items(transactions, key = { "adm_tx_${it.id}" }, contentType = { "admin_tx" }) { tx ->
                            TransactionRowCard(tx)
                        }
                    }

                    "SETTINGS" -> {
                        item(key = "admin_settings_form") {
                            AdminGlobalSettingsPanel(
                                current = settings,
                                busy = busy,
                                onSave = onSaveSettings
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateTaskDialog || editingTask != null) {
        AdminTaskEditorDialog(
            existing = editingTask,
            busy = busy,
            onDismiss = {
                showCreateTaskDialog = false
                editingTask = null
            },
            onSave = { title, desc, instr, cat, reward, maxComp, url, active ->
                onSaveTask(editingTask?.id, title, desc, instr, cat, reward, maxComp, url, active)
                showCreateTaskDialog = false
                editingTask = null
            }
        )
    }

    walletAdjustUser?.let { target ->
        AdminWalletAdjustDialog(
            user = target,
            busy = busy,
            onDismiss = { walletAdjustUser = null },
            onConfirm = { amount, credit, reason ->
                onAdjustWallet(target.id, amount, credit, reason)
                walletAdjustUser = null
            }
        )
    }
}

@Composable
private fun AdminKpiCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier,
        accentGlow = if (accent == ElectricBlue) ElectricBlue else BorderGrey,
        contentPadding = PaddingValues(14.dp)
    ) {
        Column {
            Text(label, style = MaterialTheme.typography.bodySmall, color = DarkGrey)
            Spacer(Modifier.height(4.dp))
            Text(
                text = value,
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                color = accent
            )
        }
    }
}

@Composable
private fun AdminWalletAdjustDialog(
    user: UserProfile,
    busy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Long, Boolean, String) -> Unit
) {
    var amount by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }
    var isCredit by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        title = {
            Text(
                "Adjust Wallet: ${user.displayName}",
                color = DeepBlack,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Current balance: ${user.availableBalance} coins",
                    color = ElectricBlue,
                    fontWeight = FontWeight.SemiBold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassSecondaryButton(
                        text = "Credit (+)",
                        accentColor = if (isCredit) ElectricBlue else MutedGrey,
                        onClick = { isCredit = true },
                        modifier = Modifier.weight(1f)
                    )
                    GlassSecondaryButton(
                        text = "Debit (-)",
                        accentColor = if (!isCredit) DeepBlack else MutedGrey,
                        onClick = { isCredit = false },
                        modifier = Modifier.weight(1f)
                    )
                }
                GlassTextField(
                    value = amount,
                    onValueChange = { if (it.all(Char::isDigit)) amount = it },
                    label = "Coins Amount"
                )
                GlassTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = "Ledger Note"
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = (amount.toLongOrNull() ?: 0L) > 0L && !busy,
                onClick = {
                    onConfirm(amount.toLong(), isCredit, reason.ifBlank { "Admin adjustment" })
                }
            ) {
                Text("Apply", color = ElectricBlue, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = DarkGrey) }
        }
    )
}
