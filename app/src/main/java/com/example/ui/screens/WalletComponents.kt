package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CurrencyRupee
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.PayoutRequest
import com.example.data.model.PayoutTier
import com.example.data.model.RedeemRedemption
import com.example.data.model.WithdrawalRequest
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassPrimaryButton
import com.example.ui.components.GlassStatusPill
import com.example.ui.theme.BorderGrey
import com.example.ui.theme.MaxTaskTheme
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.SkyBlueSoft
import com.example.ui.theme.TelegramBlue
import com.example.viewmodel.WalletSuccessEvent
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun GooglePlayPrismIcon(
    modifier: Modifier = Modifier,
    size: Dp = 24.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val left = w * 0.14f
        val right = w * 0.88f
        val top = h * 0.08f
        val bottom = h * 0.92f
        val midY = h * 0.50f
        val centerJoinX = w * 0.62f

        // Top cyan-blue wing
        val topPath = Path().apply {
            moveTo(left, top)
            lineTo(centerJoinX, midY)
            lineTo(w * 0.72f, h * 0.36f)
            close()
        }
        drawPath(topPath, color = Color(0xFF00D2FF))

        // Left green-teal base triangle
        val leftPath = Path().apply {
            moveTo(left, top)
            lineTo(centerJoinX, midY)
            lineTo(left, bottom)
            close()
        }
        drawPath(leftPath, color = Color(0xFF00E676))

        // Right amber-yellow tip
        val tipPath = Path().apply {
            moveTo(w * 0.72f, h * 0.36f)
            lineTo(right, midY)
            lineTo(w * 0.72f, h * 0.64f)
            lineTo(centerJoinX, midY)
            close()
        }
        drawPath(tipPath, color = Color(0xFFFFC107))

        // Bottom coral-red wing
        val bottomPath = Path().apply {
            moveTo(left, bottom)
            lineTo(centerJoinX, midY)
            lineTo(w * 0.72f, h * 0.64f)
            close()
        }
        drawPath(bottomPath, color = Color(0xFFFF3D57))
    }
}

@Composable
fun PayoutTierCard(
    tier: PayoutTier,
    isRedeemCode: Boolean,
    availableBalance: Long,
    actionBusy: Boolean,
    onWithdrawClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaxTaskTheme.colors
    val affordable = availableBalance >= tier.coins
    val cardAccent = if (affordable) TelegramBlue else BorderGrey

    GlassCard(
        modifier = modifier.testTag(
            if (isRedeemCode) "redeem_tier_${tier.amountInr}" else "upi_tier_${tier.amountInr}"
        ),
        cornerRadius = 18.dp,
        elevated = affordable,
        accentGlow = cardAccent,
        contentPadding = PaddingValues(14.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(if (affordable) colors.accentTint else colors.subtleSurface)
                        .border(
                            1.dp,
                            if (affordable) colors.accentBorder else colors.border,
                            RoundedCornerShape(11.dp)
                        )
                ) {
                    if (isRedeemCode) {
                        GooglePlayPrismIcon(size = 22.dp)
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.CurrencyRupee,
                            contentDescription = "UPI Cash",
                            tint = if (affordable) colors.accent else colors.textSecondary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (affordable) colors.accentTint else colors.subtleSurface)
                        .border(
                            1.dp,
                            if (affordable) colors.accentBorder else colors.border,
                            RoundedCornerShape(50)
                        )
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "${"%,d".format(tier.coins)} Coins",
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = if (affordable) colors.accent else colors.textSecondary,
                        maxLines = 1
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (isRedeemCode) "${tier.tierLabel} Redeem Code" else "${tier.tierLabel} UPI Cash",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (isRedeemCode) "Google Play Store" else "Instant UPI Transfer",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Button(
                onClick = onWithdrawClick,
                enabled = !actionBusy,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(0.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.Transparent,
                    disabledContainerColor = Color.Transparent,
                    contentColor = PureWhite
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .height(42.dp)
                    .testTag(
                        if (isRedeemCode) "withdraw_redeem_${tier.amountInr}"
                        else "withdraw_upi_${tier.amountInr}"
                    )
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            Brush.horizontalGradient(
                                if (affordable) listOf(TelegramBlue, RoyalBlue)
                                else listOf(
                                    TelegramBlue.copy(alpha = 0.52f),
                                    RoyalBlue.copy(alpha = 0.52f)
                                )
                            )
                        )
                        .border(
                            1.dp,
                            SkyBlueSoft.copy(alpha = if (affordable) 0.4f else 0.2f),
                            RoundedCornerShape(12.dp)
                        )
                ) {
                    Text(
                        text = "Withdraw",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = PureWhite,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun PayoutHistoryCard(
    request: PayoutRequest,
    onCopiedCode: (String) -> Unit
) {
    val colors = MaxTaskTheme.colors
    val clipboard = LocalClipboardManager.current
    val isRedeemCode = request.type == "REDEEM_CODE"
    val normalizedStatus = request.status.uppercase()

    val dateStr = remember(request.createdAt) {
        request.createdAt?.let {
            SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.US).format(it.toDate())
        } ?: "Just now"
    }
    val completedStr = remember(request.completedAt) {
        request.completedAt?.let {
            SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.US).format(it.toDate())
        }
    }
    val cardAccent = when (normalizedStatus) {
        "COMPLETED", "PAID" -> colors.statusPositiveFg
        "REJECTED" -> colors.statusNegativeFg
        else -> TelegramBlue
    }
    val utRef = request.utr?.takeIf { it.isNotBlank() } ?: request.paymentReference?.takeIf { it.isNotBlank() }

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("payout_history_card_${request.id}"),
        contentPadding = PaddingValues(14.dp),
        accentGlow = cardAccent
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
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
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(colors.accentTint)
                            .border(1.dp, colors.accentBorder, CircleShape)
                    ) {
                        if (isRedeemCode) {
                            GooglePlayPrismIcon(size = 20.dp)
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.AccountBalance,
                                contentDescription = "UPI Cash",
                                tint = colors.accent,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isRedeemCode) {
                                "${request.tier} Google Play Redeem Code"
                            } else {
                                "${request.tier} UPI Cash"
                            },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val destText = if (isRedeemCode) {
                            request.deliveryContact?.takeIf { it.isNotBlank() } ?: request.userEmail
                        } else {
                            request.upiId.orEmpty()
                        }
                        Text(
                            text = "$destText • $dateStr",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${"%,d".format(request.coins)} COINS",
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = colors.accent
                    )
                    Spacer(Modifier.height(4.dp))
                    GlassStatusPill(label = normalizedStatus, statusType = normalizedStatus)
                }
            }

            if (isRedeemCode && normalizedStatus == "COMPLETED" && !request.redeemCode.isNullOrBlank()) {
                val deliveredCode = request.redeemCode.trim()
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.statusPositiveBg,
                    border = BorderStroke(1.dp, colors.statusPositiveFg.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "GOOGLE PLAY REDEEM CODE",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp
                                ),
                                color = colors.statusPositiveFg
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = deliveredCode,
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.sp,
                                color = colors.textPrimary
                            )
                            if (completedStr != null) {
                                Text(
                                    text = "Delivered $completedStr",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            onClick = {
                                clipboard.setText(AnnotatedString(deliveredCode))
                                onCopiedCode(deliveredCode)
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = TelegramBlue,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("copy_redeem_code_${request.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "Copy Code",
                                    tint = PureWhite,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "Copy Code",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = PureWhite
                                )
                            }
                        }
                    }
                }
            } else if (!isRedeemCode && normalizedStatus == "COMPLETED") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.statusPositiveBg)
                        .border(1.dp, colors.statusPositiveFg.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Rounded.Verified,
                            contentDescription = "UPI Payout Completed",
                            tint = colors.statusPositiveFg,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                text = if (utRef != null) "UTR / Ref: $utRef" else "UPI transfer completed",
                                fontFamily = if (utRef != null) MonoFontFamily else MaterialTheme.typography.bodySmall.fontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = colors.textPrimary
                            )
                            if (completedStr != null) {
                                Text(
                                    text = "Paid on $completedStr",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }
                    if (utRef != null) {
                        Surface(
                            onClick = {
                                clipboard.setText(AnnotatedString(utRef))
                                onCopiedCode(utRef)
                            },
                            shape = RoundedCornerShape(8.dp),
                            color = colors.accentTint
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "Copy UTR",
                                tint = colors.accent,
                                modifier = Modifier
                                    .padding(6.dp)
                                    .size(15.dp)
                            )
                        }
                    }
                }
            } else if (normalizedStatus == "REJECTED") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.statusNegativeBg)
                        .border(1.dp, colors.statusNegativeFg.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = if (request.reservedRefunded) {
                            "Rejected — ${"%,d".format(request.coins)} coins refunded to your available balance."
                        } else {
                            "Request rejected."
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary
                    )
                }
            }

            if (!request.adminNote.isNullOrBlank()) {
                Text(
                    text = "Note: ${request.adminNote}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
        }
    }
}

@Composable
fun WalletSuccessDialog(
    event: WalletSuccessEvent,
    onDismiss: () -> Unit
) {
    val colors = MaxTaskTheme.colors
    var appeared by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appeared = true }

    val cardScale by animateFloatAsState(
        targetValue = if (appeared) 1f else 0.88f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "success_card_scale"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnBackPress = true, dismissOnClickOutside = true)
    ) {
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = cardScale
                    scaleY = cardScale
                }
                .testTag("wallet_success_dialog"),
            elevated = true,
            accentGlow = TelegramBlue,
            contentPadding = PaddingValues(24.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(76.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(74.dp)
                            .clip(CircleShape)
                            .background(colors.accentTint)
                            .border(1.5.dp, colors.accentBorder, CircleShape)
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(TelegramBlue, RoyalBlue)))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Success",
                            tint = PureWhite,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                when (event) {
                    is WalletSuccessEvent.CodeRedeemed -> {
                        Text(
                            text = "Code Redeemed!",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = colors.textPrimary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "+${event.rewardCoins} COINS",
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 28.sp,
                            color = colors.statusPositiveFg
                        )
                    }

                    is WalletSuccessEvent.WithdrawalSubmitted -> {
                        Text(
                            text = "UPI Request Submitted",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = colors.textPrimary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "${event.amountCoins} COINS",
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 26.sp,
                            color = colors.accent
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "UPI: ${event.upiId}",
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = colors.textPrimary
                        )
                    }

                    is WalletSuccessEvent.PayoutSubmitted -> {
                        val isRedeem = event.type == "REDEEM_CODE"
                        Text(
                            text = if (isRedeem) {
                                "${event.tierLabel} Redeem Code Requested"
                            } else {
                                "${event.tierLabel} UPI Cash Requested"
                            },
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = colors.textPrimary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "${"%,d".format(event.coins)} COINS RESERVED",
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 20.sp,
                            color = colors.accent
                        )
                        Spacer(Modifier.height(10.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.subtleSurface)
                                .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = if (isRedeem) "Delivery: ${event.destination}" else "UPI: ${event.destination}",
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = colors.textPrimary
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = if (isRedeem) {
                                "Once approved by admin, your Google Play Redeem Code will appear directly in Payout History with a one-tap Copy button."
                            } else {
                                "Coins are safely reserved while pending admin UPI transfer. Rejected requests are refunded automatically."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Spacer(Modifier.height(20.dp))

                GlassPrimaryButton(
                    text = "Done",
                    pillShape = true,
                    testTagName = "wallet_success_done_button",
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
fun WithdrawalHistoryCard(wd: WithdrawalRequest) {
    val colors = MaxTaskTheme.colors
    val dateStr = remember(wd.createdAt) {
        wd.createdAt?.let {
            SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.US).format(it.toDate())
        } ?: "Just now"
    }
    val paidDateStr = remember(wd.paidAt) {
        wd.paidAt?.let {
            SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.US).format(it.toDate())
        }
    }
    val cardAccent = when (wd.status.uppercase()) {
        "PAID", "APPROVED", "PROCESSING" -> TelegramBlue
        "REJECTED" -> colors.statusNegativeFg
        else -> BorderGrey
    }

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("withdrawal_card_${wd.id}"),
        contentPadding = PaddingValues(14.dp),
        accentGlow = cardAccent
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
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
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(colors.accentTint)
                            .border(1.dp, colors.accentBorder, CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AccountBalance,
                            contentDescription = "UPI payout",
                            tint = colors.accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = wd.upiId,
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = colors.textPrimary
                        )
                        Text(
                            text = dateStr,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textMuted
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${wd.amountCoins} COINS",
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = colors.accent
                    )
                    Spacer(Modifier.height(4.dp))
                    GlassStatusPill(label = wd.status, statusType = wd.status)
                }
            }

            if (!wd.paymentReference.isNullOrBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.accentTint)
                        .border(1.dp, colors.accentBorder, RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Verified,
                        contentDescription = "Payment Reference",
                        tint = colors.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Column {
                        Text(
                            text = "UTR / Ref: ${wd.paymentReference}",
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = colors.textPrimary
                        )
                        if (paidDateStr != null) {
                            Text(
                                text = "Confirmed paid on $paidDateStr",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            }

            if (!wd.adminNote.isNullOrBlank()) {
                Text(
                    text = "Admin Note: ${wd.adminNote}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
        }
    }
}

@Composable
fun RedeemHistoryCard(item: RedeemRedemption) {
    val colors = MaxTaskTheme.colors
    val dateStr = remember(item.createdAt) {
        item.createdAt?.let {
            SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.US).format(it.toDate())
        } ?: "Just now"
    }
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("redeem_history_${item.id}"),
        contentPadding = PaddingValues(14.dp),
        accentGlow = TelegramBlue
    ) {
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
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(colors.accentTint)
                        .border(1.dp, colors.accentBorder, CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ConfirmationNumber,
                        contentDescription = "Redeemed code",
                        tint = colors.accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = item.code,
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "Redeemed $dateStr",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "+${item.rewardCoins} COINS",
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = colors.statusPositiveFg
                )
                Spacer(Modifier.height(2.dp))
                GlassStatusPill(label = "CREDITED", statusType = "CREDITED")
            }
        }
    }
}
