package com.example.ui.components

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BorderGrey
import com.example.ui.theme.DeepBlack
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.MaxTaskTheme
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.SkyBlueSoft
import com.example.ui.theme.TelegramBlue

/**
 * Ultra-fast zero-lag Telegram-inspired OLED Dark / Crisp Light canvas background.
 * Uses a single static GPU drawBehind pass with subtle electric-blue ambient glow
 * instead of continuous per-frame animations for rock-solid 120fps scrolling.
 */
@Composable
fun GlassWaterBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = MaxTaskTheme.colors
    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(colors.canvasTop, colors.canvasBottom)
                    )
                )
                val w = size.width
                val h = size.height
                if (w > 1f && h > 1f) {
                    val topGlowCenter = Offset(w * 0.85f, h * 0.08f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                colors.accent.copy(alpha = if (colors.isDark) 0.11f else 0.08f),
                                Color.Transparent
                            ),
                            center = topGlowCenter,
                            radius = w * 0.65f
                        ),
                        center = topGlowCenter,
                        radius = w * 0.65f
                    )
                    val lowerGlowCenter = Offset(w * 0.12f, h * 0.78f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                colors.accentSecondary.copy(alpha = if (colors.isDark) 0.07f else 0.05f),
                                Color.Transparent
                            ),
                            center = lowerGlowCenter,
                            radius = w * 0.55f
                        ),
                        center = lowerGlowCenter,
                        radius = w * 0.55f
                    )
                }
            },
        content = content
    )
}

/**
 * Hardware-accelerated Telegram-style elevated surface card with crisp 1.dp BorderStroke
 * and zero heavy software shadows for 120fps list scrolling.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    elevated: Boolean = false,
    accentGlow: Color = BorderGrey,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = MaxTaskTheme.colors
    val shape = RoundedCornerShape(cornerRadius)
    val isBlueAccent = accentGlow == ElectricBlue || accentGlow == TelegramBlue ||
        accentGlow == RoyalBlue || accentGlow == SkyBlueSoft
    val isAlertAccent = accentGlow == DeepBlack && !colors.isDark ||
        accentGlow == colors.statusNegativeFg
    val borderColor = when {
        isBlueAccent -> colors.accentBorder
        isAlertAccent -> colors.statusNegativeFg.copy(alpha = 0.55f)
        elevated -> colors.borderStrong
        else -> colors.border
    }
    val containerColor = if (elevated) colors.cardElevated else colors.cardSurface

    if (onClick != null) {
        Surface(
            onClick = onClick,
            shape = shape,
            color = containerColor,
            border = BorderStroke(1.dp, borderColor),
            modifier = modifier.graphicsLayer {
                this.shape = shape
                clip = true
            }
        ) {
            Box(modifier = Modifier.padding(contentPadding), content = content)
        }
    } else {
        Surface(
            shape = shape,
            color = containerColor,
            border = BorderStroke(1.dp, borderColor),
            modifier = modifier.graphicsLayer {
                this.shape = shape
                clip = true
            }
        ) {
            Box(modifier = Modifier.padding(contentPadding), content = content)
        }
    }
}

/**
 * Telegram-inspired primary pill/rounded button with electric blue -> royal blue gradient
 * and hardware-accelerated compositing (no heavy drop shadows).
 */
@Composable
fun GlassPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    icon: ImageVector? = null,
    testTagName: String = "glass_primary_button",
    gradientColors: List<Color> = listOf(TelegramBlue, RoyalBlue),
    pillShape: Boolean = false
) {
    val colors = MaxTaskTheme.colors
    val shape = if (pillShape) RoundedCornerShape(50) else RoundedCornerShape(14.dp)
    val isInteractive = enabled && !loading
    Button(
        onClick = onClick,
        enabled = isInteractive,
        shape = shape,
        contentPadding = PaddingValues(0.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            disabledContainerColor = Color.Transparent,
            contentColor = PureWhite,
            disabledContentColor = colors.textMuted
        ),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(50.dp)
            .graphicsLayer {
                this.shape = shape
                clip = true
            }
            .testTag(testTagName)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    brush = Brush.horizontalGradient(
                        colors = if (isInteractive) {
                            gradientColors
                        } else {
                            listOf(colors.subtleSurface, colors.border)
                        }
                    ),
                    shape = shape
                )
                .border(
                    width = 1.dp,
                    color = if (isInteractive) SkyBlueSoft.copy(alpha = 0.35f) else colors.border,
                    shape = shape
                )
                .padding(horizontal = 18.dp),
            contentAlignment = Alignment.Center
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = PureWhite,
                    strokeWidth = 2.4.dp
                )
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    if (icon != null) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (isInteractive) PureWhite else colors.textMuted,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        text = text,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = if (isInteractive) PureWhite else colors.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun GlassSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    accentColor: Color = TelegramBlue,
    testTagName: String = "glass_secondary_button"
) {
    val colors = MaxTaskTheme.colors
    val shape = RoundedCornerShape(14.dp)
    val isNeutralAccent = accentColor == DeepBlack || accentColor == colors.textPrimary
    val containerFill = if (isNeutralAccent) colors.subtleSurface else colors.accentTint
    val borderStrokeColor = if (isNeutralAccent) colors.borderStrong else colors.accentBorder
    val fgColor = when {
        !enabled -> colors.textMuted
        isNeutralAccent -> colors.textPrimary
        else -> accentColor
    }

    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = shape,
        color = containerFill,
        border = BorderStroke(1.dp, borderStrokeColor),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(48.dp)
            .testTag(testTagName)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = fgColor,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = fgColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Telegram-style pill search bar (`RoundedCornerShape(50)`) for instant filtering on
 * TasksScreen and WalletScreen.
 */
@Composable
fun TelegramSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    testTagName: String = "telegram_search_bar"
) {
    val colors = MaxTaskTheme.colors
    val shape = RoundedCornerShape(50)
    Surface(
        shape = shape,
        color = colors.inputSurface,
        border = BorderStroke(1.dp, colors.border),
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag(testTagName)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = "Search",
                tint = colors.textSecondary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        color = colors.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Normal
                    ),
                    cursorBrush = SolidColor(colors.accent),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear search",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun GlassStatusPill(
    label: String,
    statusType: String,
    modifier: Modifier = Modifier
) {
    val colors = MaxTaskTheme.colors
    val (fg, bg, border) = when (statusType.uppercase()) {
        "APPROVED", "CREDITED", "VERIFIED", "PAID", "COMPLETED", "CREDIT" ->
            Triple(colors.statusPositiveFg, colors.statusPositiveBg, colors.statusPositiveFg.copy(alpha = 0.35f))
        "ACTIVE", "DAILY", "SOCIAL", "PROCESSING" ->
            Triple(colors.accent, colors.accentTint, colors.accentBorder)
        "REJECTED", "BLOCKED", "DEBIT", "DISABLED", "EXPIRED", "DEPLETED" ->
            Triple(colors.statusNegativeFg, colors.statusNegativeBg, colors.statusNegativeFg.copy(alpha = 0.35f))
        "PENDING", "PENDING_VERIFICATION", "FEATURED", "SPECIAL" ->
            Triple(colors.statusWarningFg, colors.statusWarningBg, colors.statusWarningFg.copy(alpha = 0.35f))
        else ->
            Triple(colors.accent, colors.accentTint, colors.accentBorder)
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = fg,
            maxLines = 1
        )
    }
}

@Composable
fun GlassTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    singleLine: Boolean = true,
    maxLines: Int = 1,
    testTagName: String = "glass_text_field"
) {
    val colors = MaxTaskTheme.colors
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, color = colors.textSecondary) },
        placeholder = if (placeholder.isNotBlank()) {
            { Text(placeholder, color = colors.textMuted) }
        } else null,
        singleLine = singleLine,
        maxLines = maxLines,
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = colors.accent,
            unfocusedBorderColor = colors.borderStrong,
            focusedContainerColor = colors.inputSurface,
            unfocusedContainerColor = colors.inputSurface,
            focusedTextColor = colors.textPrimary,
            unfocusedTextColor = colors.textPrimary,
            focusedLabelColor = colors.accent,
            unfocusedLabelColor = colors.textSecondary,
            cursorColor = colors.accent
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTagName)
    )
}

@Composable
fun GlassSectionHeader(
    title: String,
    subtitle: String? = null,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = MaxTaskTheme.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = colors.textPrimary
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
        }
        if (actionLabel != null && onActionClick != null) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = colors.accent,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onActionClick)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
fun GlassEmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier
) {
    val colors = MaxTaskTheme.colors
    GlassCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(colors.accentTint)
                    .border(1.dp, colors.accentBorder, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = colors.accent,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = colors.textPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun GlassLoadingView(
    label: String = "Syncing Max Task Cloud...",
    modifier: Modifier = Modifier
) {
    val colors = MaxTaskTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator(
            color = colors.accent,
            trackColor = colors.subtleSurface,
            strokeWidth = 3.dp,
            modifier = Modifier.size(38.dp)
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary
        )
    }
}

/**
 * Smooth 120fps tabular coin counter using AnimatedContent number roll.
 */
@Composable
fun CoinValueText(
    coins: Long,
    modifier: Modifier = Modifier,
    prefix: String = "",
    suffix: String = " COINS",
    fontSizeSp: Int = 28,
    color: Color = Color.Unspecified
) {
    val resolvedColor = if (color == Color.Unspecified) MaxTaskTheme.colors.textPrimary else color
    AnimatedContent(
        targetState = coins,
        transitionSpec = {
            val slideIn = slideInVertically(
                animationSpec = tween(180, easing = FastOutSlowInEasing)
            ) { height -> if (targetState >= initialState) height / 2 else -height / 2 } +
                fadeIn(animationSpec = tween(160))
            val slideOut = slideOutVertically(
                animationSpec = tween(180, easing = FastOutSlowInEasing)
            ) { height -> if (targetState >= initialState) -height / 2 else height / 2 } +
                fadeOut(animationSpec = tween(140))
            slideIn togetherWith slideOut
        },
        label = "coin_balance_roll",
        modifier = modifier
    ) { animatedCoins ->
        Text(
            text = "$prefix${"%,d".format(animatedCoins)}$suffix",
            fontFamily = MonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = fontSizeSp.sp,
            color = resolvedColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun OfflineStatusBanner(isOnline: Boolean, modifier: Modifier = Modifier) {
    val colors = MaxTaskTheme.colors
    if (!isOnline) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(colors.statusNegativeBg)
                .border(1.dp, colors.statusNegativeFg.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.WifiOff,
                contentDescription = "Offline",
                tint = colors.statusNegativeFg,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = "Offline — check internet connection to sync rewards",
                style = MaterialTheme.typography.labelMedium,
                color = colors.textPrimary
            )
        }
    }
}

/**
 * Observes live Android network connectivity state cleanly via ConnectivityManager.
 */
@Composable
fun rememberIsOnline(): State<Boolean> {
    val context = LocalContext.current
    val isOnlineState = remember { mutableStateOf(checkCurrentOnline(context)) }
    DisposableEffect(context) {
        val cm = runCatching {
            context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        }.getOrNull()
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                isOnlineState.value = true
            }

            override fun onLost(network: Network) {
                isOnlineState.value = checkCurrentOnline(context)
            }
        }
        if (cm != null) {
            try {
                val request = NetworkRequest.Builder()
                    .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    .build()
                cm.registerNetworkCallback(request, callback)
            } catch (_: Throwable) {
                isOnlineState.value = true
            }
        } else {
            isOnlineState.value = true
        }
        onDispose {
            if (cm != null) {
                try {
                    cm.unregisterNetworkCallback(callback)
                } catch (_: Throwable) {
                    // ignore
                }
            }
        }
    }
    return isOnlineState
}

private fun checkCurrentOnline(context: Context): Boolean {
    return try {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val active = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(active) ?: return false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    } catch (_: Throwable) {
        true
    }
}

@Immutable
data class NavItem(
    val id: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val badgeCount: Int = 0
)

/**
 * Exact Telegram-style floating translucent pill navigation bar (`RoundedCornerShape(50)`),
 * subtle border, compact icons + clean labels, `#2AABEE` active pill highlight, and
 * mandatory `navigationBarsPadding()` to prevent bottom clipping on any Android device.
 */
@Composable
fun GlassBottomNavigationBar(
    items: List<NavItem>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaxTaskTheme.colors
    val pillShape = RoundedCornerShape(50)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = pillShape,
            color = colors.pillBarBg,
            border = BorderStroke(1.dp, colors.pillBarBorder),
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    shape = pillShape
                    clip = true
                }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEach { item ->
                    val selected = item.id == selectedId
                    val itemPillShape = RoundedCornerShape(50)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(itemPillShape)
                            .background(if (selected) colors.accentTint else Color.Transparent)
                            .clickable { onSelect(item.id) }
                            .padding(vertical = 6.dp, horizontal = 4.dp)
                            .testTag("nav_tab_${item.id}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                            contentDescription = item.label,
                            tint = if (selected) colors.accent else colors.textSecondary,
                            modifier = Modifier.size(21.dp)
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (selected) colors.accent else colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
