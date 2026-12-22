package com.example.repositories

import com.example.models.DeliveryAddress
import com.example.models.DeliveryAddressCodec
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Exception surfaced when a requested multi-address action is blocked by the
 * deployed Phase 03 Firestore security rules (which only whitelist fields on
 * top-level `customers/{uid}` and deny subcollections by default).
 */
class AddressRulesConstraintException(message: String) : IllegalStateException(message)

interface CustomerAddressRepository {
  fun observeAddresses(uid: String): Flow<List<DeliveryAddress>>
  suspend fun savePrimaryAddress(address: DeliveryAddress): Result<Unit>
  suspend fun saveSecondaryAddress(address: DeliveryAddress): Result<Unit>
}

/**
 * Reuses FirestoreCustomerProfileRepository to persist the customer's default/primary
 * delivery address cleanly inside `customers/{uid}.address` and `customers/{uid}.area`.
 */
class FirestoreCustomerAddressRepository(
  private val customerProfileRepository: FirestoreCustomerProfileRepository,
) : CustomerAddressRepository {

  override fun observeAddresses(uid: String): Flow<List<DeliveryAddress>> =
    customerProfileRepository.observeCustomerProfile(uid).map { doc ->
      listOfNotNull(DeliveryAddressCodec.parseFromCustomerDoc(doc))
    }

  override suspend fun savePrimaryAddress(address: DeliveryAddress): Result<Unit> {
    val formatted = DeliveryAddressCodec.formatForFirestore(
      streetHouseNumber = address.streetHouseNumber,
      addressLine = address.addressLine,
      landmark = address.landmark,
    )
    return customerProfileRepository.updateDefaultDeliveryAddress(
      formattedAddress = formatted,
      area = address.area,
    )
  }

  override suspend fun saveSecondaryAddress(address: DeliveryAddress): Result<Unit> =
    Result.failure(
      AddressRulesConstraintException(
        "Only one primary delivery address can be saved right now. Enable \"Set as default delivery address\" to update it.",
      ),
    )
}
