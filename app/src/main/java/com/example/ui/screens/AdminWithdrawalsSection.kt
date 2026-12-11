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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Paid
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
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
import com.example.data.model.PayoutRequest
import com.example.data.model.WithdrawalRequest
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassEmptyState
import com.example.ui.components.GlassPrimaryButton
import com.example.ui.components.GlassSecondaryButton
import com.example.ui.components.GlassStatusPill
import com.example.ui.components.GlassTextField
import com.example.ui.theme.BorderBlueSubtle
import com.example.ui.theme.BorderGrey
import com.example.ui.theme.DarkGrey
import com.example.ui.theme.DeepBlack
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.IceBlueTint
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.MutedGrey
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftWhite
import java.text.SimpleDateFormat
import java.util.Locale

private data class PendingLegacyWithdrawalAction(
    val request: WithdrawalRequest,
    val nextStatus: String
)

@Composable
fun AdminWithdrawalsSection(
    payoutRequests: List<PayoutRequest>,
    withdrawals: List<WithdrawalRequest>,
    busy: Boolean,
    onCompleteRedeemPayout: (PayoutRequest, String, String) -> Unit,
    onCompleteUpiPayout: (PayoutRequest, String?, String) -> Unit,
    onRejectPayout: (PayoutRequest, String) -> Unit,
    onUpdateWithdrawalStatus: (WithdrawalRequest, String, String, String?) -> Unit,
    onNotify: (String) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var typeFilter by remember { mutableStateOf("ALL") } // ALL, REDEEM_CODE, UPI
    var statusFilter by remember { mutableStateOf("ALL") } // ALL, PENDING, COMPLETED, REJECTED
    var rejectCandidate by remember { mutableStateOf<PayoutRequest?>(null) }
    var pendingLegacyAction by remember { mutableStateOf<PendingLegacyWithdrawalAction?>(null) }

    val redeemInputs = remember { mutableStateMapOf<String, String>() }
    val utrInputs = remember { mutableStateMapOf<String, String>() }

    val pendingCount = payoutRequests.count { it.status == "PENDING" } +
        withdrawals.count { it.status == "PENDING" }
    val completedCount = payoutRequests.count { it.status == "COMPLETED" } +
        withdrawals.count { it.status == "PAID" }
    val redeemPendingCount = payoutRequests.count { it.type == "REDEEM_CODE" && it.status == "PENDING" }
    val upiPendingCount = payoutRequests.count { it.type == "UPI" && it.status == "PENDING" }

    val filteredPayouts = remember(payoutRequests, typeFilter, statusFilter) {
        payoutRequests.filter { req ->
            val matchesType = typeFilter == "ALL" || req.type == typeFilter
            val matchesStatus = statusFilter == "ALL" || req.status == statusFilter
            matchesType && matchesStatus
        }
    }

    val filteredLegacy = remember(withdrawals, typeFilter, statusFilter) {
        if (typeFilter == "REDEEM_CODE") {
            emptyList()
        } else {
            withdrawals.filter { wd ->
                when (statusFilter) {
                    "ALL" -> true
                    "COMPLETED" -> wd.status == "PAID"
                    "PENDING" -> wd.status in setOf("PENDING", "APPROVED", "PROCESSING")
                    else -> wd.status == statusFilter
                }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // KPI Summary
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PayoutKpiBox("Pending Queue", "$pendingCount", ElectricBlue, Modifier.weight(1f))
            PayoutKpiBox("Completed", "$completedCount", DeepBlack, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PayoutKpiBox("Redeem Pending", "$redeemPendingCount", ElectricBlue, Modifier.weight(1f))
            PayoutKpiBox("UPI Pending", "$upiPendingCount", DeepBlack, Modifier.weight(1f))
        }

        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            accentGlow = BorderBlueSubtle,
            contentPadding = PaddingValues(12.dp)
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = "Payout fulfillment policy",
                    tint = ElectricBlue,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "For Redeem Code requests, paste the Google Play gift code and tap Approve & Send Code so it appears in the user's Wallet History. For UPI Cash, transfer externally, optionally add UTR, and tap Mark Paid. Reject & Refund automatically returns coins.",
                    style = MaterialTheme.typography.bodySmall,
                    color = DarkGrey
                )
            }
        }

        // Type Filter Ribbon
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(
                listOf(
                    "ALL" to "All Types",
                    "REDEEM_CODE" to "Redeem Codes",
                    "UPI" to "UPI Cash"
                ),
                key = { it.first }
            ) { (id, label) ->
                val selected = typeFilter == id
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (selected) ElectricBlue else PureWhite)
                        .border(1.dp, if (selected) ElectricBlue else BorderGrey, RoundedCornerShape(50))
                        .clickable { typeFilter = id }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                        .testTag("admin_payout_type_$id")
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (selected) PureWhite else DarkGrey
                    )
                }
            }
        }

        // Status Filter Ribbon
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf("ALL", "PENDING", "COMPLETED", "REJECTED"), key = { it }) { filter ->
                val selected = statusFilter == filter
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (selected) ElectricBlue else PureWhite)
                        .border(1.dp, if (selected) ElectricBlue else BorderGrey, RoundedCornerShape(50))
                        .clickable { statusFilter = filter }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                        .testTag("admin_wd_filter_$filter")
                ) {
                    Text(
                        text = filter,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (selected) PureWhite else DarkGrey
                    )
                }
            }
        }

        if (filteredPayouts.isEmpty() && filteredLegacy.isEmpty()) {
            GlassEmptyState(
                icon = Icons.Rounded.AccountBalance,
                title = "No Payout Requests",
                message = "User Google Play Redeem Code and UPI Cash withdrawal requests appear here."
            )
        } else {
            filteredPayouts.forEach { req ->
                val isRedeem = req.type == "REDEEM_CODE"
                val createdStr = remember(req.createdAt) {
                    req.createdAt?.let {
                        SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.US).format(it.toDate())
                    } ?: "Just now"
                }
                val completedStr = remember(req.completedAt) {
                    req.completedAt?.let {
                        SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.US).format(it.toDate())
                    }
                }
                val codeValue = redeemInputs[req.id] ?: ""
                val utrValue = utrInputs[req.id] ?: ""

                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_payout_card_${req.id}"),
                    accentGlow = when (req.status) {
                        "PENDING", "COMPLETED" -> ElectricBlue
                        else -> BorderGrey
                    }
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(IceBlueTint)
                                        .border(1.dp, BorderBlueSubtle, RoundedCornerShape(8.dp))
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = if (isRedeem) "REDEEM CODE" else "UPI CASH",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp
                                        ),
                                        color = ElectricBlue
                                    )
                                }
                                Text(
                                    text = "${req.tier} • ${"%,d".format(req.coins)} Coins",
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = DeepBlack,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            GlassStatusPill(label = req.status, statusType = req.status)
                        }

                        Text(
                            text = "${req.userName} (${req.userEmail})",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = DeepBlack
                        )

                        if (isRedeem) {
                            val delivery = req.deliveryContact?.takeIf { it.isNotBlank() } ?: req.userEmail
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Delivery: $delivery",
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 12.sp,
                                    color = DarkGrey,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = createdStr,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedGrey
                                )
                            }
                        } else {
                            val upi = req.upiId.orEmpty()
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
                                        text = "UPI: $upi",
                                        fontFamily = MonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = DeepBlack,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (upi.isNotBlank()) {
                                        IconButton(
                                            onClick = {
                                                clipboard.setText(AnnotatedString(upi))
                                                onNotify("Copied UPI ID: $upi")
                                            },
                                            modifier = Modifier.testTag("admin_copy_upi_${req.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.ContentCopy,
                                                contentDescription = "Copy UPI ID",
                                                tint = ElectricBlue,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = createdStr,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedGrey
                                )
                            }
                        }

                        if (req.status == "PENDING") {
                            if (isRedeem) {
                                GlassTextField(
                                    value = codeValue,
                                    onValueChange = { raw ->
                                        redeemInputs[req.id] = raw.uppercase(Locale.US).take(64)
                                    },
                                    label = "Google Play Redeem Code",
                                    placeholder = "Paste 16-digit Play Store code",
                                    testTagName = "admin_redeem_input_${req.id}"
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    GlassPrimaryButton(
                                        text = "Approve & Send Code",
                                        icon = Icons.Rounded.Send,
                                        enabled = !busy && codeValue.trim().length in 4..64,
                                        testTagName = "admin_send_code_${req.id}",
                                        onClick = {
                                            onCompleteRedeemPayout(
                                                req,
                                                codeValue.trim(),
                                                "Google Play ${req.tier} Redeem Code delivered"
                                            )
                                        },
                                        modifier = Modifier.weight(1.25f)
                                    )
                                    GlassSecondaryButton(
                                        text = "Reject & Refund",
                                        icon = Icons.Rounded.Close,
                                        accentColor = DeepBlack,
                                        enabled = !busy,
                                        testTagName = "admin_reject_payout_${req.id}",
                                        onClick = { rejectCandidate = req },
                                        modifier = Modifier.weight(0.85f)
                                    )
                                }
                            } else {
                                GlassTextField(
                                    value = utrValue,
                                    onValueChange = { utrInputs[req.id] = it.take(64) },
                                    label = "UTR / Reference (Optional)",
                                    placeholder = "e.g. 434512345678",
                                    testTagName = "admin_upi_utr_input_${req.id}"
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    GlassPrimaryButton(
                                        text = "Mark Paid",
                                        icon = Icons.Rounded.Paid,
                                        enabled = !busy,
                                        testTagName = "admin_mark_upi_paid_${req.id}",
                                        onClick = {
                                            val cleanUtr = utrValue.trim().takeIf { it.isNotBlank() }
                                            onCompleteUpiPayout(
                                                req,
                                                cleanUtr,
                                                if (cleanUtr != null) "UPI Cash ${req.tier} paid (UTR: $cleanUtr)"
                                                else "UPI Cash ${req.tier} paid"
                                            )
                                        },
                                        modifier = Modifier.weight(1.1f)
                                    )
                                    GlassSecondaryButton(
                                        text = "Reject & Refund",
                                        icon = Icons.Rounded.Close,
                                        accentColor = DeepBlack,
                                        enabled = !busy,
                                        testTagName = "admin_reject_payout_${req.id}",
                                        onClick = { rejectCandidate = req },
                                        modifier = Modifier.weight(0.95f)
                                    )
                                }
                            }
                        } else if (req.status == "COMPLETED") {
                            if (isRedeem && !req.redeemCode.isNullOrBlank()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(IceBlueTint)
                                        .border(1.dp, BorderBlueSubtle, RoundedCornerShape(10.dp))
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Sent Code: ${req.redeemCode}",
                                            fontFamily = MonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            color = DeepBlack
                                        )
                                        if (completedStr != null) {
                                            Text(
                                                text = "Completed $completedStr",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = DarkGrey
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            clipboard.setText(AnnotatedString(req.redeemCode))
                                            onNotify("Copied code: ${req.redeemCode}")
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ContentCopy,
                                            contentDescription = "Copy sent code",
                                            tint = ElectricBlue,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            } else {
                                val utrText = req.utr?.takeIf { it.isNotBlank() }
                                    ?: req.paymentReference?.takeIf { it.isNotBlank() }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(IceBlueTint)
                                        .border(1.dp, BorderBlueSubtle, RoundedCornerShape(10.dp))
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Verified,
                                        contentDescription = "Completed",
                                        tint = ElectricBlue,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = (if (utrText != null) "Paid • UTR: $utrText" else "Paid") +
                                            if (completedStr != null) " • $completedStr" else "",
                                        fontFamily = MonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = DeepBlack
                                    )
                                }
                            }
                        } else if (req.status == "REJECTED" && req.reservedRefunded) {
                            Text(
                                text = "Rejected — ${"%,d".format(req.coins)} coins refunded to user balance.",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = DarkGrey
                            )
                        }

                        if (!req.adminNote.isNullOrBlank()) {
                            Text(
                                text = "Note: ${req.adminNote}",
                                style = MaterialTheme.typography.bodySmall,
                                color = DarkGrey
                            )
                        }
                    }
                }
            }

            // Legacy UPI withdrawals support (if any exist)
            if (filteredLegacy.isNotEmpty()) {
                Text(
                    text = "Legacy Custom UPI Withdrawals",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = DarkGrey,
                    modifier = Modifier.padding(top = 6.dp)
                )
                filteredLegacy.forEach { wd ->
                    LegacyWithdrawalAdminCard(
                        wd = wd,
                        busy = busy,
                        onCopyUpi = { upi ->
                            clipboard.setText(AnnotatedString(upi))
                            onNotify("Copied UPI ID: $upi")
                        },
                        onSelectAction = { nextStatus ->
                            pendingLegacyAction = PendingLegacyWithdrawalAction(wd, nextStatus)
                        }
                    )
                }
            }
        }
    }

    rejectCandidate?.let { req ->
        AdminRejectPayoutDialog(
            request = req,
            busy = busy,
            onDismiss = { rejectCandidate = null },
            onConfirm = { note ->
                onRejectPayout(req, note)
                rejectCandidate = null
            }
        )
    }

    pendingLegacyAction?.let { action ->
        AdminWithdrawalActionDialog(
            action = action,
            busy = busy,
            onDismiss = { pendingLegacyAction = null },
            onConfirm = { note, paymentRef ->
                onUpdateWithdrawalStatus(action.request, action.nextStatus, note, paymentRef)
                pendingLegacyAction = null
            }
        )
    }
}

@Composable
private fun AdminRejectPayoutDialog(
    request: PayoutRequest,
    busy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (note: String) -> Unit
) {
    var note by remember(request.id) {
        mutableStateOf("Payout rejected — ${"%,d".format(request.coins)} coins refunded to your wallet")
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        title = {
            Text(
                text = "Reject & Refund ${request.tier}",
                color = DeepBlack,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Rejecting this ${if (request.type == "UPI") "UPI Cash" else "Redeem Code"} request will automatically restore ${"%,d".format(request.coins)} coins to ${request.userName}'s available balance.",
                    style = MaterialTheme.typography.bodySmall,
                    color = DarkGrey
                )
                GlassTextField(
                    value = note,
                    onValueChange = { note = it.take(300) },
                    label = "Rejection Reason / Note",
                    singleLine = false,
                    maxLines = 3,
                    testTagName = "admin_reject_payout_note_input"
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy,
                onClick = { onConfirm(note.trim()) },
                modifier = Modifier.testTag("admin_reject_payout_confirm")
            ) {
                Text("Reject & Refund", color = ElectricBlue, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = DarkGrey)
            }
        }
    )
}

@Composable
private fun LegacyWithdrawalAdminCard(
    wd: WithdrawalRequest,
    busy: Boolean,
    onCopyUpi: (String) -> Unit,
    onSelectAction: (String) -> Unit
) {
    val createdStr = remember(wd.createdAt) {
        wd.createdAt?.let {
            SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.US).format(it.toDate())
        } ?: "Just now"
    }
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_wd_card_${wd.id}"),
        accentGlow = when (wd.status) {
            "PENDING", "APPROVED", "PROCESSING", "PAID" -> ElectricBlue
            else -> BorderGrey
        }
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
                        text = wd.upiId,
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = DeepBlack
                    )
                    IconButton(onClick = { onCopyUpi(wd.upiId) }) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Copy UPI ID",
                            tint = ElectricBlue,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                GlassStatusPill(label = wd.status, statusType = wd.status)
            }

            Text(
                text = "${wd.userName} (${wd.userEmail}) • ${wd.amountCoins} COINS • $createdStr",
                style = MaterialTheme.typography.bodySmall,
                color = DarkGrey
            )

            when (wd.status) {
                "PENDING" -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassPrimaryButton(
                            text = "Approve",
                            icon = Icons.Rounded.Check,
                            enabled = !busy,
                            testTagName = "admin_approve_wd_${wd.id}",
                            onClick = { onSelectAction("APPROVED") },
                            modifier = Modifier.weight(1f)
                        )
                        GlassSecondaryButton(
                            text = "Reject & Refund",
                            icon = Icons.Rounded.Close,
                            accentColor = DeepBlack,
                            enabled = !busy,
                            testTagName = "admin_reject_wd_${wd.id}",
                            onClick = { onSelectAction("REJECTED") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                "APPROVED", "PROCESSING" -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (wd.status == "APPROVED") {
                            GlassSecondaryButton(
                                text = "Processing",
                                icon = Icons.Rounded.Sync,
                                accentColor = ElectricBlue,
                                enabled = !busy,
                                testTagName = "admin_processing_wd_${wd.id}",
                                onClick = { onSelectAction("PROCESSING") },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        GlassPrimaryButton(
                            text = "Mark Paid",
                            icon = Icons.Rounded.Paid,
                            enabled = !busy,
                            testTagName = "admin_paid_wd_${wd.id}",
                            onClick = { onSelectAction("PAID") },
                            modifier = Modifier.weight(1f)
                        )
                        GlassSecondaryButton(
                            text = "Reject",
                            icon = Icons.Rounded.Close,
                            accentColor = DeepBlack,
                            enabled = !busy,
                            testTagName = "admin_reject_proc_wd_${wd.id}",
                            onClick = { onSelectAction("REJECTED") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminWithdrawalActionDialog(
    action: PendingLegacyWithdrawalAction,
    busy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (note: String, paymentRef: String?) -> Unit
) {
    val isPaidAction = action.nextStatus == "PAID"
    var note by remember(action) {
        mutableStateOf(
            when (action.nextStatus) {
                "APPROVED" -> "Approved — queued for UPI transfer"
                "PROCESSING" -> "UPI payout initiated"
                "PAID" -> "UPI payout completed and verified"
                else -> "Request rejected — reserved coins refunded"
            }
        )
    }
    var utrRef by remember(action) { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        title = {
            Text(
                text = when (action.nextStatus) {
                    "APPROVED" -> "Approve UPI Withdrawal"
                    "PROCESSING" -> "Mark as Processing"
                    "PAID" -> "Confirm UPI Payment (Mark Paid)"
                    else -> "Reject & Refund Withdrawal"
                },
                color = DeepBlack,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(SoftWhite)
                        .border(1.dp, BorderGrey, RoundedCornerShape(10.dp))
                        .padding(10.dp)
                ) {
                    Column {
                        Text(
                            text = "${action.request.userName} • ${action.request.amountCoins} COINS",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = ElectricBlue
                        )
                        Text(
                            text = "UPI: ${action.request.upiId}",
                            fontFamily = MonoFontFamily,
                            fontSize = 12.sp,
                            color = DeepBlack
                        )
                    }
                }

                if (isPaidAction) {
                    GlassTextField(
                        value = utrRef,
                        onValueChange = { utrRef = it.trim().take(64) },
                        label = "Verified UPI UTR / Reference ID *",
                        placeholder = "e.g. 434512345678",
                        testTagName = "admin_wd_utr_input"
                    )
                }

                GlassTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = "Admin Note",
                    singleLine = false,
                    maxLines = 3,
                    testTagName = "admin_wd_note_input"
                )
            }
        },
        confirmButton = {
            val canConfirm = !busy && (!isPaidAction || utrRef.trim().length >= 4)
            TextButton(
                enabled = canConfirm,
                onClick = {
                    onConfirm(note.trim(), if (isPaidAction) utrRef.trim() else null)
                },
                modifier = Modifier.testTag("admin_wd_confirm_button")
            ) {
                Text(
                    text = when (action.nextStatus) {
                        "PAID" -> "Confirm Paid"
                        "REJECTED" -> "Reject & Refund"
                        else -> "Confirm"
                    },
                    color = ElectricBlue,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = DarkGrey)
            }
        }
    )
}

@Composable
private fun PayoutKpiBox(
    label: String,
    value: String,
    accent: Color,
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
                fontSize = 18.sp,
                color = accent
            )
        }
    }
}
