package com.denis.shaormafinder.auth

import android.util.Log
import com.denis.shaormafinder.BuildConfig
import com.denis.shaormafinder.domain.Reply
import com.denis.shaormafinder.domain.Report
import com.denis.shaormafinder.domain.Review
import com.denis.shaormafinder.domain.ReviewStats
import com.denis.shaormafinder.domain.Reviews
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseException
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.Query
import com.google.firebase.database.ServerValue
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout

/**
 * Recenziile unui local. Citirile sunt la cerere (nu în timp real): media, paginile de câte 10
 * (cele mai noi întâi), lista celor ascunse de admin și recenzia ta.
 * Regulile permit cel mult 50 de recenzii pe citire, deci nimeni nu descarcă tot odată.
 * Scrierea și ștergerea propriei recenzii schimbă media în aceeași operație (regulile o verifică).
 * Răspunsurile unui local se citesc toate odată (sunt mici) și se scriu cu indexul userReplies.
 */
object ReviewsRepository {

    /** Unde s-a oprit pagina: data ultimei modificări și uid-ul ultimei recenzii afișate. */
    data class Cursor(val updatedAt: Long, val uid: String)

    data class Page(val reviews: List<Review>, val next: Cursor?, val hasMore: Boolean)

    /** Rezultatul unei scrieri sau ștergeri. */
    sealed class WriteResult {
        /** Reușit; [mine] = recenzia ta după operație (null după ștergere), [stats] = media nouă. */
        data class Done(val mine: Review?, val stats: ReviewStats?, val created: Boolean = false) : WriteResult()
        /**
         * Răspuns scris sau șters. [replies] = răspunsurile localului recitite după operație;
         * null dacă recitirea n-a mers (atunci [reply] e răspunsul scris, cu ora telefonului).
         */
        data class ReplyDone(val replies: Map<String, List<Reply>>?, val reply: Reply?) : WriteResult()
        /** Raportul a fost trimis. */
        object Reported : WriteResult()
        /** Au trecut mai puțin de 10 secunde de la scrierea ta anterioară. */
        object TooSoon : WriteResult()
        /** Profilul tău online (users/{uid}) nu există încă: abia te-ai conectat. */
        object NoProfile : WriteResult()
        /** Contul a fost blocat de admin. */
        object Banned : WriteResult()
        /** Fără internet sau altă eroare. */
        object Failed : WriteResult()
    }

    /** Numele, poza și XP-ul din profilul online; regulile cer să fie copiate exact în recenzie. */
    private data class Profile(val name: String, val photoUrl: String?, val xp: Long)

    private const val TIMEOUT_MS = 15_000L

    /**
     * Scrie totul într-o singură operație. Dacă serverul nu răspunde la timp, anulăm scrierea din coada Firebase:
     * altfel ar ajunge pe server mai târziu, deși utilizatorul a văzut „Nu am putut salva”.
     */
    private suspend fun writeAll(values: Map<String, Any?>) {
        try {
            withTimeout(TIMEOUT_MS) { db().reference.updateChildren(values).await() }
        } catch (e: TimeoutCancellationException) {
            runCatching { db().purgeOutstandingWrites() }
            throw e
        }
    }

    /** Ora serverului (ora telefonului corectată cu diferența știută de Firebase). */
    private suspend fun serverNow(): Long {
        val offset = runCatching { (db().getReference(".info/serverTimeOffset").once().value as? Number)?.toLong() }.getOrNull() ?: 0L
        return System.currentTimeMillis() + offset
    }
    private const val ATTEMPTS = 3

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
    private suspend fun Query.once(): DataSnapshot = withTimeout(TIMEOUT_MS) {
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

    /** Ieșirea de pe ecran anulează citirea: aceea nu e o eroare și trebuie lăsată să treacă mai departe. */
    private fun rethrowIfCancelled(e: Exception) {
        if (e is CancellationException && e !is TimeoutCancellationException) throw e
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

    private suspend fun readStats(storePath: String): ReviewStats {
        val s = db().getReference("reviewStats").child(storePath).once()
        return ReviewStats(
            count = (s.child("count").value as? Number)?.toInt() ?: 0,
            sum = (s.child("sum").value as? Number)?.toInt() ?: 0
        )
    }

    private suspend fun readMine(storePath: String, uid: String): Review? =
        db().getReference("reviews").child(storePath).child(uid).once().takeIf { it.exists() }?.let { parse(it) }

    /** Media localului; (0, 0) dacă nu are încă recenzii; null = nu s-a putut citi. */
    suspend fun stats(storePath: String): ReviewStats? = try {
        readStats(storePath)
    } catch (e: Exception) {
        rethrowIfCancelled(e)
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
        rethrowIfCancelled(e)
        log("page failed", e); null
    }

    /**
     * Uid-urile recenziilor ascunse de admin la acest local (gol dacă nu e niciuna).
     * Null = nu s-a putut citi: atunci nu arătăm deloc recenziile, ca să nu apară cele ascunse.
     */
    suspend fun hidden(storePath: String): Set<String>? = try {
        db().getReference("hidden").child(storePath).once().children.mapNotNull { it.key }.toSet()
    } catch (e: Exception) {
        rethrowIfCancelled(e)
        log("hidden failed", e); null
    }

    /**
     * Toate răspunsurile de la acest local, grupate după recenzia la care răspund (gol dacă nu e niciunul).
     * Null = nu s-au putut citi.
     */
    suspend fun replies(storePath: String): Map<String, List<Reply>>? = try {
        readReplies(storePath)
    } catch (e: Exception) {
        rethrowIfCancelled(e)
        log("replies failed", e); null
    }

    private suspend fun readReplies(storePath: String): Map<String, List<Reply>> =
        db().getReference("replies").child(storePath).once().children.associate { thread ->
            val reviewUid = thread.key!!
            reviewUid to thread.children.mapNotNull { s ->
                Reply(
                    id = s.key ?: return@mapNotNull null,
                    reviewUid = reviewUid,
                    uid = s.child("uid").value as? String ?: return@mapNotNull null,
                    name = s.child("name").value as? String ?: return@mapNotNull null,
                    text = s.child("text").value as? String ?: return@mapNotNull null,
                    createdAt = (s.child("createdAt").value as? Number)?.toLong() ?: 0L
                )
            }
        }

    /**
     * Răspunde la recenzia lui [reviewUid] (1..300 caractere). Numele se copiază din profilul online.
     * Odată cu răspunsul se scriu indexul userReplies (pentru ștergerea contului) și rateLimits.
     */
    suspend fun reply(storePath: String, reviewUid: String, uid: String, text: String): WriteResult {
        val clean = Reviews.cleanReply(text)
        if (clean.isEmpty()) return WriteResult.Failed
        val root = db().reference
        return try {
            val profile = profile(uid) ?: return WriteResult.NoProfile
            val id = root.child("replies").push().key ?: return WriteResult.Failed
            val updates = mapOf<String, Any>(
                "replies/$storePath/$reviewUid/$id" to mapOf(
                    "uid" to uid,
                    "name" to profile.name,
                    "text" to clean,
                    "createdAt" to ServerValue.TIMESTAMP
                ),
                "userReplies/$uid/$storePath/$reviewUid/$id" to true,
                "rateLimits/$uid" to ServerValue.TIMESTAMP
            )
            writeAll(updates)
            log("reply ok: $storePath/$reviewUid/$id")
            val written = Reply(id, reviewUid, uid, profile.name, clean, System.currentTimeMillis())
            WriteResult.ReplyDone(replies(storePath), written)
        } catch (e: TimeoutCancellationException) {
            log("reply timed out", e)
            WriteResult.Failed
        } catch (e: DatabaseException) {
            log("reply refused", e)
            refusal(uid) ?: WriteResult.Failed
        } catch (e: Exception) {
            rethrowIfCancelled(e)
            log("reply failed", e)
            WriteResult.Failed
        }
    }

    /** Șterge răspunsul tău [reply] (și indexul lui). */
    suspend fun deleteReply(storePath: String, reply: Reply, uid: String): WriteResult {
        if (reply.uid != uid) return WriteResult.Failed
        return try {
            writeAll(
                mapOf<String, Any?>(
                    "replies/$storePath/${reply.reviewUid}/${reply.id}" to null,
                    "userReplies/$uid/$storePath/${reply.reviewUid}/${reply.id}" to null
                )
            )
            log("reply deleted: ${reply.id}")
            WriteResult.ReplyDone(replies(storePath), null)
        } catch (e: Exception) {
            rethrowIfCancelled(e)
            log("reply delete failed", e)
            WriteResult.Failed
        }
    }

    // ---------- Raportare ----------

    /**
     * Raportează recenzia lui [reviewUid] sau, cu [replyId], un răspuns de sub ea.
     * Se scrie odată cu rateLimits (cel mult un raport, recenzie sau răspuns la 10 secunde).
     */
    suspend fun report(storePath: String, reviewUid: String, replyId: String?, uid: String, reason: String): WriteResult {
        val city = storePath.substringBefore('/')
        val key = storePath.substringAfter('/')
        val root = db().reference
        return try {
            val id = root.child("reports").push().key ?: return WriteResult.Failed
            val report = mutableMapOf<String, Any>(
                "city" to city,
                "storeKey" to key,
                "reviewUid" to reviewUid,
                "reporterUid" to uid,
                "reason" to reason.trim().take(200),
                "createdAt" to ServerValue.TIMESTAMP
            )
            replyId?.let { report["replyId"] = it }
            writeAll(mapOf("reports/$id" to report, "rateLimits/$uid" to ServerValue.TIMESTAMP))
            log("report ok: $storePath/$reviewUid/${replyId ?: "-"}")
            WriteResult.Reported
        } catch (e: TimeoutCancellationException) {
            log("report timed out", e); WriteResult.Failed
        } catch (e: DatabaseException) {
            log("report refused", e); refusal(uid) ?: WriteResult.Failed
        } catch (e: Exception) {
            rethrowIfCancelled(e)
            log("report failed", e); WriteResult.Failed
        }
    }

    // ---------- Admin (admins/{uid} = true, pus doar din consolă) ----------

    /** Ești admin? Fals și dacă nu s-a putut citi. */
    suspend fun isAdmin(uid: String): Boolean = try {
        db().getReference("admins").child(uid).once().value == true
    } catch (e: Exception) {
        rethrowIfCancelled(e)
        log("admin check failed", e); false
    }

    /** Toate rapoartele, cele mai noi întâi; null = nu s-au putut citi. */
    suspend fun reports(): List<Report>? = try {
        db().getReference("reports").once().children.mapNotNull { s ->
            Report(
                id = s.key ?: return@mapNotNull null,
                city = s.child("city").value as? String ?: return@mapNotNull null,
                storeKey = s.child("storeKey").value as? String ?: return@mapNotNull null,
                reviewUid = s.child("reviewUid").value as? String ?: return@mapNotNull null,
                replyId = s.child("replyId").value as? String,
                reporterUid = s.child("reporterUid").value as? String ?: "",
                reason = s.child("reason").value as? String ?: "",
                createdAt = (s.child("createdAt").value as? Number)?.toLong() ?: 0L
            )
        }.sortedByDescending { it.createdAt }
    } catch (e: Exception) {
        rethrowIfCancelled(e)
        log("reports failed", e); null
    }

    /** Ce s-a raportat (numele autorului și textul): succes cu null dacă nu mai există, eșec dacă nu s-a putut citi. */
    suspend fun reportedText(report: Report): Result<Pair<String, String>?> = try {
        val r = db().reference
        Result.success(if (report.replyId != null) {
            val s = r.child("replies").child(report.storePath).child(report.reviewUid).child(report.replyId).once()
            (s.child("name").value as? String)?.let { it to (s.child("text").value as? String ?: "") }
        } else {
            val s = r.child("reviews").child(report.storePath).child(report.reviewUid).once()
            (s.child("name").value as? String)?.let { it to (s.child("text").value as? String ?: "").ifBlank { "(doar stele)" } }
        })
    } catch (e: Exception) {
        rethrowIfCancelled(e)
        log("reported text failed", e); Result.failure(e)
    }

    /** Închide (șterge) un raport. */
    suspend fun closeReport(id: String): Boolean = adminWrite(mapOf("reports/$id" to null))

    /** Ascunde sau arată din nou o recenzie (după uid) sau un răspuns (după id). */
    suspend fun setHidden(storePath: String, id: String, hidden: Boolean): Boolean =
        adminWrite(mapOf("hidden/$storePath/$id" to if (hidden) true else null))

    /** Contul e blocat de admin? Null = nu s-a putut citi. */
    suspend fun isBanned(uid: String): Boolean? = try {
        db().getReference("banned").child(uid).once().exists()
    } catch (e: Exception) {
        rethrowIfCancelled(e)
        log("banned check failed", e); null
    }

    /** Blochează sau deblochează un cont: cel blocat nu mai poate scrie recenzii, răspunsuri sau rapoarte. */
    suspend fun setBanned(uid: String, banned: Boolean): Boolean =
        adminWrite(mapOf("banned/$uid" to if (banned) true else null))

    /** Adminul șterge răspunsul [reply] al altcuiva. */
    suspend fun adminDeleteReply(storePath: String, reply: Reply): Boolean =
        adminWrite(mapOf("replies/$storePath/${reply.reviewUid}/${reply.id}" to null, "hidden/$storePath/${reply.id}" to null))

    /**
     * Adminul șterge recenzia lui [reviewUid], cu firul de răspunsuri, iar media scade în aceeași operație.
     * Întoarce media nouă; null dacă n-a mers. Dacă media s-a schimbat între timp, reîncearcă.
     */
    suspend fun adminDeleteReview(storePath: String, reviewUid: String): ReviewStats? {
        repeat(ATTEMPTS) { attempt ->
            try {
                val old = readMine(storePath, reviewUid) ?: return readStats(storePath)
                val stats = Reviews.statsAfter(readStats(storePath), old.stars, null)
                // Răspunsurile ascunse de sub ea nu mai au rost în hidden după ce firul dispare.
                val replyIds = db().getReference("replies").child(storePath).child(reviewUid).once().children.mapNotNull { it.key }
                val values = mutableMapOf<String, Any?>(
                    "reviews/$storePath/$reviewUid" to null,
                    "reviewStats/$storePath" to mapOf("count" to stats.count, "sum" to stats.sum),
                    "replies/$storePath/$reviewUid" to null,
                    "hidden/$storePath/$reviewUid" to null
                )
                replyIds.forEach { values["hidden/$storePath/$it"] = null }
                writeAll(values)
                log("admin deleted review $storePath/$reviewUid")
                return stats
            } catch (e: TimeoutCancellationException) {
                log("admin delete timed out", e); return null
            } catch (e: DatabaseException) {
                log("admin delete refused (try ${attempt + 1})", e)
            } catch (e: Exception) {
                rethrowIfCancelled(e)
                log("admin delete failed", e); return null
            }
        }
        return null
    }

    private suspend fun adminWrite(values: Map<String, Any?>): Boolean = try {
        writeAll(values)
        log("admin write ok: ${values.keys}")
        true
    } catch (e: Exception) {
        rethrowIfCancelled(e)
        log("admin write failed", e); false
    }

    /** Recenzia ta la acest local: succes cu null dacă n-ai scris încă, eșec dacă nu s-a putut citi. */
    suspend fun myReview(storePath: String, uid: String): Result<Review?> = try {
        Result.success(readMine(storePath, uid))
    } catch (e: Exception) {
        rethrowIfCancelled(e)
        log("my review failed", e); Result.failure(e)
    }

    /** Recenzia ta la acest local, sau null dacă nu ai scris încă (sau nu s-a putut citi). */
    suspend fun mine(storePath: String, uid: String): Review? = try {
        readMine(storePath, uid)
    } catch (e: Exception) {
        rethrowIfCancelled(e)
        log("mine failed", e); null
    }

    /**
     * Scrie sau modifică recenzia ta: stele 1..5 și text opțional (max 500).
     * Numele, poza și XP-ul se copiază din profilul online, cum cer regulile.
     */
    suspend fun save(storePath: String, uid: String, stars: Int, text: String): WriteResult {
        if (stars !in 1..5) return WriteResult.Failed
        // Dacă recitirea după scriere nu merge, arătăm recenzia exact cum tocmai am scris-o.
        val fallback = { old: Review?, profile: Profile? ->
            val now = System.currentTimeMillis()
            profile?.let { Review(uid, it.name, it.photoUrl, it.xp.toInt(), stars, Reviews.cleanText(text), old?.createdAt ?: now, now) }
        }
        return change(storePath, uid, newStars = stars, fallback = fallback) { old, profile ->
            val review = mutableMapOf<String, Any>(
                "stars" to stars,
                "text" to Reviews.cleanText(text),
                // Data primei variante rămâne; regulile nu permit schimbarea ei.
                "createdAt" to (old?.createdAt ?: ServerValue.TIMESTAMP),
                "updatedAt" to ServerValue.TIMESTAMP,
                "name" to profile!!.name,
                "xp" to profile.xp
            )
            profile.photoUrl?.let { review["photoUrl"] = it }
            mapOf(
                "reviews/$storePath/$uid" to review,
                "userReviews/$uid/$storePath" to true,
                "rateLimits/$uid" to ServerValue.TIMESTAMP
            )
        }
    }

    /** Șterge recenzia ta, împreună cu răspunsurile de sub ea. */
    suspend fun delete(storePath: String, uid: String): WriteResult =
        change(storePath, uid, newStars = null) { _, _ ->
            mapOf(
                "reviews/$storePath/$uid" to null,
                "userReviews/$uid/$storePath" to null,
                "replies/$storePath/$uid" to null,
                // Indexul răspunsurilor tale din firul acestei recenzii (ale altora rămân doar în indexul lor).
                "userReplies/$uid/$storePath/$uid" to null
            )
        }

    /**
     * La ștergerea contului: toate recenziile tale (fiecare cu media ei și firul de răspunsuri de sub ea),
     * apoi toate răspunsurile tale de la alte recenzii și cele două indexuri. Le găsim după indexuri
     * (userReviews, userReplies), fără să citim toate localurile. rateLimits rămâne (regulile nu-l lasă șters).
     * Fals dacă ceva n-a mers: atunci contul nu se șterge, ca să poți încerca din nou.
     */
    suspend fun deleteAllMine(uid: String): Boolean {
        try {
            val root = db().reference
            val stores = root.child("userReviews").child(uid).once().children.flatMap { city ->
                city.children.mapNotNull { store -> store.key?.let { "${city.key}/$it" } }
            }
            for (store in stores) {
                if (delete(store, uid) !is WriteResult.Done) {
                    log("delete all: review $store failed"); return false
                }
            }
            // Răspunsurile rămase (cele de sub recenziile tale s-au dus deja cu firul; ștergerea unuia lipsă e permisă).
            val values = mutableMapOf<String, Any?>()
            root.child("userReplies").child(uid).once().children.forEach { city ->
                city.children.forEach { store ->
                    store.children.forEach { review ->
                        review.children.forEach { reply ->
                            values["replies/${city.key}/${store.key}/${review.key}/${reply.key}"] = null
                        }
                    }
                }
            }
            values["userReplies/$uid"] = null
            values["userReviews/$uid"] = null
            writeAll(values)
            log("delete all ok: ${stores.size} recenzii, ${values.size - 2} răspunsuri")
            return true
        } catch (e: Exception) {
            rethrowIfCancelled(e)
            log("delete all failed", e); return false
        }
    }

    /**
     * Citește recenzia veche și media, apoi scrie totul într-o singură operație, cu media nouă.
     * Dacă altcineva a schimbat media între timp, regulile refuză: citim din nou și reîncercăm.
     */
    private suspend fun change(
        storePath: String,
        uid: String,
        newStars: Int?,
        fallback: (old: Review?, profile: Profile?) -> Review? = { _, _ -> null },
        values: (old: Review?, profile: Profile?) -> Map<String, Any?>
    ): WriteResult {
        val root = db().reference
        repeat(ATTEMPTS) { attempt ->
            try {
                val profile = if (newStars != null) profile(uid) ?: return WriteResult.NoProfile else null
                val old = readMine(storePath, uid)
                val oldStats = readStats(storePath)
                if (newStars == null && old == null) return WriteResult.Done(null, oldStats)
                val stats = Reviews.statsAfter(oldStats, old?.stars, newStars)
                val updates = values(old, profile) +
                    ("reviewStats/$storePath" to mapOf("count" to stats.count, "sum" to stats.sum))
                writeAll(updates)
                log("write ok: $storePath stars=$newStars")
                // Recitim recenzia (pentru data de pe server); media e chiar cea scrisă acum.
                val after = if (newStars != null) mine(storePath, uid) ?: fallback(old, profile) else null
                return WriteResult.Done(after, stats, created = old == null && newStars != null)
            } catch (e: TimeoutCancellationException) {
                // Fără internet: nu mai încercăm încă o dată (ar rămâne mai multe scrieri în coadă).
                log("write timed out", e)
                return WriteResult.Failed
            } catch (e: DatabaseException) {
                log("write refused (try ${attempt + 1})", e)
                refusal(uid)?.let { return it }
            } catch (e: Exception) {
                rethrowIfCancelled(e)
                log("write failed", e)
                return WriteResult.Failed
            }
        }
        return WriteResult.Failed
    }

    /** De ce a refuzat baza: cont blocat sau prea repede după scrierea anterioară; null = altceva (reîncercăm). */
    private suspend fun refusal(uid: String): WriteResult? = try {
        val r = db().reference
        when {
            r.child("banned").child(uid).once().exists() -> WriteResult.Banned
            (r.child("rateLimits").child(uid).once().value as? Number)?.toLong()
                ?.let { serverNow() - it < 10_000 } == true -> WriteResult.TooSoon
            else -> null
        }
    } catch (e: Exception) {
        rethrowIfCancelled(e)
        log("refusal check failed", e); null
    }

    private suspend fun profile(uid: String): Profile? {
        val s = db().getReference("users").child(uid).once()
        val name = s.child("name").value as? String ?: return null
        val xp = (s.child("xp").value as? Number)?.toLong() ?: return null
        return Profile(name, s.child("photoUrl").value as? String, xp)
    }
}
