package com.chiezy.filemanager.data.ads

import android.app.Activity
import android.content.Context
import com.chiezy.filemanager.util.AppLogger
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object RewardedAdManager {
    // Official Google Sample / Test Rewarded Ad Unit ID
    const val TEST_REWARDED_AD_UNIT_ID = "ca-app-pub-3940256099942544/5224354917"

    @Volatile
    private var rewardedAd: RewardedAd? = null

    private val _isAdReady = MutableStateFlow(false)
    val isAdReady: StateFlow<Boolean> = _isAdReady.asStateFlow()

    private val _isAdLoading = MutableStateFlow(false)
    val isAdLoading: StateFlow<Boolean> = _isAdLoading.asStateFlow()

    fun preloadRewardedAd(context: Context, isProUser: Boolean) {
        if (isProUser) {
            rewardedAd = null
            _isAdReady.value = false
            _isAdLoading.value = false
            return
        }

        if (rewardedAd != null || _isAdLoading.value) {
            return
        }

        _isAdLoading.value = true
        val adRequest = AdRequest.Builder().build()

        RewardedAd.load(
            context.applicationContext,
            TEST_REWARDED_AD_UNIT_ID,
            adRequest,
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    rewardedAd = ad
                    _isAdReady.value = true
                    _isAdLoading.value = false
                    AppLogger.d("RewardedAdManager", "Rewarded ad preloaded successfully")
                }

                override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                    rewardedAd = null
                    _isAdReady.value = false
                    _isAdLoading.value = false
                    AppLogger.w("RewardedAdManager", "Failed to load rewarded ad: ${loadAdError.message}")
                }
            }
        )
    }

    fun showRewardedAd(
        activity: Activity,
        isProUser: Boolean,
        onUserEarnedReward: () -> Unit,
        onAdDismissed: () -> Unit = {}
    ) {
        if (isProUser) {
            onUserEarnedReward()
            return
        }

        val currentAd = rewardedAd
        if (currentAd == null) {
            AppLogger.w("RewardedAdManager", "Rewarded ad presented when not cached")
            preloadRewardedAd(activity.applicationContext, isProUser = false)
            onAdDismissed()
            return
        }

        var rewardEarned = false

        currentAd.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                rewardedAd = null
                _isAdReady.value = false
                _isAdLoading.value = false
                AppLogger.d("RewardedAdManager", "Rewarded ad dismissed")
                onAdDismissed()
                preloadRewardedAd(activity.applicationContext, isProUser = false)
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                rewardedAd = null
                _isAdReady.value = false
                _isAdLoading.value = false
                AppLogger.w("RewardedAdManager", "Failed to show rewarded ad: ${adError.message}")
                onAdDismissed()
                preloadRewardedAd(activity.applicationContext, isProUser = false)
            }

            override fun onAdShowedFullScreenContent() {
                _isAdReady.value = false
                AppLogger.d("RewardedAdManager", "Rewarded ad presented")
            }
        }

        currentAd.show(activity) { _ ->
            rewardEarned = true
            AppLogger.d("RewardedAdManager", "User earned reward from ad")
            onUserEarnedReward()
        }
    }

    fun clear() {
        rewardedAd = null
        _isAdReady.value = false
        _isAdLoading.value = false
    }
}
