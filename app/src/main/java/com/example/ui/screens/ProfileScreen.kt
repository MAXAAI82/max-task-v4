package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.AppSettings
import com.example.data.model.ReferralRecord
import com.example.data.model.UserProfile
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassEmptyState
import com.example.ui.components.GlassPrimaryButton
import com.example.ui.components.GlassSecondaryButton
import com.example.ui.components.GlassSectionHeader
import com.example.ui.components.GlassStatusPill
import com.example.ui.components.GlassTextField
import com.example.ui.theme.BorderGrey
import com.example.ui.theme.MaxTaskTheme
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.TelegramBlue

@Composable
fun ProfileScreen(
    profile: UserProfile?,
    settings: AppSettings,
    referrals: List<ReferralRecord>,
    myReferralClaim: ReferralRecord?,
    actionBusy: Boolean,
    isDarkMode: Boolean,
    onToggleDarkMode: (Boolean) -> Unit,
    onNavigateToWallet: () -> Unit,
    onUpdateDisplayName: (String) -> Unit,
    onApplyReferralCode: (String) -> Unit,
    onCopyCode: (String) -> Unit,
    onSignOut: () -> Unit
) {
    val colors = MaxTaskTheme.colors
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var showEditNameDialog by remember { mutableStateOf(false) }
    var showSupportDialog by remember { mutableStateOf(false) }
    var showQrReferralDialog by remember { mutableStateOf(false) }
    var inviteCodeInput by remember { mutableStateOf("") }

    val successfulReferrals = remember(referrals) { referrals.count { it.status == "CREDITED" } }
    val myCode = profile?.referralCode.orEmpty().ifBlank { "LOADING" }
    val displayName = profile?.displayName?.ifBlank { "MaxTask Member" } ?: "MaxTask Member"
    val handle = remember(profile?.email, profile?.displayName) {
        val base = profile?.email?.substringBefore('@')
            ?.lowercase()
            ?.filter { it.isLetterOrDigit() || it == '_' }
            ?.ifBlank { null }
            ?: displayName.lowercase().filter { it.isLetterOrDigit() }.ifBlank { "member" }
        "@$base"
    }
    val shortUserId = remember(profile?.userId, profile?.id) {
        val raw = profile?.userId?.ifBlank { profile.id }.orEmpty()
        if (raw.length > 12) "${raw.take(6)}...${raw.takeLast(4)}" else raw.ifBlank { "syncing..." }
    }

    fun shareReferralInvite() {
        if (myCode != "LOADING") {
            val shareText =
                "Join MAX TASK and earn verified rewards! Use my referral code $myCode after signing in: https://maxtask.app/invite/$myCode"
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "Max Task Referral Invite")
                putExtra(Intent.EXTRA_TEXT, shareText)
            }
            context.startActivity(Intent.createChooser(intent, "Share Referral Link"))
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("profile_screen_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Centered Telegram-Style Profile Header
        item(key = "telegram_profile_header", contentType = "profile_header") {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                elevated = true,
                accentGlow = TelegramBlue,
                contentPadding = PaddingValues(18.dp)
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    // Top-right QR / Referral Share icon button
                    IconButton(
                        onClick = { showQrReferralDialog = true },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(colors.accentTint)
                            .border(1.dp, colors.accentBorder, CircleShape)
                            .testTag("profile_qr_share_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.QrCode2,
                            contentDescription = "Referral Pass & Share",
                            tint = colors.accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Centered Avatar
                        Box(
                            modifier = Modifier
                                .size(84.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(listOf(TelegramBlue, RoyalBlue))
                                )
                                .padding(2.5.dp)
                                .clip(CircleShape)
                                .background(colors.cardSurface),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!profile?.photoUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = profile?.photoUrl,
                                    contentDescription = "User avatar",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Text(
                                    text = (displayName.firstOrNull()?.uppercaseChar() ?: 'M').toString(),
                                    style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold),
                                    color = colors.accent
                                )
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = displayName,
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.width(5.dp))
                            Icon(
                                imageVector = Icons.Rounded.Verified,
                                contentDescription = "Verified",
                                tint = TelegramBlue,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Spacer(Modifier.height(3.dp))

                        Text(
                            text = "$handle • ID: $shortUserId",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Spacer(Modifier.height(8.dp))

                        GlassStatusPill(
                            label = if (profile?.accountBlocked == true) "RESTRICTED" else "VERIFIED MEMBER",
                            statusType = if (profile?.accountBlocked == true) "BLOCKED" else "VERIFIED"
                        )
                    }
                }
            }
        }

        // 2. Telegram-Style Quick Action Rectangular Buttons
        item(key = "quick_actions_row", contentType = "quick_actions") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TelegramQuickActionTile(
                    icon = Icons.Rounded.Edit,
                    label = "Edit Profile",
                    testTagName = "edit_display_name_button",
                    onClick = { showEditNameDialog = true },
                    modifier = Modifier.weight(1f)
                )
                TelegramQuickActionTile(
                    icon = Icons.Rounded.Share,
                    label = "Refer & Earn",
                    testTagName = "share_referral_link_button",
                    onClick = { shareReferralInvite() },
                    modifier = Modifier.weight(1f)
                )
                TelegramQuickActionTile(
                    icon = Icons.Rounded.AccountBalanceWallet,
                    label = "Payout Info",
                    testTagName = "profile_payout_info_button",
                    onClick = onNavigateToWallet,
                    modifier = Modifier.weight(1f)
                )
                TelegramQuickActionTile(
                    icon = Icons.Rounded.HelpOutline,
                    label = "Support",
                    testTagName = "profile_support_button",
                    onClick = { showSupportDialog = true },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 3. Grouped Telegram Settings Card with 0.5.dp Dividers + Instant Dark/Light Toggle
        item(key = "settings_group_card", contentType = "settings_group") {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(0.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Instant Dark / Light Mode Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleDarkMode(!isDarkMode) }
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .testTag("theme_mode_toggle_row"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.accentTint),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isDarkMode) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                                contentDescription = "Theme Mode",
                                tint = colors.accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Appearance",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.textPrimary
                            )
                            Text(
                                text = if (isDarkMode) "OLED Dark Mode" else "Crisp Light Mode",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                        Switch(
                            checked = isDarkMode,
                            onCheckedChange = onToggleDarkMode,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = PureWhite,
                                checkedTrackColor = TelegramBlue,
                                uncheckedThumbColor = PureWhite,
                                uncheckedTrackColor = colors.borderStrong,
                                uncheckedBorderColor = Color.Transparent
                            ),
                            modifier = Modifier.testTag("theme_mode_switch")
                        )
                    }

                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = colors.divider,
                        modifier = Modifier.padding(start = 64.dp)
                    )

                    // Account Email Row
                    TelegramSettingsRow(
                        icon = Icons.Rounded.Email,
                        title = profile?.email?.ifBlank { "Not set" } ?: "Syncing...",
                        subtitle = "Verified Email Address",
                        onClick = null
                    )

                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = colors.divider,
                        modifier = Modifier.padding(start = 64.dp)
                    )

                    // Copyable User ID Row
                    TelegramSettingsRow(
                        icon = Icons.Rounded.Fingerprint,
                        title = shortUserId,
                        subtitle = "User ID • Tap to copy",
                        trailingIcon = Icons.Rounded.ContentCopy,
                        onClick = {
                            val uid = profile?.userId?.ifBlank { profile.id }.orEmpty()
                            if (uid.isNotBlank()) {
                                clipboard.setText(AnnotatedString(uid))
                                onCopyCode(uid)
                            }
                        }
                    )

                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = colors.divider,
                        modifier = Modifier.padding(start = 64.dp)
                    )

                    // Payout Threshold Row
                    TelegramSettingsRow(
                        icon = Icons.Rounded.AccountBalanceWallet,
                        title = "Min ${settings.minWithdrawalCoins} • Max ${settings.maxWithdrawalCoins} Coins",
                        subtitle = "UPI Payout Limits & Rules",
                        trailingIcon = Icons.Rounded.ChevronRight,
                        onClick = onNavigateToWallet
                    )
                }
            }
        }

        // 4. Referral Program Hub
        item(key = "referral_hub", contentType = "referral_hub") {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                accentGlow = BorderGrey
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.CardGiftcard,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Referral Program",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = colors.textPrimary
                            )
                        }
                        GlassStatusPill(
                            label = "+${settings.referralBonusCoins} COINS",
                            statusType = if (settings.referralsEnabled) "ACTIVE" else "DISABLED"
                        )
                    }

                    Text(
                        text = settings.referralConditionText,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )

                    // Unique Code Box
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.inputSurface)
                            .border(1.dp, colors.accentBorder, RoundedCornerShape(14.dp))
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "YOUR UNIQUE CODE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textMuted
                                )
                                Text(
                                    text = myCode,
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 21.sp,
                                    color = colors.accent
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                IconButton(
                                    onClick = {
                                        if (myCode != "LOADING") {
                                            clipboard.setText(AnnotatedString(myCode))
                                            onCopyCode(myCode)
                                        }
                                    },
                                    modifier = Modifier.testTag("copy_referral_code_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = "Copy referral code",
                                        tint = colors.accent
                                    )
                                }
                                IconButton(
                                    onClick = { shareReferralInvite() }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Share,
                                        contentDescription = "Share referral link",
                                        tint = colors.textPrimary
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ReferralStatTile("Invited", "${referrals.size}", colors.textPrimary, Modifier.weight(1f))
                        ReferralStatTile("Verified", "$successfulReferrals", colors.statusPositiveFg, Modifier.weight(1f))
                        ReferralStatTile("Earned", "${profile?.totalReferralEarnings ?: 0L}", colors.accent, Modifier.weight(1f))
                    }
                }
            }
        }

        // 5. Apply a Friend's Referral Code
        item(key = "apply_referral_card", contentType = "apply_referral") {
            GlassCard(modifier = Modifier.fillMaxWidth(), accentGlow = BorderGrey) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Have an Invite Code?",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.textPrimary
                    )
                    if (myReferralClaim != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Applied code: ${myReferralClaim.referralCode}",
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = colors.accent
                            )
                            GlassStatusPill(
                                label = myReferralClaim.status,
                                statusType = myReferralClaim.status
                            )
                        }
                    } else {
                        GlassTextField(
                            value = inviteCodeInput,
                            onValueChange = { inviteCodeInput = it.uppercase() },
                            label = "Enter Friend's Referral Code",
                            placeholder = "e.g. MX7K2P9Q",
                            testTagName = "apply_referral_input"
                        )
                        GlassPrimaryButton(
                            text = if (settings.referralsEnabled) "Apply Referral Code" else "Referrals Disabled",
                            icon = Icons.Rounded.GroupAdd,
                            enabled = settings.referralsEnabled && inviteCodeInput.trim().length >= 6 && !actionBusy,
                            loading = actionBusy,
                            pillShape = true,
                            testTagName = "apply_referral_button",
                            onClick = {
                                onApplyReferralCode(inviteCodeInput.trim())
                                inviteCodeInput = ""
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // 6. Referral History
        item(key = "referral_history_header", contentType = "section_header") {
            GlassSectionHeader(
                title = "Referral Earning History",
                subtitle = "Max ${settings.maxReferralRewards} rewarded invites"
            )
        }

        if (referrals.isEmpty()) {
            item(key = "referral_history_empty", contentType = "empty") {
                GlassEmptyState(
                    icon = Icons.Rounded.GroupAdd,
                    title = "No Referrals Yet",
                    message = "Share your unique referral code above to invite friends and earn bonus coins."
                )
            }
        } else {
            items(referrals, key = { it.id }, contentType = { "referral_row" }) { ref ->
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(14.dp),
                    accentGlow = if (ref.status == "CREDITED") TelegramBlue else BorderGrey
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = ref.referredUserName,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Code: ${ref.referralCode}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textMuted
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "+${ref.bonusCoins} COINS",
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = if (ref.status == "CREDITED") colors.statusPositiveFg else colors.textPrimary
                            )
                            Spacer(Modifier.height(4.dp))
                            GlassStatusPill(label = ref.status, statusType = ref.status)
                        }
                    }
                }
            }
        }

        // 7. Sign Out Action
        item(key = "sign_out_section", contentType = "sign_out") {
            GlassSecondaryButton(
                text = "Sign Out of Max Task",
                icon = Icons.AutoMirrored.Rounded.Logout,
                accentColor = colors.statusNegativeFg,
                testTagName = "sign_out_button",
                onClick = onSignOut,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    if (showEditNameDialog) {
        var nameInput by remember(profile?.displayName) { mutableStateOf(profile?.displayName.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showEditNameDialog = false },
            containerColor = colors.cardElevated,
            title = { Text("Update Display Name", color = colors.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                GlassTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = "Display Name",
                    testTagName = "edit_name_dialog_input"
                )
            },
            confirmButton = {
                TextButton(
                    enabled = nameInput.trim().isNotBlank(),
                    onClick = {
                        onUpdateDisplayName(nameInput.trim())
                        showEditNameDialog = false
                    }
                ) {
                    Text("Save", color = colors.accent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditNameDialog = false }) {
                    Text("Cancel", color = colors.textSecondary)
                }
            }
        )
    }

    if (showQrReferralDialog) {
        AlertDialog(
            onDismissRequest = { showQrReferralDialog = false },
            containerColor = colors.cardElevated,
            title = {
                Text(
                    "Your Referral Pass",
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(colors.accentTint)
                            .border(1.dp, colors.accentBorder, RoundedCornerShape(18.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.QrCode2,
                            contentDescription = "Referral Code",
                            tint = colors.accent,
                            modifier = Modifier.size(40.dp)
                        )
                    }
                    Text(
                        text = myCode,
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 24.sp,
                        color = colors.accent
                    )
                    Text(
                        text = "Share your code to earn +${settings.referralBonusCoins} coins per verified friend.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showQrReferralDialog = false
                        shareReferralInvite()
                    }
                ) {
                    Text("Share Invite", color = colors.accent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        if (myCode != "LOADING") {
                            clipboard.setText(AnnotatedString(myCode))
                            onCopyCode(myCode)
                        }
                        showQrReferralDialog = false
                    }
                ) {
                    Text("Copy Code", color = colors.textSecondary)
                }
            }
        )
    }

    if (showSupportDialog) {
        AlertDialog(
            onDismissRequest = { showSupportDialog = false },
            containerColor = colors.cardElevated,
            title = {
                Text(
                    "MAX TASK Support",
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Rewarded Ads credit your wallet immediately upon completion. Task proofs and UPI withdrawals are verified by administrators.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                    Text(
                        text = "Your Account ID: ${profile?.userId?.ifBlank { profile.id } ?: "Loading..."}",
                        fontFamily = MonoFontFamily,
                        fontSize = 12.sp,
                        color = colors.accent
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showSupportDialog = false }) {
                    Text("Got It", color = colors.accent, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun TelegramQuickActionTile(
    icon: ImageVector,
    label: String,
    testTagName: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaxTaskTheme.colors
    val shape = RoundedCornerShape(16.dp)
    Surface(
        onClick = onClick,
        shape = shape,
        color = colors.cardSurface,
        border = BorderStroke(1.dp, colors.border),
        modifier = modifier
            .height(74.dp)
            .testTag(testTagName)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = colors.accent,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun TelegramSettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    trailingIcon: ImageVector? = null,
    onClick: (() -> Unit)? = null
) {
    val colors = MaxTaskTheme.colors
    val rowMod = if (onClick != null) {
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    } else {
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    }
    Row(
        modifier = rowMod,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.subtleSurface),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(19.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (trailingIcon != null) {
            Icon(
                imageVector = trailingIcon,
                contentDescription = null,
                tint = colors.textMuted,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun ReferralStatTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val colors = MaxTaskTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(colors.subtleSurface)
            .border(1.dp, colors.border, RoundedCornerShape(12.dp))
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            fontFamily = MonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            color = accent
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary
        )
    }
}
