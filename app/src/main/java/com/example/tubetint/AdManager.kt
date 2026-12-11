package com.example.tubetint

import android.app.Activity
import android.app.Application
import android.content.Context
import android.util.Log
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
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform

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

    private var started = false

    /** True while the unit IDs above are Google's sample IDs (test ads, no real user data involved). */
    private val usingTestIds: Boolean get() = BANNER_ID.startsWith("ca-app-pub-3940256099942544/")

    /**
     * Call from MainActivity at launch. Shows the consent form where the law requires it
     * (EEA / UK etc.), and only then starts the ads SDK. [onAdsAllowed] runs once ads may be requested.
     */
    fun gatherConsentAndStart(activity: Activity, onAdsAllowed: () -> Unit) {
        if (!ADS_ENABLED) return
        if (started) {
            onAdsAllowed()
            return
        }
        val app = activity.application
        if (usingTestIds) {
            // The consent service needs a real AdMob App ID + consent message, so it cannot run with
            // Google's sample IDs. Test ads need no consent: start straight away.
            start(app, onAdsAllowed)
            return
        }
        val info = UserMessagingPlatform.getConsentInformation(activity)
        val params = ConsentRequestParameters.Builder().build()
        info.requestConsentInfoUpdate(
            activity, params,
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { _ ->
                    if (info.canRequestAds()) start(app, onAdsAllowed)
                }
            },
            { error ->
                Log.w("AdManager", "Consent info update failed: " + error)
                if (info.canRequestAds()) start(app, onAdsAllowed)
            }
        )
        // Returning users who already gave consent can start right away.
        if (info.canRequestAds()) start(app, onAdsAllowed)
    }

    private fun start(app: Application, onAdsAllowed: () -> Unit) {
        if (started) return
        started = true
        MobileAds.initialize(app) {
            loadInterstitial(app)
            loadRewarded(app)
        }
        onAdsAllowed()
    }

    /** True in regions where the user must be able to change their ad-privacy choice. */
    fun privacyOptionsRequired(activity: Activity): Boolean {
        if (!ADS_ENABLED) return false
        val info = UserMessagingPlatform.getConsentInformation(activity)
        return info.privacyOptionsRequirementStatus ==
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
    }

    fun showPrivacyOptions(activity: Activity) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { _ -> }
    }

    // ---- Banner -----------------------------------------------------------
    fun attachBanner(activity: Activity, container: FrameLayout): AdView? {
        if (!ADS_ENABLED || !started) return null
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
        if (!started) return
        InterstitialAd.load(
            context, INTERSTITIAL_ID, AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) { interstitial = ad }
                override fun onAdFailedToLoad(error: LoadAdError) {
                    Log.w("AdManager", "Interstitial failed to load: " + error)
                    interstitial = null
                }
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
        if (!started) return
        RewardedAd.load(
            context, REWARDED_ID, AdRequest.Builder().build(),
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) { rewarded = ad }
                override fun onAdFailedToLoad(error: LoadAdError) {
                    Log.w("AdManager", "Rewarded failed to load: " + error)
                    rewarded = null
                }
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
