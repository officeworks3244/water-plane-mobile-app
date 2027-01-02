package com.example.firebase

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.R
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Handles real FCM token refreshes and incoming push messages across foreground,
 * background, and notification-tap launch states.
 */
class AquaFirebaseMessagingService : FirebaseMessagingService() {

  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  override fun onCreate() {
    super.onCreate()
    NotificationChannels.ensureCreated(applicationContext)
  }

  override fun onDestroy() {
    serviceScope.cancel()
    super.onDestroy()
  }

  override fun onNewToken(token: String) {
    super.onNewToken(token)
    val db = FirebaseProvider.firestore(applicationContext)
    val auth = FirebaseProvider.auth()
    val tokenService = FirestoreNotificationTokenService(applicationContext, db, auth)
    tokenService.cacheLastToken(token)

    val currentUser = auth.currentUser ?: return
    val cachedRole = tokenService.getCachedRoleForUid(currentUser.uid) ?: return
    serviceScope.launch {
      tokenService.registerDeviceToken(
        uid = currentUser.uid,
        token = token,
        appRole = cachedRole,
      ).onFailure { err ->
        Log.w(TAG, "onNewToken Firestore registration failed", err)
      }
    }
  }

  override fun onMessageReceived(message: RemoteMessage) {
    super.onMessageReceived(message)
    NotificationChannels.ensureCreated(applicationContext)

    val data = message.data
    val title = message.notification?.title?.takeIf { it.isNotBlank() }
      ?: data["title"]?.takeIf { it.isNotBlank() }
      ?: getString(R.string.app_name)
    val body = message.notification?.body?.takeIf { it.isNotBlank() }
      ?: data["body"]?.takeIf { it.isNotBlank() }
      ?: return

    val notificationId = data[NotificationRouter.EXTRA_NOTIFICATION_ID].orEmpty()
    val category = data[NotificationRouter.EXTRA_CATEGORY].orEmpty()
    val eventType = data[NotificationRouter.EXTRA_EVENT_TYPE].orEmpty()
    val relatedId = data[NotificationRouter.EXTRA_RELATED_ID].orEmpty()
    val targetRole = data[NotificationRouter.EXTRA_TARGET_ROLE].orEmpty()
    val targetTab = data[NotificationRouter.EXTRA_TARGET_TAB].orEmpty()
    val recipientUid = data[NotificationRouter.EXTRA_RECIPIENT_UID].orEmpty()

    val auth = runCatching { FirebaseProvider.auth() }.getOrNull()
    val currentUid = auth?.currentUser?.uid
    val cachedRole = FirestoreNotificationTokenService.getCachedRoleForUid(applicationContext, currentUid)

    if (!NotificationRouter.matchesSession(currentUid, cachedRole, recipientUid, targetRole)) {
      Log.d(TAG, "Skipping push notification not matching active session (role=$targetRole)")
      return
    }

    val dedupKey = buildDedupKey(
      notificationId = notificationId,
      messageId = message.messageId,
      title = title,
      body = body,
      relatedId = relatedId,
      eventType = eventType,
    )
    if (shouldSkipDuplicate(applicationContext, dedupKey)) {
      Log.d(TAG, "Skipping duplicate notification key=$dedupKey")
      return
    }

    if (!NotificationPermissionState.isPermissionGranted(this)) {
      return
    }

    val navPayload = PendingNotificationNav(
      notificationId = notificationId,
      category = category,
      eventType = eventType,
      relatedId = relatedId,
      targetRole = targetRole,
      targetTab = targetTab,
      recipientUid = recipientUid,
    )
    val launchIntent = NotificationRouter.toLaunchIntent(applicationContext, navPayload)
    val requestCode = (notificationId.ifEmpty { relatedId.ifEmpty { title } }).hashCode()
    val pendingIntent = PendingIntent.getActivity(
      applicationContext,
      requestCode,
      launchIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val channelId = NotificationChannels.channelForCategory(category)
    val notification = NotificationCompat.Builder(applicationContext, channelId)
      .setSmallIcon(R.drawable.ic_launcher_foreground)
      .setContentTitle(title)
      .setContentText(body)
      .setStyle(NotificationCompat.BigTextStyle().bigText(body))
      .setPriority(NotificationChannels.priorityForChannel(channelId))
      .setSound(NotificationChannels.resolveNotificationSoundUri(applicationContext))
      .setOnlyAlertOnce(true)
      .setAutoCancel(true)
      .setContentIntent(pendingIntent)
      .build()

    try {
      NotificationManagerCompat.from(applicationContext).notify(requestCode, notification)
    } catch (e: SecurityException) {
      Log.w(TAG, "Notification permission revoked before notify()", e)
    }
  }

  companion object {
    private const val TAG = "AquaFirebaseMessaging"
    private const val DEDUP_PREFS = "aquaflow_notif_dedup"
    private const val KEY_RECENT_IDS = "recent_ids"
    private const val DEDUP_WINDOW_MS = 5 * 60 * 1000L
    private const val MAX_TRACKED_IDS = 50

    internal fun buildDedupKey(
      notificationId: String,
      messageId: String?,
      title: String,
      body: String,
      relatedId: String,
      eventType: String,
    ): String {
      return notificationId.trim().ifEmpty {
        messageId?.trim().orEmpty().ifEmpty {
          "$title|$body|$relatedId|$eventType"
        }
      }
    }

    private fun hashDedupKey(key: String): String {
      val digest = java.security.MessageDigest.getInstance("SHA-256")
        .digest(key.toByteArray(Charsets.UTF_8))
      return buildString(digest.size * 2) {
        for (b in digest) {
          val v = b.toInt() and 0xFF
          append("0123456789abcdef"[v ushr 4])
          append("0123456789abcdef"[v and 0x0F])
        }
      }.take(32)
    }

    /**
     * Returns true if [notificationId] was already shown within the deduplication window.
     * Persisted in SharedPreferences so process restarts do not replay sound/alerts.
     */
    fun shouldSkipDuplicate(
      context: Context,
      notificationId: String,
      nowMillis: Long = System.currentTimeMillis(),
    ): Boolean {
      val cleanId = notificationId.trim()
      if (cleanId.isEmpty()) return false
      val hashedId = hashDedupKey(cleanId)
      val prefs = context.applicationContext.getSharedPreferences(DEDUP_PREFS, Context.MODE_PRIVATE)
      val raw = prefs.getString(KEY_RECENT_IDS, "").orEmpty()
      val entries = raw.split(";")
        .mapNotNull { entry ->
          val parts = entry.split(":", limit = 2)
          if (parts.size != 2) return@mapNotNull null
          val ts = parts[1].toLongOrNull() ?: return@mapNotNull null
          if (nowMillis - ts > DEDUP_WINDOW_MS) return@mapNotNull null
          parts[0] to ts
        }
        .toMutableList()

      if (entries.any { it.first == hashedId }) {
        return true
      }
      entries.add(hashedId to nowMillis)
      val trimmed = entries.takeLast(MAX_TRACKED_IDS)
      val serialized = trimmed.joinToString(";") { "${it.first}:${it.second}" }
      prefs.edit().putString(KEY_RECENT_IDS, serialized).apply()
      return false
    }

    fun clearRecentCache(context: Context) {
      context.applicationContext
        .getSharedPreferences(DEDUP_PREFS, Context.MODE_PRIVATE)
        .edit()
        .clear()
        .apply()
    }
  }
}
