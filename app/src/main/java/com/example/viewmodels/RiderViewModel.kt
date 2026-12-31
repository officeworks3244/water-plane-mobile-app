package com.example.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.firebase.AndroidRiderLocationController
import com.example.firebase.FirebaseProvider
import com.example.firebase.RiderLocationService
import com.example.firebase.RiderLocationState
import com.example.firebase.UnconfiguredRiderLocationService
import com.example.models.BottleExchangeSummary
import com.example.models.BottleExchangeTransactionDoc
import com.example.models.CashCollectionDoc
import com.example.models.CashCollectionType
import com.example.models.CustomerBottleBalanceView
import com.example.models.DeliveryDoc
import com.example.models.FailedDeliveryReason
import com.example.models.NotificationDoc
import com.example.models.OrderDoc
import com.example.models.RiderDashboardMetrics
import com.example.models.RiderDeliveryFilter
import com.example.models.RiderDeliveryItem
import com.example.models.RiderDeliveryStatus
import com.example.models.RiderDutyStatus
import com.example.models.RiderProfileDoc
import com.example.models.RiderStockSummary
import com.example.models.RiderTab
import com.example.models.UiState
import com.example.models.UrgentRequestDoc
import com.example.models.generateBottleTxReference
import com.example.models.generatePaymentReference
import com.example.repositories.FirestoreNotificationInboxRepository
import com.example.repositories.FirestoreRiderCashRepository
import com.example.repositories.FirestoreRiderLocationRepository
import com.example.repositories.FirestoreRiderOperationsRepository
import com.example.repositories.FirestoreRiderRepository
import com.example.repositories.NotificationInboxRepository
import com.example.repositories.RiderCashRepository
import com.example.repositories.RiderLocationRepository
import com.example.repositories.RiderOperationsRepository
import com.example.repositories.RiderRepository
import com.example.repositories.RiderRulesConstraintException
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

data class RiderActionState(
  val isUpdatingDuty: Boolean = false,
  val isUpdatingDelivery: Boolean = false,
  val isRecordingExchange: Boolean = false,
  val isRecordingCash: Boolean = false,
  val bannerMessage: String? = null,
  val isError: Boolean = false,
  val dutyStartTimeMillis: Long? = null,
  val dutyEndTimeMillis: Long? = null,
  val sessionLoadedBottles: Long = 0L,
  val completedDeliverySummary: com.example.components.DeliveryCompletionSummary? = null,
)

class RiderViewModel(
  private val uid: String,
  private val riderProfileRepo: RiderRepository,
  private val riderOpsRepo: RiderOperationsRepository,
  private val locationService: RiderLocationService = UnconfiguredRiderLocationService(),
  private val riderCashRepo: RiderCashRepository? = null,
  private val locationRepo: RiderLocationRepository? = null,
  private val notificationRepo: NotificationInboxRepository? = null,
) : ViewModel() {

  private val _selectedTab = MutableStateFlow(RiderTab.DASHBOARD)
  val selectedTab: StateFlow<RiderTab> = _selectedTab.asStateFlow()

  private val _deliveryFilter = MutableStateFlow(RiderDeliveryFilter.ALL)
  val deliveryFilter: StateFlow<RiderDeliveryFilter> = _deliveryFilter.asStateFlow()

  private val _selectedDeliveryId = MutableStateFlow<String?>(null)
  val selectedDeliveryId: StateFlow<String?> = _selectedDeliveryId.asStateFlow()

  private val _highlightedUrgentRequestId = MutableStateFlow<String?>(null)
  val highlightedUrgentRequestId: StateFlow<String?> = _highlightedUrgentRequestId.asStateFlow()

  private val _showNotificationsSheet = MutableStateFlow(false)
  val showNotificationsSheet: StateFlow<Boolean> = _showNotificationsSheet.asStateFlow()

  private val _actionState = MutableStateFlow(RiderActionState())
  val actionState: StateFlow<RiderActionState> = _actionState.asStateFlow()

  // Local deduplication guard against rapid double-taps in the same session.
  private val submittedTxRefs = mutableSetOf<String>()

  val locationState: StateFlow<RiderLocationState> = locationService.locationState

  val riderProfileState: StateFlow<UiState<RiderProfileDoc>> =
    riderProfileRepo.observeRiderProfile(uid)
      .map<RiderProfileDoc?, UiState<RiderProfileDoc>> { doc ->
        if (doc == null) UiState.Empty else UiState.Success(doc)
      }
      .catch { error ->
        val fsErr = unwrapFirestoreError(error)
        if (fsErr == null && error is CancellationException) throw error
        emit(UiState.Error(message = friendlyMessage(fsErr ?: error, "Unable to load rider profile.")))
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

  private val assignedDeliveriesFlow = riderOpsRepo.observeAssignedDeliveries(uid)
  private val assignedOrdersFlow = riderOpsRepo.observeAssignedOrders(uid)
    .catch { emit(emptyList()) }
  val exchangeTransactionsFlow: StateFlow<List<BottleExchangeTransactionDoc>> =
    riderOpsRepo.observeRiderExchangeTransactions(uid)
      .catch { emit(emptyList()) }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val cashCollectionsFlow: StateFlow<List<CashCollectionDoc>> =
    (riderCashRepo?.observeRiderCashCollections(uid) ?: kotlinx.coroutines.flow.flowOf(emptyList()))
      .catch { emit(emptyList()) }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val urgentRequestsState: StateFlow<UiState<List<UrgentRequestDoc>>> =
    riderOpsRepo.observeAssignedUrgentRequests(uid)
      .map<List<UrgentRequestDoc>, UiState<List<UrgentRequestDoc>>> { list ->
        if (list.isEmpty()) UiState.Empty else UiState.Success(list)
      }
      .catch { error ->
        val fsErr = unwrapFirestoreError(error)
        if (fsErr == null && error is CancellationException) throw error
        emit(UiState.Error(message = friendlyMessage(fsErr ?: error, "Unable to load urgent requests.")))
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

  val notificationsState: StateFlow<UiState<List<NotificationDoc>>> =
    (notificationRepo?.observeNotifications(uid) ?: kotlinx.coroutines.flow.flowOf(emptyList()))
      .map<List<NotificationDoc>, UiState<List<NotificationDoc>>> { list ->
        val sorted = list.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
        if (sorted.isEmpty()) UiState.Empty else UiState.Success(sorted)
      }
      .catch { error ->
        val fsErr = unwrapFirestoreError(error)
        if (fsErr == null && error is CancellationException) throw error
        emit(UiState.Error(message = friendlyMessage(fsErr ?: error, "Unable to load notifications.")))
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

  val unreadNotificationCount: StateFlow<Int> =
    notificationsState
      .map { state -> (state as? UiState.Success)?.data?.count { !it.readFlag } ?: 0 }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0)

  val deliveriesState: StateFlow<UiState<List<RiderDeliveryItem>>> =
    combine(
      assignedDeliveriesFlow,
      assignedOrdersFlow,
      riderProfileState,
    ) { deliveries, orders, profileUi ->
      val area = (profileUi as? UiState.Success)?.data?.assignedArea.orEmpty()
      mergeDeliveries(deliveries, orders, area)
    }
      .map<List<RiderDeliveryItem>, UiState<List<RiderDeliveryItem>>> { list ->
        if (list.isEmpty()) UiState.Empty else UiState.Success(list)
      }
      .catch { error ->
        val fsErr = unwrapFirestoreError(error)
        if (fsErr == null && error is CancellationException) throw error
        emit(UiState.Error(message = friendlyMessage(fsErr ?: error, "Unable to load assigned deliveries.")))
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

  val customerBottleBalances: StateFlow<Map<String, CustomerBottleBalanceView>> =
    combine(
      assignedDeliveriesFlow.catch { emit(emptyList()) },
      deliveriesState,
      exchangeTransactionsFlow,
    ) { rawDeliveries, mergedUi, txs ->
      val items = (mergedUi as? UiState.Success)?.data.orEmpty()
      val labelByCustomer = items.associate { it.customerId to it.customerLabel }
      rawDeliveries.map { it.customerId }.distinct().associateWith { custId ->
        CustomerBottleBalanceView.computeForCustomer(
          customerId = custId,
          customerLabel = labelByCustomer[custId] ?: "Customer",
          deliveries = rawDeliveries,
          transactions = txs,
        )
      }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyMap())

  val stockSummary: StateFlow<RiderStockSummary> =
    combine(
      deliveriesState,
      riderProfileState,
      exchangeTransactionsFlow,
      _actionState,
    ) { delState, profileUi, txs, action ->
      val items = (delState as? UiState.Success)?.data.orEmpty()
      val profileLoaded = (profileUi as? UiState.Success)?.data?.loadedFullBottles ?: 0L
      val effectiveLoaded = maxOf(profileLoaded, action.sessionLoadedBottles)
      RiderStockSummary.compute(items, dutyStartLoadedBottles = effectiveLoaded, transactions = txs)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), RiderStockSummary())

  val dashboardMetrics: StateFlow<RiderDashboardMetrics> =
    combine(deliveriesState, stockSummary) { state, stock ->
      val items = (state as? UiState.Success)?.data.orEmpty()
      RiderDashboardMetrics(
        totalAssignedOrders = items.size,
        pendingDeliveries = items.count { it.status == RiderDeliveryStatus.SCHEDULED },
        outForDeliveryCount = items.count { it.status == RiderDeliveryStatus.OUT_FOR_DELIVERY },
        completedDeliveries = items.count {
          it.status == RiderDeliveryStatus.DELIVERED || it.status == RiderDeliveryStatus.PARTIALLY_DELIVERED
        },
        failedDeliveries = items.count { it.status == RiderDeliveryStatus.FAILED },
        totalBottlesToDeliver = stock.fullBottlesLoaded,
        currentLoadedStock = stock.remainingFullBottles,
      )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), RiderDashboardMetrics())

  fun selectTab(tab: RiderTab) {
    _selectedTab.value = tab
  }

  fun selectFilter(filter: RiderDeliveryFilter) {
    _deliveryFilter.value = filter
  }

  fun selectDelivery(deliveryId: String) {
    _selectedDeliveryId.value = deliveryId
  }

  fun highlightUrgentRequest(requestId: String?) {
    _highlightedUrgentRequestId.value = requestId?.takeIf { it.isNotBlank() }
  }

  fun openNotifications() {
    _showNotificationsSheet.value = true
  }

  fun closeNotifications() {
    _showNotificationsSheet.value = false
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
    val ids = (notificationsState.value as? UiState.Success)?.data
      ?.filter { !it.readFlag && it.id.isNotBlank() }
      ?.map { it.id }
      .orEmpty()
    if (ids.isEmpty()) return
    viewModelScope.launch {
      repo.markAllAsRead(uid, ids)
    }
  }

  fun advanceUrgentRequestStatus(request: UrgentRequestDoc, nextStatus: String) {
    if (_actionState.value.isUpdatingDelivery) return
    _actionState.update { it.copy(isUpdatingDelivery = true, bannerMessage = null, isError = false) }
    viewModelScope.launch {
      val result = riderOpsRepo.updateAssignedUrgentRequestStatus(request.id, nextStatus)
      result.onSuccess {
        val statusLabel = if (nextStatus == "out_for_delivery") "Out for Delivery" else "Fulfilled"
        _actionState.update {
          it.copy(
            isUpdatingDelivery = false,
            bannerMessage = "Urgent request (${request.bottleQuantity} bottle(s)) marked $statusLabel.",
            isError = false,
          )
        }
      }.onFailure { err ->
        _actionState.update {
          it.copy(
            isUpdatingDelivery = false,
            bannerMessage = friendlyMessage(err, "Unable to update urgent request."),
            isError = true,
          )
        }
      }
    }
  }

  fun startDuty(loadedFullBottles: Long? = null) {
    updateDutyStatus(RiderDutyStatus.ON_DUTY, loadedFullBottles = loadedFullBottles)
  }

  fun endDuty() {
    updateDutyStatus(RiderDutyStatus.OFF_DUTY, loadedFullBottles = null)
  }

  private fun currentRiderDisplayName(): String {
    val profile = (riderProfileState.value as? UiState.Success)?.data
    return profile?.fullName?.takeIf { it.isNotBlank() } ?: profile?.email?.takeIf { it.isNotBlank() } ?: "Delivery Rider"
  }

  private fun currentRiderArea(): String? =
    (riderProfileState.value as? UiState.Success)?.data?.assignedArea?.takeIf { it.isNotBlank() }

  private fun updateDutyStatus(target: RiderDutyStatus, loadedFullBottles: Long?) {
    if (_actionState.value.isUpdatingDuty) return
    _actionState.update { it.copy(isUpdatingDuty = true, bannerMessage = null, isError = false) }
    viewModelScope.launch {
      val result = riderProfileRepo.updateOwnDutyStatus(target.wireValue, loadedFullBottles)
      result.onSuccess { persist ->
        val riderName = currentRiderDisplayName()
        val assignedArea = currentRiderArea()
        if (target == RiderDutyStatus.ON_DUTY) {
          locationService.startDutyTracking(
            riderId = uid,
            riderName = riderName,
            assignedArea = assignedArea,
          )
          // Persist honest status immediately if permission or GPS prevented tracking start.
          when (locationService.locationState.value) {
            is RiderLocationState.PermissionDenied -> locationRepo?.markLocationStatus(
              riderId = uid,
              riderName = riderName,
              dutyStatus = "on_duty",
              locationStatus = "permission_denied",
            )
            is RiderLocationState.GpsDisabled -> locationRepo?.markLocationStatus(
              riderId = uid,
              riderName = riderName,
              dutyStatus = "on_duty",
              locationStatus = "gps_disabled",
            )
            else -> Unit
          }
          val loadedMsg = if (loadedFullBottles != null && loadedFullBottles > 0L) {
            " Duty started with $loadedFullBottles bottles loaded."
          } else {
            ""
          }
          val gpsNote = when (locationService.locationState.value) {
            is RiderLocationState.PermissionDenied -> " Location permission denied — grant permission to share GPS."
            is RiderLocationState.GpsDisabled -> " Enable device GPS to share live location."
            else -> ""
          }
          _actionState.update {
            it.copy(
              isUpdatingDuty = false,
              dutyStartTimeMillis = persist.recordedAtMillis,
              sessionLoadedBottles = loadedFullBottles ?: it.sessionLoadedBottles,
              bannerMessage = (if (loadedMsg.isNotEmpty()) loadedMsg.trim() else "Duty started.") + gpsNote,
              isError = false,
            )
          }
        } else {
          locationService.stopDutyTracking()
          locationRepo?.markDutyStopped(
            riderId = uid,
            riderName = riderName,
            locationStatus = "stopped",
          )
          _actionState.update {
            it.copy(
              isUpdatingDuty = false,
              dutyEndTimeMillis = persist.recordedAtMillis,
              bannerMessage = "Duty ended. Location tracking stopped.",
              isError = false,
            )
          }
        }
      }.onFailure { error ->
        _actionState.update {
          it.copy(
            isUpdatingDuty = false,
            bannerMessage = friendlyMessage(error, "Could not update duty status."),
            isError = true,
          )
        }
      }
    }
  }

  /**
   * Allows the Rider UI to retry starting foreground GPS tracking after granting permission
   * or enabling device GPS while already on duty.
   */
  fun retryDutyLocationTracking() {
    val profile = (riderProfileState.value as? UiState.Success)?.data ?: return
    if (RiderDutyStatus.fromWire(profile.dutyStatus) != RiderDutyStatus.ON_DUTY) return
    val riderName = currentRiderDisplayName()
    val assignedArea = currentRiderArea()
    locationService.startDutyTracking(
      riderId = uid,
      riderName = riderName,
      assignedArea = assignedArea,
    )
    viewModelScope.launch {
      when (locationService.locationState.value) {
        is RiderLocationState.PermissionDenied -> locationRepo?.markLocationStatus(uid, riderName, "on_duty", "permission_denied")
        is RiderLocationState.GpsDisabled -> locationRepo?.markLocationStatus(uid, riderName, "on_duty", "gps_disabled")
        else -> Unit
      }
    }
  }

  fun markOutForDelivery(item: RiderDeliveryItem) {
    if (_actionState.value.isUpdatingDelivery) return
    _actionState.update { it.copy(isUpdatingDelivery = true, bannerMessage = null, isError = false) }
    viewModelScope.launch {
      val result = riderOpsRepo.updateDeliveryStatusAndCounts(
        deliveryId = item.deliveryId,
        orderId = item.orderId,
        requestedQuantity = item.requestedQuantity,
        deliveryWireStatus = "out_for_delivery",
        bottlesDelivered = item.bottlesDelivered,
        emptiesCollected = item.emptiesCollected,
        extraFullBottles = item.extraFullBottles,
      )
      result.onSuccess {
        _actionState.update {
          it.copy(
            isUpdatingDelivery = false,
            bannerMessage = "Delivery #${item.shortCode} marked Out for Delivery.",
            isError = false,
          )
        }
      }.onFailure { error ->
        _actionState.update {
          it.copy(
            isUpdatingDelivery = false,
            bannerMessage = friendlyMessage(error, "Failed to update delivery status."),
            isError = true,
          )
        }
      }
    }
  }

  fun completeDelivery(
    item: RiderDeliveryItem,
    actualFullDelivered: Long,
    emptiesCollected: Long,
    deliveryNote: String,
    isPartialMode: Boolean,
    photoReference: String?,
    onSuccess: (() -> Unit)? = null,
  ) {
    if (_actionState.value.isUpdatingDelivery) return
    if (actualFullDelivered < 0L || actualFullDelivered > 200L || emptiesCollected < 0L || emptiesCollected > 200L) {
      _actionState.update {
        it.copy(bannerMessage = "Quantities must be between 0 and 200.", isError = true)
      }
      return
    }
    if (actualFullDelivered == 0L) {
      _actionState.update {
        it.copy(
          bannerMessage = "Actual delivered quantity must be greater than 0. Use Mark Failed if no bottles were delivered.",
          isError = true,
        )
      }
      return
    }
    if (isPartialMode && item.requestedQuantity > 0L && actualFullDelivered >= item.requestedQuantity) {
      _actionState.update {
        it.copy(
          bannerMessage = "For Partial Delivery, actual quantity must be less than requested (${item.requestedQuantity}). Use Mark Delivered for full completion.",
          isError = true,
        )
      }
      return
    }

    val isPartialFinal = isPartialMode || (item.requestedQuantity > 0L && actualFullDelivered < item.requestedQuantity)
    val wireStatus = if (isPartialFinal) "partially_delivered" else "delivered"
    val exchange = BottleExchangeSummary.calculate(actualFullDelivered, emptiesCollected)
    _actionState.update { it.copy(isUpdatingDelivery = true, bannerMessage = null, isError = false) }
    viewModelScope.launch {
      val result = riderOpsRepo.updateDeliveryStatusAndCounts(
        deliveryId = item.deliveryId,
        orderId = item.orderId,
        requestedQuantity = item.requestedQuantity,
        deliveryWireStatus = wireStatus,
        bottlesDelivered = actualFullDelivered,
        emptiesCollected = emptiesCollected,
        extraFullBottles = exchange.extraFullBottlesGiven,
        deliveryNote = deliveryNote.ifBlank { null },
        deliveryPhotoUrl = photoReference?.ifBlank { null },
      )
      result.onSuccess { writeResult ->
        val statusLabel = if (isPartialFinal) "Partially Delivered" else "Delivered"
        // Also append an idempotent delivery_exchange transaction if rules allow.
        if (exchange.extraFullBottlesGiven > 0L || emptiesCollected > 0L) {
          val txRef = generateBottleTxReference("del", item.customerId, item.deliveryId, salt = item.updatedAtMillis.coerceAtLeast(1L))
          riderOpsRepo.recordBottleExchangeTransaction(
            referenceId = txRef,
            customerId = item.customerId,
            deliveryId = item.deliveryId,
            orderId = item.orderId,
            txType = "delivery_exchange",
            fullDelivered = actualFullDelivered,
            emptiesReturned = emptiesCollected,
            extraFullIssued = exchange.extraFullBottlesGiven,
            note = deliveryNote.ifBlank { null },
          )
        }
        val extraNote = when {
          exchange.extraFullBottlesGiven > 0L -> " Extra full bottles recorded: ${exchange.extraFullBottlesGiven}."
          exchange.previousEmptiesRecovered > 0L -> " Previous empties recovered: ${exchange.previousEmptiesRecovered}."
          else -> ""
        }
        val completionSummary = com.example.components.DeliveryCompletionSummary(
          deliveryShortCode = item.shortCode,
          customerLabel = item.customerLabel,
          bottlesDelivered = actualFullDelivered,
          emptiesCollected = emptiesCollected,
          completedAtLabel = com.example.models.formatTimeMillis(System.currentTimeMillis()),
          isPartial = isPartialFinal,
        )
        _actionState.update {
          it.copy(
            isUpdatingDelivery = false,
            bannerMessage = "Saved as $statusLabel ($actualFullDelivered full, $emptiesCollected empty).$extraNote",
            isError = false,
            completedDeliverySummary = completionSummary,
          )
        }
        onSuccess?.invoke()
      }.onFailure { error ->
        _actionState.update {
          it.copy(
            isUpdatingDelivery = false,
            bannerMessage = friendlyMessage(error, "Could not complete delivery."),
            isError = true,
          )
        }
      }
    }
  }

  fun markDeliveryFailed(
    item: RiderDeliveryItem,
    reason: FailedDeliveryReason,
    otherNote: String,
  ) {
    if (_actionState.value.isUpdatingDelivery) return
    _actionState.update { it.copy(isUpdatingDelivery = true, bannerMessage = null, isError = false) }
    viewModelScope.launch {
      val result = riderOpsRepo.updateDeliveryStatusAndCounts(
        deliveryId = item.deliveryId,
        orderId = item.orderId,
        requestedQuantity = item.requestedQuantity,
        deliveryWireStatus = "missed",
        bottlesDelivered = 0L,
        emptiesCollected = 0L,
        extraFullBottles = 0L,
        failedReason = reason.label,
        failedOtherNote = otherNote.trim().ifBlank { null },
      )
      result.onSuccess { writeResult ->
        val cleanNote = otherNote.trim()
        val detail = if (cleanNote.isNotBlank()) {
          "${reason.label} ($cleanNote)"
        } else {
          reason.label
        }
        _actionState.update {
          it.copy(
            isUpdatingDelivery = false,
            bannerMessage = "Marked Failed. Reason: $detail.",
            isError = false,
          )
        }
      }.onFailure { error ->
        _actionState.update {
          it.copy(
            isUpdatingDelivery = false,
            bannerMessage = friendlyMessage(error, "Could not mark delivery as failed."),
            isError = true,
          )
        }
      }
    }
  }

  fun recordExtraFullBottles(
    item: RiderDeliveryItem,
    quantity: Long,
    note: String,
    referenceId: String = generateBottleTxReference("ext", item.customerId, item.deliveryId),
  ) {
    submitExchangeTx(
      referenceId = referenceId,
      customerId = item.customerId,
      deliveryId = item.deliveryId,
      orderId = item.orderId,
      txType = "extra_full_issued",
      fullDelivered = quantity,
      emptiesReturned = 0L,
      extraFullIssued = quantity,
      note = note,
      successLabel = "Recorded $quantity extra full bottle(s) issued.",
    )
  }

  fun recordLaterEmptyBottleReturn(
    item: RiderDeliveryItem,
    emptiesReturned: Long,
    note: String,
    referenceId: String = generateBottleTxReference("ret", item.customerId, item.deliveryId),
  ) {
    submitExchangeTx(
      referenceId = referenceId,
      customerId = item.customerId,
      deliveryId = item.deliveryId,
      orderId = item.orderId,
      txType = "empty_return",
      fullDelivered = 0L,
      emptiesReturned = emptiesReturned,
      extraFullIssued = 0L,
      note = note,
      successLabel = "Recorded return of $emptiesReturned empty bottle(s).",
    )
  }

  private fun submitExchangeTx(
    referenceId: String,
    customerId: String,
    deliveryId: String?,
    orderId: String?,
    txType: String,
    fullDelivered: Long,
    emptiesReturned: Long,
    extraFullIssued: Long,
    note: String,
    successLabel: String,
  ) {
    if (_actionState.value.isRecordingExchange) return
    val qtyCheck = if (txType == "empty_return") emptiesReturned else extraFullIssued
    if (qtyCheck !in 1L..200L) {
      _actionState.update { it.copy(bannerMessage = "Quantity must be between 1 and 200.", isError = true) }
      return
    }
    if (!submittedTxRefs.add(referenceId)) {
      _actionState.update { it.copy(bannerMessage = "Duplicate transaction ignored.", isError = false) }
      return
    }
    _actionState.update { it.copy(isRecordingExchange = true, bannerMessage = null, isError = false) }
    viewModelScope.launch {
      val result = riderOpsRepo.recordBottleExchangeTransaction(
        referenceId = referenceId,
        customerId = customerId,
        deliveryId = deliveryId,
        orderId = orderId,
        txType = txType,
        fullDelivered = fullDelivered,
        emptiesReturned = emptiesReturned,
        extraFullIssued = extraFullIssued,
        note = note.ifBlank { null },
      )
      result.onSuccess { write ->
        val msg = if (write.duplicateSkipped) {
          "Transaction already recorded."
        } else {
          successLabel
        }
        _actionState.update {
          it.copy(isRecordingExchange = false, bannerMessage = msg, isError = false)
        }
      }.onFailure { error ->
        submittedTxRefs.remove(referenceId)
        _actionState.update {
          it.copy(
            isRecordingExchange = false,
            bannerMessage = friendlyMessage(error, "Unable to record bottle exchange transaction."),
            isError = true,
          )
        }
      }
    }
  }

  fun submitCashCollection(
    item: RiderDeliveryItem,
    collectionType: CashCollectionType,
    cashReceived: Boolean,
    amountReceived: Double,
    paymentDate: String,
    note: String,
    referenceId: String = generatePaymentReference("cash", item.deliveryId),
    paymentMethod: String = "cash",
    transactionRef: String? = null,
  ) {
    val repo = riderCashRepo ?: return
    if (_actionState.value.isRecordingCash) return
    if (cashReceived && (amountReceived <= 0.0 || amountReceived > 1_000_000.0)) {
      _actionState.update { it.copy(bannerMessage = "Enter a valid amount received in PKR.", isError = true) }
      return
    }
    if (!submittedTxRefs.add(referenceId)) {
      _actionState.update { it.copy(bannerMessage = "Duplicate payment collection ignored.", isError = false) }
      return
    }
    val safeMethod = when (paymentMethod.trim().lowercase()) {
      "easypaisa" -> "easypaisa"
      "jazzcash" -> "jazzcash"
      else -> "cash"
    }
    val isDigital = safeMethod != "cash"
    _actionState.update { it.copy(isRecordingCash = true, bannerMessage = null, isError = false) }
    viewModelScope.launch {
      val result = repo.submitCashCollection(
        referenceId = referenceId,
        customerId = item.customerId,
        customerDisplayName = item.customerLabel,
        deliveryId = item.deliveryId,
        collectionType = collectionType,
        cashReceivedFlag = cashReceived,
        amountReceived = if (cashReceived) amountReceived else 0.0,
        paymentDate = paymentDate,
        note = note.ifBlank { null },
        paymentMethod = safeMethod,
        transactionRef = transactionRef?.takeIf { it.isNotBlank() },
      )
      result.onSuccess { res ->
        val msg = when {
          res.duplicateSkipped -> "Payment collection already recorded."
          !cashReceived -> "Recorded: no payment received for ${collectionType.label}."
          isDigital -> "Submitted ${safeMethod.replaceFirstChar { it.uppercase() }} payment for Admin verification."
          else -> "Recorded ${collectionType.label} cash collection."
        }
        _actionState.update { it.copy(isRecordingCash = false, bannerMessage = msg, isError = false) }
      }.onFailure { err ->
        submittedTxRefs.remove(referenceId)
        _actionState.update {
          it.copy(
            isRecordingCash = false,
            bannerMessage = friendlyMessage(err, "Unable to record payment collection."),
            isError = true,
          )
        }
      }
    }
  }

  fun clearBanner() {
    _actionState.update { it.copy(bannerMessage = null, isError = false) }
  }

  fun consumeCompletedDeliverySummary() {
    _actionState.update { it.copy(completedDeliverySummary = null) }
  }

  override fun onCleared() {
    // Do NOT stop RiderLocationForegroundService here: active-duty tracking must survive
    // configuration changes, navigation, and backgrounding until explicit End Duty or Sign Out.
    super.onCleared()
  }

  private fun mergeDeliveries(
    deliveries: List<DeliveryDoc>,
    orders: List<OrderDoc>,
    riderAssignedArea: String,
  ): List<RiderDeliveryItem> {
    val ordersById = orders.associateBy { it.id }
    return deliveries
      .map { del ->
        RiderDeliveryItem.fromFirestore(
          delivery = del,
          linkedOrder = del.orderId?.let { ordersById[it] },
          riderAssignedArea = riderAssignedArea,
        )
      }
      .sortedByDescending { it.updatedAtMillis }
  }

  private fun unwrapFirestoreError(error: Throwable?): FirebaseFirestoreException? =
    generateSequence(error) { it.cause }
      .filterIsInstance<FirebaseFirestoreException>()
      .firstOrNull()

  private fun friendlyMessage(error: Throwable?, fallback: String): String {
    if (error is RiderRulesConstraintException) return error.message ?: fallback
    val fsErr = unwrapFirestoreError(error)
    return when (fsErr?.code) {
      FirebaseFirestoreException.Code.PERMISSION_DENIED ->
        "Action not permitted. Riders can only update their own duty status and assigned deliveries."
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
      return RiderViewModel(
        uid = uid,
        riderProfileRepo = FirestoreRiderRepository(db, auth),
        riderOpsRepo = FirestoreRiderOperationsRepository(db, auth),
        locationService = AndroidRiderLocationController(appContext.applicationContext),
        riderCashRepo = FirestoreRiderCashRepository(db, auth),
        locationRepo = FirestoreRiderLocationRepository(db, auth),
        notificationRepo = FirestoreNotificationInboxRepository(db, auth),
      ) as T
    }
  }
}
