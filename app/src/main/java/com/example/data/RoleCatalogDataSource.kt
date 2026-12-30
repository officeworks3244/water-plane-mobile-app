package com.example.data

import com.example.models.RoleCatalogItem
import com.example.models.UserRole

class RoleCatalogDataSource {
  /**
   * Public role selector strictly shows Customer and Rider only.
   * Admin/Owner access is hidden behind 7 taps on the brand logo.
   */
  fun getRoles(): List<RoleCatalogItem> = listOf(
    RoleCatalogItem(
      role = UserRole.CUSTOMER,
      capabilities = listOf("Order Water", "1-Hour Delivery", "Bills & History"),
    ),
    RoleCatalogItem(
      role = UserRole.RIDER,
      capabilities = listOf("Start Duty", "Today's Deliveries", "Bottle Returns"),
    ),
  )
}
