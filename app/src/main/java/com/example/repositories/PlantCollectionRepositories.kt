package com.example.repositories

import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.models.BottleBalanceDoc
import com.example.models.BranchDoc
import com.example.models.ComplaintDoc
import com.example.models.DailyStockRecordDoc
import com.example.models.DeliveryDoc
import com.example.models.FirestoreCollections
import com.example.models.LedgerEntryDoc
import com.example.models.MonthlyBillDoc
import com.example.models.NotificationDoc
import com.example.models.OrderDoc
import com.example.models.PaymentDoc
import com.example.models.UrgentRequestDoc
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/**
 * Repository interfaces & query-aligned foundations for the remaining Water Plant collections.
 * Full operational workflows will be built in subsequent phases.
 */
interface OrdersRepository {
  fun observeCustomerOrders(customerId: String): Flow<List<OrderDoc>>
  suspend fun submitOrder(bottleQuantity: Long, timeSlot: String, notes: String?): Result<Unit>
}

interface DeliveriesRepository {
  fun observeCustomerDeliveries(customerId: String): Flow<List<DeliveryDoc>>
  fun observeRiderDeliveries(riderId: String): Flow<List<DeliveryDoc>>
}

interface PaymentsRepository {
  fun observeCustomerPayments(customerId: String): Flow<List<PaymentDoc>>
}

interface BottleBalancesRepository {
  fun observeBottleBalance(customerId: String): Flow<BottleBalanceDoc?>
}

interface ComplaintsRepository {
  fun observeCustomerComplaints(customerId: String): Flow<List<ComplaintDoc>>
  suspend fun submitComplaint(category: String, message: String): Result<Unit>
  suspend fun submitComplaintDetailed(
    category: String,
    message: String,
    waterQuality: String? = null,
    bottleCondition: String? = null,
    photoUrl: String? = null,
  ): Result<Unit> = submitComplaint(category, message)
}

interface UrgentRequestsRepository {
  fun observeCustomerRequests(customerId: String): Flow<List<UrgentRequestDoc>>
}

interface NotificationsRepository {
  fun observeUserNotifications(userId: String): Flow<List<NotificationDoc>>
}

interface PlantAdminRepository {
  fun observeBranches(): Flow<List<BranchDoc>>
  fun observeDailyStockRecords(branchId: String): Flow<List<DailyStockRecordDoc>>
  fun observeCustomerMonthlyBills(customerId: String): Flow<List<MonthlyBillDoc>>
  fun observeCustomerLedgerEntries(customerId: String): Flow<List<LedgerEntryDoc>>
}

class FirestorePlantOperationsRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth,
) : OrdersRepository, DeliveriesRepository, PaymentsRepository, BottleBalancesRepository,
  ComplaintsRepository, UrgentRequestsRepository, NotificationsRepository, PlantAdminRepository {

  private fun requireUserId(): String =
    auth.currentUser?.uid
      ?: throw IllegalStateException("Authentication required for Firestore operation.")

  override fun observeCustomerOrders(customerId: String): Flow<List<OrderDoc>> =
    db.collection(FirestoreCollections.ORDERS)
      .whereEqualTo("customerId", customerId)
      .snapshots()
      .map { it.toObjects(OrderDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

  override suspend fun submitOrder(bottleQuantity: Long, timeSlot: String, notes: String?): Result<Unit> =
    try {
      val uid = requireUserId()
      val payload = mapOf(
        "customerId" to uid,
        "bottleQuantity" to bottleQuantity.coerceIn(1L, 200L),
        "timeSlot" to timeSlot.trim().take(60),
        "notes" to notes?.trim()?.take(300)?.ifBlank { null },
        "status" to "pending",
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
      ).filterValues { it != null }
      db.collection(FirestoreCollections.ORDERS).document().set(payload).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, FirestoreCollections.ORDERS)
      Result.failure(e)
    }

  override fun observeCustomerDeliveries(customerId: String): Flow<List<DeliveryDoc>> =
    db.collection(FirestoreCollections.DELIVERIES)
      .whereEqualTo("customerId", customerId)
      .snapshots()
      .map { it.toObjects(DeliveryDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

  override fun observeRiderDeliveries(riderId: String): Flow<List<DeliveryDoc>> =
    db.collection(FirestoreCollections.DELIVERIES)
      .whereEqualTo("riderId", riderId)
      .snapshots()
      .map { it.toObjects(DeliveryDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

  override fun observeCustomerPayments(customerId: String): Flow<List<PaymentDoc>> =
    db.collection(FirestoreCollections.PAYMENTS)
      .whereEqualTo("customerId", customerId)
      .snapshots()
      .map { it.toObjects(PaymentDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

  override fun observeBottleBalance(customerId: String): Flow<BottleBalanceDoc?> =
    db.collection(FirestoreCollections.BOTTLE_BALANCES).document(customerId)
      .snapshots()
      .map { it.toObject(BottleBalanceDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

  override fun observeCustomerComplaints(customerId: String): Flow<List<ComplaintDoc>> =
    db.collection(FirestoreCollections.COMPLAINTS)
      .whereEqualTo("customerId", customerId)
      .snapshots()
      .map { it.toObjects(ComplaintDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

  override suspend fun submitComplaint(category: String, message: String): Result<Unit> =
    submitComplaintDetailed(category, message, null, null, null)

  override suspend fun submitComplaintDetailed(
    category: String,
    message: String,
    waterQuality: String?,
    bottleCondition: String?,
    photoUrl: String?,
  ): Result<Unit> =
    try {
      val uid = requireUserId()
      val cleanCategory = category.trim().take(60)
      val cleanMessage = message.trim().take(1000)
      require(cleanCategory.isNotEmpty() && cleanMessage.isNotEmpty()) {
        "Category and complaint message are required."
      }
      val payload = mutableMapOf<String, Any>(
        "customerId" to uid,
        "category" to cleanCategory,
        "message" to cleanMessage,
        "status" to "open",
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      waterQuality?.trim()?.take(40)?.ifBlank { null }?.let { payload["waterQuality"] = it }
      bottleCondition?.trim()?.take(40)?.ifBlank { null }?.let { payload["bottleCondition"] = it }
      photoUrl?.trim()?.take(1000)?.ifBlank { null }?.let { payload["photoUrl"] = it }
      db.collection(FirestoreCollections.COMPLAINTS).document().set(payload).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, FirestoreCollections.COMPLAINTS)
      Result.failure(e)
    }

  override fun observeCustomerRequests(customerId: String): Flow<List<UrgentRequestDoc>> =
    db.collection(FirestoreCollections.URGENT_REQUESTS)
      .whereEqualTo("customerId", customerId)
      .snapshots()
      .map { it.toObjects(UrgentRequestDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

  override fun observeUserNotifications(userId: String): Flow<List<NotificationDoc>> =
    db.collection(FirestoreCollections.NOTIFICATIONS)
      .whereEqualTo("userId", userId)
      .snapshots()
      .map { it.toObjects(NotificationDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

  override fun observeBranches(): Flow<List<BranchDoc>> =
    db.collection(FirestoreCollections.BRANCHES)
      .snapshots()
      .map { it.toObjects(BranchDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

  override fun observeDailyStockRecords(branchId: String): Flow<List<DailyStockRecordDoc>> =
    db.collection(FirestoreCollections.DAILY_STOCK_RECORDS)
      .whereEqualTo("branchId", branchId)
      .snapshots()
      .map { it.toObjects(DailyStockRecordDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

  override fun observeCustomerMonthlyBills(customerId: String): Flow<List<MonthlyBillDoc>> =
    db.collection(FirestoreCollections.MONTHLY_BILLS)
      .whereEqualTo("customerId", customerId)
      .snapshots()
      .map { it.toObjects(MonthlyBillDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

  override fun observeCustomerLedgerEntries(customerId: String): Flow<List<LedgerEntryDoc>> =
    db.collection(FirestoreCollections.LEDGER_ENTRIES)
      .whereEqualTo("customerId", customerId)
      .snapshots()
      .map { it.toObjects(LedgerEntryDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
}
