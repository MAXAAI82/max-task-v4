package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CurrencyRupee
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AdClaim
import com.example.data.model.AppSettings
import com.example.data.model.PAYOUT_TIERS
import com.example.data.model.PayoutRequest
import com.example.data.model.PayoutTier
import com.example.data.model.TaskSubmission
import com.example.data.model.UserProfile
import com.example.data.model.WalletTransaction
import com.example.data.model.WithdrawalRequest
import com.example.ui.components.CoinValueText
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassEmptyState
import com.example.ui.components.GlassPrimaryButton
import com.example.ui.components.GlassSecondaryButton
import com.example.ui.components.GlassSectionHeader
import com.example.ui.components.GlassStatusPill
import com.example.ui.components.GlassTextField
import com.example.ui.components.TelegramSearchBar
import com.example.ui.theme.MaxTaskTheme
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.SkyBlueSoft
import com.example.ui.theme.TelegramBlue
import com.example.ui.theme.VaultBlueEnd
import com.example.ui.theme.VaultNavyMid
import com.example.ui.theme.VaultNavyStart
import com.example.viewmodel.WalletSuccessEvent

private sealed interface SelectedPayoutModal {
    data class RedeemCodeSheet(val tier: PayoutTier) : SelectedPayoutModal
    data class UpiCashSheet(val tier: PayoutTier) : SelectedPayoutModal
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WalletScreen(
    profile: UserProfile?,
    settings: AppSettings,
    submissions: List<TaskSubmission>,
    adClaims: List<AdClaim>,
    payoutRequests: List<PayoutRequest>,
    withdrawals: List<WithdrawalRequest>,
    transactions: List<WalletTransaction>,
    successEvent: WalletSuccessEvent?,
    actionBusy: Boolean,
    onSubmitRedeemCodePayout: (tier: PayoutTier, deliveryContact: String) -> Unit,
    onSubmitUpiPayout: (tier: PayoutTier, upiId: String) -> Unit,
    onShowMessage: (String) -> Unit,
    onDismissSuccessEvent: () -> Unit
) {
    val colors = MaxTaskTheme.colors
    var activeTab by remember { mutableStateOf("PAYOUTS") } // PAYOUTS, LEDGER
    var historyStatusFilter by remember { mutableStateOf("ALL") } // ALL, PENDING, COMPLETED, REJECTED
    var ledgerFilter by remember { mutableStateOf("ALL") } // ALL, CREDIT, DEBIT
    var searchQuery by remember { mutableStateOf("") }
    var activeModal by remember { mutableStateOf<SelectedPayoutModal?>(null) }

    val available = profile?.availableBalance ?: 0L
    val reserved = profile?.reservedBalance ?: 0L
    val totalEarned = profile?.totalEarned ?: 0L
    val pendingRewards = remember(submissions, adClaims) {
        submissions.filter { it.status == "PENDING" }.sumOf { it.rewardCoins } +
            adClaims.filter { it.status == "PENDING_VERIFICATION" }.sumOf { it.rewardCoins }
    }

    val firstRewardTarget = PAYOUT_TIERS.first().coins // 1,250 coins for ₹10 Redeem Code
    val remainingToFirstTier = (firstRewardTarget - available).coerceAtLeast(0L)
    val rawProgress = (available.toFloat() / firstRewardTarget.toFloat()).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "next_reward_progress"
    )
    val progressPercent = (rawProgress * 100f).toInt().coerceIn(0, 100)

    val q = searchQuery.trim().lowercase()
    val filteredPayouts = remember(payoutRequests, historyStatusFilter, q) {
        payoutRequests.filter { req ->
            val matchesStatus = historyStatusFilter == "ALL" ||
                req.status.equals(historyStatusFilter, ignoreCase = true)
            val matchesQuery = q.isEmpty() ||
                req.tier.lowercase().contains(q) ||
                req.type.lowercase().contains(q) ||
                (req.upiId?.lowercase()?.contains(q) == true) ||
                (req.deliveryContact?.lowercase()?.contains(q) == true) ||
                (req.redeemCode?.lowercase()?.contains(q) == true) ||
                req.status.lowercase().contains(q)
            matchesStatus && matchesQuery
        }
    }
    val filteredLegacyWithdrawals = remember(withdrawals, historyStatusFilter, q) {
        withdrawals.filter { wd ->
            val matchesStatus = when (historyStatusFilter) {
                "ALL" -> true
                "COMPLETED" -> wd.status.equals("PAID", ignoreCase = true)
                "PENDING" -> wd.status in setOf("PENDING", "APPROVED", "PROCESSING")
                else -> wd.status.equals(historyStatusFilter, ignoreCase = true)
            }
            val matchesQuery = q.isEmpty() ||
                wd.upiId.lowercase().contains(q) ||
                wd.status.lowercase().contains(q) ||
                (wd.paymentReference?.lowercase()?.contains(q) == true)
            matchesStatus && matchesQuery
        }
    }
    val filteredTransactions = remember(transactions, ledgerFilter, q) {
        transactions.filter { tx ->
            val matchesDir = when (ledgerFilter) {
                "CREDIT" -> tx.direction.equals("CREDIT", ignoreCase = true)
                "DEBIT" -> tx.direction.equals("DEBIT", ignoreCase = true)
                else -> true
            }
            val matchesQuery = q.isEmpty() ||
                tx.title.lowercase().contains(q) ||
                tx.type.lowercase().contains(q)
            matchesDir && matchesQuery
        }
    }

    fun handleTierWithdrawTap(tier: PayoutTier, isRedeemCode: Boolean) {
        if (profile?.accountBlocked == true) {
            onShowMessage("Your account is restricted from withdrawals. Contact support.")
            return
        }
        if (!settings.withdrawalsEnabled) {
            onShowMessage("Withdrawals are temporarily paused by admin.")
            return
        }
        if (available < tier.coins) {
            val needed = tier.coins - available
            val label = if (isRedeemCode) "${tier.tierLabel} Redeem Code" else "${tier.tierLabel} UPI Cash"
            onShowMessage("You need ${"%,d".format(needed)} more coins for $label!")
            return
        }
        activeModal = if (isRedeemCode) {
            SelectedPayoutModal.RedeemCodeSheet(tier)
        } else {
            SelectedPayoutModal.UpiCashSheet(tier)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("wallet_screen_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "header", contentType = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Max Task Wallet",
                        style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                        color = colors.textPrimary
                    )
                    Text(
                        text = "Withdraw coins for Google Play codes & UPI cash",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }
                GlassStatusPill(
                    label = if (settings.withdrawalsEnabled) "PAYOUTS LIVE" else "PAUSED",
                    statusType = if (settings.withdrawalsEnabled) "ACTIVE" else "DISABLED"
                )
            }
        }

        // Telegram-Style Dark/Light Adaptive Vault Balance Header
        item(key = "wallet_summary", contentType = "vault_summary") {
            val heroShape = RoundedCornerShape(24.dp)
            Surface(
                shape = heroShape,
                color = Color.Transparent,
                border = BorderStroke(
                    1.dp,
                    Brush.linearGradient(
                        listOf(TelegramBlue.copy(alpha = 0.65f), RoyalBlue.copy(alpha = 0.35f))
                    )
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        shape = heroShape
                        clip = true
                    }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(listOf(VaultNavyStart, VaultNavyMid, VaultBlueEnd))
                        )
                        .padding(20.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "AVAILABLE BALANCE",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            ),
                            color = PureWhite.copy(alpha = 0.78f)
                        )
                        if (reserved > 0L) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(PureWhite.copy(alpha = 0.16f))
                                    .border(1.dp, SkyBlueSoft.copy(alpha = 0.45f), RoundedCornerShape(50))
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "${"%,d".format(reserved)} RESERVED",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp
                                    ),
                                    color = PureWhite
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    CoinValueText(coins = available, fontSizeSp = 34, color = PureWhite)
                    Spacer(Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WalletHeroTile(
                            label = "Total",
                            value = "%,d".format(totalEarned),
                            modifier = Modifier.weight(1f)
                        )
                        WalletHeroTile(
                            label = "Reserved",
                            value = "%,d".format(reserved),
                            modifier = Modifier.weight(1f)
                        )
                        WalletHeroTile(
                            label = "Pending",
                            value = "%,d".format(pendingRewards),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Next Reward Progress Card (toward nearest ₹10 Redeem Code)
        item(key = "next_reward_progress", contentType = "next_reward_progress") {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("next_reward_progress_card"),
                elevated = true,
                accentGlow = TelegramBlue,
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.accentTint)
                                    .border(1.dp, colors.accentBorder, RoundedCornerShape(10.dp))
                            ) {
                                GooglePlayPrismIcon(size = 18.dp)
                            }
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Next Reward Progress",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = if (remainingToFirstTier > 0L) {
                                        "${"%,d".format(remainingToFirstTier)} coins needed for ₹10 Redeem Code!"
                                    } else {
                                        "₹10 Redeem Code unlocked! Ready to withdraw"
                                    },
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = if (remainingToFirstTier == 0L) colors.statusPositiveFg else colors.accent
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (remainingToFirstTier == 0L) colors.statusPositiveBg else colors.accentTint
                                )
                                .border(
                                    1.dp,
                                    if (remainingToFirstTier == 0L) {
                                        colors.statusPositiveFg.copy(alpha = 0.4f)
                                    } else {
                                        colors.accentBorder
                                    },
                                    RoundedCornerShape(50)
                                )
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "$progressPercent%",
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = if (remainingToFirstTier == 0L) colors.statusPositiveFg else colors.accent
                            )
                        }
                    }

                    LinearProgressIndicator(
                        progress = { animatedProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(50)),
                        color = if (remainingToFirstTier == 0L) colors.statusPositiveFg else TelegramBlue,
                        trackColor = colors.subtleSurface,
                        strokeCap = StrokeCap.Round
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${"%,d".format(available)} / ${"%,d".format(firstRewardTarget)} coins",
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            color = colors.textSecondary
                        )
                        Text(
                            text = "Target: ₹10 Gift Code",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textMuted
                        )
                    }
                }
            }
        }

        // Mode Switcher Pills: Payouts | Ledger
        item(key = "wallet_mode_tabs", contentType = "mode_tabs") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(50))
                    .background(colors.cardSurface)
                    .border(1.dp, colors.border, RoundedCornerShape(50))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(
                    Triple("PAYOUTS", "Withdraw", "wallet_tab_payouts"),
                    Triple("LEDGER", "Ledger", "wallet_tab_ledger")
                ).forEach { (id, label, tag) ->
                    val selected = activeTab == id
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(50))
                            .background(if (selected) TelegramBlue else Color.Transparent)
                            .clickable { activeTab = id }
                            .padding(vertical = 10.dp)
                            .testTag(tag)
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                            ),
                            color = if (selected) PureWhite else colors.textSecondary,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        when (activeTab) {
            "PAYOUTS" -> {
                // Google Play Redeem Codes 2x2 Grid
                item(key = "redeem_codes_header", contentType = "section_header") {
                    GlassSectionHeader(
                        title = "Redeem Codes",
                        subtitle = "Official Google Play Store digital gift codes"
                    )
                }

                items(
                    items = PAYOUT_TIERS.chunked(2),
                    key = { row -> "redeem_row_${row.joinToString("_") { it.id }}" },
                    contentType = { "payout_tier_row" }
                ) { rowTiers ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowTiers.forEach { tier ->
                            PayoutTierCard(
                                tier = tier,
                                isRedeemCode = true,
                                availableBalance = available,
                                actionBusy = actionBusy,
                                onWithdrawClick = { handleTierWithdrawTap(tier, isRedeemCode = true) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (rowTiers.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }

                // UPI Cash 2x2 Grid
                item(key = "upi_cash_header", contentType = "section_header") {
                    GlassSectionHeader(
                        title = "UPI Cash",
                        subtitle = "Direct bank transfer via verified UPI handle"
                    )
                }

                items(
                    items = PAYOUT_TIERS.chunked(2),
                    key = { row -> "upi_row_${row.joinToString("_") { it.id }}" },
                    contentType = { "payout_tier_row" }
                ) { rowTiers ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowTiers.forEach { tier ->
                            PayoutTierCard(
                                tier = tier,
                                isRedeemCode = false,
                                availableBalance = available,
                                actionBusy = actionBusy,
                                onWithdrawClick = { handleTierWithdrawTap(tier, isRedeemCode = false) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (rowTiers.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }

                // Payout History Section + Search & Status Filter
                item(key = "payout_history_header", contentType = "section_header") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        GlassSectionHeader(
                            title = "Payout History",
                            subtitle = "${filteredPayouts.size + filteredLegacyWithdrawals.size} withdrawal requests"
                        )
                        TelegramSearchBar(
                            query = searchQuery,
                            onQueryChange = { searchQuery = it },
                            placeholder = "Search tier, UPI handle, status, or redeem code...",
                            testTagName = "wallet_search_bar"
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(listOf("ALL", "PENDING", "COMPLETED", "REJECTED"), key = { it }) { filter ->
                                val selected = historyStatusFilter == filter
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(if (selected) TelegramBlue else colors.cardSurface)
                                        .border(
                                            1.dp,
                                            if (selected) TelegramBlue else colors.border,
                                            RoundedCornerShape(50)
                                        )
                                        .clickable { historyStatusFilter = filter }
                                        .padding(horizontal = 14.dp, vertical = 7.dp)
                                        .testTag("payout_history_filter_$filter")
                                ) {
                                    Text(
                                        text = filter,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (selected) PureWhite else colors.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                if (filteredPayouts.isEmpty() && filteredLegacyWithdrawals.isEmpty()) {
                    item(key = "payout_history_empty", contentType = "empty") {
                        GlassEmptyState(
                            icon = Icons.Rounded.AccountBalanceWallet,
                            title = if (q.isNotEmpty() || historyStatusFilter != "ALL") {
                                "No Matching Payouts"
                            } else {
                                "No Payout Requests Yet"
                            },
                            message = if (q.isNotEmpty() || historyStatusFilter != "ALL") {
                                "Try clearing your filter or search keyword."
                            } else {
                                "Reach 1,250 coins and tap Withdraw on any Google Play Redeem Code or UPI Cash card above."
                            }
                        )
                    }
                } else {
                    items(
                        items = filteredPayouts,
                        key = { "payout_${it.id}" },
                        contentType = { "payout_request" }
                    ) { req ->
                        PayoutHistoryCard(
                            request = req,
                            onCopiedCode = { code ->
                                onShowMessage("Copied to clipboard: $code")
                            }
                        )
                    }
                    items(
                        items = filteredLegacyWithdrawals,
                        key = { "legacy_wd_${it.id}" },
                        contentType = { "legacy_withdrawal" }
                    ) { wd ->
                        WithdrawalHistoryCard(wd)
                    }
                }
            }

            "LEDGER" -> {
                item(key = "ledger_search", contentType = "search") {
                    TelegramSearchBar(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        placeholder = "Search transactions or reward logs...",
                        testTagName = "wallet_search_bar"
                    )
                }

                item(key = "tx_history_header", contentType = "ledger_header") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        GlassSectionHeader(
                            title = "Transaction Ledger",
                            subtitle = "Immutable backend audit log (${filteredTransactions.size})"
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("ALL" to "All", "CREDIT" to "Credits", "DEBIT" to "Debits").forEach { (id, label) ->
                                val selected = ledgerFilter == id
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(if (selected) TelegramBlue else colors.cardSurface)
                                        .border(
                                            1.dp,
                                            if (selected) TelegramBlue else colors.border,
                                            RoundedCornerShape(50)
                                        )
                                        .clickable { ledgerFilter = id }
                                        .padding(horizontal = 16.dp, vertical = 7.dp)
                                        .testTag("ledger_filter_$id")
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (selected) PureWhite else colors.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                if (filteredTransactions.isEmpty()) {
                    item(key = "tx_history_empty", contentType = "empty") {
                        GlassEmptyState(
                            icon = Icons.Rounded.ReceiptLong,
                            title = if (q.isNotEmpty()) "No Matching Transactions" else "Ledger Empty",
                            message = if (q.isNotEmpty()) {
                                "Try searching for another keyword."
                            } else {
                                "Approved tasks, verified ad rewards, referral bonuses, and payout withdrawals appear here."
                            }
                        )
                    }
                } else {
                    items(filteredTransactions, key = { it.id }, contentType = { "transaction" }) { tx ->
                        TransactionRowCard(tx)
                    }
                }
            }
        }
    }

    // Confirmation Bottom Sheet for Google Play Redeem Code or UPI Cash
    val modal = activeModal
    if (modal != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { if (!actionBusy) activeModal = null },
            sheetState = sheetState,
            containerColor = colors.cardElevated,
            contentColor = colors.textPrimary
        ) {
            when (modal) {
                is SelectedPayoutModal.RedeemCodeSheet -> {
                    RedeemCodeConfirmationSheetContent(
                        tier = modal.tier,
                        defaultEmail = profile?.email.orEmpty(),
                        availableBalance = available,
                        actionBusy = actionBusy,
                        onCancel = { activeModal = null },
                        onConfirm = { deliveryContact ->
                            onSubmitRedeemCodePayout(modal.tier, deliveryContact)
                            activeModal = null
                        }
                    )
                }

                is SelectedPayoutModal.UpiCashSheet -> {
                    UpiCashConfirmationSheetContent(
                        tier = modal.tier,
                        availableBalance = available,
                        actionBusy = actionBusy,
                        onCancel = { activeModal = null },
                        onConfirm = { upiId ->
                            onSubmitUpiPayout(modal.tier, upiId)
                            activeModal = null
                        }
                    )
                }
            }
        }
    }

    if (successEvent != null) {
        WalletSuccessDialog(
            event = successEvent,
            onDismiss = onDismissSuccessEvent
        )
    }
}

@Composable
private fun RedeemCodeConfirmationSheetContent(
    tier: PayoutTier,
    defaultEmail: String,
    availableBalance: Long,
    actionBusy: Boolean,
    onCancel: () -> Unit,
    onConfirm: (deliveryContact: String) -> Unit
) {
    val colors = MaxTaskTheme.colors
    var contactInput by remember(tier.id, defaultEmail) { mutableStateOf(defaultEmail) }
    val trimmedContact = contactInput.trim()
    val contactValid = trimmedContact.length >= 5
    val balanceAfter = (availableBalance - tier.coins).coerceAtLeast(0L)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.accentTint)
                    .border(1.dp, colors.accentBorder, RoundedCornerShape(14.dp))
            ) {
                GooglePlayPrismIcon(size = 24.dp)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Withdraw ${tier.tierLabel} Redeem Code",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = colors.textPrimary
                )
                Text(
                    text = "Official Google Play Store Gift Code",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(colors.subtleSurface)
                .border(1.dp, colors.border, RoundedCornerShape(14.dp))
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Coin Cost", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                Text(
                    text = "${"%,d".format(tier.coins)} Coins",
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = colors.accent
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("Remaining After", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                Text(
                    text = "${"%,d".format(balanceAfter)} Coins",
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = colors.textPrimary
                )
            }
        }

        GlassTextField(
            value = contactInput,
            onValueChange = { contactInput = it.take(120) },
            label = "Email or WhatsApp Number",
            placeholder = "e.g. you@gmail.com or +91 98XXXXXXXX",
            testTagName = "redeem_delivery_contact_input"
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(colors.accentTint)
                .border(1.dp, colors.accentBorder, RoundedCornerShape(12.dp))
                .padding(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "${"%,d".format(tier.coins)} coins will move to Reserved while pending. Once approved, your 16-digit Play Store code also appears directly in Payout History.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textPrimary
            )
        }

        if (contactInput.isNotBlank() && !contactValid) {
            Text(
                text = "Enter a valid email address or WhatsApp number (at least 5 characters).",
                style = MaterialTheme.typography.bodySmall,
                color = colors.statusNegativeFg
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            GlassSecondaryButton(
                text = "Cancel",
                accentColor = colors.textPrimary,
                enabled = !actionBusy,
                onClick = onCancel,
                modifier = Modifier.weight(0.38f)
            )
            GlassPrimaryButton(
                text = "Confirm Withdraw",
                icon = Icons.Rounded.Bolt,
                enabled = contactValid && !actionBusy,
                loading = actionBusy,
                pillShape = true,
                testTagName = "confirm_redeem_withdraw_button",
                onClick = { onConfirm(trimmedContact) },
                modifier = Modifier.weight(0.62f)
            )
        }
    }
}

@Composable
private fun UpiCashConfirmationSheetContent(
    tier: PayoutTier,
    availableBalance: Long,
    actionBusy: Boolean,
    onCancel: () -> Unit,
    onConfirm: (upiId: String) -> Unit
) {
    val colors = MaxTaskTheme.colors
    var upiInput by remember(tier.id) { mutableStateOf("") }
    val trimmedUpi = upiInput.trim()
    val upiValid = remember(trimmedUpi) {
        trimmedUpi.matches(Regex("^[a-zA-Z0-9._\\-]+@[a-zA-Z0-9]+$"))
    }
    val balanceAfter = (availableBalance - tier.coins).coerceAtLeast(0L)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.accentTint)
                    .border(1.dp, colors.accentBorder, RoundedCornerShape(14.dp))
            ) {
                Icon(
                    imageVector = Icons.Rounded.CurrencyRupee,
                    contentDescription = "UPI Cash",
                    tint = colors.accent,
                    modifier = Modifier.size(24.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Withdraw ${tier.tierLabel} UPI Cash",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = colors.textPrimary
                )
                Text(
                    text = "Verified UPI bank transfer",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(colors.subtleSurface)
                .border(1.dp, colors.border, RoundedCornerShape(14.dp))
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Coin Cost", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                Text(
                    text = "${"%,d".format(tier.coins)} Coins",
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = colors.accent
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("Remaining After", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                Text(
                    text = "${"%,d".format(balanceAfter)} Coins",
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = colors.textPrimary
                )
            }
        }

        GlassTextField(
            value = upiInput,
            onValueChange = { upiInput = it.take(100) },
            label = "Your UPI ID",
            placeholder = "name@upi",
            testTagName = "upi_payout_id_input"
        )

        if (upiInput.isNotBlank() && !upiValid) {
            Text(
                text = "Enter a valid UPI ID (e.g. name@upi, mobile@ybl, user@okicici).",
                style = MaterialTheme.typography.bodySmall,
                color = colors.statusNegativeFg
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(colors.accentTint)
                .border(1.dp, colors.accentBorder, RoundedCornerShape(12.dp))
                .padding(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "${"%,d".format(tier.coins)} coins are safely reserved on submission. Rejected requests are automatically refunded.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textPrimary
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            GlassSecondaryButton(
                text = "Cancel",
                accentColor = colors.textPrimary,
                enabled = !actionBusy,
                onClick = onCancel,
                modifier = Modifier.weight(0.38f)
            )
            GlassPrimaryButton(
                text = "Confirm Withdraw",
                icon = Icons.Rounded.Send,
                enabled = upiValid && !actionBusy,
                loading = actionBusy,
                pillShape = true,
                testTagName = "confirm_upi_withdraw_button",
                onClick = { onConfirm(trimmedUpi) },
                modifier = Modifier.weight(0.62f)
            )
        }
    }
}

@Composable
private fun WalletHeroTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(PureWhite.copy(alpha = 0.10f))
            .border(1.dp, PureWhite.copy(alpha = 0.18f), RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = PureWhite.copy(alpha = 0.80f),
            maxLines = 1
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = value,
            fontFamily = MonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            color = PureWhite,
            maxLines = 1
        )
    }
}
