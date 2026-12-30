package com.example.models

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Pure JVM plant operating-hours evaluation and delivery countdown calculator.
 * Uses Asia/Karachi (PKT, UTC+5) strictly and supports both daytime windows (09:00 -> 21:00)
 * and overnight windows (20:00 -> 06:00). Never hardcodes plant hours.
 */
object PlantTimingPolicy {
  const val PLANT_TIMEZONE_ID = "Asia/Karachi"
  const val DEFAULT_DELIVERY_WINDOW_MINUTES = 60L
  const val PLANT_SETTINGS_DOC_ID = "default"
  private const val ONE_MINUTE_MS = 60_000L
  private const val ONE_HOUR_MS = 3_600_000L

  private val HH_MM_REGEX = Regex("^([01]\\d|2[0-3]):([0-5]\\d)$")

  val karachiTimeZone: TimeZone
    get() = TimeZone.getTimeZone(PLANT_TIMEZONE_ID)

  data class ParsedTime(val hour: Int, val minute: Int) {
    val totalMinutes: Int get() = hour * 60 + minute
  }

  data class PlantStatus(
    val isConfigured: Boolean,
    val isEnabled: Boolean,
    val isOpen: Boolean,
    val statusWire: String, // "open" | "closed"
    val nextOpenAtMillis: Long?,
    val expectedDeliveryAtMillis: Long,
    val nextOpenLabel: String?,
    val expectedDeliveryLabel: String,
    val reason: String,
  )

  fun isValidTimeString(raw: String?): Boolean =
    !raw.isNullOrBlank() && HH_MM_REGEX.matches(raw.trim())

  fun parseTime(raw: String?): ParsedTime? {
    val clean = raw?.trim() ?: return null
    val match = HH_MM_REGEX.matchEntire(clean) ?: return null
    val hour = match.groupValues[1].toIntOrNull() ?: return null
    val minute = match.groupValues[2].toIntOrNull() ?: return null
    return ParsedTime(hour, minute)
  }

  /**
   * Formats a 24-hour HH:mm string to a friendly 12-hour label like "09:00 AM".
   */
  fun formatTime12Hour(hhMm: String?): String {
    val parsed = parseTime(hhMm) ?: return hhMm.orEmpty().ifBlank { "--:--" }
    val cal = Calendar.getInstance(karachiTimeZone).apply {
      set(Calendar.HOUR_OF_DAY, parsed.hour)
      set(Calendar.MINUTE, parsed.minute)
      set(Calendar.SECOND, 0)
      set(Calendar.MILLISECOND, 0)
    }
    return SimpleDateFormat("hh:mm a", Locale.ENGLISH).apply {
      timeZone = karachiTimeZone
    }.format(cal.time)
  }

  /**
   * Formats an epoch timestamp in Asia/Karachi for display (e.g., "Tomorrow, 09:00 AM" or "Today, 10:15 PM").
   */
  fun formatKarachiDateTime(epochMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
    val cal = Calendar.getInstance(karachiTimeZone).apply { timeInMillis = epochMillis }
    val nowCal = Calendar.getInstance(karachiTimeZone).apply { timeInMillis = nowMillis }
    val timeFmt = SimpleDateFormat("hh:mm a", Locale.ENGLISH).apply { timeZone = karachiTimeZone }
    val sameDay = cal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR) &&
      cal.get(Calendar.DAY_OF_YEAR) == nowCal.get(Calendar.DAY_OF_YEAR)
    val tomorrowCal = (nowCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }
    val isTomorrow = cal.get(Calendar.YEAR) == tomorrowCal.get(Calendar.YEAR) &&
      cal.get(Calendar.DAY_OF_YEAR) == tomorrowCal.get(Calendar.DAY_OF_YEAR)
    return when {
      sameDay -> "Today, ${timeFmt.format(cal.time)}"
      isTomorrow -> "Tomorrow, ${timeFmt.format(cal.time)}"
      else -> SimpleDateFormat("MMM dd, hh:mm a", Locale.ENGLISH).apply {
        timeZone = karachiTimeZone
      }.format(cal.time)
    }
  }

  fun formatIsoDateKarachi(epochMillis: Long): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).apply {
      timeZone = karachiTimeZone
    }.format(Date(epochMillis))

  /**
   * Evaluates current plant status and computes expected open/delivery timestamps for an order.
   *
   * Rules:
   * - If settings are missing or incomplete: treat as OPEN so legitimate customer orders aren't falsely blocked,
   *   with isConfigured = false.
   * - If `isEnabled == false`: plant is closed; next opening time is the next occurrence of `openTime` (at least tomorrow if already past today's open or if operations paused manually, we schedule next day's open).
   * - If `openTime == closeTime`: treat as 24-hour open when enabled.
   * - Normal window (`open < close`): open when `open <= current < close`.
   * - Overnight window (`open > close`, e.g., 20:00 -> 06:00): open when `current >= open || current < close`.
   * - When OPEN: expectedDeliveryAt = nowMillis + 60 minutes.
   * - When CLOSED: expectedOpenAt = next occurrence of openTime; expectedDeliveryAt = expectedOpenAt + 60 minutes.
   */
  fun evaluate(
    settings: PlantSettingsDoc?,
    nowMillis: Long = System.currentTimeMillis(),
    deliveryWindowMinutes: Long = DEFAULT_DELIVERY_WINDOW_MINUTES,
  ): PlantStatus {
    val windowMs = deliveryWindowMinutes.coerceAtLeast(1L) * ONE_MINUTE_MS
    val openParsed = parseTime(settings?.openTime)
    val closeParsed = parseTime(settings?.closeTime)

    if (settings == null || openParsed == null || closeParsed == null) {
      if (settings != null && !settings.isEnabled) {
        val fallbackExpected = nowMillis + windowMs
        return PlantStatus(
          isConfigured = false,
          isEnabled = false,
          isOpen = false,
          statusWire = "closed",
          nextOpenAtMillis = null,
          expectedDeliveryAtMillis = fallbackExpected,
          nextOpenLabel = "When plant reopens",
          expectedDeliveryLabel = "1 hour after plant reopens",
          reason = "Plant operations are temporarily paused by admin.",
        )
      }
      val expected = nowMillis + windowMs
      return PlantStatus(
        isConfigured = false,
        isEnabled = true,
        isOpen = true,
        statusWire = "open",
        nextOpenAtMillis = null,
        expectedDeliveryAtMillis = expected,
        nextOpenLabel = null,
        expectedDeliveryLabel = formatKarachiDateTime(expected, nowMillis),
        reason = "Plant timings not yet set; accepting orders with 1-hour delivery window.",
      )
    }

    val cal = Calendar.getInstance(karachiTimeZone).apply {
      timeInMillis = nowMillis
    }
    val currentMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    val openMin = openParsed.totalMinutes
    val closeMin = closeParsed.totalMinutes

    val withinHours = when {
      openMin == closeMin -> true // 24-hour schedule
      openMin < closeMin -> currentMinutes >= openMin && currentMinutes < closeMin
      else -> currentMinutes >= openMin || currentMinutes < closeMin // overnight window
    }

    val isOpen = settings.isEnabled && withinHours
    if (isOpen) {
      val expected = nowMillis + windowMs
      return PlantStatus(
        isConfigured = true,
        isEnabled = true,
        isOpen = true,
        statusWire = "open",
        nextOpenAtMillis = null,
        expectedDeliveryAtMillis = expected,
        nextOpenLabel = null,
        expectedDeliveryLabel = formatKarachiDateTime(expected, nowMillis),
        reason = "Plant is open until ${formatTime12Hour(settings.closeTime)} (PKT).",
      )
    }

    // Compute next opening time in Asia/Karachi
    val nextOpenCal = Calendar.getInstance(karachiTimeZone).apply {
      timeInMillis = nowMillis
      set(Calendar.HOUR_OF_DAY, openParsed.hour)
      set(Calendar.MINUTE, openParsed.minute)
      set(Calendar.SECOND, 0)
      set(Calendar.MILLISECOND, 0)
      // If today's open time has already passed, or plant is manually disabled while inside open hours,
      // move to the next day's opening time.
      if (timeInMillis <= nowMillis || (!settings.isEnabled && withinHours)) {
        add(Calendar.DAY_OF_YEAR, 1)
      }
    }
    val nextOpenMs = nextOpenCal.timeInMillis
    val expectedDeliveryMs = nextOpenMs + windowMs
    val openLabel = formatKarachiDateTime(nextOpenMs, nowMillis)
    val deliveryLabel = formatKarachiDateTime(expectedDeliveryMs, nowMillis)

    val reason = if (!settings.isEnabled) {
      "Plant is currently closed by admin. Next expected opening: $openLabel."
    } else {
      "Plant is closed right now. Opens again at $openLabel."
    }

    return PlantStatus(
      isConfigured = true,
      isEnabled = settings.isEnabled,
      isOpen = false,
      statusWire = "closed",
      nextOpenAtMillis = nextOpenMs,
      expectedDeliveryAtMillis = expectedDeliveryMs,
      nextOpenLabel = openLabel,
      expectedDeliveryLabel = deliveryLabel,
      reason = reason,
    )
  }

  /**
   * Computes remaining countdown state from persisted Firebase timestamps.
   * Never produces negative durations.
   */
  sealed interface CountdownState {
    data class Active(
      val remainingMillis: Long,
      val formattedTimer: String,
      val label: String,
      val targetMillis: Long,
    ) : CountdownState

    data class WaitingForPlantOpen(
      val millisUntilOpen: Long,
      val formattedUntilOpen: String,
      val nextOpenLabel: String,
      val expectedDeliveryLabel: String,
      val expectedDeliveryAtMillis: Long,
    ) : CountdownState

    data class Expired(
      val overdueMinutes: Long,
      val message: String,
    ) : CountdownState

    data class Completed(
      val statusLabel: String,
    ) : CountdownState
  }

  fun computeCountdown(
    orderStatus: OrderDisplayStatus,
    expectedDeliveryAtMillis: Long?,
    expectedOpenAtMillis: Long?,
    plantStatusAtOrder: String?,
    nextOpenTimeLabel: String?,
    createdAtMillis: Long,
    deliveryWindowMinutes: Long = DEFAULT_DELIVERY_WINDOW_MINUTES,
    nowMillis: Long = System.currentTimeMillis(),
  ): CountdownState? {
    when (orderStatus) {
      OrderDisplayStatus.DELIVERED -> return CountdownState.Completed("Order delivered")
      OrderDisplayStatus.PARTIALLY_DELIVERED -> return CountdownState.Completed("Order partially delivered")
      OrderDisplayStatus.CANCELLED -> return CountdownState.Completed("Order cancelled")
      OrderDisplayStatus.FAILED -> return CountdownState.Completed("Delivery failed")
      else -> Unit
    }

    val wasClosed = plantStatusAtOrder.equals("closed", ignoreCase = true)
    val effectiveOpenMs = expectedOpenAtMillis?.takeIf { it > 0L }
    if (wasClosed && effectiveOpenMs != null && nowMillis < effectiveOpenMs) {
      val waitMs = (effectiveOpenMs - nowMillis).coerceAtLeast(0L)
      val expectedMs = expectedDeliveryAtMillis?.takeIf { it > 0L }
        ?: (effectiveOpenMs + deliveryWindowMinutes.coerceAtLeast(1L) * ONE_MINUTE_MS)
      return CountdownState.WaitingForPlantOpen(
        millisUntilOpen = waitMs,
        formattedUntilOpen = formatDuration(waitMs),
        nextOpenLabel = nextOpenTimeLabel?.takeIf { it.isNotBlank() }
          ?: formatKarachiDateTime(effectiveOpenMs, nowMillis),
        expectedDeliveryLabel = formatKarachiDateTime(expectedMs, nowMillis),
        expectedDeliveryAtMillis = expectedMs,
      )
    }

    val targetMs = when {
      expectedDeliveryAtMillis != null && expectedDeliveryAtMillis > 0L -> expectedDeliveryAtMillis
      createdAtMillis > 0L -> createdAtMillis + deliveryWindowMinutes.coerceAtLeast(1L) * ONE_MINUTE_MS
      else -> return null
    }

    val remainingMs = targetMs - nowMillis
    return if (remainingMs > 0L) {
      CountdownState.Active(
        remainingMillis = remainingMs,
        formattedTimer = formatDuration(remainingMs),
        label = if (wasClosed) "Plant opened — delivery window active" else "Estimated delivery window",
        targetMillis = targetMs,
      )
    } else {
      val overdueMinutes = ((nowMillis - targetMs) / ONE_MINUTE_MS).coerceAtLeast(0L)
      CountdownState.Expired(
        overdueMinutes = overdueMinutes,
        message = "Delivery window passed — please wait or contact the plant.",
      )
    }
  }

  /**
   * Formats a non-negative duration cleanly as HH:MM:SS (if >= 1h) or MM:SS (if < 1h).
   */
  fun formatDuration(millis: Long): String {
    val safeMs = millis.coerceAtLeast(0L)
    val totalSeconds = safeMs / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
      String.format(Locale.ENGLISH, "%02d:%02d:%02d", hours, minutes, seconds)
    } else {
      String.format(Locale.ENGLISH, "%02d:%02d", minutes, seconds)
    }
  }

  fun expectedDeliveryTimestampFallback(createdAtMillis: Long): Long =
    createdAtMillis + ONE_HOUR_MS
}
