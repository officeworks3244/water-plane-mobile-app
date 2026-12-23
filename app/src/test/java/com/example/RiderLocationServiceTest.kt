package com.example

import com.example.firebase.LocationEnvironment
import com.example.firebase.LocationUpdateSource
import com.example.firebase.RiderLocationService
import com.example.firebase.RiderLocationState
import com.example.firebase.RiderLocationTracker
import com.example.models.BottleExchangeTransactionDoc
import com.example.models.DeliveryDoc
import com.example.models.OrderDoc
import com.example.models.RiderProfileDoc
import com.example.repositories.BottleTxWriteResult
import com.example.repositories.DeliveryWriteResult
import com.example.repositories.DutyPersistResult
import com.example.repositories.RiderLocationRepository
import com.example.repositories.RiderLocationSample
import com.example.repositories.RiderOperationsRepository
import com.example.repositories.RiderRepository
import com.example.viewmodels.RiderViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RiderLocationServiceTest {

  private val testDispatcher = StandardTestDispatcher()

  @Before
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  private class FakeEnvironment(
    var permissionGranted: Boolean = true,
    var gpsEnabled: Boolean = true,
  ) : LocationEnvironment {
    override fun hasLocationPermission(): Boolean = permissionGranted
    override fun isLocationEnabled(): Boolean = gpsEnabled
  }

  private class FakeLocationSource : LocationUpdateSource {
    var startCalls = 0
    var stopCalls = 0
    var lastOnLocation: ((RiderLocationSample) -> Unit)? = null
    var lastOnAvailability: ((Boolean) -> Unit)? = null
    var lastOnError: ((Throwable) -> Unit)? = null

    override fun startUpdates(
      intervalMillis: Long,
      minUpdateIntervalMillis: Long,
      minDistanceMeters: Float,
      onLocation: (RiderLocationSample) -> Unit,
      onAvailabilityChanged: (available: Boolean) -> Unit,
      onError: (Throwable) -> Unit,
    ) {
      startCalls++
      lastOnLocation = onLocation
      lastOnAvailability = onAvailabilityChanged
      lastOnError = onError
    }

    override fun stopUpdates() {
      stopCalls++
    }
  }

  private class FakeLocationRepository(
    var shouldFailWrites: Boolean = false,
  ) : RiderLocationRepository {
    val activeWrites = mutableListOf<Pair<String, RiderLocationSample>>()
    val statusWrites = mutableListOf<Triple<String, String, String>>()
    val stopWrites = mutableListOf<Pair<String, String>>()

    override suspend fun upsertActiveLocation(
      riderId: String,
      riderName: String,
      assignedArea: String?,
      sample: RiderLocationSample,
    ): Result<Unit> {
      if (shouldFailWrites) {
        return Result.failure(IllegalStateException("Network unavailable"))
      }
      activeWrites.add(riderId to sample)
      return Result.success(Unit)
    }

    override suspend fun markDutyStopped(
      riderId: String,
      riderName: String,
      locationStatus: String,
    ): Result<Unit> {
      if (shouldFailWrites) {
        return Result.failure(IllegalStateException("Offline"))
      }
      stopWrites.add(riderId to locationStatus)
      return Result.success(Unit)
    }

    override suspend fun markLocationStatus(
      riderId: String,
      riderName: String,
      dutyStatus: String,
      locationStatus: String,
    ): Result<Unit> {
      if (shouldFailWrites) {
        return Result.failure(IllegalStateException("Offline"))
      }
      statusWrites.add(Triple(riderId, dutyStatus, locationStatus))
      return Result.success(Unit)
    }
  }

  @Test
  fun startDutyTracking_withPermissionAndGps_receivesRealFixAndWritesToRepository() = runTest(testDispatcher) {
    val env = FakeEnvironment(permissionGranted = true, gpsEnabled = true)
    val source = FakeLocationSource()
    val repo = FakeLocationRepository()
    val tracker = RiderLocationTracker(
      environment = env,
      source = source,
      repository = repo,
      scope = this,
    )

    val started = tracker.start("rider_1", "Ali Raza", "Model Town")
    assertTrue(started)
    assertEquals(1, source.startCalls)
    assertTrue(tracker.state.value is RiderLocationState.AwaitingPermissionOrSetup)

    val sample = RiderLocationSample(
      latitude = 31.4826,
      longitude = 74.3248,
      accuracyMeters = 8.5f,
      speedMps = 4.2f,
      timestampMillis = 1_750_000_000_000L,
    )
    source.lastOnLocation?.invoke(sample)
    advanceUntilIdle()

    val active = tracker.state.value as RiderLocationState.Active
    assertEquals(31.4826, active.latitude, 0.00001)
    assertEquals(74.3248, active.longitude, 0.00001)
    assertEquals(8.5f, active.accuracyMeters!!, 0.01f)
    assertEquals(4.2f, active.speedMps!!, 0.01f)
    assertFalse(active.syncPending)
    assertEquals(1, repo.activeWrites.size)
    assertEquals("rider_1", repo.activeWrites.first().first)
  }

  @Test
  fun stopDutyTracking_stopsUpdatesAndBlocksAnyPostDutyWrites() = runTest(testDispatcher) {
    val env = FakeEnvironment()
    val source = FakeLocationSource()
    val repo = FakeLocationRepository()
    val tracker = RiderLocationTracker(env, source, repo, this)

    tracker.start("rider_1", "Ali Raza", "DHA")
    source.lastOnLocation?.invoke(
      RiderLocationSample(31.5, 74.3, 10f, 0f, 1_750_000_001_000L),
    )
    advanceUntilIdle()
    assertEquals(1, repo.activeWrites.size)

    tracker.stop()
    advanceUntilIdle()

    assertFalse(tracker.isActive())
    assertEquals(1, source.stopCalls)
    assertEquals(RiderLocationState.Stopped, tracker.state.value)
    assertEquals(1, repo.stopWrites.size)
    assertEquals("rider_1" to "stopped", repo.stopWrites.first())

    // Late GPS callback arriving AFTER End Duty must NOT trigger a Firestore write!
    source.lastOnLocation?.invoke(
      RiderLocationSample(31.6, 74.4, 5f, 2f, 1_750_000_009_000L),
    )
    advanceUntilIdle()
    assertEquals(1, repo.activeWrites.size)
    assertEquals(RiderLocationState.Stopped, tracker.state.value)
  }

  @Test
  fun startDutyTracking_permissionDenied_reportsPermissionDeniedAndDoesNotStartGps() = runTest(testDispatcher) {
    val env = FakeEnvironment(permissionGranted = false, gpsEnabled = true)
    val source = FakeLocationSource()
    val repo = FakeLocationRepository()
    val tracker = RiderLocationTracker(env, source, repo, this)

    val started = tracker.start("rider_1", "Ali Raza", "Gulberg")
    advanceUntilIdle()

    assertFalse(started)
    assertEquals(0, source.startCalls)
    assertTrue(tracker.state.value is RiderLocationState.PermissionDenied)
    assertEquals(listOf(Triple("rider_1", "on_duty", "permission_denied")), repo.statusWrites)
    assertTrue(repo.activeWrites.isEmpty())
  }

  @Test
  fun startDutyTracking_gpsDisabled_reportsGpsDisabledAndDoesNotStartGps() = runTest(testDispatcher) {
    val env = FakeEnvironment(permissionGranted = true, gpsEnabled = false)
    val source = FakeLocationSource()
    val repo = FakeLocationRepository()
    val tracker = RiderLocationTracker(env, source, repo, this)

    val started = tracker.start("rider_1", "Ali Raza", "Gulberg")
    advanceUntilIdle()

    assertFalse(started)
    assertEquals(0, source.startCalls)
    assertTrue(tracker.state.value is RiderLocationState.GpsDisabled)
    assertEquals(listOf(Triple("rider_1", "on_duty", "gps_disabled")), repo.statusWrites)
    assertTrue(repo.activeWrites.isEmpty())
  }

  @Test
  fun startDutyTracking_locationTimeout_reportsUnavailableWithoutFakeCoords() = runTest(testDispatcher) {
    val env = FakeEnvironment(permissionGranted = true, gpsEnabled = true)
    val source = FakeLocationSource()
    val repo = FakeLocationRepository()
    val tracker = RiderLocationTracker(
      environment = env,
      source = source,
      repository = repo,
      scope = this,
      initialFixTimeoutMillis = 5_000L,
    )

    tracker.start("rider_1", "Ali Raza", "Model Town")
    advanceTimeBy(5_100L)
    advanceUntilIdle()

    val state = tracker.state.value
    assertTrue(state is RiderLocationState.AwaitingPermissionOrSetup)
    assertTrue(repo.activeWrites.isEmpty())
    assertEquals(listOf(Triple("rider_1", "on_duty", "unavailable")), repo.statusWrites)
  }

  @Test
  fun firestoreWriteFailure_setsSyncPendingWithoutFabricatingSuccess() = runTest(testDispatcher) {
    val env = FakeEnvironment()
    val source = FakeLocationSource()
    val repo = FakeLocationRepository(shouldFailWrites = true)
    val tracker = RiderLocationTracker(env, source, repo, this)

    tracker.start("rider_1", "Ali Raza", "DHA")
    source.lastOnLocation?.invoke(
      RiderLocationSample(31.5204, 74.3587, 12f, 3.0f, 1_750_000_002_000L),
    )
    advanceUntilIdle()

    val active = tracker.state.value as RiderLocationState.Active
    assertTrue(active.syncPending)
    assertTrue(repo.activeWrites.isEmpty())
  }

  @Test
  fun invalidCoordinates_areRejectedAndNeverPersisted() = runTest(testDispatcher) {
    assertFalse(RiderLocationSample(Double.NaN, 74.0).isValid())
    assertFalse(RiderLocationSample(95.0, 74.0).isValid())
    assertFalse(RiderLocationSample(31.0, 185.0).isValid())
    assertFalse(RiderLocationSample(31.0, 74.0, accuracyMeters = -1f).isValid())
    assertFalse(RiderLocationSample(31.0, 74.0, speedMps = -2f).isValid())
    assertTrue(RiderLocationSample(31.5204, 74.3587, 10f, 0f).isValid())

    val env = FakeEnvironment()
    val source = FakeLocationSource()
    val repo = FakeLocationRepository()
    val tracker = RiderLocationTracker(env, source, repo, this)

    tracker.start("rider_1", "Ali Raza", "DHA")
    source.lastOnLocation?.invoke(RiderLocationSample(123.0, 456.0))
    advanceUntilIdle()

    assertTrue(repo.activeWrites.isEmpty())
    assertTrue(tracker.state.value !is RiderLocationState.Active)
  }

  @Test
  fun riderViewModel_startsAndStopsDutyLocationWithCorrectRiderMetadata() = runTest(testDispatcher) {
    val startArgs = mutableListOf<Triple<String, String, String?>>()
    var stopCount = 0
    val fakeLocationService = object : RiderLocationService {
      private val _s = MutableStateFlow<RiderLocationState>(RiderLocationState.Stopped)
      override val locationState: StateFlow<RiderLocationState> = _s.asStateFlow()
      override fun startDutyTracking(riderId: String, riderName: String, assignedArea: String?) {
        startArgs.add(Triple(riderId, riderName, assignedArea))
        _s.value = RiderLocationState.Active(31.48, 74.32, 1_750_000_000_000L, 6f, 2f)
      }
      override fun stopDutyTracking() {
        stopCount++
        _s.value = RiderLocationState.Stopped
      }
    }
    val fakeLocationRepo = FakeLocationRepository()
    val profile = RiderProfileDoc(uid = "r_99", fullName = "Usman Khan", assignedArea = "Johar Town", dutyStatus = "off_duty")
    val fakeProfileRepo = object : RiderRepository {
      override fun observeRiderProfile(uid: String): Flow<RiderProfileDoc?> = flowOf(profile)
      override suspend fun updateOwnDutyStatus(dutyStatus: String, loadedFullBottles: Long?) =
        Result.success(DutyPersistResult(true, true, 1_750_000_000_000L))
    }
    val fakeOpsRepo = object : RiderOperationsRepository {
      override fun observeAssignedDeliveries(riderId: String): Flow<List<DeliveryDoc>> = flowOf(emptyList())
      override fun observeAssignedOrders(riderId: String): Flow<List<OrderDoc>> = flowOf(emptyList())
      override fun observeRiderExchangeTransactions(riderId: String): Flow<List<BottleExchangeTransactionDoc>> = flowOf(emptyList())
      override suspend fun updateDeliveryStatusAndCounts(
        deliveryId: String, orderId: String?, requestedQuantity: Long, deliveryWireStatus: String,
        bottlesDelivered: Long, emptiesCollected: Long, extraFullBottles: Long,
        deliveryNote: String?, failedReason: String?, failedOtherNote: String?, deliveryPhotoUrl: String?,
      ) = Result.success(DeliveryWriteResult(true, 1L))
      override suspend fun recordBottleExchangeTransaction(
        referenceId: String, customerId: String, deliveryId: String?, orderId: String?,
        txType: String, fullDelivered: Long, emptiesReturned: Long, extraFullIssued: Long, note: String?,
      ) = Result.success(BottleTxWriteResult(referenceId))
      override suspend fun recordExtraOrEmptyBalanceUpdate(customerId: String, extraFullGiven: Long, emptiesReturned: Long) =
        Result.success(Unit)
    }

    val vm = RiderViewModel("r_99", fakeProfileRepo, fakeOpsRepo, fakeLocationService, null, fakeLocationRepo)
    vm.startDuty(loadedFullBottles = 10L)
    advanceUntilIdle()

    assertEquals(1, startArgs.size)
    assertEquals("r_99", startArgs.first().first)
    assertEquals(0, stopCount)

    vm.endDuty()
    advanceUntilIdle()

    assertEquals(1, stopCount)
    assertEquals(listOf("r_99" to "stopped"), fakeLocationRepo.stopWrites)
  }
}
