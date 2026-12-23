package com.example.repositories

import android.content.Context
import com.example.firebase.FirebaseProvider
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.models.AuditLogDoc
import com.example.models.BottleBalanceDoc
import com.example.models.ComplaintDoc
import com.example.models.CreatedRiderCredentialHandoff
import com.example.models.CustomerProfileDoc
import com.example.models.CustomerRiderAssignmentDoc
import com.example.models.DailyStockRecordDoc
import com.example.models.DeliveryDoc
import com.example.models.FirestoreCollections
import com.example.models.LedgerEntryDoc
import com.example.models.OrderDoc
import com.example.models.PaymentDoc
import com.example.models.RiderDutyRecordDoc
import com.example.models.RiderLocationDoc
import com.example.models.RiderProfileDoc
import com.example.models.UrgentRequestDoc
import com.example.models.formatDateOnly
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

interface OwnerOperationsRepository {
  fun observeRiders(): Flow<List<RiderProfileDoc>>
  fun observeOrders(): Flow<List<OrderDoc>>
  fun observePayments(): Flow<List<PaymentDoc>>
  fun observeBottleBalances(): Flow<List<BottleBalanceDoc>>
  fun observeComplaints(): Flow<List<ComplaintDoc>>
  fun observeUrgentRequests(): Flow<List<UrgentRequestDoc>>
  fun observeDailyStockRecords(): Flow<List<DailyStockRecordDoc>>
  fun observeLedgerEntries(): Flow<List<LedgerEntryDoc>>
  fun observeRiderDutyRecords(): Flow<List<RiderDutyRecordDoc>>
  fun observeRiderLocations(): Flow<List<RiderLocationDoc>>
  fun observeAssignments(): Flow<List<CustomerRiderAssignmentDoc>>
  fun observeAuditLogs(): Flow<List<AuditLogDoc>>

  suspend fun createRiderAccount(
    fullName: String,
    email: String,
    temporaryPassword: String,
    phone: String?,
    assignedArea: String,
    existingRiderEmails: Set<String>,
  ): Result<CreatedRiderCredentialHandoff>

  suspend fun updateRiderProfile(
    uid: String,
    fullName: String,
    phone: String?,
    assignedArea: String,
  ): Result<Unit>

  suspend fun updateRiderStatus(uid: String, newStatus: String): Result<Unit>
  suspend fun recordRiderLoadedStock(riderId: String, loadedFullBottles: Long, fullReturned: Long? = null): Result<Unit>
  suspend fun sendRiderPasswordReset(email: String): Result<Unit>

  suspend fun saveCustomer(customer: CustomerProfileDoc, isNew: Boolean): Result<Unit>
  suspend fun updateCustomerStatus(uid: String, newStatus: String): Result<Unit>
  suspend fun assignCustomerToRider(
    customer: CustomerProfileDoc,
    rider: RiderProfileDoc,
  ): Result<Unit>

  suspend fun assignOrderToRider(order: OrderDoc, rider: RiderProfileDoc): Result<Unit>
  suspend fun updateOrderStatus(orderId: String, status: String, notes: String? = null): Result<Unit>

  suspend fun assignUrgentRequestToRider(request: UrgentRequestDoc, rider: RiderProfileDoc): Result<Unit>
  suspend fun updateUrgentRequestStatus(requestId: String, status: String): Result<Unit>

  suspend fun resolveComplaint(complaintId: String, status: String, resolutionNote: String): Result<Unit>

  suspend fun recordDailyPlantStock(
    recordDate: String,
    filledBottles: Long,
    emptyBottles: Long,
    damagedBottles: Long,
  ): Result<Unit>
}

class FirestoreOwnerOperationsRepository(
  private val context: Context,
  private val db: FirebaseFirestore = FirebaseProvider.firestore(context),
  private val auth: FirebaseAuth = FirebaseProvider.auth(),
  private val onStreamLoaded: (String) -> Unit = {},
  private val onStreamError: (String, Throwable) -> Unit = { _, _ -> },
) : OwnerOperationsRepository {

  private fun requireActorUid(): String =
    auth.currentUser?.uid ?: throw IllegalStateException("Owner/Admin authentication required.")

  private inline fun <reified T : Any> safeListFlow(collection: String): Flow<List<T>> = flow {
    emitAll(
      db.collection(collection)
        .snapshots()
        .map { snapshot ->
          val items = snapshot.toObjects(T::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          onStreamLoaded(collection)
          items
        }
        .catch { e ->
          val fsErr = generateSequence(e) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
          if (fsErr == null && e is CancellationException) throw e
          val reported = fsErr ?: e
          handleFirestoreError(reported, OperationType.LIST, collection)
          onStreamError(collection, reported)
          emit(emptyList())
        },
    )
  }

  override fun observeRiders(): Flow<List<RiderProfileDoc>> = safeListFlow(FirestoreCollections.RIDERS)
  override fun observeOrders(): Flow<List<OrderDoc>> = safeListFlow(FirestoreCollections.ORDERS)
  override fun observePayments(): Flow<List<PaymentDoc>> = safeListFlow(FirestoreCollections.PAYMENTS)
  override fun observeBottleBalances(): Flow<List<BottleBalanceDoc>> = safeListFlow(FirestoreCollections.BOTTLE_BALANCES)
  override fun observeComplaints(): Flow<List<ComplaintDoc>> = safeListFlow(FirestoreCollections.COMPLAINTS)
  override fun observeUrgentRequests(): Flow<List<UrgentRequestDoc>> = safeListFlow(FirestoreCollections.URGENT_REQUESTS)
  override fun observeDailyStockRecords(): Flow<List<DailyStockRecordDoc>> = safeListFlow(FirestoreCollections.DAILY_STOCK_RECORDS)
  override fun observeLedgerEntries(): Flow<List<LedgerEntryDoc>> = safeListFlow(FirestoreCollections.LEDGER_ENTRIES)
  override fun observeRiderDutyRecords(): Flow<List<RiderDutyRecordDoc>> = safeListFlow(FirestoreCollections.RIDER_DUTY_RECORDS)
  override fun observeRiderLocations(): Flow<List<RiderLocationDoc>> = safeListFlow(FirestoreCollections.RIDER_LOCATIONS)
  override fun observeAssignments(): Flow<List<CustomerRiderAssignmentDoc>> = safeListFlow(FirestoreCollections.CUSTOMER_RIDER_ASSIGNMENTS)
  override fun observeAuditLogs(): Flow<List<AuditLogDoc>> = safeListFlow(FirestoreCollections.AUDIT_LOGS)

  private suspend fun writeAuditLog(
    actorUid: String,
    action: String,
    targetCollection: String,
    targetId: String,
    summary: String,
  ) {
    runCatching {
      db.collection(FirestoreCollections.AUDIT_LOGS).add(
        mapOf(
          "actorUid" to actorUid,
          "actorRole" to "owner_or_admin",
          "action" to action,
          "targetCollection" to targetCollection,
          "targetId" to targetId,
          "summary" to summary.take(240),
          "createdAt" to FieldValue.serverTimestamp(),
        ),
      ).await()
    }
  }

  /**
   * Provisions a Rider Firebase Auth account using an isolated secondary FirebaseApp
   * so the active Admin session is never interrupted or replaced.
   *
   * SECURITY: Plaintext passwords are NEVER written to Firestore, logs, or preferences.
   */
  override suspend fun createRiderAccount(
    fullName: String,
    email: String,
    temporaryPassword: String,
    phone: String?,
    assignedArea: String,
    existingRiderEmails: Set<String>,
  ): Result<CreatedRiderCredentialHandoff> {
    var secondaryApp: FirebaseApp? = null
    return try {
      val actorUid = requireActorUid()
      val cleanName = fullName.trim()
      val cleanEmail = email.trim().lowercase()
      val cleanArea = assignedArea.trim()
      require(cleanName.length in 2..100) { "Enter a valid rider full name." }
      require(cleanEmail.contains("@") && cleanEmail.contains(".")) { "Enter a valid rider email address." }
      require(temporaryPassword.length >= 6) { "Temporary password must be at least 6 characters." }
      if (existingRiderEmails.any { it.trim().lowercase() == cleanEmail }) {
        return Result.failure(IllegalArgumentException("A rider account with email $cleanEmail already exists."))
      }

      val options = FirebaseApp.getInstance().options
      val secondaryName = "secondary_rider_creator_${System.currentTimeMillis()}"
      secondaryApp = try {
        FirebaseApp.initializeApp(context, options, secondaryName)
      } catch (_: Exception) {
        FirebaseApp.getInstance(secondaryName)
      }
      val secondaryAuth = FirebaseAuth.getInstance(secondaryApp)

      val authResult = secondaryAuth.createUserWithEmailAndPassword(cleanEmail, temporaryPassword).await()
      val uid = authResult.user?.uid ?: throw IllegalStateException("Failed to obtain UID for new rider.")
      secondaryAuth.signOut()

      val batch = db.batch()
      batch.set(
        db.collection(FirestoreCollections.USERS).document(uid),
        mapOf(
          "uid" to uid,
          "fullName" to cleanName,
          "email" to cleanEmail,
          "role" to "rider",
          "accountStatus" to "active",
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
      batch.set(
        db.collection(FirestoreCollections.RIDERS).document(uid),
        mapOf(
          "uid" to uid,
          "fullName" to cleanName,
          "email" to cleanEmail,
          "phone" to phone?.trim()?.take(32)?.ifBlank { null },
          "assignedArea" to cleanArea.take(100),
          "accountStatus" to "active",
          "dutyStatus" to "off_duty",
          "loadedFullBottles" to 0L,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null },
      )
      batch.commit().await()

      writeAuditLog(
        actorUid = actorUid,
        action = "create_rider",
        targetCollection = FirestoreCollections.RIDERS,
        targetId = uid,
        summary = "Created rider account $cleanEmail ($cleanName)",
      )

      Result.success(
        CreatedRiderCredentialHandoff(
          uid = uid,
          fullName = cleanName,
          email = cleanEmail,
          temporaryPassword = temporaryPassword,
          provisionedViaBackend = false,
        ),
      )
    } catch (e: FirebaseAuthUserCollisionException) {
      Result.failure(IllegalArgumentException("This email is already registered in Firebase Authentication."))
    } catch (e: Exception) {
      if (e is CancellationException) throw e
      handleFirestoreError(e, OperationType.CREATE, FirestoreCollections.RIDERS)
      Result.failure(e)
    } finally {
      runCatching { secondaryApp?.delete() }
    }
  }

  override suspend fun updateRiderProfile(
    uid: String,
    fullName: String,
    phone: String?,
    assignedArea: String,
  ): Result<Unit> = try {
    val actorUid = requireActorUid()
    require(uid.isNotBlank() && fullName.isNotBlank()) { "Rider UID and name are required." }
    db.collection(FirestoreCollections.RIDERS).document(uid).update(
      mapOf(
        "fullName" to fullName.trim().take(100),
        "phone" to phone?.trim()?.take(32)?.ifBlank { null },
        "assignedArea" to assignedArea.trim().take(100),
        "updatedAt" to FieldValue.serverTimestamp(),
      ),
    ).await()
    db.collection(FirestoreCollections.USERS).document(uid).update(
      mapOf(
        "fullName" to fullName.trim().take(100),
        "updatedAt" to FieldValue.serverTimestamp(),
      ),
    ).await()
    writeAuditLog(actorUid, "update_rider", FirestoreCollections.RIDERS, uid, "Updated rider profile $fullName")
    Result.success(Unit)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleFirestoreError(e, OperationType.UPDATE, "${FirestoreCollections.RIDERS}/$uid")
    Result.failure(e)
  }

  override suspend fun updateRiderStatus(uid: String, newStatus: String): Result<Unit> = try {
    val actorUid = requireActorUid()
    val allowed = if (newStatus.equals("active", ignoreCase = true)) "active" else "inactive"
    db.collection(FirestoreCollections.RIDERS).document(uid).update(
      mapOf("accountStatus" to allowed, "updatedAt" to FieldValue.serverTimestamp()),
    ).await()
    db.collection(FirestoreCollections.USERS).document(uid).update(
      mapOf("accountStatus" to allowed, "updatedAt" to FieldValue.serverTimestamp()),
    ).await()
    writeAuditLog(actorUid, "update_rider_status", FirestoreCollections.RIDERS, uid, "Set rider status to $allowed")
    Result.success(Unit)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleFirestoreError(e, OperationType.UPDATE, "${FirestoreCollections.RIDERS}/$uid")
    Result.failure(e)
  }

  override suspend fun recordRiderLoadedStock(
    riderId: String,
    loadedFullBottles: Long,
    fullReturned: Long?,
  ): Result<Unit> = try {
    val actorUid = requireActorUid()
    require(riderId.isNotBlank() && loadedFullBottles in 0L..1000L) {
      "Enter loaded full bottles between 0 and 1,000."
    }
    val today = formatDateOnly(System.currentTimeMillis())
    val dutyDocId = "${riderId}_$today"
    val updates = mutableMapOf<String, Any>(
      "riderId" to riderId,
      "dutyDate" to today,
      "loadedFullBottles" to loadedFullBottles,
      "updatedAt" to FieldValue.serverTimestamp(),
    )
    if (fullReturned != null && fullReturned >= 0L) {
      updates["fullReturned"] = fullReturned
    }
    db.collection(FirestoreCollections.RIDERS).document(riderId).update(
      mapOf(
        "loadedFullBottles" to loadedFullBottles,
        "updatedAt" to FieldValue.serverTimestamp(),
      ),
    ).await()
    db.collection(FirestoreCollections.RIDER_DUTY_RECORDS).document(dutyDocId)
      .set(updates, SetOptions.merge()).await()
    writeAuditLog(actorUid, "record_rider_stock", FirestoreCollections.RIDER_DUTY_RECORDS, dutyDocId, "Loaded $loadedFullBottles full bottles")
    Result.success(Unit)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleFirestoreError(e, OperationType.WRITE, "${FirestoreCollections.RIDERS}/$riderId")
    Result.failure(e)
  }

  override suspend fun sendRiderPasswordReset(email: String): Result<Unit> = try {
    requireActorUid()
    auth.sendPasswordResetEmail(email.trim()).await()
    Result.success(Unit)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    Result.failure(e)
  }

  override suspend fun saveCustomer(customer: CustomerProfileDoc, isNew: Boolean): Result<Unit> = try {
    val actorUid = requireActorUid()
    require(customer.fullName.isNotBlank() && customer.email.isNotBlank()) {
      "Customer name and email are required."
    }
    val docId = customer.uid.ifBlank {
      db.collection(FirestoreCollections.CUSTOMERS).document().id
    }
    val payload = mutableMapOf<String, Any?>(
      "uid" to docId,
      "fullName" to customer.fullName.trim().take(100),
      "email" to customer.email.trim().lowercase().take(160),
      "phone" to customer.phone?.trim()?.take(32)?.ifBlank { null },
      "address" to customer.address?.trim()?.take(240)?.ifBlank { null },
      "area" to customer.area?.trim()?.take(80)?.ifBlank { null },
      "landmark" to customer.landmark?.trim()?.take(100)?.ifBlank { null },
      "assignedRiderId" to customer.assignedRiderId?.takeIf { it.isNotBlank() },
      "dailyBottleQuantity" to customer.dailyBottleQuantity.coerceIn(0L, 200L),
      "preferredTimeSlot" to (customer.preferredTimeSlot?.ifBlank { "Morning" } ?: "Morning"),
      "paymentPlan" to if (customer.paymentPlan.equals("daily", true)) "daily" else "monthly",
      "bottleRate" to customer.bottleRate.coerceIn(0.0, 10_000.0),
      "accountStatus" to if (customer.accountStatus in listOf("active", "pending", "suspended")) customer.accountStatus else "active",
      "updatedAt" to FieldValue.serverTimestamp(),
    )
    if (isNew) {
      payload["createdAt"] = FieldValue.serverTimestamp()
      db.collection(FirestoreCollections.CUSTOMERS).document(docId)
        .set(payload.filterValues { it != null }).await()
    } else {
      db.collection(FirestoreCollections.CUSTOMERS).document(docId)
        .set(payload.filterValues { it != null }, SetOptions.merge()).await()
    }
    writeAuditLog(
      actorUid,
      if (isNew) "create_customer" else "update_customer",
      FirestoreCollections.CUSTOMERS,
      docId,
      "${if (isNew) "Added" else "Updated"} customer ${customer.fullName}",
    )
    Result.success(Unit)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, FirestoreCollections.CUSTOMERS)
    Result.failure(e)
  }

  override suspend fun updateCustomerStatus(uid: String, newStatus: String): Result<Unit> = try {
    val actorUid = requireActorUid()
    val cleanStatus = if (newStatus.equals("active", true)) "active" else "suspended"
    db.collection(FirestoreCollections.CUSTOMERS).document(uid).update(
      mapOf("accountStatus" to cleanStatus, "updatedAt" to FieldValue.serverTimestamp()),
    ).await()
    writeAuditLog(actorUid, "update_customer_status", FirestoreCollections.CUSTOMERS, uid, "Status set to $cleanStatus")
    Result.success(Unit)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleFirestoreError(e, OperationType.UPDATE, "${FirestoreCollections.CUSTOMERS}/$uid")
    Result.failure(e)
  }

  override suspend fun assignCustomerToRider(
    customer: CustomerProfileDoc,
    rider: RiderProfileDoc,
  ): Result<Unit> = try {
    val actorUid = requireActorUid()
    val assignId = "${customer.uid}_${rider.uid}"
    db.collection(FirestoreCollections.CUSTOMERS).document(customer.uid).update(
      mapOf("assignedRiderId" to rider.uid, "updatedAt" to FieldValue.serverTimestamp()),
    ).await()
    db.collection(FirestoreCollections.CUSTOMER_RIDER_ASSIGNMENTS).document(assignId).set(
      mapOf(
        "customerId" to customer.uid,
        "customerName" to customer.fullName.ifBlank { customer.email },
        "customerArea" to customer.area.orEmpty(),
        "riderId" to rider.uid,
        "riderName" to rider.fullName.ifBlank { rider.email },
        "assignedBy" to actorUid,
        "activeFlag" to true,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
      ),
      SetOptions.merge(),
    ).await()
    writeAuditLog(actorUid, "assign_customer_rider", FirestoreCollections.CUSTOMER_RIDER_ASSIGNMENTS, assignId, "Assigned ${customer.fullName} to ${rider.fullName}")
    Result.success(Unit)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleFirestoreError(e, OperationType.WRITE, FirestoreCollections.CUSTOMER_RIDER_ASSIGNMENTS)
    Result.failure(e)
  }

  override suspend fun assignOrderToRider(order: OrderDoc, rider: RiderProfileDoc): Result<Unit> = try {
    val actorUid = requireActorUid()
    val orderRef = db.collection(FirestoreCollections.ORDERS).document(order.id)
    // Deterministic delivery ID per order protects against duplicate delivery docs
    val deliveryRef = db.collection(FirestoreCollections.DELIVERIES).document("del_${order.id}")
    db.runTransaction { tx ->
      val ordSnap = tx.get(orderRef)
      val currentStatus = ordSnap.getString("status").orEmpty()
      if (currentStatus == "delivered" || currentStatus == "cancelled") {
        throw IllegalStateException("Order is already $currentStatus and cannot be reassigned.")
      }
      tx.update(
        orderRef,
        mapOf(
          "riderId" to rider.uid,
          "status" to "assigned",
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
      if (!tx.get(deliveryRef).exists()) {
        // Strictly sanitized snapshot: NO phone, email, bottleRate, or financial balance
        tx.set(
          deliveryRef,
          mapOf(
            "customerId" to order.customerId,
            "riderId" to rider.uid,
            "orderId" to order.id,
            "requestedQuantity" to order.bottleQuantity,
            "bottlesDelivered" to 0L,
            "emptiesCollected" to 0L,
            "extraFullBottles" to 0L,
            "timeSlot" to order.timeSlot,
            "customerDisplayName" to order.customerDisplayName.orEmpty(),
            "deliveryAddress" to order.deliveryAddress.orEmpty(),
            "deliveryArea" to order.deliveryArea.orEmpty(),
            "deliveryLandmark" to order.deliveryLandmark.orEmpty(),
            "deliveryDate" to (order.deliveryDate ?: formatDateOnly(System.currentTimeMillis())),
            "status" to "scheduled",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
      } else {
        tx.update(
          deliveryRef,
          mapOf("riderId" to rider.uid, "updatedAt" to FieldValue.serverTimestamp()),
        )
      }
    }.await()
    writeAuditLog(actorUid, "assign_order", FirestoreCollections.ORDERS, order.id, "Assigned order ${order.id} to ${rider.fullName}")
    Result.success(Unit)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleFirestoreError(e, OperationType.WRITE, "${FirestoreCollections.ORDERS}/${order.id}")
    Result.failure(e)
  }

  override suspend fun updateOrderStatus(orderId: String, status: String, notes: String?): Result<Unit> = try {
    val actorUid = requireActorUid()
    val payload = mutableMapOf<String, Any>(
      "status" to status,
      "updatedAt" to FieldValue.serverTimestamp(),
    )
    if (!notes.isNullOrBlank()) {
      payload["notes"] = notes.trim().take(300)
    }
    db.collection(FirestoreCollections.ORDERS).document(orderId).update(payload).await()
    writeAuditLog(actorUid, "update_order_status", FirestoreCollections.ORDERS, orderId, "Order status updated to $status")
    Result.success(Unit)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleFirestoreError(e, OperationType.UPDATE, "${FirestoreCollections.ORDERS}/$orderId")
    Result.failure(e)
  }

  override suspend fun assignUrgentRequestToRider(
    request: UrgentRequestDoc,
    rider: RiderProfileDoc,
  ): Result<Unit> = try {
    val actorUid = requireActorUid()
    db.collection(FirestoreCollections.URGENT_REQUESTS).document(request.id).update(
      mapOf(
        "riderId" to rider.uid,
        "status" to "accepted",
        "updatedAt" to FieldValue.serverTimestamp(),
      ),
    ).await()
    writeAuditLog(actorUid, "assign_urgent", FirestoreCollections.URGENT_REQUESTS, request.id, "Assigned urgent request to ${rider.fullName}")
    Result.success(Unit)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleFirestoreError(e, OperationType.UPDATE, "${FirestoreCollections.URGENT_REQUESTS}/${request.id}")
    Result.failure(e)
  }

  override suspend fun updateUrgentRequestStatus(requestId: String, status: String): Result<Unit> = try {
    val actorUid = requireActorUid()
    db.collection(FirestoreCollections.URGENT_REQUESTS).document(requestId).update(
      mapOf(
        "status" to status,
        "updatedAt" to FieldValue.serverTimestamp(),
      ),
    ).await()
    writeAuditLog(actorUid, "update_urgent_status", FirestoreCollections.URGENT_REQUESTS, requestId, "Urgent request set to $status")
    Result.success(Unit)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleFirestoreError(e, OperationType.UPDATE, "${FirestoreCollections.URGENT_REQUESTS}/$requestId")
    Result.failure(e)
  }

  override suspend fun resolveComplaint(
    complaintId: String,
    status: String,
    resolutionNote: String,
  ): Result<Unit> = try {
    val actorUid = requireActorUid()
    db.collection(FirestoreCollections.COMPLAINTS).document(complaintId).update(
      mapOf(
        "status" to status,
        "resolutionNote" to resolutionNote.trim().take(500),
        "resolvedBy" to actorUid,
        "resolvedAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
      ),
    ).await()
    writeAuditLog(actorUid, "resolve_complaint", FirestoreCollections.COMPLAINTS, complaintId, "Complaint marked $status")
    Result.success(Unit)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleFirestoreError(e, OperationType.UPDATE, "${FirestoreCollections.COMPLAINTS}/$complaintId")
    Result.failure(e)
  }

  override suspend fun recordDailyPlantStock(
    recordDate: String,
    filledBottles: Long,
    emptyBottles: Long,
    damagedBottles: Long,
  ): Result<Unit> = try {
    val actorUid = requireActorUid()
    val docId = "main_$recordDate"
    db.collection(FirestoreCollections.DAILY_STOCK_RECORDS).document(docId).set(
      mapOf(
        "branchId" to "main",
        "recordDate" to recordDate,
        "filledBottles" to filledBottles.coerceAtLeast(0L),
        "emptyBottles" to emptyBottles.coerceAtLeast(0L),
        "damagedBottles" to damagedBottles.coerceAtLeast(0L),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
      ),
      SetOptions.merge(),
    ).await()
    writeAuditLog(actorUid, "record_plant_stock", FirestoreCollections.DAILY_STOCK_RECORDS, docId, "Filled: $filledBottles, Empty: $emptyBottles, Damaged: $damagedBottles")
    Result.success(Unit)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleFirestoreError(e, OperationType.WRITE, FirestoreCollections.DAILY_STOCK_RECORDS)
    Result.failure(e)
  }
}
