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
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Notes
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.components.OrderCountdownCard
import com.example.components.OrderSummaryCard
import com.example.components.PlantStatusBanner
import com.example.components.ProfileStatusBanner
import com.example.components.SavedAddressPicker
import com.example.components.SectionCard
import com.example.components.adaptiveHorizontalPadding
import com.example.localization.LocalAppStrings
import com.example.localization.localizedString
import com.example.models.AuthNoticeKind
import com.example.models.CustomerProfileDoc
import com.example.models.DeliveryAddress
import com.example.models.OrderListItem
import com.example.models.OrderNotesCodec
import com.example.models.PlantSettingsDoc
import com.example.models.PlantTimingPolicy
import com.example.ui.theme.AquaFlowThemeTokens
import com.example.utils.PhoneNormalizer
import com.example.utils.Validators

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
  plantSettings: PlantSettingsDoc? = null,
  onCompleteProfile: () -> Unit = onManageAddresses,
) {
  val extended = AquaFlowThemeTokens.extended
  val strings = LocalAppStrings.current
  val focusManager = LocalFocusManager.current

  val defaultQty = (customerDoc?.dailyBottleQuantity ?: 2L).coerceIn(1L, 200L).toString()
  val defaultInstructions = customerDoc?.defaultDeliveryInstructions.orEmpty().trim()

  var quantityText by rememberSaveable(customerDoc?.uid, defaultQty) { mutableStateOf(defaultQty) }
  var selectedAddressId by rememberSaveable { mutableStateOf<String?>(savedAddresses.firstOrNull()?.id) }
  var noteText by rememberSaveable(customerDoc?.uid, defaultInstructions) { mutableStateOf(defaultInstructions) }
  var qtyErr by rememberSaveable { mutableStateOf<Int?>(null) }
  var addressErr by rememberSaveable { mutableStateOf<String?>(null) }
  var noteErr by rememberSaveable { mutableStateOf<Int?>(null) }

  val activeAddress = savedAddresses.firstOrNull { it.id == selectedAddressId }
    ?: savedAddresses.firstOrNull { it.isDefault }
    ?: savedAddresses.firstOrNull()
  val resolvedAddressText = activeAddress?.let { addr ->
    listOf(addr.displaySummary(), addr.area).filter { it.isNotBlank() }.joinToString(", ")
  } ?: customerDoc?.address.orEmpty()

  val isProfileMissingPhone = isAuthenticated && customerDoc != null && !PhoneNormalizer.isValidPhone(customerDoc.phone)
  val isProfileMissingAddress = isAuthenticated && resolvedAddressText.trim().length < 5
  val isProfileIncomplete = isProfileMissingPhone || isProfileMissingAddress

  val plantEvaluated = remember(plantSettings) { PlantTimingPolicy.evaluate(plantSettings) }

  fun handleSubmit() {
    focusManager.clearFocus()
    qtyErr = Validators.validateDailyQuantity(quantityText)
    addressErr = when {
      isProfileMissingPhone -> "Please add a valid phone number in your profile before ordering."
      isProfileMissingAddress -> "Please add a delivery address before placing an order."
      else -> null
    }
    val todayKarachi = PlantTimingPolicy.formatIsoDateKarachi(System.currentTimeMillis())
    val previewFormatted = OrderNotesCodec.format(todayKarachi, resolvedAddressText, noteText)
    noteErr = Validators.validateCombinedNoteLength(previewFormatted.length)
    if (qtyErr == null && addressErr == null && noteErr == null) {
      onSubmitOrder(
        quantityText.trim().toInt(),
        todayKarachi,
        "",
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

    // Live Plant Open / Closed Status Banner
    item {
      PlantStatusBanner(plantSettings = plantSettings)
    }

    // Incomplete Profile Warning
    if (isProfileIncomplete) {
      item {
        SectionCard(
          title = "Complete Your Profile to Order",
          icon = Icons.Outlined.Place,
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = when {
                isProfileMissingPhone && isProfileMissingAddress ->
                  "Please add your phone number and delivery address before placing a water order."
                isProfileMissingPhone ->
                  "Please add a valid phone number so we can reach you for delivery."
                else ->
                  "Please add your delivery address before placing a water order."
              },
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            AquaPrimaryButton(
              text = "Complete Profile",
              onClick = if (isProfileMissingPhone) onCompleteProfile else onManageAddresses,
              testTag = "orders_complete_profile_cta",
            )
          }
        }
      }
    }

    // Active Order Status + Live Countdown
    if (isAuthenticated) {
      item {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
            OrderCountdownCard(order = activeOrder)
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
            title = "Daily Recurring Order",
            subtitle = if (customerDoc != null && customerDoc.recurringEnabled && customerDoc.dailyBottleQuantity > 0L) {
              "${customerDoc.dailyBottleQuantity} bottle(s) daily • ${customerDoc.preferredTimeSlot ?: "Morning"}"
            } else {
              "Enable scheduled daily water delivery"
            },
            onClick = onOpenPreferences,
            testTag = "orders_open_recurring_tile",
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
                onSelectAddress = {
                  selectedAddressId = it.id
                  addressErr = null
                },
              )
            } else {
              Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, extended.subtleBorder),
              ) {
                Text(
                  text = if (resolvedAddressText.isNotBlank()) resolvedAddressText
                  else strings.prefsNoAddressYet,
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                  modifier = Modifier.padding(12.dp),
                )
              }
            }
            if (!addressErr.isNullOrBlank()) {
              Text(
                text = addressErr.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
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
            title = if (plantEvaluated.isOpen) "1-Hour Delivery Window" else "Scheduled After Plant Opens",
            message = if (plantEvaluated.isOpen) {
              "No time slot needed. Your order delivers within 1 hour of placement."
            } else {
              "Plant is closed right now. Your order will be queued and delivered within 1 hour after reopening (${plantEvaluated.nextOpenLabel ?: "next opening time"})."
            },
          )

          AquaPrimaryButton(
            text = if (plantEvaluated.isOpen) localizedString(R.string.orders_submit_cta) else "Place Order (Queued for Next Opening)",
            onClick = ::handleSubmit,
            enabled = isAuthenticated && !isProfileIncomplete,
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
