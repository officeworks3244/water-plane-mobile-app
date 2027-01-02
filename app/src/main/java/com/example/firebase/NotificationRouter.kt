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
  val recipientUid: String = "",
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
  const val EXTRA_RECIPIENT_UID = "recipientUid"

  fun fromIntent(intent: Intent?): PendingNotificationNav? {
    if (intent == null) return null
    val extras = intent.extras ?: return null
    val notificationId = extras.getString(EXTRA_NOTIFICATION_ID)?.trim().orEmpty()
    val category = extras.getString(EXTRA_CATEGORY)?.trim().orEmpty()
    val eventType = extras.getString(EXTRA_EVENT_TYPE)?.trim().orEmpty()
    val relatedId = extras.getString(EXTRA_RELATED_ID)?.trim().orEmpty()
    val targetRole = extras.getString(EXTRA_TARGET_ROLE)?.trim().orEmpty()
    val targetTab = extras.getString(EXTRA_TARGET_TAB)?.trim().orEmpty()
    val recipientUid = extras.getString(EXTRA_RECIPIENT_UID)?.trim().orEmpty()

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
      recipientUid = recipientUid,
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
      putExtra(EXTRA_RECIPIENT_UID, nav.recipientUid)
    }

  /**
   * Prevents displaying or navigating to a private notification belonging to a different
   * authenticated user or portal role (e.g. after switching accounts on a shared device).
   */
  fun matchesSession(
    currentUid: String?,
    currentRole: String?,
    recipientUid: String?,
    targetRole: String?,
  ): Boolean {
    val cleanCurrentUid = currentUid?.trim().orEmpty()
    if (cleanCurrentUid.isEmpty()) return false

    val cleanRecipientUid = recipientUid?.trim().orEmpty()
    if (cleanRecipientUid.isNotEmpty() && cleanRecipientUid != cleanCurrentUid) {
      return false
    }

    val cleanTargetRole = targetRole?.lowercase()?.trim().orEmpty()
    val cleanCurrentRole = currentRole?.lowercase()?.trim().orEmpty()
    if (cleanTargetRole.isEmpty() || cleanCurrentRole.isEmpty() || cleanTargetRole == "all") {
      return true
    }
    val targetIsOwnerOrAdmin = cleanTargetRole == "owner" || cleanTargetRole == "admin"
    val currentIsOwnerOrAdmin = cleanCurrentRole == "owner" || cleanCurrentRole == "admin"
    return (targetIsOwnerOrAdmin && currentIsOwnerOrAdmin) || cleanTargetRole == cleanCurrentRole
  }

  fun resolveOwnerTab(targetTab: String, category: String): OwnerConsoleTab =
    when (targetTab.lowercase().trim()) {
      "complaints", "urgent", "urgent_requests" -> OwnerConsoleTab.COMPLAINTS
      "orders" -> OwnerConsoleTab.ORDERS
      "deliveries" -> OwnerConsoleTab.DELIVERIES
      "approvals" -> OwnerConsoleTab.APPROVALS
      "customers" -> OwnerConsoleTab.CUSTOMERS
      "riders" -> OwnerConsoleTab.RIDERS
      "handover", "cash_collections" -> OwnerConsoleTab.HANDOVER
      "billing", "payments", "reminders" -> OwnerConsoleTab.BILLING
      "ledger" -> OwnerConsoleTab.LEDGER
      "stock", "inventory", "daily_stock" -> OwnerConsoleTab.STOCK
      "announcements", "announcement", "dashboard" -> OwnerConsoleTab.DASHBOARD
      else -> when (category.lowercase().trim()) {
        "complaints", "urgent_requests" -> OwnerConsoleTab.COMPLAINTS
        "orders" -> OwnerConsoleTab.ORDERS
        "deliveries" -> OwnerConsoleTab.DELIVERIES
        "payments" -> OwnerConsoleTab.APPROVALS
        "handover", "cash_collections" -> OwnerConsoleTab.HANDOVER
        "billing", "reminders" -> OwnerConsoleTab.BILLING
        "customers" -> OwnerConsoleTab.CUSTOMERS
        "riders" -> OwnerConsoleTab.RIDERS
        "stock", "inventory" -> OwnerConsoleTab.STOCK
        "announcements", "announcement" -> OwnerConsoleTab.DASHBOARD
        else -> OwnerConsoleTab.DASHBOARD
      }
    }

  fun resolveRiderTab(targetTab: String, category: String): RiderTab =
    when (targetTab.lowercase().trim()) {
      "deliveries" -> RiderTab.DELIVERIES
      "stock", "inventory" -> RiderTab.STOCK
      "duty", "profile", "cash_collections", "handover" -> RiderTab.PROFILE
      "dashboard", "announcements", "announcement" -> RiderTab.DASHBOARD
      else -> when (category.lowercase().trim()) {
        "orders", "deliveries", "urgent_requests" -> RiderTab.DELIVERIES
        "handover", "cash_collections" -> RiderTab.PROFILE
        "stock", "inventory" -> RiderTab.STOCK
        else -> RiderTab.DASHBOARD
      }
    }

  fun resolveCustomerTab(targetTab: String, category: String): CustomerTab =
    when (targetTab.lowercase().trim()) {
      "orders", "urgent", "urgent_requests" -> CustomerTab.ORDERS
      "payments", "billing", "reminders" -> CustomerTab.PAYMENTS
      "history", "complaints" -> CustomerTab.HISTORY
      "profile", "account" -> CustomerTab.PROFILE
      "home", "announcements", "announcement" -> CustomerTab.HOME
      else -> when (category.lowercase().trim()) {
        "orders", "urgent_requests", "urgent" -> CustomerTab.ORDERS
        "payments", "billing", "reminders", "cash_collections" -> CustomerTab.PAYMENTS
        "complaints", "deliveries" -> CustomerTab.HISTORY
        "account" -> CustomerTab.PROFILE
        else -> CustomerTab.HOME
      }
    }
}
