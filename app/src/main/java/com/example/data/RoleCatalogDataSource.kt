package com.example.data

import com.example.models.RoleCatalogItem
import com.example.models.UserRole

class RoleCatalogDataSource {
  fun getRoles(): List<RoleCatalogItem> = listOf(
    RoleCatalogItem(
      role = UserRole.CUSTOMER,
      capabilities = listOf("Refill Orders", "Delivery Tracking", "Bottle Deposit"),
    ),
    RoleCatalogItem(
      role = UserRole.RIDER,
      capabilities = listOf("Route Manifest", "Jar Returns", "Proof of Delivery"),
    ),
    RoleCatalogItem(
      role = UserRole.OWNER,
      capabilities = listOf("Production Logs", "Fleet Dispatch", "Billing Ledger"),
    ),
  )
}
