package com.example.firebase

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.MainActivity
import com.example.R
import com.example.repositories.FirestoreRiderLocationRepository
import com.example.repositories.RiderLocationSample
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationAvailability
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

/**
 * Android Foreground Service (foregroundServiceType="location") that collects real GPS coordinates
 * via FusedLocationProviderClient ONLY while the rider is actively on duty.
 */
class RiderLocationForegroundService : Service() {

  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private var tracker: RiderLocationTracker? = null
  private var isForegroundStarted: Boolean = false

  override fun onCreate() {
    super.onCreate()
    createNotificationChannel()
    val fusedClient = LocationServices.getFusedLocationProviderClient(applicationContext)
    val firestore = FirebaseProvider.firestore(applicationContext)
    val auth = FirebaseProvider.auth()
    tracker = RiderLocationTracker(
      environment = AndroidLocationEnvironment(applicationContext),
      source = FusedLocationUpdateSource(fusedClient),
      repository = FirestoreRiderLocationRepository(firestore, auth),
      scope = serviceScope,
      onStateChanged = { RiderLocationStateHolder.update(it) },
    )
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    when (intent?.action) {
      ACTION_STOP_TRACKING -> {
        stopTrackingAndSelf()
        return START_NOT_STICKY
      }
      ACTION_START_TRACKING -> {
        val riderId = intent.getStringExtra(EXTRA_RIDER_ID).orEmpty()
        val riderName = intent.getStringExtra(EXTRA_RIDER_NAME).orEmpty()
        val assignedArea = intent.getStringExtra(EXTRA_ASSIGNED_AREA)?.takeIf { it.isNotBlank() }

        if (!promoteToForeground()) {
          stopSelf()
          return START_NOT_STICKY
        }

        val started = tracker?.start(
          riderId = riderId,
          riderName = riderName,
          assignedArea = assignedArea,
        ) ?: false

        if (!started) {
          stopForegroundSafely()
          stopSelf()
          return START_NOT_STICKY
        }
        return START_STICKY
      }
      else -> {
        stopSelf()
        return START_NOT_STICKY
      }
    }
  }

  private fun promoteToForeground(): Boolean {
    return try {
      val notification = buildTrackingNotification()
      val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
      } else {
        0
      }
      ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
      isForegroundStarted = true
      true
    } catch (se: SecurityException) {
      Log.w(TAG, "Missing location permission for foreground service", se)
      RiderLocationStateHolder.update(
        RiderLocationState.PermissionDenied(
          "Location permission is required to keep GPS tracking active during duty.",
        ),
      )
      false
    } catch (t: Throwable) {
      Log.w(TAG, "Failed to enter foreground location mode", t)
      RiderLocationStateHolder.update(
        RiderLocationState.Error("Unable to start persistent GPS tracking notification."),
      )
      false
    }
  }

  private fun stopTrackingAndSelf() {
    tracker?.stop(reasonStatus = "stopped")
    stopForegroundSafely()
    stopSelf()
  }

  private fun stopForegroundSafely() {
    if (isForegroundStarted) {
      ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
      isForegroundStarted = false
    }
  }

  override fun onDestroy() {
    tracker?.stop(reasonStatus = "stopped", notifyRepository = false)
    stopForegroundSafely()
    serviceScope.cancel()
    super.onDestroy()
  }

  override fun onBind(intent: Intent?): IBinder? = null

  private fun createNotificationChannel() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val channel = NotificationChannel(
        CHANNEL_ID,
        "Active Duty Location",
        NotificationManager.IMPORTANCE_LOW,
      ).apply {
        description = "Shown while you are on duty and sharing delivery location."
        setShowBadge(false)
      }
      getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
    }
  }

  private fun buildTrackingNotification(): Notification {
    val openAppIntent = Intent(this, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    val contentIntent = PendingIntent.getActivity(this, 0, openAppIntent, pendingFlags)

    return NotificationCompat.Builder(this, CHANNEL_ID)
      .setSmallIcon(R.mipmap.ic_launcher)
      .setContentTitle(getString(R.string.app_name))
      .setContentText("Duty GPS tracking is active")
      .setOngoing(true)
      .setPriority(NotificationCompat.PRIORITY_LOW)
      .setCategory(NotificationCompat.CATEGORY_SERVICE)
      .setContentIntent(contentIntent)
      .build()
  }

  companion object {
    private const val TAG = "RiderLocationFGS"
    const val CHANNEL_ID = "rider_location_tracking"
    private const val NOTIFICATION_ID = 4109
    const val ACTION_START_TRACKING = "com.example.action.START_RIDER_LOCATION"
    const val ACTION_STOP_TRACKING = "com.example.action.STOP_RIDER_LOCATION"
    const val EXTRA_RIDER_ID = "extra_rider_id"
    const val EXTRA_RIDER_NAME = "extra_rider_name"
    const val EXTRA_ASSIGNED_AREA = "extra_assigned_area"

    fun stop(context: Context) {
      runCatching {
        val intent = Intent(context, RiderLocationForegroundService::class.java).apply {
          action = ACTION_STOP_TRACKING
        }
        context.stopService(intent)
      }
      RiderLocationStateHolder.reset()
    }
  }
}

private class FusedLocationUpdateSource(
  private val fusedClient: FusedLocationProviderClient,
) : LocationUpdateSource {

  private var callback: LocationCallback? = null

  @Suppress("MissingPermission")
  override fun startUpdates(
    intervalMillis: Long,
    minUpdateIntervalMillis: Long,
    minDistanceMeters: Float,
    onLocation: (RiderLocationSample) -> Unit,
    onAvailabilityChanged: (available: Boolean) -> Unit,
    onError: (Throwable) -> Unit,
  ) {
    stopUpdates()

    val request = LocationRequest.Builder(Priority.PRIORITY_BALANCED_POWER_ACCURACY, intervalMillis)
      .setMinUpdateIntervalMillis(minUpdateIntervalMillis)
      .setMinUpdateDistanceMeters(minDistanceMeters)
      .setWaitForAccurateLocation(false)
      .build()

    val cb = object : LocationCallback() {
      override fun onLocationResult(result: LocationResult) {
        val loc = result.lastLocation ?: return
        onLocation(
          RiderLocationSample(
            latitude = loc.latitude,
            longitude = loc.longitude,
            accuracyMeters = if (loc.hasAccuracy()) loc.accuracy else null,
            speedMps = if (loc.hasSpeed()) loc.speed else null,
            timestampMillis = if (loc.time > 0L) loc.time else System.currentTimeMillis(),
          ),
        )
      }

      override fun onLocationAvailability(availability: LocationAvailability) {
        onAvailabilityChanged(availability.isLocationAvailable)
      }
    }

    callback = cb
    fusedClient.requestLocationUpdates(request, cb, Looper.getMainLooper())
      .addOnFailureListener { err -> onError(err) }
  }

  override fun stopUpdates() {
    callback?.let { cb ->
      runCatching { fusedClient.removeLocationUpdates(cb) }
    }
    callback = null
  }
}
