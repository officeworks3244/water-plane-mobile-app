package com.example.firebase

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

/**
 * Persists first-time notification permission onboarding state per authenticated UID and
 * tracks whether the official Android 13+ system prompt has already been shown on this install.
 */
object NotificationPermissionState {
  internal const val PREFS_NAME = "aquaflow_notif_permission_prefs"
  private const val KEY_ONBOARDED_UIDS = "onboarded_uids"
  private const val KEY_SYSTEM_PROMPT_REQUESTED = "system_prompt_requested"

  fun isPermissionGranted(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
    return ContextCompat.checkSelfPermission(
      context,
      Manifest.permission.POST_NOTIFICATIONS,
    ) == PackageManager.PERMISSION_GRANTED
  }

  fun hasCompletedOnboarding(context: Context, uid: String?): Boolean {
    val cleanUid = uid?.trim().orEmpty()
    if (cleanUid.isEmpty()) return false
    val set = prefs(context).getStringSet(KEY_ONBOARDED_UIDS, emptySet()).orEmpty()
    return cleanUid in set
  }

  fun markOnboardingCompleted(context: Context, uid: String?) {
    val cleanUid = uid?.trim().orEmpty()
    if (cleanUid.isEmpty()) return
    val current = prefs(context).getStringSet(KEY_ONBOARDED_UIDS, emptySet()).orEmpty().toMutableSet()
    current.add(cleanUid)
    prefs(context).edit().putStringSet(KEY_ONBOARDED_UIDS, current).apply()
  }

  fun hasRequestedSystemPermission(context: Context): Boolean =
    prefs(context).getBoolean(KEY_SYSTEM_PROMPT_REQUESTED, false)

  fun markSystemPermissionRequested(context: Context) {
    prefs(context).edit().putBoolean(KEY_SYSTEM_PROMPT_REQUESTED, true).apply()
  }

  fun shouldShowOnboardingDialog(context: Context, uid: String?): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
    if (isPermissionGranted(context)) return false
    if (uid.isNullOrBlank()) return false
    return !hasCompletedOnboarding(context, uid)
  }

  fun shouldOpenSettingsDirectly(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
    if (isPermissionGranted(context)) return false
    if (!hasRequestedSystemPermission(context)) return false
    val activity = context.findActivity() ?: return false
    return !ActivityCompat.shouldShowRequestPermissionRationale(
      activity,
      Manifest.permission.POST_NOTIFICATIONS,
    )
  }

  fun openAppNotificationSettings(context: Context) {
    val notifIntent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
      putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    val launched = runCatching {
      context.startActivity(notifIntent)
    }.isSuccess
    if (!launched) {
      runCatching {
        val fallback = Intent(
          Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
          Uri.fromParts("package", context.packageName, null),
        ).apply {
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(fallback)
      }
    }
  }

  fun clearForTest(context: Context) {
    prefs(context).edit().clear().apply()
  }

  private fun prefs(context: Context) =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
  }
}
