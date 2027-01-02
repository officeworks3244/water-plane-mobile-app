package com.example.firebase

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat

/**
 * Notification channel definitions for AquaFlow.
 *
 * Note on Android 8+ (API 26+) channel immutability: once a channel is registered on a device,
 * its sound and importance cannot be changed programmatically. To switch to a custom raw sound
 * later, add the audio file at `res/raw/aquaflow_notification.(mp3|wav|ogg)` and bump the
 * affected channel IDs (or reinstall/clear app data on test devices).
 */
object NotificationChannels {
  const val CHANNEL_ALERTS = "aquaflow_alerts"
  const val CHANNEL_ORDERS = "aquaflow_orders"
  const val CHANNEL_DELIVERIES = "aquaflow_deliveries"
  const val CHANNEL_PAYMENTS = "aquaflow_payments"
  const val CHANNEL_COMPLAINTS = "aquaflow_complaints"
  const val CHANNEL_URGENT = "aquaflow_urgent"
  const val CHANNEL_ANNOUNCEMENTS = "aquaflow_announcements"

  /** Optional raw audio filename reserved for a future user-supplied notification sound. */
  const val CUSTOM_SOUND_RAW_NAME = "aquaflow_notification"

  fun resolveNotificationSoundUri(context: Context): Uri? {
    val rawResId = context.resources.getIdentifier(
      CUSTOM_SOUND_RAW_NAME,
      "raw",
      context.packageName,
    )
    if (rawResId != 0) {
      return Uri.parse("android.resource://${context.packageName}/$rawResId")
    }
    return RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
  }

  fun ensureCreated(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    val manager = context.getSystemService(NotificationManager::class.java) ?: return
    val soundUri = resolveNotificationSoundUri(context)
    val audioAttributes = AudioAttributes.Builder()
      .setUsage(AudioAttributes.USAGE_NOTIFICATION)
      .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
      .build()

    val channels = listOf(
      NotificationChannel(
        CHANNEL_ALERTS,
        "Account & Plant Alerts",
        NotificationManager.IMPORTANCE_HIGH,
      ).apply {
        description = "Account updates, stock shortages, new registrations, and critical plant alerts."
        setSound(soundUri, audioAttributes)
        enableVibration(true)
      },
      NotificationChannel(
        CHANNEL_ORDERS,
        "Water Orders",
        NotificationManager.IMPORTANCE_HIGH,
      ).apply {
        description = "Order placements, confirmations, cancellations, and status updates."
        setSound(soundUri, audioAttributes)
        enableVibration(true)
      },
      NotificationChannel(
        CHANNEL_DELIVERIES,
        "Deliveries & Route Updates",
        NotificationManager.IMPORTANCE_HIGH,
      ).apply {
        description = "Rider assignments, out-for-delivery alerts, completed drop-offs, and missed delivery notices."
        setSound(soundUri, audioAttributes)
        enableVibration(true)
      },
      NotificationChannel(
        CHANNEL_PAYMENTS,
        "Payments & Monthly Bills",
        NotificationManager.IMPORTANCE_DEFAULT,
      ).apply {
        description = "Payment verification outcomes, cash collections, monthly billing statements, and reminders."
        setSound(soundUri, audioAttributes)
      },
      NotificationChannel(
        CHANNEL_COMPLAINTS,
        "Complaints & Support",
        NotificationManager.IMPORTANCE_HIGH,
      ).apply {
        description = "Customer complaints and owner resolution updates."
        setSound(soundUri, audioAttributes)
        enableVibration(true)
      },
      NotificationChannel(
        CHANNEL_URGENT,
        "Urgent Water Requests",
        NotificationManager.IMPORTANCE_HIGH,
      ).apply {
        description = "Urgent bottle refill requests, rider dispatch, and fulfillment alerts."
        setSound(soundUri, audioAttributes)
        enableVibration(true)
      },
      NotificationChannel(
        CHANNEL_ANNOUNCEMENTS,
        "Important Announcements",
        NotificationManager.IMPORTANCE_DEFAULT,
      ).apply {
        description = "Plant-wide notices and schedule announcements for customers and riders."
        setSound(soundUri, audioAttributes)
      },
    )

    manager.createNotificationChannels(channels)
  }

  fun channelForCategory(category: String?): String = when (category?.lowercase()?.trim()) {
    "urgent_requests", "urgent" -> CHANNEL_URGENT
    "complaints" -> CHANNEL_COMPLAINTS
    "orders" -> CHANNEL_ORDERS
    "deliveries" -> CHANNEL_DELIVERIES
    "payments", "handover", "billing", "cash_collections", "reminders" -> CHANNEL_PAYMENTS
    "announcements", "announcement" -> CHANNEL_ANNOUNCEMENTS
    "stock", "inventory" -> CHANNEL_ALERTS
    else -> CHANNEL_ALERTS
  }

  fun priorityForChannel(channelId: String): Int = when (channelId) {
    CHANNEL_PAYMENTS, CHANNEL_ANNOUNCEMENTS -> NotificationCompat.PRIORITY_DEFAULT
    else -> NotificationCompat.PRIORITY_HIGH
  }
}
