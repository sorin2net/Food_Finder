package com.denis.shaormafinder.utils

import android.app.Activity
import android.content.Context
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.core.content.edit
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import com.google.android.play.core.review.ReviewManagerFactory

/**
 * Update-uri și recenzii din Google Play, făcute cât mai discret:
 *  - update FLEXIBIL: Play întreabă cel mult o dată la 3 zile, descarcă în fundal
 *    și instalăm abia când utilizatorul iese din aplicație (fără ecran blocant);
 *  - recenzie: o dată la 60 de zile, doar după minim 3 navigări spre localuri
 *    și la cel puțin 30 de minute după ultima navigare (după ce a mâncat).
 * Pe build-urile care nu sunt instalate din Play (debug, emulator) totul eșuează silențios.
 */
object PlayEngagement {

    private const val PREFS = "play_engagement"
    private const val KEY_LAST_UPDATE_PROMPT = "last_update_prompt"
    private const val KEY_NAV_COUNT = "navigation_count"
    private const val KEY_LAST_NAV = "last_navigation"
    private const val KEY_LAST_REVIEW_ASK = "last_review_ask"

    private const val DAY = 24 * 60 * 60 * 1000L
    private const val UPDATE_PROMPT_INTERVAL = 3 * DAY
    private const val REVIEW_INTERVAL = 60 * DAY
    private const val MIN_NAVIGATIONS_FOR_REVIEW = 3
    private const val DELAY_AFTER_NAVIGATION = 30 * 60 * 1000L

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    // ---------- Update-uri ----------

    fun checkForUpdate(activity: Activity, launcher: ActivityResultLauncher<IntentSenderRequest>) {
        val prefs = prefs(activity)
        val now = System.currentTimeMillis()
        if (now - prefs.getLong(KEY_LAST_UPDATE_PROMPT, 0L) < UPDATE_PROMPT_INTERVAL) return

        runCatching {
            val manager = AppUpdateManagerFactory.create(activity)
            manager.appUpdateInfo.addOnSuccessListener { info ->
                val available = info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE
                if (available && info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE)) {
                    prefs.edit { putLong(KEY_LAST_UPDATE_PROMPT, now) }
                    runCatching {
                        manager.startUpdateFlowForResult(
                            info,
                            launcher,
                            AppUpdateOptions.newBuilder(AppUpdateType.FLEXIBLE).build()
                        )
                    }
                }
            }
        }
    }

    /** Apelat când aplicația trece în fundal: dacă update-ul e descărcat, se instalează silențios. */
    fun installDownloadedUpdateIfAny(context: Context) {
        runCatching {
            val manager: AppUpdateManager = AppUpdateManagerFactory.create(context)
            manager.appUpdateInfo.addOnSuccessListener { info ->
                if (info.installStatus() == InstallStatus.DOWNLOADED) {
                    manager.completeUpdate()
                }
            }
        }
    }

    // ---------- Recenzii ----------

    fun onNavigationStarted(context: Context) {
        val prefs = prefs(context)
        prefs.edit {
            putInt(KEY_NAV_COUNT, prefs.getInt(KEY_NAV_COUNT, 0) + 1)
            putLong(KEY_LAST_NAV, System.currentTimeMillis())
        }
    }

    fun shouldAskForReview(navCount: Int, lastNav: Long, lastAsk: Long, now: Long): Boolean =
        navCount >= MIN_NAVIGATIONS_FOR_REVIEW &&
                lastNav > 0 && now - lastNav >= DELAY_AFTER_NAVIGATION &&
                now - lastAsk >= REVIEW_INTERVAL

    fun maybeAskForReview(activity: Activity) {
        val prefs = prefs(activity)
        val now = System.currentTimeMillis()
        val ok = shouldAskForReview(
            navCount = prefs.getInt(KEY_NAV_COUNT, 0),
            lastNav = prefs.getLong(KEY_LAST_NAV, 0L),
            lastAsk = prefs.getLong(KEY_LAST_REVIEW_ASK, 0L),
            now = now
        )
        if (!ok) return

        prefs.edit { putLong(KEY_LAST_REVIEW_ASK, now) }
        runCatching {
            val manager = ReviewManagerFactory.create(activity)
            manager.requestReviewFlow().addOnSuccessListener { reviewInfo ->
                if (!activity.isFinishing) {
                    runCatching { manager.launchReviewFlow(activity, reviewInfo) }
                }
            }
        }
    }
}
