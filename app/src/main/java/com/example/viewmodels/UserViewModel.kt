package com.example.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.firebase.FirebaseProvider
import com.example.models.AccountRole
import com.example.models.CustomerProfileDoc
import com.example.models.DeliveryAddress
import com.example.models.DeliveryAddressCodec
import com.example.models.DeliveryTimeSlot
import com.example.models.PaymentPlan
import com.example.models.RiderProfileDoc
import com.example.models.RoleResolutionPolicy
import com.example.models.UiState
import com.example.models.UserDocument
import com.example.repositories.AddressRulesConstraintException
import com.example.repositories.CustomerAddressRepository
import com.example.repositories.FirestoreCustomerAddressRepository
import com.example.repositories.FirestoreCustomerProfileRepository
import com.example.repositories.FirestoreRiderRepository
import com.example.repositories.RiderRepository
import com.example.repositories.UserRepository
import com.google.firebase.firestore.FirebaseFirestoreException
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

data class ProfileActionState(
  val isSaving: Boolean = false,
  val message: String? = null,
  val isError: Boolean = false,
  val saveSuccessEventId: Long = 0L,
)

class UserViewModel(
  private val uid: String,
  private val userRepository: UserRepository,
  private val customerRepository: FirestoreCustomerProfileRepository,
  private val addressRepository: CustomerAddressRepository,
  private val riderRepository: RiderRepository,
) : ViewModel() {

  val userState: StateFlow<UiState<UserDocument>> =
    userRepository.observeCurrentUserProfile(uid)
      .map<UserDocument?, UiState<UserDocument>> { doc ->
        if (doc == null) UiState.Empty else UiState.Success(doc)
      }
      .catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
          .filterIsInstance<FirebaseFirestoreException>()
          .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        emit(UiState.Error(message = friendlyFirestoreMessage(firestoreError ?: error, "Failed to load user profile.")))
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

  val customerState: StateFlow<UiState<CustomerProfileDoc>> =
    customerRepository.observeCustomerProfile(uid)
      .map<CustomerProfileDoc?, UiState<CustomerProfileDoc>> { doc ->
        if (doc == null) UiState.Empty else UiState.Success(doc)
      }
      .catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
          .filterIsInstance<FirebaseFirestoreException>()
          .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        emit(UiState.Error(message = friendlyFirestoreMessage(firestoreError ?: error, "Failed to load customer profile.")))
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

  val savedAddresses: StateFlow<List<DeliveryAddress>> =
    addressRepository.observeAddresses(uid)
      .catch { emit(emptyList()) }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val riderState: StateFlow<UiState<RiderProfileDoc>> =
    riderRepository.observeRiderProfile(uid)
      .map<RiderProfileDoc?, UiState<RiderProfileDoc>> { doc ->
        if (doc == null) UiState.Empty else UiState.Success(doc)
      }
      .catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
          .filterIsInstance<FirebaseFirestoreException>()
          .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        emit(UiState.Error(message = friendlyFirestoreMessage(firestoreError ?: error, "Failed to load rider profile.")))
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

  private val _actionState = MutableStateFlow(ProfileActionState())
  val actionState: StateFlow<ProfileActionState> = _actionState.asStateFlow()

  /**
   * First-time Customer Profile Completion mutation.
   * Writes ONLY permitted fields; bottleRate defaults to 0.0 and accountStatus = "active".
   */
  fun createCustomerProfile(
    fullName: String,
    email: String,
    phone: String,
    streetHouseNumber: String,
    addressLine: String,
    area: String,
    landmark: String,
    paymentPlan: PaymentPlan,
    dailyBottleQuantity: Int,
    preferredTimeSlot: DeliveryTimeSlot,
    onSuccess: (String) -> Unit = {},
  ) {
    val cleanQty = dailyBottleQuantity.coerceIn(1, 200).toLong()
    val formattedAddress = DeliveryAddressCodec.formatForFirestore(
      streetHouseNumber = streetHouseNumber,
      addressLine = addressLine,
      landmark = landmark,
    )
    _actionState.update { ProfileActionState(isSaving = true) }
    viewModelScope.launch {
      val currentUserDoc = (userState.value as? UiState.Success)?.data
      if (currentUserDoc != null) {
        val currentRole = AccountRole.fromWire(currentUserDoc.role)
        if (!RoleResolutionPolicy.isCustomerProfileAllowedForRole(currentRole)) {
          _actionState.update {
            ProfileActionState(
              isSaving = false,
              message = "Authorized Owner, Admin, or Rider accounts cannot register a Customer profile.",
              isError = true,
            )
          }
          return@launch
        }
      }
      val customerRes = customerRepository.createCustomerProfile(
        fullName = fullName,
        email = email,
        phone = phone,
        address = formattedAddress,
        area = area,
        dailyBottleQuantity = cleanQty,
        preferredTimeSlot = preferredTimeSlot.label,
        paymentPlan = if (paymentPlan == PaymentPlan.DAILY) "daily" else "monthly",
      )
      val userRes = if (customerRes.isSuccess) {
        userRepository.updateOwnProfile(fullName)
      } else {
        Result.failure(customerRes.exceptionOrNull() ?: IllegalStateException("Customer profile creation blocked."))
      }
      if (userRes.isSuccess && customerRes.isSuccess) {
        _actionState.update {
          ProfileActionState(
            isSaving = false,
            message = "Profile saved.",
            saveSuccessEventId = System.currentTimeMillis(),
          )
        }
        onSuccess(fullName.trim())
      } else {
        val err = customerRes.exceptionOrNull() ?: userRes.exceptionOrNull()
        _actionState.update {
          ProfileActionState(
            isSaving = false,
            message = friendlyFirestoreMessage(err, "Could not save your customer profile."),
            isError = true,
          )
        }
      }
    }
  }

  /**
   * Updates only permitted personal & address fields (never role, status, bottleRate, or balances).
   */
  fun updateCustomerBasicProfile(
    fullName: String,
    phone: String,
    streetHouseNumber: String,
    addressLine: String,
    area: String,
    landmark: String,
  ) {
    val formattedAddress = DeliveryAddressCodec.formatForFirestore(
      streetHouseNumber = streetHouseNumber,
      addressLine = addressLine,
      landmark = landmark,
    )
    _actionState.update { ProfileActionState(isSaving = true) }
    viewModelScope.launch {
      val userRes = userRepository.updateOwnProfile(fullName)
      val customerRes = customerRepository.updateCustomerProfileFields(
        fullName = fullName,
        phone = phone,
        address = formattedAddress,
        area = area,
      )
      if (userRes.isSuccess && customerRes.isSuccess) {
        _actionState.update {
          ProfileActionState(
            isSaving = false,
            message = "Profile updated.",
            saveSuccessEventId = System.currentTimeMillis(),
          )
        }
      } else {
        val err = customerRes.exceptionOrNull() ?: userRes.exceptionOrNull()
        _actionState.update {
          ProfileActionState(
            isSaving = false,
            message = friendlyFirestoreMessage(err, "Could not save profile changes."),
            isError = true,
          )
        }
      }
    }
  }

  /**
   * Saves a delivery address.
   * - If `setAsDefault` is true (or customer has no saved address yet), writes directly
   *   to `customers/{uid}.address` and `customers/{uid}.area`.
   * - If `setAsDefault` is false and a primary address already exists, returns the honest
   *   Firestore rule constraint error instead of silently pretending it persisted.
   */
  fun saveDeliveryAddress(
    address: DeliveryAddress,
    setAsDefault: Boolean,
  ) {
    _actionState.update { ProfileActionState(isSaving = true) }
    viewModelScope.launch {
      val hasExisting = savedAddresses.value.isNotEmpty()
      val res = if (setAsDefault || !hasExisting) {
        addressRepository.savePrimaryAddress(address.copy(isDefault = true))
      } else {
        addressRepository.saveSecondaryAddress(address.copy(isDefault = false))
      }
      if (res.isSuccess) {
        _actionState.update {
          ProfileActionState(
            isSaving = false,
            message = "Default delivery address saved.",
            saveSuccessEventId = System.currentTimeMillis(),
          )
        }
      } else {
        val err = res.exceptionOrNull()
        _actionState.update {
          ProfileActionState(
            isSaving = false,
            message = friendlyFirestoreMessage(err, "Could not save delivery address."),
            isError = true,
          )
        }
      }
    }
  }

  /**
   * Saves customer-editable order preferences (`paymentPlan`, `dailyBottleQuantity`, `preferredTimeSlot`).
   * Strictly rejects non-positive quantities and never touches bottleRate or balances.
   */
  fun updateOrderPreferences(
    paymentPlan: PaymentPlan,
    dailyBottleQuantity: Int,
    preferredTimeSlot: DeliveryTimeSlot,
    defaultDeliveryInstructions: String = "",
    recurringEnabled: Boolean = true,
  ) {
    if (dailyBottleQuantity < 1 || dailyBottleQuantity > 200) {
      _actionState.update {
        ProfileActionState(
          isSaving = false,
          message = "Daily bottle quantity must be between 1 and 200.",
          isError = true,
        )
      }
      return
    }
    _actionState.update { ProfileActionState(isSaving = true) }
    viewModelScope.launch {
      val planWire = if (paymentPlan == PaymentPlan.DAILY) "daily" else "monthly"
      val res = customerRepository.updateOrderPreferences(
        paymentPlan = planWire,
        dailyBottleQuantity = dailyBottleQuantity.toLong(),
        preferredTimeSlot = preferredTimeSlot.label,
        defaultDeliveryInstructions = defaultDeliveryInstructions,
        recurringEnabled = recurringEnabled,
      )
      if (res.isSuccess) {
        _actionState.update {
          ProfileActionState(
            isSaving = false,
            message = "Order preferences saved.",
            saveSuccessEventId = System.currentTimeMillis(),
          )
        }
      } else {
        val err = res.exceptionOrNull()
        _actionState.update {
          ProfileActionState(
            isSaving = false,
            message = friendlyFirestoreMessage(err, "Could not save order preferences."),
            isError = true,
          )
        }
      }
    }
  }

  fun toggleRiderDutyStatus(currentlyOnDuty: Boolean) {
    _actionState.update { ProfileActionState(isSaving = true) }
    viewModelScope.launch {
      val next = if (currentlyOnDuty) "off_duty" else "on_duty"
      val res = riderRepository.updateOwnDutyStatus(next)
      _actionState.update {
        if (res.isSuccess) {
          ProfileActionState(message = "Duty status updated to ${next.replace('_', ' ')}.")
        } else {
          ProfileActionState(
            message = friendlyFirestoreMessage(res.exceptionOrNull(), "Could not update duty status."),
            isError = true,
          )
        }
      }
    }
  }

  fun clearActionMessage() {
    _actionState.update { it.copy(message = null, isError = false) }
  }

  private fun friendlyFirestoreMessage(error: Throwable?, fallback: String): String {
    if (error is AddressRulesConstraintException) return error.message ?: fallback
    val fsErr = generateSequence(error) { it.cause }
      .filterIsInstance<FirebaseFirestoreException>()
      .firstOrNull()
    return when (fsErr?.code) {
      FirebaseFirestoreException.Code.PERMISSION_DENIED ->
        "This detail can only be updated by the plant owner."
      FirebaseFirestoreException.Code.UNAVAILABLE ->
        "No internet connection. Please try again."
      FirebaseFirestoreException.Code.NOT_FOUND ->
        "Profile not found. Please complete your profile first."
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
      val customerRepo = FirestoreCustomerProfileRepository(db, auth)
      return UserViewModel(
        uid = uid,
        userRepository = UserRepository(db, auth),
        customerRepository = customerRepo,
        addressRepository = FirestoreCustomerAddressRepository(customerRepo, db, auth),
        riderRepository = FirestoreRiderRepository(db, auth),
      ) as T
    }
  }
}
