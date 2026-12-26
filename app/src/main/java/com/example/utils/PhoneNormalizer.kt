package com.example.utils

/**
 * Canonical phone normalization for consistent Rider phone-or-email login lookups.
 * Normalizes Pakistani numbers like "0300-1234567", "+92 300 1234567", and "3001234567"
 * to the same canonical lookup key "923001234567", while preserving other international digits.
 */
object PhoneNormalizer {
  private const val MIN_DIGITS = 7
  private const val MAX_DIGITS = 15

  fun isLikelyEmail(raw: String): Boolean = raw.trim().contains("@")

  fun normalizeForLookup(raw: String?): String? {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty() || isLikelyEmail(trimmed)) return null
    var digits = trimmed.filter { it.isDigit() }
    if (digits.startsWith("00")) {
      digits = digits.drop(2)
    }
    // Canonicalize common Pakistani mobile/landline formats into 92xxxxxxxxxx
    digits = when {
      digits.startsWith("920") && digits.length == 13 -> "92" + digits.drop(3)
      digits.startsWith("92") && digits.length in 11..12 -> digits
      digits.startsWith("03") && digits.length == 11 -> "92" + digits.drop(1)
      digits.startsWith("3") && digits.length == 10 -> "92$digits"
      digits.startsWith("0") && digits.length in 10..11 -> "92" + digits.drop(1)
      else -> digits
    }
    return digits.takeIf { it.length in MIN_DIGITS..MAX_DIGITS }
  }

  fun isValidPhone(raw: String?): Boolean = normalizeForLookup(raw) != null
}
