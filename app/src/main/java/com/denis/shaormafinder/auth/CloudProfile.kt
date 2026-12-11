package com.denis.shaormafinder.auth

import android.util.Log
import com.denis.shaormafinder.BuildConfig
import com.denis.shaormafinder.domain.CloudXp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ServerValue
import kotlinx.coroutines.tasks.await

/**
 * Profilul public al utilizatorului conectat: users/{uid} = nume, poză Google, oraș, XP.
 * Folosit mai târziu de clasament și de recenzii. Emailul nu se salvează niciodată aici.
 */
object CloudProfile {
    private var lastWriteAt = 0L

    private fun log(msg: String, e: Throwable? = null) {
        if (BuildConfig.DEBUG) Log.d("CloudProfile", msg, e)
    }

    /**
     * Citește XP-ul din cont, scrie profilul și întoarce XP-ul de păstrat pe telefon
     * (cel mai mare dintre cel local și cel din cont). Null dacă nu e cont sau nu e internet.
     */
    suspend fun sync(localXp: Int, name: String, city: String?, force: Boolean = false): Int? {
        val user = FirebaseAuth.getInstance().currentUser ?: return null
        val now = System.currentTimeMillis()
        if (!force && now - lastWriteAt < CloudXp.MIN_INTERVAL_MS) return null
        return try {
            val ref = FirebaseDatabase.getInstance().getReference("users").child(user.uid)
            val cloudXp = (ref.child("xp").get().await().value as? Number)?.toInt()
            val upload = CloudXp.toUpload(localXp, cloudXp)
            val values = mutableMapOf<String, Any?>(
                "name" to CloudXp.shortName(name).ifBlank { "Utilizator" },
                "photoUrl" to user.photoUrl?.toString()?.take(300),
                "xp" to upload,
                "updatedAt" to ServerValue.TIMESTAMP
            )
            // Orașul încă necunoscut (la pornire, înainte de locație): nu-l ștergem pe cel salvat.
            if (!city.isNullOrBlank()) values["city"] = city.take(40)
            ref.updateChildren(values).await()
            lastWriteAt = now
            log("synced local=$localXp cloud=$cloudXp uploaded=$upload")
            CloudXp.merged(localXp, cloudXp)
        } catch (e: Exception) {
            log("sync failed", e)
            null
        }
    }

    /** Șterge profilul online (înainte de ștergerea contului). */
    suspend fun delete(): Boolean {
        val user = FirebaseAuth.getInstance().currentUser ?: return true
        return try {
            FirebaseDatabase.getInstance().getReference("users").child(user.uid).removeValue().await()
            true
        } catch (e: Exception) {
            log("delete failed", e)
            false
        }
    }
}
