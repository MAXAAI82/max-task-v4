package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Publish
import androidx.compose.material.icons.rounded.Save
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Announcement
import com.example.data.model.AppSettings
import com.example.data.model.DEFAULT_ADMOB_APP_ID
import com.example.data.model.DEFAULT_REWARDED_AD_UNIT_ID
import com.example.data.model.PromoBanner
import com.example.data.model.TaskItem
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassPrimaryButton
import com.example.ui.components.GlassStatusPill
import com.example.ui.components.GlassTextField
import com.example.ui.theme.BorderGrey
import com.example.ui.theme.BorderGreyStrong
import com.example.ui.theme.DarkGrey
import com.example.ui.theme.DeepBlack
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftWhite
import com.example.ui.theme.SurfaceGrey

@Composable
fun AdminTaskEditorDialog(
    existing: TaskItem?,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, Long, Long, String?, Boolean) -> Unit
) {
    var title by remember(existing) { mutableStateOf(existing?.title.orEmpty()) }
    var description by remember(existing) { mutableStateOf(existing?.description.orEmpty()) }
    var instructions by remember(existing) { mutableStateOf(existing?.instructions.orEmpty()) }
    var category by remember(existing) { mutableStateOf(existing?.category ?: "DAILY") }
    var rewardCoins by remember(existing) { mutableStateOf((existing?.rewardCoins ?: 50L).toString()) }
    var maxCompletions by remember(existing) { mutableStateOf((existing?.maxCompletions ?: 500L).toString()) }
    var actionUrl by remember(existing) { mutableStateOf(existing?.actionUrl.orEmpty()) }
    var active by remember(existing) { mutableStateOf(existing?.active ?: true) }

    val cats = listOf("DAILY", "SOCIAL", "SPECIAL", "FEATURED")

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        title = {
            Text(
                text = if (existing == null) "Create Task" else "Edit Task",
                color = DeepBlack,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GlassTextField(title, { title = it }, "Task Title (3-100 chars)", testTagName = "task_title_input")
                GlassTextField(description, { description = it }, "Description", singleLine = false, maxLines = 3, testTagName = "task_desc_input")
                GlassTextField(instructions, { instructions = it }, "Step-by-step Instructions", singleLine = false, maxLines = 4, testTagName = "task_instr_input")

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    cats.forEach { c ->
                        val sel = c == category
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (sel) ElectricBlue else SoftWhite)
                                .border(1.dp, if (sel) ElectricBlue else BorderGrey, RoundedCornerShape(10.dp))
                                .clickable { category = c }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Text(
                                c,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (sel) PureWhite else DarkGrey
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassTextField(
                        value = rewardCoins,
                        onValueChange = { if (it.all(Char::isDigit)) rewardCoins = it },
                        label = "Reward Coins",
                        modifier = Modifier.weight(1f),
                        testTagName = "task_reward_input"
                    )
                    GlassTextField(
                        value = maxCompletions,
                        onValueChange = { if (it.all(Char::isDigit)) maxCompletions = it },
                        label = "Max Slots",
                        modifier = Modifier.weight(1f),
                        testTagName = "task_max_input"
                    )
                }

                GlassTextField(actionUrl, { actionUrl = it }, "Optional Action URL (https://...)", testTagName = "task_url_input")

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Task Active", color = DeepBlack, fontWeight = FontWeight.Medium)
                    Switch(
                        checked = active,
                        onCheckedChange = { active = it },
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
        },
        confirmButton = {
            TextButton(
                enabled = title.trim().length >= 3 &&
                    description.trim().length >= 5 &&
                    instructions.trim().length >= 5 &&
                    (rewardCoins.toLongOrNull() ?: 0L) >= 1L &&
                    !busy,
                onClick = {
                    onSave(
                        title.trim(),
                        description.trim(),
                        instructions.trim(),
                        category,
                        rewardCoins.toLongOrNull() ?: 50L,
                        maxCompletions.toLongOrNull() ?: 500L,
                        actionUrl.trim().takeIf { it.isNotBlank() },
                        active
                    )
                },
                modifier = Modifier.testTag("save_task_confirm_button")
            ) {
                Text("Save Task", color = ElectricBlue, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = DarkGrey) }
        }
    )
}

@Composable
fun AdminBannersAndAnnouncementsPanel(
    banners: List<PromoBanner>,
    announcements: List<Announcement>,
    busy: Boolean,
    onSaveBanner: (String?, String, String, String, String, String?, String, String, Boolean, Long) -> Unit,
    onDeleteBanner: (String) -> Unit,
    onPublishAnnouncement: (String, String, String) -> Unit,
    onDeleteAnnouncement: (String) -> Unit
) {
    var bannerTitle by remember { mutableStateOf("") }
    var bannerSubtitle by remember { mutableStateOf("") }
    var bannerBadge by remember { mutableStateOf("PROMO") }
    var bannerUrl by remember { mutableStateOf("") }
    var bannerTheme by remember { mutableStateOf("VAULT") }

    var annTitle by remember { mutableStateOf("") }
    var annBody by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Publish Home Promo Banner
        GlassCard(modifier = Modifier.fillMaxWidth(), accentGlow = ElectricBlue) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Publish Home Promotional Banner",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = DeepBlack
                )
                GlassTextField(bannerTitle, { bannerTitle = it }, "Banner Headline")
                GlassTextField(bannerSubtitle, { bannerSubtitle = it }, "Banner Subtitle", singleLine = false, maxLines = 2)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassTextField(bannerBadge, { bannerBadge = it }, "Badge", modifier = Modifier.weight(1f))
                    GlassTextField(bannerUrl, { bannerUrl = it }, "Optional URL", modifier = Modifier.weight(1.4f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("VAULT" to "VAULT", "REWARDS" to "REWARDS", "CYAN" to "BLUE").forEach { (style, label) ->
                        val sel = bannerTheme == style
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (sel) ElectricBlue else SoftWhite)
                                .border(1.dp, if (sel) ElectricBlue else BorderGrey, RoundedCornerShape(10.dp))
                                .clickable { bannerTheme = style }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (sel) PureWhite else DarkGrey
                            )
                        }
                    }
                }
                GlassPrimaryButton(
                    text = "Publish Banner",
                    icon = Icons.Rounded.Publish,
                    enabled = bannerTitle.trim().length >= 2 && bannerSubtitle.trim().length >= 2 && !busy,
                    testTagName = "admin_publish_banner_button",
                    onClick = {
                        onSaveBanner(
                            null,
                            bannerTitle.trim(),
                            bannerSubtitle.trim(),
                            bannerBadge.trim().ifBlank { "PROMO" },
                            "Explore",
                            bannerUrl.trim().takeIf { it.isNotBlank() },
                            "PROMO",
                            bannerTheme,
                            true,
                            10L
                        )
                        bannerTitle = ""
                        bannerSubtitle = ""
                        bannerUrl = ""
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Active Banners List
        banners.forEach { b ->
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(b.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = DeepBlack)
                        Text(b.subtitle, style = MaterialTheme.typography.bodySmall, color = DarkGrey)
                    }
                    IconButton(onClick = { onDeleteBanner(b.id) }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete banner", tint = DeepBlack)
                    }
                }
            }
        }

        // Send Broadcast Notification / Announcement
        GlassCard(modifier = Modifier.fillMaxWidth(), accentGlow = BorderGrey) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Broadcast Global Announcement",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = DeepBlack
                )
                GlassTextField(annTitle, { annTitle = it }, "Announcement Title")
                GlassTextField(annBody, { annBody = it }, "Notification Body", singleLine = false, maxLines = 3)
                GlassPrimaryButton(
                    text = "Send Broadcast",
                    icon = Icons.Rounded.Campaign,
                    enabled = annTitle.trim().length >= 2 && annBody.trim().length >= 2 && !busy,
                    testTagName = "admin_send_announcement_button",
                    onClick = {
                        onPublishAnnouncement(annTitle.trim(), annBody.trim(), "ANNOUNCEMENT")
                        annTitle = ""
                        annBody = ""
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        announcements.forEach { ann ->
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(ann.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = DeepBlack)
                            GlassStatusPill(label = ann.category, statusType = ann.category)
                        }
                        Text(ann.body, style = MaterialTheme.typography.bodySmall, color = DarkGrey)
                    }
                    IconButton(onClick = { onDeleteAnnouncement(ann.id) }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete announcement", tint = DeepBlack)
                    }
                }
            }
        }
    }
}

@Composable
fun AdminGlobalSettingsPanel(
    current: AppSettings,
    busy: Boolean,
    onSave: (AppSettings) -> Unit
) {
    var adsEnabled by remember(current) { mutableStateOf(current.adsEnabled) }
    var dailyAdLimit by remember(current) { mutableStateOf(current.dailyAdLimit.toString()) }
    var rewardPerAd by remember(current) { mutableStateOf(current.rewardPerAd.toString()) }
    var adPlacement by remember(current) { mutableStateOf(current.adPlacement) }
    var adFrequency by remember(current) { mutableStateOf(current.adFrequencyMinutes.toString()) }
    var adUnitId by remember(current) { mutableStateOf(current.rewardedAdUnitId) }

    var referralsEnabled by remember(current) { mutableStateOf(current.referralsEnabled) }
    var referralBonus by remember(current) { mutableStateOf(current.referralBonusCoins.toString()) }
    var referralCondition by remember(current) { mutableStateOf(current.referralConditionText) }
    var maxReferrals by remember(current) { mutableStateOf(current.maxReferralRewards.toString()) }

    var redeemEnabled by remember(current) { mutableStateOf(current.redeemEnabled) }
    var defaultRedeemExpiryDays by remember(current) { mutableStateOf(current.defaultRedeemExpiryDays.toString()) }
    var maxRedeemReward by remember(current) { mutableStateOf(current.maxRedeemRewardCoins.toString()) }

    var minWithdrawal by remember(current) { mutableStateOf(current.minWithdrawalCoins.toString()) }
    var maxWithdrawal by remember(current) { mutableStateOf(current.maxWithdrawalCoins.toString()) }
    var withdrawalRules by remember(current) { mutableStateOf(current.withdrawalRulesText) }
    var tasksEnabled by remember(current) { mutableStateOf(current.tasksEnabled) }
    var withdrawalsEnabled by remember(current) { mutableStateOf(current.withdrawalsEnabled) }
    var maintenanceMode by remember(current) { mutableStateOf(current.maintenanceMode) }

    GlassCard(modifier = Modifier.fillMaxWidth(), elevated = true, accentGlow = ElectricBlue) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                "Live Feature Flags & Economy Controls",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = DeepBlack
            )

            ToggleRow("Enable Daily Ads", adsEnabled) { adsEnabled = it }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassTextField(dailyAdLimit, { if (it.all(Char::isDigit)) dailyAdLimit = it }, "Daily Ad Limit", modifier = Modifier.weight(1f))
                GlassTextField(rewardPerAd, { if (it.all(Char::isDigit)) rewardPerAd = it }, "Coins / Ad", modifier = Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassTextField(adPlacement, { adPlacement = it }, "Ad Placement", modifier = Modifier.weight(1.3f))
                GlassTextField(adFrequency, { if (it.all(Char::isDigit)) adFrequency = it }, "Freq (min)", modifier = Modifier.weight(0.7f))
            }
            GlassTextField(adUnitId, { adUnitId = it }, "AdMob Rewarded Ad Unit ID")

            Spacer(Modifier.height(4.dp))
            ToggleRow("Enable Referral Program", referralsEnabled) { referralsEnabled = it }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassTextField(referralBonus, { if (it.all(Char::isDigit)) referralBonus = it }, "Referral Bonus", modifier = Modifier.weight(1f))
                GlassTextField(maxReferrals, { if (it.all(Char::isDigit)) maxReferrals = it }, "Max Rewards", modifier = Modifier.weight(1f))
            }
            GlassTextField(referralCondition, { referralCondition = it }, "Referral Condition", singleLine = false, maxLines = 2)

            Spacer(Modifier.height(4.dp))
            ToggleRow("Enable Redeem Code System", redeemEnabled) { redeemEnabled = it }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassTextField(
                    defaultRedeemExpiryDays,
                    { if (it.all(Char::isDigit)) defaultRedeemExpiryDays = it },
                    "Default Expiry (Days)",
                    modifier = Modifier.weight(1f),
                    testTagName = "admin_settings_redeem_expiry_input"
                )
                GlassTextField(
                    maxRedeemReward,
                    { if (it.all(Char::isDigit)) maxRedeemReward = it },
                    "Max Redeem Reward",
                    modifier = Modifier.weight(1f),
                    testTagName = "admin_settings_max_redeem_input"
                )
            }

            Spacer(Modifier.height(4.dp))
            ToggleRow("Enable Tasks Section", tasksEnabled) { tasksEnabled = it }
            ToggleRow("Enable UPI Withdrawals", withdrawalsEnabled) { withdrawalsEnabled = it }
            ToggleRow("Maintenance Mode", maintenanceMode) { maintenanceMode = it }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassTextField(
                    minWithdrawal,
                    { if (it.all(Char::isDigit)) minWithdrawal = it },
                    "Min Withdrawal",
                    modifier = Modifier.weight(1f),
                    testTagName = "admin_settings_min_wd_input"
                )
                GlassTextField(
                    maxWithdrawal,
                    { if (it.all(Char::isDigit)) maxWithdrawal = it },
                    "Max Withdrawal",
                    modifier = Modifier.weight(1f),
                    testTagName = "admin_settings_max_wd_input"
                )
            }
            GlassTextField(
                withdrawalRules,
                { withdrawalRules = it },
                "UPI Withdrawal Rules",
                singleLine = false,
                maxLines = 3,
                testTagName = "admin_settings_wd_rules_input"
            )

            GlassPrimaryButton(
                text = "Save Global Settings",
                icon = Icons.Rounded.Save,
                loading = busy,
                enabled = !busy,
                testTagName = "admin_save_settings_button",
                onClick = {
                    val parsedMin = (minWithdrawal.toLongOrNull() ?: current.minWithdrawalCoins).coerceAtLeast(1L)
                    val parsedMax = (maxWithdrawal.toLongOrNull() ?: current.maxWithdrawalCoins).coerceAtLeast(parsedMin)
                    onSave(
                        current.copy(
                            adsEnabled = adsEnabled,
                            dailyAdLimit = dailyAdLimit.toLongOrNull() ?: current.dailyAdLimit,
                            rewardPerAd = rewardPerAd.toLongOrNull() ?: current.rewardPerAd,
                            adPlacement = adPlacement.trim().ifBlank { "DAILY_ADS_HUB" },
                            adFrequencyMinutes = adFrequency.toLongOrNull() ?: current.adFrequencyMinutes,
                            admobAppId = current.admobAppId.trim().ifBlank { DEFAULT_ADMOB_APP_ID },
                            rewardedAdUnitId = adUnitId.trim().ifBlank {
                                current.rewardedAdUnitId.ifBlank { DEFAULT_REWARDED_AD_UNIT_ID }
                            },
                            referralsEnabled = referralsEnabled,
                            referralBonusCoins = referralBonus.toLongOrNull() ?: current.referralBonusCoins,
                            referralConditionText = referralCondition.trim().ifBlank { current.referralConditionText },
                            maxReferralRewards = maxReferrals.toLongOrNull() ?: current.maxReferralRewards,
                            redeemEnabled = redeemEnabled,
                            defaultRedeemExpiryDays = (defaultRedeemExpiryDays.toLongOrNull() ?: current.defaultRedeemExpiryDays).coerceIn(1L, 3650L),
                            maxRedeemRewardCoins = (maxRedeemReward.toLongOrNull() ?: current.maxRedeemRewardCoins).coerceAtLeast(1L),
                            minWithdrawalCoins = parsedMin,
                            maxWithdrawalCoins = parsedMax,
                            withdrawalRulesText = withdrawalRules.trim().ifBlank { current.withdrawalRulesText },
                            tasksEnabled = tasksEnabled,
                            withdrawalsEnabled = withdrawalsEnabled,
                            maintenanceMode = maintenanceMode
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = DeepBlack)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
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
