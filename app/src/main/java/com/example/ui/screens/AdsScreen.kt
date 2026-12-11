package com.example.ui.screens

import android.app.Activity
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ads.RewardedAdLoadState
import com.example.data.ads.RewardedAdProvider
import com.example.data.model.AD_PROVIDER_ADMOB
import com.example.data.model.AD_PROVIDER_AUTO_FALLBACK
import com.example.data.model.AD_PROVIDER_UNITY
import com.example.data.model.AdClaim
import com.example.data.model.AppSettings
import com.example.data.model.DEFAULT_TEST_REWARDED_AD_UNIT_ID
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassEmptyState
import com.example.ui.components.GlassPrimaryButton
import com.example.ui.components.GlassSecondaryButton
import com.example.ui.components.GlassSectionHeader
import com.example.ui.components.GlassStatusPill
import com.example.ui.components.UnityBannerAdView
import com.example.ui.theme.BorderGrey
import com.example.ui.theme.MaxTaskTheme
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.SkyBlueSoft
import com.example.ui.theme.TelegramBlue
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun AdsScreen(
    settings: AppSettings,
    settingsReady: Boolean = true,
    adClaims: List<AdClaim>,
    adLoadState: RewardedAdLoadState,
    todayDateKey: String,
    actionBusy: Boolean,
    onPreloadAd: () -> Unit,
    onRetryLoadAd: () -> Unit = onPreloadAd,
    onWatchAd: (Activity) -> Unit
) {
    val colors = MaxTaskTheme.colors
    val context = LocalContext.current
    val activity = context as? Activity

    val todayClaims = remember(adClaims, todayDateKey) {
        adClaims.filter { it.dateKey == todayDateKey }
    }
    val completedToday = todayClaims.size
    val dailyLimit = settings.dailyAdLimit.toInt().coerceAtLeast(1)
    val remainingToday = (dailyLimit - completedToday).coerceAtLeast(0)
    val animatedProgress by animateFloatAsState(
        targetValue = (completedToday.toFloat() / dailyLimit.toFloat()).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "ads_ring_progress"
    )

    val activeProvider = settings.normalizedAdProvider()
    val effectiveAdmobUnitId = settings.effectiveRewardedAdUnitId()
    val effectiveUnityGameId = settings.effectiveUnityGameId()
    val effectiveUnityPlacement = settings.effectiveUnityPlacementId()
    val unityTestMode = settings.effectiveUnityTestMode()

    val isCurrentTestMode = when (adLoadState) {
        is RewardedAdLoadState.Ready -> adLoadState.isTestUnit
        else -> when (activeProvider) {
            AD_PROVIDER_ADMOB -> settings.admobTestMode || effectiveAdmobUnitId == DEFAULT_TEST_REWARDED_AD_UNIT_ID
            else -> unityTestMode
        }
    }

    val headerPillLabel = when (adLoadState) {
        is RewardedAdLoadState.Ready -> {
            if (adLoadState.provider == RewardedAdProvider.UNITY) {
                if (adLoadState.isTestUnit) "UNITY • TEST" else "LIVE UNITY"
            } else {
                if (adLoadState.isTestUnit) "ADMOB • TEST" else "LIVE ADMOB"
            }
        }
        is RewardedAdLoadState.Loading -> {
            if (adLoadState.provider == RewardedAdProvider.UNITY) "UNITY" else "ADMOB"
        }
        else -> when (activeProvider) {
            AD_PROVIDER_ADMOB -> if (isCurrentTestMode) "ADMOB • TEST" else "LIVE ADMOB"
            AD_PROVIDER_AUTO_FALLBACK -> "AUTO WATERFALL"
            else -> if (isCurrentTestMode) "UNITY • TEST" else "LIVE UNITY"
        }
    }

    LaunchedEffect(
        settingsReady,
        settings.adsEnabled,
        activeProvider,
        effectiveAdmobUnitId,
        effectiveUnityGameId,
        effectiveUnityPlacement,
        unityTestMode,
        completedToday
    ) {
        if (!settingsReady) return@LaunchedEffect
        val loadedStalePlacement = (adLoadState as? RewardedAdLoadState.Ready)?.let { ready ->
            when (ready.provider) {
                RewardedAdProvider.UNITY ->
                    activeProvider == AD_PROVIDER_ADMOB ||
                        ready.adUnitId != effectiveUnityPlacement ||
                        ready.isTestUnit != unityTestMode
                RewardedAdProvider.ADMOB ->
                    activeProvider == AD_PROVIDER_UNITY ||
                        ready.adUnitId != effectiveAdmobUnitId
            }
        } == true
        if (settings.adsEnabled && remainingToday > 0 &&
            (adLoadState is RewardedAdLoadState.Idle || loadedStalePlacement)
        ) {
            onPreloadAd()
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("ads_screen_list"),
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
                        text = "Daily Rewarded Ads",
                        style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                        color = colors.textPrimary
                    )
                    Text(
                        text = "Instant wallet credit on completion",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }
                GlassStatusPill(
                    label = headerPillLabel,
                    statusType = if (isCurrentTestMode) "PENDING" else "VERIFIED"
                )
            }
        }

        // Main Progress Gauge Card
        item(key = "ads_gauge_card", contentType = "gauge") {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                elevated = true,
                accentGlow = TelegramBlue
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier.size(176.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val trackColor = colors.subtleSurface
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val strokeWidth = 14.dp.toPx()
                            val inset = strokeWidth / 2f
                            val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                            drawArc(
                                color = trackColor,
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                            )
                            drawArc(
                                brush = Brush.sweepGradient(
                                    listOf(TelegramBlue, SkyBlueSoft, RoyalBlue, TelegramBlue)
                                ),
                                startAngle = -90f,
                                sweepAngle = 360f * animatedProgress,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "$completedToday / $dailyLimit",
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 30.sp,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "$remainingToday remaining",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "+${settings.rewardPerAd} coins / ad",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = colors.accent
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    val (statusText, statusColor) = when {
                        !settingsReady -> "Syncing ad configuration..." to colors.textSecondary
                        !settings.adsEnabled -> "Daily ads are currently paused by admin" to colors.statusNegativeFg
                        remainingToday == 0 -> "Daily limit complete! Resets automatically at 00:00 UTC" to colors.statusPositiveFg
                        adLoadState is RewardedAdLoadState.Loading ->
                            adLoadState.statusMessage to colors.textSecondary
                        adLoadState is RewardedAdLoadState.Ready -> {
                            val networkLabel = if (adLoadState.provider == RewardedAdProvider.UNITY) {
                                "Unity Rewarded Ad"
                            } else {
                                "AdMob Rewarded Ad"
                            }
                            "$networkLabel Ready — watch to completion to earn" to colors.accent
                        }
                        adLoadState is RewardedAdLoadState.Unavailable -> adLoadState.reason to colors.statusWarningFg
                        else -> "Tap Retry to fetch a Rewarded Video Ad" to colors.textSecondary
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.inputSurface)
                            .border(1.dp, statusColor.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                            .padding(12.dp)
                    ) {
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = statusColor,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Spacer(Modifier.height(16.dp))

                    GlassPrimaryButton(
                        text = when {
                            !settingsReady -> "Syncing Ad Settings..."
                            !settings.adsEnabled -> "Ads Paused by Admin"
                            remainingToday == 0 -> "Daily Limit Reached ($dailyLimit/$dailyLimit)"
                            adLoadState is RewardedAdLoadState.Loading -> adLoadState.statusMessage
                            adLoadState is RewardedAdLoadState.Ready -> "Watch Ad (+${settings.rewardPerAd} Coins)"
                            else -> "Ad Not Loaded Yet"
                        },
                        icon = Icons.Rounded.PlayCircle,
                        loading = !settingsReady || adLoadState is RewardedAdLoadState.Loading || actionBusy,
                        enabled = settingsReady &&
                            settings.adsEnabled &&
                            remainingToday > 0 &&
                            adLoadState is RewardedAdLoadState.Ready &&
                            activity != null &&
                            !actionBusy,
                        pillShape = true,
                        testTagName = "watch_rewarded_ad_button",
                        onClick = {
                            if (activity != null) {
                                onWatchAd(activity)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(10.dp))

                    GlassSecondaryButton(
                        text = if (adLoadState is RewardedAdLoadState.Unavailable) {
                            "Retry Loading Ad"
                        } else {
                            "Reload Ad Inventory"
                        },
                        icon = Icons.Rounded.Refresh,
                        accentColor = TelegramBlue,
                        enabled = settings.adsEnabled &&
                            remainingToday > 0 &&
                            adLoadState !is RewardedAdLoadState.Loading,
                        testTagName = "reload_ad_button",
                        onClick = onRetryLoadAd,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        if (settings.enableUnityBanner) {
            item(key = "unity_banner_ad", contentType = "unity_banner") {
                UnityBannerAdView(
                    enabled = settings.enableUnityBanner,
                    placementId = settings.effectiveUnityBannerPlacementId(),
                    gameId = effectiveUnityGameId,
                    testMode = unityTestMode
                )
            }
        }

        // Dual-Network Verification Transparency Card
        item(key = "ad_security_info", contentType = "info") {
            GlassCard(modifier = Modifier.fillMaxWidth(), accentGlow = BorderGrey) {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(
                        imageVector = Icons.Rounded.Verified,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Instant Dual-Network Reward Verification",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = colors.textPrimary
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Coins credit instantly to your wallet on verified Unity Ads (COMPLETED) or Google AdMob (OnUserEarnedReward) completion callbacks. Daily slot IDs (${todayDateKey}) enforce your daily limit cleanly.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                }
            }
        }

        // Daily Ad History
        item(key = "ad_history_header", contentType = "section_header") {
            GlassSectionHeader(
                title = "Daily Ad Earning History",
                subtitle = "${adClaims.size} total verified ad sessions"
            )
        }

        if (adClaims.isEmpty()) {
            item(key = "ad_history_empty", contentType = "empty") {
                GlassEmptyState(
                    icon = Icons.Rounded.History,
                    title = "No Completed Ads Yet",
                    message = "Watch a Unity or AdMob Rewarded Ad to completion to record your first daily earning."
                )
            }
        } else {
            items(adClaims, key = { it.id }, contentType = { "ad_claim" }) { claim ->
                val timeStr = remember(claim.createdAt) {
                    claim.createdAt?.let {
                        SimpleDateFormat("MMM dd, HH:mm", Locale.US).format(it.toDate())
                    } ?: claim.dateKey
                }
                val isVerifiedOrCredited = claim.status == "VERIFIED" || claim.status == "CREDITED"
                val providerLabel = if (claim.verificationSource.startsWith("UNITY")) {
                    "Unity Ads"
                } else {
                    "AdMob"
                }
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(14.dp),
                    accentGlow = if (isVerifiedOrCredited) TelegramBlue else BorderGrey
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Daily Ad #${claim.adIndex}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.textPrimary
                                )
                                GlassStatusPill(
                                    label = claim.status.replace('_', ' '),
                                    statusType = claim.status
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "$providerLabel • ${claim.dateKey} • $timeStr",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textMuted
                            )
                        }
                        Text(
                            text = "+${claim.rewardCoins}",
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = if (isVerifiedOrCredited) colors.statusPositiveFg else colors.textPrimary
                        )
                    }
                }
            }
        }
    }
}
