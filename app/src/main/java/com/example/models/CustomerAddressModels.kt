package com.example.models

import java.util.UUID

/**
 * Customer-selectable delivery windows saved into customers/{uid}.preferredTimeSlot.
 * Keeps wire labels clear and within the Firestore rule limit (<= 60 chars).
 */
enum class DeliveryTimeSlot(
  val label: String,
  val windowHint: String,
) {
  MORNING("Morning", "06:00 AM – 10:00 AM"),
  AFTERNOON("Afternoon", "12:00 PM – 04:00 PM"),
  EVENING("Evening", "05:00 PM – 09:00 PM");

  val wireValue: String get() = label.lowercase()


  companion object {
    fun fromStored(raw: String?): DeliveryTimeSlot {
      val normalized = raw?.trim()?.lowercase().orEmpty()
      return when {
        normalized.startsWith("afternoon") || normalized.contains("12:00 pm") -> AFTERNOON
        normalized.startsWith("evening") || normalized.contains("05:00 pm") || normalized.contains("06:00 pm") -> EVENING
        else -> MORNING
      }
    }
  }
}

/**
 * Structured delivery address representation with a stable unique ID.
 * The primary/default address persists directly to Phase 03 Firestore fields:
 * - customers/{uid}.address (formatted human-readable string, <= 240 chars)
 * - customers/{uid}.area (<= 80 chars)
 */
data class DeliveryAddress(
  val id: String = newId(),
  val label: String = "Primary Address",
  val streetHouseNumber: String = "",
  val addressLine: String = "",
  val area: String = "",
  val landmark: String = "",
  val latitude: Double? = null,
  val longitude: Double? = null,
  val isDefault: Boolean = true,
) {
  fun displaySummary(): String = DeliveryAddressCodec.formatForFirestore(
    streetHouseNumber = streetHouseNumber,
    addressLine = addressLine,
    landmark = landmark,
  )

  companion object {
    fun newId(): String = "addr_${UUID.randomUUID().toString().replace("-", "").take(12)}"
  }
}

/**
 * Pre-filled draft carried from Customer Registration screen into Profile Completion
 * after first-time Google Sign-In so customers do not re-type fields.
 */
data class CustomerRegistrationDraft(
  val fullName: String = "",
  val email: String = "",
  val phone: String = "",
  val streetHouseNumber: String = "",
  val addressLine: String = "",
  val area: String = "",
  val landmark: String = "",
)

/**
 * Cleanly formats and parses human-readable delivery addresses stored in the existing
 * Phase 03 Firestore `customers/{uid}.address` (<= 240 chars) and `area` (<= 80 chars) fields.
 * Avoids storing raw JSON blobs so plant owners and riders always see readable text.
 */
object DeliveryAddressCodec {
  private const val LANDMARK_SEPARATOR = " • Near "
  private const val STREET_SEPARATOR = " | "
  const val MAX_FIRESTORE_ADDRESS_LEN = 240

  fun formatForFirestore(
    streetHouseNumber: String,
    addressLine: String,
    landmark: String,
  ): String {
    val cleanStreet = streetHouseNumber.trim()
    val cleanLine = addressLine.trim()
    val cleanLandmark = landmark.trim()

    val base = when {
      cleanStreet.isNotEmpty() && cleanLine.isNotEmpty() -> "$cleanStreet$STREET_SEPARATOR$cleanLine"
      cleanStreet.isNotEmpty() -> cleanStreet
      else -> cleanLine
    }
    val combined = if (cleanLandmark.isNotEmpty()) "$base$LANDMARK_SEPARATOR$cleanLandmark" else base
    return combined.take(MAX_FIRESTORE_ADDRESS_LEN)
  }

  fun parseFromCustomerDoc(doc: CustomerProfileDoc?): DeliveryAddress? {
    if (doc == null) return null
    val rawAddress = doc.address?.trim().orEmpty()
    val rawArea = doc.area?.trim().orEmpty()
    if (rawAddress.isEmpty() && rawArea.isEmpty()) return null

    val landmarkSplit = rawAddress.split(LANDMARK_SEPARATOR, limit = 2)
    val mainPart = landmarkSplit.firstOrNull().orEmpty().trim()
    val landmark = if (landmarkSplit.size > 1) landmarkSplit[1].trim() else ""

    val streetSplit = mainPart.split(STREET_SEPARATOR, limit = 2)
    val streetHouseNumber: String
    val addressLine: String
    if (streetSplit.size > 1) {
      streetHouseNumber = streetSplit[0].trim()
      addressLine = streetSplit[1].trim()
    } else {
      streetHouseNumber = ""
      addressLine = mainPart
    }

    return DeliveryAddress(
      id = "primary_${doc.uid.take(8).ifBlank { "default" }}",
      label = "Primary Delivery Address",
      streetHouseNumber = streetHouseNumber,
      addressLine = addressLine,
      area = rawArea,
      landmark = landmark,
      isDefault = true,
    )
  }
}
