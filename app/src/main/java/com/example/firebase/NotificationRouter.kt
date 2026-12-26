package com.example.firebase

import android.content.Context
import android.content.Intent
import com.example.MainActivity
import com.example.models.CustomerTab
import com.example.models.RiderTab
import com.example.viewmodels.OwnerConsoleTab

data class PendingNotificationNav(
  val notificationId: String = "",
  val category: String = "",
  val eventType: String = "",
  val relatedId: String = "",
  val targetRole: String = "",
  val targetTab: String = "",
  val receivedAtMillis: Long = System.currentTimeMillis(),
)

object NotificationRouter {
  const val ACTION_OPEN_NOTIFICATION = "OPEN_AQUAFLOW_NOTIFICATION"
  const val EXTRA_NOTIFICATION_ID = "notificationId"
  const val EXTRA_CATEGORY = "category"
  const val EXTRA_EVENT_TYPE = "eventType"
  const val EXTRA_RELATED_ID = "relatedId"
  const val EXTRA_TARGET_ROLE = "targetRole"
  const val EXTRA_TARGET_TAB = "targetTab"

  fun fromIntent(intent: Intent?): PendingNotificationNav? {
    if (intent == null) return null
    val extras = intent.extras ?: return null
    val notificationId = extras.getString(EXTRA_NOTIFICATION_ID)?.trim().orEmpty()
    val category = extras.getString(EXTRA_CATEGORY)?.trim().orEmpty()
    val eventType = extras.getString(EXTRA_EVENT_TYPE)?.trim().orEmpty()
    val relatedId = extras.getString(EXTRA_RELATED_ID)?.trim().orEmpty()
    val targetRole = extras.getString(EXTRA_TARGET_ROLE)?.trim().orEmpty()
    val targetTab = extras.getString(EXTRA_TARGET_TAB)?.trim().orEmpty()

    if (notificationId.isEmpty() && category.isEmpty() && relatedId.isEmpty() && targetTab.isEmpty()) {
      return null
    }
    return PendingNotificationNav(
      notificationId = notificationId,
      category = category,
      eventType = eventType,
      relatedId = relatedId,
      targetRole = targetRole,
      targetTab = targetTab,
    )
  }

  fun toLaunchIntent(context: Context, nav: PendingNotificationNav): Intent =
    Intent(context, MainActivity::class.java).apply {
      action = ACTION_OPEN_NOTIFICATION
      flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
      putExtra(EXTRA_NOTIFICATION_ID, nav.notificationId)
      putExtra(EXTRA_CATEGORY, nav.category)
      putExtra(EXTRA_EVENT_TYPE, nav.eventType)
      putExtra(EXTRA_RELATED_ID, nav.relatedId)
      putExtra(EXTRA_TARGET_ROLE, nav.targetRole)
      putExtra(EXTRA_TARGET_TAB, nav.targetTab)
    }

  fun resolveOwnerTab(targetTab: String, category: String): OwnerConsoleTab =
    when (targetTab.lowercase().trim()) {
      "complaints", "urgent", "urgent_requests" -> OwnerConsoleTab.COMPLAINTS
      "orders" -> OwnerConsoleTab.ORDERS
      "deliveries" -> OwnerConsoleTab.DELIVERIES
      "approvals" -> OwnerConsoleTab.APPROVALS
      "customers" -> OwnerConsoleTab.CUSTOMERS
      "riders" -> OwnerConsoleTab.RIDERS
      "handover" -> OwnerConsoleTab.HANDOVER
      "billing", "payments" -> OwnerConsoleTab.BILLING
      "ledger" -> OwnerConsoleTab.LEDGER
      else -> when (category.lowercase().trim()) {
        "complaints", "urgent_requests" -> OwnerConsoleTab.COMPLAINTS
        "orders" -> OwnerConsoleTab.ORDERS
        "deliveries" -> OwnerConsoleTab.DELIVERIES
        "payments" -> OwnerConsoleTab.APPROVALS
        "handover" -> OwnerConsoleTab.HANDOVER
        "customers" -> OwnerConsoleTab.CUSTOMERS
        "riders" -> OwnerConsoleTab.RIDERS
        else -> OwnerConsoleTab.DASHBOARD
      }
    }

  fun resolveRiderTab(targetTab: String, category: String): RiderTab =
    when (targetTab.lowercase().trim()) {
      "deliveries" -> RiderTab.DELIVERIES
      "stock" -> RiderTab.STOCK
      "duty", "profile" -> RiderTab.PROFILE
      "dashboard" -> RiderTab.DASHBOARD
      else -> when (category.lowercase().trim()) {
        "orders", "deliveries", "urgent_requests" -> RiderTab.DELIVERIES
        "handover" -> RiderTab.PROFILE
        else -> RiderTab.DASHBOARD
      }
    }

  fun resolveCustomerTab(targetTab: String, category: String): CustomerTab =
    when (targetTab.lowercase().trim()) {
      "orders", "urgent", "urgent_requests" -> CustomerTab.ORDERS
      "payments" -> CustomerTab.PAYMENTS
      "history", "complaints" -> CustomerTab.HISTORY
      "profile", "account" -> CustomerTab.PROFILE
      else -> when (category.lowercase().trim()) {
        "orders", "urgent_requests", "urgent" -> CustomerTab.ORDERS
        "payments" -> CustomerTab.PAYMENTS
        "complaints", "deliveries" -> CustomerTab.HISTORY
        "account" -> CustomerTab.PROFILE
        else -> CustomerTab.HOME
      }
    }
}
