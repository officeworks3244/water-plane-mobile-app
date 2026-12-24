package com.example.firebase

import android.content.Context
import android.util.Log
import com.example.models.FirestoreCollections
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

interface NotificationTokenService {
  suspend fun registerDeviceToken(
    uid: String,
    token: String,
    appRole: String = "customer",
  ): Result<Unit>

  suspend fun syncCurrentFcmToken(
    uid: String,
    appRole: String = "customer",
  ): Result<Unit>

  suspend fun clearDeviceToken(uid: String): Result<Unit>
}

interface MediaStorageService {
  suspend fun uploadProfileImage(uid: String, localUriString: String): Result<String>
}

/**
 * Multi-device FCM token persistence stored strictly under users/{uid}/fcmTokens/{deviceId}
 * in the named Firestore plant database.
 */
class FirestoreNotificationTokenService(
  private val context: Context,
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth,
) : NotificationTokenService {

  private val prefs by lazy {
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  }

  fun getOrCreateDeviceId(): String = getOrCreateDeviceId(context)

  fun cacheLastKnownRole(appRole: String) {
    val normalized = normalizeRole(appRole)
    prefs.edit().putString(KEY_LAST_ROLE, normalized).apply()
  }

  fun getLastKnownRole(): String =
    prefs.getString(KEY_LAST_ROLE, "customer")?.let(::normalizeRole) ?: "customer"

  fun cacheLastToken(token: String) {
    val clean = token.trim()
    if (clean.isNotEmpty()) {
      prefs.edit().putString(KEY_LAST_TOKEN, clean).apply()
    }
  }

  override suspend fun registerDeviceToken(
    uid: String,
    token: String,
    appRole: String,
  ): Result<Unit> {
    val cleanUid = uid.trim()
    val cleanToken = token.trim()
    if (cleanUid.isEmpty() || cleanToken.length < 10) {
      return Result.failure(IllegalArgumentException("Valid UID and FCM token are required."))
    }
    if (auth.currentUser?.uid != cleanUid) {
      return Result.failure(SecurityException("Cannot register FCM token for another user."))
    }

    val normalizedRole = normalizeRole(appRole)
    cacheLastKnownRole(normalizedRole)
    cacheLastToken(cleanToken)

    val deviceId = getOrCreateDeviceId()
    val tokenDocRef = db.collection(FirestoreCollections.USERS)
      .document(cleanUid)
      .collection(SUBCOLLECTION_FCM_TOKENS)
      .document(deviceId)

    return try {
      val existing = runCatching { tokenDocRef.get().await() }.getOrNull()
      val payload = hashMapOf<String, Any>(
        "uid" to cleanUid,
        "deviceId" to deviceId,
        "token" to cleanToken.take(4096),
        "platform" to "android",
        "appRole" to normalizedRole,
        "active" to true,
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      if (existing == null || !existing.exists()) {
        payload["createdAt"] = FieldValue.serverTimestamp()
      }
      tokenDocRef.set(payload, com.google.firebase.firestore.SetOptions.merge()).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.w(TAG, "Failed to persist FCM token for uid=$cleanUid", e)
      Result.failure(e)
    }
  }

  override suspend fun syncCurrentFcmToken(
    uid: String,
    appRole: String,
  ): Result<Unit> {
    return try {
      val token = runCatching { FirebaseMessaging.getInstance().token.await() }.getOrNull()
        ?.takeIf { it.isNotBlank() }
        ?: prefs.getString(KEY_LAST_TOKEN, null)
        ?: return Result.success(Unit)
      registerDeviceToken(uid = uid, token = token, appRole = appRole)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.w(TAG, "Unable to fetch/sync current FCM token", e)
      Result.failure(e)
    }
  }

  override suspend fun clearDeviceToken(uid: String): Result<Unit> {
    val cleanUid = uid.trim()
    if (cleanUid.isEmpty()) return Result.success(Unit)
    val deviceId = prefs.getString(KEY_DEVICE_ID, null)?.trim()
    if (deviceId.isNullOrEmpty()) return Result.success(Unit)

    return try {
      db.collection(FirestoreCollections.USERS)
        .document(cleanUid)
        .collection(SUBCOLLECTION_FCM_TOKENS)
        .document(deviceId)
        .delete()
        .await()
      prefs.edit().remove(KEY_LAST_ROLE).apply()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.w(TAG, "Failed to remove device FCM token on sign-out for uid=$cleanUid", e)
      Result.failure(e)
    }
  }

  private fun normalizeRole(raw: String): String = when (raw.lowercase().trim()) {
    "owner" -> "owner"
    "admin" -> "admin"
    "rider" -> "rider"
    else -> "customer"
  }

  companion object {
    private const val TAG = "AquaFcmTokenSvc"
    private const val PREFS_NAME = "aquaflow_fcm_prefs"
    private const val KEY_DEVICE_ID = "device_installation_id"
    private const val KEY_LAST_TOKEN = "last_known_fcm_token"
    private const val KEY_LAST_ROLE = "last_known_app_role"
    const val SUBCOLLECTION_FCM_TOKENS = "fcmTokens"

    fun getOrCreateDeviceId(context: Context): String {
      val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      val existing = prefs.getString(KEY_DEVICE_ID, null)?.trim()
      if (!existing.isNullOrBlank()) return existing
      val created = "dev_${UUID.randomUUID().toString().replace("-", "").take(24)}"
      prefs.edit().putString(KEY_DEVICE_ID, created).apply()
      return created
    }
  }
}

class UnconfiguredNotificationTokenService : NotificationTokenService {
  override suspend fun registerDeviceToken(uid: String, token: String, appRole: String): Result<Unit> =
    Result.failure(UnsupportedOperationException("Push notifications are currently unavailable."))

  override suspend fun syncCurrentFcmToken(uid: String, appRole: String): Result<Unit> =
    Result.success(Unit)

  override suspend fun clearDeviceToken(uid: String): Result<Unit> =
    Result.success(Unit)
}

class UnconfiguredMediaStorageService : MediaStorageService {
  override suspend fun uploadProfileImage(uid: String, localUriString: String): Result<String> =
    Result.failure(UnsupportedOperationException("Media upload is currently unavailable."))
}
