package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.People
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AppSettings
import com.example.data.model.RedeemCode
import com.example.data.model.RedeemRedemption
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassEmptyState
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
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
private val CODE_RNG = SecureRandom()

private fun generateRandomRedeemCode(): String {
    val suffix = buildString {
        repeat(5) {
            append(CODE_ALPHABET[CODE_RNG.nextInt(CODE_ALPHABET.length)])
        }
    }
    return "MAX$suffix"
}

@Composable
fun AdminRedeemCodesSection(
    redeemCodes: List<RedeemCode>,
    redemptions: List<RedeemRedemption>,
    settings: AppSettings,
    busy: Boolean,
    onCreateRedeemCode: (String, Long, Long, Date, String?, Boolean) -> Unit,
    onToggleRedeemCodeActive: (RedeemCode) -> Unit,
    onDeleteRedeemCode: (String) -> Unit,
    onNotify: (String) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val nowMs = remember(redeemCodes.size, redemptions.size) { System.currentTimeMillis() }

    var codeInput by remember { mutableStateOf("") }
    var rewardCoinsInput by remember { mutableStateOf("100") }
    var maxUsesInput by remember { mutableStateOf("50") }
    var expiryDaysInput by remember(settings.defaultRedeemExpiryDays) {
        mutableStateOf(settings.defaultRedeemExpiryDays.coerceAtLeast(1L).toString())
    }
    var noteInput by remember { mutableStateOf("") }
    var activeInput by remember { mutableStateOf(true) }
    var expandedCode by remember { mutableStateOf<String?>(null) }

    val parsedReward = rewardCoinsInput.toLongOrNull() ?: 0L
    val parsedMaxUses = maxUsesInput.toLongOrNull() ?: 0L
    val parsedDays = (expiryDaysInput.toLongOrNull() ?: 1L).coerceIn(1L, 3650L)
    val computedExpiryDate = remember(parsedDays, nowMs) {
        Date(nowMs + parsedDays * 86_400_000L)
    }
    val formattedExpiryPreview = remember(computedExpiryDate) {
        SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.US).format(computedExpiryDate)
    }

    val normalizedCode = codeInput.trim().uppercase()
    val codeValid = normalizedCode.matches(Regex("^[A-Z0-9_-]{3,24}$"))
    val maxRewardCap = settings.maxRedeemRewardCoins.coerceAtLeast(1L)
    val canCreate = codeValid &&
        parsedReward in 1L..maxRewardCap &&
        parsedMaxUses >= 1L &&
        !busy

    val totalCodes = redeemCodes.size
    val activeCodes = redeemCodes.count {
        val expired = (it.expiresAt?.toDate()?.time ?: 0L) <= nowMs
        it.active && !expired && it.usedCount < it.maxUses
    }
    val totalRedemptions = redemptions.size
    val totalCoinsRedeemed = redemptions.sumOf { it.rewardCoins }

    val redemptionsByCode = remember(redemptions) {
        redemptions.groupBy { it.code.uppercase() }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // KPI Summary
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            RedeemKpiBox("Total Codes", "$totalCodes", DeepBlack, Modifier.weight(1f))
            RedeemKpiBox("Active Live", "$activeCodes", ElectricBlue, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            RedeemKpiBox("Redemptions", "$totalRedemptions", ElectricBlue, Modifier.weight(1f))
            RedeemKpiBox("Coins Credited", "$totalCoinsRedeemed", DeepBlack, Modifier.weight(1f))
        }

        // Create / Generate Redeem Code Card
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            elevated = true,
            accentGlow = ElectricBlue
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Create / Generate Redeem Code",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = DeepBlack
                    )
                    GlassStatusPill(
                        label = if (settings.redeemEnabled) "SYSTEM ON" else "SYSTEM OFF",
                        statusType = if (settings.redeemEnabled) "ACTIVE" else "DISABLED"
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassTextField(
                        value = codeInput,
                        onValueChange = { raw ->
                            codeInput = raw.uppercase().filter {
                                it.isLetterOrDigit() || it == '_' || it == '-'
                            }.take(24)
                        },
                        label = "Custom Code",
                        placeholder = "e.g. MAX100",
                        modifier = Modifier.weight(1f),
                        testTagName = "admin_redeem_code_input"
                    )
                    GlassSecondaryButton(
                        text = "Generate",
                        icon = Icons.Rounded.AutoAwesome,
                        accentColor = ElectricBlue,
                        testTagName = "admin_generate_code_button",
                        onClick = { codeInput = generateRandomRedeemCode() }
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassTextField(
                        value = rewardCoinsInput,
                        onValueChange = { if (it.all(Char::isDigit)) rewardCoinsInput = it },
                        label = "Reward (Coins)",
                        placeholder = "Max $maxRewardCap",
                        modifier = Modifier.weight(1f),
                        testTagName = "admin_redeem_reward_input"
                    )
                    GlassTextField(
                        value = maxUsesInput,
                        onValueChange = { if (it.all(Char::isDigit)) maxUsesInput = it },
                        label = "Usage Limit",
                        placeholder = "Total uses",
                        modifier = Modifier.weight(1f),
                        testTagName = "admin_redeem_max_uses_input"
                    )
                }

                // Quick Example Reward Chips (Admin chooses actual value)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Examples:",
                        style = MaterialTheme.typography.labelSmall,
                        color = DarkGrey
                    )
                    listOf(50L, 100L, 200L, 500L).forEach { preset ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(IceBlueTint)
                                .border(1.dp, BorderBlueSubtle, RoundedCornerShape(8.dp))
                                .clickable { rewardCoinsInput = preset.toString() }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = "$preset",
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = ElectricBlue
                            )
                        }
                    }
                }

                // Expiry Date Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassTextField(
                        value = expiryDaysInput,
                        onValueChange = { if (it.all(Char::isDigit)) expiryDaysInput = it },
                        label = "Expiry (Days)",
                        modifier = Modifier.weight(0.9f),
                        testTagName = "admin_redeem_expiry_days_input"
                    )
                    Row(
                        modifier = Modifier.weight(1.3f),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("1d" to "1", "7d" to "7", "30d" to "30", "90d" to "90").forEach { (label, days) ->
                            val selected = expiryDaysInput == days
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) ElectricBlue else SoftWhite)
                                    .border(1.dp, if (selected) ElectricBlue else BorderGrey, RoundedCornerShape(10.dp))
                                    .clickable { expiryDaysInput = days }
                                    .padding(vertical = 10.dp)
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (selected) PureWhite else DarkGrey
                                )
                            }
                        }
                    }
                }

                Text(
                    text = "Expires on: $formattedExpiryPreview • Cap: $maxRewardCap coins",
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedGrey
                )

                GlassTextField(
                    value = noteInput,
                    onValueChange = { noteInput = it },
                    label = "Optional Campaign Note",
                    placeholder = "e.g. Festival bonus drop",
                    testTagName = "admin_redeem_note_input"
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Enable Immediately", style = MaterialTheme.typography.bodyMedium, color = DeepBlack)
                    Switch(
                        checked = activeInput,
                        onCheckedChange = { activeInput = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = PureWhite,
                            checkedTrackColor = ElectricBlue,
                            uncheckedThumbColor = PureWhite,
                            uncheckedTrackColor = SurfaceGrey,
                            uncheckedBorderColor = BorderGreyStrong
                        )
                    )
                }

                if (parsedReward > maxRewardCap) {
                    Text(
                        text = "Reward exceeds max redeem reward setting ($maxRewardCap coins). Adjust in Settings if needed.",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = DeepBlack
                    )
                }

                GlassPrimaryButton(
                    text = "Create Redeem Code",
                    icon = Icons.Rounded.Add,
                    enabled = canCreate,
                    loading = busy,
                    testTagName = "admin_create_redeem_button",
                    onClick = {
                        onCreateRedeemCode(
                            normalizedCode,
                            parsedReward,
                            parsedMaxUses,
                            Date(System.currentTimeMillis() + parsedDays * 86_400_000L),
                            noteInput.trim().takeIf { it.isNotBlank() },
                            activeInput
                        )
                        codeInput = ""
                        noteInput = ""
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Managed Codes List
        if (redeemCodes.isEmpty()) {
            GlassEmptyState(
                icon = Icons.Rounded.ConfirmationNumber,
                title = "No Redeem Codes Created",
                message = "Generate or enter a custom code above to reward MAX TASK users."
            )
        } else {
            redeemCodes.forEach { item ->
                val expiresDate = item.expiresAt?.toDate()
                val isExpired = expiresDate != null && expiresDate.time <= nowMs
                val isDepleted = item.usedCount >= item.maxUses
                val computedStatus = when {
                    isExpired -> "EXPIRED"
                    isDepleted -> "DEPLETED"
                    item.active -> "ACTIVE"
                    else -> "DISABLED"
                }
                val expiryStr = remember(item.expiresAt) {
                    item.expiresAt?.let {
                        SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.US).format(it.toDate())
                    } ?: "No expiry"
                }
                val claimedList = redemptionsByCode[item.code.uppercase()].orEmpty()
                val isExpanded = expandedCode == item.code
                val usageRatio = if (item.maxUses > 0L) {
                    (item.usedCount.toFloat() / item.maxUses.toFloat()).coerceIn(0f, 1f)
                } else 0f

                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_redeem_card_${item.code}"),
                    accentGlow = if (computedStatus == "ACTIVE") ElectricBlue else BorderGrey
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = item.code,
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 16.sp,
                                    color = DeepBlack
                                )
                                IconButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(item.code))
                                        onNotify("Copied code ${item.code}")
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = "Copy code",
                                        tint = ElectricBlue,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            GlassStatusPill(label = computedStatus, statusType = computedStatus)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "+${item.rewardCoins} COINS",
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = ElectricBlue
                            )
                            Text(
                                text = "${item.usedCount}/${item.maxUses} used • ${item.remainingUses} left",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = DeepBlack
                            )
                        }

                        // Usage progress bar
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50))
                                .background(SurfaceGrey)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(usageRatio)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(if (isDepleted) DeepBlack else ElectricBlue)
                            )
                        }

                        Text(
                            text = "Expires: $expiryStr" + if (!item.note.isNullOrBlank()) " • ${item.note}" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = DarkGrey
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = if (item.active) "Enabled" else "Disabled",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = DeepBlack
                                )
                                Spacer(Modifier.width(8.dp))
                                Switch(
                                    checked = item.active,
                                    enabled = !busy,
                                    onCheckedChange = { onToggleRedeemCodeActive(item) },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = PureWhite,
                                        checkedTrackColor = ElectricBlue,
                                        uncheckedThumbColor = PureWhite,
                                        uncheckedTrackColor = SurfaceGrey,
                                        uncheckedBorderColor = BorderGreyStrong
                                    )
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                GlassSecondaryButton(
                                    text = "Users (${claimedList.size})",
                                    icon = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    accentColor = ElectricBlue,
                                    testTagName = "admin_redeem_users_${item.code}",
                                    onClick = { expandedCode = if (isExpanded) null else item.code }
                                )
                                IconButton(
                                    enabled = !busy,
                                    onClick = { onDeleteRedeemCode(item.code) },
                                    modifier = Modifier.testTag("admin_delete_redeem_${item.code}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Delete,
                                        contentDescription = "Delete redeem code",
                                        tint = DeepBlack
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(visible = isExpanded) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(SoftWhite)
                                    .border(1.dp, BorderGrey, RoundedCornerShape(12.dp))
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.People,
                                        contentDescription = null,
                                        tint = ElectricBlue,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Redeemed Users (${claimedList.size})",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = DeepBlack
                                    )
                                }
                                if (claimedList.isEmpty()) {
                                    Text(
                                        text = "No users have claimed this code yet.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MutedGrey
                                    )
                                } else {
                                    claimedList.forEach { rec ->
                                        val claimedAt = rec.createdAt?.let {
                                            SimpleDateFormat("MMM dd, HH:mm", Locale.US).format(it.toDate())
                                        } ?: "Just now"
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = rec.userName.ifBlank { rec.userId.take(10) },
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                                    color = DeepBlack
                                                )
                                                Text(
                                                    text = "${rec.userEmail} • $claimedAt",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MutedGrey
                                                )
                                            }
                                            Text(
                                                text = "+${rec.rewardCoins}",
                                                fontFamily = MonoFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp,
                                                color = ElectricBlue
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RedeemKpiBox(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier,
        accentGlow = if (accent == ElectricBlue) ElectricBlue else BorderGrey,
        contentPadding = PaddingValues(12.dp)
    ) {
        Column {
            Text(label, style = MaterialTheme.typography.labelSmall, color = DarkGrey)
            Spacer(Modifier.height(4.dp))
            Text(
                text = value,
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = accent
            )
        }
    }
}
