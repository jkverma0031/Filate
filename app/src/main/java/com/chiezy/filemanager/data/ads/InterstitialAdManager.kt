package com.chiezy.filemanager.data.ads

import android.app.Activity
import android.content.Context
import com.chiezy.filemanager.util.AppLogger
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Manages Google AdMob Interstitial Ads (#3 Highest eCPM format: $8 - $20+ eCPM).
 * Displays full-screen ads during natural transition breaks (e.g., exiting a tool screen or completing a task).
 */
object InterstitialAdManager {
    // Official Google Sample / Test Interstitial Ad Unit ID
    const val TEST_INTERSTITIAL_AD_UNIT_ID = "ca-app-pub-3940256099942544/1033173712"

    @Volatile
    private var interstitialAd: InterstitialAd? = null

    private val _isAdReady = MutableStateFlow(false)
    val isAdReady: StateFlow<Boolean> = _isAdReady.asStateFlow()

    private val _isAdLoading = MutableStateFlow(false)
    val isAdLoading: StateFlow<Boolean> = _isAdLoading.asStateFlow()

    fun preloadInterstitialAd(context: Context, isProUser: Boolean) {
        if (isProUser) {
            interstitialAd = null
            _isAdReady.value = false
            _isAdLoading.value = false
            return
        }

        if (interstitialAd != null || _isAdLoading.value) {
            return
        }

        _isAdLoading.value = true
        val adRequest = AdRequest.Builder().build()

        InterstitialAd.load(
            context.applicationContext,
            TEST_INTERSTITIAL_AD_UNIT_ID,
            adRequest,
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    interstitialAd = ad
                    _isAdReady.value = true
                    _isAdLoading.value = false
                    AppLogger.d("InterstitialAdManager", "Interstitial ad preloaded successfully")
                }

                override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                    interstitialAd = null
                    _isAdReady.value = false
                    _isAdLoading.value = false
                    AppLogger.w("InterstitialAdManager", "Failed to load interstitial ad: ${loadAdError.message}")
                }
            }
        )
    }

    fun showInterstitialAd(
        activity: Activity,
        isProUser: Boolean,
        onAdDismissed: () -> Unit = {}
    ) {
        if (isProUser) {
            onAdDismissed()
            return
        }

        val currentAd = interstitialAd
        if (currentAd == null) {
            preloadInterstitialAd(activity.applicationContext, isProUser = false)
            onAdDismissed()
            return
        }

        currentAd.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                interstitialAd = null
                _isAdReady.value = false
                _isAdLoading.value = false
                AppLogger.d("InterstitialAdManager", "Interstitial ad dismissed")
                onAdDismissed()
                preloadInterstitialAd(activity.applicationContext, isProUser = false)
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                interstitialAd = null
                _isAdReady.value = false
                _isAdLoading.value = false
                AppLogger.w("InterstitialAdManager", "Failed to show interstitial ad: ${adError.message}")
                onAdDismissed()
                preloadInterstitialAd(activity.applicationContext, isProUser = false)
            }

            override fun onAdShowedFullScreenContent() {
                _isAdReady.value = false
                AppLogger.d("InterstitialAdManager", "Interstitial ad showed")
            }
        }

        currentAd.show(activity)
    }

    fun clear() {
        interstitialAd = null
        _isAdReady.value = false
        _isAdLoading.value = false
    }
}
