package com.example.firebase

/**
 * Foundation interfaces for Firebase Cloud Messaging (push notifications)
 * and Firebase Storage (profile/attachment uploads).
 *
 * These services are not automatically provisioned in this environment;
 * enable them in Firebase Console before attaching live implementations.
 */
interface NotificationTokenService {
  suspend fun registerDeviceToken(uid: String, token: String): Result<Unit>
  suspend fun clearDeviceToken(uid: String): Result<Unit>
}

interface MediaStorageService {
  suspend fun uploadProfileImage(uid: String, localUriString: String): Result<String>
}

class UnconfiguredNotificationTokenService : NotificationTokenService {
  override suspend fun registerDeviceToken(uid: String, token: String): Result<Unit> =
    Result.failure(UnsupportedOperationException("Push notifications are currently unavailable."))

  override suspend fun clearDeviceToken(uid: String): Result<Unit> =
    Result.success(Unit)
}

class UnconfiguredMediaStorageService : MediaStorageService {
  override suspend fun uploadProfileImage(uid: String, localUriString: String): Result<String> =
    Result.failure(UnsupportedOperationException("Media upload is currently unavailable."))
}
