package com.chiezy.filemanager.data.ads

import android.app.Activity
import android.content.Context
import com.chiezy.filemanager.util.AppLogger
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.appopen.AppOpenAd
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Date

/**
 * Manages Google AdMob App Open Ads (#2 Highest eCPM format: $10 - $25+ eCPM).
 * Displays full-screen ads when free users bring the app to foreground.
 */
object AppOpenAdManager {
    // Official Google Sample / Test App Open Ad Unit ID
    const val TEST_APP_OPEN_AD_UNIT_ID = "ca-app-pub-3940256099942544/9257395921"

    @Volatile
    private var appOpenAd: AppOpenAd? = null

    @Volatile
    private var loadTimeMs: Long = 0L

    @Volatile
    private var isShowingAd = false

    private val _isAdReady = MutableStateFlow(false)
    val isAdReady: StateFlow<Boolean> = _isAdReady.asStateFlow()

    private val _isAdLoading = MutableStateFlow(false)
    val isAdLoading: StateFlow<Boolean> = _isAdLoading.asStateFlow()

    private fun isAdExpired(): Boolean {
        // App Open ads expire after 4 hours
        val dateDifference = Date().time - loadTimeMs
        val numMilliSecondsIn4Hours: Long = 3600000 * 4
        return dateDifference > numMilliSecondsIn4Hours
    }

    fun preloadAppOpenAd(context: Context, isProUser: Boolean) {
        if (isProUser) {
            appOpenAd = null
            _isAdReady.value = false
            _isAdLoading.value = false
            return
        }

        if (appOpenAd != null && !isAdExpired()) {
            return
        }

        if (_isAdLoading.value) {
            return
        }

        _isAdLoading.value = true
        val adRequest = AdRequest.Builder().build()

        AppOpenAd.load(
            context.applicationContext,
            TEST_APP_OPEN_AD_UNIT_ID,
            adRequest,
            object : AppOpenAd.AppOpenAdLoadCallback() {
                override fun onAdLoaded(ad: AppOpenAd) {
                    appOpenAd = ad
                    loadTimeMs = Date().time
                    _isAdReady.value = true
                    _isAdLoading.value = false
                    AppLogger.d("AppOpenAdManager", "App Open Ad loaded successfully")
                }

                override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                    appOpenAd = null
                    _isAdReady.value = false
                    _isAdLoading.value = false
                    AppLogger.w("AppOpenAdManager", "Failed to load App Open Ad: ${loadAdError.message}")
                }
            }
        )
    }

    fun showAppOpenAdIfAvailable(activity: Activity, isProUser: Boolean, onDismissed: () -> Unit = {}) {
        if (isProUser || isShowingAd) {
            onDismissed()
            return
        }

        val currentAd = appOpenAd
        if (currentAd == null || isAdExpired()) {
            preloadAppOpenAd(activity.applicationContext, isProUser = false)
            onDismissed()
            return
        }

        currentAd.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                appOpenAd = null
                isShowingAd = false
                _isAdReady.value = false
                _isAdLoading.value = false
                AppLogger.d("AppOpenAdManager", "App Open Ad dismissed")
                onDismissed()
                preloadAppOpenAd(activity.applicationContext, isProUser = false)
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                appOpenAd = null
                isShowingAd = false
                _isAdReady.value = false
                _isAdLoading.value = false
                AppLogger.w("AppOpenAdManager", "Failed to show App Open Ad: ${adError.message}")
                onDismissed()
                preloadAppOpenAd(activity.applicationContext, isProUser = false)
            }

            override fun onAdShowedFullScreenContent() {
                isShowingAd = true
                _isAdReady.value = false
                AppLogger.d("AppOpenAdManager", "App Open Ad showed")
            }
        }

        isShowingAd = true
        currentAd.show(activity)
    }

    fun clear() {
        appOpenAd = null
        isShowingAd = false
        _isAdReady.value = false
        _isAdLoading.value = false
    }
}
