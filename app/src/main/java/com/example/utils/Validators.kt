package com.example.utils

import android.util.Patterns
import androidx.annotation.StringRes
import com.example.R

object Validators {

  private val phonePattern = Regex("^[+]?[0-9()\\s-]{7,18}$")
  private val riderIdPattern = Regex("^[A-Za-z]{2,5}-?[0-9]{2,6}$")
  private val plantCodePattern = Regex("^[A-Za-z0-9-]{4,16}$")

  @StringRes
  fun validateCustomerIdentifier(raw: String): Int? {
    val value = raw.trim()
    if (value.isEmpty()) return R.string.err_identifier_required
    val isEmail = Patterns.EMAIL_ADDRESS.matcher(value).matches()
    val isPhone = phonePattern.matches(value) && value.count { it.isDigit() } >= 7
    return if (isEmail || isPhone) null else R.string.err_identifier_invalid
  }

  @StringRes
  fun validateRiderIdentifier(raw: String): Int? {
    val value = raw.trim()
    if (value.isEmpty()) return R.string.err_rider_id_required
    val isEmail = Patterns.EMAIL_ADDRESS.matcher(value).matches()
    val isRiderId = riderIdPattern.matches(value)
    val isPhone = phonePattern.matches(value) && PhoneNormalizer.isValidPhone(value)
    return if (isEmail || isRiderId || isPhone) null else R.string.err_rider_id_invalid
  }

  @StringRes
  fun validateOwnerEmail(raw: String): Int? {
    val value = raw.trim()
    if (value.isEmpty()) return R.string.err_owner_email_required
    return if (Patterns.EMAIL_ADDRESS.matcher(value).matches()) null
    else R.string.err_owner_email_invalid
  }

  @StringRes
  fun validatePlantCode(raw: String, required: Boolean): Int? {
    val value = raw.trim()
    if (value.isEmpty()) {
      return if (required) R.string.err_plant_code_required else null
    }
    return if (plantCodePattern.matches(value)) null else R.string.err_plant_code_invalid
  }

  @StringRes
  fun validatePassword(raw: String): Int? {
    if (raw.isEmpty()) return R.string.err_password_required
    return if (raw.length >= 6) null else R.string.err_password_short
  }

  @StringRes
  fun validateFullName(raw: String): Int? {
    val value = raw.trim()
    return when {
      value.isEmpty() -> R.string.err_full_name_required
      value.length < 2 -> R.string.err_full_name_short
      value.length > 100 -> R.string.err_full_name_long
      else -> null
    }
  }

  @StringRes
  fun validateEmailOptional(raw: String): Int? {
    val value = raw.trim()
    if (value.isEmpty()) return null
    return if (Patterns.EMAIL_ADDRESS.matcher(value).matches() && value.length <= 160) null
    else R.string.err_owner_email_invalid
  }

  @StringRes
  fun validateMobileNumber(raw: String): Int? {
    val value = raw.trim()
    return when {
      value.isEmpty() -> R.string.err_mobile_required
      value.length > 32 || !phonePattern.matches(value) || value.count { it.isDigit() } < 7 -> R.string.err_mobile_invalid
      else -> null
    }
  }

  @StringRes
  fun validateArea(raw: String): Int? {
    val value = raw.trim()
    return when {
      value.isEmpty() -> R.string.err_area_required
      value.length < 2 || value.length > 80 -> R.string.err_area_invalid
      else -> null
    }
  }

  @StringRes
  fun validateStreetHouseNumber(raw: String): Int? {
    val value = raw.trim()
    return when {
      value.isEmpty() -> R.string.err_street_required
      value.length < 2 -> R.string.err_street_invalid
      value.length > 80 -> R.string.err_street_long
      else -> null
    }
  }

  @StringRes
  fun validateDeliveryAddress(raw: String): Int? {
    val value = raw.trim()
    return when {
      value.isEmpty() -> R.string.err_address_required
      value.length < 5 -> R.string.err_address_short
      value.length > 180 -> R.string.err_address_long
      else -> null
    }
  }

  @StringRes
  fun validateLandmark(raw: String): Int? {
    val value = raw.trim()
    return if (value.length <= 80) null else R.string.err_landmark_long
  }

  @StringRes
  fun validateCombinedAddressLength(
    streetHouseNumber: String,
    addressLine: String,
    landmark: String,
  ): Int? {
    val street = streetHouseNumber.trim()
    val line = addressLine.trim()
    val mark = landmark.trim()
    val baseLen = if (street.isNotEmpty() && line.isNotEmpty()) street.length + 3 + line.length else street.length + line.length
    val totalLen = if (mark.isNotEmpty()) baseLen + 8 + mark.length else baseLen
    return if (totalLen <= 240) null else R.string.err_address_combined_long
  }

  @StringRes
  fun validateDailyQuantity(raw: String): Int? {
    val parsed = raw.trim().toIntOrNull()
    return when {
      parsed == null -> R.string.err_quantity_invalid
      parsed < 1 -> R.string.err_quantity_positive
      parsed > 200 -> R.string.err_quantity_max
      else -> null
    }
  }

  @StringRes
  fun validateUrgentQuantity(raw: String): Int? {
    val parsed = raw.trim().toIntOrNull()
    return when {
      parsed == null -> R.string.err_quantity_invalid
      parsed < 1 -> R.string.err_quantity_positive
      parsed > 100 -> R.string.err_urgent_qty_max
      else -> null
    }
  }

  @StringRes
  fun validateCombinedNoteLength(formattedLen: Int): Int? =
    if (formattedLen <= 300) null else R.string.err_note_too_long
}
