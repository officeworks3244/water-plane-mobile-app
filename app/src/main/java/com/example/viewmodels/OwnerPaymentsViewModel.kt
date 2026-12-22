package com.example.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.firebase.FirebaseProvider
import com.example.models.AdminProfileDoc
import com.example.models.CashCollectionDoc
import com.example.models.CustomerProfileDoc
import com.example.models.DeliveryDoc
import com.example.models.MonthlyBillDoc
import com.example.models.MonthlyBillGenerationResult
import com.example.models.PaymentCalculator
import com.example.models.PaymentSubmissionDoc
import com.example.models.RiderCashHandoverDoc
import com.example.models.RiderCashReconciliation
import com.example.models.currentYearMonth
import com.example.models.formatDateOnly
import com.example.repositories.AdminManagementRepository
import com.example.repositories.FirestoreAdminManagementRepository
import com.example.repositories.FirestoreOwnerPaymentsRepository
import com.example.repositories.OwnerPaymentsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class OwnerConsoleTab(val label: String) {
  DASHBOARD("Dashboard"),
  CUSTOMERS("Customers"),
  RIDERS("Riders"),
  ORDERS("Orders"),
  STOCK("Stock"),
  APPROVALS("Approvals"),
  RATES("Rates"),
  BILLING("Billing"),
  LEDGER("Ledger"),
  HANDOVER("Handover"),
  COMPLAINTS("Complaints"),
  LOCATION("Locations"),
  REPORTS("Reports"),
  ADMINS("Admins"),
}

data class OwnerActionState(
  val isProcessing: Boolean = false,
  val bannerMessage: String? = null,
  val isError: Boolean = false,
)

class OwnerPaymentsViewModel(
  private val repository: OwnerPaymentsRepository,
  private val adminRepository: AdminManagementRepository,
  private val currentUid: String = "",
  private val isPrimaryOwner: Boolean = true,
) : ViewModel() {

  private val _selectedTab = MutableStateFlow(OwnerConsoleTab.DASHBOARD)
  val selectedTab: StateFlow<OwnerConsoleTab> = _selectedTab.asStateFlow()

  private val _actionState = MutableStateFlow(OwnerActionState())
  val actionState: StateFlow<OwnerActionState> = _actionState.asStateFlow()

  val currentAdminProfile: StateFlow<AdminProfileDoc?> =
    if (currentUid.isNotBlank() && !isPrimaryOwner) {
      adminRepository.observeAdminProfile(currentUid)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)
    } else {
      MutableStateFlow(null)
    }

  val customers: StateFlow<List<CustomerProfileDoc>> =
    repository.observeAllCustomers().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val deliveries: StateFlow<List<DeliveryDoc>> =
    repository.observeAllDeliveries().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val submissions: StateFlow<List<PaymentSubmissionDoc>> =
    repository.observeAllPaymentSubmissions().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val cashCollections: StateFlow<List<CashCollectionDoc>> =
    repository.observeAllCashCollections().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val monthlyBills: StateFlow<List<MonthlyBillDoc>> =
    repository.observeAllMonthlyBills().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val handovers: StateFlow<List<RiderCashHandoverDoc>> =
    repository.observeAllHandovers().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val admins: StateFlow<List<AdminProfileDoc>> =
    if (isPrimaryOwner) {
      adminRepository.observeAdmins().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    } else {
      MutableStateFlow(emptyList())
    }

  private fun hasAnyPermission(vararg keys: String): Boolean {
    if (isPrimaryOwner) return true
    val profile = currentAdminProfile.value ?: return false
    if (!profile.accountStatus.equals("active", ignoreCase = true)) return false
    return keys.any { profile.permissions[it] == true }
  }

  fun selectTab(tab: OwnerConsoleTab) {
    _selectedTab.value = tab
  }

  fun clearBanner() {
    _actionState.update { it.copy(bannerMessage = null, isError = false) }
  }

  fun createAdmin(email: String, pass: String, name: String, permissions: Map<String, Boolean>) {
    if (_actionState.value.isProcessing) return
    if (!isPrimaryOwner) {
      _actionState.update { OwnerActionState(bannerMessage = "Only the primary plant owner can create admin accounts.", isError = true) }
      return
    }
    _actionState.update { OwnerActionState(isProcessing = true) }
    viewModelScope.launch {
      adminRepository.createAdminAccount(email, pass, name, permissions)
        .onSuccess {
          _actionState.update { OwnerActionState(bannerMessage = "Admin account created successfully.", isError = false) }
        }
        .onFailure { err ->
          _actionState.update { OwnerActionState(bannerMessage = err.localizedMessage ?: "Failed to create admin.", isError = true) }
        }
    }
  }

  fun updateAdminStatus(uid: String, status: String) {
    if (_actionState.value.isProcessing) return
    if (!isPrimaryOwner) {
      _actionState.update { OwnerActionState(bannerMessage = "Only the primary plant owner can manage admin accounts.", isError = true) }
      return
    }
    _actionState.update { OwnerActionState(isProcessing = true) }
    viewModelScope.launch {
      adminRepository.updateAdminStatus(uid, status)
        .onSuccess {
          _actionState.update { OwnerActionState(bannerMessage = "Admin status updated.", isError = false) }
        }
        .onFailure { err ->
          _actionState.update { OwnerActionState(bannerMessage = err.localizedMessage ?: "Failed to update status.", isError = true) }
        }
    }
  }

  fun updateAdminPermissions(uid: String, permissions: Map<String, Boolean>) {
    if (_actionState.value.isProcessing) return
    if (!isPrimaryOwner) {
      _actionState.update { OwnerActionState(bannerMessage = "Only the primary plant owner can edit admin permissions.", isError = true) }
      return
    }
    _actionState.update { OwnerActionState(isProcessing = true) }
    viewModelScope.launch {
      adminRepository.updateAdminPermissions(uid, permissions)
        .onSuccess {
          _actionState.update { OwnerActionState(bannerMessage = "Admin permissions updated.", isError = false) }
        }
        .onFailure { err ->
          _actionState.update { OwnerActionState(bannerMessage = err.localizedMessage ?: "Failed to update permissions.", isError = true) }
        }
    }
  }

  fun sendAdminPasswordReset(email: String) {
    if (_actionState.value.isProcessing) return
    if (!isPrimaryOwner) {
      _actionState.update { OwnerActionState(bannerMessage = "Only the primary plant owner can reset admin passwords.", isError = true) }
      return
    }
    _actionState.update { OwnerActionState(isProcessing = true) }
    viewModelScope.launch {
      adminRepository.sendPasswordReset(email)
        .onSuccess {
          _actionState.update { OwnerActionState(bannerMessage = "Password reset email sent.", isError = false) }
        }
        .onFailure { err ->
          _actionState.update { OwnerActionState(bannerMessage = err.localizedMessage ?: "Failed to send reset email.", isError = true) }
        }
    }
  }

  fun updateBottleRate(customerId: String, newRate: Double) {
    if (_actionState.value.isProcessing) return
    if (!hasAnyPermission("customers", "payments")) {
      _actionState.update { OwnerActionState(bannerMessage = "Permission denied for customer rate management.", isError = true) }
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
    if (!hasAnyPermission("payments")) {
      _actionState.update { OwnerActionState(bannerMessage = "Permission denied for payment verification.", isError = true) }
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
    if (!hasAnyPermission("payments")) {
      _actionState.update { OwnerActionState(bannerMessage = "Permission denied for payment review.", isError = true) }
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
    if (!hasAnyPermission("payments", "reports")) {
      _actionState.update { OwnerActionState(bannerMessage = "Permission denied for billing management.", isError = true) }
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

  fun submitRiderHandover(
    riderId: String,
    actualCashHandedOver: Double,
    handoverDate: String = formatDateOnly(System.currentTimeMillis()),
    ownerNote: String = "",
  ) {
    if (_actionState.value.isProcessing) return
    if (!hasAnyPermission("riders", "payments")) {
      _actionState.update { OwnerActionState(bannerMessage = "Permission denied for cash handover reconciliation.", isError = true) }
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

  class Factory(
    private val appContext: Context,
    private val currentUid: String = "",
    private val isPrimaryOwner: Boolean = true,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      val db = FirebaseProvider.firestore(appContext)
      val auth = FirebaseProvider.auth()
      return OwnerPaymentsViewModel(
        repository = FirestoreOwnerPaymentsRepository(db, auth),
        adminRepository = FirestoreAdminManagementRepository(appContext, db, auth),
        currentUid = currentUid,
        isPrimaryOwner = isPrimaryOwner,
      ) as T
    }
  }
}
