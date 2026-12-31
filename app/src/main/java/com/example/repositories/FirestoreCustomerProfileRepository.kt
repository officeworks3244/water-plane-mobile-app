package com.example.repositories

import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.models.AccountRole
import com.example.models.CustomerProfileDoc
import com.example.models.FirestoreCollections
import com.example.models.RoleResolutionPolicy
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/**
 * Firestore-backed customer profile repository using the Phase 03 `customers/{uid}` document.
 * Enforces owner-controlled fields: customers can never modify role, bottleRate, accountStatus,
 * or any financial balance/ledger field.
 */
class FirestoreCustomerProfileRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth,
) {

  private fun requireUserId(): String =
    auth.currentUser?.uid
      ?: throw IllegalStateException("Please sign in to access your customer profile.")

  fun observeCustomerProfile(uid: String): Flow<CustomerProfileDoc?> = flow {
    val path = "${FirestoreCollections.CUSTOMERS}/$uid"
    emitAll(
      db.collection(FirestoreCollections.CUSTOMERS).document(uid)
        .snapshots()
        .map { snapshot ->
          snapshot.toObject(CustomerProfileDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.GET, path)
          }
          throw error
        },
    )
  }

  /**
   * Fetches the customer profile once to decide whether a newly signed-in customer
   * needs profile completion or can proceed straight to the dashboard.
   */
  suspend fun getCustomerProfileOnce(uid: String): Result<CustomerProfileDoc?> {
    val path = "${FirestoreCollections.CUSTOMERS}/$uid"
    return try {
      val snapshot = db.document(path).get().await()
      if (!snapshot.exists()) {
        Result.success(null)
      } else {
        val doc = snapshot.toObject(CustomerProfileDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        Result.success(doc)
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.GET, path)
      Result.failure(e)
    }
  }

  /**
   * Creates `customers/{uid}` only if it does not already exist (prevents duplicates).
   * Always initializes bottleRate = 0.0 and accountStatus = "active" per Phase 03 firestore.rules.
   */
  suspend fun createCustomerProfile(
    fullName: String,
    email: String,
    phone: String,
    address: String,
    area: String,
    dailyBottleQuantity: Long,
    preferredTimeSlot: String,
    paymentPlan: String,
  ): Result<CustomerProfileDoc> {
    var path = FirestoreCollections.CUSTOMERS
    return try {
      val uid = requireUserId()
      path = "${FirestoreCollections.CUSTOMERS}/$uid"

      // Prevent Owner, Admin, or Rider accounts from ever creating a Customer profile.
      val adminSnap = db.collection(FirestoreCollections.ADMINS).document(uid).get().await()
      if (adminSnap.exists()) {
        return Result.failure(
          IllegalStateException("Authorized Owner/Admin accounts cannot be registered as a Customer."),
        )
      }
      val userSnap = db.collection(FirestoreCollections.USERS).document(uid).get().await()
      if (userSnap.exists()) {
        val existingRole = AccountRole.fromWire(userSnap.getString("role"))
        if (!RoleResolutionPolicy.isCustomerProfileAllowedForRole(existingRole)) {
          return Result.failure(
            IllegalStateException("This account is not a Customer account and cannot create a Customer profile."),
          )
        }
      }

      val docRef = db.document(path)
      val existing = docRef.get().await()
      if (existing.exists()) {
        val existingDoc = existing.toObject(CustomerProfileDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          ?: CustomerProfileDoc(uid = uid, fullName = fullName, email = email)
        return Result.success(existingDoc)
      }

      val cleanName = fullName.trim().take(100).ifBlank { "Customer" }
      val cleanEmail = email.trim().take(160)
      val cleanPhone = phone.trim().take(32).ifBlank { null }
      val cleanAddress = address.trim().take(240).ifBlank { null }
      val cleanArea = area.trim().take(80).ifBlank { null }
      val cleanQty = dailyBottleQuantity.coerceIn(1L, 200L)
      val cleanSlot = preferredTimeSlot.trim().take(60).ifBlank { "Morning" }
      val cleanPlan = if (paymentPlan.lowercase() == "daily") "daily" else "monthly"

      val payload = mapOf(
        "uid" to uid,
        "fullName" to cleanName,
        "email" to cleanEmail,
        "phone" to cleanPhone,
        "address" to cleanAddress,
        "area" to cleanArea,
        "dailyBottleQuantity" to cleanQty,
        "preferredTimeSlot" to cleanSlot,
        "paymentPlan" to cleanPlan,
        "bottleRate" to 0.0, // Owner-controlled default
        "accountStatus" to "active",
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
      ).filterValues { it != null }

      docRef.set(payload).await()
      Result.success(
        CustomerProfileDoc(
          uid = uid,
          fullName = cleanName,
          email = cleanEmail,
          phone = cleanPhone,
          address = cleanAddress,
          area = cleanArea,
          dailyBottleQuantity = cleanQty,
          preferredTimeSlot = cleanSlot,
          paymentPlan = cleanPlan,
          bottleRate = 0.0,
          accountStatus = "active",
        ),
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  /**
   * Backward-compatible wrapper preserved from Phase 03.
   */
  suspend fun ensureCustomerProfile(
    uid: String,
    fullName: String,
    email: String,
    phone: String? = null,
    address: String? = null,
    area: String? = null,
    dailyBottleQuantity: Long = 1L,
    preferredTimeSlot: String = "Morning",
    paymentPlan: String = "monthly",
  ): Result<Unit> {
    val result = createCustomerProfile(
      fullName = fullName,
      email = email,
      phone = phone.orEmpty(),
      address = address.orEmpty(),
      area = area.orEmpty(),
      dailyBottleQuantity = dailyBottleQuantity.coerceAtLeast(1L),
      preferredTimeSlot = preferredTimeSlot,
      paymentPlan = paymentPlan,
    )
    return result.map { Unit }
  }

  /**
   * Updates only permitted personal & delivery address fields on `customers/{uid}`.
   * Never writes role, email, bottleRate, accountStatus, or financial fields.
   */
  suspend fun updateCustomerProfileFields(
    fullName: String,
    phone: String,
    address: String,
    area: String,
  ): Result<Unit> {
    var path = FirestoreCollections.CUSTOMERS
    return try {
      val uid = requireUserId()
      path = "${FirestoreCollections.CUSTOMERS}/$uid"
      val updates = mutableMapOf<String, Any>(
        "fullName" to fullName.trim().take(100).ifBlank { "Customer" },
        "phone" to phone.trim().take(32),
        "address" to address.trim().take(240),
        "area" to area.trim().take(80),
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      db.document(path).update(updates).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  /**
   * Updates only the default delivery address (`address` and `area`) on `customers/{uid}`.
   */
  suspend fun updateDefaultDeliveryAddress(
    formattedAddress: String,
    area: String,
    latitude: Double? = null,
    longitude: Double? = null,
    clearCoordinates: Boolean = false,
  ): Result<Unit> {
    var path = FirestoreCollections.CUSTOMERS
    return try {
      val uid = requireUserId()
      path = "${FirestoreCollections.CUSTOMERS}/$uid"
      val updates = mutableMapOf<String, Any>(
        "address" to formattedAddress.trim().take(240),
        "area" to area.trim().take(80),
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      if (latitude != null && longitude != null && latitude.isFinite() && longitude.isFinite() &&
        latitude in -90.0..90.0 && longitude in -180.0..180.0
      ) {
        updates["defaultLatitude"] = latitude
        updates["defaultLongitude"] = longitude
      } else if (clearCoordinates) {
        updates["defaultLatitude"] = FieldValue.delete()
        updates["defaultLongitude"] = FieldValue.delete()
      }
      db.document(path).update(updates).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  /**
   * Updates only customer-controlled order preferences on `customers/{uid}`.
   * Never touches bottleRate, balances, or financial fields.
   */
  suspend fun updateOrderPreferences(
    paymentPlan: String,
    dailyBottleQuantity: Long,
    preferredTimeSlot: String,
    defaultDeliveryInstructions: String = "",
    recurringEnabled: Boolean = true,
  ): Result<Unit> {
    var path = FirestoreCollections.CUSTOMERS
    return try {
      val uid = requireUserId()
      path = "${FirestoreCollections.CUSTOMERS}/$uid"
      val cleanQty = dailyBottleQuantity.coerceIn(1L, 200L)
      val cleanPlan = if (paymentPlan.lowercase() == "daily") "daily" else "monthly"
      val cleanSlot = preferredTimeSlot.trim().take(60).ifBlank { "Morning" }
      val cleanInstructions = defaultDeliveryInstructions.trim().take(180)
      val updates = mutableMapOf<String, Any>(
        "paymentPlan" to cleanPlan,
        "dailyBottleQuantity" to cleanQty,
        "recurringEnabled" to recurringEnabled,
        "preferredTimeSlot" to cleanSlot,
        "defaultDeliveryInstructions" to cleanInstructions,
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      db.document(path).update(updates).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun updateCustomerEditableFields(
    fullName: String,
    phone: String?,
    address: String?,
    area: String?,
    dailyBottleQuantity: Long,
    preferredTimeSlot: String,
    paymentPlan: String,
  ): Result<Unit> {
    var path = FirestoreCollections.CUSTOMERS
    return try {
      val uid = requireUserId()
      path = "${FirestoreCollections.CUSTOMERS}/$uid"
      val updates = mutableMapOf<String, Any>(
        "fullName" to fullName.trim().take(100).ifBlank { "Customer" },
        "dailyBottleQuantity" to dailyBottleQuantity.coerceIn(0L, 200L),
        "preferredTimeSlot" to preferredTimeSlot.trim().take(60),
        "paymentPlan" to if (paymentPlan == "daily") "daily" else "monthly",
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      phone?.trim()?.take(32)?.ifBlank { null }?.let { updates["phone"] = it }
      address?.trim()?.take(240)?.ifBlank { null }?.let { updates["address"] = it }
      area?.trim()?.take(80)?.ifBlank { null }?.let { updates["area"] = it }

      db.document(path).update(updates).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  /**
   * Safely removes an erroneous `customers/{ownerUid}` profile belonging solely to the verified
   * Primary Owner account without touching any other customer's record.
   */
  suspend fun deleteCustomerProfileIfOwner(ownerUid: String): Result<Boolean> {
    if (ownerUid.isBlank()) return Result.success(false)
    val path = "${FirestoreCollections.CUSTOMERS}/$ownerUid"
    return try {
      val currentUid = requireUserId()
      if (currentUid != ownerUid) {
        return Result.failure(IllegalStateException("Owner UID mismatch during cleanup."))
      }
      val docRef = db.document(path)
      val snap = docRef.get().await()
      if (!snap.exists()) return Result.success(false)
      docRef.delete().await()
      Result.success(true)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }
}
