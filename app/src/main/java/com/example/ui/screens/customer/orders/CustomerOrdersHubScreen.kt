package com.example.ui.screens.customer.orders

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Notes
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.components.AquaNoticeBanner
import com.example.components.AquaPrimaryButton
import com.example.components.AquaTextField
import com.example.components.DailyBottleQuantityPicker
import com.example.components.DeliveryDateChipRow
import com.example.components.DeliveryTimeSlotSelector
import com.example.components.OrderStatusBadge
import com.example.components.OrderSummaryCard
import com.example.components.ProfileStatusBanner
import com.example.components.SavedAddressPicker
import com.example.components.SectionCard
import com.example.components.adaptiveHorizontalPadding
import com.example.localization.LocalAppLanguage
import com.example.localization.LocalAppStrings
import com.example.localization.bidiLtr
import com.example.localization.displayTimeSlot
import com.example.localization.localizedString
import com.example.models.AuthNoticeKind
import com.example.models.CustomerProfileDoc
import com.example.models.DeliveryAddress
import com.example.models.DeliveryTimeSlot
import com.example.models.OrderDisplayStatus
import com.example.models.OrderListItem
import com.example.models.OrderNotesCodec
import com.example.ui.theme.AquaFlowThemeTokens
import com.example.utils.Validators
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerOrdersHubScreen(
  isAuthenticated: Boolean,
  customerDoc: CustomerProfileDoc?,
  savedAddresses: List<DeliveryAddress>,
  activeOrder: OrderListItem?,
  isSubmitting: Boolean,
  bannerMessage: String?,
  isBannerError: Boolean,
  onDismissBanner: () -> Unit,
  onSubmitOrder: (
    quantity: Int,
    deliveryDate: String,
    timeSlot: String,
    deliveryAddress: String,
    customerNote: String,
  ) -> Unit,
  onOpenOrderHistory: () -> Unit,
  onOpenOrderDetails: (OrderListItem) -> Unit,
  onOpenUrgentRequest: () -> Unit,
  onOpenPreferences: () -> Unit,
  onManageAddresses: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val extended = AquaFlowThemeTokens.extended
  val strings = LocalAppStrings.current
  val language = LocalAppLanguage.current
  val focusManager = LocalFocusManager.current

  val todayIso = remember {
    SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
  }
  val tomorrowIso = remember {
    val cal = Calendar.getInstance()
    cal.add(Calendar.DAY_OF_YEAR, 1)
    SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(cal.time)
  }

  val defaultQty = (customerDoc?.dailyBottleQuantity ?: 2L).coerceIn(1L, 200L).toString()
  val defaultSlot = DeliveryTimeSlot.fromStored(customerDoc?.preferredTimeSlot)
  val defaultInstructions = customerDoc?.defaultDeliveryInstructions.orEmpty().trim()
  val defaultPlanLabel = if (customerDoc?.paymentPlan?.lowercase() == "daily") {
    strings.prefsPlanDailyTitle
  } else {
    strings.prefsPlanMonthlyTitle
  }

  var quantityText by rememberSaveable(customerDoc?.uid, defaultQty) { mutableStateOf(defaultQty) }
  var selectedDateIso by rememberSaveable { mutableStateOf(todayIso) }
  var selectedSlot by rememberSaveable(customerDoc?.uid, defaultSlot.name) { mutableStateOf<DeliveryTimeSlot?>(defaultSlot) }
  var selectedAddressId by rememberSaveable { mutableStateOf<String?>(savedAddresses.firstOrNull()?.id) }
  var noteText by rememberSaveable(customerDoc?.uid, defaultInstructions) { mutableStateOf(defaultInstructions) }
  var qtyErr by rememberSaveable { mutableStateOf<Int?>(null) }
  var slotErr by rememberSaveable { mutableStateOf<String?>(null) }
  var noteErr by rememberSaveable { mutableStateOf<Int?>(null) }
  var showDatePicker by remember { mutableStateOf(false) }

  val activeAddress = savedAddresses.firstOrNull { it.id == selectedAddressId }
    ?: savedAddresses.firstOrNull { it.isDefault }
    ?: savedAddresses.firstOrNull()
  val resolvedAddressText = activeAddress?.let { addr ->
    listOf(addr.displaySummary(), addr.area).filter { it.isNotBlank() }.joinToString(", ")
  } ?: customerDoc?.address.orEmpty()

  fun handleSubmit() {
    focusManager.clearFocus()
    qtyErr = Validators.validateDailyQuantity(quantityText)
    slotErr = if (selectedSlot == null) strings.ordersSlotRequiredError else null
    val previewFormatted = OrderNotesCodec.format(selectedDateIso, resolvedAddressText, noteText)
    noteErr = Validators.validateCombinedNoteLength(previewFormatted.length)
    val chosenSlot = selectedSlot
    if (qtyErr == null && slotErr == null && noteErr == null && chosenSlot != null) {
      onSubmitOrder(
        quantityText.trim().toInt(),
        selectedDateIso,
        chosenSlot.label,
        resolvedAddressText,
        noteText.trim(),
      )
      noteText = defaultInstructions
    }
  }

  BoxWithConstraints(modifier = modifier.fillMaxSize()) {
    val horizontalPadding = adaptiveHorizontalPadding(maxWidth, compact = 14.dp, standard = 20.dp, expanded = 24.dp)

    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 680.dp)
        .align(Alignment.TopCenter)
        .testTag("customer_orders_hub_list"),
      contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = 18.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
    // Header
    item {
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, extended.subtleBorder),
      ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
          Text(
            text = localizedString(R.string.orders_hub_title),
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
          )
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = localizedString(R.string.orders_hub_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }

    if (!isAuthenticated) {
      item {
        AquaNoticeBanner(
          kind = AuthNoticeKind.PENDING_INTEGRATION,
          title = localizedString(R.string.orders_signin_required_title),
          message = localizedString(R.string.orders_signin_required_body),
          testTag = "orders_preview_notice",
        )
      }
    }

    if (!bannerMessage.isNullOrBlank()) {
      item {
        ProfileStatusBanner(
          message = bannerMessage,
          isError = isBannerError,
          onDismiss = onDismissBanner,
        )
      }
    }

    // Current Regular Delivery Configuration
    item {
      SectionCard(
        title = localizedString(R.string.orders_config_section),
        icon = Icons.Outlined.CalendarMonth,
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          ConfigLine(localizedString(R.string.prefs_plan_section), defaultPlanLabel)
          ConfigLine(localizedString(R.string.bottle_daily_qty), bidiLtr("$defaultQty × 19L", language))
          ConfigLine(
            localizedString(R.string.prefs_slot_section),
            strings.displayTimeSlot(defaultSlot.wireValue, language),
          )
          ConfigLine(
            localizedString(R.string.profile_address_label),
            resolvedAddressText.ifBlank { strings.prefsNoAddressYet },
          )
          if (isAuthenticated) {
            Spacer(modifier = Modifier.height(2.dp))
            TextButton(
              onClick = onOpenPreferences,
              modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("orders_manage_prefs_button"),
            ) {
              Text(
                text = localizedString(R.string.orders_config_manage_cta),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary,
              )
            }
          }
        }
      }
    }

    // Active Regular Delivery Status
    if (isAuthenticated) {
      item {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
            border = BorderStroke(1.dp, extended.subtleBorder),
          ) {
            Text(
              text = localizedString(R.string.orders_active_section),
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
              color = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            )
          }
          if (activeOrder != null) {
            OrderSummaryCard(
              item = activeOrder,
              onClick = { onOpenOrderDetails(activeOrder) },
            )
          } else {
            Surface(
              modifier = Modifier.fillMaxWidth(),
              shape = MaterialTheme.shapes.large,
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, extended.subtleBorder),
            ) {
              Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text = localizedString(R.string.orders_no_active),
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.weight(1f),
                )
              }
            }
          }
        }
      }
    }

    // Quick Navigation Tiles (History, Urgent, Preferences)
    if (isAuthenticated) {
      item {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          OrderNavTile(
            icon = Icons.Outlined.History,
            title = localizedString(R.string.orders_history_tile_title),
            subtitle = localizedString(R.string.orders_history_tile_sub),
            onClick = onOpenOrderHistory,
            testTag = "orders_open_history_tile",
          )
          OrderNavTile(
            icon = Icons.Outlined.Bolt,
            title = localizedString(R.string.orders_urgent_tile_title),
            subtitle = localizedString(R.string.orders_urgent_tile_sub),
            onClick = onOpenUrgentRequest,
            testTag = "orders_open_urgent_tile",
          )
          OrderNavTile(
            icon = Icons.Outlined.Tune,
            title = localizedString(R.string.orders_prefs_tile_title),
            subtitle = localizedString(R.string.orders_prefs_tile_sub),
            onClick = onOpenPreferences,
            testTag = "orders_open_prefs_tile",
          )
        }
      }
    }

    // Place New Water Bottle Order Form
    item {
      SectionCard(
        title = localizedString(R.string.orders_place_new_title),
        icon = Icons.Outlined.WaterDrop,
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
          DailyBottleQuantityPicker(
            quantityText = quantityText,
            onQuantityTextChange = {
              quantityText = it
              qtyErr = null
            },
            errorText = qtyErr?.let { localizedString(it) },
          )

          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = localizedString(R.string.orders_date_label),
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
            DeliveryDateChipRow(
              selectedDateIso = selectedDateIso,
              todayIso = todayIso,
              tomorrowIso = tomorrowIso,
              onSelectDate = { selectedDateIso = it },
              onPickCustomDate = { showDatePicker = true },
            )
          }

          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = localizedString(R.string.prefs_slot_section),
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
            DeliveryTimeSlotSelector(
              selectedSlot = selectedSlot ?: defaultSlot,
              onSelectSlot = {
                selectedSlot = it
                slotErr = null
              },
            )
            if (!slotErr.isNullOrBlank()) {
              Text(
                text = slotErr.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
              )
            }
          }

          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = localizedString(R.string.orders_address_select_label),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
              )
              if (isAuthenticated) {
                TextButton(
                  onClick = onManageAddresses,
                  modifier = Modifier.heightIn(min = 48.dp),
                ) {
                  Text(
                    text = localizedString(R.string.orders_config_manage_cta),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                  )
                }
              }
            }
            if (savedAddresses.isNotEmpty()) {
              SavedAddressPicker(
                addresses = savedAddresses,
                selectedAddressId = selectedAddressId,
                onSelectAddress = { selectedAddressId = it.id },
              )
            } else {
              Text(
                text = if (resolvedAddressText.isNotBlank()) resolvedAddressText
                else strings.prefsNoAddressYet,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }

          AquaTextField(
            label = localizedString(R.string.orders_note_label),
            value = noteText,
            onValueChange = {
              noteText = it
              noteErr = null
            },
            placeholder = localizedString(R.string.orders_note_placeholder),
            leadingIcon = Icons.Outlined.Notes,
            errorText = noteErr?.let { localizedString(it) },
            singleLine = false,
            testTag = "order_note_input",
          )
          if (defaultInstructions.isNotBlank()) {
            Text(
              text = strings.ordersDefaultInstructionsApplied,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          AquaNoticeBanner(
            kind = AuthNoticeKind.INFO,
            title = strings.prefsBottlePricingTitle,
            message = localizedString(R.string.orders_rate_protected_note),
          )

          AquaPrimaryButton(
            text = localizedString(R.string.orders_submit_cta),
            onClick = ::handleSubmit,
            enabled = isAuthenticated,
            isLoading = isSubmitting,
            leadingIcon = Icons.Outlined.WaterDrop,
            testTag = "orders_submit_button",
          )
        }
      }
    }

    item {
      Spacer(modifier = Modifier.height(8.dp))
    }
  }
  }

  if (showDatePicker) {
    val datePickerState = rememberDatePickerState()
    DatePickerDialog(
      onDismissRequest = { showDatePicker = false },
      confirmButton = {
        TextButton(
          onClick = {
            datePickerState.selectedDateMillis?.let { millis ->
              selectedDateIso = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(millis))
            }
            showDatePicker = false
          },
          modifier = Modifier.heightIn(min = 48.dp),
        ) {
          Text(localizedString(R.string.addresses_save_cta))
        }
      },
      dismissButton = {
        TextButton(
          onClick = { showDatePicker = false },
          modifier = Modifier.heightIn(min = 48.dp),
        ) {
          Text(localizedString(R.string.addresses_cancel_cta))
        }
      },
    ) {
      DatePicker(state = datePickerState)
    }
  }
}

@Composable
private fun ConfigLine(label: String, value: String) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.Top,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.weight(0.42f),
    )
    Text(
      text = value,
      style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
      color = MaterialTheme.colorScheme.onSurface,
      modifier = Modifier.weight(0.58f),
    )
  }
}

@Composable
private fun OrderNavTile(
  icon: ImageVector,
  title: String,
  subtitle: String,
  onClick: () -> Unit,
  testTag: String,
) {
  val extended = AquaFlowThemeTokens.extended
  Surface(
    modifier = Modifier
      .fillMaxWidth()
      .clip(MaterialTheme.shapes.large)
      .clickable(onClick = onClick)
      .testTag(testTag),
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, extended.subtleBorder),
    shadowElevation = 1.dp,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier = Modifier
          .size(40.dp)
          .clip(RoundedCornerShape(12.dp))
          .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(20.dp),
        )
      }
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Icon(
        imageVector = Icons.AutoMirrored.Rounded.ArrowForwardIos,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(14.dp),
      )
    }
  }
}
