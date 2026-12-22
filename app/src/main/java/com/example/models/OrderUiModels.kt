package com.example.models

import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Customer-facing order & delivery status indicators.
 * Maps wire Firestore statuses and optional linked DeliveryDoc records cleanly
 * without exposing internal rider identifiers.
 */
enum class OrderDisplayStatus(val label: String) {
  PENDING("Pending"),
  ASSIGNED("Assigned"),
  OUT_FOR_DELIVERY("Out for Delivery"),
  DELIVERED("Delivered"),
  PARTIALLY_DELIVERED("Partially Delivered"),
  FAILED("Failed"),
  CANCELLED("Cancelled");

  val isCancellableByCustomer: Boolean
    get() = this == PENDING

  companion object {
    fun resolve(order: OrderDoc, linkedDelivery: DeliveryDoc?): OrderDisplayStatus {
      val orderWire = order.status.trim().lowercase()
      if (orderWire == "cancelled") return CANCELLED
      if (orderWire == "failed") return FAILED

      if (linkedDelivery != null) {
        val delWire = linkedDelivery.status.trim().lowercase()
        return when (delWire) {
          "delivered" -> {
            if (linkedDelivery.bottlesDelivered in 1 until order.bottleQuantity) {
              PARTIALLY_DELIVERED
            } else {
              DELIVERED
            }
          }
          "missed", "failed" -> FAILED
          "out_for_delivery" -> OUT_FOR_DELIVERY
          "scheduled" -> ASSIGNED
          else -> fromOrderWire(orderWire)
        }
      }
      return fromOrderWire(orderWire)
    }

    private fun fromOrderWire(wire: String): OrderDisplayStatus = when (wire) {
      "assigned" -> ASSIGNED
      "out_for_delivery" -> OUT_FOR_DELIVERY
      "delivered" -> DELIVERED
      "partially_delivered" -> PARTIALLY_DELIVERED
      "failed" -> FAILED
      "cancelled" -> CANCELLED
      else -> PENDING
    }
  }
}

enum class OrderHistoryFilter(val label: String) {
  ALL("All"),
  PENDING("Pending"),
  DELIVERED("Delivered"),
  FAILED("Failed"),
  CANCELLED("Cancelled");

  fun matches(status: OrderDisplayStatus): Boolean = when (this) {
    ALL -> true
    PENDING -> status == OrderDisplayStatus.PENDING ||
      status == OrderDisplayStatus.ASSIGNED ||
      status == OrderDisplayStatus.OUT_FOR_DELIVERY
    DELIVERED -> status == OrderDisplayStatus.DELIVERED ||
      status == OrderDisplayStatus.PARTIALLY_DELIVERED
    FAILED -> status == OrderDisplayStatus.FAILED
    CANCELLED -> status == OrderDisplayStatus.CANCELLED
  }
}

data class ParsedOrderNotes(
  val deliveryDate: String = "",
  val deliveryAddress: String = "",
  val customerNote: String = "",
  val customerName: String = "",
  val area: String = "",
  val landmark: String = "",
)

/**
 * Formats and parses structured NON-PII order metadata inside the existing Phase 03
 * `orders/{orderId}.notes` field (max 300 chars) so riders can see sanitized stop details
 * without reading private `customers/{uid}` records (never includes phone, email, rate, or balance).
 */
object OrderNotesCodec {
  const val MAX_LEN = 300
  private const val SEP = " | "
  private const val NAME_PREFIX = "Name: "
  private const val DATE_PREFIX = "Date: "
  private const val ADDR_PREFIX = "Addr: "
  private const val AREA_PREFIX = "Area: "
  private const val LANDMARK_PREFIX = "Landmark: "
  private const val NOTE_PREFIX = "Note: "

  fun format(
    deliveryDate: String,
    deliveryAddress: String,
    customerNote: String,
    customerName: String = "",
    area: String = "",
    landmark: String = "",
  ): String {
    val parts = mutableListOf<String>()
    val cleanName = customerName.trim().take(50)
    val cleanDate = deliveryDate.trim()
    val cleanAddr = deliveryAddress.trim().take(90)
    val cleanArea = area.trim().take(40)
    val cleanLandmark = landmark.trim().take(50)
    val cleanNote = customerNote.trim().take(70)
    if (cleanName.isNotEmpty()) parts.add("$NAME_PREFIX$cleanName")
    if (cleanDate.isNotEmpty()) parts.add("$DATE_PREFIX$cleanDate")
    if (cleanAddr.isNotEmpty()) parts.add("$ADDR_PREFIX$cleanAddr")
    if (cleanArea.isNotEmpty()) parts.add("$AREA_PREFIX$cleanArea")
    if (cleanLandmark.isNotEmpty()) parts.add("$LANDMARK_PREFIX$cleanLandmark")
    if (cleanNote.isNotEmpty()) parts.add("$NOTE_PREFIX$cleanNote")
    return parts.joinToString(SEP).take(MAX_LEN)
  }

  fun parse(raw: String?): ParsedOrderNotes {
    if (raw.isNullOrBlank()) return ParsedOrderNotes()
    var name = ""
    var date = ""
    var addr = ""
    var area = ""
    var landmark = ""
    var note = ""
    val segments = raw.split(SEP)
    var matchedAny = false
    for (segment in segments) {
      when {
        segment.startsWith(NAME_PREFIX) -> {
          name = segment.removePrefix(NAME_PREFIX).trim()
          matchedAny = true
        }
        segment.startsWith(DATE_PREFIX) -> {
          date = segment.removePrefix(DATE_PREFIX).trim()
          matchedAny = true
        }
        segment.startsWith(ADDR_PREFIX) -> {
          addr = segment.removePrefix(ADDR_PREFIX).trim()
          matchedAny = true
        }
        segment.startsWith(AREA_PREFIX) -> {
          area = segment.removePrefix(AREA_PREFIX).trim()
          matchedAny = true
        }
        segment.startsWith(LANDMARK_PREFIX) -> {
          landmark = segment.removePrefix(LANDMARK_PREFIX).trim()
          matchedAny = true
        }
        segment.startsWith(NOTE_PREFIX) -> {
          note = segment.removePrefix(NOTE_PREFIX).trim()
          matchedAny = true
        }
      }
    }
    return if (matchedAny) {
      ParsedOrderNotes(
        deliveryDate = date,
        deliveryAddress = addr,
        customerNote = note,
        customerName = name,
        area = area,
        landmark = landmark,
      )
    } else {
      ParsedOrderNotes(customerNote = raw.trim())
    }
  }
}

data class ParsedUrgentReason(
  val preferredTime: String = "",
  val deliveryAddress: String = "",
  val reasonNote: String = "",
)

/**
 * Formats and parses structured urgent request details inside the existing Phase 03
 * `urgentRequests/{requestId}.reason` field (max 300 chars).
 */
object UrgentRequestReasonCodec {
  const val MAX_LEN = 300
  private const val SEP = " | "
  private const val TIME_PREFIX = "Time: "
  private const val ADDR_PREFIX = "Addr: "
  private const val REASON_PREFIX = "Reason: "

  fun format(
    preferredTime: String,
    deliveryAddress: String,
    reasonNote: String,
  ): String {
    val parts = mutableListOf<String>()
    val cleanTime = preferredTime.trim()
    val cleanAddr = deliveryAddress.trim()
    val cleanReason = reasonNote.trim()
    if (cleanTime.isNotEmpty()) parts.add("$TIME_PREFIX$cleanTime")
    if (cleanAddr.isNotEmpty()) parts.add("$ADDR_PREFIX$cleanAddr")
    if (cleanReason.isNotEmpty()) parts.add("$REASON_PREFIX$cleanReason")
    return parts.joinToString(SEP).take(MAX_LEN)
  }

  fun parse(raw: String?): ParsedUrgentReason {
    if (raw.isNullOrBlank()) return ParsedUrgentReason()
    var time = ""
    var addr = ""
    var note = ""
    var matchedAny = false
    for (segment in raw.split(SEP)) {
      when {
        segment.startsWith(TIME_PREFIX) -> {
          time = segment.removePrefix(TIME_PREFIX).trim()
          matchedAny = true
        }
        segment.startsWith(ADDR_PREFIX) -> {
          addr = segment.removePrefix(ADDR_PREFIX).trim()
          matchedAny = true
        }
        segment.startsWith(REASON_PREFIX) -> {
          note = segment.removePrefix(REASON_PREFIX).trim()
          matchedAny = true
        }
      }
    }
    return if (matchedAny) {
      ParsedUrgentReason(preferredTime = time, deliveryAddress = addr, reasonNote = note)
    } else {
      ParsedUrgentReason(reasonNote = raw.trim())
    }
  }
}

/**
 * Customer-facing joined view of an OrderDoc and optional linked DeliveryDoc.
 * Intentionally excludes riderId, rider names, rider phone numbers, and internal business fields.
 */
data class OrderListItem(
  val orderId: String,
  val shortOrderCode: String,
  val orderDateLabel: String,
  val requestedDateLabel: String,
  val requestedQuantity: Long,
  val actualDeliveredQuantity: Long?,
  val timeSlot: String,
  val displayStatus: OrderDisplayStatus,
  val deliveryAddress: String,
  val customerNote: String,
  val deliveryCompletionDateLabel: String?,
  val createdAtMillis: Long,
) {
  companion object {
    fun fromFirestore(
      order: OrderDoc,
      linkedDelivery: DeliveryDoc?,
      fallbackAddress: String,
    ): OrderListItem {
      val parsed = OrderNotesCodec.parse(order.notes)
      val status = OrderDisplayStatus.resolve(order, linkedDelivery)
      val completionDate = if (linkedDelivery != null &&
        (status == OrderDisplayStatus.DELIVERED || status == OrderDisplayStatus.PARTIALLY_DELIVERED)
      ) {
        formatTimestamp(linkedDelivery.updatedAt ?: linkedDelivery.createdAt)
      } else {
        null
      }
      val actualQty = if (linkedDelivery != null &&
        (status == OrderDisplayStatus.DELIVERED || status == OrderDisplayStatus.PARTIALLY_DELIVERED || status == OrderDisplayStatus.FAILED)
      ) {
        linkedDelivery.bottlesDelivered
      } else {
        null
      }
      return OrderListItem(
        orderId = order.id,
        shortOrderCode = order.id.take(8).uppercase().ifBlank { "ORDER" },
        orderDateLabel = formatTimestamp(order.createdAt) ?: "Pending timestamp",
        requestedDateLabel = parsed.deliveryDate.ifBlank { formatDateOnly(order.createdAt) ?: "Scheduled" },
        requestedQuantity = order.bottleQuantity,
        actualDeliveredQuantity = actualQty,
        timeSlot = order.timeSlot,
        displayStatus = status,
        deliveryAddress = parsed.deliveryAddress.ifBlank { fallbackAddress.ifBlank { "Primary delivery address" } },
        customerNote = parsed.customerNote,
        deliveryCompletionDateLabel = completionDate,
        createdAtMillis = order.createdAt?.toDate()?.time ?: 0L,
      )
    }

    fun formatTimestamp(ts: Timestamp?): String? {
      val date = ts?.toDate() ?: return null
      return SimpleDateFormat("MMM dd, yyyy · hh:mm a", Locale.getDefault()).format(date)
    }

    fun formatDateOnly(ts: Timestamp?): String? {
      val date = ts?.toDate() ?: return null
      return SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(date)
    }

    fun todayIso(): String =
      SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
  }
}

data class UrgentRequestListItem(
  val requestId: String,
  val shortCode: String,
  val bottleQuantity: Long,
  val preferredTime: String,
  val deliveryAddress: String,
  val reasonNote: String,
  val statusLabel: String,
  val rawStatus: String,
  val createdDateLabel: String,
  val createdAtMillis: Long,
) {
  companion object {
    fun fromFirestore(doc: UrgentRequestDoc, fallbackAddress: String): UrgentRequestListItem {
      val parsed = UrgentRequestReasonCodec.parse(doc.reason)
      val cleanStatus = doc.status.trim().lowercase()
      val label = when (cleanStatus) {
        "accepted" -> "Accepted"
        "fulfilled" -> "Fulfilled"
        "rejected" -> "Rejected"
        else -> "Pending"
      }
      return UrgentRequestListItem(
        requestId = doc.id,
        shortCode = doc.id.take(8).uppercase().ifBlank { "URGENT" },
        bottleQuantity = doc.bottleQuantity,
        preferredTime = parsed.preferredTime.ifBlank { "Flexible" },
        deliveryAddress = parsed.deliveryAddress.ifBlank { fallbackAddress.ifBlank { "Primary delivery address" } },
        reasonNote = parsed.reasonNote,
        statusLabel = label,
        rawStatus = cleanStatus,
        createdDateLabel = OrderListItem.formatTimestamp(doc.createdAt) ?: "Pending timestamp",
        createdAtMillis = doc.createdAt?.toDate()?.time ?: 0L,
      )
    }
  }
}
