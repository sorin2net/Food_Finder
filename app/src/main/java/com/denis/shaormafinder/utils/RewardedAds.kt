package com.denis.shaormafinder.utils

import android.app.Activity
import com.denis.shaormafinder.BuildConfig
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Reclama cu recompensă din Suport ("Ajută-mă gratuit").
 * Pornește doar când utilizatorul apasă butonul: întâi fereastra de consimțământ (GDPR),
 * apoi reclama. Nicio reclamă nu apare singură.
 */
object RewardedAds {

    /** Fără ID (versiunea publicată înainte de contul AdMob), butonul nu apare. */
    val isConfigured: Boolean get() = BuildConfig.ADMOB_REWARDED_ID.isNotBlank()

    private val initialized = AtomicBoolean(false)

    sealed class Result {
        /** Reclama a fost văzută până la capăt. */
        object Rewarded : Result()
        /** Utilizatorul a închis reclama înainte de final. */
        object Closed : Result()
        /** Nu există reclamă acum sau nu s-a putut încărca. */
        data class Failed(val message: String) : Result()
    }

    /** Dacă utilizatorul trebuie să poată schimba alegerea de confidențialitate (UE). */
    fun privacyOptionsRequired(activity: Activity): Boolean =
        UserMessagingPlatform.getConsentInformation(activity).privacyOptionsRequirementStatus ==
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED

    fun showPrivacyOptions(activity: Activity) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { }
    }

    /** Consimțământ, apoi încărcare și afișare. onDone se cheamă o singură dată. */
    fun show(activity: Activity, onDone: (Result) -> Unit) {
        if (!isConfigured) {
            onDone(Result.Failed("Reclamele nu sunt disponibile încă."))
            return
        }
        val consent = UserMessagingPlatform.getConsentInformation(activity)
        consent.requestConsentInfoUpdate(
            activity,
            ConsentRequestParameters.Builder().build(),
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { formError ->
                    if (consent.canRequestAds()) {
                        loadAndShow(activity, onDone)
                    } else {
                        onDone(Result.Failed(formError?.message ?: "Fără acordul pentru reclame nu putem afișa una."))
                    }
                }
            },
            { error ->
                // Fără răspuns de la Google despre consimțământ: încercăm doar dacă avem deja acordul.
                if (consent.canRequestAds()) loadAndShow(activity, onDone)
                else onDone(Result.Failed("Nu am putut încărca reclama (${error.message})."))
            }
        )
    }

    private fun loadAndShow(activity: Activity, onDone: (Result) -> Unit) {
        val start = {
            RewardedAd.load(activity, BuildConfig.ADMOB_REWARDED_ID, AdRequest.Builder().build(),
                object : RewardedAdLoadCallback() {
                    override fun onAdLoaded(ad: RewardedAd) = present(activity, ad, onDone)
                    override fun onAdFailedToLoad(error: LoadAdError) {
                        onDone(Result.Failed("Nu e nicio reclamă disponibilă acum. Încearcă mai târziu."))
                    }
                })
        }
        if (initialized.compareAndSet(false, true)) MobileAds.initialize(activity) { start() } else start()
    }

    private fun present(activity: Activity, ad: RewardedAd, onDone: (Result) -> Unit) {
        var rewarded = false
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                onDone(if (rewarded) Result.Rewarded else Result.Closed)
            }
            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                onDone(Result.Failed("Reclama nu a putut fi afișată."))
            }
        }
        ad.show(activity) { rewarded = true }
    }
}
