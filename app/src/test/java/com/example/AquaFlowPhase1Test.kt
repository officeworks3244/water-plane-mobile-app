package com.example

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.navigation.compose.rememberNavController
import com.example.navigation.AquaFlowNavHost
import com.example.navigation.NavRoutes
import com.example.ui.theme.AquaFlowTheme
import com.example.utils.Validators
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AquaFlowPhase1Test {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun lightTheme_usesExactWaterBlueAndWhiteColors() {
    var primary: Color? = null
    var secondary: Color? = null
    var background: Color? = null
    var surface: Color? = null
    var onBackground: Color? = null

    composeTestRule.setContent {
      AquaFlowTheme {
        primary = MaterialTheme.colorScheme.primary
        secondary = MaterialTheme.colorScheme.secondary
        background = MaterialTheme.colorScheme.background
        surface = MaterialTheme.colorScheme.surface
        onBackground = MaterialTheme.colorScheme.onBackground
      }
    }
    composeTestRule.waitForIdle()

    assertEquals(Color(0xFF1677D2), primary)
    assertEquals(Color(0xFF2196F3), secondary)
    assertEquals(Color(0xFFF7FBFF), background)
    assertEquals(Color(0xFFFFFFFF), surface)
    assertEquals(Color(0xFF172B4D), onBackground)
  }

  @Test
  fun validators_handleCustomerRiderOwnerInputs() {
    assertNull(Validators.validateCustomerIdentifier("customer@aquaflow.com"))
    assertNull(Validators.validateCustomerIdentifier("+1 555 234 5678"))
    assertEquals(R.string.err_identifier_required, Validators.validateCustomerIdentifier(""))
    assertEquals(R.string.err_identifier_invalid, Validators.validateCustomerIdentifier("abc"))

    assertNull(Validators.validateRiderIdentifier("RDR-104"))
    assertNull(Validators.validateRiderIdentifier("555-987-6543"))
    assertEquals(R.string.err_rider_id_invalid, Validators.validateRiderIdentifier("!@#"))

    assertNull(Validators.validateOwnerEmail("owner@aquaflowplant.com"))
    assertEquals(R.string.err_owner_email_invalid, Validators.validateOwnerEmail("not-an-email"))

    assertNull(Validators.validatePlantCode("", required = false))
    assertEquals(R.string.err_plant_code_required, Validators.validatePlantCode("", required = true))
    assertNull(Validators.validatePlantCode("AQ-PLANT-01", required = true))

    assertEquals(R.string.err_password_short, Validators.validatePassword("123"))
    assertNull(Validators.validatePassword("secure123"))
  }

  @Test
  fun navigation_skipsWelcomeAndRemovesCustomerPreviewButton() {
    lateinit var navController: androidx.navigation.NavHostController
    composeTestRule.setContent {
      AquaFlowTheme {
        navController = rememberNavController()
        AquaFlowNavHost(navController = navController, enableFirebaseAuth = false)
      }
    }

    composeTestRule.runOnIdle {
      navController.navigate(NavRoutes.ROUTE_ROLE_SELECTION) {
        popUpTo(NavRoutes.ROUTE_SPLASH) { inclusive = true }
      }
    }
    composeTestRule.waitForIdle()

    // Ensure welcome screen CTA does not exist and Role Selection is shown directly
    assertTrue(composeTestRule.onAllNodesWithTag("welcome_get_started_button").fetchSemanticsNodes().isEmpty())
    composeTestRule.onNodeWithText("Select Your Role").assertIsDisplayed()

    // Role Selection -> Customer Login (no preview button)
    composeTestRule.onNodeWithTag("role_card_customer").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Customer Sign In").assertIsDisplayed()
    assertTrue(composeTestRule.onAllNodesWithTag("preview_customer_dashboard_button").fetchSemanticsNodes().isEmpty())

    // Switch role -> Rider Login
    composeTestRule.onNodeWithTag("switch_role_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("role_card_rider").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Rider Sign In").assertIsDisplayed()

    // Switch role -> Owner Login via hidden 7-tap brand logo trigger (no visible Admin card)
    composeTestRule.onNodeWithTag("switch_role_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertTrue(composeTestRule.onAllNodesWithTag("role_card_owner").fetchSemanticsNodes().isEmpty())
    repeat(7) {
      composeTestRule.onNodeWithTag("brand_logo_secret_admin_trigger").performClick()
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("owner_email_input").performScrollTo().performTextInput("owner@themineralwatershop.com")
    assertTrue(composeTestRule.onAllNodesWithTag("owner_plant_code_input").fetchSemanticsNodes().isEmpty())
    composeTestRule.onNodeWithTag("owner_password_input").performScrollTo().performTextInput("strongpass")
    composeTestRule.onNodeWithTag("login_submit_button").performScrollTo().performClick()
    composeTestRule.waitUntil(timeoutMillis = 3000) {
      composeTestRule.onAllNodes(hasTestTag("auth_feedback_banner"))
        .fetchSemanticsNodes().isNotEmpty()
    }
    composeTestRule.onNodeWithTag("auth_feedback_banner").assertIsDisplayed()
  }

  @Test
  fun customerPortal_blocksUnauthenticatedAccess() {
    lateinit var navController: androidx.navigation.NavHostController
    composeTestRule.setContent {
      AquaFlowTheme {
        navController = rememberNavController()
        AquaFlowNavHost(navController = navController, enableFirebaseAuth = false)
      }
    }

    composeTestRule.runOnIdle {
      navController.navigate(NavRoutes.ROUTE_CUSTOMER_PORTAL) {
        popUpTo(NavRoutes.ROUTE_SPLASH) { inclusive = true }
      }
    }
    composeTestRule.waitForIdle()

    // Unauthenticated users must never enter a fake preview customer dashboard
    assertTrue(composeTestRule.onAllNodesWithTag("delivery_status_card").fetchSemanticsNodes().isEmpty())
    composeTestRule.onNodeWithText("Account access was denied. Please contact support.").assertIsDisplayed()
  }
}
