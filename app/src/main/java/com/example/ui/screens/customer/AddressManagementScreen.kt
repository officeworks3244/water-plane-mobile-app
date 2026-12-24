package com.example.ui.screens.customer

import android.Manifest
import android.content.pm.PackageManager
import android.location.Geocoder
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.Locale

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddLocationAlt
import androidx.compose.material.icons.outlined.EditLocationAlt
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.LocationCity
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.components.AquaAppBackground
import com.example.components.AquaBackdropVariant
import com.example.components.AquaEmptyView
import com.example.components.AquaOperationSnackbarHost
import com.example.components.AquaNoticeBanner
import com.example.components.OpenStreetMapPicker
import com.example.components.AquaPrimaryButton
import com.example.components.AquaSecondaryButton
import com.example.components.AquaTextField
import com.example.components.CustomerPageHeader
import com.example.components.SectionCard
import com.example.components.adaptiveHorizontalPadding
import com.example.localization.LocalAppLanguage
import com.example.localization.LocalAppStrings
import com.example.localization.bidiLtr
import com.example.localization.localizedString
import com.example.models.AuthNoticeKind
import com.example.models.DeliveryAddress
import com.example.ui.theme.AquaFlowThemeTokens
import com.example.utils.Validators

@Composable
fun AddressManagementScreen(
  addresses: List<DeliveryAddress>,
  isSaving: Boolean,
  actionMessage: String?,
  isActionError: Boolean,
  onDismissMessage: () -> Unit,
  onBack: () -> Unit,
  onSaveAddress: (DeliveryAddress, setAsDefault: Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  val extended = AquaFlowThemeTokens.extended
  val strings = LocalAppStrings.current
  val language = LocalAppLanguage.current
  val focusManager = LocalFocusManager.current
  val context = androidx.compose.ui.platform.LocalContext.current
  val scope = rememberCoroutineScope()
  var locationMode by rememberSaveable { mutableStateOf("manual") }
  var latitude by rememberSaveable { mutableStateOf<Double?>(null) }
  var longitude by rememberSaveable { mutableStateOf<Double?>(null) }
  var isResolvingLocation by rememberSaveable { mutableStateOf(false) }
  var locationError by rememberSaveable { mutableStateOf<String?>(null) }
  var retryLocationAfterPermission by rememberSaveable { mutableStateOf(false) }

  var showEditor by rememberSaveable { mutableStateOf(false) }
  var editingId by rememberSaveable { mutableStateOf<String?>(null) }
  var label by rememberSaveable { mutableStateOf(strings.addressHomeDefaultLabel) }
  var streetHouse by rememberSaveable { mutableStateOf("") }
  var addressLine by rememberSaveable { mutableStateOf("") }
  var area by rememberSaveable { mutableStateOf("") }
  var landmark by rememberSaveable { mutableStateOf("") }
  var setAsDefault by rememberSaveable { mutableStateOf(true) }

  var streetErr by rememberSaveable { mutableStateOf<Int?>(null) }
  var addressErr by rememberSaveable { mutableStateOf<Int?>(null) }
  var areaErr by rememberSaveable { mutableStateOf<Int?>(null) }
  var landmarkErr by rememberSaveable { mutableStateOf<Int?>(null) }

  suspend fun applySelectedLocation(lat: Double, lng: Double) {
    latitude = lat
    longitude = lng
    isResolvingLocation = true
    locationError = null
    try {
      val result = withContext(Dispatchers.IO) {
        @Suppress("DEPRECATION")
        Geocoder(context, Locale.getDefault()).getFromLocation(lat, lng, 1)?.firstOrNull()
      }
      if (result != null) {
        addressLine = result.thoroughfare.orEmpty()
        area = listOfNotNull(result.subLocality, result.locality, result.subAdminArea).firstOrNull { it.isNotBlank() }.orEmpty()
        if (area.isBlank()) area = result.adminArea.orEmpty()
        addressErr = null
        areaErr = null
      } else {
        locationError = "Map pin selected. Please enter street and area manually if they are not filled."
      }
    } catch (_: Exception) {
      locationError = "Location selected. Please enter street and area manually if needed."
    } finally {
      isResolvingLocation = false
    }
  }

  val locationPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
    if (grants[Manifest.permission.ACCESS_FINE_LOCATION] == true || grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true) {
      retryLocationAfterPermission = true
    } else {
      locationError = "Location permission denied. Please use Manual Entry."
    }
  }

  fun requestCurrentLocation() {
    val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    if (!fine && !coarse) {
      locationPermissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
      return
    }
    scope.launch {
      isResolvingLocation = true
      locationError = null
      try {
        val location = LocationServices.getFusedLocationProviderClient(context).getCurrentLocation(
          if (fine) Priority.PRIORITY_HIGH_ACCURACY else Priority.PRIORITY_BALANCED_POWER_ACCURACY,
          CancellationTokenSource().token,
        ).await()
        if (location == null) locationError = "Current location is unavailable. Enable GPS or choose a point on the map."
        else {
          locationMode = "map"
          applySelectedLocation(location.latitude, location.longitude)
        }
      } catch (_: SecurityException) {
        locationError = "Location permission is required. You can use Manual Entry instead."
      } catch (_: Exception) {
        locationError = "Could not get current location. Please try again or use Manual Entry."
      } finally {
        isResolvingLocation = false
      }
    }
  }

  LaunchedEffect(retryLocationAfterPermission) {
    if (retryLocationAfterPermission) {
      retryLocationAfterPermission = false
      requestCurrentLocation()
    }
  }

  fun startAdd() {
    editingId = null
    label = if (addresses.isEmpty()) strings.addressHomeDefaultLabel else strings.addressSecondaryLabel
    streetHouse = ""
    addressLine = ""
    area = ""
    landmark = ""
    latitude = null
    longitude = null
    locationMode = "manual"
    locationError = null
    setAsDefault = true
    streetErr = null
    addressErr = null
    areaErr = null
    landmarkErr = null
    showEditor = true
  }

  fun startEdit(address: DeliveryAddress) {
    editingId = address.id
    label = address.label
    streetHouse = address.streetHouseNumber
    addressLine = address.addressLine
    area = address.area
    landmark = address.landmark
    latitude = address.latitude
    longitude = address.longitude
    locationMode = if (address.latitude != null && address.longitude != null) "map" else "manual"
    locationError = null
    setAsDefault = address.isDefault
    streetErr = null
    addressErr = null
    areaErr = null
    landmarkErr = null
    showEditor = true
  }

  fun submitEditor() {
    focusManager.clearFocus()
    streetErr = Validators.validateStreetHouseNumber(streetHouse)
    addressErr = Validators.validateDeliveryAddress(addressLine)
      ?: Validators.validateCombinedAddressLength(streetHouse, addressLine, landmark)
    areaErr = Validators.validateArea(area)
    landmarkErr = Validators.validateLandmark(landmark)

    if (listOf(streetErr, addressErr, areaErr, landmarkErr).all { it == null }) {
      val updated = DeliveryAddress(
        id = editingId ?: DeliveryAddress.newId(),
        label = label.trim().ifBlank { strings.profileAddressLabel },
        streetHouseNumber = streetHouse.trim(),
        addressLine = addressLine.trim(),
        area = area.trim(),
        landmark = landmark.trim(),
        latitude = latitude,
        longitude = longitude,
        isDefault = setAsDefault,
      )
      onSaveAddress(updated, setAsDefault)
      if (setAsDefault || addresses.isEmpty()) {
        showEditor = false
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
          .padding(horizontal = horizontalPadding, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
      CustomerPageHeader(
        eyebrow = strings.addressesEyebrow,
        title = localizedString(R.string.addresses_title),
        subtitle = localizedString(R.string.addresses_subtitle),
        onBack = onBack,
      )

      AquaNoticeBanner(
        kind = AuthNoticeKind.INFO,
        title = localizedString(R.string.addresses_rules_note_title),
        message = localizedString(R.string.addresses_rules_note_body),
      )

      if (showEditor) {
        SectionCard(
          title = if (editingId == null) localizedString(R.string.addresses_add_cta) else strings.addressesEditTitle,
          icon = Icons.Outlined.EditLocationAlt,
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
              AquaPrimaryButton(
                text = "Current Location",
                onClick = { requestCurrentLocation() },
                isLoading = isResolvingLocation,
                modifier = Modifier.weight(1f),
                testTag = "addr_current_location_button",
              )
              AquaSecondaryButton(
                text = "Manual Entry",
                onClick = {
                  locationMode = "manual"
                  latitude = null
                  longitude = null
                  locationError = null
                },
                modifier = Modifier.weight(1f),
                testTag = "addr_manual_entry_button",
              )
            }
            if (locationMode == "manual") {
              TextButton(
                onClick = { locationMode = "map" },
                modifier = Modifier.fillMaxWidth().testTag("addr_choose_on_map_button"),
              ) { Text("Or choose exact location on map") }
            }
            if (locationMode == "map") {
              Text("Select the delivery point on the map. Street and area will be filled where map data is available.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              OpenStreetMapPicker(
                latitude = latitude,
                longitude = longitude,
                onLocationPicked = { lat, lng -> scope.launch { applySelectedLocation(lat, lng) } },
                modifier = Modifier.testTag("addr_location_map"),
              )
            }
            locationError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            AquaTextField(
              label = localizedString(R.string.addresses_label_field),
              value = label,
              onValueChange = { label = it },
              placeholder = localizedString(R.string.addresses_label_placeholder),
              leadingIcon = Icons.Outlined.Label,
              testTag = "addr_label_input",
            )
            Text(
              text = "House, plot, street number and floor details must be entered manually.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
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
              testTag = "addr_street_input",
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
              testTag = "addr_line_input",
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
              testTag = "addr_area_input",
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
              testTag = "addr_landmark_input",
            )

            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(horizontal = 12.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = localizedString(R.string.addresses_set_default_toggle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
              )
              Switch(
                checked = setAsDefault,
                onCheckedChange = { setAsDefault = it },
                colors = SwitchDefaults.colors(
                  checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                  checkedTrackColor = MaterialTheme.colorScheme.primary,
                ),
                modifier = Modifier.testTag("addr_default_switch"),
              )
            }

            AquaPrimaryButton(
              text = localizedString(R.string.addresses_save_cta),
              onClick = ::submitEditor,
              isLoading = isSaving,
              testTag = "addr_save_button",
            )
            AquaSecondaryButton(
              text = localizedString(R.string.addresses_cancel_cta),
              onClick = { showEditor = false },
              testTag = "addr_cancel_button",
            )
          }
        }
      } else {
        AquaPrimaryButton(
          text = localizedString(R.string.addresses_add_cta),
          onClick = ::startAdd,
          leadingIcon = Icons.Outlined.AddLocationAlt,
          testTag = "addr_add_button",
        )
      }

      if (addresses.isEmpty() && !showEditor) {
        AquaEmptyView(
          title = localizedString(R.string.addresses_empty_title),
          subtitle = localizedString(R.string.addresses_empty_subtitle),
          actionLabel = localizedString(R.string.addresses_add_cta),
          onAction = ::startAdd,
        )
      } else {
        addresses.forEach { address ->
          Surface(
            modifier = Modifier
              .fillMaxWidth()
              .testTag("address_card_${address.id}"),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(
              width = if (address.isDefault) 1.5.dp else 1.dp,
              color = if (address.isDefault) MaterialTheme.colorScheme.primary else extended.subtleBorder,
            ),
            shadowElevation = 1.dp,
          ) {
            Column(modifier = Modifier.padding(16.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Row(
                  modifier = Modifier.weight(1f),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Box(
                    modifier = Modifier
                      .size(38.dp)
                      .clip(RoundedCornerShape(10.dp))
                      .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                  ) {
                    Icon(
                      imageVector = Icons.Outlined.LocationOn,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(20.dp),
                    )
                  }
                  Spacer(modifier = Modifier.width(10.dp))
                  Text(
                    text = address.label,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                }
                if (address.isDefault) {
                  Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                  ) {
                    Text(
                      text = localizedString(R.string.addresses_default_badge),
                      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                      color = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                  }
                }
              }

              Spacer(modifier = Modifier.height(12.dp))
              Text(
                text = address.displaySummary().ifBlank { strings.addressNoStreetDetails },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              if (address.area.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                  text = strings.addressAreaDisplay(bidiLtr(address.area, language)),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }

              Spacer(modifier = Modifier.height(8.dp))
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(
                  onClick = { startEdit(address) },
                  modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("addr_edit_button"),
                ) {
                  Text(
                    text = localizedString(R.string.addresses_edit_cta),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                  )
                }
              }
            }
          }
        }
      }
      Spacer(modifier = Modifier.height(12.dp))
    }
      AquaOperationSnackbarHost(
        message = actionMessage,
        isError = isActionError,
        onDismiss = onDismissMessage,
        modifier = Modifier.align(Alignment.BottomCenter),
      )
    }
  }
}
