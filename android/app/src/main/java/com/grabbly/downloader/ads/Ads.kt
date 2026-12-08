package com.grabbly.downloader.ads

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import com.google.android.libraries.ads.mobile.sdk.MobileAds
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.AdRequest
import com.google.android.libraries.ads.mobile.sdk.common.FullScreenContentError
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.initialization.InitializationConfig
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAd
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAdEventCallback
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import com.grabbly.downloader.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.lang.ref.WeakReference

/**
 * Google AdMob ads: a banner at the bottom of Home and Downloads (see [AdBanner]) and, now and then,
 * a full-screen ad after the user starts a download.
 *
 * Before any ad is requested, Google's consent message (UMP) runs: in the EEA, the UK and Switzerland it
 * asks the user once, and Settings offers "Ad privacy choices" to change the answer. The messages
 * themselves are set up in AdMob (Privacy & messaging).
 *
 * Everything here runs on the main thread; the ads SDK calls back on its own threads, so those
 * callbacks hop back with [main] first.
 */
object Ads {
    private const val TAG = "GrablyAds"

    /** Full-screen ads expire an hour after loading; reload a bit before that */
    private const val INTERSTITIAL_MAX_AGE = 55 * 60 * 1000L

    val enabled: Boolean = BuildConfig.ADS_ENABLED

    private val _ready = MutableStateFlow(false)

    /** True once the user's consent allows ads and the ads SDK has started: banners load from then on. */
    val ready: StateFlow<Boolean> = _ready.asStateFlow()

    private val _privacyOptionsRequired = MutableStateFlow(false)

    /** True where the law asks for a way to change the ad consent (Settings → Ad privacy choices). */
    val privacyOptionsRequired: StateFlow<Boolean> = _privacyOptionsRequired.asStateFlow()

    private val mainHandler = Handler(Looper.getMainLooper())
    private var consentActivity: WeakReference<Activity>? = null
    private var starting = false

    private val pacing = InterstitialPacing()
    private var interstitial: InterstitialAd? = null
    private var interstitialLoadedAt = 0L
    private var loadingInterstitial = false
    private var showingInterstitial = false

    /**
     * Asks Google's consent service whether consent is needed (every launch, as Google asks), shows the
     * consent message if it is, and starts the ads SDK once ads are allowed. Call from the activity's onCreate.
     */
    fun gatherConsent(activity: Activity) {
        if (!enabled || _ready.value) return
        // Already asking, from an activity that is still there (not a new one after rotation)
        val asking = consentActivity?.get()
        if (asking != null && asking !== activity && !asking.isDestroyed) return
        consentActivity = WeakReference(activity)

        val consent = UserMessagingPlatform.getConsentInformation(activity)
        consent.requestConsentInfoUpdate(
            activity,
            ConsentRequestParameters.Builder().build(),
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { error ->
                    if (error != null) Log.w(TAG, "Consent message: ${error.errorCode} ${error.message}")
                    afterConsent(activity, consent)
                }
            },
            { error ->
                // Offline or blocked: the answer from an earlier launch still counts
                Log.w(TAG, "Consent update failed: ${error.errorCode} ${error.message}")
                afterConsent(activity, consent)
            },
        )
        // Consent given at an earlier launch: no need to wait for the update to start the ads
        if (consent.canRequestAds()) start(activity)
    }

    private fun afterConsent(activity: Activity, consent: ConsentInformation) {
        consentActivity = null
        _privacyOptionsRequired.value =
            consent.privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
        if (consent.canRequestAds()) start(activity)
    }

    /** Shows Google's form to change the ad consent (Settings → Ad privacy choices). */
    fun showPrivacyOptions(activity: Activity) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { error ->
            if (error != null) Log.w(TAG, "Privacy options: ${error.errorCode} ${error.message}")
            val consent = UserMessagingPlatform.getConsentInformation(activity)
            if (consent.canRequestAds()) start(activity)
        }
    }

    /** Starts the ads SDK once. It has to start on a background thread. */
    private fun start(context: Context) {
        if (starting || _ready.value) return
        starting = true
        val app = context.applicationContext
        Thread({
            val started = runCatching {
                MobileAds.initialize(app, InitializationConfig.Builder(BuildConfig.ADMOB_APP_ID).build())
            }.onFailure { Log.w(TAG, "Couldn't start the ads SDK", it) }.isSuccess
            main {
                starting = false
                if (started) {
                    _ready.value = true
                    loadInterstitial()
                }
            }
        }, "grably-ads-start").start()
    }

    /**
     * The user just started a download themselves (not an automatic one). Shows a full-screen ad if one
     * is ready and [InterstitialPacing] allows it: never for the first download after Grably opens and
     * at most once every three minutes. Returns true if an ad is showing.
     */
    fun onDownloadStarted(activity: Activity): Boolean {
        if (!enabled) return false
        val now = SystemClock.elapsedRealtime()
        val allowed = pacing.onDownloadStarted(now)
        if (!_ready.value || showingInterstitial) return false
        val ad = interstitial?.takeIf { now - interstitialLoadedAt < INTERSTITIAL_MAX_AGE }
        if (ad == null) {
            interstitial = null
            loadInterstitial()
            return false
        }
        if (!allowed) return false
        interstitial = null
        showingInterstitial = true
        ad.adEventCallback = object : InterstitialAdEventCallback {
            override fun onAdShowedFullScreenContent() {
                main { pacing.onShown(SystemClock.elapsedRealtime()) }
            }

            override fun onAdDismissedFullScreenContent() {
                main {
                    showingInterstitial = false
                    loadInterstitial()
                }
            }

            override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) {
                Log.w(TAG, "Full-screen ad didn't show: ${fullScreenContentError.message}")
                main {
                    showingInterstitial = false
                    loadInterstitial()
                }
            }
        }
        ad.show(activity)
        return true
    }

    private fun loadInterstitial() {
        if (!_ready.value || loadingInterstitial || interstitial != null) return
        loadingInterstitial = true
        InterstitialAd.load(
            AdRequest.Builder(BuildConfig.ADMOB_INTERSTITIAL_ID).build(),
            object : AdLoadCallback<InterstitialAd> {
                override fun onAdLoaded(ad: InterstitialAd) {
                    main {
                        loadingInterstitial = false
                        interstitial = ad
                        interstitialLoadedAt = SystemClock.elapsedRealtime()
                    }
                }

                override fun onAdFailedToLoad(adError: LoadAdError) {
                    // No retry loop: the next download tries again
                    Log.i(TAG, "No full-screen ad: ${adError.code} ${adError.message}")
                    main { loadingInterstitial = false }
                }
            },
        )
    }

    private fun main(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block() else mainHandler.post(block)
    }
}
