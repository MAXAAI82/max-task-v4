package com.example.ui.components

import android.app.Activity
import android.util.Log
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.model.DEFAULT_UNITY_BANNER_PLACEMENT_ID
import com.example.data.model.DEFAULT_UNITY_GAME_ID
import com.unity3d.ads.IUnityAdsInitializationListener
import com.unity3d.ads.UnityAds
import com.unity3d.services.banners.BannerErrorInfo
import com.unity3d.services.banners.BannerView
import com.unity3d.services.banners.UnityBannerSize

private const val TAG_UNITY_BANNER = "UnityBannerAdView"

/**
 * Reusable Unity Ads Banner composable (`BP_Banner_Android`).
 * Controlled via Firestore `app_settings.enableUnityBanner` (default false) so UI remains
 * clean unless explicitly enabled by an administrator.
 */
@Composable
fun UnityBannerAdView(
    enabled: Boolean,
    placementId: String = DEFAULT_UNITY_BANNER_PLACEMENT_ID,
    gameId: String = DEFAULT_UNITY_GAME_ID,
    testMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    if (!enabled) return

    val context = LocalContext.current
    val activity = context as? Activity ?: return
    val resolvedPlacement = placementId.trim().ifBlank { DEFAULT_UNITY_BANNER_PLACEMENT_ID }
    val resolvedGameId = gameId.trim().ifBlank { DEFAULT_UNITY_GAME_ID }
    if (resolvedPlacement.isBlank() || resolvedGameId.isBlank()) return

    var bannerReady by remember(resolvedPlacement, resolvedGameId, testMode) {
        mutableStateOf(false)
    }

    val bannerView = remember(activity, resolvedPlacement, resolvedGameId, testMode) {
        BannerView(activity, resolvedPlacement, UnityBannerSize(320, 50))
    }

    DisposableEffect(bannerView, resolvedGameId, testMode) {
        var isDisposed = false
        bannerView.listener = object : BannerView.IListener {
            override fun onBannerLoaded(bannerAdView: BannerView?) {
                if (isDisposed) return
                Log.d(TAG_UNITY_BANNER, "Unity banner loaded: $resolvedPlacement")
                bannerReady = true
            }

            override fun onBannerFailedToLoad(bannerAdView: BannerView?, errorInfo: BannerErrorInfo?) {
                if (isDisposed) return
                Log.w(
                    TAG_UNITY_BANNER,
                    "Unity banner failed (${errorInfo?.errorCode}): ${errorInfo?.errorMessage}"
                )
                bannerReady = false
            }

            override fun onBannerClick(bannerAdView: BannerView?) {
                Log.d(TAG_UNITY_BANNER, "Unity banner clicked: $resolvedPlacement")
            }

            override fun onBannerShown(bannerAdView: BannerView?) {
                Log.d(TAG_UNITY_BANNER, "Unity banner shown: $resolvedPlacement")
            }

            @Deprecated("Deprecated in Unity Ads SDK")
            override fun onBannerLeftApplication(bannerAdView: BannerView?) = Unit
        }

        if (UnityAds.isInitialized) {
            bannerView.load()
        } else {
            runCatching {
                UnityAds.initialize(
                    activity.applicationContext,
                    resolvedGameId,
                    testMode,
                    object : IUnityAdsInitializationListener {
                        override fun onInitializationComplete() {
                            if (!isDisposed && UnityAds.isInitialized) {
                                activity.runOnUiThread {
                                    if (!isDisposed && UnityAds.isInitialized) {
                                        bannerView.load()
                                    }
                                }
                            }
                        }

                        override fun onInitializationFailed(
                            error: UnityAds.UnityAdsInitializationError,
                            message: String
                        ) {
                            Log.w(TAG_UNITY_BANNER, "Unity init failed for banner ($error): $message")
                        }
                    }
                )
            }
        }

        onDispose {
            isDisposed = true
            runCatching { bannerView.destroy() }
        }
    }

    AnimatedVisibility(visible = bannerReady) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
                .testTag("unity_banner_ad_view"),
            contentAlignment = Alignment.Center
        ) {
            AndroidView(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                factory = { ctx ->
                    FrameLayout(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        )
                    }
                },
                update = { container ->
                    (bannerView.parent as? ViewGroup)?.let { oldParent ->
                        if (oldParent !== container) {
                            oldParent.removeView(bannerView)
                        }
                    }
                    if (bannerView.parent !== container) {
                        val lp = FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.WRAP_CONTENT,
                            FrameLayout.LayoutParams.WRAP_CONTENT,
                            android.view.Gravity.CENTER
                        )
                        container.addView(bannerView, lp)
                    }
                }
            )
        }
    }
}
