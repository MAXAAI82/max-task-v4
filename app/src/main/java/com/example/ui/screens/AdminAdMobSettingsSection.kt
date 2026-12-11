package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SettingsApplications
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.data.ads.AdConfigTestState
import com.example.data.model.AD_PROVIDER_ADMOB
import com.example.data.model.AD_PROVIDER_AUTO_FALLBACK
import com.example.data.model.AD_PROVIDER_UNITY
import com.example.data.model.AdClaim
import com.example.data.model.AppSettings
import com.example.data.model.DEFAULT_ADMOB_APP_ID
import com.example.data.model.DEFAULT_REWARDED_AD_UNIT_ID
import com.example.data.model.DEFAULT_TEST_REWARDED_AD_UNIT_ID
import com.example.data.model.DEFAULT_UNITY_BANNER_PLACEMENT_ID
import com.example.data.model.DEFAULT_UNITY_GAME_ID
import com.example.data.model.DEFAULT_UNITY_INTERSTITIAL_PLACEMENT_ID
import com.example.data.model.DEFAULT_UNITY_REWARDED_PLACEMENT_ID
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassPrimaryButton
import com.example.ui.components.GlassSecondaryButton
import com.example.ui.components.GlassStatusPill
import com.example.ui.components.GlassTextField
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
import com.example.ui.theme.SoftWhite
import com.example.ui.theme.SurfaceGrey

private val ADMOB_APP_ID_PATTERN = Regex("^ca-app-pub-[0-9]+~[0-9]+$")
private val ADMOB_UNIT_ID_PATTERN = Regex("^ca-app-pub-[0-9]+/[0-9]+$")
private val UNITY_GAME_ID_PATTERN = Regex("^[a-zA-Z0-9_\\-]{3,40}$")

@Composable
fun AdminAdMobSettingsSection(
    settings: AppSettings,
    adClaims: List<AdClaim>,
    todayDateKey: String,
    busy: Boolean,
    configTestState: AdConfigTestState,
    onSaveSettings: (AppSettings) -> Unit,
    onTestAdConfig: (adUnitId: String, isTestMode: Boolean) -> Unit,
    onResetTestState: () -> Unit,
    onNotify: (String) -> Unit
) {
    val clipboard = LocalClipboardManager.current

    var appIdInput by remember(settings.admobAppId) {
        mutableStateOf(settings.admobAppId.ifBlank { DEFAULT_ADMOB_APP_ID })
    }
    var rewardedUnitInput by remember(settings.rewardedAdUnitId) {
        mutableStateOf(settings.rewardedAdUnitId.ifBlank { DEFAULT_REWARDED_AD_UNIT_ID })
    }
    var adsEnabled by remember(settings.adsEnabled) { mutableStateOf(settings.adsEnabled) }
    var testMode by remember(settings.admobTestMode) { mutableStateOf(settings.admobTestMode) }
    var dailyLimitInput by remember(settings.dailyAdLimit) { mutableStateOf(settings.dailyAdLimit.toString()) }
    var rewardPerAdInput by remember(settings.rewardPerAd) { mutableStateOf(settings.rewardPerAd.toString()) }

    // Unity Ads live state
    var unityGameIdInput by remember(settings.unityGameId) {
        mutableStateOf(settings.effectiveUnityGameId())
    }
    var unityPlacementInput by remember(settings.unityRewardedPlacementId) {
        mutableStateOf(settings.effectiveUnityPlacementId())
    }
    var unityInterstitialPlacementInput by remember(settings.unityInterstitialPlacementId) {
        mutableStateOf(settings.effectiveUnityInterstitialPlacementId())
    }
    var unityBannerPlacementInput by remember(settings.unityBannerPlacementId) {
        mutableStateOf(settings.effectiveUnityBannerPlacementId())
    }
    var activeAdProvider by remember(settings.activeAdProvider) {
        mutableStateOf(settings.normalizedAdProvider())
    }
    var unityTestMode by remember(settings.adTestMode) {
        mutableStateOf(settings.effectiveUnityTestMode())
    }
    var enableUnityBanner by remember(settings.enableUnityBanner) {
        mutableStateOf(settings.enableUnityBanner)
    }
    var enableUnityInterstitial by remember(settings.enableUnityInterstitial) {
        mutableStateOf(settings.enableUnityInterstitial)
    }

    var editingAppId by remember { mutableStateOf(false) }
    var editingRewardedUnit by remember { mutableStateOf(false) }

    val trimmedAppId = appIdInput.trim()
    val trimmedUnitId = rewardedUnitInput.trim()
    val isAppIdValid = ADMOB_APP_ID_PATTERN.matches(trimmedAppId)
    val isUnitIdValid = ADMOB_UNIT_ID_PATTERN.matches(trimmedUnitId)

    val trimmedUnityGameId = unityGameIdInput.trim()
    val trimmedUnityPlacement = unityPlacementInput.trim()
    val trimmedUnityInterstitial = unityInterstitialPlacementInput.trim()
    val trimmedUnityBanner = unityBannerPlacementInput.trim()
    val isUnityGameIdValid = UNITY_GAME_ID_PATTERN.matches(trimmedUnityGameId)
    val isUnityPlacementValid = trimmedUnityPlacement.length in 2..80
    val isUnityInterstitialValid = trimmedUnityInterstitial.length in 2..80
    val isUnityBannerValid = trimmedUnityBanner.length in 2..80

    val compiledManifestAppId = remember {
        BuildConfig.ADMOB_APP_ID.trim().ifBlank { DEFAULT_ADMOB_APP_ID }
    }
    val manifestSynced = compiledManifestAppId == trimmedAppId
    val effectiveDeliveryUnitId = if (testMode) DEFAULT_TEST_REWARDED_AD_UNIT_ID else trimmedUnitId

    val hasUnsavedChanges = trimmedAppId != settings.admobAppId.ifBlank { DEFAULT_ADMOB_APP_ID } ||
        trimmedUnitId != settings.rewardedAdUnitId.ifBlank { DEFAULT_REWARDED_AD_UNIT_ID } ||
        adsEnabled != settings.adsEnabled ||
        testMode != settings.admobTestMode ||
        (dailyLimitInput.toLongOrNull() ?: settings.dailyAdLimit) != settings.dailyAdLimit ||
        (rewardPerAdInput.toLongOrNull() ?: settings.rewardPerAd) != settings.rewardPerAd

    // Daily & All-Time Statistics derived live from Firestore ad_claims
    val todayClaims = remember(adClaims, todayDateKey) {
        adClaims.filter { it.dateKey == todayDateKey }
    }
    val todayTotalSessions = todayClaims.size
    val todayVerifiedCompletions = todayClaims.count { it.status == "VERIFIED" || it.status == "CREDITED" }
    val pendingVerificationCount = remember(adClaims) {
        adClaims.count { it.status == "PENDING_VERIFICATION" }
    }
    val totalRewardedCompletions = remember(adClaims) {
        adClaims.count { it.status == "VERIFIED" || it.status == "CREDITED" }
    }
    val totalAdCoinsDistributed = remember(adClaims) {
        adClaims.filter { it.status == "VERIFIED" || it.status == "CREDITED" }.sumOf { it.rewardCoins }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_admob_settings_section"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Ad Configuration Status & Manifest Build Sync Header Card
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            elevated = true,
            accentGlow = ElectricBlue
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(IceBlueTint)
                                .border(1.dp, BorderBlueSubtle, RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SettingsApplications,
                                contentDescription = null,
                                tint = ElectricBlue,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "AdMob Settings",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = DeepBlack
                            )
                            Text(
                                text = "Google Mobile Ads SDK & Rewarded Controls",
                                style = MaterialTheme.typography.bodySmall,
                                color = DarkGrey
                            )
                        }
                    }
                    GlassStatusPill(
                        label = if (adsEnabled) "ACTIVE" else "PAUSED",
                        statusType = if (adsEnabled) "ACTIVE" else "REJECTED"
                    )
                }

                // Live Configuration Status Indicators Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AdMobStatusTile(
                        label = "Delivery Mode",
                        value = if (testMode) "TEST MODE" else "LIVE ADS",
                        accent = if (testMode) DeepBlack else ElectricBlue,
                        modifier = Modifier.weight(1f)
                    )
                    AdMobStatusTile(
                        label = "Manifest App ID",
                        value = if (manifestSynced) "SYNCED" else "REBUILD REQ",
                        accent = if (manifestSynced) ElectricBlue else DeepBlack,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Explicit Build-Time Transparency Notice for ADMOB_APP_ID
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(SoftWhite)
                        .border(1.dp, BorderBlueSubtle, RoundedCornerShape(14.dp))
                        .padding(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(
                            imageVector = if (manifestSynced) Icons.Rounded.Info else Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = if (manifestSynced) ElectricBlue else DeepBlack,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Compiled Manifest App ID: $compiledManifestAppId",
                                fontFamily = MonoFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = DeepBlack
                            )
                            Text(
                                text = "AndroidManifest.xml reads ADMOB_APP_ID at build time for Google Mobile Ads SDK initialization. Changing ADMOB_APP_ID updates the Firestore record, but requires updating ADMOB_APP_ID in AI Studio Secrets / .env and rebuilding the Android app. REWARDED_AD_UNIT_ID, Enable/Disable, and Test Mode update live from Firestore immediately.",
                                style = MaterialTheme.typography.bodySmall,
                                color = DarkGrey
                            )
                        }
                    }
                }
            }
        }

        // 2. Daily Ad Statistics & Total Rewarded Completions Card
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            accentGlow = BorderGrey
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Daily & Lifetime Ad Statistics",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = DeepBlack
                    )
                    GlassStatusPill(label = todayDateKey, statusType = "VERIFIED")
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AdMobMetricBox(
                        label = "Today's Ads",
                        value = "$todayTotalSessions",
                        sublabel = "$todayVerifiedCompletions verified",
                        accent = ElectricBlue,
                        modifier = Modifier.weight(1f)
                    )
                    AdMobMetricBox(
                        label = "Total Completions",
                        value = "$totalRewardedCompletions",
                        sublabel = "All-time credited",
                        accent = DeepBlack,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AdMobMetricBox(
                        label = "Pending Verify",
                        value = "$pendingVerificationCount",
                        sublabel = "Awaiting settlement",
                        accent = DeepBlack,
                        modifier = Modifier.weight(1f)
                    )
                    AdMobMetricBox(
                        label = "Ad Coins Paid",
                        value = "$totalAdCoinsDistributed",
                        sublabel = "${settings.rewardPerAd}/ad • Limit ${settings.dailyAdLimit}",
                        accent = ElectricBlue,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 3. Two Separate AdMob ID Fields Card (ADMOB_APP_ID & REWARDED_AD_UNIT_ID)
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            elevated = true,
            accentGlow = ElectricBlue
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    text = "AdMob Unit Credentials",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = DeepBlack
                )

                // FIELD 1: ADMOB_APP_ID
                AdMobIdFieldBlock(
                    fieldLabel = "ADMOB_APP_ID",
                    helperText = if (isAppIdValid) {
                        if (manifestSynced) "Matches compiled AndroidManifest.xml build config"
                        else "Valid format — rebuild APK after saving to apply to AndroidManifest.xml"
                    } else {
                        "Invalid format — expected ca-app-pub-XXXXXXXXXXXXXXXX~XXXXXXXXXX"
                    },
                    value = appIdInput,
                    isValid = isAppIdValid,
                    isEditing = editingAppId,
                    editButtonTag = "admin_edit_app_id_button",
                    copyButtonTag = "admin_copy_app_id_button",
                    inputTag = "admin_admob_app_id_input",
                    onToggleEdit = { editingAppId = !editingAppId },
                    onCopy = {
                        clipboard.setText(AnnotatedString(trimmedAppId))
                        onNotify("Copied ADMOB_APP_ID")
                    },
                    onValueChange = { appIdInput = it }
                )

                // FIELD 2: REWARDED_AD_UNIT_ID
                AdMobIdFieldBlock(
                    fieldLabel = "REWARDED_AD_UNIT_ID",
                    helperText = if (isUnitIdValid) {
                        "Fetched live from Cloud Firestore by user devices"
                    } else {
                        "Invalid format — expected ca-app-pub-XXXXXXXXXXXXXXXX/XXXXXXXXXX"
                    },
                    value = rewardedUnitInput,
                    isValid = isUnitIdValid,
                    isEditing = editingRewardedUnit,
                    editButtonTag = "admin_edit_rewarded_unit_button",
                    copyButtonTag = "admin_copy_rewarded_unit_button",
                    inputTag = "admin_admob_rewarded_unit_input",
                    onToggleEdit = { editingRewardedUnit = !editingRewardedUnit },
                    onCopy = {
                        clipboard.setText(AnnotatedString(trimmedUnitId))
                        onNotify("Copied REWARDED_AD_UNIT_ID")
                    },
                    onValueChange = { rewardedUnitInput = it }
                )

                // Effective Ad Unit Preview
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(IceBlueTint)
                        .border(1.dp, BorderBlueSubtle, RoundedCornerShape(12.dp))
                        .padding(10.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (testMode) {
                                "ACTIVE DELIVERY UNIT (GOOGLE TEST MODE)"
                            } else {
                                "ACTIVE DELIVERY UNIT (LIVE PRODUCTION)"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = ElectricBlue
                        )
                        Text(
                            text = effectiveDeliveryUnitId,
                            fontFamily = MonoFontFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = DeepBlack,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // 4. Rewarded Ad Controls, Save & Diagnostic Test Card
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            accentGlow = BorderGrey
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Rewarded Ad Controls & Verification",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = DeepBlack
                )

                // Enable / Disable Rewarded Ads
                AdMobSwitchRow(
                    title = "Enable Rewarded Ads",
                    subtitle = "Master switch controlling user access to Daily Rewarded Ads",
                    checked = adsEnabled,
                    testTagName = "admin_admob_enable_switch",
                    onCheckedChange = { adsEnabled = it }
                )

                // Development Test Mode Toggle
                AdMobSwitchRow(
                    title = "Development Test Mode",
                    subtitle = "Uses Google's official test ad unit ($DEFAULT_TEST_REWARDED_AD_UNIT_ID) during development to protect your AdMob account",
                    checked = testMode,
                    testTagName = "admin_admob_test_mode_switch",
                    onCheckedChange = { testMode = it }
                )

                // Daily Limit & Reward Per Ad
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassTextField(
                        value = dailyLimitInput,
                        onValueChange = { if (it.all(Char::isDigit)) dailyLimitInput = it },
                        label = "Daily Ad Limit",
                        testTagName = "admin_admob_daily_limit_input",
                        modifier = Modifier.weight(1f)
                    )
                    GlassTextField(
                        value = rewardPerAdInput,
                        onValueChange = { if (it.all(Char::isDigit)) rewardPerAdInput = it },
                        label = "Coins / Ad",
                        testTagName = "admin_admob_reward_input",
                        modifier = Modifier.weight(1f)
                    )
                }

                // Primary Save Changes CTA
                GlassPrimaryButton(
                    text = if (hasUnsavedChanges) "Save AdMob Changes" else "Save AdMob Settings",
                    icon = Icons.Rounded.Save,
                    loading = busy,
                    enabled = !busy && isAppIdValid && isUnitIdValid,
                    testTagName = "admin_save_admob_button",
                    onClick = {
                        editingAppId = false
                        editingRewardedUnit = false
                        onSaveSettings(
                            settings.copy(
                                admobAppId = trimmedAppId,
                                rewardedAdUnitId = trimmedUnitId,
                                admobTestMode = testMode,
                                unityGameId = trimmedUnityGameId.ifBlank { settings.effectiveUnityGameId() },
                                unityRewardedPlacementId = trimmedUnityPlacement.ifBlank { settings.effectiveUnityPlacementId() },
                                unityInterstitialPlacementId = trimmedUnityInterstitial.ifBlank { settings.effectiveUnityInterstitialPlacementId() },
                                unityBannerPlacementId = trimmedUnityBanner.ifBlank { settings.effectiveUnityBannerPlacementId() },
                                activeAdProvider = activeAdProvider,
                                adTestMode = unityTestMode,
                                enableUnityBanner = enableUnityBanner,
                                enableUnityInterstitial = enableUnityInterstitial,
                                adsEnabled = adsEnabled,
                                dailyAdLimit = dailyLimitInput.toLongOrNull()?.coerceIn(0L, 100L)
                                    ?: settings.dailyAdLimit,
                                rewardPerAd = rewardPerAdInput.toLongOrNull()?.coerceIn(0L, 10_000L)
                                    ?: settings.rewardPerAd
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                // Test AdMob Configuration & Restore Defaults
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassSecondaryButton(
                        text = if (configTestState is AdConfigTestState.Testing) "Testing SDK..." else "Test AdMob Config",
                        icon = Icons.Rounded.PlayArrow,
                        accentColor = ElectricBlue,
                        enabled = !busy && configTestState !is AdConfigTestState.Testing &&
                            (testMode || isUnitIdValid),
                        testTagName = "admin_test_admob_button",
                        onClick = {
                            onTestAdConfig(effectiveDeliveryUnitId, testMode)
                        },
                        modifier = Modifier.weight(1.35f)
                    )
                    GlassSecondaryButton(
                        text = "Defaults",
                        icon = Icons.Rounded.Restore,
                        accentColor = DeepBlack,
                        enabled = !busy,
                        testTagName = "admin_reset_admob_defaults_button",
                        onClick = {
                            appIdInput = DEFAULT_ADMOB_APP_ID
                            rewardedUnitInput = DEFAULT_REWARDED_AD_UNIT_ID
                            onResetTestState()
                            onNotify("Default MAX TASK AdMob IDs loaded. Tap Save AdMob Changes to persist.")
                        },
                        modifier = Modifier.weight(0.65f)
                    )
                }

                // Live Diagnostic Test Result Panel
                AdConfigDiagnosticResultBox(
                    state = configTestState,
                    onDismiss = onResetTestState
                )
            }
        }

        // 5. Dedicated Unity Ads Settings Card (right below AdMob Settings)
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("admin_unity_settings_card"),
            elevated = true,
            accentGlow = ElectricBlue
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Unity Ads Settings",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = DeepBlack
                        )
                        Text(
                            text = "Live Game ID, Placement & Ad Network Waterfall",
                            style = MaterialTheme.typography.bodySmall,
                            color = DarkGrey
                        )
                    }
                    GlassStatusPill(
                        label = if (unityTestMode) "TEST MODE" else "LIVE UNITY",
                        statusType = if (unityTestMode) "PENDING" else "VERIFIED"
                    )
                }

                Text(
                    text = "Active Ad Network (activeAdProvider)",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = DeepBlack
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        AD_PROVIDER_UNITY to "UNITY",
                        AD_PROVIDER_ADMOB to "ADMOB",
                        AD_PROVIDER_AUTO_FALLBACK to "AUTO FALLBACK"
                    ).forEach { (id, label) ->
                        val selected = activeAdProvider == id
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) ElectricBlue else SoftWhite)
                                .border(
                                    1.dp,
                                    if (selected) ElectricBlue else BorderGrey,
                                    RoundedCornerShape(12.dp)
                                )
                                .clickable { activeAdProvider = id }
                                .padding(horizontal = 8.dp, vertical = 12.dp)
                                .testTag("admin_ad_provider_$id")
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                    fontSize = 11.sp
                                ),
                                color = if (selected) PureWhite else DarkGrey,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(IceBlueTint)
                        .border(1.dp, BorderBlueSubtle, RoundedCornerShape(12.dp))
                        .padding(10.dp)
                ) {
                    Text(
                        text = when (activeAdProvider) {
                            AD_PROVIDER_UNITY -> "Uses Unity Ads ($DEFAULT_UNITY_REWARDED_PLACEMENT_ID) directly for Daily Rewarded Video."
                            AD_PROVIDER_ADMOB -> "Uses Google AdMob first; automatically falls back to Unity Ads if AdMob returns Error 3 (No Fill)."
                            else -> "Waterfall mode: tries Unity Ads first and automatically falls back to Google AdMob if unavailable."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = DeepBlack
                    )
                }

                GlassTextField(
                    value = unityGameIdInput,
                    onValueChange = { unityGameIdInput = it.take(40) },
                    label = "Unity Game ID (unityGameId)",
                    placeholder = DEFAULT_UNITY_GAME_ID,
                    testTagName = "admin_unity_game_id_input"
                )
                if (!isUnityGameIdValid) {
                    Text(
                        text = "Enter a valid Unity Game ID (3–40 alphanumeric characters).",
                        style = MaterialTheme.typography.labelSmall,
                        color = DeepBlack
                    )
                }

                GlassTextField(
                    value = unityPlacementInput,
                    onValueChange = { unityPlacementInput = it.take(80) },
                    label = "Rewarded Placement ID (unityRewardedPlacementId)",
                    placeholder = DEFAULT_UNITY_REWARDED_PLACEMENT_ID,
                    testTagName = "admin_unity_placement_input"
                )
                if (!isUnityPlacementValid) {
                    Text(
                        text = "Enter a valid Rewarded Placement ID (2–80 characters, e.g. BP_Rewarded_Android).",
                        style = MaterialTheme.typography.labelSmall,
                        color = DeepBlack
                    )
                }

                GlassTextField(
                    value = unityInterstitialPlacementInput,
                    onValueChange = { unityInterstitialPlacementInput = it.take(80) },
                    label = "Interstitial Placement ID (unityInterstitialPlacementId)",
                    placeholder = DEFAULT_UNITY_INTERSTITIAL_PLACEMENT_ID,
                    testTagName = "admin_unity_interstitial_placement_input"
                )
                if (!isUnityInterstitialValid) {
                    Text(
                        text = "Enter a valid Interstitial Placement ID (2–80 characters, e.g. BP_Interstitial_Android).",
                        style = MaterialTheme.typography.labelSmall,
                        color = DeepBlack
                    )
                }

                GlassTextField(
                    value = unityBannerPlacementInput,
                    onValueChange = { unityBannerPlacementInput = it.take(80) },
                    label = "Banner Placement ID (unityBannerPlacementId)",
                    placeholder = DEFAULT_UNITY_BANNER_PLACEMENT_ID,
                    testTagName = "admin_unity_banner_placement_input"
                )
                if (!isUnityBannerValid) {
                    Text(
                        text = "Enter a valid Banner Placement ID (2–80 characters, e.g. BP_Banner_Android).",
                        style = MaterialTheme.typography.labelSmall,
                        color = DeepBlack
                    )
                }

                AdMobSwitchRow(
                    title = "Unity Test Mode (adTestMode)",
                    subtitle = "Uses Unity test ads when enabled (default false for live delivery)",
                    checked = unityTestMode,
                    testTagName = "admin_unity_test_mode_switch",
                    onCheckedChange = { unityTestMode = it }
                )

                AdMobSwitchRow(
                    title = "Enable Unity Banner (enableUnityBanner)",
                    subtitle = "Displays UnityBannerAdView ($trimmedUnityBanner) on Home & Daily Ads screens",
                    checked = enableUnityBanner,
                    testTagName = "admin_unity_banner_enable_switch",
                    onCheckedChange = { enableUnityBanner = it }
                )

                AdMobSwitchRow(
                    title = "Enable Unity Interstitial (enableUnityInterstitial)",
                    subtitle = "Preloads and enables Unity Interstitial Ads ($trimmedUnityInterstitial)",
                    checked = enableUnityInterstitial,
                    testTagName = "admin_unity_interstitial_enable_switch",
                    onCheckedChange = { enableUnityInterstitial = it }
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassPrimaryButton(
                        text = "Save Unity Settings",
                        icon = Icons.Rounded.Save,
                        loading = busy,
                        enabled = !busy && isUnityGameIdValid && isUnityPlacementValid &&
                            isUnityInterstitialValid && isUnityBannerValid && isAppIdValid && isUnitIdValid,
                        testTagName = "admin_save_unity_button",
                        onClick = {
                            onSaveSettings(
                                settings.copy(
                                    admobAppId = trimmedAppId,
                                    rewardedAdUnitId = trimmedUnitId,
                                    admobTestMode = testMode,
                                    unityGameId = trimmedUnityGameId,
                                    unityRewardedPlacementId = trimmedUnityPlacement,
                                    unityInterstitialPlacementId = trimmedUnityInterstitial,
                                    unityBannerPlacementId = trimmedUnityBanner,
                                    activeAdProvider = activeAdProvider,
                                    adTestMode = unityTestMode,
                                    enableUnityBanner = enableUnityBanner,
                                    enableUnityInterstitial = enableUnityInterstitial,
                                    adsEnabled = adsEnabled,
                                    dailyAdLimit = dailyLimitInput.toLongOrNull()?.coerceIn(0L, 100L)
                                        ?: settings.dailyAdLimit,
                                    rewardPerAd = rewardPerAdInput.toLongOrNull()?.coerceIn(0L, 10_000L)
                                        ?: settings.rewardPerAd
                                )
                            )
                        },
                        modifier = Modifier.weight(1.35f)
                    )
                    GlassSecondaryButton(
                        text = "Defaults",
                        icon = Icons.Rounded.Restore,
                        accentColor = DeepBlack,
                        enabled = !busy,
                        testTagName = "admin_reset_unity_defaults_button",
                        onClick = {
                            unityGameIdInput = DEFAULT_UNITY_GAME_ID
                            unityPlacementInput = DEFAULT_UNITY_REWARDED_PLACEMENT_ID
                            unityInterstitialPlacementInput = DEFAULT_UNITY_INTERSTITIAL_PLACEMENT_ID
                            unityBannerPlacementInput = DEFAULT_UNITY_BANNER_PLACEMENT_ID
                            activeAdProvider = AD_PROVIDER_UNITY
                            unityTestMode = false
                            enableUnityBanner = false
                            enableUnityInterstitial = false
                            onNotify("Default Unity Ads settings loaded. Tap Save Unity Settings to persist.")
                        },
                        modifier = Modifier.weight(0.65f)
                    )
                }
            }
        }
    }
}

@Composable
private fun AdMobIdFieldBlock(
    fieldLabel: String,
    helperText: String,
    value: String,
    isValid: Boolean,
    isEditing: Boolean,
    editButtonTag: String,
    copyButtonTag: String,
    inputTag: String,
    onToggleEdit: () -> Unit,
    onCopy: () -> Unit,
    onValueChange: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SoftWhite)
            .border(
                1.dp,
                if (isEditing) ElectricBlue else if (isValid) BorderGrey else DeepBlack,
                RoundedCornerShape(14.dp)
            )
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = fieldLabel,
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = ElectricBlue
                )
                GlassStatusPill(
                    label = if (isValid) "VALID" else "INVALID",
                    statusType = if (isValid) "VERIFIED" else "REJECTED"
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onCopy,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag(copyButtonTag)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = "Copy $fieldLabel",
                        tint = DeepBlack,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onToggleEdit,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag(editButtonTag)
                ) {
                    Icon(
                        imageVector = if (isEditing) Icons.Rounded.Check else Icons.Rounded.Edit,
                        contentDescription = if (isEditing) "Done editing $fieldLabel" else "Edit $fieldLabel",
                        tint = ElectricBlue,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        if (isEditing) {
            GlassTextField(
                value = value,
                onValueChange = onValueChange,
                label = "Enter $fieldLabel",
                testTagName = inputTag,
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(PureWhite)
                    .border(1.dp, BorderGrey, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Text(
                    text = value,
                    fontFamily = MonoFontFamily,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = DeepBlack,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Text(
            text = helperText,
            style = MaterialTheme.typography.labelSmall,
            color = if (isValid) DarkGrey else DeepBlack
        )
    }
}

@Composable
private fun AdMobSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTagName: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SoftWhite)
            .border(1.dp, BorderGrey, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = DeepBlack
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = DarkGrey
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTagName),
            colors = SwitchDefaults.colors(
                checkedThumbColor = PureWhite,
                checkedTrackColor = ElectricBlue,
                uncheckedThumbColor = PureWhite,
                uncheckedTrackColor = SurfaceGrey,
                uncheckedBorderColor = BorderGreyStrong
            )
        )
    }
}

@Composable
private fun AdMobStatusTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(PureWhite)
            .border(1.dp, if (accent == ElectricBlue) BorderBlueSubtle else BorderGrey, RoundedCornerShape(12.dp))
            .padding(10.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MutedGrey
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            fontFamily = MonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            color = accent
        )
    }
}

@Composable
private fun AdMobMetricBox(
    label: String,
    value: String,
    sublabel: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(SoftWhite)
            .border(1.dp, BorderGrey, RoundedCornerShape(14.dp))
            .padding(12.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = DarkGrey
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = value,
            fontFamily = MonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 22.sp,
            color = accent
        )
        Text(
            text = sublabel,
            style = MaterialTheme.typography.labelSmall,
            color = MutedGrey,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun AdConfigDiagnosticResultBox(
    state: AdConfigTestState,
    onDismiss: () -> Unit
) {
    when (state) {
        AdConfigTestState.Idle -> Unit

        is AdConfigTestState.Testing -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(IceBlueTint)
                    .border(1.dp, BorderBlueSubtle, RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = ElectricBlue
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Running Google Mobile Ads SDK Diagnostic...",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = DeepBlack
                    )
                    Text(
                        text = "Requesting real rewarded inventory for ${state.adUnitId}",
                        style = MaterialTheme.typography.bodySmall,
                        color = DarkGrey
                    )
                }
            }
        }

        is AdConfigTestState.Success -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(IceBlueTint)
                    .border(1.dp, ElectricBlue, RoundedCornerShape(14.dp))
                    .padding(12.dp)
                    .testTag("admin_admob_test_success"),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = ElectricBlue,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "AdMob SDK Diagnostic Passed",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = ElectricBlue
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Dismiss diagnostic",
                            tint = DeepBlack,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Text(
                    text = "Mode: ${if (state.isTestMode) "Google Test Ad Unit" else "Live Production Ad Unit"}",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = DeepBlack
                )
                Text(
                    text = "Adapter: ${state.adapterSummary} • Response: ${state.responseId}",
                    fontFamily = MonoFontFamily,
                    fontSize = 11.sp,
                    color = DarkGrey
                )
                Text(
                    text = "No coins were credited — diagnostic load only verifies SDK connectivity and ad unit response.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedGrey
                )
            }
        }

        is AdConfigTestState.Failed -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SoftWhite)
                    .border(1.dp, DeepBlack, RoundedCornerShape(14.dp))
                    .padding(12.dp)
                    .testTag("admin_admob_test_failed"),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = DeepBlack,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "AdMob Diagnostic Failed (Code ${state.errorCode})",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = DeepBlack
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Dismiss diagnostic",
                            tint = DeepBlack,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Text(
                    text = state.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = DarkGrey
                )
                Text(
                    text = "Tip: New live AdMob units can take a few hours to serve inventory. Enable Development Test Mode to verify SDK wiring immediately.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedGrey
                )
            }
        }
    }
}
