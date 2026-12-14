package com.denis.shaormafinder.auth

import android.app.Activity
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.denis.shaormafinder.BuildConfig
import com.denis.shaormafinder.R
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.tasks.await

/**
 * Contul utilizatorului: conectare cu Google, deconectare, ștergere.
 * Fără cont aplicația merge ca înainte; contul e necesar doar pentru recenzii și clasament.
 */
object AccountManager {

    sealed class Result {
        data class Success(val user: FirebaseUser) : Result()
        object Cancelled : Result()
        data class Failed(val message: String) : Result()
    }

    private val auth: FirebaseAuth get() = FirebaseAuth.getInstance()
    private val _user = MutableStateFlow(auth.currentUser)
    val user: StateFlow<FirebaseUser?> = _user

    init {
        auth.addAuthStateListener { _user.value = it.currentUser }
    }

    private fun log(msg: String, e: Throwable? = null) {
        if (BuildConfig.DEBUG) Log.d("Account", msg, e)
    }

    /** Fereastra Google de alegere a contului; întoarce tokenul contului ales sau null dacă răspunsul e neașteptat. */
    private suspend fun googleIdToken(activity: Activity): String? {
        val option = GetSignInWithGoogleOption.Builder(activity.getString(R.string.default_web_client_id)).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        val response = CredentialManager.create(activity).getCredential(activity, request)
        val credential = response.credential
        if (credential !is CustomCredential || credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) return null
        return GoogleIdTokenCredential.createFrom(credential.data).idToken
    }

    /** Deschide fereastra Google de alegere a contului și conectează utilizatorul în Firebase. */
    suspend fun signIn(activity: Activity): Result {
        return try {
            val idToken = googleIdToken(activity) ?: return Result.Failed("Răspuns neașteptat de la Google")
            val result = auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
            val user = result.user ?: return Result.Failed("Conectarea nu a reușit")
            log("signed in uid=${user.uid}")
            Result.Success(user)
        } catch (e: GetCredentialCancellationException) {
            Result.Cancelled
        } catch (e: NoCredentialException) {
            log("no credential", e)
            Result.Failed("Nu am găsit niciun cont Google pe telefon")
        } catch (e: Exception) {
            log("sign in failed", e)
            Result.Failed("Conectarea nu a reușit. Verifică internetul și încearcă din nou.")
        }
    }

    suspend fun signOut(activity: Activity) {
        auth.signOut()
        runCatching { CredentialManager.create(activity).clearCredentialState(ClearCredentialStateRequest()) }
    }

    /** Rezultatul ștergerii contului. */
    sealed class DeleteResult {
        object Deleted : DeleteResult()
        /** Utilizatorul a închis fereastra Google: nu s-a șters nimic. */
        object Cancelled : DeleteResult()
        /** La confirmare a ales alt cont Google decât cel conectat: nu s-a șters nimic. */
        object WrongAccount : DeleteResult()
        object Failed : DeleteResult()
    }

    /**
     * Firebase cere o conectare recentă (cam 5 minute) pentru ștergere. Ne oprim puțin mai devreme,
     * ca re-autentificarea să se facă înainte să ștergem ceva.
     */
    private const val RECENT_LOGIN_MS = 4 * 60_000L

    /**
     * Confirmă identitatea utilizatorului conectat cu contul Google (fără să schimbe utilizatorul).
     * Dacă se alege alt cont Google, Firebase refuză și întoarcem [DeleteResult.WrongAccount].
     * Null = confirmat.
     */
    private suspend fun reauthenticate(activity: Activity, user: FirebaseUser): DeleteResult? = try {
        val idToken = googleIdToken(activity)
        if (idToken == null) DeleteResult.Failed
        else {
            user.reauthenticate(GoogleAuthProvider.getCredential(idToken, null)).await()
            log("reauthenticated uid=${user.uid}")
            null
        }
    } catch (e: GetCredentialCancellationException) {
        DeleteResult.Cancelled
    } catch (e: FirebaseAuthException) {
        // ERROR_USER_MISMATCH: contul ales nu e cel conectat.
        log("reauth refused (${e.errorCode})", e)
        if (e.errorCode == "ERROR_USER_MISMATCH") DeleteResult.WrongAccount else DeleteResult.Failed
    } catch (e: Exception) {
        log("reauth failed", e)
        DeleteResult.Failed
    }

    /** Conectarea de acum e destul de recentă pentru ștergere? Necunoscut = nu. */
    private suspend fun recentlySignedIn(user: FirebaseUser): Boolean = runCatching {
        val authSeconds = user.getIdToken(false).await().authTimestamp
        authSeconds > 0 && System.currentTimeMillis() - authSeconds * 1000 < RECENT_LOGIN_MS
    }.getOrDefault(false)

    /**
     * Șterge contul conectat. Dacă Google cere o conectare recentă, confirmăm întâi identitatea
     * aceluiași utilizator (nu o conectare nouă, care ar putea fi pe alt cont), apoi ștergem
     * profilul public și contul. Dacă la confirmare alege alt cont, nu se șterge nimic.
     */
    suspend fun deleteAccount(activity: Activity): DeleteResult {
        val user = auth.currentUser ?: return DeleteResult.Deleted
        if (!recentlySignedIn(user)) reauthenticate(activity, user)?.let { return it }
        // Recenziile și răspunsurile tale, apoi profilul public (nume, poză, XP), cât încă suntem conectați.
        // Între timp profilul nu se mai scrie (vezi CloudProfile.paused); dacă ceva nu merge, sincronizarea revine.
        CloudProfile.paused = true
        val result = deleteNow(activity, user)
        CloudProfile.paused = false
        return result
    }

    private suspend fun deleteNow(activity: Activity, user: FirebaseUser): DeleteResult {
        if (!ReviewsRepository.deleteAllMine(user.uid)) return DeleteResult.Failed
        if (!CloudProfile.delete()) return DeleteResult.Failed
        return try {
            user.delete().await()
            signOut(activity)
            DeleteResult.Deleted
        } catch (e: FirebaseAuthRecentLoginRequiredException) {
            // Rar: conectarea a expirat chiar între verificare și ștergere. Confirmăm din nou același cont.
            reauthenticate(activity, user)?.let { return it }
            runCatching { user.delete().await(); signOut(activity) }
                .fold({ DeleteResult.Deleted }, { log("delete failed", it); DeleteResult.Failed })
        } catch (e: Exception) {
            log("delete failed", e)
            DeleteResult.Failed
        }
    }
}
