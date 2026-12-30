package com.example

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.components.AquaAppBackground
import com.example.components.AquaBackdropVariant
import com.example.localization.AppLanguage
import com.example.localization.LocalAppLanguage
import com.example.localization.LocalAppStrings
import com.example.localization.UrduStrings
import com.example.models.ComplaintDoc
import com.example.models.CustomerProfileDoc
import com.example.models.DailyStockRecordDoc
import com.example.models.DeliveryDoc
import com.example.models.LedgerEntryDoc
import com.example.models.OrderDoc
import com.example.models.RiderLocationDoc
import com.example.models.RiderProfileDoc
import com.example.models.UrgentRequestDoc
import com.example.ui.screens.owner.OwnerLocationTabContent
import com.example.ui.screens.owner.OwnerPaymentsConsoleContent
import com.example.ui.theme.AquaFlowTheme
import com.example.viewmodels.OwnerActionState
import com.example.viewmodels.OwnerConsoleTab
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LocationScreenAndBackdropTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun ownerLocationTab_rendersLoadingEmptyErrorAndMapsConfigNotice() {
    var isLoading by mutableStateOf(true)
    var errorMessage by mutableStateOf<String?>(null)
    var riders by mutableStateOf<List<RiderProfileDoc>>(emptyList())

    composeTestRule.setContent {
      AquaFlowTheme {
        OwnerLocationTabContent(
          riders = riders,
          locations = emptyList(),
          horizontalPadding = 16.dp,
          isLoading = isLoading,
          errorMessage = errorMessage,
          mapsConfigured = false,
        )
      }
    }

    composeTestRule.onNodeWithTag("owner_location_notice").assertIsDisplayed()
    composeTestRule.onNodeWithText("Loading rider locations…").assertIsDisplayed()

    isLoading = false
    errorMessage = "Firestore unavailable"
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Could not load rider locations").assertIsDisplayed()

    errorMessage = null
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("No riders found").assertIsDisplayed()
  }

  @Test
  fun ownerLocationTab_distinguishesLiveLastKnownPermissionDeniedAndGpsDisabled() {
    val riders = listOf(
      RiderProfileDoc(uid = "r_live", fullName = "Live Rider", assignedArea = "Model Town", dutyStatus = "on_duty"),
      RiderProfileDoc(uid = "r_stale", fullName = "Off Duty Rider", assignedArea = "DHA", dutyStatus = "off_duty"),
      RiderProfileDoc(uid = "r_denied", fullName = "Denied Rider", assignedArea = "Gulberg", dutyStatus = "on_duty"),
      RiderProfileDoc(uid = "r_nogps", fullName = "No GPS Rider", assignedArea = "Johar Town", dutyStatus = "on_duty"),
    )
    val locations = listOf(
      RiderLocationDoc(
        riderId = "r_live",
        riderName = "Live Rider",
        dutyStatus = "on_duty",
        latitude = 31.4826,
        longitude = 74.3248,
        accuracyMeters = 7.0f,
        speedMps = 5.0f,
        locationStatus = "active",
        lastUpdatedMillis = 1_750_000_000_000L,
      ),
      RiderLocationDoc(
        riderId = "r_stale",
        riderName = "Off Duty Rider",
        dutyStatus = "off_duty",
        latitude = 31.4700,
        longitude = 74.4000,
        accuracyMeters = 15.0f,
        locationStatus = "stopped",
        lastUpdatedMillis = 1_749_999_000_000L,
      ),
      RiderLocationDoc(
        riderId = "r_denied",
        riderName = "Denied Rider",
        dutyStatus = "on_duty",
        locationStatus = "permission_denied",
      ),
      RiderLocationDoc(
        riderId = "r_nogps",
        riderName = "No GPS Rider",
        dutyStatus = "on_duty",
        locationStatus = "gps_disabled",
      ),
    )

    var openedExternalPin: Triple<Double, Double, String>? = null
    composeTestRule.setContent {
      AquaFlowTheme {
        OwnerLocationTabContent(
          riders = riders,
          locations = locations,
          horizontalPadding = 16.dp,
          onOpenExternalMap = { lat, lng, label -> openedExternalPin = Triple(lat, lng, label) },
        )
      }
    }

    composeTestRule.onNodeWithTag("owner_location_list").performScrollToNode(hasTestTag("owner_location_card_r_live"))
    composeTestRule.onNodeWithText("Live GPS").assertIsDisplayed()
    composeTestRule.onNodeWithTag("owner_open_map_r_live").performClick()
    composeTestRule.waitForIdle()
    // Opens built-in OpenStreetMap dialog instead of launching external Google Maps
    composeTestRule.onNodeWithTag("in_app_map_dialog").assertIsDisplayed()
    assertEquals(null, openedExternalPin)
    composeTestRule.onNodeWithTag("in_app_map_close_button").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("owner_location_list").performScrollToNode(hasTestTag("owner_location_card_r_stale"))
    composeTestRule.onNodeWithText("Last known (off duty)").assertIsDisplayed()

    composeTestRule.onNodeWithTag("owner_location_list").performScrollToNode(hasTestTag("owner_location_card_r_denied"))
    composeTestRule.onNodeWithText("Permission denied").assertIsDisplayed()

    composeTestRule.onNodeWithTag("owner_location_list").performScrollToNode(hasTestTag("owner_location_card_r_nogps"))
    composeTestRule.onNodeWithText("GPS off").assertIsDisplayed()
  }

  @Test
  @Config(qualifiers = "w320dp-h568dp")
  fun ownerAllOperationalTabs_compactNarrowPhoneHighFontScale_renderCleanly() {
    var tab by mutableStateOf(OwnerConsoleTab.DASHBOARD)
    val riders = listOf(RiderProfileDoc(uid = "r1", fullName = "Bilal Ahmed", email = "bilal@example.com", assignedArea = "Model Town", dutyStatus = "on_duty", accountStatus = "active"))
    val customers = listOf(CustomerProfileDoc(uid = "c1", fullName = "Amina Tariq", email = "amina@example.com", area = "DHA Phase 5", bottleRate = 120.0))
    val orders = listOf(OrderDoc(id = "o1", customerId = "c1", customerDisplayName = "Amina Tariq", bottleQuantity = 3, timeSlot = "Morning", status = "pending"))
    val deliveries = listOf(DeliveryDoc(id = "d1", customerId = "c1", riderId = "r1", orderId = "o1", bottlesDelivered = 3, status = "delivered"))
    val stock = listOf(DailyStockRecordDoc(id = "s1", branchId = "main", recordDate = "2026-12-22", filledBottles = 100, emptyBottles = 40, damagedBottles = 2))
    val complaints = listOf(ComplaintDoc(id = "cmp1", customerId = "c1", category = "Delivery", message = "Gate closed", status = "open"))
    val urgents = listOf(UrgentRequestDoc(id = "urg1", customerId = "c1", bottleQuantity = 2, reason = "Guests", status = "pending"))
    val ledger = listOf(LedgerEntryDoc(id = "l1", customerId = "c1", entryType = "monthly_bill", amount = 1800.0, description = "Dec bill"))

    composeTestRule.setContent {
      val d = LocalDensity.current
      CompositionLocalProvider(LocalDensity provides Density(d.density, fontScale = 1.5f)) {
        AquaFlowTheme {
          OwnerPaymentsConsoleContent(
            ownerName = "Plant Owner",
            isPrimaryOwner = true,
            selectedTab = tab,
            actionState = OwnerActionState(),
            customers = customers,
            submissions = emptyList(),
            cashCollections = emptyList(),
            monthlyBills = emptyList(),
            handovers = emptyList(),
            deliveries = deliveries,
            riders = riders,
            orders = orders,
            complaints = complaints,
            urgentRequests = urgents,
            dailyStockRecords = stock,
            ledgerEntries = ledger,
            onSelectTab = { tab = it },
            onDismissBanner = {},
            onVerifySubmission = { _, _ -> },
            onRejectSubmission = { _, _ -> },
            onUpdateRate = { _, _ -> },
            onGenerateBill = { _, _, _ -> },
            onSubmitHandover = { _, _, _, _ -> },
            onSignOut = {},
          )
        }
      }
    }

    OwnerConsoleTab.entries.forEach { target ->
      tab = target
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("aqua_app_background_light").assertIsDisplayed()
    }
  }

  @Test
  @Config(qualifiers = "w360dp-h840dp")
  fun backdropAndOwnerDashboard_tallPhoneUrduRtl_rendersCleanly() {
    composeTestRule.setContent {
      CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalAppLanguage provides AppLanguage.URDU,
        LocalAppStrings provides UrduStrings,
      ) {
        AquaFlowTheme {
          OwnerPaymentsConsoleContent(
            ownerName = "پلانٹ اونر",
            isPrimaryOwner = true,
            selectedTab = OwnerConsoleTab.DASHBOARD,
            actionState = OwnerActionState(),
            customers = emptyList(),
            submissions = emptyList(),
            cashCollections = emptyList(),
            monthlyBills = emptyList(),
            handovers = emptyList(),
            onSelectTab = {},
            onDismissBanner = {},
            onVerifySubmission = { _, _ -> },
            onRejectSubmission = { _, _ -> },
            onUpdateRate = { _, _ -> },
            onGenerateBill = { _, _, _ -> },
            onSubmitHandover = { _, _, _, _ -> },
            onSignOut = {},
          )
        }
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("aqua_app_background_light").assertIsDisplayed()
    composeTestRule.onNodeWithTag("owner_dashboard_list").assertIsDisplayed()
  }

  @Test
  @Config(qualifiers = "w840dp-h600dp-land")
  fun aquaAppBackground_darkAndLight_renderOnTabletLandscape() {
    var variant by mutableStateOf(AquaBackdropVariant.DARK)
    composeTestRule.setContent {
      AquaFlowTheme {
        AquaAppBackground(variant = variant) {}
      }
    }

    composeTestRule.onNodeWithTag("aqua_app_background_dark").assertIsDisplayed()
    variant = AquaBackdropVariant.LIGHT
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("aqua_app_background_light").assertIsDisplayed()
  }
}
