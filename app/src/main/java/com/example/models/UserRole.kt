package com.example.models

import androidx.annotation.StringRes
import com.example.R

enum class UserRole(
  @StringRes val titleRes: Int,
  @StringRes val badgeRes: Int,
  @StringRes val descriptionRes: Int,
  val route: String,
) {
  CUSTOMER(
    titleRes = R.string.role_customer_title,
    badgeRes = R.string.role_customer_badge,
    descriptionRes = R.string.role_customer_desc,
    route = "customer_login",
  ),
  RIDER(
    titleRes = R.string.role_rider_title,
    badgeRes = R.string.role_rider_badge,
    descriptionRes = R.string.role_rider_desc,
    route = "rider_login",
  ),
  OWNER(
    titleRes = R.string.role_owner_title,
    badgeRes = R.string.role_owner_badge,
    descriptionRes = R.string.role_owner_desc,
    route = "owner_login",
  ),
}

data class RoleCatalogItem(
  val role: UserRole,
  val capabilities: List<String>,
)
