package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.example.models.CustomerProfileDoc
import com.example.models.CustomerRegistrationDraft
import com.example.models.DeliveryAddress
import com.example.models.DeliveryAddressCodec
import com.example.models.DeliveryTimeSlot
import com.example.models.PaymentPlan
import com.example.models.UserDocument
import com.example.ui.screens.auth.CustomerRegistrationScreen
import com.example.ui.screens.customer.AddressManagementScreen
import com.example.ui.screens.customer.CustomerProfileCompletionScreen
import com.example.ui.screens.customer.EditProfileScreen
import com.example.ui.screens.customer.OrderPreferencesScreen
import com.example.ui.theme.AquaFlowTheme
import com.example.utils.Validators
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AquaFlowPhase4Test {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun deliveryAddressCodec_roundTripsReadableFormat() {
    val formatted = DeliveryAddressCodec.formatForFirestore(
      streetHouseNumber = "House 14, Street 5",
      addressLine = "Block B, Model Town",
      landmark = "City Park Gate",
    )
    assertEquals("House 14, Street 5 | Block B, Model Town • Near City Park Gate", formatted)

    val parsed = DeliveryAddressCodec.parseFromCustomerDoc(
      CustomerProfileDoc(
        uid = "cust_1234567890",
        address = formatted,
        area = "Model Town",
      ),
    )
    assertNotNull(parsed)
    assertEquals("House 14, Street 5", parsed!!.streetHouseNumber)
    assertEquals("Block B, Model Town", parsed.addressLine)
    assertEquals("City Park Gate", parsed.landmark)
    assertEquals("Model Town", parsed.area)
    assertEquals(true, parsed.isDefault)
  }

  @Test
  fun deliveryTimeSlot_mapsStoredStringsCorrectly() {
    assertEquals(DeliveryTimeSlot.MORNING, DeliveryTimeSlot.fromStored("Morning"))
    assertEquals(DeliveryTimeSlot.AFTERNOON, DeliveryTimeSlot.fromStored("Afternoon"))
    assertEquals(DeliveryTimeSlot.EVENING, DeliveryTimeSlot.fromStored("Evening"))
    assertEquals(DeliveryTimeSlot.MORNING, DeliveryTimeSlot.fromStored("09:00 AM – 11:00 AM"))
  }

  @Test
  fun phase4Validators_enforceRequiredFieldsAndPositiveQuantity() {
    assertEquals(R.string.err_full_name_required, Validators.validateFullName(""))
    assertNull(Validators.validateFullName("Ayesha Khan"))

    assertEquals(R.string.err_mobile_required, Validators.validateMobileNumber(""))
    assertEquals(R.string.err_mobile_invalid, Validators.validateMobileNumber("123"))
    assertNull(Validators.validateMobileNumber("+92 300 1234567"))

    assertEquals(R.string.err_area_required, Validators.validateArea(""))
    assertNull(Validators.validateArea("Model Town"))

    assertEquals(R.string.err_street_required, Validators.validateStreetHouseNumber(""))
    assertNull(Validators.validateStreetHouseNumber("House 14"))

    assertEquals(R.string.err_address_required, Validators.validateDeliveryAddress(""))
    assertNull(Validators.validateDeliveryAddress("Block B, Sector 4"))

    assertEquals(R.string.err_quantity_positive, Validators.validateDailyQuantity("0"))
    assertEquals(R.string.err_quantity_max, Validators.validateDailyQuantity("250"))
    assertEquals(R.string.err_quantity_invalid, Validators.validateDailyQuantity("abc"))
    assertNull(Validators.validateDailyQuantity("3"))
  }

  @Test
  fun customerRegistrationScreen_validatesAndLocksRoleToCustomer() {
    var submittedDraft: CustomerRegistrationDraft? = null
    var submittedPassword: String? = null

    composeTestRule.setContent {
      AquaFlowTheme {
        CustomerRegistrationScreen(
          initialDraft = CustomerRegistrationDraft(),
          isAuthenticating = false,
          authErrorMessage = null,
          onBack = {},
          onNavigateToLogin = {},
          onValidatedGoogleSignIn = { submittedDraft = it },
          onValidatedEmailPassword = { draft, pass ->
            submittedDraft = draft
            submittedPassword = pass
          },
        )
      }
    }

    composeTestRule.onNodeWithTag("reg_role_locked_banner").assertIsDisplayed()

    composeTestRule.onNodeWithTag("reg_full_name_input").performScrollTo().performTextInput("Ayesha Khan")
    composeTestRule.onNodeWithTag("reg_email_input").performScrollTo().performTextInput("ayesha@example.com")
    composeTestRule.onNodeWithTag("reg_mobile_input").performScrollTo().performTextInput("+92 300 1234567")
    composeTestRule.onNodeWithTag("reg_password_input").performScrollTo().performTextInput("secret123")
    composeTestRule.onNodeWithTag("reg_confirm_password_input").performScrollTo().performTextInput("secret123")
    composeTestRule.onNodeWithTag("reg_street_input").performScrollTo().performTextInput("House 14, St 5")
    composeTestRule.onNodeWithTag("reg_address_input").performScrollTo().performTextInput("Block B, Model Town")
    composeTestRule.onNodeWithTag("reg_area_input").performScrollTo().performTextInput("Model Town")
    composeTestRule.onNodeWithTag("reg_landmark_input").performScrollTo().performTextInput("City Park")
    composeTestRule.onNodeWithTag("reg_submit_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    assertNotNull(submittedDraft)
    assertEquals("secret123", submittedPassword)
    assertEquals("Ayesha Khan", submittedDraft?.fullName)
    assertEquals("Model Town", submittedDraft?.area)
    assertEquals("City Park", submittedDraft?.landmark)
  }

  @Test
  fun profileCompletionScreen_submitsInitialCustomerDetailsAndPreferences() {
    var capturedPlan: PaymentPlan? = null
    var capturedQty: Int? = null
    var capturedSlot: DeliveryTimeSlot? = null

    composeTestRule.setContent {
      AquaFlowTheme {
        CustomerProfileCompletionScreen(
          authenticatedUser = UserDocument(
            uid = "uid_abc123",
            fullName = "Ali Raza",
            email = "ali@example.com",
            role = "customer",
          ),
          draft = CustomerRegistrationDraft(
            phone = "+92 321 9998888",
            streetHouseNumber = "Apt 4B",
            addressLine = "Blue Heights, Main Blvd",
            area = "Gulberg",
          ),
          isSaving = false,
          actionMessage = null,
          isActionError = false,
          onDismissMessage = {},
          onSaveProfile = { _, _, _, _, _, _, plan, qty, slot ->
            capturedPlan = plan
            capturedQty = qty
            capturedSlot = slot
          },
          onSignOut = {},
        )
      }
    }

    composeTestRule.onNodeWithText("ali@example.com").assertIsDisplayed()
    composeTestRule.onNodeWithText("Continue").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Continue").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("plan_option_daily").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("qty_increase_button").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("slot_option_evening").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("complete_profile_submit_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    assertEquals(PaymentPlan.DAILY, capturedPlan)
    assertEquals(3, capturedQty)
    assertEquals(DeliveryTimeSlot.EVENING, capturedSlot)
  }

  @Test
  fun editProfileAndAddressAndOrderPreferences_allowOnlyPermittedUpdates() {
    val sampleDoc = CustomerProfileDoc(
      uid = "cust_987654",
      fullName = "Sara Ahmed",
      email = "sara@example.com",
      phone = "+92 301 5556666",
      address = "House 8 | Street 9, Clifton • Near Ocean Mall",
      area = "Clifton",
      dailyBottleQuantity = 2L,
      preferredTimeSlot = "Morning",
      paymentPlan = "monthly",
      accountStatus = "active",
    )

    var editedName: String? = null
    composeTestRule.setContent {
      AquaFlowTheme {
        EditProfileScreen(
          customerDoc = sampleDoc,
          isSaving = false,
          actionMessage = null,
          isActionError = false,
          onDismissMessage = {},
          onBack = {},
          onSaveProfile = { name, _, _, _, _, _ -> editedName = name },
        )
      }
    }

    composeTestRule.onNodeWithTag("edit_full_name_input").performScrollTo().performTextClearance()
    composeTestRule.onNodeWithTag("edit_full_name_input").performTextInput("Sara A. Khan")
    composeTestRule.onNodeWithText("sara@example.com").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("edit_profile_save_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals("Sara A. Khan", editedName)
  }

  @Test
  fun addressManagementScreen_editsDefaultAddress() {
    var savedAddress: DeliveryAddress? = null
    var savedDefaultFlag: Boolean? = null

    composeTestRule.setContent {
      AquaFlowTheme {
        AddressManagementScreen(
          addresses = listOf(
            DeliveryAddress(
              id = "primary_cust9876",
              label = "Primary Delivery Address",
              streetHouseNumber = "House 8",
              addressLine = "Street 9, Clifton",
              area = "Clifton",
              landmark = "Ocean Mall",
              isDefault = true,
            ),
          ),
          isSaving = false,
          actionMessage = null,
          isActionError = false,
          onDismissMessage = {},
          onBack = {},
          onSaveAddress = { addr, isDefault ->
            savedAddress = addr
            savedDefaultFlag = isDefault
          },
        )
      }
    }

    composeTestRule.onNodeWithTag("addr_edit_button").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("addr_area_input").performScrollTo().performTextClearance()
    composeTestRule.onNodeWithTag("addr_area_input").performTextInput("DHA Phase 6")
    composeTestRule.onNodeWithTag("addr_save_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    assertEquals("DHA Phase 6", savedAddress?.area)
    assertEquals(true, savedDefaultFlag)
  }

  @Test
  fun orderPreferencesScreen_updatesPlanQtyAndSlot() {
    var savedPlan: PaymentPlan? = null
    var savedQty: Int? = null
    var savedSlot: DeliveryTimeSlot? = null

    composeTestRule.setContent {
      AquaFlowTheme {
        OrderPreferencesScreen(
          customerDoc = CustomerProfileDoc(
            uid = "cust_987654",
            paymentPlan = "monthly",
            dailyBottleQuantity = 2L,
            preferredTimeSlot = "Morning",
          ),
          isSaving = false,
          actionMessage = null,
          isActionError = false,
          onDismissMessage = {},
          onBack = {},
          onSavePreferences = { plan, qty, slot ->
            savedPlan = plan
            savedQty = qty
            savedSlot = slot
          },
        )
      }
    }

    composeTestRule.onNodeWithTag("plan_option_daily").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("prefs_qty_input").performScrollTo().performTextClearance()
    composeTestRule.onNodeWithTag("prefs_qty_input").performTextInput("5")
    composeTestRule.onNodeWithTag("slot_option_afternoon").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("prefs_save_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    assertEquals(PaymentPlan.DAILY, savedPlan)
    assertEquals(5, savedQty)
    assertEquals(DeliveryTimeSlot.AFTERNOON, savedSlot)
  }
}
