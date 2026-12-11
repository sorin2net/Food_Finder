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

    /** Deschide fereastra Google de alegere a contului și conectează utilizatorul în Firebase. */
    suspend fun signIn(activity: Activity): Result {
        return try {
            val option = GetSignInWithGoogleOption.Builder(activity.getString(R.string.default_web_client_id)).build()
            val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
            val response = CredentialManager.create(activity).getCredential(activity, request)
            val credential = response.credential
            if (credential !is CustomCredential || credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                return Result.Failed("Răspuns neașteptat de la Google")
            }
            val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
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

    /**
     * Șterge contul. Google cere o conectare recentă: dacă a trecut prea mult timp,
     * reconectăm utilizatorul și încercăm din nou.
     */
    suspend fun deleteAccount(activity: Activity): Boolean {
        val user = auth.currentUser ?: return true
        // Întâi profilul public (nume, poză, XP), cât încă suntem conectați.
        if (!CloudProfile.delete()) return false
        return try {
            user.delete().await()
            signOut(activity)
            true
        } catch (e: FirebaseAuthRecentLoginRequiredException) {
            when (val again = signIn(activity)) {
                is Result.Success -> runCatching { again.user.delete().await(); signOut(activity) }.isSuccess
                else -> false
            }
        } catch (e: Exception) {
            log("delete failed", e)
            false
        }
    }
}
