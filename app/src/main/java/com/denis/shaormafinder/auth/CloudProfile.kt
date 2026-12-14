package com.denis.shaormafinder.auth

import android.util.Log
import com.denis.shaormafinder.BuildConfig
import com.denis.shaormafinder.domain.CloudXp
import com.denis.shaormafinder.domain.Leaderboard
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ServerValue
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await

/**
 * Profilul public al utilizatorului conectat: users/{uid} = nume, poză Google, oraș, XP.
 * Folosit mai târziu de clasament și de recenzii. Emailul nu se salvează niciodată aici.
 */
object CloudProfile {
    private var lastWriteAt = 0L

    /** O singură operație pe profil odată: ștergerea așteaptă o sincronizare începută. */
    private val lock = kotlinx.coroutines.sync.Mutex()

    /**
     * Cât timp se șterge contul nu mai scriem profilul: altfel XP-ul câștigat între timp
     * (minutul în aplicație) l-ar scrie la loc, după ce l-am șters. Pornit la loc dacă ștergerea eșuează.
     */
    @Volatile var paused = false

    private fun log(msg: String, e: Throwable? = null) {
        if (BuildConfig.DEBUG) Log.d("CloudProfile", msg, e)
    }

    /** Rezultatul unei sincronizări: XP-ul de păstrat pe telefon și contul cu care s-a făcut. */
    data class Synced(val xp: Int, val uid: String)

    /**
     * Citește XP-ul din cont, scrie profilul și întoarce XP-ul de păstrat pe telefon
     * (cel mai mare dintre cel local și cel din cont). Null dacă nu e cont sau nu e internet.
     * owner, ownerXp: contul cu care s-a sincronizat ultima dată telefonul (vezi CloudXp.localForAccount).
     */
    suspend fun sync(
        phoneXp: Int,
        name: String,
        city: String?,
        force: Boolean = false,
        owner: String? = null,
        ownerXp: Int = 0
    ): Synced? {
        if (paused) return null
        val user = FirebaseAuth.getInstance().currentUser ?: return null
        val now = System.currentTimeMillis()
        if (!force && now - lastWriteAt < CloudXp.MIN_INTERVAL_MS) return null
        return lock.withLock { if (paused) null else syncLocked(user, now, phoneXp, name, city, owner, ownerXp) }
    }

    private suspend fun syncLocked(
        user: com.google.firebase.auth.FirebaseUser,
        now: Long,
        phoneXp: Int,
        name: String,
        city: String?,
        owner: String?,
        ownerXp: Int
    ): Synced? {
        return try {
            val root = FirebaseDatabase.getInstance().reference
            val profile = root.child("users").child(user.uid).get().await()
            val cloudXp = (profile.child("xp").value as? Number)?.toInt()
            val cloudCity = profile.child("city").value as? String
            val localXp = CloudXp.localForAccount(phoneXp, owner, ownerXp, user.uid, cloudXp)
            val upload = CloudXp.toUpload(localXp, cloudXp)
            val p = "users/${user.uid}"
            val values = mutableMapOf<String, Any?>(
                "$p/name" to CloudXp.shortName(name).ifBlank { "Utilizator" },
                "$p/photoUrl" to user.photoUrl?.toString()?.take(300),
                "$p/xp" to upload,
                "$p/updatedAt" to ServerValue.TIMESTAMP
            )
            // Orașul încă necunoscut (la pornire, înainte de locație): nu-l ștergem pe cel salvat.
            val cityValue = city?.trim()?.take(40)?.takeIf { it.isNotEmpty() }
            if (cityValue != null) values["$p/city"] = cityValue
            // Clasamentul pe oraș: leaderboard/{oraș}/{uid} = XP, scris în aceeași operație
            // (regulile cer să fie egal cu XP-ul și orașul din profil). Mutat dacă s-a schimbat orașul.
            val newKey = Leaderboard.cityKey(cityValue ?: cloudCity)
            val oldKey = Leaderboard.cityKey(cloudCity)
            if (newKey != null) values["leaderboard/$newKey/${user.uid}"] = upload
            if (oldKey != null && oldKey != newKey) values["leaderboard/$oldKey/${user.uid}"] = null
            root.updateChildren(values).await()
            lastWriteAt = now
            log("synced phone=$phoneXp local=$localXp cloud=$cloudXp uploaded=$upload city=$newKey")
            Synced(CloudXp.merged(localXp, cloudXp), user.uid)
        } catch (e: Exception) {
            log("sync failed", e)
            null
        }
    }

    /** Șterge profilul online și locul din clasament (înainte de ștergerea contului). */
    suspend fun delete(): Boolean = kotlinx.coroutines.withTimeoutOrNull(20_000) { lock.withLock { deleteLocked() } } ?: false

    private suspend fun deleteLocked(): Boolean {
        val user = FirebaseAuth.getInstance().currentUser ?: return true
        return try {
            val root = FirebaseDatabase.getInstance().reference
            val city = root.child("users").child(user.uid).child("city").get().await().value as? String
            val values = mutableMapOf<String, Any?>("users/${user.uid}" to null)
            Leaderboard.cityKey(city)?.let { values["leaderboard/$it/${user.uid}"] = null }
            root.updateChildren(values).await()
            true
        } catch (e: Exception) {
            log("delete failed", e)
            false
        }
    }
}
