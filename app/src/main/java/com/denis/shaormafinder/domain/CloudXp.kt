package com.denis.shaormafinder.domain

/**
 * Regulile pentru XP-ul salvat online (users/{uid}). Aceleași limite sunt și în regulile
 * de securitate ale bazei de date, ca nimeni să nu-și poată scrie singur un XP uriaș.
 */
object CloudXp {
    /** Cât poate crește XP-ul online la o singură scriere. */
    const val MAX_STEP = 300
    /** Cel mai mare XP cu care se poate crea un profil online; restul urcă apoi cu MAX_STEP. */
    const val MAX_CREATE = 3_000
    /** Cel mai scurt timp între două scrieri ale aceluiași utilizator. */
    const val MIN_INTERVAL_MS = 60_000L
    const val MAX_NAME = 20

    /**
     * XP-ul telefonului pentru contul conectat acum, înainte de sincronizare.
     * owner: contul cu care s-a sincronizat ultima dată telefonul; ownerXp: XP-ul telefonului atunci.
     * Același cont sau niciun cont încă (ori contul de dinainte a fost șters): XP-ul telefonului rămâne al lui.
     * Alt cont: pornești de la XP-ul acelui cont, plus doar ce ai câștigat pe telefon după ultima sincronizare,
     * ca XP-ul unui cont să nu treacă în altul.
     */
    fun localForAccount(local: Int, owner: String?, ownerXp: Int, uid: String, cloud: Int?): Int =
        if (owner == null || owner == uid) local
        else (cloud ?: 0) + (local - ownerXp).coerceAtLeast(0)

    /** XP-ul de păstrat pe telefon după ce citim contul: nu pierdem nimic (ex: după reinstalare). */
    fun merged(local: Int, cloud: Int?): Int = maxOf(local, cloud ?: 0)

    /** Ce scriem online: niciodată mai puțin decât e deja, cel mult MAX_STEP în plus, cel mult MAX_CREATE la creare. */
    fun toUpload(local: Int, cloud: Int?): Int =
        if (cloud == null) local.coerceIn(0, MAX_CREATE) else minOf(maxOf(local, cloud), cloud + MAX_STEP)

    /** Numele de afișat, scurtat la un cuvânt întreg: „Dumitriu Denis-Gabriel” devine „Dumitriu Denis”. */
    fun shortName(full: String, max: Int = MAX_NAME): String {
        val clean = full.trim().replace(Regex("\\s+"), " ")
        if (clean.length <= max) return clean
        val cut = clean.take(max + 1)
        val at = cut.indexOfLast { it == ' ' || it == '-' }
        return if (at > 0) cut.take(at).trimEnd(' ', '-') else clean.take(max)
    }
}
