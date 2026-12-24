package com.example.models

enum class DeliveryStatus(val label: String) {
  SCHEDULED("Scheduled"),
  OUT_FOR_DELIVERY("Out for Delivery"),
  DELIVERED("Delivered"),
  PENDING("Pending"),
}

enum class PaymentPlan(val label: String) {
  DAILY("Daily Plan"),
  MONTHLY("Monthly Plan"),
}

enum class ActivityType {
  DELIVERY,
  PAYMENT,
  BOTTLE_RETURN,
}

enum class CustomerTab(val route: String, val label: String) {
  HOME("customer_home", "Home"),
  ORDERS("customer_orders", "Orders"),
  PAYMENTS("customer_payments", "Payments"),
  HISTORY("customer_history", "History"),
  PROFILE("customer_profile", "Profile"),
}

enum class HistoryFilter {
  ALL,
  DELIVERIES,
  PAYMENTS,
}

data class TodayDelivery(
  val bottleCount: Int,
  val bottleSizeLiters: Int,
  val timeSlot: String,
  val status: DeliveryStatus,
  val riderLabel: String,
)

data class BottleAccountSummary(
  val dailyQuantity: Int,
  val extraBottlesHeld: Int,
  val pendingEmptyBottles: Int,
  val accountBalanceDisplay: String,
)

data class PaymentSummary(
  val outstandingDisplay: String,
  val advanceDisplay: String,
  val paymentPlan: PaymentPlan,
  val billingPeriodLabel: String,
)

data class RecentActivity(
  val id: String,
  val type: ActivityType,
  val title: String,
  val subtitle: String,
  val dateLabel: String,
  val metricLabel: String,
  val statusLabel: String,
)

data class CustomerNotification(
  val id: String,
  val title: String,
  val body: String,
  val timeAgo: String,
  val isUnread: Boolean,
  val category: String = "",
  val relatedId: String = "",
  val targetTab: String = "",
  val eventType: String = "",
)

data class CustomerProfilePreview(
  val customerName: String,
  val accountCode: String,
  val address: String,
  val phone: String,
  val paymentPlan: PaymentPlan,
)

data class CustomerDashboardSnapshot(
  val isSamplePreviewData: Boolean,
  val profile: CustomerProfilePreview,
  val todayDelivery: TodayDelivery,
  val bottleSummary: BottleAccountSummary,
  val paymentSummary: PaymentSummary,
  val recentActivities: List<RecentActivity>,
  val notifications: List<CustomerNotification>,
)
