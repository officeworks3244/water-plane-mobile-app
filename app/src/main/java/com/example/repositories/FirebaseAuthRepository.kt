package com.example.repositories

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.firebase.FirebaseProvider
import com.example.models.FirestoreCollections
import com.example.utils.PhoneNormalizer
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

sealed interface GoogleSignInOutcome {
  data class Success(val user: FirebaseUser) : GoogleSignInOutcome
  data object Cancelled : GoogleSignInOutcome
  data class Error(val message: String) : GoogleSignInOutcome
}

private fun Context.resolveGoogleWebClientId(): String? {
  val resourceId = resources.getIdentifier("default_web_client_id", "string", packageName)
  return resourceId.takeIf { it != 0 }?.let { getString(it) }?.takeIf { it.isNotBlank() }
}

private tailrec fun Context?.findActivity(): Activity? = when (this) {
  is Activity -> this
  is ContextWrapper -> baseContext.findActivity()
  else -> null
}

/**
 * Production Firebase Authentication repository using Google Sign-In via Jetpack Credential Manager.
 *
 * Uses one credential option per GetCredentialRequest for API 36 stability.
 * Never uses anonymous auth or unprovisioned email/password calls.
 */
class FirebaseAuthRepository(
  private val auth: FirebaseAuth = FirebaseProvider.auth(),
) {

  val currentUser: FirebaseUser?
    get() = auth.currentUser

  fun observeAuthState(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
      trySend(firebaseAuth.currentUser)
    }
    trySend(auth.currentUser)
    auth.addAuthStateListener(listener)
    awaitClose { auth.removeAuthStateListener(listener) }
  }

  suspend fun attemptSilentGoogleSignIn(context: Context): GoogleSignInOutcome {
    auth.currentUser?.let { return GoogleSignInOutcome.Success(it) }
    val activity = context.findActivity() ?: return GoogleSignInOutcome.Cancelled
    val clientId = context.resolveGoogleWebClientId()
      ?: return GoogleSignInOutcome.Cancelled
    return try {
      val option = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
      val request = GetCredentialRequest.Builder()
        .addCredentialOption(option)
        .build()
      val credentialManager = CredentialManager.create(context)
      val credential = credentialManager.getCredential(activity, request).credential
      exchangeGoogleCredential(credential)
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      GoogleSignInOutcome.Cancelled
    }
  }

  suspend fun signInWithGoogleInteractive(context: Context): GoogleSignInOutcome {
    val activity = context.findActivity()
      ?: return GoogleSignInOutcome.Error("Unable to launch Google Sign-In without an Activity context.")
    val clientId = context.resolveGoogleWebClientId()
      ?: return GoogleSignInOutcome.Error("Google Sign-In is unavailable: add the Web OAuth client to google-services.json.")

    return try {
      val option = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
      val request = GetCredentialRequest.Builder()
        .addCredentialOption(option)
        .build()
      val credentialManager = CredentialManager.create(context)
      val credential = credentialManager.getCredential(activity, request).credential
      exchangeGoogleCredential(credential)
    } catch (e: GetCredentialCancellationException) {
      Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
      GoogleSignInOutcome.Cancelled
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e("Auth", "Google Sign-In failed", e)
      GoogleSignInOutcome.Error(e.localizedMessage ?: "Google Sign-In failed. Please try again.")
    }
  }

  private suspend fun exchangeGoogleCredential(credential: androidx.credentials.Credential): GoogleSignInOutcome {
    if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
      val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
      val authResult = auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
      val user = authResult.user
      return if (user != null) {
        GoogleSignInOutcome.Success(user)
      } else {
        GoogleSignInOutcome.Error("Authentication completed without a user account.")
      }
    }
    return GoogleSignInOutcome.Error("Unsupported credential type returned.")
  }

  suspend fun createCustomerWithEmailAndPassword(email: String, password: String): FirebaseUser {
    val result = auth.createUserWithEmailAndPassword(email.trim().lowercase(), password).await()
    return result.user ?: throw IllegalStateException("Account creation succeeded but user is null.")
  }

  suspend fun signInWithEmailAndPassword(email: String, password: String): FirebaseUser {
    val result = auth.signInWithEmailAndPassword(email.trim().lowercase(), password).await()
    return result.user ?: throw IllegalStateException("Sign-in succeeded but user is null.")
  }

  suspend fun sendPasswordResetEmail(email: String) {
    auth.sendPasswordResetEmail(email.trim().lowercase()).await()
  }

  /**
   * Resolves a Rider's registered sign-in email from a normalized phone number using a single-doc
   * lookup on `riderLoginLookup/{normalizedPhone}` (no list access allowed publicly).
   */
  suspend fun resolveRiderEmailByPhone(phoneRaw: String, db: FirebaseFirestore): String {
    val key = PhoneNormalizer.normalizeForLookup(phoneRaw)
      ?: throw IllegalArgumentException("Please enter a valid rider phone number.")
    val snap = db.collection(FirestoreCollections.RIDER_LOGIN_LOOKUP).document(key).get().await()
    if (!snap.exists()) {
      throw IllegalStateException("No rider account found with this phone number. Ask your plant owner to verify your phone number or sign in with your email.")
    }
    val active = snap.getBoolean("active") ?: true
    if (!active) {
      throw IllegalStateException("This rider account has been deactivated. Please contact your plant owner.")
    }
    val email = snap.getString("email")?.trim()?.lowercase().orEmpty()
    if (email.isBlank() || !email.contains("@")) {
      throw IllegalStateException("This rider phone number is not linked to a valid email address. Contact your plant owner.")
    }
    return email
  }

  suspend fun signOut(context: Context? = null) {
    withContext(NonCancellable) {
      if (context != null) {
        try {
          CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        } catch (e: Exception) {
          Log.w("Auth", "Failed to clear credential state: ${e.message}")
        }
      }
      auth.signOut()
    }
  }
}
