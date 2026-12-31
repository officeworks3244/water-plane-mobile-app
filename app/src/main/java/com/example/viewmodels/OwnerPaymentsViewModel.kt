package com.example.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.firebase.FirebaseProvider
import com.example.models.AdminProfileDoc
import com.example.models.BillingRunDoc
import com.example.models.CashCollectionDoc
import com.example.models.CustomerProfileDoc
import com.example.models.DeliveryDoc
import com.example.models.LedgerEntryDoc
import com.example.models.MonthlyBillDoc
import com.example.models.MonthlyBillGenerationResult
import com.example.models.NotificationDoc
import com.example.models.PaymentCalculator
import com.example.models.PaymentDoc
import com.example.models.PaymentSubmissionDoc
import com.example.models.PlantSettingsDoc
import com.example.models.RiderCashHandoverDoc
import com.example.models.RiderCashReconciliation
import com.example.models.UiState
import com.example.models.currentYearMonth
import com.example.models.formatDateOnly
import com.example.models.previousYearMonthKarachi
import com.example.repositories.AdminManagementRepository
import com.example.repositories.FirestoreAdminManagementRepository
import com.example.repositories.FirestoreNotificationInboxRepository
import com.example.repositories.FirestoreOwnerPaymentsRepository
import com.example.repositories.FirestorePlantSettingsRepository
import com.example.repositories.NotificationInboxRepository
import com.example.repositories.OwnerPaymentsRepository
import com.example.repositories.PlantSettingsRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Single primary Owner/Admin console tabs covering all required plant management modules.
 * Multi-admin, branch, and permission-matrix tabs are intentionally excluded.
 */
enum class OwnerConsoleTab(val label: String) {
  DASHBOARD("Dashboard"),
  CUSTOMERS("Customers"),
  RIDERS("Riders"),
  ORDERS("Orders"),
  DELIVERIES("Deliveries"),
  STOCK("Stock"),
  APPROVALS("Approvals"),
  RATES("Rates"),
  BILLING("Billing"),
  LEDGER("Ledger"),
  HANDOVER("Handover"),
  COMPLAINTS("Complaints"),
  LOCATION("Locations"),
  SETTINGS("Plant Timings"),
  REPORTS("Reports"),
  MORE("More"),
}

data class OwnerActionState(
  val isProcessing: Boolean = false,
  val bannerMessage: String? = null,
  val isError: Boolean = false,
)

sealed interface OwnerDataLoadState {
  data object Loading : OwnerDataLoadState
  data object Ready : OwnerDataLoadState
  data class Error(
    val message: String,
    val failedSources: Set<String> = emptySet(),
  ) : OwnerDataLoadState
}

internal fun formatOwnerFirestoreError(source: String, error: Throwable): String {
  val fsErr = generateSequence(error) { it.cause }
    .filterIsInstance<FirebaseFirestoreException>()
    .firstOrNull()
  val label = source.replaceFirstChar { it.uppercase() }
  return when (fsErr?.code) {
    FirebaseFirestoreException.Code.PERMISSION_DENIED ->
      "Access denied while loading $label. Confirm Owner authorization in Firebase."
    FirebaseFirestoreException.Code.UNAVAILABLE ->
      "Cannot reach Firebase for $label. Check your internet connection and tap Retry."
    FirebaseFirestoreException.Code.FAILED_PRECONDITION ->
      "Database configuration or index is required to load $label."
    else -> "Could not load $label from Firebase. Tap Retry."
  }
}

@OptIn(ExperimentalCoroutinesApi::class)
class OwnerPaymentsViewModel(
  private val repository: OwnerPaymentsRepository,
  private val adminRepository: AdminManagementRepository? = null,
  private val currentUid: String = "",
  private val isPrimaryOwner: Boolean = true,
  private val initialLoadState: OwnerDataLoadState = OwnerDataLoadState.Loading,
  private val notificationRepo: NotificationInboxRepository? = null,
  private val plantSettingsRepo: PlantSettingsRepository? = null,
) : ViewModel() {

  val plantSettings: StateFlow<PlantSettingsDoc?> =
    (plantSettingsRepo?.observePlantSettings() ?: flowOf(null))
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

  private val _selectedTab = MutableStateFlow(OwnerConsoleTab.DASHBOARD)
  val selectedTab: StateFlow<OwnerConsoleTab> = _selectedTab.asStateFlow()

  private val _actionState = MutableStateFlow(OwnerActionState())
  val actionState: StateFlow<OwnerActionState> = _actionState.asStateFlow()

  private val _dataLoadState = MutableStateFlow<OwnerDataLoadState>(initialLoadState)
  val dataLoadState: StateFlow<OwnerDataLoadState> = _dataLoadState.asStateFlow()

  private val _showNotificationsSheet = MutableStateFlow(false)
  val showNotificationsSheet: StateFlow<Boolean> = _showNotificationsSheet.asStateFlow()

  private val _highlightedItemId = MutableStateFlow<String?>(null)
  val highlightedItemId: StateFlow<String?> = _highlightedItemId.asStateFlow()

  private val retryTrigger = MutableStateFlow(0)
  private val failedSources = mutableMapOf<String, String>()
  private val loadedSources = mutableSetOf<String>()

  val currentAdminProfile: StateFlow<AdminProfileDoc?> =
    if (adminRepository != null && currentUid.isNotBlank() && !isPrimaryOwner) {
      adminRepository.observeAdminProfile(currentUid)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)
    } else {
      MutableStateFlow(null)
    }

  val customers: StateFlow<List<CustomerProfileDoc>> =
    retryTrigger.flatMapLatest { repository.observeAllCustomers() }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val deliveries: StateFlow<List<DeliveryDoc>> =
    retryTrigger.flatMapLatest { repository.observeAllDeliveries() }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val submissions: StateFlow<List<PaymentSubmissionDoc>> =
    retryTrigger.flatMapLatest { repository.observeAllPaymentSubmissions() }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val cashCollections: StateFlow<List<CashCollectionDoc>> =
    retryTrigger.flatMapLatest { repository.observeAllCashCollections() }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val monthlyBills: StateFlow<List<MonthlyBillDoc>> =
    retryTrigger.flatMapLatest { repository.observeAllMonthlyBills() }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val billingRuns: StateFlow<List<BillingRunDoc>> =
    retryTrigger.flatMapLatest { repository.observeBillingRuns() }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val handovers: StateFlow<List<RiderCashHandoverDoc>> =
    retryTrigger.flatMapLatest { repository.observeAllHandovers() }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val notificationsState: StateFlow<UiState<List<NotificationDoc>>> =
    if (notificationRepo != null && currentUid.isNotBlank()) {
      retryTrigger.flatMapLatest { notificationRepo.observeNotifications(currentUid) }
        .map<List<NotificationDoc>, UiState<List<NotificationDoc>>> { list ->
          val sorted = list.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
          if (sorted.isEmpty()) UiState.Empty else UiState.Success(sorted)
        }
        .catch { err ->
          if (err is CancellationException) throw err
          emit(UiState.Error(message = formatOwnerFirestoreError("notifications", err)))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
    } else {
      MutableStateFlow(UiState.Empty)
    }

  val unreadNotificationCount: StateFlow<Int> =
    notificationsState
      .map { state -> (state as? UiState.Success)?.data?.count { !it.readFlag } ?: 0 }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0)

  fun reportStreamLoaded(source: String) {
    synchronized(this) {
      loadedSources.add(source)
      failedSources.remove(source)
      _dataLoadState.value = if (failedSources.isEmpty()) {
        OwnerDataLoadState.Ready
      } else {
        OwnerDataLoadState.Error(
          message = failedSources.values.first(),
          failedSources = failedSources.keys.toSet(),
        )
      }
    }
  }

  fun reportStreamError(source: String, error: Throwable) {
    synchronized(this) {
      failedSources[source] = formatOwnerFirestoreError(source, error)
      _dataLoadState.value = OwnerDataLoadState.Error(
        message = failedSources.values.first(),
        failedSources = failedSources.keys.toSet(),
      )
    }
  }

  fun retryDataLoad() {
    synchronized(this) {
      failedSources.clear()
      loadedSources.clear()
    }
    _dataLoadState.value = OwnerDataLoadState.Loading
    retryTrigger.update { it + 1 }
  }

  fun selectTab(tab: OwnerConsoleTab) {
    _selectedTab.value = tab
  }

  fun openNotifications() {
    _showNotificationsSheet.value = true
  }

  fun closeNotifications() {
    _showNotificationsSheet.value = false
  }

  fun highlightItem(itemId: String?) {
    _highlightedItemId.value = itemId?.takeIf { it.isNotBlank() }
  }

  fun clearHighlightedItem() {
    _highlightedItemId.value = null
  }

  fun markNotificationRead(notificationId: String) {
    val repo = notificationRepo ?: return
    if (notificationId.isBlank()) return
    viewModelScope.launch {
      repo.markAsRead(notificationId)
    }
  }

  fun markAllNotificationsRead() {
    val repo = notificationRepo ?: return
    if (currentUid.isBlank()) return
    val ids = (notificationsState.value as? UiState.Success)?.data
      ?.filter { !it.readFlag && it.id.isNotBlank() }
      ?.map { it.id }
      .orEmpty()
    if (ids.isEmpty()) return
    viewModelScope.launch {
      repo.markAllAsRead(currentUid, ids)
    }
  }

  fun clearBanner() {
    _actionState.update { it.copy(bannerMessage = null, isError = false) }
  }

  private fun isOwnerAuthorized(): Boolean =
    isPrimaryOwner || (currentAdminProfile.value?.accountStatus?.equals("active", ignoreCase = true) == true)

  fun updateBottleRate(customerId: String, newRate: Double) {
    if (_actionState.value.isProcessing) return
    if (!isOwnerAuthorized()) {
      _actionState.update { OwnerActionState(bannerMessage = "Owner authorization is required for rate updates.", isError = true) }
      return
    }
    if (newRate <= 0.0 || newRate > 10_000.0) {
      _actionState.update { OwnerActionState(bannerMessage = "Enter a bottle rate between PKR 1 and PKR 10,000.", isError = true) }
      return
    }
    _actionState.update { OwnerActionState(isProcessing = true) }
    viewModelScope.launch {
      repository.updateCustomerBottleRate(customerId, newRate)
        .onSuccess {
          _actionState.update { OwnerActionState(bannerMessage = "Customer bottle rate updated.", isError = false) }
        }
        .onFailure { err ->
          _actionState.update { OwnerActionState(bannerMessage = err.localizedMessage ?: "Failed to update rate.", isError = true) }
        }
    }
  }

  fun verifySubmission(submission: PaymentSubmissionDoc, collectionType: String = "monthly_bill") {
    if (_actionState.value.isProcessing) return
    if (!isOwnerAuthorized()) {
      _actionState.update { OwnerActionState(bannerMessage = "Owner authorization is required for payment verification.", isError = true) }
      return
    }
    _actionState.update { OwnerActionState(isProcessing = true) }
    viewModelScope.launch {
      repository.verifyDigitalPaymentSubmission(submission, collectionType)
        .onSuccess {
          _actionState.update { OwnerActionState(bannerMessage = "Payment verified and posted to customer ledger.", isError = false) }
        }
        .onFailure { err ->
          _actionState.update { OwnerActionState(bannerMessage = err.localizedMessage ?: "Verification failed.", isError = true) }
        }
    }
  }

  fun rejectSubmission(submission: PaymentSubmissionDoc, reason: String) {
    if (_actionState.value.isProcessing) return
    if (!isOwnerAuthorized()) {
      _actionState.update { OwnerActionState(bannerMessage = "Owner authorization is required for payment review.", isError = true) }
      return
    }
    _actionState.update { OwnerActionState(isProcessing = true) }
    viewModelScope.launch {
      repository.rejectDigitalPaymentSubmission(submission, reason)
        .onSuccess {
          _actionState.update { OwnerActionState(bannerMessage = "Payment submission marked Rejected.", isError = false) }
        }
        .onFailure { err ->
          _actionState.update { OwnerActionState(bannerMessage = err.localizedMessage ?: "Rejection failed.", isError = true) }
        }
    }
  }

  fun generateMonthlyBillForCustomer(
    customer: CustomerProfileDoc,
    billingMonth: String = currentYearMonth(),
    availableAdvance: Double = 0.0,
  ) {
    if (_actionState.value.isProcessing) return
    if (!isOwnerAuthorized()) {
      _actionState.update { OwnerActionState(bannerMessage = "Owner authorization is required for billing management.", isError = true) }
      return
    }
    val result = PaymentCalculator.generateMonthlyBill(
      customerId = customer.uid,
      customerRate = customer.bottleRate,
      billingMonth = billingMonth,
      deliveries = deliveries.value,
      existingBills = monthlyBills.value,
      availableAdvance = availableAdvance,
    )
    when (result) {
      is MonthlyBillGenerationResult.MissingCustomerRate ->
        _actionState.update { OwnerActionState(bannerMessage = "Set a bottle rate for this customer before generating a bill.", isError = true) }
      is MonthlyBillGenerationResult.DuplicateBill ->
        _actionState.update { OwnerActionState(bannerMessage = "Monthly bill for ${result.billingMonth} already exists.", isError = true) }
      is MonthlyBillGenerationResult.NoCompletedDeliveries ->
        _actionState.update { OwnerActionState(bannerMessage = "No completed deliveries found for $billingMonth.", isError = true) }
      is MonthlyBillGenerationResult.InvalidBillingMonth ->
        _actionState.update { OwnerActionState(bannerMessage = "Use YYYY-MM billing month format.", isError = true) }
      is MonthlyBillGenerationResult.Success -> {
        _actionState.update { OwnerActionState(isProcessing = true) }
        viewModelScope.launch {
          repository.saveGeneratedMonthlyBill(result.bill, result.bill.advanceAdjusted)
            .onSuccess {
              _actionState.update { OwnerActionState(bannerMessage = "Monthly bill ${result.bill.billingMonth} generated successfully.", isError = false) }
            }
            .onFailure { err ->
              _actionState.update { OwnerActionState(bannerMessage = err.localizedMessage ?: "Unable to save monthly bill.", isError = true) }
            }
        }
      }
    }
  }

  fun generateMonthlyBillsForMonth(
    billingMonth: String = previousYearMonthKarachi(),
    payments: List<PaymentDoc> = emptyList(),
    ledgerEntries: List<LedgerEntryDoc> = emptyList(),
  ) {
    if (_actionState.value.isProcessing) return
    if (!isOwnerAuthorized()) {
      _actionState.update { OwnerActionState(bannerMessage = "Owner authorization is required for billing management.", isError = true) }
      return
    }
    val cleanMonth = billingMonth.trim()
    if (!cleanMonth.matches(Regex("^\\d{4}-\\d{2}$"))) {
      _actionState.update { OwnerActionState(bannerMessage = "Use YYYY-MM billing month format.", isError = true) }
      return
    }
    _actionState.update { OwnerActionState(isProcessing = true) }
    viewModelScope.launch {
      repository.generateMonthlyBillsBatch(
        billingMonth = cleanMonth,
        customers = customers.value,
        deliveries = deliveries.value,
        existingBills = monthlyBills.value,
        payments = payments,
        ledgerEntries = ledgerEntries,
      ).onSuccess { result ->
        val summary = "Billing $cleanMonth: ${result.generatedCount} generated, " +
          "${result.skippedDuplicateCount} already existed, " +
          "${result.skippedNoRateCount} missing rate, " +
          "${result.skippedNoDeliveriesCount} no deliveries" +
          if (result.failedCount > 0) ", ${result.failedCount} failed." else "."
        _actionState.update {
          OwnerActionState(
            bannerMessage = summary,
            isError = result.failedCount > 0,
          )
        }
      }.onFailure { err ->
        _actionState.update {
          OwnerActionState(
            bannerMessage = err.localizedMessage ?: "Batch billing failed.",
            isError = true,
          )
        }
      }
    }
  }

  fun submitRiderHandover(
    riderId: String,
    actualCashHandedOver: Double,
    handoverDate: String = formatDateOnly(System.currentTimeMillis()),
    ownerNote: String = "",
  ) {
    if (_actionState.value.isProcessing) return
    if (!isOwnerAuthorized()) {
      _actionState.update { OwnerActionState(bannerMessage = "Owner authorization is required for cash handover reconciliation.", isError = true) }
      return
    }
    val reconciliation: RiderCashReconciliation = PaymentCalculator.reconcileRiderHandover(
      riderId = riderId,
      handoverDate = handoverDate,
      collections = cashCollections.value,
      actualCashHandedOver = actualCashHandedOver,
    )
    _actionState.update { OwnerActionState(isProcessing = true) }
    viewModelScope.launch {
      repository.recordRiderCashHandover(reconciliation, ownerNote)
        .onSuccess {
          val label = if (reconciliation.isBalanced) "Balanced & Verified" else "Recorded with Discrepancy"
          _actionState.update { OwnerActionState(bannerMessage = "Cash handover $label.", isError = false) }
        }
        .onFailure { err ->
          _actionState.update { OwnerActionState(bannerMessage = err.localizedMessage ?: "Unable to record handover.", isError = true) }
        }
    }
  }

  fun savePlantSettings(isEnabled: Boolean, openTime: String, closeTime: String) {
    val repo = plantSettingsRepo ?: run {
      _actionState.update {
        OwnerActionState(bannerMessage = "Plant settings service is unavailable.", isError = true)
      }
      return
    }
    if (_actionState.value.isProcessing) return
    if (!isOwnerAuthorized()) {
      _actionState.update {
        OwnerActionState(bannerMessage = "Owner authorization is required to update plant timings.", isError = true)
      }
      return
    }
    _actionState.update { OwnerActionState(isProcessing = true) }
    viewModelScope.launch {
      repo.savePlantSettings(isEnabled = isEnabled, openTime = openTime, closeTime = closeTime)
        .onSuccess {
          val stateWord = if (isEnabled) "open schedule active" else "temporarily paused"
          _actionState.update {
            OwnerActionState(
              bannerMessage = "Plant timings saved ($openTime – $closeTime PKT, $stateWord).",
              isError = false,
            )
          }
        }
        .onFailure { err ->
          _actionState.update {
            OwnerActionState(
              bannerMessage = err.localizedMessage ?: "Failed to save plant timings.",
              isError = true,
            )
          }
        }
    }
  }

  fun saveFullPlantSettings(settings: PlantSettingsDoc) {
    val repo = plantSettingsRepo ?: run {
      _actionState.update {
        OwnerActionState(bannerMessage = "Plant settings service is unavailable.", isError = true)
      }
      return
    }
    if (_actionState.value.isProcessing) return
    if (!isOwnerAuthorized()) {
      _actionState.update {
        OwnerActionState(bannerMessage = "Owner authorization is required to update plant settings.", isError = true)
      }
      return
    }
    _actionState.update { OwnerActionState(isProcessing = true) }
    viewModelScope.launch {
      repo.saveFullPlantSettings(settings)
        .onSuccess {
          val stateWord = if (settings.isEnabled) "open schedule active" else "temporarily paused"
          _actionState.update {
            OwnerActionState(
              bannerMessage = "Plant settings saved (${settings.openTime} – ${settings.closeTime} PKT, $stateWord).",
              isError = false,
            )
          }
        }
        .onFailure { err ->
          _actionState.update {
            OwnerActionState(
              bannerMessage = err.localizedMessage ?: "Failed to save plant settings.",
              isError = true,
            )
          }
        }
    }
  }

  class Factory(
    private val appContext: Context,
    private val currentUid: String = "",
    private val isPrimaryOwner: Boolean = true,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      val db = FirebaseProvider.firestore(appContext)
      val auth = FirebaseProvider.auth()
      lateinit var vm: OwnerPaymentsViewModel
      val repo = FirestoreOwnerPaymentsRepository(
        db = db,
        auth = auth,
        onStreamLoaded = { source -> vm.reportStreamLoaded(source) },
        onStreamError = { source, err -> vm.reportStreamError(source, err) },
      )
      vm = OwnerPaymentsViewModel(
        repository = repo,
        adminRepository = FirestoreAdminManagementRepository(appContext, db, auth),
        currentUid = currentUid,
        isPrimaryOwner = isPrimaryOwner,
        notificationRepo = FirestoreNotificationInboxRepository(db, auth),
        plantSettingsRepo = FirestorePlantSettingsRepository(db, auth),
      )
      return vm as T
    }
  }
}
