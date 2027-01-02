package com.example.firebase

import android.content.Context
import android.util.Log
import androidx.core.app.NotificationManagerCompat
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

  fun cacheLastKnownRole(appRole: String, uid: String? = null) {
    cacheLastKnownRole(context, appRole, uid)
  }

  fun getCachedRoleForUid(uid: String?): String? =
    getCachedRoleForUid(context, uid)

  fun getCachedRoleOrNull(): String? =
    prefs.getString(KEY_LAST_ROLE, null)?.trim()?.takeIf { it.isNotEmpty() }?.let(::normalizeRole)

  fun getLastKnownRole(): String =
    getCachedRoleOrNull() ?: "customer"

  fun cacheLastToken(token: String) {
    cacheLastToken(context, token)
  }

  fun getLastCachedToken(): String? =
    getLastCachedToken(context)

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
    cacheLastKnownRole(normalizedRole, uid = cleanUid)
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
    val deviceId = prefs.getString(KEY_DEVICE_ID, null)?.trim()

    // Always clear local cached session state and displayed OS notifications so account
    // switching on a shared device never leaves private notifications visible.
    clearLocalNotificationState(context)

    val deleteResult = if (cleanUid.isNotEmpty() && !deviceId.isNullOrEmpty()) {
      try {
        db.collection(FirestoreCollections.USERS)
          .document(cleanUid)
          .collection(SUBCOLLECTION_FCM_TOKENS)
          .document(deviceId)
          .delete()
          .await()
        Result.success(Unit)
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.w(TAG, "Failed to remove device FCM token on sign-out for uid=$cleanUid", e)
        Result.failure(e)
      }
    } else {
      Result.success(Unit)
    }

    runCatching { FirebaseMessaging.getInstance().deleteToken().await() }
    return deleteResult
  }

  companion object {
    private const val TAG = "AquaFcmTokenSvc"
    private const val PREFS_NAME = "aquaflow_fcm_prefs"
    private const val KEY_DEVICE_ID = "device_installation_id"
    private const val KEY_LAST_TOKEN = "last_known_fcm_token"
    private const val KEY_LAST_ROLE = "last_known_app_role"
    private const val KEY_LAST_UID = "last_known_fcm_uid"
    const val SUBCOLLECTION_FCM_TOKENS = "fcmTokens"

    internal fun normalizeRole(raw: String): String = when (raw.lowercase().trim()) {
      "owner" -> "owner"
      "admin" -> "admin"
      "rider" -> "rider"
      else -> "customer"
    }

    fun getOrCreateDeviceId(context: Context): String {
      val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      val existing = prefs.getString(KEY_DEVICE_ID, null)?.trim()
      if (!existing.isNullOrBlank()) return existing
      val created = "dev_${UUID.randomUUID().toString().replace("-", "").take(24)}"
      prefs.edit().putString(KEY_DEVICE_ID, created).apply()
      return created
    }

    fun cacheLastKnownRole(context: Context, appRole: String, uid: String? = null) {
      val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      val normalized = normalizeRole(appRole)
      prefs.edit().apply {
        putString(KEY_LAST_ROLE, normalized)
        if (!uid.isNullOrBlank()) {
          putString(KEY_LAST_UID, uid.trim())
        }
      }.apply()
    }

    fun getCachedRoleForUid(context: Context, uid: String?): String? {
      val cleanUid = uid?.trim().orEmpty()
      if (cleanUid.isEmpty()) return null
      val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      val cachedUid = prefs.getString(KEY_LAST_UID, null)?.trim().orEmpty()
      if (cachedUid != cleanUid) return null
      return prefs.getString(KEY_LAST_ROLE, null)?.trim()?.takeIf { it.isNotEmpty() }?.let(::normalizeRole)
    }

    fun cacheLastToken(context: Context, token: String) {
      val clean = token.trim()
      if (clean.isNotEmpty()) {
        context.applicationContext
          .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
          .edit()
          .putString(KEY_LAST_TOKEN, clean)
          .apply()
      }
    }

    fun getLastCachedToken(context: Context): String? =
      context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .getString(KEY_LAST_TOKEN, null)
        ?.trim()
        ?.takeIf { it.isNotEmpty() }

    /**
     * Clears cached role/uid/token, foreground deduplication cache, and displayed OS notifications.
     */
    fun clearLocalNotificationState(context: Context) {
      val appCtx = context.applicationContext
      appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .remove(KEY_LAST_ROLE)
        .remove(KEY_LAST_UID)
        .remove(KEY_LAST_TOKEN)
        .apply()
      AquaFirebaseMessagingService.clearRecentCache(appCtx)
      runCatching { NotificationManagerCompat.from(appCtx).cancelAll() }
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
