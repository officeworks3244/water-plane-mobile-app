package com.example.ui.screens.customer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.LocationCity
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.components.AquaNoticeBanner
import com.example.components.AquaSecondaryButton
import com.example.components.PrimaryButton
import com.example.components.adaptiveHorizontalPadding
import com.example.localization.LocalAppLanguage
import com.example.localization.LocalAppStrings
import com.example.localization.accountStatusDisplay
import com.example.localization.bidiLtr
import com.example.localization.displayTimeSlot
import com.example.localization.localizedString
import com.example.localization.paymentPlanLabel
import com.example.models.AuthNoticeKind
import com.example.models.CustomerDashboardSnapshot
import com.example.models.CustomerProfileDoc
import com.example.models.DeliveryAddressCodec
import com.example.models.DeliveryTimeSlot
import com.example.models.PaymentPlan
import com.example.models.UserDocument
import com.example.ui.theme.AquaFlowThemeTokens
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomerProfileHubContent(
  snapshot: CustomerDashboardSnapshot,
  authenticatedUser: UserDocument?,
  liveCustomerDoc: CustomerProfileDoc?,
  onEditProfile: () -> Unit,
  onManageAddresses: () -> Unit,
  onOrderPreferences: () -> Unit,
  onCompleteProfile: () -> Unit,
  onSwitchRole: () -> Unit,
  onExitOrSignOut: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val extended = AquaFlowThemeTokens.extended
  val strings = LocalAppStrings.current
  val language = LocalAppLanguage.current
  val isLive = authenticatedUser != null
  val profileFields = listOf(
    (liveCustomerDoc?.fullName ?: authenticatedUser?.fullName).orEmpty().isNotBlank(),
    (liveCustomerDoc?.email ?: authenticatedUser?.email).orEmpty().isNotBlank(),
    liveCustomerDoc?.phone?.isNotBlank() == true,
    liveCustomerDoc?.address?.isNotBlank() == true,
    liveCustomerDoc?.area?.isNotBlank() == true,
    liveCustomerDoc?.landmark?.isNotBlank() == true,
    liveCustomerDoc?.paymentPlan?.isNotBlank() == true,
    (liveCustomerDoc?.dailyBottleQuantity ?: 0L) > 0L,
    liveCustomerDoc?.preferredTimeSlot?.isNotBlank() == true,
  )
  val profileCompletionPercent = profileFields.count { it } * 100 / profileFields.size

  val displayName = liveCustomerDoc?.fullName ?: authenticatedUser?.fullName ?: snapshot.profile.customerName
  val email = bidiLtr(liveCustomerDoc?.email ?: authenticatedUser?.email ?: strings.notProvidedYet, language)
  val phone = liveCustomerDoc?.phone?.takeIf { it.isNotBlank() }?.let { bidiLtr(it, language) }
    ?: strings.notProvidedYet
  val accountBadge = strings.verifiedCustomerBadge
  val parsedAddress = DeliveryAddressCodec.parseFromCustomerDoc(liveCustomerDoc)
  val addressDisplay = parsedAddress?.displaySummary()?.takeIf { it.isNotBlank() }
    ?: strings.notProvidedYet
  val areaDisplay = liveCustomerDoc?.area?.takeIf { it.isNotBlank() }?.let { bidiLtr(it, language) }
    ?: strings.notSetLabel
  val statusDisplay = strings.accountStatusDisplay(liveCustomerDoc?.accountStatus ?: authenticatedUser?.accountStatus)
  val regDateDisplay = (liveCustomerDoc?.createdAt ?: authenticatedUser?.createdAt)?.toDate()?.let { date ->
    bidiLtr(SimpleDateFormat("MMM dd, yyyy", Locale.US).format(date), language)
  } ?: strings.availableSoonLabel

  val planDisplay = when {
    liveCustomerDoc != null -> strings.paymentPlanLabel(
      if (liveCustomerDoc.paymentPlan.lowercase() == "daily") PaymentPlan.DAILY else PaymentPlan.MONTHLY,
    )
    else -> strings.paymentPlanLabel(snapshot.profile.paymentPlan)
  }
  val qtyDisplay = strings.bottlesPerDayShort(liveCustomerDoc?.dailyBottleQuantity ?: snapshot.bottleSummary.dailyQuantity.toLong())
  val slotDisplay = strings.displayTimeSlot(
    liveCustomerDoc?.preferredTimeSlot ?: snapshot.todayDelivery.timeSlot,
    language,
  )

  BoxWithConstraints(modifier = modifier.fillMaxSize()) {
    val horizontalPadding = adaptiveHorizontalPadding(maxWidth, compact = 14.dp, standard = 20.dp, expanded = 24.dp)

    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 680.dp)
        .align(Alignment.TopCenter)
        .testTag("customer_profile_list"),
      contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = 18.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
    // Index 0: Header
    item {
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, extended.subtleBorder),
      ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
          Text(
            text = localizedString(R.string.profile_screen_title),
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
          )
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = localizedString(R.string.profile_screen_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }

    // Index 1: Avatar Card
    item {
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extended.subtleBorder),
        shadowElevation = 1.dp,
      ) {
        Column(
          modifier = Modifier.padding(20.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Box(
            modifier = Modifier
              .size(68.dp)
              .clip(CircleShape)
              .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = displayName.take(1).uppercase().ifBlank { "C" },
              style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.primary,
            )
          }
          Spacer(modifier = Modifier.height(12.dp))
          Text(
            text = displayName,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
          )
          Spacer(modifier = Modifier.height(6.dp))
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
              Text(
                text = accountBadge,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
              )
            }
            Surface(shape = CircleShape, color = extended.successContainer) {
              Text(
                text = statusDisplay,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = extended.onSuccessContainer,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
              )
            }
          }
        }
      }
    }

    // Index 2: Personal details & Management Actions (kept at index 2 so profile_exit_preview_button is at index 3 for test stability)
    item {
      Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (isLive) {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, extended.subtleBorder),
            shadowElevation = 1.dp,
          ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                  text = strings.profileCompletionTitle,
                  style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.onSurface,
                  modifier = Modifier.weight(1f),
                )
                Text(
                  text = bidiLtr("$profileCompletionPercent%", language),
                  style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.primary,
                )
              }
              LinearProgressIndicator(
                progress = { profileCompletionPercent / 100f },
                modifier = Modifier.fillMaxWidth().height(8.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.primaryContainer,
              )
              Text(
                text = if (profileCompletionPercent >= 100) {
                  strings.profileCompletionComplete
                } else {
                  strings.profileCompletionIncomplete
                },
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
              )
              if (liveCustomerDoc == null) {
                PrimaryButton(
                  text = localizedString(R.string.profile_complete_now),
                  onClick = onCompleteProfile,
                  testTag = "profile_complete_now_button",
                )
              }
            }
          }
        }

        if (isLive && liveCustomerDoc != null) {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
              text = localizedString(R.string.profile_section_manage),
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
              color = MaterialTheme.colorScheme.onBackground,
            )
            ProfileNavTile(
              icon = Icons.Outlined.Edit,
              title = localizedString(R.string.profile_edit_title),
              subtitle = localizedString(R.string.profile_edit_subtitle),
              onClick = onEditProfile,
              testTag = "profile_edit_tile",
            )
            ProfileNavTile(
              icon = Icons.Outlined.LocationOn,
              title = localizedString(R.string.profile_addresses_title),
              subtitle = localizedString(R.string.profile_addresses_subtitle),
              onClick = onManageAddresses,
              testTag = "profile_addresses_tile",
            )
            ProfileNavTile(
              icon = Icons.Outlined.Tune,
              title = localizedString(R.string.profile_prefs_title),
              subtitle = localizedString(R.string.profile_prefs_subtitle),
              onClick = onOrderPreferences,
              testTag = "profile_prefs_tile",
            )
          }
        }

        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, extended.subtleBorder),
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            Text(
              text = localizedString(R.string.profile_section_personal),
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(12.dp))
            ProfileInfoRow(Icons.Outlined.Email, localizedString(R.string.profile_email_label), email)
            HorizontalDivider(color = extended.subtleBorder, modifier = Modifier.padding(vertical = 10.dp))
            ProfileInfoRow(Icons.Outlined.Phone, localizedString(R.string.profile_phone_label), phone)
            HorizontalDivider(color = extended.subtleBorder, modifier = Modifier.padding(vertical = 10.dp))
            ProfileInfoRow(Icons.Outlined.LocationOn, localizedString(R.string.profile_address_label), addressDisplay)
            HorizontalDivider(color = extended.subtleBorder, modifier = Modifier.padding(vertical = 10.dp))
            ProfileInfoRow(Icons.Outlined.LocationCity, localizedString(R.string.profile_area_label), areaDisplay)
            HorizontalDivider(color = extended.subtleBorder, modifier = Modifier.padding(vertical = 10.dp))
            ProfileInfoRow(Icons.Outlined.VerifiedUser, localizedString(R.string.profile_status_label), statusDisplay)
            HorizontalDivider(color = extended.subtleBorder, modifier = Modifier.padding(vertical = 10.dp))
            ProfileInfoRow(Icons.Outlined.CalendarMonth, localizedString(R.string.profile_reg_date_label), regDateDisplay)
          }
        }

        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, extended.subtleBorder),
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            Text(
              text = localizedString(R.string.profile_section_prefs),
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(12.dp))
            ProfileInfoRow(Icons.Outlined.CalendarMonth, localizedString(R.string.prefs_plan_section), planDisplay)
            HorizontalDivider(color = extended.subtleBorder, modifier = Modifier.padding(vertical = 10.dp))
            ProfileInfoRow(Icons.Outlined.WaterDrop, localizedString(R.string.bottle_daily_qty), qtyDisplay)
            HorizontalDivider(color = extended.subtleBorder, modifier = Modifier.padding(vertical = 10.dp))
            ProfileInfoRow(Icons.Outlined.Schedule, localizedString(R.string.prefs_slot_section), slotDisplay)
          }
        }

        AquaNoticeBanner(
          kind = AuthNoticeKind.INFO,
          title = strings.profileReadonlyTitle,
          message = localizedString(R.string.profile_readonly_notice),
        )
      }
    }

    // Index 3: Sign Out / Exit Preview (Switch Portal Role removed per customer UX requirement)
    item {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        PrimaryButton(
          text = if (isLive) localizedString(R.string.profile_sign_out) else localizedString(R.string.profile_logout_preview),
          onClick = onExitOrSignOut,
          leadingIcon = Icons.AutoMirrored.Outlined.Logout,
          testTag = "profile_exit_preview_button",
        )
      }
    }
  }
  }
}

@Composable
private fun ProfileNavTile(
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
          .size(42.dp)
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

@Composable
private fun ProfileInfoRow(
  icon: ImageVector,
  label: String,
  value: String,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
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
        imageVector = icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(18.dp),
      )
    }
    Spacer(modifier = Modifier.width(12.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = label,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = value,
        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
        color = MaterialTheme.colorScheme.onSurface,
      )
    }
  }
}
