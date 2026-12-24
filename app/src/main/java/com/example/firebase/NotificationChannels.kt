package com.example.firebase

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build

object NotificationChannels {
  const val CHANNEL_ALERTS = "aquaflow_alerts"
  const val CHANNEL_ORDERS = "aquaflow_orders"
  const val CHANNEL_DELIVERIES = "aquaflow_deliveries"
  const val CHANNEL_PAYMENTS = "aquaflow_payments"
  const val CHANNEL_COMPLAINTS = "aquaflow_complaints"
  const val CHANNEL_URGENT = "aquaflow_urgent"

  fun ensureCreated(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    val manager = context.getSystemService(NotificationManager::class.java) ?: return

    val channels = listOf(
      NotificationChannel(
        CHANNEL_ALERTS,
        "Account & Plant Alerts",
        NotificationManager.IMPORTANCE_HIGH,
      ).apply {
        description = "Account updates, new registrations, and critical plant alerts."
      },
      NotificationChannel(
        CHANNEL_ORDERS,
        "Water Orders",
        NotificationManager.IMPORTANCE_HIGH,
      ).apply {
        description = "Order placements, assignments, and status updates."
      },
      NotificationChannel(
        CHANNEL_DELIVERIES,
        "Deliveries & Route Updates",
        NotificationManager.IMPORTANCE_HIGH,
      ).apply {
        description = "Out-for-delivery alerts, completed drop-offs, and missed delivery notices."
      },
      NotificationChannel(
        CHANNEL_PAYMENTS,
        "Payments & Monthly Bills",
        NotificationManager.IMPORTANCE_DEFAULT,
      ).apply {
        description = "Payment verification outcomes, digital proofs, and monthly billing statements."
      },
      NotificationChannel(
        CHANNEL_COMPLAINTS,
        "Complaints & Support",
        NotificationManager.IMPORTANCE_HIGH,
      ).apply {
        description = "Customer complaints and owner resolution updates."
      },
      NotificationChannel(
        CHANNEL_URGENT,
        "Urgent Water Requests",
        NotificationManager.IMPORTANCE_HIGH,
      ).apply {
        description = "Urgent bottle refill requests, rider dispatch, and fulfillment alerts."
      },
    )

    manager.createNotificationChannels(channels)
  }

  fun channelForCategory(category: String?): String = when (category?.lowercase()?.trim()) {
    "urgent_requests", "urgent" -> CHANNEL_URGENT
    "complaints" -> CHANNEL_COMPLAINTS
    "orders" -> CHANNEL_ORDERS
    "deliveries" -> CHANNEL_DELIVERIES
    "payments", "handover" -> CHANNEL_PAYMENTS
    else -> CHANNEL_ALERTS
  }
}
