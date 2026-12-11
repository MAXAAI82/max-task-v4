package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.AdClaim
import com.example.data.model.Announcement
import com.example.data.model.AppSettings
import com.example.data.model.PromoBanner
import com.example.data.model.TaskItem
import com.example.data.model.TaskSubmission
import com.example.data.model.UserNotification
import com.example.data.model.UserProfile
import com.example.data.model.WalletTransaction
import com.example.ui.components.CoinValueText
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassEmptyState
import com.example.ui.components.GlassPrimaryButton
import com.example.ui.components.GlassSecondaryButton
import com.example.ui.components.GlassSectionHeader
import com.example.ui.components.GlassStatusPill
import com.example.ui.components.UnityBannerAdView
import com.example.ui.theme.BorderGrey
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.MaxTaskTheme
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.SkyBlueSoft
import com.example.ui.theme.TelegramBlue
import com.example.ui.theme.VaultBlueEnd
import com.example.ui.theme.VaultNavyMid
import com.example.ui.theme.VaultNavyStart
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun HomeScreen(
    profile: UserProfile?,
    settings: AppSettings,
    tasks: List<TaskItem>,
    submissions: List<TaskSubmission>,
    adClaims: List<AdClaim>,
    transactions: List<WalletTransaction>,
    banners: List<PromoBanner>,
    announcements: List<Announcement>,
    notifications: List<UserNotification>,
    todayDateKey: String,
    onNavigateTab: (String) -> Unit,
    onMarkNotificationRead: (String) -> Unit,
    onCopyReferralCode: (String) -> Unit,
    onSecretAdminTriggered: () -> Unit,
    onStatusMessage: (String) -> Unit
) {
    val colors = MaxTaskTheme.colors
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    // Discreet 7-tap entry on MAX TASK logo to open the Secret Admin Panel
    var logoTapCount by remember { mutableIntStateOf(0) }
    var lastTapMs by remember { mutableLongStateOf(0L) }
    var showNotificationsDialog by remember { mutableStateOf(false) }

    val todayAdClaims = remember(adClaims, todayDateKey) {
        adClaims.filter { it.dateKey == todayDateKey }
    }
    val todayAdsWatched = todayAdClaims.size
    val dailyLimit = settings.dailyAdLimit.toInt().coerceAtLeast(1)
    val remainingAds = (dailyLimit - todayAdsWatched).coerceAtLeast(0)
    val adProgress by animateFloatAsState(
        targetValue = (todayAdsWatched.toFloat() / dailyLimit.toFloat()).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "home_ads_progress"
    )

    val pendingTaskCoins = remember(submissions) {
        submissions.filter { it.status == "PENDING" }.sumOf { it.rewardCoins }
    }
    val pendingAdCoins = remember(adClaims) {
        adClaims.filter { it.status == "PENDING_VERIFICATION" }.sumOf { it.rewardCoins }
    }
    val totalPendingRewards = pendingTaskCoins + pendingAdCoins

    val todayEarnedCoins = remember(transactions, todayDateKey) {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        transactions.filter { tx ->
            tx.direction == "CREDIT" && tx.createdAt != null && sdf.format(tx.createdAt.toDate()) == todayDateKey
        }.sumOf { it.amountCoins }
    }

    val unreadCount = remember(notifications) { notifications.count { !it.read } }
    val submissionByTaskId = remember(submissions) { submissions.associateBy { it.taskId } }
    val previewTasks = remember(tasks) { tasks.take(4) }
    val previewAnnouncements = remember(announcements) { announcements.take(3) }
    val previewTransactions = remember(transactions) { transactions.take(5) }
    val displayName = remember(profile?.displayName) {
        profile?.displayName?.ifBlank { null }
            ?: runCatching { Firebase.auth.currentUser?.displayName }.getOrNull()?.ifBlank { null }
            ?: "MaxTask Member"
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("home_dashboard_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Compact Telegram-Style Header
        item(key = "top_bar", contentType = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            val now = System.currentTimeMillis()
                            logoTapCount = if (now - lastTapMs <= 2200L) logoTapCount + 1 else 1
                            lastTapMs = now
                            if (logoTapCount in 5..6) {
                                onStatusMessage("${7 - logoTapCount} more tap(s) to open Admin Vault")
                            } else if (logoTapCount >= 7) {
                                logoTapCount = 0
                                onSecretAdminTriggered()
                            }
                        }
                        .padding(vertical = 4.dp, horizontal = 2.dp)
                        .testTag("max_task_logo_button")
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_maxtask_app_icon),
                        contentDescription = "Max Task logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, colors.accentBorder, RoundedCornerShape(12.dp))
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = displayName,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Spacer(Modifier.width(5.dp))
                            Icon(
                                imageVector = Icons.Rounded.Verified,
                                contentDescription = "Verified account",
                                tint = TelegramBlue,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = "MAX TASK • Instant Cloud Rewards",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(Modifier.width(8.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box {
                        IconButton(
                            onClick = { showNotificationsDialog = true },
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(colors.cardSurface)
                                .border(1.dp, colors.border, CircleShape)
                                .testTag("home_notifications_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Notifications,
                                contentDescription = "Notifications",
                                tint = colors.textPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        if (unreadCount > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(TelegramBlue),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = unreadCount.coerceAtMost(9).toString(),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = PureWhite
                                )
                            }
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(colors.accentTint)
                            .border(1.2.dp, colors.accentBorder, CircleShape)
                            .clickable { onNavigateTab("profile") }
                            .testTag("home_profile_avatar"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!profile?.photoUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = profile?.photoUrl,
                                contentDescription = "Profile photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text(
                                text = (displayName.firstOrNull()?.uppercaseChar() ?: 'M').toString(),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = colors.accent
                            )
                        }
                    }
                }
            }
        }

        // Blocked / Maintenance Warning Banner if active
        if (profile?.accountBlocked == true || settings.maintenanceMode) {
            item(key = "status_alert", contentType = "alert") {
                GlassCard(accentGlow = colors.statusNegativeFg) {
                    Text(
                        text = if (profile?.accountBlocked == true) {
                            "Account Restricted: Contact an administrator to review your account status."
                        } else {
                            "Maintenance Mode Active: Some reward actions are temporarily paused."
                        },
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.statusNegativeFg
                    )
                }
            }
        }

        // 2. Modern High-Contrast Vault Card (Dark Navy -> Electric Blue Gradient)
        item(key = "hero_wallet", contentType = "hero_vault") {
            val heroShape = RoundedCornerShape(24.dp)
            Surface(
                onClick = { onNavigateTab("wallet") },
                shape = heroShape,
                color = Color.Transparent,
                border = BorderStroke(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        listOf(TelegramBlue.copy(alpha = 0.65f), RoyalBlue.copy(alpha = 0.35f))
                    )
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        shape = heroShape
                        clip = true
                    }
                    .testTag("home_wallet_card")
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(VaultNavyStart, VaultNavyMid, VaultBlueEnd)
                            )
                        )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "AVAILABLE WALLET BALANCE",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp
                                ),
                                color = PureWhite.copy(alpha = 0.78f)
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(
                                        if (profile?.accountBlocked == true) colors.statusNegativeBg
                                        else PureWhite.copy(alpha = 0.14f)
                                    )
                                    .border(
                                        1.dp,
                                        if (profile?.accountBlocked == true) colors.statusNegativeFg.copy(alpha = 0.5f)
                                        else SkyBlueSoft.copy(alpha = 0.45f),
                                        RoundedCornerShape(50)
                                    )
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = if (profile?.accountBlocked == true) "RESTRICTED" else "VERIFIED VAULT ✓",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp
                                    ),
                                    color = PureWhite,
                                    maxLines = 1
                                )
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        CoinValueText(
                            coins = profile?.availableBalance ?: 0L,
                            fontSizeSp = 34,
                            color = PureWhite
                        )

                        Spacer(Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            VaultMetricTile(
                                icon = Icons.Rounded.TrendingUp,
                                iconTint = SkyBlueSoft,
                                label = "Total Earned",
                                value = "%,d".format(profile?.totalEarned ?: 0L),
                                modifier = Modifier.weight(1f)
                            )
                            VaultMetricTile(
                                icon = Icons.Rounded.Bolt,
                                iconTint = EmeraldVerified,
                                label = "Today Credited",
                                value = "+%,d".format(todayEarnedCoins),
                                modifier = Modifier.weight(1f)
                            )
                            VaultMetricTile(
                                icon = Icons.Rounded.Schedule,
                                iconTint = PureWhite.copy(alpha = 0.85f),
                                label = "Pending",
                                value = "%,d".format(totalPendingRewards),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // 3. Daily Rewarded Ads Card
        item(key = "daily_ads_section", contentType = "daily_ads") {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                accentGlow = TelegramBlue,
                elevated = true
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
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
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(listOf(TelegramBlue, RoyalBlue))
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Rewarded Ads",
                                    tint = PureWhite,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Daily Rewarded Ads",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "+${settings.rewardPerAd} coins instant wallet credit",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        GlassStatusPill(
                            label = if (settings.adsEnabled) "$remainingAds Remaining" else "Paused",
                            statusType = if (settings.adsEnabled && remainingAds > 0) "ACTIVE" else "PENDING"
                        )
                    }

                    Spacer(Modifier.height(14.dp))

                    LinearProgressIndicator(
                        progress = { adProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(50)),
                        color = TelegramBlue,
                        trackColor = colors.subtleSurface,
                        strokeCap = StrokeCap.Round
                    )

                    Spacer(Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "$todayAdsWatched / $dailyLimit watched today",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                        Text(
                            text = "Resets 00:00 UTC",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textMuted
                        )
                    }

                    Spacer(Modifier.height(14.dp))

                    GlassPrimaryButton(
                        text = if (settings.adsEnabled) "Open Daily Ads Hub" else "Ads Currently Paused",
                        icon = Icons.Rounded.PlayCircle,
                        enabled = settings.adsEnabled,
                        pillShape = true,
                        testTagName = "home_watch_ads_button",
                        onClick = { onNavigateTab("ads") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        if (settings.enableUnityBanner) {
            item(key = "home_unity_banner", contentType = "unity_banner") {
                UnityBannerAdView(
                    enabled = settings.enableUnityBanner,
                    placementId = settings.effectiveUnityBannerPlacementId(),
                    gameId = settings.effectiveUnityGameId(),
                    testMode = settings.effectiveUnityTestMode()
                )
            }
        }

        // 4. Available Tasks (Clean Telegram-Style Grouped List)
        item(key = "tasks_preview_header", contentType = "section_header") {
            GlassSectionHeader(
                title = "Available Tasks",
                subtitle = "${tasks.size} active missions ready",
                actionLabel = "View All",
                onActionClick = { onNavigateTab("tasks") }
            )
        }

        if (previewTasks.isEmpty()) {
            item(key = "tasks_empty", contentType = "empty_state") {
                GlassEmptyState(
                    icon = Icons.Rounded.TaskAlt,
                    title = "No Active Tasks Yet",
                    message = "Tasks published by administrators will appear here instantly in real time."
                )
            }
        } else {
            item(key = "tasks_grouped_list", contentType = "tasks_group") {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        previewTasks.forEachIndexed { index, task ->
                            val submission = submissionByTaskId[task.id]
                            TelegramTaskListRow(
                                task = task,
                                submission = submission,
                                onClick = { onNavigateTab("tasks") }
                            )
                            if (index < previewTasks.lastIndex) {
                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = colors.divider,
                                    modifier = Modifier.padding(start = 68.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 5. Admin-Created Featured Promotional Banners
        if (banners.isNotEmpty()) {
            item(key = "promo_banners_header", contentType = "section_header") {
                GlassSectionHeader(
                    title = "Featured Promotions",
                    subtitle = "Live campaigns published by Max Task"
                )
            }
            item(key = "promo_banners_row", contentType = "promo_row") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(banners, key = { it.id }, contentType = { "promo_banner" }) { banner ->
                        PromoBannerCard(
                            banner = banner,
                            onAction = {
                                val url = banner.actionUrl
                                if (!url.isNullOrBlank() && (url.startsWith("https://") || url.startsWith("http://"))) {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                    }
                                } else {
                                    onNavigateTab("tasks")
                                }
                            }
                        )
                    }
                }
            }
        }

        // 6. Referral Bonus Highlight Card
        item(key = "referral_highlight", contentType = "referral_card") {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                accentGlow = TelegramBlue
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(colors.accentTint)
                                .border(1.dp, colors.accentBorder, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CardGiftcard,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Invite & Earn +${settings.referralBonusCoins} Coins",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = colors.textPrimary
                            )
                            Text(
                                text = settings.referralConditionText,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val code = profile?.referralCode.orEmpty().ifBlank { "LOADING" }
                        GlassSecondaryButton(
                            text = "Copy $code",
                            accentColor = TelegramBlue,
                            testTagName = "home_copy_referral_button",
                            onClick = {
                                if (code != "LOADING") {
                                    clipboard.setText(AnnotatedString(code))
                                    onCopyReferralCode(code)
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                        GlassSecondaryButton(
                            text = "Referral Hub",
                            icon = Icons.AutoMirrored.Rounded.ArrowForward,
                            accentColor = colors.textPrimary,
                            testTagName = "home_referral_hub_button",
                            onClick = { onNavigateTab("profile") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 7. Latest Announcements
        item(key = "announcements_header", contentType = "section_header") {
            GlassSectionHeader(
                title = "Latest Announcements",
                subtitle = "Official notices from Max Task admins"
            )
        }

        if (previewAnnouncements.isEmpty()) {
            item(key = "announcements_empty", contentType = "empty_state") {
                GlassEmptyState(
                    icon = Icons.Rounded.Campaign,
                    title = "All Caught Up",
                    message = "Admin broadcasts and new task alerts will show here."
                )
            }
        } else {
            items(
                items = previewAnnouncements,
                key = { "ann_${it.id}" },
                contentType = { "announcement" }
            ) { ann ->
                GlassCard(modifier = Modifier.fillMaxWidth(), accentGlow = TelegramBlue) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = ann.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = colors.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            GlassStatusPill(label = ann.category, statusType = ann.category)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = ann.body,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                }
            }
        }

        // 8. Recent Earning History
        item(key = "recent_history_header", contentType = "section_header") {
            GlassSectionHeader(
                title = "Recent Earning History",
                subtitle = "Verified backend ledger records",
                actionLabel = "Wallet",
                onActionClick = { onNavigateTab("wallet") }
            )
        }

        if (previewTransactions.isEmpty()) {
            item(key = "tx_empty", contentType = "empty_state") {
                GlassEmptyState(
                    icon = Icons.Rounded.ReceiptLong,
                    title = "No Transactions Yet",
                    message = "Complete tasks, watch rewarded ads, or invite friends to build your verified ledger."
                )
            }
        } else {
            items(
                items = previewTransactions,
                key = { "home_tx_${it.id}" },
                contentType = { "transaction" }
            ) { tx ->
                TransactionRowCard(tx)
            }
        }
    }

    if (showNotificationsDialog) {
        NotificationsDialog(
            notifications = notifications,
            onDismiss = { showNotificationsDialog = false },
            onMarkRead = onMarkNotificationRead
        )
    }
}

@Composable
private fun VaultMetricTile(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(PureWhite.copy(alpha = 0.10f))
            .border(1.dp, PureWhite.copy(alpha = 0.18f), RoundedCornerShape(14.dp))
            .padding(horizontal = 9.dp, vertical = 10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = PureWhite.copy(alpha = 0.80f),
                maxLines = 1,
                softWrap = false
            )
        }
        Spacer(Modifier.height(5.dp))
        Text(
            text = value,
            fontFamily = MonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            color = PureWhite,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TelegramTaskListRow(
    task: TaskItem,
    submission: TaskSubmission?,
    onClick: () -> Unit
) {
    val colors = MaxTaskTheme.colors
    val taskIcon = when (task.category.uppercase()) {
        "SOCIAL" -> Icons.Rounded.Public
        "FEATURED" -> Icons.Rounded.Star
        "SPECIAL" -> Icons.Rounded.Bolt
        else -> Icons.Rounded.TaskAlt
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(colors.accentTint)
                .border(1.dp, colors.accentBorder, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = taskIcon,
                contentDescription = task.category,
                tint = colors.accent,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = task.title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = task.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (submission != null) {
                    GlassStatusPill(label = submission.status, statusType = submission.status)
                }
            }
        }
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(colors.accentTint)
                .border(1.dp, colors.accentBorder, RoundedCornerShape(50))
                .padding(horizontal = 10.dp, vertical = 5.dp)
        ) {
            Text(
                text = "+${task.rewardCoins} Coins",
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = colors.accent,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun PromoBannerCard(
    banner: PromoBanner,
    onAction: () -> Unit
) {
    val colors = MaxTaskTheme.colors
    val shape = RoundedCornerShape(20.dp)
    Surface(
        onClick = onAction,
        shape = shape,
        color = colors.cardElevated,
        border = BorderStroke(1.dp, colors.accentBorder),
        modifier = Modifier
            .width(284.dp)
            .height(144.dp)
            .graphicsLayer {
                this.shape = shape
                clip = true
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        listOf(VaultNavyStart, VaultNavyMid, RoyalBlue.copy(alpha = 0.85f))
                    )
                )
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                GlassStatusPill(label = banner.badge, statusType = banner.bannerType)
                Column {
                    Text(
                        text = banner.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = PureWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = banner.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = PureWhite.copy(alpha = 0.80f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun TransactionRowCard(tx: WalletTransaction) {
    val colors = MaxTaskTheme.colors
    val isCredit = tx.direction == "CREDIT"
    val accent = if (isCredit) colors.statusPositiveFg else colors.statusNegativeFg
    val dateStr = remember(tx.createdAt) {
        tx.createdAt?.let {
            SimpleDateFormat("MMM dd, HH:mm", Locale.US).format(it.toDate())
        } ?: "Just now"
    }
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        accentGlow = if (isCredit) TelegramBlue else BorderGrey,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tx.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${tx.type.replace('_', ' ')} • $dateStr",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = "${if (isCredit) "+" else "-"}${tx.amountCoins}",
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = accent
            )
        }
    }
}

@Composable
private fun NotificationsDialog(
    notifications: List<UserNotification>,
    onDismiss: () -> Unit,
    onMarkRead: (String) -> Unit
) {
    val colors = MaxTaskTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.cardElevated,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        title = {
            Text(
                "Notifications (${notifications.size})",
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary
            )
        },
        text = {
            if (notifications.isEmpty()) {
                Text(
                    "No personal notifications yet. Task approvals, ad verifications, and payout updates appear here.",
                    color = colors.textSecondary
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.height(320.dp)
                ) {
                    items(notifications, key = { it.id }, contentType = { "notification" }) { notif ->
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            accentGlow = if (notif.read) BorderGrey else TelegramBlue,
                            contentPadding = PaddingValues(12.dp),
                            onClick = { if (!notif.read) onMarkRead(notif.id) }
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = notif.title,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.textPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (!notif.read) {
                                        GlassStatusPill(label = "NEW", statusType = "ACTIVE")
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = "Read",
                                            tint = colors.textMuted,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = notif.body,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = colors.accent, fontWeight = FontWeight.Bold)
            }
        }
    )
}
