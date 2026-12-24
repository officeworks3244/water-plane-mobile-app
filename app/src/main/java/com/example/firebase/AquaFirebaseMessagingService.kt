package com.example.firebase

import android.Manifest
import android.app.PendingIntent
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
    serviceScope.launch {
      val cachedRole = tokenService.getLastKnownRole()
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

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val granted = ContextCompat.checkSelfPermission(
        this,
        Manifest.permission.POST_NOTIFICATIONS,
      ) == PackageManager.PERMISSION_GRANTED
      if (!granted) {
        return
      }
    }

    val navPayload = PendingNotificationNav(
      notificationId = notificationId,
      category = category,
      eventType = eventType,
      relatedId = relatedId,
      targetRole = targetRole,
      targetTab = targetTab,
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
      .setPriority(NotificationCompat.PRIORITY_HIGH)
      .setAutoCancel(true)
      .setContentIntent(pendingIntent)
      .build()

    NotificationManagerCompat.from(applicationContext).notify(requestCode, notification)
  }

  companion object {
    private const val TAG = "AquaFirebaseMessaging"
  }
}
