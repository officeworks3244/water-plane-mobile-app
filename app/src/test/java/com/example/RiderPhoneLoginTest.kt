package com.example

import com.example.utils.PhoneNormalizer
import com.example.utils.Validators
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class RiderPhoneLoginTest {

  @Test
  fun phoneNormalizer_canonicalizesPakistaniFormatsToSameKey() {
    assertEquals("923001234567", PhoneNormalizer.normalizeForLookup("0300-1234567"))
    assertEquals("923001234567", PhoneNormalizer.normalizeForLookup("+92 300 1234567"))
    assertEquals("923001234567", PhoneNormalizer.normalizeForLookup("0092 300 1234567"))
    assertEquals("923001234567", PhoneNormalizer.normalizeForLookup("3001234567"))
    assertEquals("923001234567", PhoneNormalizer.normalizeForLookup("+9203001234567"))
  }

  @Test
  fun phoneNormalizer_rejectsEmailsAndShortStrings() {
    assertNull(PhoneNormalizer.normalizeForLookup("rider@example.com"))
    assertNull(PhoneNormalizer.normalizeForLookup("12345"))
    assertNull(PhoneNormalizer.normalizeForLookup(""))
    assertFalse(PhoneNormalizer.isValidPhone("rider@example.com"))
    assertTrue(PhoneNormalizer.isValidPhone("03001234567"))
  }

  @Test
  fun validateRiderIdentifier_acceptsEmailOrPhone() {
    assertNull(Validators.validateRiderIdentifier("rider@aquaflow.pk"))
    assertNull(Validators.validateRiderIdentifier("0300-1234567"))
    assertNull(Validators.validateRiderIdentifier("+92 300 1234567"))
  }
}
