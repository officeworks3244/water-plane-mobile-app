package com.example.ui.screens.customer

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.components.AquaTextField
import com.example.components.CustomerPageHeader
import com.example.components.ProfileStatusBanner
import com.example.components.ReadOnlyAccountRow
import com.example.components.SectionCard
import com.example.components.adaptiveHorizontalPadding
import com.example.localization.LocalAppLanguage
import com.example.localization.LocalAppStrings
import com.example.localization.accountStatusDisplay
import com.example.localization.bidiLtr
import com.example.localization.localizedString
import com.example.models.AuthNoticeKind
import com.example.models.CustomerProfileDoc
import com.example.models.DeliveryAddressCodec
import com.example.utils.Validators

@Composable
fun EditProfileScreen(
  customerDoc: CustomerProfileDoc,
  isSaving: Boolean,
  actionMessage: String?,
  isActionError: Boolean,
  onDismissMessage: () -> Unit,
  onBack: () -> Unit,
  onSaveProfile: (
    fullName: String,
    phone: String,
    streetHouseNumber: String,
    addressLine: String,
    area: String,
    landmark: String,
  ) -> Unit,
  modifier: Modifier = Modifier,
) {
  val strings = LocalAppStrings.current
  val language = LocalAppLanguage.current
  val focusManager = LocalFocusManager.current
  val parsedAddress = DeliveryAddressCodec.parseFromCustomerDoc(customerDoc)

  BackHandler { onBack() }

  var fullName by rememberSaveable(customerDoc.uid) { mutableStateOf(customerDoc.fullName) }
  var phone by rememberSaveable(customerDoc.uid) { mutableStateOf(customerDoc.phone.orEmpty()) }
  var streetHouse by rememberSaveable(customerDoc.uid) { mutableStateOf(parsedAddress?.streetHouseNumber.orEmpty()) }
  var addressLine by rememberSaveable(customerDoc.uid) { mutableStateOf(parsedAddress?.addressLine.orEmpty()) }
  var area by rememberSaveable(customerDoc.uid) { mutableStateOf(customerDoc.area.orEmpty()) }
  var landmark by rememberSaveable(customerDoc.uid) { mutableStateOf(parsedAddress?.landmark.orEmpty()) }

  var fullNameErr by rememberSaveable { mutableStateOf<Int?>(null) }
  var phoneErr by rememberSaveable { mutableStateOf<Int?>(null) }
  var streetErr by rememberSaveable { mutableStateOf<Int?>(null) }
  var addressErr by rememberSaveable { mutableStateOf<Int?>(null) }
  var areaErr by rememberSaveable { mutableStateOf<Int?>(null) }
  var landmarkErr by rememberSaveable { mutableStateOf<Int?>(null) }

  fun saveChanges() {
    focusManager.clearFocus()
    fullNameErr = Validators.validateFullName(fullName)
    phoneErr = Validators.validateMobileNumber(phone)
    streetErr = Validators.validateStreetHouseNumber(streetHouse)
    addressErr = Validators.validateDeliveryAddress(addressLine)
      ?: Validators.validateCombinedAddressLength(streetHouse, addressLine, landmark)
    areaErr = Validators.validateArea(area)
    landmarkErr = Validators.validateLandmark(landmark)

    if (listOf(fullNameErr, phoneErr, streetErr, addressErr, areaErr, landmarkErr).all { it == null }) {
      onSaveProfile(
        fullName.trim(),
        phone.trim(),
        streetHouse.trim(),
        addressLine.trim(),
        area.trim(),
        landmark.trim(),
      )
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
          .padding(horizontal = horizontalPadding, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
      CustomerPageHeader(
        eyebrow = strings.regEyebrow,
        title = localizedString(R.string.edit_profile_title),
        subtitle = localizedString(R.string.edit_profile_subtitle),
        onBack = onBack,
      )

      if (!actionMessage.isNullOrBlank()) {
        ProfileStatusBanner(
          message = actionMessage,
          isError = isActionError,
          onDismiss = onDismissMessage,
        )
      }

      SectionCard(
        title = localizedString(R.string.profile_section_personal),
        icon = Icons.Outlined.PersonOutline,
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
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
            testTag = "edit_full_name_input",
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
            testTag = "edit_mobile_input",
          )
        }
      }

      SectionCard(
        title = localizedString(R.string.profile_address_label),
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
            testTag = "edit_street_input",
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
            testTag = "edit_address_input",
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
            testTag = "edit_area_input",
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
            testTag = "edit_landmark_input",
          )
        }
      }

      SectionCard(
        title = localizedString(R.string.edit_profile_readonly_section),
        icon = Icons.Outlined.Lock,
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          ReadOnlyAccountRow(localizedString(R.string.profile_email_label), bidiLtr(customerDoc.email, language))
          ReadOnlyAccountRow(strings.accountRoleLabel, strings.customerRoleLabel)
          ReadOnlyAccountRow(
            localizedString(R.string.profile_status_label),
            strings.accountStatusDisplay(customerDoc.accountStatus),
          )
        }
      }

      AquaNoticeBanner(
        kind = AuthNoticeKind.INFO,
        title = strings.protectedInfoTitle,
        message = localizedString(R.string.profile_readonly_notice),
      )

      AquaPrimaryButton(
        text = localizedString(R.string.edit_profile_save_cta),
        onClick = ::saveChanges,
        isLoading = isSaving,
        testTag = "edit_profile_save_button",
      )
      Spacer(modifier = Modifier.height(12.dp))
    }
    }
  }
}
