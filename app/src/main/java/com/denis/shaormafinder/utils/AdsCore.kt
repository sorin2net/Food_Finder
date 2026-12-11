package com.denis.shaormafinder.utils

import android.app.Activity
import com.google.android.gms.ads.MobileAds
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import java.util.concurrent.atomic.AtomicBoolean

/** Pași comuni pentru reclame: acordul GDPR și pornirea SDK-ului o singură dată. */
object AdsCore {
    private val initialized = AtomicBoolean(false)
    private val pending = mutableListOf<() -> Unit>()
    @Volatile private var ready = false

    /**
     * Actualizează acordul. Cu showForm = true arată fereastra dacă e nevoie (doar după un gest al
     * utilizatorului); cu false nu deschide nimic, doar verifică.
     * onDone(true, null) = putem cere reclame.
     */
    fun consent(activity: Activity, showForm: Boolean, onDone: (Boolean, String?) -> Unit) {
        val info = UserMessagingPlatform.getConsentInformation(activity)
        info.requestConsentInfoUpdate(
            activity,
            ConsentRequestParameters.Builder().build(),
            {
                if (showForm) {
                    UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { formError ->
                        onDone(info.canRequestAds(), formError?.message)
                    }
                } else {
                    onDone(info.canRequestAds(), null)
                }
            },
            { error -> onDone(info.canRequestAds(), error.message) }
        )
    }

    /** Pornește SDK-ul o singură dată, apoi rulează then. */
    fun init(activity: Activity, then: () -> Unit) {
        if (ready) { then(); return }
        synchronized(pending) { pending.add(then) }
        if (initialized.compareAndSet(false, true)) {
            MobileAds.initialize(activity.applicationContext) {
                ready = true
                val toRun = synchronized(pending) { pending.toList().also { pending.clear() } }
                toRun.forEach { it() }
            }
        }
    }
}
