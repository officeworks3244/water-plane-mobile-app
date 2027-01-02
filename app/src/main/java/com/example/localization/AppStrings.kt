package com.example.localization

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import com.example.R
import com.example.models.CashCollectionType
import com.example.models.CustomerTab
import com.example.models.DeliveryStatus
import com.example.models.DeliveryTimeSlot
import com.example.models.DigitalPaymentMethod
import com.example.models.FailedDeliveryReason
import com.example.models.HistoryFilter
import com.example.models.OrderDisplayStatus
import com.example.models.OrderHistoryFilter
import com.example.models.PaymentPlan
import com.example.models.PaymentStatusLabel
import com.example.models.RiderDeliveryFilter
import com.example.models.RiderDeliveryStatus
import com.example.models.RiderDutyStatus
import com.example.models.RiderTab
import com.example.models.UserRole
import com.example.viewmodels.CustomerPaymentsTab
import com.example.viewmodels.OwnerConsoleTab

/**
 * Strongly typed string contract enforced by Kotlin across English, Urdu, and Roman Urdu.
 */
interface AppStrings {
  // Language Selector
  val languageSelectorCd: String
  val languageOptionEnglish: String
  val languageOptionUrdu: String
  val languageOptionRomanUrdu: String

  // Brand & Splash
  val appName: String
  val brandTagline: String
  val brandBadge: String
  val splashStatus: String
  val splashVersion: String
  val cdBrandLogo: String

  // Welcome
  val welcomeEyebrow: String
  val welcomeTitle: String
  val welcomeSubtitle: String
  val welcomeGetStarted: String
  val welcomeSkipToRoles: String
  val welcomeFeaturePurity: String
  val welcomeFeatureTracking: String
  val welcomeFeatureBilling: String
  val cdWelcomeHero: String

  // Role Selection
  val roleHeaderEyebrow: String
  val roleHeaderTitle: String
  val roleHeaderSubtitle: String
  val roleCustomerTitle: String
  val roleCustomerBadge: String
  val roleCustomerDesc: String
  val roleRiderTitle: String
  val roleRiderBadge: String
  val roleRiderDesc: String
  val roleOwnerTitle: String
  val roleOwnerBadge: String
  val roleOwnerDesc: String
  val roleContinueHint: String
  val roleFooterNote: String
  val roleCustomerCapabilities: List<String>
  val roleRiderCapabilities: List<String>
  val roleOwnerCapabilities: List<String>

  // Common Auth & Google Sign-In
  val cdBack: String
  val cdShowPassword: String
  val cdHidePassword: String
  val cdWaterHeader: String
  val authPasswordLabel: String
  val authPasswordPlaceholder: String
  val authRememberMe: String
  val authForgotPassword: String
  val authSwitchRole: String
  val authNoticeTitle: String
  val authNoticeBody: String
  val authForgotNotice: String
  val authLoadingValidating: String
  val authValidationSuccessNotice: String
  val authOrEmailSeparator: String
  val authSigningInGoogle: String
  val authSigningInLoader: String
  val authContinueWithGoogle: String
  val authSignInCancelled: String
  val authUnableSignIn: String
  val authAccessDenied: String
  val authNoInternet: String
  val authProfileLoadFailed: String
  val authAccountDeactivated: String
  val authAdminPortalCustomerDenied: String
  val authAdminPortalRiderDenied: String
  val authRiderPortalCustomerDenied: String
  val authRiderPortalAdminDenied: String
  val authCustomerPortalAdminDenied: String
  val authCustomerPortalRiderDenied: String
  val authCustomerRegisterAdminDenied: String
  val authCustomerRegisterRiderDenied: String

  // Customer / Rider / Owner Login
  val customerLoginTitle: String
  val customerLoginSubtitle: String
  val customerPhoneLabel: String
  val customerPhonePlaceholder: String
  val customerSignInCta: String
  val customerPreviewDashboardCta: String
  val customerPreviewDashboardHint: String
  val customerRegisterPrompt: String
  val customerRegisterAction: String
  val customerRegisterNotice: String

  val riderLoginTitle: String
  val riderLoginSubtitle: String
  val riderIdLabel: String
  val riderIdPlaceholder: String
  val riderZoneLabel: String
  val riderZonePlaceholder: String
  val riderSignInCta: String
  val riderHelpText: String

  val ownerLoginTitle: String
  val ownerLoginSubtitle: String
  val ownerEmailLabel: String
  val ownerEmailPlaceholder: String
  val ownerPlantCodeLabel: String
  val ownerPlantCodePlaceholder: String
  val ownerSignInCta: String
  val ownerSecurityNote: String

  // Customer Registration & Profile Completion
  val regEyebrow: String
  val regTitle: String
  val regSubtitle: String
  val regRoleLockedTitle: String
  val regRoleLockedBody: String
  val regFullNameLabel: String
  val regFullNamePlaceholder: String
  val regEmailLabel: String
  val regEmailPlaceholder: String
  val regMobileLabel: String
  val regMobilePlaceholder: String
  val regStreetLabel: String
  val regStreetPlaceholder: String
  val regAddressLabel: String
  val regAddressPlaceholder: String
  val regAreaLabel: String
  val regAreaPlaceholder: String
  val regLandmarkLabel: String
  val regLandmarkPlaceholder: String
  val regContinueGoogleCta: String
  val regAlreadyAccount: String
  val regSignInLink: String

  val completeProfileEyebrow: String
  val completeProfileTitle: String
  val completeProfileSubtitle: String
  val completeProfileVerifiedEmail: String
  val completeProfileCta: String
  val completeProfileSaving: String
  val accountRoleLabel: String
  val customerRoleLabel: String
  val pricingAndBalancesTitle: String

  // Customer Dashboard & Bottom Nav
  val customerSampleBanner: String
  val customerGreeting: String
  val cdNotifications: String
  val cdProfile: String
  val cdDeliveryBottle: String
  val updateBannerTitle: String
  val deliveryCardTitle: String
  val deliveryCardScheduledLabel: String
  val deliveryCardSlotLabel: String
  fun deliveryCardBottlesUnit(count: Int): String
  val deliveryCardActionTrack: String
  val sectionQuickActions: String
  val actionOrderWater: String
  val actionOrderWaterSub: String
  val actionPaymentBills: String
  val actionPaymentBillsSub: String
  val actionDeliveryHistory: String
  val actionDeliveryHistorySub: String
  val actionRaiseComplaint: String
  val actionRaiseComplaintSub: String
  val sectionBottleInfo: String
  val bottleDailyQty: String
  val bottleExtraHeld: String
  val bottlePendingEmpty: String
  val bottleAccountBalance: String
  val sectionPaymentOverview: String
  val paymentOutstandingLabel: String
  val paymentAdvanceLabel: String
  val paymentPlanLabel: String
  val paymentViewBill: String
  val paymentPreviewNote: String
  val sectionRecentActivity: String
  val sectionViewAll: String
  val navHome: String
  val navOrders: String
  val navPayments: String
  val navHistory: String
  val navProfile: String
  val demoSampleUser: String
  val verifiedCustomerBadge: String
  val demoAccountBadge: String
  val updateAddressInProfileHint: String
  val managedByPlantOwner: String
  val statusActive: String
  fun bottlesPerDayShort(qty: Long): String

  // Customer Profile Hub, Edit Profile, Addresses, Preferences
  val profileScreenTitle: String
  val profileScreenSubtitle: String
  val profileAddressLabel: String
  val profilePhoneLabel: String
  val profilePlanLabel: String
  val profileSwitchRole: String
  val profileLogoutPreview: String
  val profileEmailLabel: String
  val profileAreaLabel: String
  val profileStatusLabel: String
  val profileRegDateLabel: String
  val profileSectionPersonal: String
  val profileSectionManage: String
  val profileSectionPrefs: String
  val profileEditTitle: String
  val profileEditSubtitle: String
  val profileAddressesTitle: String
  val profileAddressesSubtitle: String
  val profilePrefsTitle: String
  val profilePrefsSubtitle: String
  val profileReadonlyNotice: String
  val profileReadonlyTitle: String
  val profileSignOut: String
  val profileMissingTitle: String
  val profileMissingBody: String
  val profileCompleteNow: String
  val notProvidedYet: String
  val notSetLabel: String
  val availableSoonLabel: String
  val demoModeLabel: String

  val editProfileTitle: String
  val editProfileSubtitle: String
  val editProfileReadonlySection: String
  val editProfileSaveCta: String
  val editProfileSaved: String
  val protectedInfoTitle: String

  val addressesEyebrow: String
  val addressesTitle: String
  val addressesSubtitle: String
  val addressesAddCta: String
  val addressesEditTitle: String
  val addressesEditCta: String
  val addressesDefaultBadge: String
  val addressesSetDefaultToggle: String
  val addressesSaveCta: String
  val addressesCancelCta: String
  val addressesEmptyTitle: String
  val addressesEmptySubtitle: String
  val addressesRulesNoteTitle: String
  val addressesRulesNoteBody: String
  val addressesSavedSuccess: String
  val addressesLabelField: String
  val addressesLabelPlaceholder: String
  val addressHomeDefaultLabel: String
  val addressSecondaryLabel: String
  val addressNoStreetDetails: String
  fun addressAreaDisplay(area: String): String
  val addressSavedRequiredNotice: String

  val prefsEyebrow: String
  val prefsTitle: String
  val prefsSubtitle: String
  val prefsPlanSection: String
  val prefsPlanDailyTitle: String
  val prefsPlanDailyDesc: String
  val prefsPlanMonthlyTitle: String
  val prefsPlanMonthlyDesc: String
  val prefsQtySection: String
  val prefsQtyLabel: String
  val prefsQtyPlaceholder: String
  val prefsSlotSection: String
  val prefsOwnerRateNote: String
  val prefsBottlePricingTitle: String
  val prefsSaveCta: String
  val prefsSavedSuccess: String
  val cdDecreaseQty: String
  val cdIncreaseQty: String
  val cdLockedField: String
  val prefsAddressSection: String
  val prefsDefaultAddressLabel: String
  val prefsNoAddressYet: String
  val prefsInstructionsLabel: String
  val prefsInstructionsPlaceholder: String
  val prefsInstructionsHint: String

  // Time slots
  val slotMorningLabel: String
  val slotAfternoonLabel: String
  val slotEveningLabel: String
  val slotStandardLabel: String
  val slotFlexibleLabel: String

  // Customer Subscreens & Dialogs
  val historyScreenTitle: String
  val historyScreenSubtitle: String
  val historyFilterAll: String
  val historyFilterDeliveries: String
  val historyFilterPayments: String
  val paymentOverviewBillingNotePrefix: String
  val paymentStatementTitle: String
  val paymentPlaceholderNote: String
  val complaintSheetTitle: String
  val complaintSheetSubtitle: String
  val complaintCategoryLabel: String
  val complaintMessageLabel: String
  val complaintMessagePlaceholder: String
  val complaintSubmit: String
  val complaintCancel: String
  val complaintSubmittedMsg: String
  val complaintCategories: List<String>
  val notificationsTitle: String
  val notificationsClose: String
  val noNotificationsTitle: String
  val noNotificationsBody: String

  // Orders Hub, History, Details, Urgent
  val ordersHubTitle: String
  val ordersHubSubtitle: String
  val ordersConfigSection: String
  val ordersConfigManageCta: String
  val ordersActiveSection: String
  val ordersNoActive: String
  val ordersPlaceNewTitle: String
  val ordersDateLabel: String
  val ordersDateToday: String
  val ordersDateTomorrow: String
  val ordersDatePick: String
  val ordersAddressSelectLabel: String
  val ordersManageAddressesCta: String
  val ordersNoSavedAddressHint: String
  val ordersNoteLabel: String
  val ordersNotePlaceholder: String
  val ordersSubmitCta: String
  val ordersSigninRequiredTitle: String
  val ordersSigninRequiredBody: String
  val ordersHistoryTileTitle: String
  val ordersHistoryTileSub: String
  val ordersUrgentTileTitle: String
  val ordersUrgentTileSub: String
  val ordersPrefsTileTitle: String
  val ordersPrefsTileSub: String
  val ordersRateProtectedNote: String
  val ordersPreferredTimeLabel: String
  val selectLabel: String

  val orderHistoryEyebrow: String
  val orderHistoryTitle: String
  val orderHistorySubtitle: String
  val orderHistoryEmptyTitle: String
  val orderHistoryEmptySub: String
  val orderFilterAll: String
  val orderFilterPending: String
  val orderFilterDelivered: String
  val orderFilterFailed: String
  val orderFilterCancelled: String
  val orderHistoryLoadError: String
  val orderHistoryShowAll: String

  val orderDetailsTitle: String
  val orderDetailsSubtitle: String
  val orderDetailsStatusQuantities: String
  val orderDetailsDeliveryInfo: String
  val orderDetailsCurrentStatus: String
  val orderDetailsId: String
  val orderDetailsDate: String
  val orderDetailsRequestedDate: String
  val orderDetailsRequestedQty: String
  val orderDetailsActualQty: String
  val orderDetailsSlot: String
  val orderDetailsAddress: String
  val orderDetailsCustomerNote: String
  val orderDetailsNoCustomerNote: String
  val orderDetailsCompletionDate: String
  val orderDetailsCancelCta: String
  val orderDetailsCancelling: String
  val orderDetailsCancelBlockedTitle: String
  val orderDetailsCancelBlockedBody: String
  val orderCancelDialogTitle: String
  fun orderCancelDialogBody(shortCode: String): String
  val orderCancelConfirm: String
  val orderCancelKeep: String
  val orderNotFoundError: String
  fun bottles19LCount(count: Long): String
  val notRecordedYet: String

  val urgentEyebrow: String
  val urgentTitle: String
  val urgentSubtitle: String
  val urgentNoticeTitle: String
  val urgentNoticeBody: String
  val urgentFormTitle: String
  val urgentQtyLabel: String
  val urgentQtyPlaceholder: String
  val urgentTimeLabel: String
  val urgentReasonLabel: String
  val urgentReasonPlaceholder: String
  val urgentSubmitCta: String
  val urgentHistoryTitle: String
  val urgentEmptyTitle: String
  val urgentEmptySub: String
  val urgentLoadError: String
  val urgentRequestedWord: String
  val urgentReasonPrefix: String
  val urgentStatusAccepted: String
  val urgentStatusFulfilled: String
  val urgentStatusRejected: String
  val urgentStatusPending: String

  // Customer Payments Hub & Digital Submission Dialog
  val paymentsSubtitleLive: String
  val paymentsBannerNotice: String
  val paymentsBannerUpdate: String
  val paymentsAccountBalance: String
  fun ratePerBottleChip(rateDisplay: String): String
  val paymentsOutstandingShort: String
  val paymentsAdvanceShort: String
  fun paymentsPendingVerificationBanner(count: Int, amountDisplay: String): String
  val paymentsSubmitDigitalCta: String
  val paymentsOwnerManagedNote: String
  val paymentsTabBills: String
  val paymentsTabPayments: String
  val paymentsTabDigital: String
  val paymentsTabLedger: String
  val paymentsLoadingBills: String
  val paymentsBillsUnavailable: String
  val paymentsBillsLoadError: String
  val paymentsNoBillsTitle: String
  val paymentsNoBillsSub: String
  val paymentsLoadingPayments: String
  val paymentsUnavailable: String
  val paymentsLoadError: String
  val paymentsNoPaymentsTitle: String
  val paymentsNoPaymentsSub: String
  val paymentsLoadingDigital: String
  val paymentsDigitalUnavailable: String
  val paymentsDigitalLoadError: String
  val paymentsNoDigitalTitle: String
  val paymentsNoDigitalSub: String
  val paymentsLoadingLedger: String
  val paymentsLedgerUnavailable: String
  val paymentsLedgerLoadError: String
  val paymentsNoLedgerTitle: String
  val paymentsNoLedgerSub: String
  fun billMonthTitle(month: String): String
  val billDeliveredBottles: String
  val billRatePerBottle: String
  val billTotalAmount: String
  val billPaidAmount: String
  val billAdvanceAdjusted: String
  val billRemainingDue: String
  val paymentTypeDailySale: String
  val paymentTypeMonthlyBill: String
  val paymentTypeAdvanceCredit: String
  val paymentTypeGeneric: String
  val refPrefix: String
  val tidPrefix: String
  val dateWord: String
  val proofAttachedLabel: String
  val reasonPrefix: String
  val digitalPayDialogTitle: String
  val digitalPayDialogSubtitle: String
  val digitalPayMethodLabel: String
  val digitalPayTxRefLabel: String
  val digitalPayTxRefPlaceholder: String
  val digitalPayAmountLabel: String
  val digitalPayAmountPlaceholder: String
  val digitalPayDateLabel: String
  val digitalPayMonthLabel: String
  val digitalPayMonthPlaceholder: String
  val digitalPaySelectProof: String
  val digitalPayChangeProof: String
  val digitalPayNoteLabel: String
  val digitalPayNotePlaceholder: String
  val digitalPaySubmitCta: String
  val digitalPayErrTxRef: String
  val digitalPayErrAmount: String
  val digitalPayErrDate: String

  // Rider Portal & Screens
  val riderPortalAccessDeniedTitle: String
  val riderPortalAccessDeniedSubtitle: String
  val riderDetailsAccessDeniedSubtitle: String
  val riderSignOutCta: String
  val riderTabDashboard: String
  val riderTabDeliveries: String
  val riderTabStock: String
  val riderTabDuty: String
  val riderDutyOnLabel: String
  val riderDutyOffLabel: String
  val riderDashboardLabel: String
  val riderFallbackName: String
  val riderFallbackArea: String
  fun riderRouteLabel(area: String): String
  fun riderDutyStartedLine(time: String): String
  fun riderDutyEndedLine(time: String): String
  fun riderLoadedAtStartLine(count: Long): String
  val riderStartDutyCta: String
  val riderEndDutyCta: String
  val riderProfilePendingTitle: String
  val riderProfilePendingBody: String
  val riderProfileLoadErrorTitle: String
  val riderProfileLoadErrorBody: String
  val riderTodayOverviewTitle: String
  val riderKpiAssignedOrders: String
  val riderKpiPending: String
  val riderKpiCompleted: String
  val riderKpiFailed: String
  val riderKpiBottlesToDeliver: String
  val riderKpiLoadedStockLeft: String
  val riderBottleStockCta: String
  val riderNextAssignedTitle: String
  fun riderInTransitCount(count: Int): String
  val riderLoadingRoute: String
  val riderNoAssignedTitle: String
  val riderNoAssignedSub: String
  val riderUnableLoadRouteTitle: String
  val riderUnableLoadRouteSub: String

  val riderAssignedDeliveriesTitle: String
  val riderAssignedDeliveriesSub: String
  val riderFilterAll: String
  val riderFilterPending: String
  val riderFilterInTransit: String
  val riderFilterCompleted: String
  val riderFilterFailed: String
  val riderLoadingDeliveries: String
  val riderNoDeliveriesTitle: String
  val riderNoDeliveriesSub: String
  val riderUnableLoadDeliveriesTitle: String
  fun riderNoFilterStopsTitle(filterLabel: String): String
  val riderNoFilterStopsSub: String
  val riderPrivacyNoticeTitle: String
  val riderPrivacyNoticeBody: String

  val riderLoadingDetails: String
  val riderDeliveryNotFoundTitle: String
  val riderDeliveryNotFoundSub: String
  fun riderDeliveryHeaderTitle(shortCode: String): String
  val riderStopInfoTitle: String
  val riderAddressLabel: String
  val riderAreaLabel: String
  val riderLandmarkLabel: String
  val riderDeliveryDateLabel: String
  val riderTimeSlotLabel: String
  val riderRequestedQtyLabel: String
  val riderCustomerNoteLabel: String
  val riderPreviousNoteLabel: String
  val riderDeliveryNoteLabel: String
  val riderFailedReasonLabel: String
  val riderDeliveryPhotoLabel: String
  val riderPhotoAttached: String
  val riderDeliveredAtLabel: String
  fun riderLastUpdatedLine(time: String): String
  val riderThisDeliveryExchangeTitle: String
  val riderStatDelivered: String
  val riderStatEmpties: String
  val riderStatRecovered: String
  val riderStatExtraFull: String
  val riderExchangeRuleNote: String
  val riderCustomerBottleBalanceTitle: String
  val riderStatTotalFull: String
  val riderStatPending: String
  fun riderBalanceSummaryFooter(extraFull: Long, laterReturns: Long): String
  val riderDeliveryActionsTitle: String
  val riderMarkOutForDeliveryCta: String
  val riderMarkDeliveredCta: String
  val riderMarkPartialCta: String
  val riderMarkFailedCta: String
  fun riderDeliveryCompletedBannerTitle(statusLabel: String): String
  val riderDeliveryCompletedBannerBody: String
  val riderIssueExtraFullCta: String
  val riderRecordEmptyReturnCta: String
  val riderRecordCashCta: String
  val riderStartDeliveryDialogTitle: String
  fun riderStartDeliveryDialogBody(shortCode: String): String
  val confirmCta: String
  val cancelCta: String

  val riderStockTitle: String
  val riderStockSubDutyStart: String
  val riderStockSubCalculated: String
  val riderStockLoading: String
  val riderStockUnavailableTitle: String
  val riderStockUnavailableSub: String
  val riderStockEmptyTitle: String
  val riderStockEmptySub: String
  val riderStockRemainingTitle: String
  val riderStockReconciledBadge: String
  val riderStockCheckBadge: String
  fun riderStockDeliveredProgress(delivered: Long, loaded: Long, fromDutyStart: Boolean): String
  val riderStockFullLoadedTile: String
  val riderStockFullDeliveredTile: String
  val riderStockReturnedFailedTile: String
  val riderStockEmptiesCollectedTile: String
  val riderStockExtraFullTile: String
  val riderStockExtraEmptiesTile: String
  val riderStockReconciliationTitle: String
  fun riderStockReconciliationBody(loaded: Long, delivered: Long, returned: Long, remaining: Long): String

  val riderDutyProfileTitle: String
  val riderNotAssignedArea: String
  val riderVerifiedRoleValue: String
  val riderLoadedBottlesLabel: String
  val riderNotEnteredYet: String
  val riderShiftControlTitle: String
  val riderShiftControlBody: String
  val riderDutyLocationTitle: String
  val riderLocationStoppedDesc: String
  fun riderLocationActiveDesc(lat: String, lon: String): String

  // Rider Dialogs & Statuses
  val startDutyDialogTitle: String
  val startDutyDialogBody: String
  val startDutyLoadedFieldLabel: String
  val startDutyLoadedFieldPlaceholder: String
  val startDutyErrRange: String
  val completeDialogTitleFull: String
  val completeDialogTitlePartial: String
  fun completeDialogRequestedLine(qty: Long): String
  val completeDialogActualLabel: String
  val completeDialogEmptiesLabel: String
  val completeDialogNoteLabel: String
  val completeDialogNotePlaceholder: String
  val completeDialogAddPhoto: String
  val completeDialogChangePhoto: String
  val completeDialogSaveCta: String
  val completeDialogErrFullRange: String
  val completeDialogErrFullPositive: String
  fun completeDialogErrPartialLess(requested: Long): String
  val completeDialogErrEmptiesRange: String
  fun exchangePreviewExtraFull(qty: Long): String
  fun exchangePreviewRecovered(qty: Long): String
  val exchangePreviewBalanced: String

  val failedDialogTitle: String
  val failedDialogBody: String
  val failedReasonNotAvailable: String
  val failedReasonAddressNotFound: String
  val failedReasonRefused: String
  val failedReasonOther: String
  val failedOtherLabel: String
  val failedOtherPlaceholder: String
  val failedOtherErrRequired: String
  val failedConfirmCta: String

  val bottleExchangeExtraTitle: String
  val bottleExchangeReturnTitle: String
  fun bottleExchangeExtraSubtitle(customerLabel: String, pending: Long): String
  fun bottleExchangeReturnSubtitle(customerLabel: String, pending: Long): String
  val bottleExchangeExtraQtyLabel: String
  val bottleExchangeReturnQtyLabel: String
  val bottleExchangeNoteLabel: String
  val bottleExchangeNotePlaceholder: String
  val bottleExchangeExtraSaveCta: String
  val bottleExchangeReturnSaveCta: String
  val bottleExchangeErrQty: String
  fun bottleExchangeRefText(refId: String): String

  val cashDialogTitle: String
  val cashDialogCollectionTypeLabel: String
  val cashTypeDailySale: String
  val cashTypeMonthlyBill: String
  val cashDialogReceivedToggle: String
  val cashDialogAmountLabel: String
  val cashDialogAmountPlaceholder: String
  val cashDialogDateLabel: String
  val cashDialogNoteLabel: String
  val cashDialogNotePlaceholder: String
  val cashDialogSaveCta: String
  val cashDialogErrAmount: String
  val cashDialogErrDate: String

  // Owner Console & Placeholders
  val ownerConsoleTitle: String
  fun ownerConsoleSubtitle(ownerName: String, pendingCount: Int): String
  val ownerTabApprovals: String
  val ownerTabRates: String
  val ownerTabBilling: String
  val ownerTabHandover: String
  val ownerTabAdmins: String
  val ownerTabDashboard: String
  val ownerTabCustomers: String
  val ownerTabRiders: String
  val ownerTabOrders: String
  val ownerTabDeliveries: String
  val ownerTabStock: String
  val ownerTabLedger: String
  val ownerTabComplaints: String
  val ownerTabLocation: String
  val ownerTabReports: String
  val adminManagementTitle: String
  val adminCreateCta: String
  val adminNameLabel: String
  val adminEmailLabel: String
  val adminPasswordLabel: String
  val adminStatusActive: String
  val adminStatusInactive: String
  val adminActivateCta: String
  val adminDeactivateCta: String
  val adminResetPasswordCta: String
  val adminPermissionsTitle: String
  val adminEditPermissionsTitle: String
  val adminManagementSubtitle: String
  val adminEmptyListMessage: String
  val adminValidationError: String
  val adminSaveCta: String
  val adminPermCustomers: String
  val adminPermRiders: String
  val adminPermOrders: String
  val adminPermDeliveries: String
  val adminPermStock: String
  val adminPermPayments: String
  val adminPermReports: String
  val adminPermComplaints: String
  val adminPermNotifications: String
  val adminCreateSuccess: String
  val adminUpdateSuccess: String
  val adminPasswordResetSent: String
  val ownerOnlyAdminCreationError: String
  val ownerActionNeededTitle: String
  val ownerUpdatedTitle: String
  val ownerNoSubmissionsTitle: String
  val ownerNoSubmissionsSub: String
  val ownerNotePrefix: String
  val ownerRejectionReasonPrefix: String
  val ownerVerifyCta: String
  val ownerRejectCta: String
  val ownerNoCustomersTitle: String
  val ownerNoCustomersSub: String
  val ownerNoAreaAssigned: String
  fun ownerRateLine(rateDisplay: String): String
  val ownerRateNotSet: String
  val ownerEditRateCd: String
  val ownerGenerateBillTitle: String
  val ownerGenerateBillSubtitle: String
  val ownerBillingMonthLabel: String
  val ownerAdvanceCreditLabel: String
  val ownerGenerateBillCta: String
  val ownerNoBillsTitle: String
  val ownerNoBillsSub: String
  fun ownerBillFormula(bottles: Long, rateDisplay: String, totalDisplay: String): String
  fun ownerBillAdvanceRemaining(advanceDisplay: String, remainingDisplay: String): String
  val ownerHandoverTitle: String
  val ownerNoCashCollectionsYet: String
  fun riderIndexedLabel(index: Int): String
  val riderGenericLabel: String
  val ownerHandoverDateLabel: String
  val ownerDailyBottleSaleCashLabel: String
  val ownerMonthlyBillCashLabel: String
  val ownerTotalExpectedCashLabel: String
  val ownerActualCashLabel: String
  fun ownerHandoverBalanced(amountDisplay: String): String
  fun ownerHandoverShortage(amountDisplay: String): String
  fun ownerHandoverSurplus(amountDisplay: String): String
  val ownerVerificationNoteLabel: String
  val ownerSaveHandoverCta: String
  fun ownerCustomerCollectionsTitle(count: Int): String
  val ownerSavedHandoversTitle: String
  fun ownerHandoverDailyMonthlyLine(dailyDisplay: String, monthlyDisplay: String): String
  fun ownerHandoverExpectedDiffLine(expectedDisplay: String, handedOverDisplay: String, diffDisplay: String): String
  val ownerVerifyDialogTitle: String
  fun ownerVerifyDialogBody(amountDisplay: String, method: String, tid: String): String
  val ownerConfirmVerifyCta: String
  val ownerRejectDialogTitle: String
  fun ownerRejectDialogBody(amountDisplay: String, tid: String): String
  val ownerRejectReasonLabel: String
  val ownerRejectDefaultReason: String
  val ownerSetRateDialogTitle: String
  fun ownerSetRateDialogBody(customerName: String): String
  val ownerSetRateFieldLabel: String
  val ownerSetRateErrInvalid: String
  val ownerSaveRateCta: String
  val ownerPlaceholderWorkspaceTitle: String
  val ownerPlaceholderWorkspaceBody: String
  val ownerPlaceholderSignedInAdmin: String
  val riderPlaceholderWorkspaceTitle: String
  val riderPlaceholderWorkspaceBody: String
  val riderPlaceholderAccountDetails: String

  // Generic States
  val stateRetry: String
  val stateLoadingDefault: String
  val stateEmptyTitle: String
  val stateEmptySubtitle: String
  val stateErrorTitle: String
  val stateErrorSubtitle: String

  // Dynamic Status / Label Strings
  val statusScheduled: String
  val statusOutForDelivery: String
  val statusDelivered: String
  val statusPartiallyDelivered: String
  val statusPending: String
  val statusAssigned: String
  val statusFailed: String
  val statusCancelled: String
  val statusCompleted: String
  val payStatusPendingVerification: String
  val payStatusVerified: String
  val payStatusRecorded: String
  val payStatusRejected: String
  val payStatusVoided: String
  val payStatusSubmitted: String
  val payStatusFlagged: String
  val payStatusDraft: String
  val payStatusIssued: String
  val payStatusPaid: String
  val payStatusOverdue: String
  val payStatusPosted: String
  val payStatusReversed: String

  // Validation Errors
  val errIdentifierRequired: String
  val errIdentifierInvalid: String
  val errRiderIdRequired: String
  val errRiderIdInvalid: String
  val errOwnerEmailRequired: String
  val errOwnerEmailInvalid: String
  val errPlantCodeRequired: String
  val errPlantCodeInvalid: String
  val errPasswordRequired: String
  val errPasswordShort: String
  val errFullNameRequired: String
  val errFullNameShort: String
  val errFullNameLong: String
  val errMobileRequired: String
  val errMobileInvalid: String
  val errAreaRequired: String
  val errAreaInvalid: String
  val errStreetRequired: String
  val errStreetInvalid: String
  val errStreetLong: String
  val errAddressRequired: String
  val errAddressShort: String
  val errAddressLong: String
  val errLandmarkLong: String
  val errAddressCombinedLong: String
  val errQuantityInvalid: String
  val errQuantityPositive: String
  val errQuantityMax: String
  val errUrgentQtyMax: String
  val errNoteTooLong: String

  // ViewModel & Repository Messages
  val vmProfileLoadFailed: String
  val vmCustomerProfileLoadFailed: String
  val vmRiderProfileLoadFailed: String
  val vmProfileSaved: String
  val vmProfileSaveFailed: String
  val vmProfileUpdated: String
  val vmProfileUpdateFailed: String
  val vmAddressSaveFailed: String
  val vmDailyQtyRangeErr: String
  val vmPrefsSaveFailed: String
  fun vmDutyUpdated(statusLabel: String): String
  val vmDutyUpdateFailed: String
  val vmOwnerOnlyFieldErr: String
  val vmNoInternetErr: String
  val vmProfileNotFoundErr: String
  val vmOrdersLoadFailed: String
  val vmUrgentLoadFailed: String
  val vmOrderQtyRangeErr: String
  fun vmOrderSubmitted(shortCode: String): String
  val vmOrderSubmitFailed: String
  val vmOrderCancelled: String
  val vmOrderCancelFailed: String
  val vmUrgentQtyRangeErr: String
  fun vmUrgentSubmitted(shortCode: String): String
  val vmUrgentSubmitFailed: String
  val vmOrderLockedErr: String
  val vmPaymentHistoryLoadErr: String
  val vmBillsLoadErr: String
  val vmLedgerLoadErr: String
  val vmDigitalSubsLoadErr: String
  val vmPaymentTxRefErr: String
  val vmPaymentAmountErr: String
  fun vmPaymentDuplicateTxRef(txRef: String): String
  val vmPaymentAlreadySubmitted: String
  fun vmPaymentSubmitted(methodLabel: String): String
  val vmPaymentSubmitFailed: String
  val vmRiderDeliveriesLoadFailed: String
  fun vmRiderDutyStartedWithBottles(count: Long): String
  val vmRiderDutyStarted: String
  val vmRiderDutyEnded: String
  fun vmRiderOutForDelivery(shortCode: String): String
  val vmRiderStatusUpdateFailed: String
  val vmRiderQtyRangeErr: String
  val vmRiderDeliveredPositiveErr: String
  fun vmRiderPartialLessErr(requested: Long): String
  fun vmRiderCompletedSummary(statusLabel: String, full: Long, empties: Long, extraNote: String): String
  fun vmRiderCompletedExtraNote(count: Long): String
  fun vmRiderCompletedRecoveredNote(count: Long): String
  val vmRiderCompleteFailed: String
  fun vmRiderFailedBanner(detail: String): String
  val vmRiderMarkFailedErr: String
  fun vmRiderExtraFullRecorded(qty: Long): String
  fun vmRiderEmptyReturnRecorded(qty: Long): String
  val vmRiderQty1To200Err: String
  val vmRiderDuplicateTxIgnored: String
  val vmRiderTxAlreadyRecorded: String
  val vmRiderTxRecordFailed: String
  val vmRiderCashAmountErr: String
  val vmRiderDuplicateCashIgnored: String
  val vmRiderCashAlreadyRecorded: String
  fun vmRiderNoCashRecorded(typeLabel: String): String
  fun vmRiderCashRecorded(typeLabel: String): String
  val vmRiderCashRecordFailed: String
  val vmRiderPermDeniedErr: String
  val vmOwnerRateRangeErr: String
  val vmOwnerRateUpdated: String
  val vmOwnerRateFailed: String
  val vmOwnerPaymentVerified: String
  val vmOwnerVerifyFailed: String
  val vmOwnerPaymentRejected: String
  val vmOwnerRejectFailed: String
  val vmOwnerSetRateFirstErr: String
  fun vmOwnerDuplicateBillErr(month: String): String
  fun vmOwnerNoDeliveriesForMonthErr(month: String): String
  val vmOwnerBillMonthFormatErr: String
  fun vmOwnerBillGenerated(month: String): String
  val vmOwnerBillSaveFailed: String
  fun vmOwnerHandoverSaved(balanced: Boolean): String
  val vmOwnerHandoverSaveFailed: String
  val repoSecondaryAddressBlocked: String
  val repoDigitalPaymentsUnavailable: String
  val repoBottleExchangeUnavailable: String
  val repoBottleBalanceDirectEditRestricted: String

  // Customer Sub-screens, Profile Completion, Notifications & Location Picker
  val complaintsHistoryTitle: String
  val complaintsHistorySubtitle: String
  val complaintsEmptyMessage: String
  val complaintsOwnerResponseLabel: String
  val complaintsSubmittedLabel: String
  val complaintsTimestampPending: String
  val exchangeHistoryTitle: String
  val exchangeHistorySubtitle: String
  val exchangeEmptyMessage: String
  val exchangeFullDeliveredLabel: String
  val exchangeEmptyReturnedLabel: String
  val exchangeExtraFullLabel: String
  val exchangeDatePending: String
  val profileCompletionTitle: String
  val profileCompletionComplete: String
  val profileCompletionIncomplete: String
  val notificationsSubtitle: String
  val notificationsMarkAllRead: String
  val notificationsMarkRead: String
  fun notificationsUnreadCount(count: Int): String
  val notificationsErrorTitle: String
  val notificationsLoadError: String
  val billCurrentMonthCharges: String
  val billPreviousBalance: String
  val billAdjustments: String
  val billFinalPayable: String
  val billVerifiedPaid: String
  val billDueDate: String
  val locationUseCurrentCta: String
  val locationFetching: String
  val locationPermissionDenied: String
  val locationGpsDisabled: String
  val locationUnavailable: String
  val locationCoordinatesLabel: String
  val locationConfirmedBadge: String
  val locationAdjustHint: String
  val locationOpenInMaps: String
  val locationClearCoords: String
  val locationPinPreviewTitle: String
  fun locationAccuracyLabel(meters: Int): String
  val locationNudgeNorth: String
  val locationNudgeSouth: String
  val locationNudgeEast: String
  val locationNudgeWest: String
  val ordersSlotRequiredError: String
  val ordersDefaultInstructionsApplied: String
  val orderCardIdPrefix: String
  val orderCardReqPrefix: String
  val orderCardDelPrefix: String
  val urgentCardIdPrefix: String
  val urgentCardNotePrefix: String

  // Logout confirmation dialog
  val logoutDialogTitle: String
  val logoutDialogMessage: String
  val logoutDialogConfirmCta: String

  // Demo preview items
  val demoAddress: String
  val demoTimeSlot: String
  val demoRiderLabel: String
  val demoBillingPeriod: String
  val demoRecentActivities: List<DemoActivityStrings>
  val demoNotifications: List<DemoNotificationStrings>

  // In-app maps & location
  val inAppMapSubtitle: String
  val inAppMapRecenter: String
  val inAppMapLoading: String
  val inAppMapOfflineHint: String
  fun inAppMapMarkerCount(count: Int): String
  val deliveryAddressLabel: String
  val locationUnavailableShort: String
  val closeLabel: String
  val doneLabel: String
  val locationPinSavedLabel: String
  val locationViewOnInAppMap: String
  val roleRiderShort: String
  val roleCustomerShort: String
  fun ownerLiveTrackingTitle(count: Int): String
  val ownerLiveTrackingSubtitle: String
  val ownerViewAllRidersMap: String
  val ownerLoadingLocations: String
  val ownerLocationErrorTitle: String
  val ownerNoRidersTitle: String
  val ownerNoRidersLocationSub: String
  val ownerNoRidersDutySub: String
  val riderOnDutyBadge: String
  val riderOffDutyBadge: String
  val ownerLiveGpsBadge: String
  val ownerLastKnownPending: String
  val ownerLastKnownOffDuty: String
  val locationPermissionDeniedShort: String
  val locationGpsDisabledShort: String
  val ownerWaitingGps: String
  val ownerTrackingStopped: String
  val ownerRiderPermissionDeniedHint: String
  val ownerRiderGpsOffHint: String
  val ownerWaitingGpsHint: String
  val ownerTrackingStoppedHint: String

  // Period filters, billing & order status
  val periodFilterAll: String
  val periodFilterAllOrders: String
  val periodFilterWeekly: String
  val periodFilterMonthly: String
  val periodFilterYearly: String
  val billingDeliveredQtyLabel: String
  val billingChargedAmountLabel: String
  val billingEmptyForPeriodSub: String
  val statusConfirmed: String

  // Order countdown & plant status banner
  val countdownActiveLabel: String
  fun countdownExpectedBy(label: String): String
  val countdownPlantClosedTitle: String
  fun countdownOpensAt(openLabel: String, untilOpen: String): String
  fun countdownClosedDeliveryHint(expectedLabel: String): String
  val countdownExpiredTitle: String
  val countdownExpiredBody: String
  val plantOpenBannerTitle: String
  val plantClosedBannerTitle: String
  fun plantOpenBannerHours(open: String, close: String): String
  val plantOpenBannerDefault: String
  val plantNextOpenFallback: String
  fun plantClosedBannerBody(openText: String): String

  // Animated success modals
  val orderSuccessModalTitle: String
  fun orderSuccessModalSubtitle(code: String): String
  val orderSuccessViewDetailsCta: String
  val deliveryPartialSuccessTitle: String
  val deliverySuccessTitle: String
  fun deliverySuccessSubtitle(code: String, customer: String): String
  val riderPaymentCollectedLabel: String

  // Owner dashboard, orders & assignment workflow
  val kpiTotalCustomers: String
  val kpiActiveRiders: String
  val kpiTodaysOrders: String
  val kpiCompletedDeliveries: String
  val kpiPendingDeliveries: String
  val kpiFailedDeliveries: String
  val kpiDailyCollections: String
  val kpiMonthlyBilling: String
  val kpiOutstandingAmount: String
  val kpiFullBottleStock: String
  val kpiPendingEmpties: String
  val kpiPaymentApprovals: String
  val kpiOpenComplaints: String
  val kpiUrgentRequests: String
  fun pendingOrdersBannerTitle(count: Int): String
  val pendingOrdersBannerSub: String
  val viewAllLabel: String
  val addressNotSpecified: String
  val reviewOrderLabel: String
  val confirmOrderCta: String
  val plantOverviewTitle: String
  val riderDutyStatusTitle: String
  val noAreaLabel: String
  fun loadedBottlesShort(count: Long): String
  val ownerOrdersSubtitle: String
  val filterAll: String
  val filterToday: String
  val filterClosedPlant: String
  val filterUpcoming: String
  val ownerNoOrdersTitle: String
  val ownerNoOrdersSub: String
  val unassignedLabel: String
  val oneHourDeliveryWindowLabel: String
  val placedWhilePlantClosed: String
  val opensAtShort: String
  val deliveryWord: String
  val notePrefix: String
  val confirmBeforeAssignHint: String
  val reassignRiderCta: String
  val assignRiderCta: String
  fun reassignRiderDialogTitle(qty: Long): String
  fun assignRiderDialogTitle(qty: Long): String
  val reassignConfirmTitle: String
  fun reassignConfirmBody(currentName: String, newName: String): String
  val noActiveRidersAvailable: String
  fun currentlyAssignedRiderLine(name: String): String
  val currentLabel: String

  // Rider payment collection summary & dialog
  val riderPaymentSummaryTitle: String
  val riderCustomerLabel: String
  val currentDeliveryAmountLabel: String
  val totalPayableLabel: String
  val alreadyPaidLabel: String
  val paymentMethodLabel: String
  val paymentMethodCash: String
  val riderCashDialogTitle: String
  val stopLabel: String
  fun riderRemainingPayableHint(amount: String): String
  val collectionCategoryLabel: String
  val digitalPendingVerificationNote: String
  val paymentReceivedToggleLabel: String
  val amountReceivedPkrLabel: String
  val enterAmountPkrHint: String
  val transactionRefOptionalLabel: String
  val collectionDateLabel: String
  val optionalNoteLabel: String
  val submittedForAdminReviewNote: String
  val invalidDateFormatError: String
  val invalidAmountRangeError: String
  val saveCollectionCta: String
  val notifPermTitle: String
  val notifPermSubtitle: String
  val notifPermOrdersItem: String
  val notifPermDeliveryItem: String
  val notifPermPaymentItem: String
  val notifPermAlertsItem: String
  val notifPermEnableCta: String
  val notifPermNotNowCta: String
  val notifPermOpenSettingsCta: String
  val notifPermDisabledBannerTitle: String
  val notifPermDisabledBannerSubtitle: String

  fun byStringRes(@StringRes id: Int): String? = when (id) {
    R.string.app_name -> appName
    R.string.brand_tagline -> brandTagline
    R.string.phase_badge -> brandBadge
    R.string.splash_status -> splashStatus
    R.string.splash_version -> splashVersion
    R.string.cd_brand_logo -> cdBrandLogo
    R.string.welcome_eyebrow -> welcomeEyebrow
    R.string.welcome_title -> welcomeTitle
    R.string.welcome_subtitle -> welcomeSubtitle
    R.string.welcome_get_started -> welcomeGetStarted
    R.string.welcome_skip_to_roles -> welcomeSkipToRoles
    R.string.welcome_feature_purity -> welcomeFeaturePurity
    R.string.welcome_feature_tracking -> welcomeFeatureTracking
    R.string.welcome_feature_billing -> welcomeFeatureBilling
    R.string.cd_welcome_hero -> cdWelcomeHero
    R.string.role_header_eyebrow -> roleHeaderEyebrow
    R.string.role_header_title -> roleHeaderTitle
    R.string.role_header_subtitle -> roleHeaderSubtitle
    R.string.role_customer_title -> roleCustomerTitle
    R.string.role_customer_badge -> roleCustomerBadge
    R.string.role_customer_desc -> roleCustomerDesc
    R.string.role_rider_title -> roleRiderTitle
    R.string.role_rider_badge -> roleRiderBadge
    R.string.role_rider_desc -> roleRiderDesc
    R.string.role_owner_title -> roleOwnerTitle
    R.string.role_owner_badge -> roleOwnerBadge
    R.string.role_owner_desc -> roleOwnerDesc
    R.string.role_continue_hint -> roleContinueHint
    R.string.role_footer_note -> roleFooterNote
    R.string.cd_back -> cdBack
    R.string.cd_show_password -> cdShowPassword
    R.string.cd_hide_password -> cdHidePassword
    R.string.cd_water_header -> cdWaterHeader
    R.string.auth_password_label -> authPasswordLabel
    R.string.auth_password_placeholder -> authPasswordPlaceholder
    R.string.auth_remember_me -> authRememberMe
    R.string.auth_forgot_password -> authForgotPassword
    R.string.auth_switch_role -> authSwitchRole
    R.string.auth_phase_notice_title -> authNoticeTitle
    R.string.auth_phase_notice_body -> authNoticeBody
    R.string.auth_forgot_notice -> authForgotNotice
    R.string.auth_loading_validating -> authLoadingValidating
    R.string.auth_validation_success_placeholder -> authValidationSuccessNotice
    R.string.customer_login_title -> customerLoginTitle
    R.string.customer_login_subtitle -> customerLoginSubtitle
    R.string.customer_phone_label -> customerPhoneLabel
    R.string.customer_phone_placeholder -> customerPhonePlaceholder
    R.string.customer_sign_in_cta -> customerSignInCta
    R.string.customer_preview_dashboard_cta -> customerPreviewDashboardCta
    R.string.customer_preview_dashboard_hint -> customerPreviewDashboardHint
    R.string.customer_register_prompt -> customerRegisterPrompt
    R.string.customer_register_action -> customerRegisterAction
    R.string.customer_register_notice -> customerRegisterNotice
    R.string.rider_login_title -> riderLoginTitle
    R.string.rider_login_subtitle -> riderLoginSubtitle
    R.string.rider_id_label -> riderIdLabel
    R.string.rider_id_placeholder -> riderIdPlaceholder
    R.string.rider_zone_label -> riderZoneLabel
    R.string.rider_zone_placeholder -> riderZonePlaceholder
    R.string.rider_sign_in_cta -> riderSignInCta
    R.string.rider_help_text -> riderHelpText
    R.string.owner_login_title -> ownerLoginTitle
    R.string.owner_login_subtitle -> ownerLoginSubtitle
    R.string.owner_email_label -> ownerEmailLabel
    R.string.owner_email_placeholder -> ownerEmailPlaceholder
    R.string.owner_plant_code_label -> ownerPlantCodeLabel
    R.string.owner_plant_code_placeholder -> ownerPlantCodePlaceholder
    R.string.owner_sign_in_cta -> ownerSignInCta
    R.string.owner_security_note -> ownerSecurityNote
    R.string.customer_sample_banner -> customerSampleBanner
    R.string.customer_greeting -> customerGreeting
    R.string.cd_notifications -> cdNotifications
    R.string.cd_profile -> cdProfile
    R.string.cd_delivery_bottle -> cdDeliveryBottle
    R.string.delivery_card_title -> deliveryCardTitle
    R.string.delivery_card_scheduled_label -> deliveryCardScheduledLabel
    R.string.delivery_card_slot_label -> deliveryCardSlotLabel
    R.string.delivery_card_action_track -> deliveryCardActionTrack
    R.string.section_quick_actions -> sectionQuickActions
    R.string.action_order_water -> actionOrderWater
    R.string.action_order_water_sub -> actionOrderWaterSub
    R.string.action_payment_bills -> actionPaymentBills
    R.string.action_payment_bills_sub -> actionPaymentBillsSub
    R.string.action_delivery_history -> actionDeliveryHistory
    R.string.action_delivery_history_sub -> actionDeliveryHistorySub
    R.string.action_raise_complaint -> actionRaiseComplaint
    R.string.action_raise_complaint_sub -> actionRaiseComplaintSub
    R.string.section_bottle_info -> sectionBottleInfo
    R.string.bottle_daily_qty -> bottleDailyQty
    R.string.bottle_extra_held -> bottleExtraHeld
    R.string.bottle_pending_empty -> bottlePendingEmpty
    R.string.bottle_account_balance -> bottleAccountBalance
    R.string.section_payment_overview -> sectionPaymentOverview
    R.string.payment_outstanding_label -> paymentOutstandingLabel
    R.string.payment_advance_label -> paymentAdvanceLabel
    R.string.payment_plan_label -> paymentPlanLabel
    R.string.payment_view_bill -> paymentViewBill
    R.string.payment_preview_note -> paymentPreviewNote
    R.string.section_recent_activity -> sectionRecentActivity
    R.string.section_view_all -> sectionViewAll
    R.string.nav_home -> navHome
    R.string.nav_orders -> navOrders
    R.string.nav_payments -> navPayments
    R.string.nav_history -> navHistory
    R.string.nav_profile -> navProfile
    R.string.orders_screen_title -> ordersHubTitle
    R.string.orders_screen_subtitle -> ordersHubSubtitle
    R.string.payments_screen_title -> actionPaymentBills
    R.string.payments_screen_subtitle -> paymentsSubtitleLive
    R.string.payments_placeholder_note -> paymentPlaceholderNote
    R.string.payments_breakdown_title -> paymentStatementTitle
    R.string.history_screen_title -> historyScreenTitle
    R.string.history_screen_subtitle -> historyScreenSubtitle
    R.string.history_filter_all -> historyFilterAll
    R.string.history_filter_deliveries -> historyFilterDeliveries
    R.string.history_filter_payments -> historyFilterPayments
    R.string.profile_screen_title -> profileScreenTitle
    R.string.profile_screen_subtitle -> profileScreenSubtitle
    R.string.profile_address_label -> profileAddressLabel
    R.string.profile_phone_label -> profilePhoneLabel
    R.string.profile_plan_label -> profilePlanLabel
    R.string.profile_switch_role -> profileSwitchRole
    R.string.profile_logout_preview -> profileLogoutPreview
    R.string.complaint_sheet_title -> complaintSheetTitle
    R.string.complaint_sheet_subtitle -> complaintSheetSubtitle
    R.string.complaint_category_label -> complaintCategoryLabel
    R.string.complaint_message_label -> complaintMessageLabel
    R.string.complaint_message_placeholder -> complaintMessagePlaceholder
    R.string.complaint_submit -> complaintSubmit
    R.string.complaint_cancel -> complaintCancel
    R.string.complaint_submitted_msg -> complaintSubmittedMsg
    R.string.notifications_title -> notificationsTitle
    R.string.notifications_close -> notificationsClose
    R.string.state_retry -> stateRetry
    R.string.state_loading_default -> stateLoadingDefault
    R.string.state_empty_title -> stateEmptyTitle
    R.string.state_empty_subtitle -> stateEmptySubtitle
    R.string.state_error_title -> stateErrorTitle
    R.string.state_error_subtitle -> stateErrorSubtitle
    R.string.err_identifier_required -> errIdentifierRequired
    R.string.err_identifier_invalid -> errIdentifierInvalid
    R.string.err_rider_id_required -> errRiderIdRequired
    R.string.err_rider_id_invalid -> errRiderIdInvalid
    R.string.err_owner_email_required -> errOwnerEmailRequired
    R.string.err_owner_email_invalid -> errOwnerEmailInvalid
    R.string.err_plant_code_required -> errPlantCodeRequired
    R.string.err_plant_code_invalid -> errPlantCodeInvalid
    R.string.err_password_required -> errPasswordRequired
    R.string.err_password_short -> errPasswordShort
    R.string.err_full_name_required -> errFullNameRequired
    R.string.err_full_name_short -> errFullNameShort
    R.string.err_full_name_long -> errFullNameLong
    R.string.err_mobile_required -> errMobileRequired
    R.string.err_mobile_invalid -> errMobileInvalid
    R.string.err_area_required -> errAreaRequired
    R.string.err_area_invalid -> errAreaInvalid
    R.string.err_street_required -> errStreetRequired
    R.string.err_street_invalid -> errStreetInvalid
    R.string.err_street_long -> errStreetLong
    R.string.err_address_required -> errAddressRequired
    R.string.err_address_short -> errAddressShort
    R.string.err_address_long -> errAddressLong
    R.string.err_landmark_long -> errLandmarkLong
    R.string.err_address_combined_long -> errAddressCombinedLong
    R.string.err_quantity_invalid -> errQuantityInvalid
    R.string.err_quantity_positive -> errQuantityPositive
    R.string.err_quantity_max -> errQuantityMax
    R.string.reg_eyebrow -> regEyebrow
    R.string.reg_title -> regTitle
    R.string.reg_subtitle -> regSubtitle
    R.string.reg_role_locked_title -> regRoleLockedTitle
    R.string.reg_role_locked_body -> regRoleLockedBody
    R.string.reg_full_name_label -> regFullNameLabel
    R.string.reg_full_name_placeholder -> regFullNamePlaceholder
    R.string.reg_email_label -> regEmailLabel
    R.string.reg_email_placeholder -> regEmailPlaceholder
    R.string.reg_mobile_label -> regMobileLabel
    R.string.reg_mobile_placeholder -> regMobilePlaceholder
    R.string.reg_street_label -> regStreetLabel
    R.string.reg_street_placeholder -> regStreetPlaceholder
    R.string.reg_address_label -> regAddressLabel
    R.string.reg_address_placeholder -> regAddressPlaceholder
    R.string.reg_area_label -> regAreaLabel
    R.string.reg_area_placeholder -> regAreaPlaceholder
    R.string.reg_landmark_label -> regLandmarkLabel
    R.string.reg_landmark_placeholder -> regLandmarkPlaceholder
    R.string.reg_continue_google_cta -> regContinueGoogleCta
    R.string.reg_already_account -> regAlreadyAccount
    R.string.reg_sign_in_link -> regSignInLink
    R.string.complete_profile_eyebrow -> completeProfileEyebrow
    R.string.complete_profile_title -> completeProfileTitle
    R.string.complete_profile_subtitle -> completeProfileSubtitle
    R.string.complete_profile_verified_email -> completeProfileVerifiedEmail
    R.string.complete_profile_cta -> completeProfileCta
    R.string.complete_profile_saving -> completeProfileSaving
    R.string.profile_email_label -> profileEmailLabel
    R.string.profile_area_label -> profileAreaLabel
    R.string.profile_status_label -> profileStatusLabel
    R.string.profile_reg_date_label -> profileRegDateLabel
    R.string.profile_section_personal -> profileSectionPersonal
    R.string.profile_section_manage -> profileSectionManage
    R.string.profile_section_prefs -> profileSectionPrefs
    R.string.profile_edit_title -> profileEditTitle
    R.string.profile_edit_subtitle -> profileEditSubtitle
    R.string.profile_addresses_title -> profileAddressesTitle
    R.string.profile_addresses_subtitle -> profileAddressesSubtitle
    R.string.profile_prefs_title -> profilePrefsTitle
    R.string.profile_prefs_subtitle -> profilePrefsSubtitle
    R.string.profile_readonly_notice -> profileReadonlyNotice
    R.string.profile_sign_out -> profileSignOut
    R.string.profile_missing_title -> profileMissingTitle
    R.string.profile_missing_body -> profileMissingBody
    R.string.profile_complete_now -> profileCompleteNow
    R.string.edit_profile_title -> editProfileTitle
    R.string.edit_profile_subtitle -> editProfileSubtitle
    R.string.edit_profile_readonly_section -> editProfileReadonlySection
    R.string.edit_profile_save_cta -> editProfileSaveCta
    R.string.edit_profile_saved -> editProfileSaved
    R.string.addresses_title -> addressesTitle
    R.string.addresses_subtitle -> addressesSubtitle
    R.string.addresses_add_cta -> addressesAddCta
    R.string.addresses_edit_cta -> addressesEditCta
    R.string.addresses_default_badge -> addressesDefaultBadge
    R.string.addresses_set_default_toggle -> addressesSetDefaultToggle
    R.string.addresses_save_cta -> addressesSaveCta
    R.string.addresses_cancel_cta -> addressesCancelCta
    R.string.addresses_empty_title -> addressesEmptyTitle
    R.string.addresses_empty_subtitle -> addressesEmptySubtitle
    R.string.addresses_rules_note_title -> addressesRulesNoteTitle
    R.string.addresses_rules_note_body -> addressesRulesNoteBody
    R.string.addresses_saved_success -> addressesSavedSuccess
    R.string.addresses_label_field -> addressesLabelField
    R.string.addresses_label_placeholder -> addressesLabelPlaceholder
    R.string.prefs_title -> prefsTitle
    R.string.prefs_subtitle -> prefsSubtitle
    R.string.prefs_plan_section -> prefsPlanSection
    R.string.prefs_plan_daily_title -> prefsPlanDailyTitle
    R.string.prefs_plan_daily_desc -> prefsPlanDailyDesc
    R.string.prefs_plan_monthly_title -> prefsPlanMonthlyTitle
    R.string.prefs_plan_monthly_desc -> prefsPlanMonthlyDesc
    R.string.prefs_qty_section -> prefsQtySection
    R.string.prefs_qty_label -> prefsQtyLabel
    R.string.prefs_qty_placeholder -> prefsQtyPlaceholder
    R.string.prefs_slot_section -> prefsSlotSection
    R.string.prefs_owner_rate_note -> prefsOwnerRateNote
    R.string.prefs_save_cta -> prefsSaveCta
    R.string.prefs_saved_success -> prefsSavedSuccess
    R.string.cd_decrease_qty -> cdDecreaseQty
    R.string.cd_increase_qty -> cdIncreaseQty
    R.string.cd_locked_field -> cdLockedField
    R.string.orders_hub_title -> ordersHubTitle
    R.string.orders_hub_subtitle -> ordersHubSubtitle
    R.string.orders_config_section -> ordersConfigSection
    R.string.orders_config_manage_cta -> ordersConfigManageCta
    R.string.orders_active_section -> ordersActiveSection
    R.string.orders_no_active -> ordersNoActive
    R.string.orders_place_new_title -> ordersPlaceNewTitle
    R.string.orders_date_label -> ordersDateLabel
    R.string.orders_date_today -> ordersDateToday
    R.string.orders_date_tomorrow -> ordersDateTomorrow
    R.string.orders_date_pick -> ordersDatePick
    R.string.orders_address_select_label -> ordersAddressSelectLabel
    R.string.orders_note_label -> ordersNoteLabel
    R.string.orders_note_placeholder -> ordersNotePlaceholder
    R.string.orders_submit_cta -> ordersSubmitCta
    R.string.orders_signin_required_title -> ordersSigninRequiredTitle
    R.string.orders_signin_required_body -> ordersSigninRequiredBody
    R.string.orders_history_tile_title -> ordersHistoryTileTitle
    R.string.orders_history_tile_sub -> ordersHistoryTileSub
    R.string.orders_urgent_tile_title -> ordersUrgentTileTitle
    R.string.orders_urgent_tile_sub -> ordersUrgentTileSub
    R.string.orders_prefs_tile_title -> ordersPrefsTileTitle
    R.string.orders_prefs_tile_sub -> ordersPrefsTileSub
    R.string.orders_rate_protected_note -> ordersRateProtectedNote
    R.string.order_history_title -> orderHistoryTitle
    R.string.order_history_subtitle -> orderHistorySubtitle
    R.string.order_history_empty_title -> orderHistoryEmptyTitle
    R.string.order_history_empty_sub -> orderHistoryEmptySub
    R.string.order_filter_all -> orderFilterAll
    R.string.order_filter_pending -> orderFilterPending
    R.string.order_filter_delivered -> orderFilterDelivered
    R.string.order_filter_failed -> orderFilterFailed
    R.string.order_filter_cancelled -> orderFilterCancelled
    R.string.order_details_title -> orderDetailsTitle
    R.string.order_details_subtitle -> orderDetailsSubtitle
    R.string.order_details_id -> orderDetailsId
    R.string.order_details_date -> orderDetailsDate
    R.string.order_details_requested_date -> orderDetailsRequestedDate
    R.string.order_details_requested_qty -> orderDetailsRequestedQty
    R.string.order_details_actual_qty -> orderDetailsActualQty
    R.string.order_details_slot -> orderDetailsSlot
    R.string.order_details_address -> orderDetailsAddress
    R.string.order_details_customer_note -> orderDetailsCustomerNote
    R.string.order_details_completion_date -> orderDetailsCompletionDate
    R.string.order_details_cancel_cta -> orderDetailsCancelCta
    R.string.order_details_cancel_blocked_title -> orderDetailsCancelBlockedTitle
    R.string.order_details_cancel_blocked_body -> orderDetailsCancelBlockedBody
    R.string.order_cancel_dialog_title -> orderCancelDialogTitle
    R.string.order_cancel_confirm -> orderCancelConfirm
    R.string.order_cancel_keep -> orderCancelKeep
    R.string.urgent_title -> urgentTitle
    R.string.urgent_subtitle -> urgentSubtitle
    R.string.urgent_notice_title -> urgentNoticeTitle
    R.string.urgent_notice_body -> urgentNoticeBody
    R.string.urgent_qty_label -> urgentQtyLabel
    R.string.urgent_qty_placeholder -> urgentQtyPlaceholder
    R.string.urgent_time_label -> urgentTimeLabel
    R.string.urgent_reason_label -> urgentReasonLabel
    R.string.urgent_reason_placeholder -> urgentReasonPlaceholder
    R.string.urgent_submit_cta -> urgentSubmitCta
    R.string.urgent_history_title -> urgentHistoryTitle
    R.string.urgent_empty_title -> urgentEmptyTitle
    R.string.urgent_empty_sub -> urgentEmptySub
    R.string.err_urgent_qty_max -> errUrgentQtyMax
    R.string.err_note_too_long -> errNoteTooLong
    R.string.prefs_address_section -> prefsAddressSection
    R.string.prefs_instructions_label -> prefsInstructionsLabel
    R.string.prefs_instructions_placeholder -> prefsInstructionsPlaceholder
    R.string.prefs_instructions_hint -> prefsInstructionsHint
    else -> null
  }
}

data class DemoActivityStrings(
  val id: String,
  val title: String,
  val subtitle: String,
  val dateLabel: String,
  val metricLabel: String,
  val statusLabel: String,
)

data class DemoNotificationStrings(
  val id: String,
  val title: String,
  val body: String,
  val timeAgo: String,
)

@Composable
fun localizedString(@StringRes id: Int): String =
  LocalAppStrings.current.byStringRes(id) ?: androidx.compose.ui.res.stringResource(id)

fun AppStrings.roleCapabilities(role: UserRole): List<String> = when (role) {
  UserRole.CUSTOMER -> roleCustomerCapabilities
  UserRole.RIDER -> roleRiderCapabilities
  UserRole.OWNER -> roleOwnerCapabilities
}

fun AppStrings.deliveryStatusLabel(status: DeliveryStatus): String = when (status) {
  DeliveryStatus.SCHEDULED -> statusScheduled
  DeliveryStatus.OUT_FOR_DELIVERY -> statusOutForDelivery
  DeliveryStatus.DELIVERED -> statusDelivered
  DeliveryStatus.PENDING -> statusPending
}

fun AppStrings.orderStatusLabel(status: OrderDisplayStatus): String = when (status) {
  OrderDisplayStatus.PENDING -> statusPending
  OrderDisplayStatus.CONFIRMED -> statusConfirmed
  OrderDisplayStatus.ASSIGNED -> statusAssigned
  OrderDisplayStatus.OUT_FOR_DELIVERY -> statusOutForDelivery
  OrderDisplayStatus.DELIVERED -> statusDelivered
  OrderDisplayStatus.PARTIALLY_DELIVERED -> statusPartiallyDelivered
  OrderDisplayStatus.FAILED -> statusFailed
  OrderDisplayStatus.CANCELLED -> statusCancelled
}

fun AppStrings.orderFilterLabel(filter: OrderHistoryFilter): String = when (filter) {
  OrderHistoryFilter.ALL -> orderFilterAll
  OrderHistoryFilter.PENDING -> orderFilterPending
  OrderHistoryFilter.DELIVERED -> orderFilterDelivered
  OrderHistoryFilter.FAILED -> orderFilterFailed
  OrderHistoryFilter.CANCELLED -> orderFilterCancelled
}

fun AppStrings.paymentPlanLabel(plan: PaymentPlan): String = when (plan) {
  PaymentPlan.DAILY -> prefsPlanDailyTitle
  PaymentPlan.MONTHLY -> prefsPlanMonthlyTitle
}

fun AppStrings.customerTabLabel(tab: CustomerTab): String = when (tab) {
  CustomerTab.HOME -> navHome
  CustomerTab.ORDERS -> navOrders
  CustomerTab.PAYMENTS -> navPayments
  CustomerTab.HISTORY -> navHistory
  CustomerTab.PROFILE -> navProfile
}

fun AppStrings.historyFilterLabel(filter: HistoryFilter): String = when (filter) {
  HistoryFilter.ALL -> historyFilterAll
  HistoryFilter.DELIVERIES -> historyFilterDeliveries
  HistoryFilter.PAYMENTS -> historyFilterPayments
}

fun AppStrings.paymentsTabLabel(tab: CustomerPaymentsTab): String = when (tab) {
  CustomerPaymentsTab.BILLS -> paymentsTabBills
  CustomerPaymentsTab.PAYMENTS -> paymentsTabPayments
  CustomerPaymentsTab.DIGITAL -> paymentsTabDigital
  CustomerPaymentsTab.LEDGER -> paymentsTabLedger
}

fun AppStrings.paymentStatusLabel(status: PaymentStatusLabel): String = when (status) {
  PaymentStatusLabel.PENDING_VERIFICATION -> payStatusPendingVerification
  PaymentStatusLabel.VERIFIED -> payStatusVerified
  PaymentStatusLabel.RECORDED -> payStatusRecorded
  PaymentStatusLabel.REJECTED -> payStatusRejected
  PaymentStatusLabel.VOIDED -> payStatusVoided
  PaymentStatusLabel.SUBMITTED -> payStatusSubmitted
  PaymentStatusLabel.FLAGGED -> payStatusFlagged
  PaymentStatusLabel.DRAFT -> payStatusDraft
  PaymentStatusLabel.ISSUED -> payStatusIssued
  PaymentStatusLabel.PAID -> payStatusPaid
  PaymentStatusLabel.OVERDUE -> payStatusOverdue
  PaymentStatusLabel.POSTED -> payStatusPosted
  PaymentStatusLabel.REVERSED -> payStatusReversed
}

fun AppStrings.cashCollectionTypeLabel(type: CashCollectionType): String = when (type) {
  CashCollectionType.DAILY_SALE -> cashTypeDailySale
  CashCollectionType.MONTHLY_BILL -> cashTypeMonthlyBill
}

fun AppStrings.riderTabLabel(tab: RiderTab): String = when (tab) {
  RiderTab.DASHBOARD -> riderTabDashboard
  RiderTab.DELIVERIES -> riderTabDeliveries
  RiderTab.STOCK -> riderTabStock
  RiderTab.PROFILE -> riderTabDuty
}

fun AppStrings.riderDutyLabel(status: RiderDutyStatus): String = when (status) {
  RiderDutyStatus.ON_DUTY -> riderDutyOnLabel
  RiderDutyStatus.OFF_DUTY -> riderDutyOffLabel
}

fun AppStrings.riderDeliveryStatusLabel(status: RiderDeliveryStatus): String = when (status) {
  RiderDeliveryStatus.SCHEDULED -> statusScheduled
  RiderDeliveryStatus.OUT_FOR_DELIVERY -> statusOutForDelivery
  RiderDeliveryStatus.DELIVERED -> statusDelivered
  RiderDeliveryStatus.PARTIALLY_DELIVERED -> statusPartiallyDelivered
  RiderDeliveryStatus.FAILED -> statusFailed
}

fun AppStrings.riderFilterLabel(filter: RiderDeliveryFilter): String = when (filter) {
  RiderDeliveryFilter.ALL -> riderFilterAll
  RiderDeliveryFilter.PENDING -> riderFilterPending
  RiderDeliveryFilter.OUT_FOR_DELIVERY -> riderFilterInTransit
  RiderDeliveryFilter.COMPLETED -> riderFilterCompleted
  RiderDeliveryFilter.FAILED -> riderFilterFailed
}

fun AppStrings.failedReasonLabel(reason: FailedDeliveryReason): String = when (reason) {
  FailedDeliveryReason.DOOR_LOCKED -> failedReasonNotAvailable
  FailedDeliveryReason.NO_ONE_OPENING -> failedReasonAddressNotFound
  FailedDeliveryReason.NO_NEED_TODAY -> failedReasonRefused
}

fun AppStrings.ownerTabLabel(tab: OwnerConsoleTab): String = when (tab) {
  OwnerConsoleTab.DASHBOARD -> ownerTabDashboard
  OwnerConsoleTab.CUSTOMERS -> ownerTabCustomers
  OwnerConsoleTab.RIDERS -> ownerTabRiders
  OwnerConsoleTab.ORDERS -> ownerTabOrders
  OwnerConsoleTab.DELIVERIES -> ownerTabDeliveries
  OwnerConsoleTab.STOCK -> ownerTabStock
  OwnerConsoleTab.APPROVALS -> ownerTabApprovals
  OwnerConsoleTab.RATES -> ownerTabRates
  OwnerConsoleTab.BILLING -> ownerTabBilling
  OwnerConsoleTab.LEDGER -> ownerTabLedger
  OwnerConsoleTab.HANDOVER -> ownerTabHandover
  OwnerConsoleTab.COMPLAINTS -> ownerTabComplaints
  OwnerConsoleTab.LOCATION -> ownerTabLocation
  OwnerConsoleTab.SETTINGS -> "Plant Timings"
  OwnerConsoleTab.REPORTS -> ownerTabReports
  OwnerConsoleTab.MORE -> "More"
}

fun AppStrings.timeSlotLabel(slot: DeliveryTimeSlot): String = when (slot) {
  DeliveryTimeSlot.MORNING -> slotMorningLabel
  DeliveryTimeSlot.AFTERNOON -> slotAfternoonLabel
  DeliveryTimeSlot.EVENING -> slotEveningLabel
}

fun AppStrings.displayTimeSlot(rawSlot: String, language: AppLanguage): String {
  val norm = rawSlot.trim().lowercase()
  return when {
    norm == "morning" -> "$slotMorningLabel (${bidiLtr(DeliveryTimeSlot.MORNING.windowHint, language)})"
    norm == "afternoon" -> "$slotAfternoonLabel (${bidiLtr(DeliveryTimeSlot.AFTERNOON.windowHint, language)})"
    norm == "evening" -> "$slotEveningLabel (${bidiLtr(DeliveryTimeSlot.EVENING.windowHint, language)})"
    norm == "standard slot" -> slotStandardLabel
    norm == "flexible" -> slotFlexibleLabel
    else -> bidiLtr(rawSlot, language)
  }
}

fun AppStrings.urgentStatusLabel(rawStatus: String): String = when (rawStatus.trim().lowercase()) {
  "accepted" -> urgentStatusAccepted
  "fulfilled" -> urgentStatusFulfilled
  "rejected" -> urgentStatusRejected
  else -> urgentStatusPending
}

fun AppStrings.accountStatusDisplay(rawStatus: String?): String = when (rawStatus?.trim()?.lowercase()) {
  null, "", "active" -> statusActive
  else -> rawStatus.replaceFirstChar { it.uppercase() }
}

fun AppStrings.digitalMethodLabel(rawMethod: String): String = when (rawMethod.trim().lowercase()) {
  "easypaisa" -> DigitalPaymentMethod.EASYPAISA.label
  "jazzcash" -> DigitalPaymentMethod.JAZZCASH.label
  else -> rawMethod.replaceFirstChar { it.uppercase() }
}

fun AppStrings.paymentTypeLabel(collectionType: String): String = when (collectionType.trim().lowercase()) {
  "daily_sale" -> paymentTypeDailySale
  "monthly_bill" -> paymentTypeMonthlyBill
  "advance" -> paymentTypeAdvanceCredit
  else -> paymentTypeGeneric
}
