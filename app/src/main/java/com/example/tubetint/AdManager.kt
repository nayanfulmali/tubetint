package com.example.tubetint

import android.app.Activity
import android.app.Application
import android.content.Context
import android.widget.FrameLayout
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback

/**
 * AdMob wrapper. All IDs below are Google's official TEST IDs.
 * Before release: swap them for your real unit IDs (and the App ID in AndroidManifest.xml).
 * Never click your own real ads.
 */
object AdManager {
    const val ADS_ENABLED = true

    // TEST IDs (Google sample units)
    const val BANNER_ID = "ca-app-pub-3940256099942544/6300978111"
    const val INTERSTITIAL_ID = "ca-app-pub-3940256099942544/1033173712"
    const val REWARDED_ID = "ca-app-pub-3940256099942544/5224354917"

    private var interstitial: InterstitialAd? = null
    private var rewarded: RewardedAd? = null

    fun init(app: Application) {
        if (!ADS_ENABLED) return
        MobileAds.initialize(app) {
            loadInterstitial(app)
            loadRewarded(app)
        }
    }

    // ---- Banner -----------------------------------------------------------
    fun attachBanner(activity: Activity, container: FrameLayout): AdView? {
        if (!ADS_ENABLED) return null
        val adView = AdView(activity)
        adView.setAdSize(AdSize.BANNER)
        adView.adUnitId = BANNER_ID
        container.removeAllViews()
        container.addView(adView)
        adView.loadAd(AdRequest.Builder().build())
        return adView
    }

    // ---- Interstitial -----------------------------------------------------
    private fun loadInterstitial(context: Context) {
        InterstitialAd.load(
            context, INTERSTITIAL_ID, AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) { interstitial = ad }
                override fun onAdFailedToLoad(error: LoadAdError) { interstitial = null }
            }
        )
    }

    /** Shows an interstitial if one is ready, then always calls [onDone]. */
    fun showInterstitial(activity: Activity, onDone: () -> Unit) {
        val ctx = activity.applicationContext
        val ad = interstitial
        if (!ADS_ENABLED || ad == null) {
            if (ADS_ENABLED) loadInterstitial(ctx)
            onDone()
            return
        }
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                interstitial = null
                loadInterstitial(ctx)
                onDone()
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                interstitial = null
                loadInterstitial(ctx)
                onDone()
            }
        }
        ad.show(activity)
    }

    // ---- Rewarded ---------------------------------------------------------
    private fun loadRewarded(context: Context) {
        RewardedAd.load(
            context, REWARDED_ID, AdRequest.Builder().build(),
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) { rewarded = ad }
                override fun onAdFailedToLoad(error: LoadAdError) { rewarded = null }
            }
        )
    }

    fun showRewarded(activity: Activity, onReward: () -> Unit, onUnavailable: () -> Unit) {
        val ctx = activity.applicationContext
        val ad = rewarded
        if (!ADS_ENABLED || ad == null) {
            if (ADS_ENABLED) loadRewarded(ctx)
            onUnavailable()
            return
        }
        var earned = false
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                rewarded = null
                loadRewarded(ctx)
                if (earned) onReward()
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                rewarded = null
                loadRewarded(ctx)
                onUnavailable()
            }
        }
        ad.show(activity) { earned = true }
    }
}
