package com.example.ui.screens.customer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocationCity
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.components.AquaAppBackground
import com.example.components.AquaBackdropVariant
import com.example.components.AquaNoticeBanner
import com.example.components.AquaPrimaryButton
import com.example.components.AquaSecondaryButton
import com.example.components.AquaTextField
import com.example.components.CustomerPageHeader
import com.example.components.DailyBottleQuantityPicker
import com.example.components.DeliveryPlanSelector
import com.example.components.DeliveryTimeSlotSelector
import com.example.components.ProfileStatusBanner
import com.example.components.ReadOnlyAccountRow
import com.example.components.SectionCard
import com.example.components.adaptiveHorizontalPadding
import com.example.localization.LocalAppLanguage
import com.example.localization.LocalAppStrings
import com.example.localization.bidiLtr
import com.example.localization.localizedString
import com.example.models.AuthNoticeKind
import com.example.models.CustomerRegistrationDraft
import com.example.models.DeliveryTimeSlot
import com.example.models.PaymentPlan
import com.example.models.UserDocument
import com.example.utils.Validators

/**
 * Shown immediately after first-time Google Sign-In when `customers/{uid}` does not exist yet.
 * Writes the new customer document once via FirestoreCustomerProfileRepository.
 */
@Composable
fun CustomerProfileCompletionScreen(
  authenticatedUser: UserDocument,
  draft: CustomerRegistrationDraft,
  isSaving: Boolean,
  actionMessage: String?,
  isActionError: Boolean,
  onDismissMessage: () -> Unit,
  onSaveProfile: (
    fullName: String,
    phone: String,
    streetHouseNumber: String,
    addressLine: String,
    area: String,
    landmark: String,
    paymentPlan: PaymentPlan,
    dailyBottleQuantity: Int,
    preferredTimeSlot: DeliveryTimeSlot,
  ) -> Unit,
  onSignOut: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val strings = LocalAppStrings.current
  val language = LocalAppLanguage.current
  val focusManager = LocalFocusManager.current
  var fullName by rememberSaveable { mutableStateOf(draft.fullName.ifBlank { authenticatedUser.fullName }) }
  var phone by rememberSaveable { mutableStateOf(draft.phone) }
  var streetHouse by rememberSaveable { mutableStateOf(draft.streetHouseNumber) }
  var addressLine by rememberSaveable { mutableStateOf(draft.addressLine) }
  var area by rememberSaveable { mutableStateOf(draft.area) }
  var landmark by rememberSaveable { mutableStateOf(draft.landmark) }
  var selectedPlan by rememberSaveable { mutableStateOf(PaymentPlan.MONTHLY) }
  var quantityText by rememberSaveable { mutableStateOf("2") }
  var selectedSlot by rememberSaveable { mutableStateOf(DeliveryTimeSlot.MORNING) }
  var currentStep by rememberSaveable { mutableIntStateOf(0) }

  var fullNameErr by rememberSaveable { mutableStateOf<Int?>(null) }
  var phoneErr by rememberSaveable { mutableStateOf<Int?>(null) }
  var streetErr by rememberSaveable { mutableStateOf<Int?>(null) }
  var addressErr by rememberSaveable { mutableStateOf<Int?>(null) }
  var areaErr by rememberSaveable { mutableStateOf<Int?>(null) }
  var landmarkErr by rememberSaveable { mutableStateOf<Int?>(null) }
  var qtyErr by rememberSaveable { mutableStateOf<Int?>(null) }

  fun submit() {
    focusManager.clearFocus()
    fullNameErr = Validators.validateFullName(fullName)
    phoneErr = Validators.validateMobileNumber(phone)
    streetErr = Validators.validateStreetHouseNumber(streetHouse)
    addressErr = Validators.validateDeliveryAddress(addressLine)
      ?: Validators.validateCombinedAddressLength(streetHouse, addressLine, landmark)
    areaErr = Validators.validateArea(area)
    landmarkErr = Validators.validateLandmark(landmark)
    qtyErr = Validators.validateDailyQuantity(quantityText)

    val valid = listOf(fullNameErr, phoneErr, streetErr, addressErr, areaErr, landmarkErr, qtyErr)
      .all { it == null }
    if (valid) {
      onSaveProfile(
        fullName.trim(),
        phone.trim(),
        streetHouse.trim(),
        addressLine.trim(),
        area.trim(),
        landmark.trim(),
        selectedPlan,
        quantityText.trim().toInt(),
        selectedSlot,
      )
    }
  }

  fun advanceStep() {
    focusManager.clearFocus()
    when (currentStep) {
      0 -> {
        fullNameErr = Validators.validateFullName(fullName)
        phoneErr = Validators.validateMobileNumber(phone)
        if (fullNameErr == null && phoneErr == null) {
          currentStep = 1
        }
      }
      1 -> {
        streetErr = Validators.validateStreetHouseNumber(streetHouse)
        addressErr = Validators.validateDeliveryAddress(addressLine)
          ?: Validators.validateCombinedAddressLength(streetHouse, addressLine, landmark)
        areaErr = Validators.validateArea(area)
        landmarkErr = Validators.validateLandmark(landmark)
        if (streetErr == null && addressErr == null && areaErr == null && landmarkErr == null) {
          currentStep = 2
        }
      }
    }
  }

  AquaAppBackground(
    variant = AquaBackdropVariant.LIGHT,
    modifier = modifier,
  ) {
    BoxWithConstraints(
      modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .imePadding(),
      contentAlignment = Alignment.TopCenter,
    ) {
      val horizontalPadding = adaptiveHorizontalPadding(maxWidth, compact = 14.dp, standard = 20.dp, expanded = 28.dp)

      Column(
        modifier = Modifier
          .fillMaxSize()
          .widthIn(max = 600.dp)
          .verticalScroll(rememberScrollState())
          .padding(horizontal = horizontalPadding, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
      CustomerPageHeader(
        eyebrow = localizedString(R.string.complete_profile_eyebrow),
        title = localizedString(R.string.complete_profile_title),
        subtitle = "Complete your profile in a few simple steps.",
      )
      Text(
        text = "Step ${currentStep + 1} of 3",
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),
        color = MaterialTheme.colorScheme.onBackground,
      )
      LinearProgressIndicator(
        progress = { (currentStep + 1) / 3f },
        modifier = Modifier.fillMaxWidth().height(8.dp),
      )

      if (!actionMessage.isNullOrBlank()) {
        ProfileStatusBanner(
          message = actionMessage,
          isError = isActionError,
          onDismiss = onDismissMessage,
        )
      }

      if (currentStep == 0) SectionCard(
        title = localizedString(R.string.complete_profile_verified_email),
        icon = Icons.Outlined.PersonOutline,
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          ReadOnlyAccountRow(
            label = localizedString(R.string.profile_email_label),
            value = bidiLtr(authenticatedUser.email, language),
          )
          ReadOnlyAccountRow(
            label = strings.accountRoleLabel,
            value = strings.customerRoleLabel,
          )
          AquaTextField(
            label = localizedString(R.string.reg_full_name_label),
            value = fullName,
            onValueChange = {
              fullName = it
              fullNameErr = null
            },
            placeholder = localizedString(R.string.reg_full_name_placeholder),
            leadingIcon = Icons.Outlined.PersonOutline,
            errorText = fullNameErr?.let { localizedString(it) },
            testTag = "complete_full_name_input",
          )
          AquaTextField(
            label = localizedString(R.string.reg_mobile_label),
            value = phone,
            onValueChange = {
              phone = it
              phoneErr = null
            },
            placeholder = localizedString(R.string.reg_mobile_placeholder),
            leadingIcon = Icons.Outlined.Phone,
            errorText = phoneErr?.let { localizedString(it) },
            keyboardType = KeyboardType.Phone,
            testTag = "complete_mobile_input",
          )
        }
      }

      if (currentStep == 1) SectionCard(
        title = localizedString(R.string.profile_addresses_title),
        icon = Icons.Outlined.LocationOn,
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
          AquaTextField(
            label = localizedString(R.string.reg_street_label),
            value = streetHouse,
            onValueChange = {
              streetHouse = it
              streetErr = null
            },
            placeholder = localizedString(R.string.reg_street_placeholder),
            leadingIcon = Icons.Outlined.Home,
            errorText = streetErr?.let { localizedString(it) },
            testTag = "complete_street_input",
          )
          AquaTextField(
            label = localizedString(R.string.reg_address_label),
            value = addressLine,
            onValueChange = {
              addressLine = it
              addressErr = null
            },
            placeholder = localizedString(R.string.reg_address_placeholder),
            leadingIcon = Icons.Outlined.LocationOn,
            errorText = addressErr?.let { localizedString(it) },
            singleLine = false,
            testTag = "complete_address_input",
          )
          AquaTextField(
            label = localizedString(R.string.reg_area_label),
            value = area,
            onValueChange = {
              area = it
              areaErr = null
            },
            placeholder = localizedString(R.string.reg_area_placeholder),
            leadingIcon = Icons.Outlined.LocationCity,
            errorText = areaErr?.let { localizedString(it) },
            testTag = "complete_area_input",
          )
          AquaTextField(
            label = localizedString(R.string.reg_landmark_label),
            value = landmark,
            onValueChange = {
              landmark = it
              landmarkErr = null
            },
            placeholder = localizedString(R.string.reg_landmark_placeholder),
            leadingIcon = Icons.Outlined.Place,
            errorText = landmarkErr?.let { localizedString(it) },
            imeAction = ImeAction.Done,
            testTag = "complete_landmark_input",
          )
        }
      }

      if (currentStep == 2) SectionCard(
        title = localizedString(R.string.prefs_title),
        icon = Icons.Outlined.Tune,
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
          DeliveryPlanSelector(
            selectedPlan = selectedPlan,
            onSelectPlan = { selectedPlan = it },
          )
          DailyBottleQuantityPicker(
            quantityText = quantityText,
            onQuantityTextChange = {
              quantityText = it
              qtyErr = null
            },
            errorText = qtyErr?.let { localizedString(it) },
          )
          DeliveryTimeSlotSelector(
            selectedSlot = selectedSlot,
            onSelectSlot = { selectedSlot = it },
          )
        }
      }

      if (currentStep == 2) {
        AquaNoticeBanner(
          kind = AuthNoticeKind.INFO,
          title = strings.pricingAndBalancesTitle,
          message = localizedString(R.string.prefs_owner_rate_note),
        )
      }

      androidx.compose.foundation.layout.Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (currentStep > 0) {
          AquaSecondaryButton(
            text = "Back",
            onClick = { currentStep-- },
            modifier = Modifier.weight(1f),
          )
        }
        if (currentStep < 2) {
          AquaPrimaryButton(
            text = "Continue",
            onClick = ::advanceStep,
            modifier = Modifier.weight(1f),
            testTag = "complete_profile_continue_button",
          )
        } else {
          AquaPrimaryButton(
            text = localizedString(R.string.complete_profile_cta),
            onClick = ::submit,
            isLoading = isSaving,
            modifier = Modifier.weight(1f),
            testTag = "complete_profile_submit_button",
          )
        }
      }

      AquaSecondaryButton(
        text = localizedString(R.string.profile_sign_out),
        onClick = onSignOut,
        testTag = "complete_profile_sign_out_button",
      )
      Spacer(modifier = Modifier.height(12.dp))
    }
    }
  }
}
