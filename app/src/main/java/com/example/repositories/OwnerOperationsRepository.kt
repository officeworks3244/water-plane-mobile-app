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
import com.example.utils.PhoneNormalizer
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
    existingRiderPhones: Set<String> = emptySet(),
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

  suspend fun updateCustomerStatus(uid: String, newStatus: String): Result<Unit>
  suspend fun assignCustomerToRider(
    customer: CustomerProfileDoc,
    rider: RiderProfileDoc,
  ): Result<Unit>

  suspend fun confirmOrder(orderId: String): Result<Unit>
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
    existingRiderPhones: Set<String>,
  ): Result<CreatedRiderCredentialHandoff> {
    var secondaryApp: FirebaseApp? = null
    return try {
      val actorUid = requireActorUid()
      val cleanName = fullName.trim()
      val cleanEmail = email.trim().lowercase()
      val cleanPhone = phone?.trim().orEmpty()
      val phoneKey = PhoneNormalizer.normalizeForLookup(cleanPhone)
      val cleanArea = assignedArea.trim()
      require(cleanName.length in 2..100) { "Enter a valid rider full name." }
      require(cleanEmail.contains("@") && cleanEmail.contains(".")) { "Enter a valid rider email address." }
      require(phoneKey != null) { "Enter a valid rider phone number (required for phone sign-in)." }
      require(temporaryPassword.length >= 6) { "Temporary password must be at least 6 characters." }
      if (existingRiderEmails.any { it.trim().lowercase() == cleanEmail }) {
        return Result.failure(IllegalArgumentException("A rider account with email $cleanEmail already exists."))
      }
      if (existingRiderPhones.any { PhoneNormalizer.normalizeForLookup(it) == phoneKey }) {
        return Result.failure(IllegalArgumentException("A rider account with phone number $cleanPhone already exists."))
      }
      val existingLookup = db.collection(FirestoreCollections.RIDER_LOGIN_LOOKUP).document(phoneKey).get().await()
      if (existingLookup.exists()) {
        return Result.failure(IllegalArgumentException("This phone number is already linked to another rider account."))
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
          "phone" to cleanPhone.take(32),
          "assignedArea" to cleanArea.take(100),
          "accountStatus" to "active",
          "dutyStatus" to "off_duty",
          "loadedFullBottles" to 0L,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
      batch.set(
        db.collection(FirestoreCollections.RIDER_LOGIN_LOOKUP).document(phoneKey),
        mapOf(
          "email" to cleanEmail,
          "riderUid" to uid,
          "active" to true,
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
      batch.commit().await()

      writeAuditLog(
        actorUid = actorUid,
        action = "create_rider",
        targetCollection = FirestoreCollections.RIDERS,
        targetId = uid,
        summary = "Created rider account $cleanEmail ($cleanName, $cleanPhone)",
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
    val cleanName = fullName.trim()
    val cleanPhone = phone?.trim().orEmpty()
    val newPhoneKey = PhoneNormalizer.normalizeForLookup(cleanPhone)
    require(uid.isNotBlank() && cleanName.length in 2..100) { "Rider UID and valid name are required." }
    require(newPhoneKey != null) { "Enter a valid rider phone number (required for phone sign-in)." }

    val riderRef = db.collection(FirestoreCollections.RIDERS).document(uid)
    val currentSnap = riderRef.get().await()
    val currentEmail = currentSnap.getString("email")?.trim()?.lowercase().orEmpty()
    val oldPhoneKey = PhoneNormalizer.normalizeForLookup(currentSnap.getString("phone"))
    val isActive = currentSnap.getString("accountStatus").let { it == null || it.equals("active", ignoreCase = true) }

    if (newPhoneKey != oldPhoneKey) {
      val dupSnap = db.collection(FirestoreCollections.RIDER_LOGIN_LOOKUP).document(newPhoneKey).get().await()
      if (dupSnap.exists() && dupSnap.getString("riderUid") != uid) {
        return Result.failure(IllegalArgumentException("This phone number is already linked to another rider account."))
      }
    }

    val batch = db.batch()
    batch.update(
      riderRef,
      mapOf(
        "fullName" to cleanName.take(100),
        "phone" to cleanPhone.take(32),
        "assignedArea" to assignedArea.trim().take(100),
        "updatedAt" to FieldValue.serverTimestamp(),
      ),
    )
    batch.update(
      db.collection(FirestoreCollections.USERS).document(uid),
      mapOf(
        "fullName" to cleanName.take(100),
        "updatedAt" to FieldValue.serverTimestamp(),
      ),
    )
    if (oldPhoneKey != null && oldPhoneKey != newPhoneKey) {
      batch.delete(db.collection(FirestoreCollections.RIDER_LOGIN_LOOKUP).document(oldPhoneKey))
    }
    if (currentEmail.contains("@")) {
      batch.set(
        db.collection(FirestoreCollections.RIDER_LOGIN_LOOKUP).document(newPhoneKey),
        mapOf(
          "email" to currentEmail,
          "riderUid" to uid,
          "active" to isActive,
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
    }
    batch.commit().await()
    writeAuditLog(actorUid, "update_rider", FirestoreCollections.RIDERS, uid, "Updated rider profile $cleanName")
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
    val riderRef = db.collection(FirestoreCollections.RIDERS).document(uid)
    val riderSnap = riderRef.get().await()
    val phoneKey = PhoneNormalizer.normalizeForLookup(riderSnap.getString("phone"))
    val riderEmail = riderSnap.getString("email")?.trim()?.lowercase().orEmpty()

    val batch = db.batch()
    batch.update(
      riderRef,
      mapOf("accountStatus" to allowed, "updatedAt" to FieldValue.serverTimestamp()),
    )
    batch.update(
      db.collection(FirestoreCollections.USERS).document(uid),
      mapOf("accountStatus" to allowed, "updatedAt" to FieldValue.serverTimestamp()),
    )
    if (phoneKey != null && riderEmail.contains("@")) {
      batch.set(
        db.collection(FirestoreCollections.RIDER_LOGIN_LOOKUP).document(phoneKey),
        mapOf(
          "email" to riderEmail,
          "riderUid" to uid,
          "active" to (allowed == "active"),
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
    }
    batch.commit().await()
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
    val prevSnap = db.collection(FirestoreCollections.CUSTOMER_RIDER_ASSIGNMENTS)
      .whereEqualTo("customerId", customer.uid)
      .get()
      .await()
    val batch = db.batch()
    prevSnap.documents.forEach { doc ->
      if (doc.id != assignId && doc.getBoolean("activeFlag") == true) {
        batch.update(
          doc.reference,
          mapOf("activeFlag" to false, "updatedAt" to FieldValue.serverTimestamp()),
        )
      }
    }
    batch.update(
      db.collection(FirestoreCollections.CUSTOMERS).document(customer.uid),
      mapOf("assignedRiderId" to rider.uid, "updatedAt" to FieldValue.serverTimestamp()),
    )
    batch.set(
      db.collection(FirestoreCollections.CUSTOMER_RIDER_ASSIGNMENTS).document(assignId),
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
    )
    batch.commit().await()
    writeAuditLog(actorUid, "assign_customer_rider", FirestoreCollections.CUSTOMER_RIDER_ASSIGNMENTS, assignId, "Assigned ${customer.fullName} to ${rider.fullName}")
    Result.success(Unit)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleFirestoreError(e, OperationType.WRITE, FirestoreCollections.CUSTOMER_RIDER_ASSIGNMENTS)
    Result.failure(e)
  }

  override suspend fun confirmOrder(orderId: String): Result<Unit> = try {
    val actorUid = requireActorUid()
    val orderRef = db.collection(FirestoreCollections.ORDERS).document(orderId)
    db.runTransaction { tx ->
      val ordSnap = tx.get(orderRef)
      if (!ordSnap.exists()) {
        throw IllegalStateException("Order not found.")
      }
      val customerId = ordSnap.getString("customerId").orEmpty()
      if (customerId.isBlank()) throw IllegalStateException("Order customer is missing.")
      val customerRef = db.collection(FirestoreCollections.CUSTOMERS).document(customerId)
      val customerSnap = tx.get(customerRef)
      val bottleRate = customerSnap.getDouble("bottleRate") ?: 0.0
      if (bottleRate <= 0.0) {
        throw IllegalStateException("Set this customer's bottle rate before confirming the order.")
      }
      val currentStatus = ordSnap.getString("status").orEmpty().lowercase()
      if (currentStatus != "pending") {
        throw IllegalStateException("Only pending orders can be confirmed. Current status: $currentStatus.")
      }
      tx.update(
        orderRef,
        mapOf(
          "status" to "confirmed",
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
    }.await()
    writeAuditLog(actorUid, "confirm_order", FirestoreCollections.ORDERS, orderId, "Order confirmed by admin")
    Result.success(Unit)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleFirestoreError(e, OperationType.UPDATE, "${FirestoreCollections.ORDERS}/$orderId")
    Result.failure(e)
  }

  override suspend fun assignOrderToRider(order: OrderDoc, rider: RiderProfileDoc): Result<Unit> = try {
    val actorUid = requireActorUid()
    val orderRef = db.collection(FirestoreCollections.ORDERS).document(order.id)
    // Deterministic delivery ID per order protects against duplicate delivery docs
    val deliveryRef = db.collection(FirestoreCollections.DELIVERIES).document("del_${order.id}")
    val customerRef = db.collection(FirestoreCollections.CUSTOMERS).document(order.customerId)
    val bottleBalanceRef = db.collection(FirestoreCollections.BOTTLE_BALANCES).document(order.customerId)
    var previousRiderId: String? = null
    db.runTransaction { tx ->
      // CRITICAL: All Firestore transaction reads MUST execute before any writes.
      val ordSnap = tx.get(orderRef)
      val delSnap = tx.get(deliveryRef)
      val custSnap = tx.get(customerRef)
      val balanceSnap = tx.get(bottleBalanceRef)

      val currentStatus = ordSnap.getString("status").orEmpty().lowercase()
      if (currentStatus == "pending") {
        throw IllegalStateException("Please confirm this order before assigning a rider.")
      }
      if (currentStatus == "delivered" || currentStatus == "cancelled") {
        throw IllegalStateException("Order is already $currentStatus and cannot be reassigned.")
      }
      previousRiderId = ordSnap.getString("riderId")?.takeIf { it.isNotBlank() }

      val resolvedDate = order.deliveryDate ?: ordSnap.getString("deliveryDate") ?: formatDateOnly(System.currentTimeMillis())
      val resolvedAddress = order.deliveryAddress?.takeIf { it.isNotBlank() } ?: ordSnap.getString("deliveryAddress").orEmpty()
      val resolvedArea = order.deliveryArea?.takeIf { it.isNotBlank() } ?: ordSnap.getString("deliveryArea").orEmpty()
      val resolvedLandmark = order.deliveryLandmark?.takeIf { it.isNotBlank() } ?: ordSnap.getString("deliveryLandmark").orEmpty()
      val resolvedSlot = order.timeSlot.ifBlank { ordSnap.getString("timeSlot").orEmpty() }
      val resolvedCustomerName = order.customerDisplayName?.takeIf { it.isNotBlank() } ?: ordSnap.getString("customerDisplayName").orEmpty()
      val resolvedQty = if (order.bottleQuantity > 0L) order.bottleQuantity else (ordSnap.getLong("bottleQuantity") ?: 1L)
      val resolvedLat = order.deliveryLatitude ?: ordSnap.getDouble("deliveryLatitude")
      val resolvedLng = order.deliveryLongitude ?: ordSnap.getDouble("deliveryLongitude")

      // Read-only payment snapshot embedded by Owner so Rider sees accurate payable amounts without reading customer docs
      val appliedRate = (custSnap.getDouble("bottleRate") ?: 0.0).coerceAtLeast(0.0)
      if (appliedRate <= 0.0) {
        throw IllegalStateException("Set the customer's bottle rate before assigning a rider.")
      }
      val prevOutstanding = (balanceSnap.getDouble("accountBalance") ?: 0.0).coerceAtLeast(0.0)
      val customerPlan = custSnap.getString("paymentPlan")?.trim()?.lowercase()
      val resolvedPaymentMethod = when (customerPlan) {
        "daily" -> "cash"
        "monthly" -> "monthly_bill"
        else -> "cash"
      }

      tx.update(
        orderRef,
        mapOf(
          "riderId" to rider.uid,
          "status" to "assigned",
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )

      if (!delSnap.exists()) {
        val deliveryPayload = mutableMapOf<String, Any>(
          "customerId" to order.customerId,
          "riderId" to rider.uid,
          "orderId" to order.id,
          "requestedQuantity" to resolvedQty,
          "bottlesDelivered" to 0L,
          "emptiesCollected" to 0L,
          "extraFullBottles" to 0L,
          "timeSlot" to resolvedSlot,
          "customerDisplayName" to resolvedCustomerName,
          "deliveryAddress" to resolvedAddress,
          "deliveryArea" to resolvedArea,
          "deliveryLandmark" to resolvedLandmark,
          "deliveryDate" to resolvedDate,
          "appliedBottleRate" to appliedRate,
          "previousOutstandingBalance" to prevOutstanding,
          "alreadyPaidAmount" to 0.0,
          "paymentMethod" to resolvedPaymentMethod,
          "paymentStatus" to "pending",
          "status" to "scheduled",
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (com.example.models.DeliveryCoordinates.isValid(resolvedLat, resolvedLng)) {
          deliveryPayload["deliveryLatitude"] = resolvedLat!!
          deliveryPayload["deliveryLongitude"] = resolvedLng!!
        }
        tx.set(deliveryRef, deliveryPayload)
      } else {
        val existingDelStatus = delSnap.getString("status").orEmpty()
        val updatePayload = mutableMapOf<String, Any>(
          "riderId" to rider.uid,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (existingDelStatus == "scheduled" || existingDelStatus == "out_for_delivery" || existingDelStatus.isBlank()) {
          updatePayload["requestedQuantity"] = resolvedQty
          updatePayload["timeSlot"] = resolvedSlot
          updatePayload["customerDisplayName"] = resolvedCustomerName
          updatePayload["deliveryAddress"] = resolvedAddress
          updatePayload["deliveryArea"] = resolvedArea
          updatePayload["deliveryLandmark"] = resolvedLandmark
          updatePayload["deliveryDate"] = resolvedDate
          updatePayload["appliedBottleRate"] = appliedRate
          updatePayload["previousOutstandingBalance"] = prevOutstanding
          updatePayload["paymentMethod"] = resolvedPaymentMethod
          if (com.example.models.DeliveryCoordinates.isValid(resolvedLat, resolvedLng)) {
            updatePayload["deliveryLatitude"] = resolvedLat!!
            updatePayload["deliveryLongitude"] = resolvedLng!!
          }
        }
        tx.update(deliveryRef, updatePayload)
      }
    }.await()
    val isReassign = !previousRiderId.isNullOrBlank()
    val actionName = if (isReassign) "reassign_order" else "assign_order"
    val logMsg = if (isReassign) {
      "Reassigned order ${order.id} from $previousRiderId to ${rider.fullName} (${rider.uid})"
    } else {
      "Assigned order ${order.id} to ${rider.fullName} (${rider.uid})"
    }
    writeAuditLog(actorUid, actionName, FirestoreCollections.ORDERS, order.id, logMsg)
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
