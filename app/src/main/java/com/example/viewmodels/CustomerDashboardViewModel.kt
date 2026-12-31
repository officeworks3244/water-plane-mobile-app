package com.example.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.firebase.FirebaseProvider
import com.example.models.BottleBalanceDoc
import com.example.models.BottleExchangeTransactionDoc
import com.example.models.ComplaintDoc
import com.example.models.CustomerTab
import com.example.models.DeliveryDoc
import com.example.models.HistoryFilter
import com.example.models.NotificationDoc
import android.net.Uri
import com.example.models.PaymentDoc
import com.example.models.UiState
import com.example.repositories.CustomerDashboardRepository
import com.example.repositories.FirestoreCustomerDashboardRepository
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

data class CustomerDashboardUiState(
  val selectedTab: CustomerTab = CustomerTab.HOME,
  val historyFilter: HistoryFilter = HistoryFilter.ALL,
  val showNotificationsSheet: Boolean = false,
  val showComplaintDialog: Boolean = false,
  val complaintCategory: String = "",
  val complaintWaterQuality: String = "",
  val complaintBottleCondition: String = "",
  val complaintPhotoUri: String? = null,
  val complaintMessage: String = "",
  val isSubmittingComplaint: Boolean = false,
  val complaintError: String? = null,
  val statusMessage: String? = null,
  val isStatusError: Boolean = false,
  val highlightedComplaintId: String? = null,
)

class CustomerDashboardViewModel(
  private val uid: String,
  private val repository: CustomerDashboardRepository,
  private val appContext: Context? = null,
) : ViewModel() {

  private val _uiState = MutableStateFlow(CustomerDashboardUiState())
  val uiState: StateFlow<CustomerDashboardUiState> = _uiState.asStateFlow()

  val bottleBalanceState: StateFlow<UiState<BottleBalanceDoc?>> =
    repository.observeBottleBalance(uid)
      .map<BottleBalanceDoc?, UiState<BottleBalanceDoc?>> { doc -> UiState.Success(doc) }
      .catch { e ->
        if (e is CancellationException) throw e
        emit(UiState.Error(message = e.localizedMessage ?: "Unable to load bottle balance."))
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

  val deliveriesState: StateFlow<UiState<List<DeliveryDoc>>> =
    repository.observeDeliveries(uid)
      .map<List<DeliveryDoc>, UiState<List<DeliveryDoc>>> { list ->
        val sorted = list.sortedByDescending {
          it.deliveredAt?.toDate()?.time
            ?: it.updatedAt?.toDate()?.time
            ?: it.createdAt?.toDate()?.time
            ?: 0L
        }
        if (sorted.isEmpty()) UiState.Empty else UiState.Success(sorted)
      }
      .catch { e ->
        if (e is CancellationException) throw e
        emit(UiState.Error(message = e.localizedMessage ?: "Unable to load delivery records."))
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

  val paymentsState: StateFlow<UiState<List<PaymentDoc>>> =
    repository.observePayments(uid)
      .map<List<PaymentDoc>, UiState<List<PaymentDoc>>> { list ->
        val sorted = list.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
        if (sorted.isEmpty()) UiState.Empty else UiState.Success(sorted)
      }
      .catch { e ->
        if (e is CancellationException) throw e
        emit(UiState.Error(message = e.localizedMessage ?: "Unable to load payment records."))
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

  val notificationsState: StateFlow<UiState<List<NotificationDoc>>> =
    repository.observeNotifications(uid)
      .map<List<NotificationDoc>, UiState<List<NotificationDoc>>> { list ->
        val sorted = list.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
        if (sorted.isEmpty()) UiState.Empty else UiState.Success(sorted)
      }
      .catch { e ->
        if (e is CancellationException) throw e
        emit(UiState.Error(message = e.localizedMessage ?: "Unable to load notifications."))
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

  val complaintsState: StateFlow<UiState<List<ComplaintDoc>>> =
    repository.observeComplaints(uid)
      .map<List<ComplaintDoc>, UiState<List<ComplaintDoc>>> { list ->
        val sorted = list.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
        if (sorted.isEmpty()) UiState.Empty else UiState.Success(sorted)
      }
      .catch { e ->
        if (e is CancellationException) throw e
        emit(UiState.Error(message = e.localizedMessage ?: "Unable to load complaints."))
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

  val bottleExchangeState: StateFlow<UiState<List<BottleExchangeTransactionDoc>>> =
    repository.observeBottleExchangeTransactions(uid)
      .map<List<BottleExchangeTransactionDoc>, UiState<List<BottleExchangeTransactionDoc>>> { list ->
        val sorted = list.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
        if (sorted.isEmpty()) UiState.Empty else UiState.Success(sorted)
      }
      .catch { e ->
        if (e is CancellationException) throw e
        emit(UiState.Error(message = e.localizedMessage ?: "Unable to load bottle exchange history."))
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

  fun selectTab(tab: CustomerTab) {
    _uiState.update { it.copy(selectedTab = tab, statusMessage = null, isStatusError = false) }
  }

  fun selectHistoryFilter(filter: HistoryFilter) {
    _uiState.update { it.copy(historyFilter = filter) }
  }

  fun openNotifications() {
    _uiState.update { it.copy(showNotificationsSheet = true) }
  }

  fun closeNotifications() {
    _uiState.update { it.copy(showNotificationsSheet = false) }
  }

  fun markNotificationRead(notificationId: String) {
    if (notificationId.isBlank()) return
    viewModelScope.launch {
      repository.markNotificationRead(notificationId)
    }
  }

  fun markAllNotificationsRead() {
    val ids = (notificationsState.value as? UiState.Success)?.data
      ?.filter { !it.readFlag && it.id.isNotBlank() }
      ?.map { it.id }
      .orEmpty()
    if (ids.isEmpty()) return
    viewModelScope.launch {
      repository.markAllNotificationsRead(uid, ids)
    }
  }

  fun highlightComplaint(complaintId: String?) {
    _uiState.update { it.copy(highlightedComplaintId = complaintId?.takeIf { id -> id.isNotBlank() }) }
  }

  fun openComplaintDialog() {
    _uiState.update { it.copy(showComplaintDialog = true, complaintError = null) }
  }

  fun closeComplaintDialog() {
    if (_uiState.value.isSubmittingComplaint) return
    _uiState.update { it.copy(showComplaintDialog = false, complaintError = null) }
  }

  fun onComplaintCategoryChange(category: String) {
    _uiState.update { it.copy(complaintCategory = category, complaintError = null) }
  }

  fun onComplaintWaterQualityChange(quality: String) {
    _uiState.update { it.copy(complaintWaterQuality = quality, complaintError = null) }
  }

  fun onComplaintBottleConditionChange(condition: String) {
    _uiState.update { it.copy(complaintBottleCondition = condition, complaintError = null) }
  }

  fun onComplaintPhotoChange(uri: String?) {
    _uiState.update { it.copy(complaintPhotoUri = uri, complaintError = null) }
  }

  fun onComplaintMessageChange(message: String) {
    _uiState.update { it.copy(complaintMessage = message, complaintError = null) }
  }

  fun submitComplaint(category: String, successFeedback: String) {
    val state = _uiState.value
    if (state.isSubmittingComplaint) return
    val cleanCategory = category.trim()
    val cleanMessage = state.complaintMessage.trim()
    if (cleanCategory.isEmpty()) {
      _uiState.update { it.copy(complaintError = "Please select an issue category.") }
      return
    }
    if (cleanMessage.isEmpty()) {
      _uiState.update { it.copy(complaintError = "Please describe the issue before submitting.") }
      return
    }
    _uiState.update { it.copy(isSubmittingComplaint = true, complaintError = null) }
    viewModelScope.launch {
      val uploadedPhotoUrl = try {
        val rawUri = state.complaintPhotoUri?.trim().orEmpty()
        if (rawUri.isBlank()) null
        else if (rawUri.startsWith("https://")) rawUri
        else {
          val ctx = appContext
            ?: throw IllegalStateException("Photo upload is unavailable right now.")
          val photoUri = Uri.parse(rawUri)
          val contentType = ctx.contentResolver.getType(photoUri)?.trim().orEmpty()
            .ifEmpty { "image/jpeg" }
          if (!contentType.startsWith("image/")) {
            throw IllegalArgumentException("Complaint photo must be an image file.")
          }
          val fileSizeBytes = runCatching {
            ctx.contentResolver.openAssetFileDescriptor(photoUri, "r")?.use { it.length }
          }.getOrNull() ?: -1L
          if (fileSizeBytes >= 5L * 1024L * 1024L) {
            throw IllegalArgumentException("Complaint photo must be smaller than 5 MB.")
          }
          val metadata = StorageMetadata.Builder()
            .setContentType(contentType)
            .build()
          val photoRef = FirebaseStorage.getInstance().reference
            .child("complaintPhotos/$uid/cmp_${System.currentTimeMillis()}.jpg")
          photoRef.putFile(photoUri, metadata).await()
          photoRef.downloadUrl.await().toString()
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _uiState.update {
          it.copy(
            isSubmittingComplaint = false,
            complaintError = e.localizedMessage ?: "Could not upload complaint photo. Please retry.",
          )
        }
        return@launch
      }
      val result = repository.submitComplaintDetailed(
        category = cleanCategory,
        message = cleanMessage,
        waterQuality = state.complaintWaterQuality.ifBlank { null },
        bottleCondition = state.complaintBottleCondition.ifBlank { null },
        photoUrl = uploadedPhotoUrl,
      )
      result.onSuccess {
        _uiState.update {
          it.copy(
            showComplaintDialog = false,
            complaintMessage = "",
            complaintWaterQuality = "",
            complaintBottleCondition = "",
            complaintPhotoUri = null,
            isSubmittingComplaint = false,
            complaintError = null,
            statusMessage = successFeedback,
            isStatusError = false,
          )
        }
      }.onFailure { err ->
        _uiState.update {
          it.copy(
            isSubmittingComplaint = false,
            complaintError = err.localizedMessage ?: "Unable to submit complaint. Please try again.",
          )
        }
      }
    }
  }

  fun dismissStatusMessage() {
    _uiState.update { it.copy(statusMessage = null, isStatusError = false) }
  }

  class Factory(
    private val appContext: Context,
    private val uid: String,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      val db = FirebaseProvider.firestore(appContext)
      val auth = FirebaseProvider.auth()
      return CustomerDashboardViewModel(
        uid = uid,
        repository = FirestoreCustomerDashboardRepository(db, auth),
        appContext = appContext.applicationContext,
      ) as T
    }
  }
}
