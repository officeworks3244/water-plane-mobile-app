package com.example.ui.screens.customer

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Notes
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.testTag
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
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
import com.example.models.CustomerProfileDoc
import com.example.models.DeliveryAddressCodec
import com.example.models.DeliveryTimeSlot
import com.example.models.PaymentPlan
import com.example.utils.Validators

/**
 * Customer Regular Delivery Configuration / Order Preferences screen.
 * Only writes `paymentPlan`, `dailyBottleQuantity`, and `preferredTimeSlot` to Firestore.
 * Never exposes editable bottle pricing or financial balances.
 */
@Composable
fun OrderPreferencesScreen(
  customerDoc: CustomerProfileDoc,
  isSaving: Boolean,
  actionMessage: String?,
  isActionError: Boolean,
  onDismissMessage: () -> Unit,
  onBack: () -> Unit,
  onSavePreferences: (PaymentPlan, Int, DeliveryTimeSlot) -> Unit,
  modifier: Modifier = Modifier,
  onManageAddresses: (() -> Unit)? = null,
  onSavePreferencesWithInstructions: ((PaymentPlan, Int, DeliveryTimeSlot, String) -> Unit)? = null,
  onSaveFullPreferences: ((PaymentPlan, Int, DeliveryTimeSlot, String, Boolean) -> Unit)? = null,
) {
  val strings = LocalAppStrings.current
  val language = LocalAppLanguage.current
  val focusManager = LocalFocusManager.current

  BackHandler { onBack() }

  var recurringEnabled by rememberSaveable(customerDoc.uid, customerDoc.recurringEnabled) {
    mutableStateOf(customerDoc.recurringEnabled)
  }
  var selectedPlan by rememberSaveable(customerDoc.uid) {
    mutableStateOf(if (customerDoc.paymentPlan.lowercase() == "daily") PaymentPlan.DAILY else PaymentPlan.MONTHLY)
  }
  var quantityText by rememberSaveable(customerDoc.uid) {
    mutableStateOf(customerDoc.dailyBottleQuantity.coerceAtLeast(1L).toString())
  }
  var selectedSlot by rememberSaveable(customerDoc.uid) {
    mutableStateOf(DeliveryTimeSlot.fromStored(customerDoc.preferredTimeSlot))
  }
  var instructionsPreview by rememberSaveable(customerDoc.uid, customerDoc.defaultDeliveryInstructions) {
    mutableStateOf(customerDoc.defaultDeliveryInstructions.orEmpty())
  }
  var qtyErr by rememberSaveable { mutableStateOf<Int?>(null) }

  val savedAddressDisplay = DeliveryAddressCodec.parseFromCustomerDoc(customerDoc)?.displaySummary()
    ?.takeIf { it.isNotBlank() }
    ?: strings.prefsNoAddressYet

  fun save() {
    focusManager.clearFocus()
    qtyErr = Validators.validateDailyQuantity(quantityText)
    if (qtyErr == null) {
      val qty = quantityText.trim().toInt()
      val cleanNote = instructionsPreview.trim().take(180)
      when {
        onSaveFullPreferences != null ->
          onSaveFullPreferences(selectedPlan, qty, selectedSlot, cleanNote, recurringEnabled)
        onSavePreferencesWithInstructions != null ->
          onSavePreferencesWithInstructions(selectedPlan, qty, selectedSlot, cleanNote)
        else ->
          onSavePreferences(selectedPlan, qty, selectedSlot)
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
        eyebrow = strings.prefsEyebrow,
        title = localizedString(R.string.prefs_title),
        subtitle = localizedString(R.string.prefs_subtitle),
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
        title = "Daily Recurring Delivery",
        icon = Icons.Outlined.Repeat,
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
              text = if (recurringEnabled) "Automatic daily schedule Active" else "Automatic daily schedule Paused",
              style = MaterialTheme.typography.titleSmall,
              color = if (recurringEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
              text = if (recurringEnabled) {
                "Your daily water order sheet will be prepared automatically each night."
              } else {
                "Paused. You can still place normal 1-hour water orders anytime."
              },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(
            checked = recurringEnabled,
            onCheckedChange = { recurringEnabled = it },
            modifier = Modifier.testTag("prefs_recurring_toggle"),
          )
        }
      }

      SectionCard(
        title = localizedString(R.string.prefs_plan_section),
        icon = Icons.Outlined.CalendarMonth,
      ) {
        DeliveryPlanSelector(
          selectedPlan = selectedPlan,
          onSelectPlan = { selectedPlan = it },
        )
      }

      SectionCard(
        title = localizedString(R.string.prefs_qty_section),
        icon = Icons.Outlined.WaterDrop,
      ) {
        DailyBottleQuantityPicker(
          quantityText = quantityText,
          onQuantityTextChange = {
            quantityText = it
            qtyErr = null
          },
          errorText = qtyErr?.let { localizedString(it) },
        )
      }

      SectionCard(
        title = localizedString(R.string.prefs_slot_section),
        icon = Icons.Outlined.Schedule,
      ) {
        DeliveryTimeSlotSelector(
          selectedSlot = selectedSlot,
          onSelectSlot = { selectedSlot = it },
        )
      }

      SectionCard(
        title = localizedString(R.string.prefs_address_section),
        icon = Icons.Outlined.LocationOn,
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          ReadOnlyAccountRow(
            label = strings.prefsDefaultAddressLabel,
            value = savedAddressDisplay,
          )
          if (!customerDoc.area.isNullOrBlank()) {
            ReadOnlyAccountRow(
              label = localizedString(R.string.profile_area_label),
              value = bidiLtr(customerDoc.area, language),
            )
          }
          if (onManageAddresses != null) {
            AquaSecondaryButton(
              text = localizedString(R.string.profile_addresses_title),
              onClick = onManageAddresses,
              leadingIcon = Icons.Outlined.LocationOn,
              testTag = "prefs_manage_addresses_button",
            )
          }
        }
      }

      SectionCard(
        title = localizedString(R.string.prefs_instructions_label),
        icon = Icons.Outlined.Notes,
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          AquaTextField(
            label = localizedString(R.string.prefs_instructions_label),
            value = instructionsPreview,
            onValueChange = { instructionsPreview = it.take(180) },
            placeholder = localizedString(R.string.prefs_instructions_placeholder),
            leadingIcon = Icons.Outlined.Notes,
            singleLine = false,
            testTag = "prefs_instructions_input",
          )
          Text(
            text = localizedString(R.string.prefs_instructions_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      AquaNoticeBanner(
        kind = AuthNoticeKind.INFO,
        title = strings.prefsBottlePricingTitle,
        message = localizedString(R.string.prefs_owner_rate_note),
      )

      AquaPrimaryButton(
        text = localizedString(R.string.prefs_save_cta),
        onClick = ::save,
        isLoading = isSaving,
        testTag = "prefs_save_button",
      )
      Spacer(modifier = Modifier.height(12.dp))
    }
    }
  }
}
