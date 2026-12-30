package com.example.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.firebase.FirebaseProvider
import com.example.models.AuditLogDoc
import com.example.models.BottleBalanceDoc
import com.example.models.ComplaintDoc
import com.example.models.CreatedRiderCredentialHandoff
import com.example.models.CustomerProfileDoc
import com.example.models.CustomerRiderAssignmentDoc
import com.example.models.DailyStockRecordDoc
import com.example.models.LedgerEntryDoc
import com.example.models.OrderDoc
import com.example.models.PaymentDoc
import com.example.models.RiderDutyRecordDoc
import com.example.models.RiderLocationDoc
import com.example.models.RiderProfileDoc
import com.example.models.UrgentRequestDoc
import com.example.repositories.FirestoreOwnerOperationsRepository
import com.example.repositories.OwnerOperationsRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class OwnerOperationsViewModel(
  private val repository: OwnerOperationsRepository,
  initialLoadState: OwnerDataLoadState = OwnerDataLoadState.Loading,
) : ViewModel() {

  private val _opsBanner = MutableStateFlow<OwnerActionState>(OwnerActionState())
  val opsBanner: StateFlow<OwnerActionState> = _opsBanner.asStateFlow()

  private val _lastCreatedRider = MutableStateFlow<CreatedRiderCredentialHandoff?>(null)
  val lastCreatedRider: StateFlow<CreatedRiderCredentialHandoff?> = _lastCreatedRider.asStateFlow()

  private val _dataLoadState = MutableStateFlow<OwnerDataLoadState>(initialLoadState)
  val dataLoadState: StateFlow<OwnerDataLoadState> = _dataLoadState.asStateFlow()

  private val retryTrigger = MutableStateFlow(0)
  private val failedSources = mutableMapOf<String, String>()
  private val loadedSources = mutableSetOf<String>()

  val riders: StateFlow<List<RiderProfileDoc>> =
    retryTrigger.flatMapLatest { repository.observeRiders() }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val orders: StateFlow<List<OrderDoc>> =
    retryTrigger.flatMapLatest { repository.observeOrders() }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val payments: StateFlow<List<PaymentDoc>> =
    retryTrigger.flatMapLatest { repository.observePayments() }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val bottleBalances: StateFlow<List<BottleBalanceDoc>> =
    retryTrigger.flatMapLatest { repository.observeBottleBalances() }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val complaints: StateFlow<List<ComplaintDoc>> =
    retryTrigger.flatMapLatest { repository.observeComplaints() }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val urgentRequests: StateFlow<List<UrgentRequestDoc>> =
    retryTrigger.flatMapLatest { repository.observeUrgentRequests() }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val dailyStockRecords: StateFlow<List<DailyStockRecordDoc>> =
    retryTrigger.flatMapLatest { repository.observeDailyStockRecords() }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val ledgerEntries: StateFlow<List<LedgerEntryDoc>> =
    retryTrigger.flatMapLatest { repository.observeLedgerEntries() }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val riderDutyRecords: StateFlow<List<RiderDutyRecordDoc>> =
    retryTrigger.flatMapLatest { repository.observeRiderDutyRecords() }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val riderLocations: StateFlow<List<RiderLocationDoc>> =
    retryTrigger.flatMapLatest { repository.observeRiderLocations() }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val assignments: StateFlow<List<CustomerRiderAssignmentDoc>> =
    retryTrigger.flatMapLatest { repository.observeAssignments() }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val auditLogs: StateFlow<List<AuditLogDoc>> =
    retryTrigger.flatMapLatest { repository.observeAuditLogs() }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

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

  fun clearBanner() {
    _opsBanner.update { it.copy(bannerMessage = null, isError = false) }
  }

  fun clearCreatedRiderHandoff() {
    _lastCreatedRider.value = null
  }

  fun createRiderAccount(
    fullName: String,
    email: String,
    temporaryPassword: String,
    phone: String?,
    assignedArea: String,
  ) {
    if (_opsBanner.value.isProcessing) return
    _opsBanner.value = OwnerActionState(isProcessing = true)
    viewModelScope.launch {
      val existingEmails = riders.value.map { it.email.trim().lowercase() }.toSet()
      val existingPhones = riders.value.mapNotNull { it.phone?.trim()?.takeIf { p -> p.isNotBlank() } }.toSet()
      repository.createRiderAccount(fullName, email, temporaryPassword, phone, assignedArea, existingEmails, existingPhones)
        .onSuccess { handoff ->
          _lastCreatedRider.value = handoff
          _opsBanner.value = OwnerActionState(
            bannerMessage = "Rider account created for ${handoff.email}. Share temporary credentials securely.",
            isError = false,
          )
        }
        .onFailure { err ->
          _opsBanner.value = OwnerActionState(
            bannerMessage = err.localizedMessage ?: "Failed to create rider account.",
            isError = true,
          )
        }
    }
  }

  fun updateRiderProfile(uid: String, fullName: String, phone: String?, assignedArea: String) {
    if (_opsBanner.value.isProcessing) return
    _opsBanner.value = OwnerActionState(isProcessing = true)
    viewModelScope.launch {
      repository.updateRiderProfile(uid, fullName, phone, assignedArea)
        .onSuccess { _opsBanner.value = OwnerActionState(bannerMessage = "Rider profile updated.") }
        .onFailure { _opsBanner.value = OwnerActionState(bannerMessage = it.localizedMessage ?: "Update failed.", isError = true) }
    }
  }

  fun updateRiderStatus(uid: String, status: String) {
    if (_opsBanner.value.isProcessing) return
    _opsBanner.value = OwnerActionState(isProcessing = true)
    viewModelScope.launch {
      repository.updateRiderStatus(uid, status)
        .onSuccess { _opsBanner.value = OwnerActionState(bannerMessage = "Rider status updated to $status.") }
        .onFailure { _opsBanner.value = OwnerActionState(bannerMessage = it.localizedMessage ?: "Status update failed.", isError = true) }
    }
  }

  fun recordRiderLoadedStock(riderId: String, loaded: Long, returned: Long? = null) {
    if (_opsBanner.value.isProcessing) return
    _opsBanner.value = OwnerActionState(isProcessing = true)
    viewModelScope.launch {
      repository.recordRiderLoadedStock(riderId, loaded, returned)
        .onSuccess { _opsBanner.value = OwnerActionState(bannerMessage = "Rider stock record saved.") }
        .onFailure { _opsBanner.value = OwnerActionState(bannerMessage = it.localizedMessage ?: "Failed to save stock.", isError = true) }
    }
  }

  fun sendRiderPasswordReset(email: String) {
    if (_opsBanner.value.isProcessing) return
    _opsBanner.value = OwnerActionState(isProcessing = true)
    viewModelScope.launch {
      repository.sendRiderPasswordReset(email)
        .onSuccess { _opsBanner.value = OwnerActionState(bannerMessage = "Password reset email sent to $email.") }
        .onFailure { _opsBanner.value = OwnerActionState(bannerMessage = it.localizedMessage ?: "Failed to send reset email.", isError = true) }
    }
  }

  fun updateCustomerStatus(uid: String, status: String) {
    if (_opsBanner.value.isProcessing) return
    _opsBanner.value = OwnerActionState(isProcessing = true)
    viewModelScope.launch {
      repository.updateCustomerStatus(uid, status)
        .onSuccess { _opsBanner.value = OwnerActionState(bannerMessage = "Customer status updated to $status.") }
        .onFailure { _opsBanner.value = OwnerActionState(bannerMessage = it.localizedMessage ?: "Failed to update status.", isError = true) }
    }
  }

  fun assignCustomerToRider(customer: CustomerProfileDoc, rider: RiderProfileDoc) {
    if (_opsBanner.value.isProcessing) return
    _opsBanner.value = OwnerActionState(isProcessing = true)
    viewModelScope.launch {
      repository.assignCustomerToRider(customer, rider)
        .onSuccess { _opsBanner.value = OwnerActionState(bannerMessage = "Assigned ${customer.fullName} to ${rider.fullName}.") }
        .onFailure { _opsBanner.value = OwnerActionState(bannerMessage = it.localizedMessage ?: "Assignment failed.", isError = true) }
    }
  }

  fun confirmOrder(orderId: String) {
    if (_opsBanner.value.isProcessing) return
    _opsBanner.value = OwnerActionState(isProcessing = true)
    viewModelScope.launch {
      repository.confirmOrder(orderId)
        .onSuccess { _opsBanner.value = OwnerActionState(bannerMessage = "Order confirmed. You can now assign a rider.") }
        .onFailure { _opsBanner.value = OwnerActionState(bannerMessage = it.localizedMessage ?: "Failed to confirm order.", isError = true) }
    }
  }

  fun assignOrderToRider(order: OrderDoc, rider: RiderProfileDoc) {
    if (_opsBanner.value.isProcessing) return
    val isReassign = !order.riderId.isNullOrBlank()
    _opsBanner.value = OwnerActionState(isProcessing = true)
    viewModelScope.launch {
      repository.assignOrderToRider(order, rider)
        .onSuccess {
          val msg = if (isReassign) {
            "Order reassigned to ${rider.fullName}."
          } else {
            "Order assigned to ${rider.fullName}."
          }
          _opsBanner.value = OwnerActionState(bannerMessage = msg)
        }
        .onFailure { _opsBanner.value = OwnerActionState(bannerMessage = it.localizedMessage ?: "Order assignment failed.", isError = true) }
    }
  }

  fun updateOrderStatus(orderId: String, status: String, notes: String? = null) {
    if (_opsBanner.value.isProcessing) return
    _opsBanner.value = OwnerActionState(isProcessing = true)
    viewModelScope.launch {
      repository.updateOrderStatus(orderId, status, notes)
        .onSuccess { _opsBanner.value = OwnerActionState(bannerMessage = "Order status updated to $status.") }
        .onFailure { _opsBanner.value = OwnerActionState(bannerMessage = it.localizedMessage ?: "Status update failed.", isError = true) }
    }
  }

  fun assignUrgentRequest(request: UrgentRequestDoc, rider: RiderProfileDoc) {
    if (_opsBanner.value.isProcessing) return
    _opsBanner.value = OwnerActionState(isProcessing = true)
    viewModelScope.launch {
      repository.assignUrgentRequestToRider(request, rider)
        .onSuccess { _opsBanner.value = OwnerActionState(bannerMessage = "Urgent request assigned to ${rider.fullName}.") }
        .onFailure { _opsBanner.value = OwnerActionState(bannerMessage = it.localizedMessage ?: "Assignment failed.", isError = true) }
    }
  }

  fun updateUrgentRequestStatus(requestId: String, status: String) {
    if (_opsBanner.value.isProcessing) return
    _opsBanner.value = OwnerActionState(isProcessing = true)
    viewModelScope.launch {
      repository.updateUrgentRequestStatus(requestId, status)
        .onSuccess { _opsBanner.value = OwnerActionState(bannerMessage = "Urgent request marked $status.") }
        .onFailure { _opsBanner.value = OwnerActionState(bannerMessage = it.localizedMessage ?: "Update failed.", isError = true) }
    }
  }

  fun resolveComplaint(complaintId: String, status: String, note: String) {
    if (_opsBanner.value.isProcessing) return
    _opsBanner.value = OwnerActionState(isProcessing = true)
    viewModelScope.launch {
      repository.resolveComplaint(complaintId, status, note)
        .onSuccess { _opsBanner.value = OwnerActionState(bannerMessage = "Complaint marked $status.") }
        .onFailure { _opsBanner.value = OwnerActionState(bannerMessage = it.localizedMessage ?: "Update failed.", isError = true) }
    }
  }

  fun recordPlantStock(date: String, filled: Long, empty: Long, damaged: Long) {
    if (_opsBanner.value.isProcessing) return
    _opsBanner.value = OwnerActionState(isProcessing = true)
    viewModelScope.launch {
      repository.recordDailyPlantStock(date, filled, empty, damaged)
        .onSuccess { _opsBanner.value = OwnerActionState(bannerMessage = "Daily plant stock recorded for $date.") }
        .onFailure { _opsBanner.value = OwnerActionState(bannerMessage = it.localizedMessage ?: "Failed to save stock.", isError = true) }
    }
  }

  class Factory(private val appContext: Context) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      val db = FirebaseProvider.firestore(appContext)
      val auth = FirebaseProvider.auth()
      lateinit var vm: OwnerOperationsViewModel
      val repo = FirestoreOwnerOperationsRepository(
        context = appContext,
        db = db,
        auth = auth,
        onStreamLoaded = { source -> vm.reportStreamLoaded(source) },
        onStreamError = { source, err -> vm.reportStreamError(source, err) },
      )
      vm = OwnerOperationsViewModel(repository = repo)
      return vm as T
    }
  }
}
