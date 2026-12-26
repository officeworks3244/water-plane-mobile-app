package com.example.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.firebase.FirebaseProvider
import com.example.models.DeliveryDoc
import com.example.models.OrderDoc
import com.example.models.OrderHistoryFilter
import com.example.models.OrderListItem
import com.example.models.OrderNotesCodec
import com.example.models.UiState
import com.example.models.UrgentRequestListItem
import com.example.models.UrgentRequestReasonCodec
import com.example.repositories.CustomerOrdersRepository
import com.example.repositories.FirestoreCustomerOrdersRepository
import com.google.firebase.firestore.FirebaseFirestoreException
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

data class OrdersActionState(
  val isSubmittingOrder: Boolean = false,
  val isCancellingOrder: Boolean = false,
  val isSubmittingUrgent: Boolean = false,
  val bannerMessage: String? = null,
  val isError: Boolean = false,
  val lastCreatedOrderCode: String? = null,
  val lastCreatedUrgentCode: String? = null,
)

class OrdersViewModel(
  private val uid: String,
  private val repository: CustomerOrdersRepository,
) : ViewModel() {

  private val _historyFilter = MutableStateFlow(OrderHistoryFilter.ALL)
  val historyFilter: StateFlow<OrderHistoryFilter> = _historyFilter.asStateFlow()

  private val _selectedOrderId = MutableStateFlow<String?>(null)
  val selectedOrderId: StateFlow<String?> = _selectedOrderId.asStateFlow()

  private val _actionState = MutableStateFlow(OrdersActionState())
  val actionState: StateFlow<OrdersActionState> = _actionState.asStateFlow()

  private val rawOrdersFlow = repository.observeCustomerOrders(uid)
  private val rawDeliveriesFlow = repository.observeCustomerDeliveries(uid)
    .catch { emit(emptyList()) }

  val ordersState: StateFlow<UiState<List<OrderListItem>>> =
    combine(rawOrdersFlow, rawDeliveriesFlow) { orders, deliveries ->
      mergeOrdersAndDeliveries(orders, deliveries)
    }
      .map<List<OrderListItem>, UiState<List<OrderListItem>>> { items ->
        if (items.isEmpty()) UiState.Empty else UiState.Success(items)
      }
      .catch { error ->
        val fsErr = unwrapFirestoreError(error)
        if (fsErr == null && error is CancellationException) throw error
        emit(UiState.Error(message = friendlyMessage(fsErr ?: error, "Unable to load your orders.")))
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

  val urgentRequestsState: StateFlow<UiState<List<UrgentRequestListItem>>> =
    repository.observeCustomerUrgentRequests(uid)
      .map<List<com.example.models.UrgentRequestDoc>, UiState<List<UrgentRequestListItem>>> { docs ->
        val items = docs
          .map { UrgentRequestListItem.fromFirestore(it, fallbackAddress = "") }
          .sortedByDescending { it.createdAtMillis }
        if (items.isEmpty()) UiState.Empty else UiState.Success(items)
      }
      .catch { error ->
        val fsErr = unwrapFirestoreError(error)
        if (fsErr == null && error is CancellationException) throw error
        emit(UiState.Error(message = friendlyMessage(fsErr ?: error, "Unable to load urgent requests.")))
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

  fun selectHistoryFilter(filter: OrderHistoryFilter) {
    _historyFilter.value = filter
  }

  fun selectOrder(orderId: String) {
    _selectedOrderId.value = orderId
  }

  fun submitOrder(
    bottleQuantity: Int,
    deliveryDate: String,
    timeSlot: String,
    deliveryAddress: String,
    customerNote: String,
    customerDisplayName: String = "",
    area: String = "",
    landmark: String = "",
    deliveryLatitude: Double? = null,
    deliveryLongitude: Double? = null,
  ) {
    if (_actionState.value.isSubmittingOrder) return // Prevent duplicate submissions
    if (bottleQuantity < 1 || bottleQuantity > 200) {
      _actionState.update {
        OrdersActionState(
          bannerMessage = "Please enter a bottle quantity between 1 and 200.",
          isError = true,
        )
      }
      return
    }
    val formattedNotes = OrderNotesCodec.format(
      deliveryDate = deliveryDate,
      deliveryAddress = deliveryAddress,
      customerNote = customerNote,
      customerName = customerDisplayName,
      area = area,
      landmark = landmark,
    )
    _actionState.update { OrdersActionState(isSubmittingOrder = true) }
    viewModelScope.launch {
      val result = repository.submitOrder(
        bottleQuantity = bottleQuantity.toLong(),
        deliveryDate = deliveryDate,
        timeSlot = timeSlot,
        deliveryAddress = deliveryAddress,
        customerDisplayName = customerDisplayName,
        deliveryArea = area,
        deliveryLandmark = landmark,
        formattedNotes = formattedNotes,
        deliveryLatitude = deliveryLatitude,
        deliveryLongitude = deliveryLongitude,
      )
      result.onSuccess { docId ->
        val shortCode = docId.take(8).uppercase()
        _actionState.update {
          OrdersActionState(
            isSubmittingOrder = false,
            bannerMessage = "Order #$shortCode submitted.",
            isError = false,
            lastCreatedOrderCode = shortCode,
          )
        }
      }.onFailure { error ->
        _actionState.update {
          OrdersActionState(
            isSubmittingOrder = false,
            bannerMessage = friendlyMessage(error, "Failed to submit order. Please try again."),
            isError = true,
          )
        }
      }
    }
  }

  fun cancelOrder(orderId: String) {
    if (_actionState.value.isCancellingOrder) return
    _actionState.update { OrdersActionState(isCancellingOrder = true) }
    viewModelScope.launch {
      val result = repository.cancelPendingOrder(orderId)
      result.onSuccess {
        _actionState.update {
          OrdersActionState(
            isCancellingOrder = false,
            bannerMessage = "Order cancelled.",
            isError = false,
          )
        }
      }.onFailure { error ->
        _actionState.update {
          OrdersActionState(
            isCancellingOrder = false,
            bannerMessage = friendlyMessage(error, "This order could not be cancelled."),
            isError = true,
          )
        }
      }
    }
  }

  fun submitUrgentRequest(
    bottleQuantity: Int,
    preferredTime: String,
    deliveryAddress: String,
    reasonNote: String,
  ) {
    if (_actionState.value.isSubmittingUrgent) return // Prevent duplicate submissions
    if (bottleQuantity < 1 || bottleQuantity > 100) {
      _actionState.update {
        OrdersActionState(
          bannerMessage = "Urgent request quantity must be between 1 and 100 bottles.",
          isError = true,
        )
      }
      return
    }
    val formattedReason = UrgentRequestReasonCodec.format(
      preferredTime = preferredTime,
      deliveryAddress = deliveryAddress,
      reasonNote = reasonNote,
    )
    _actionState.update { OrdersActionState(isSubmittingUrgent = true) }
    viewModelScope.launch {
      val result = repository.submitUrgentRequest(
        bottleQuantity = bottleQuantity.toLong(),
        formattedReason = formattedReason,
      )
      result.onSuccess { docId ->
        val shortCode = docId.take(8).uppercase()
        _actionState.update {
          OrdersActionState(
            isSubmittingUrgent = false,
            bannerMessage = "Urgent request #$shortCode submitted for review.",
            isError = false,
            lastCreatedUrgentCode = shortCode,
          )
        }
      }.onFailure { error ->
        _actionState.update {
          OrdersActionState(
            isSubmittingUrgent = false,
            bannerMessage = friendlyMessage(error, "Failed to submit urgent request."),
            isError = true,
          )
        }
      }
    }
  }

  fun clearBanner() {
    _actionState.update { it.copy(bannerMessage = null, isError = false) }
  }

  private fun mergeOrdersAndDeliveries(
    orders: List<OrderDoc>,
    deliveries: List<DeliveryDoc>,
  ): List<OrderListItem> {
    val deliveryByOrderId = deliveries
      .filter { !it.orderId.isNullOrBlank() }
      .associateBy { it.orderId!! }
    return orders
      .map { order ->
        OrderListItem.fromFirestore(
          order = order,
          linkedDelivery = deliveryByOrderId[order.id],
          fallbackAddress = "",
        )
      }
      .sortedByDescending { it.createdAtMillis }
  }

  private fun unwrapFirestoreError(error: Throwable?): FirebaseFirestoreException? =
    generateSequence(error) { it.cause }
      .filterIsInstance<FirebaseFirestoreException>()
      .firstOrNull()

  private fun friendlyMessage(error: Throwable?, fallback: String): String {
    val fsErr = unwrapFirestoreError(error)
    return when (fsErr?.code) {
      FirebaseFirestoreException.Code.PERMISSION_DENIED ->
        "This order can no longer be modified."
      FirebaseFirestoreException.Code.UNAVAILABLE ->
        "Unable to connect. Check your internet connection and try again."
      else -> error?.localizedMessage ?: fallback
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
      return OrdersViewModel(
        uid = uid,
        repository = FirestoreCustomerOrdersRepository(db, auth),
      ) as T
    }
  }
}
