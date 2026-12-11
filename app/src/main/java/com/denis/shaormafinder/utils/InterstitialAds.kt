package com.denis.shaormafinder.utils

import android.app.Activity
import android.content.Context
import com.denis.shaormafinder.BuildConfig
import com.denis.shaormafinder.domain.AdPacing
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback

/**
 * Reclame în timpul folosirii, doar dacă utilizatorul pornește comutatorul din Profil (oprit implicit).
 * Apar doar la o pauză naturală (când ieși de pe un local), după AdPacing: rar și niciodată la pornire.
 */
object InterstitialAds {
    private const val PREFS = "ads_prefs"
    private const val KEY_ENABLED = "in_app_ads_enabled"
    private const val KEY_LAST_SHOWN = "in_app_ads_last_shown"

    val isConfigured: Boolean get() = BuildConfig.ADMOB_INTERSTITIAL_ID.isNotBlank()

    private val sessionStart = System.currentTimeMillis()
    private var ad: InterstitialAd? = null
    private var loading = false

    private fun log(msg: String) { if (BuildConfig.DEBUG) android.util.Log.d("InAppAds", msg) }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_ENABLED, false)

    /**
     * Pornește sau oprește comutatorul. La pornire cere acordul GDPR (dacă e nevoie);
     * fără acord comutatorul rămâne oprit. onDone primește starea finală și un mesaj de arătat.
     */
    fun setEnabled(activity: Activity, enabled: Boolean, onDone: (Boolean, String?) -> Unit) {
        if (!enabled) {
            prefs(activity).edit().putBoolean(KEY_ENABLED, false).apply()
            ad = null
            onDone(false, null)
            return
        }
        AdsCore.consent(activity, showForm = true) { canRequest, _ ->
            if (canRequest) {
                prefs(activity).edit().putBoolean(KEY_ENABLED, true).apply()
                preload(activity)
                onDone(true, "Mulțumesc! Vei vedea rar câte o reclamă.")
            } else {
                prefs(activity).edit().putBoolean(KEY_ENABLED, false).apply()
                onDone(false, "Fără acordul pentru reclame nu le putem porni.")
            }
        }
    }

    /** La deschiderea aplicației: dacă e pornit, pregătește o reclamă (fără ferestre). */
    fun warmUp(activity: Activity) {
        if (!isConfigured || !isEnabled(activity)) return
        AdsCore.consent(activity, showForm = false) { canRequest, err ->
            log("warmUp canRequest=$canRequest err=$err")
            if (canRequest) preload(activity)
        }
    }

    private fun preload(activity: Activity) {
        if (!isConfigured || ad != null || loading) return
        loading = true
        AdsCore.init(activity) {
            InterstitialAd.load(activity, BuildConfig.ADMOB_INTERSTITIAL_ID, AdRequest.Builder().build(),
                object : InterstitialAdLoadCallback() {
                    override fun onAdLoaded(loaded: InterstitialAd) {
                        loading = false
                        ad = loaded
                        log("loaded")
                    }
                    override fun onAdFailedToLoad(error: LoadAdError) {
                        loading = false
                        log("failed ${error.code} ${error.message}")
                    }
                })
        }
    }

    /** Pauză naturală (ex: ai ieșit de pe un local). Arată reclama doar dacă AdPacing permite. */
    fun onNaturalBreak(activity: Activity) {
        if (!isConfigured) return
        val enabled = isEnabled(activity)
        val now = System.currentTimeMillis()
        val lastShown = prefs(activity).getLong(KEY_LAST_SHOWN, 0L)
        val current = ad
        log("break enabled=$enabled ad=${current != null} sinceStart=${(now - sessionStart) / 1000}s last=$lastShown")
        if (current == null) {
            if (enabled) preload(activity)
            return
        }
        if (!AdPacing.canShow(enabled, now, lastShown, sessionStart)) return
        ad = null
        prefs(activity).edit().putLong(KEY_LAST_SHOWN, now).apply()
        current.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() = preload(activity)
            override fun onAdFailedToShowFullScreenContent(error: com.google.android.gms.ads.AdError) = preload(activity)
        }
        current.show(activity)
    }
}
