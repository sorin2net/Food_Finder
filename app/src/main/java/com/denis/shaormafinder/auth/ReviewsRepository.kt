package com.denis.shaormafinder.auth

import android.util.Log
import com.denis.shaormafinder.BuildConfig
import com.denis.shaormafinder.domain.Review
import com.denis.shaormafinder.domain.ReviewStats
import com.denis.shaormafinder.domain.Reviews
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.Query
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout

/**
 * Citește recenziile unui local, doar la cerere (nu în timp real): media, paginile de câte 10
 * (cele mai noi întâi), lista celor ascunse de admin și recenzia ta.
 * Regulile permit cel mult 50 de recenzii pe citire, deci nimeni nu descarcă tot odată.
 */
object ReviewsRepository {

    /** Unde s-a oprit pagina: data ultimei modificări și uid-ul ultimei recenzii afișate. */
    data class Cursor(val updatedAt: Long, val uid: String)

    data class Page(val reviews: List<Review>, val next: Cursor?, val hasMore: Boolean)

    /**
     * Baza din care citim. În debug, cu -PreviewsEmulator=true, emulatorul local Firebase
     * (10.0.2.2 e calculatorul văzut din emulatorul Android); altfel baza reală.
     */
    private fun db(): FirebaseDatabase =
        if (BuildConfig.REVIEWS_EMULATOR) FirebaseDatabase.getInstance("http://10.0.2.2:9000?ns=shaorma-finder-default-rtdb")
        else FirebaseDatabase.getInstance()

    /**
     * Citire o singură dată. Nu folosim get(): pe o interogare fără rezultate (local fără recenzii)
     * get() poate să nu răspundă niciodată. Fără internet renunțăm după 15 secunde (apare „Reîncearcă”).
     */
    private suspend fun Query.once(): DataSnapshot = withTimeout(15_000) {
        suspendCancellableCoroutine { cont ->
            val listener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) { if (cont.isActive) cont.resumeWith(Result.success(snapshot)) }
                override fun onCancelled(error: DatabaseError) { if (cont.isActive) cont.resumeWith(Result.failure(error.toException())) }
            }
            addListenerForSingleValueEvent(listener)
            cont.invokeOnCancellation { removeEventListener(listener) }
        }
    }

    private fun log(msg: String, e: Throwable? = null) {
        if (BuildConfig.DEBUG) Log.d("Reviews", msg, e)
    }

    private fun parse(s: DataSnapshot): Review? {
        val uid = s.key ?: return null
        val stars = (s.child("stars").value as? Number)?.toInt() ?: return null
        return Review(
            uid = uid,
            name = s.child("name").value as? String ?: return null,
            photoUrl = s.child("photoUrl").value as? String,
            xp = (s.child("xp").value as? Number)?.toInt() ?: 0,
            stars = stars,
            text = s.child("text").value as? String ?: "",
            createdAt = (s.child("createdAt").value as? Number)?.toLong() ?: 0L,
            updatedAt = (s.child("updatedAt").value as? Number)?.toLong() ?: 0L
        )
    }

    /** Media localului; (0, 0) dacă nu are încă recenzii; null = nu s-a putut citi. */
    suspend fun stats(storePath: String): ReviewStats? = try {
        val s = db().getReference("reviewStats").child(storePath).once()
        ReviewStats(
            count = (s.child("count").value as? Number)?.toInt() ?: 0,
            sum = (s.child("sum").value as? Number)?.toInt() ?: 0
        )
    } catch (e: Exception) {
        log("stats failed", e); null
    }

    /**
     * O pagină de recenzii, cele mai noi întâi. [after] = continuă sub recenzia aceea; null = prima pagină.
     * Pentru pagina următoare citim 11 (prima e cea deja afișată, pe care o scoatem).
     */
    suspend fun page(storePath: String, after: Cursor?): Page? = try {
        var q = db().getReference("reviews").child(storePath).orderByChild("updatedAt")
        if (after != null) q = q.endAt(after.updatedAt.toDouble(), after.uid)
        val limit = if (after != null) Reviews.PAGE + 1 else Reviews.PAGE
        val raw = q.limitToLast(limit).once().children.toList().reversed()
        val fresh = raw.filter { it.key != after?.uid }
        val last = raw.lastOrNull()
        Page(
            reviews = fresh.mapNotNull { parse(it) },
            next = last?.let { s -> (s.child("updatedAt").value as? Number)?.toLong()?.let { Cursor(it, s.key!!) } },
            hasMore = raw.size >= limit
        )
    } catch (e: Exception) {
        log("page failed", e); null
    }

    /** Uid-urile recenziilor ascunse de admin la acest local (gol dacă nu e niciuna). */
    suspend fun hidden(storePath: String): Set<String> = try {
        db().getReference("hidden").child(storePath).once().children.mapNotNull { it.key }.toSet()
    } catch (e: Exception) {
        log("hidden failed", e); emptySet()
    }

    /** Recenzia ta la acest local, sau null dacă nu ai scris încă. */
    suspend fun mine(storePath: String, uid: String): Review? = try {
        db().getReference("reviews").child(storePath).child(uid).once().takeIf { it.exists() }?.let { parse(it) }
    } catch (e: Exception) {
        log("mine failed", e); null
    }
}
