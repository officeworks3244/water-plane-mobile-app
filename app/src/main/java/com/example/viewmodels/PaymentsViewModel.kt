package com.example.viewmodels

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.firebase.FirebaseProvider
import com.example.models.CustomerFinancialSummary
import com.example.models.CustomerProfileDoc
import com.example.models.DigitalPaymentMethod
import com.example.models.LedgerEntryDoc
import com.example.models.MonthlyBillDoc
import com.example.models.PaymentCalculator
import com.example.models.PaymentDoc
import com.example.models.PaymentSubmissionDoc
import com.example.models.UiState
import com.example.models.generatePaymentReference
import com.example.repositories.CustomerPaymentsRepository
import com.example.repositories.FirestoreCustomerPaymentsRepository
import com.example.repositories.PaymentRulesConstraintException
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

enum class CustomerPaymentsTab(val label: String) {
  BILLS("Bills"),
  PAYMENTS("Payments"),
  DIGITAL("Digital"),
  LEDGER("Ledger"),
}

data class PaymentsActionState(
  val isSubmitting: Boolean = false,
  val bannerMessage: String? = null,
  val isError: Boolean = false,
)

class PaymentsViewModel(
  private val uid: String,
  private val appContext: Context,
  private val repository: CustomerPaymentsRepository,
) : ViewModel() {

  private val _selectedTab = MutableStateFlow(CustomerPaymentsTab.BILLS)
  val selectedTab: StateFlow<CustomerPaymentsTab> = _selectedTab.asStateFlow()

  private val _actionState = MutableStateFlow(PaymentsActionState())
  val actionState: StateFlow<PaymentsActionState> = _actionState.asStateFlow()

  private val submittedRefs = mutableSetOf<String>()

  val customerProfile: StateFlow<CustomerProfileDoc?> =
    repository.observeCustomerProfile(uid)
      .catch { emit(null) }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

  val paymentsState: StateFlow<UiState<List<PaymentDoc>>> =
    repository.observeCustomerPayments(uid)
      .map<List<PaymentDoc>, UiState<List<PaymentDoc>>> { list ->
        val sorted = list.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
        if (sorted.isEmpty()) UiState.Empty else UiState.Success(sorted)
      }
      .catch { e ->
        if (e is CancellationException) throw e
        emit(UiState.Error(message = e.localizedMessage ?: "Unable to load payment history."))
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

  val monthlyBillsState: StateFlow<UiState<List<MonthlyBillDoc>>> =
    repository.observeCustomerMonthlyBills(uid)
      .map<List<MonthlyBillDoc>, UiState<List<MonthlyBillDoc>>> { list ->
        val sorted = list.sortedByDescending { it.billingMonth }
        if (sorted.isEmpty()) UiState.Empty else UiState.Success(sorted)
      }
      .catch { e ->
        if (e is CancellationException) throw e
        emit(UiState.Error(message = e.localizedMessage ?: "Unable to load monthly bills."))
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

  val ledgerState: StateFlow<UiState<List<LedgerEntryDoc>>> =
    repository.observeCustomerLedgerEntries(uid)
      .map<List<LedgerEntryDoc>, UiState<List<LedgerEntryDoc>>> { list ->
        val sorted = list.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
        if (sorted.isEmpty()) UiState.Empty else UiState.Success(sorted)
      }
      .catch { e ->
        if (e is CancellationException) throw e
        emit(UiState.Error(message = e.localizedMessage ?: "Unable to load ledger records."))
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

  val submissionsState: StateFlow<UiState<List<PaymentSubmissionDoc>>> =
    repository.observeCustomerPaymentSubmissions(uid)
      .map<List<PaymentSubmissionDoc>, UiState<List<PaymentSubmissionDoc>>> { list ->
        val sorted = list.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
        if (sorted.isEmpty()) UiState.Empty else UiState.Success(sorted)
      }
      .catch { e ->
        if (e is CancellationException) throw e
        emit(UiState.Error(message = e.localizedMessage ?: "Unable to load digital payment submissions."))
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

  val financialSummary: StateFlow<CustomerFinancialSummary> =
    combine(ledgerState, submissionsState) { ledUi, subUi ->
      val led = (ledUi as? UiState.Success)?.data.orEmpty()
      val subs = (subUi as? UiState.Success)?.data.orEmpty()
      PaymentCalculator.computeCustomerBalance(led, subs)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), CustomerFinancialSummary())

  fun selectTab(tab: CustomerPaymentsTab) {
    _selectedTab.value = tab
  }

  fun clearBanner() {
    _actionState.update { it.copy(bannerMessage = null, isError = false) }
  }

  fun submitDigitalPayment(
    method: DigitalPaymentMethod,
    transactionRef: String,
    amount: Double,
    paymentDate: String,
    billingMonth: String?,
    proofImageUrl: String?,
    note: String,
    referenceId: String = generatePaymentReference(method.wireValue, uid),
  ) {
    if (_actionState.value.isSubmitting) return
    val cleanTxRef = transactionRef.trim()
    if (cleanTxRef.length < 4) {
      _actionState.update {
        it.copy(bannerMessage = "Enter a valid transaction reference ID (at least 4 characters).", isError = true)
      }
      return
    }
    if (amount <= 0.0 || amount > 1_000_000.0) {
      _actionState.update {
        it.copy(bannerMessage = "Enter a valid payment amount in PKR.", isError = true)
      }
      return
    }
    val existingSubs = (submissionsState.value as? UiState.Success)?.data.orEmpty()
    if (
      !submittedRefs.add(referenceId) ||
      PaymentCalculator.isDuplicateDigitalSubmission(existingSubs, method, cleanTxRef, referenceId)
    ) {
      _actionState.update {
        it.copy(
          bannerMessage = "A payment with reference $cleanTxRef has already been submitted.",
          isError = true,
        )
      }
      return
    }

    _actionState.update { PaymentsActionState(isSubmitting = true) }
    viewModelScope.launch {
      val uploadedProofUrl = try {
        val rawProof = proofImageUrl?.trim().orEmpty()
        if (rawProof.isBlank()) null
        else if (rawProof.startsWith("https://")) rawProof
        else {
          val proofUri = Uri.parse(rawProof)
          val contentType = appContext.contentResolver.getType(proofUri)?.trim().orEmpty()
            .ifEmpty { "image/jpeg" }
          if (!contentType.startsWith("image/")) {
            throw IllegalArgumentException("Payment proof must be an image file.")
          }
          val fileSizeBytes = runCatching {
            appContext.contentResolver.openAssetFileDescriptor(proofUri, "r")?.use { it.length }
          }.getOrNull() ?: -1L
          if (fileSizeBytes >= 5L * 1024L * 1024L) {
            throw IllegalArgumentException("Payment proof image must be smaller than 5 MB.")
          }
          val metadata = StorageMetadata.Builder()
            .setContentType(contentType)
            .build()
          val proofRef = FirebaseStorage.getInstance().reference
            .child("paymentProofs/$uid/$referenceId/" + System.currentTimeMillis() + ".jpg")
          proofRef.putFile(proofUri, metadata).await()
          proofRef.downloadUrl.await().toString()
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        submittedRefs.remove(referenceId)
        _actionState.update {
          PaymentsActionState(
            isSubmitting = false,
            bannerMessage = e.localizedMessage ?: "Could not upload payment proof. Please retry.",
            isError = true,
          )
        }
        return@launch
      }
      val result = repository.submitDigitalPayment(
        referenceId = referenceId,
        method = method,
        transactionRef = cleanTxRef,
        amount = amount,
        paymentDate = paymentDate,
        billingMonth = billingMonth,
        proofImageUrl = uploadedProofUrl,
        note = note,
      )
      result.onSuccess { res ->
        _actionState.update {
          PaymentsActionState(
            isSubmitting = false,
            bannerMessage = if (res.duplicateSkipped) {
              "This payment has already been submitted."
            } else {
              "${method.label} payment submitted for verification."
            },
            isError = false,
          )
        }
      }.onFailure { err ->
        submittedRefs.remove(referenceId)
        val msg = if (err is PaymentRulesConstraintException) {
          err.message
        } else {
          err.localizedMessage ?: "Unable to submit payment details."
        }
        _actionState.update { PaymentsActionState(isSubmitting = false, bannerMessage = msg, isError = true) }
      }
    }
  }

  class Factory(
    private val appContext: Context,
    private val uid: String,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      val db = FirebaseProvider.firestore(appContext)
      val auth = FirebaseProvider.auth()
      return PaymentsViewModel(uid = uid, appContext = appContext.applicationContext, repository = FirestoreCustomerPaymentsRepository(db, auth)) as T
    }
  }
}
