package com.example.ui.screens.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocationCity
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.components.AquaAppBackground
import com.example.components.AquaBackdropVariant
import com.example.components.AquaNoticeBanner
import com.example.components.AquaPasswordField
import com.example.components.AquaPrimaryButton
import com.example.components.AquaTextField
import com.example.components.CustomerPageHeader
import com.example.components.GoogleSignInButton
import com.example.components.SectionCard
import com.example.components.adaptiveHorizontalPadding
import com.example.localization.LocalAppStrings
import com.example.localization.localizedString
import com.example.models.AuthNoticeKind
import com.example.models.CustomerRegistrationDraft
import com.example.ui.theme.AquaFlowTheme
import com.example.utils.Validators

/**
 * Customer-only registration screen.
 * Supports Firebase Email/Password registration and Google Sign-In.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomerRegistrationScreen(
  initialDraft: CustomerRegistrationDraft,
  isAuthenticating: Boolean,
  authErrorMessage: String?,
  onBack: () -> Unit,
  onNavigateToLogin: () -> Unit,
  onValidatedGoogleSignIn: (CustomerRegistrationDraft) -> Unit,
  onValidatedEmailPassword: (CustomerRegistrationDraft, String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val focusManager = LocalFocusManager.current
  val strings = LocalAppStrings.current
  var fullName by rememberSaveable { mutableStateOf(initialDraft.fullName) }
  var email by rememberSaveable { mutableStateOf(initialDraft.email) }
  var phone by rememberSaveable { mutableStateOf(initialDraft.phone) }
  var streetHouse by rememberSaveable { mutableStateOf(initialDraft.streetHouseNumber) }
  var addressLine by rememberSaveable { mutableStateOf(initialDraft.addressLine) }
  var area by rememberSaveable { mutableStateOf(initialDraft.area) }
  var landmark by rememberSaveable { mutableStateOf(initialDraft.landmark) }
  var password by rememberSaveable { mutableStateOf("") }
  var confirmPassword by rememberSaveable { mutableStateOf("") }
  var passwordVisible by rememberSaveable { mutableStateOf(false) }
  var confirmPasswordVisible by rememberSaveable { mutableStateOf(false) }
  var passwordError by rememberSaveable { mutableStateOf<String?>(null) }
  var confirmPasswordError by rememberSaveable { mutableStateOf<String?>(null) }

  var fullNameErr by rememberSaveable { mutableStateOf<Int?>(null) }
  var emailErr by rememberSaveable { mutableStateOf<Int?>(null) }
  var phoneErr by rememberSaveable { mutableStateOf<Int?>(null) }
  var streetErr by rememberSaveable { mutableStateOf<Int?>(null) }
  var addressErr by rememberSaveable { mutableStateOf<Int?>(null) }
  var areaErr by rememberSaveable { mutableStateOf<Int?>(null) }
  var landmarkErr by rememberSaveable { mutableStateOf<Int?>(null) }

  fun validatedDraft(): CustomerRegistrationDraft? {
    focusManager.clearFocus()
    fullNameErr = Validators.validateFullName(fullName)
    emailErr = Validators.validateOwnerEmail(email)
    phoneErr = Validators.validateMobileNumber(phone)
    streetErr = Validators.validateStreetHouseNumber(streetHouse)
    addressErr = Validators.validateDeliveryAddress(addressLine)
      ?: Validators.validateCombinedAddressLength(streetHouse, addressLine, landmark)
    areaErr = Validators.validateArea(area)
    landmarkErr = Validators.validateLandmark(landmark)
    if (listOf(fullNameErr, emailErr, phoneErr, streetErr, addressErr, areaErr, landmarkErr).any { it != null }) return null
    return CustomerRegistrationDraft(
      fullName = fullName.trim(),
      email = email.trim(),
      phone = phone.trim(),
      streetHouseNumber = streetHouse.trim(),
      addressLine = addressLine.trim(),
      area = area.trim(),
      landmark = landmark.trim(),
    )
  }

  fun validateAndContinue() {
    validatedDraft()?.let(onValidatedGoogleSignIn)
  }

  fun validateAndRegisterWithEmail() {
    val draft = validatedDraft() ?: return
    passwordError = when {
      password.length < 8 -> "Password must contain at least 8 characters."
      else -> null
    }
    confirmPasswordError = if (confirmPassword != password) "Passwords do not match." else null
    if (passwordError == null && confirmPasswordError == null) {
      onValidatedEmailPassword(draft, password)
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
        eyebrow = localizedString(R.string.reg_eyebrow),
        title = localizedString(R.string.reg_title),
        subtitle = localizedString(R.string.reg_subtitle),
        onBack = onBack,
      )

      AquaNoticeBanner(
        kind = AuthNoticeKind.INFO,
        title = localizedString(R.string.reg_role_locked_title),
        message = localizedString(R.string.reg_role_locked_body),
        testTag = "reg_role_locked_banner",
      )

      if (!authErrorMessage.isNullOrBlank()) {
        AquaNoticeBanner(
          kind = AuthNoticeKind.WARNING,
          title = localizedString(R.string.state_error_title),
          message = authErrorMessage,
          testTag = "reg_error_banner",
        )
      }

      SectionCard(
        title = strings.profileSectionPersonal,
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
            testTag = "reg_full_name_input",
          )
          AquaTextField(
            label = localizedString(R.string.reg_email_label),
            value = email,
            onValueChange = {
              email = it
              emailErr = null
            },
            placeholder = localizedString(R.string.reg_email_placeholder),
            leadingIcon = Icons.Outlined.Email,
            errorText = emailErr?.let { localizedString(it) },
            keyboardType = KeyboardType.Email,
            testTag = "reg_email_input",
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
            testTag = "reg_mobile_input",
          )
        }
      }

      SectionCard(
        title = "Create your password",
        icon = Icons.Outlined.Email,
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          AquaPasswordField(
            label = "Password",
            value = password,
            onValueChange = { password = it; passwordError = null },
            placeholder = "At least 8 characters",
            passwordVisible = passwordVisible,
            onToggleVisibility = { passwordVisible = !passwordVisible },
            errorText = passwordError,
            testTag = "reg_password_input",
          )
          AquaPasswordField(
            label = "Confirm password",
            value = confirmPassword,
            onValueChange = { confirmPassword = it; confirmPasswordError = null },
            placeholder = "Enter password again",
            passwordVisible = confirmPasswordVisible,
            onToggleVisibility = { confirmPasswordVisible = !confirmPasswordVisible },
            errorText = confirmPasswordError,
            testTag = "reg_confirm_password_input",
          )
        }
      }

      SectionCard(
        title = strings.ordersAddressSelectLabel,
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
            testTag = "reg_street_input",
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
            testTag = "reg_address_input",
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
            testTag = "reg_area_input",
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
            testTag = "reg_landmark_input",
          )
        }
      }

      GoogleSignInButton(
        onClick = ::validateAndContinue,
        isLoading = isAuthenticating,
        modifier = Modifier.fillMaxWidth(),
      )

      AquaPrimaryButton(
        text = "Create account with email",
        onClick = ::validateAndRegisterWithEmail,
        isLoading = isAuthenticating,
        testTag = "reg_submit_button",
      )

      FlowRow(
        modifier = Modifier
          .fillMaxWidth()
          .padding(bottom = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalArrangement = Arrangement.Center,
      ) {
        Text(
          text = localizedString(R.string.reg_already_account),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.align(Alignment.CenterVertically),
        )
        TextButton(
          onClick = onNavigateToLogin,
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("reg_sign_in_link"),
        ) {
          Text(
            text = localizedString(R.string.reg_sign_in_link),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }
      Spacer(modifier = Modifier.height(8.dp))
    }
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun CustomerRegistrationPreview() {
  AquaFlowTheme {
    CustomerRegistrationScreen(
      initialDraft = CustomerRegistrationDraft(),
      isAuthenticating = false,
      authErrorMessage = null,
      onBack = {},
      onNavigateToLogin = {},
      onValidatedGoogleSignIn = {},
      onValidatedEmailPassword = { _, _ -> },
    )
  }
}
