package com.example.ui.screens.customer.orders

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Notes
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.components.AquaAppBackground
import com.example.components.AquaBackdropVariant
import com.example.components.AquaEmptyView
import com.example.components.AquaErrorView
import com.example.components.AquaLoadingView
import com.example.components.AquaPrimaryButton
import com.example.components.AquaTextField
import com.example.components.CustomerPageHeader
import com.example.components.DeliveryTimeSlotSelector
import com.example.components.ProfileStatusBanner
import com.example.components.SavedAddressPicker
import com.example.components.SectionCard
import com.example.components.UrgentRequestCard
import com.example.components.adaptiveHorizontalPadding
import com.example.localization.LocalAppStrings
import com.example.localization.localizedString
import com.example.models.DeliveryAddress
import com.example.models.DeliveryTimeSlot
import com.example.models.UiState
import com.example.models.UrgentRequestListItem
import com.example.models.UrgentRequestReasonCodec
import com.example.ui.theme.AquaFlowThemeTokens
import com.example.utils.Validators

@Composable
fun UrgentWaterRequestScreen(
  savedAddresses: List<DeliveryAddress>,
  fallbackAddress: String,
  requestsState: UiState<List<UrgentRequestListItem>>,
  isSubmitting: Boolean,
  bannerMessage: String?,
  isBannerError: Boolean,
  onDismissBanner: () -> Unit,
  onSubmitUrgent: (
    quantity: Int,
    preferredTime: String,
    deliveryAddress: String,
    reasonNote: String,
  ) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val strings = LocalAppStrings.current
  val extended = AquaFlowThemeTokens.extended
  val focusManager = LocalFocusManager.current

  BackHandler { onBack() }

  var quantityText by rememberSaveable { mutableStateOf("2") }
  var selectedSlot by rememberSaveable { mutableStateOf(DeliveryTimeSlot.MORNING) }
  var selectedAddressId by rememberSaveable { mutableStateOf<String?>(savedAddresses.firstOrNull()?.id) }
  var reasonText by rememberSaveable { mutableStateOf("") }
  var qtyErr by rememberSaveable { mutableStateOf<Int?>(null) }
  var reasonErr by rememberSaveable { mutableStateOf<Int?>(null) }

  val activeAddress = savedAddresses.firstOrNull { it.id == selectedAddressId }
    ?: savedAddresses.firstOrNull { it.isDefault }
    ?: savedAddresses.firstOrNull()
  val resolvedAddressText = activeAddress?.let { addr ->
    listOf(addr.displaySummary(), addr.area).filter { it.isNotBlank() }.joinToString(", ")
  } ?: fallbackAddress

  fun submit() {
    focusManager.clearFocus()
    qtyErr = Validators.validateUrgentQuantity(quantityText)
    val preview = UrgentRequestReasonCodec.format(selectedSlot.label, resolvedAddressText, reasonText)
    reasonErr = Validators.validateCombinedNoteLength(preview.length)
    if (qtyErr == null && reasonErr == null) {
      onSubmitUrgent(
        quantityText.trim().toInt(),
        selectedSlot.label,
        resolvedAddressText,
        reasonText.trim(),
      )
      reasonText = ""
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
        eyebrow = strings.ordersUrgentTileTitle,
        title = localizedString(R.string.urgent_title),
        subtitle = localizedString(R.string.urgent_subtitle),
        onBack = onBack,
      )

      if (!bannerMessage.isNullOrBlank()) {
        ProfileStatusBanner(
          message = bannerMessage,
          isError = isBannerError,
          onDismiss = onDismissBanner,
        )
      }

      SectionCard(
        title = localizedString(R.string.urgent_title),
        icon = Icons.Outlined.Bolt,
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
          AquaTextField(
            label = localizedString(R.string.urgent_qty_label),
            value = quantityText,
            onValueChange = { raw ->
              if (raw.length <= 3 && raw.all { it.isDigit() }) {
                quantityText = raw
                qtyErr = null
              }
            },
            placeholder = localizedString(R.string.urgent_qty_placeholder),
            leadingIcon = Icons.Outlined.WaterDrop,
            errorText = qtyErr?.let { localizedString(it) },
            keyboardType = KeyboardType.Number,
            testTag = "urgent_qty_input",
          )

          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = localizedString(R.string.urgent_time_label),
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
            DeliveryTimeSlotSelector(
              selectedSlot = selectedSlot,
              onSelectSlot = { selectedSlot = it },
            )
          }

          if (savedAddresses.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Text(
                text = localizedString(R.string.orders_address_select_label),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
              SavedAddressPicker(
                addresses = savedAddresses,
                selectedAddressId = selectedAddressId,
                onSelectAddress = { selectedAddressId = it.id },
              )
            }
          }

          AquaTextField(
            label = localizedString(R.string.urgent_reason_label),
            value = reasonText,
            onValueChange = {
              reasonText = it
              reasonErr = null
            },
            placeholder = localizedString(R.string.urgent_reason_placeholder),
            leadingIcon = Icons.Outlined.Notes,
            errorText = reasonErr?.let { localizedString(it) },
            singleLine = false,
            imeAction = ImeAction.Done,
            testTag = "urgent_reason_input",
          )

          AquaPrimaryButton(
            text = localizedString(R.string.urgent_submit_cta),
            onClick = ::submit,
            isLoading = isSubmitting,
            leadingIcon = Icons.Outlined.Bolt,
            testTag = "urgent_submit_button",
          )
        }
      }

      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, extended.subtleBorder),
      ) {
        Text(
          text = localizedString(R.string.urgent_history_title),
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
          color = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        )
      }

      when (requestsState) {
        is UiState.Idle, is UiState.Loading -> AquaLoadingView()
        is UiState.Error -> AquaErrorView(
          subtitle = requestsState.message ?: strings.stateErrorSubtitle,
          onRetry = onBack,
        )
        is UiState.Empty -> AquaEmptyView(
          title = localizedString(R.string.urgent_empty_title),
          subtitle = localizedString(R.string.urgent_empty_sub),
        )
        is UiState.Success -> {
          Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            requestsState.data.forEach { req ->
              UrgentRequestCard(item = req)
            }
          }
        }
      }
      Spacer(modifier = Modifier.height(12.dp))
    }
    }
  }
}
