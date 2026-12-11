package com.denis.shaormafinder.domain

/**
 * Când are voie să apară o reclamă în timpul folosirii (comutatorul din Profil).
 * Rar, ca să nu deranjeze: niciodată în primele minute după deschidere și cel mult una la 10 minute.
 */
object AdPacing {
    const val MIN_GAP_MS = 10 * 60_000L
    const val FIRST_AFTER_MS = 3 * 60_000L

    /** lastShownAt = 0 înseamnă „niciodată”; o oră din viitor (ceas schimbat) contează tot ca niciodată. */
    fun canShow(enabled: Boolean, now: Long, lastShownAt: Long, sessionStartAt: Long): Boolean =
        enabled &&
            now - sessionStartAt >= FIRST_AFTER_MS &&
            (lastShownAt <= 0L || lastShownAt > now || now - lastShownAt >= MIN_GAP_MS)
}
