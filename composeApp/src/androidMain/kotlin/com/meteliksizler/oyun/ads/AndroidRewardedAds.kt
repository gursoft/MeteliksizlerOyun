package com.meteliksizler.oyun.ads

import android.app.Activity
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.gms.ads.rewarded.ServerSideVerificationOptions
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import java.lang.ref.WeakReference
import java.util.concurrent.atomic.AtomicBoolean

/** Android: Google Mobile Ads SDK ile ödüllü reklam. */
object AndroidRewardedAds : RewardedAdPresenter {
    private var activityRef: WeakReference<Activity>? = null
    private val initialized = AtomicBoolean(false)

    /** MainActivity açılınca çağrılır: AB kullanıcıları için Google onay penceresi, ardından SDK başlatma. */
    fun attach(activity: Activity) {
        activityRef = WeakReference(activity)
        RewardedAds.presenter = this
        val consent = UserMessagingPlatform.getConsentInformation(activity)
        consent.requestConsentInfoUpdate(
            activity,
            ConsentRequestParameters.Builder().build(),
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { _ -> initIfAllowed(activity, consent) }
            },
            { _ -> initIfAllowed(activity, consent) },
        )
        initIfAllowed(activity, consent)
    }

    private fun initIfAllowed(activity: Activity, consent: ConsentInformation) {
        if (consent.canRequestAds() && initialized.compareAndSet(false, true)) {
            Thread { MobileAds.initialize(activity.applicationContext) }.start()
        }
    }

    override fun show(adUnitId: String, userId: String, customData: String, onDone: (Boolean, String?) -> Unit) {
        val activity = activityRef?.get()
        if (activity == null || activity.isFinishing) { onDone(false, "Reklam şu an gösterilemiyor."); return }
        val consent = UserMessagingPlatform.getConsentInformation(activity)
        if (!consent.canRequestAds()) { onDone(false, "Reklam izni verilmedi."); return }
        initIfAllowed(activity, consent)
        val finished = AtomicBoolean(false)
        fun done(rewarded: Boolean, error: String?) {
            if (finished.compareAndSet(false, true)) activity.runOnUiThread { onDone(rewarded, error) }
        }
        RewardedAd.load(activity, adUnitId, AdRequest.Builder().build(), object : RewardedAdLoadCallback() {
            override fun onAdFailedToLoad(error: LoadAdError) {
                done(false, "Şu an gösterilecek reklam yok. Biraz sonra tekrar deneyin.")
            }

            override fun onAdLoaded(ad: RewardedAd) {
                ad.setServerSideVerificationOptions(
                    ServerSideVerificationOptions.Builder().setUserId(userId).setCustomData(customData).build(),
                )
                var earned = false
                ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                    override fun onAdDismissedFullScreenContent() { done(earned, null) }
                    override fun onAdFailedToShowFullScreenContent(error: AdError) { done(false, "Reklam gösterilemedi.") }
                }
                ad.show(activity) { earned = true }
            }
        })
    }
}
