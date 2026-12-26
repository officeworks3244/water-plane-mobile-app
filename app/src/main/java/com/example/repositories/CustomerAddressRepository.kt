package com.example.repositories

import com.example.models.DeliveryAddress
import com.example.models.DeliveryAddressCodec
import com.example.models.FirestoreCollections
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class AddressRulesConstraintException(message: String) : IllegalStateException(message)

interface CustomerAddressRepository {
  fun observeAddresses(uid: String): Flow<List<DeliveryAddress>>
  suspend fun savePrimaryAddress(address: DeliveryAddress): Result<Unit>
  suspend fun saveSecondaryAddress(address: DeliveryAddress): Result<Unit>
}

class FirestoreCustomerAddressRepository(
  private val customerProfileRepository: FirestoreCustomerProfileRepository,
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth,
) : CustomerAddressRepository {

  private fun addresses(uid: String) =
    db.collection(FirestoreCollections.CUSTOMERS).document(uid).collection("addresses")

  override fun observeAddresses(uid: String): Flow<List<DeliveryAddress>> =
    combine(
      customerProfileRepository.observeCustomerProfile(uid),
      addresses(uid).snapshots(),
    ) { profile, snapshot ->
      val saved = snapshot.documents.mapNotNull { doc ->
        val street = doc.getString("streetHouseNumber").orEmpty()
        val line = doc.getString("addressLine").orEmpty()
        val area = doc.getString("area").orEmpty()
        val landmark = doc.getString("landmark").orEmpty()
        if (street.isBlank() && line.isBlank() && area.isBlank()) return@mapNotNull null
        val rawLat = doc.getDouble("latitude")
        val rawLng = doc.getDouble("longitude")
        val hasCoords = com.example.models.DeliveryCoordinates.isValid(rawLat, rawLng)
        DeliveryAddress(
          id = doc.id,
          label = doc.getString("label") ?: "Delivery Address",
          streetHouseNumber = street,
          addressLine = line,
          area = area,
          landmark = landmark,
          isDefault = doc.getBoolean("isDefault") ?: false,
          latitude = if (hasCoords) rawLat else null,
          longitude = if (hasCoords) rawLng else null,
        )
      }
      val legacyPrimary = DeliveryAddressCodec.parseFromCustomerDoc(profile)
      val merged = if (saved.any { it.isDefault } || legacyPrimary == null) {
        saved
      } else {
        listOf(legacyPrimary) + saved
      }
      merged.distinctBy { it.id }
        .sortedWith(compareByDescending<DeliveryAddress> { it.isDefault }.thenBy { it.label })
    }

  override suspend fun savePrimaryAddress(address: DeliveryAddress): Result<Unit> = runCatching {
    val uid = auth.currentUser?.uid ?: error("Please sign in to manage delivery addresses.")
    val formatted = DeliveryAddressCodec.formatForFirestore(
      streetHouseNumber = address.streetHouseNumber,
      addressLine = address.addressLine,
      landmark = address.landmark,
    )
    require(formatted.isNotBlank() && address.area.isNotBlank()) {
      "Street address and area are required."
    }
    val hasCoords = com.example.models.DeliveryCoordinates.isValid(address.latitude, address.longitude)
    customerProfileRepository.updateDefaultDeliveryAddress(
      formattedAddress = formatted,
      area = address.area,
      latitude = if (hasCoords) address.latitude else null,
      longitude = if (hasCoords) address.longitude else null,
      clearCoordinates = !hasCoords,
    ).getOrThrow()
    val collection = addresses(uid)
    val batch = db.batch()
    val existing = collection.get().await()
    existing.documents.filter { it.id != address.id }.forEach { doc ->
      batch.update(doc.reference, "isDefault", false, "updatedAt", FieldValue.serverTimestamp())
    }
    val ref = collection.document(address.id)
    val existingAddress = existing.documents.firstOrNull { it.id == address.id }
    val addressFields = mutableMapOf<String, Any>(
      "uid" to uid,
      "label" to address.label.take(40),
      "streetHouseNumber" to address.streetHouseNumber.trim().take(100),
      "addressLine" to address.addressLine.trim().take(160),
      "area" to address.area.trim().take(80),
      "landmark" to address.landmark.trim().take(100),
      "isDefault" to true,
      "updatedAt" to FieldValue.serverTimestamp(),
    )
    if (hasCoords) {
      addressFields["latitude"] = address.latitude!!
      addressFields["longitude"] = address.longitude!!
    } else if (existingAddress != null) {
      addressFields["latitude"] = FieldValue.delete()
      addressFields["longitude"] = FieldValue.delete()
    }
    if (existingAddress == null) {
      batch.set(ref, addressFields + ("createdAt" to FieldValue.serverTimestamp()))
    } else {
      batch.update(ref, addressFields)
    }
    batch.commit().await()
  }

  override suspend fun saveSecondaryAddress(address: DeliveryAddress): Result<Unit> = runCatching {
    val uid = auth.currentUser?.uid ?: error("Please sign in to manage delivery addresses.")
    val formatted = DeliveryAddressCodec.formatForFirestore(
      streetHouseNumber = address.streetHouseNumber,
      addressLine = address.addressLine,
      landmark = address.landmark,
    )
    require(formatted.isNotBlank() && address.area.isNotBlank()) {
      "Street address and area are required."
    }
    val hasCoords = com.example.models.DeliveryCoordinates.isValid(address.latitude, address.longitude)
    val payload = mutableMapOf<String, Any>(
      "uid" to uid,
      "label" to address.label.take(40),
      "streetHouseNumber" to address.streetHouseNumber.trim().take(100),
      "addressLine" to address.addressLine.trim().take(160),
      "area" to address.area.trim().take(80),
      "landmark" to address.landmark.trim().take(100),
      "isDefault" to false,
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp(),
    )
    if (hasCoords) {
      payload["latitude"] = address.latitude!!
      payload["longitude"] = address.longitude!!
    }
    addresses(uid).document(address.id).set(payload).await()
  }
}
