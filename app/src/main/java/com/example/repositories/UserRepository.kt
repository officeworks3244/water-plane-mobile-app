package com.example.repositories

import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.models.FirestoreCollections
import com.example.models.RoleResolutionPolicy
import com.example.models.UserDocument
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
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
 * Manages users/{uid} documents in Firestore.
 * Role assignment is strictly enforced by firestore.rules and authoritative admins/{uid} records:
 * - Standard public registration always initializes role = "customer".
 * - Owner/Admin roles are resolved exclusively from verified admins/{uid} authorization records.
 */
class UserRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth,
) {

  private fun requireUserId(): String =
    auth.currentUser?.uid
      ?: throw IllegalStateException("User must be authenticated before accessing user records.")

  fun observeCurrentUserProfile(uid: String): Flow<UserDocument?> = flow {
    val path = "${FirestoreCollections.USERS}/$uid"
    emitAll(
      db.collection(FirestoreCollections.USERS).document(uid)
        .snapshots()
        .map { snapshot ->
          snapshot.toObject(UserDocument::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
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

  suspend fun ensureUserDocument(
    user: FirebaseUser,
    preferredName: String? = null,
    verifiedAdminRole: String? = null,
    createIfMissing: Boolean = true,
  ): Result<UserDocument> {
    val uid = user.uid
    val path = "${FirestoreCollections.USERS}/$uid"
    val normalizedAdminRole = verifiedAdminRole?.trim()?.lowercase()
      ?.takeIf { it == "owner" || it == "admin" }
    return try {
      val docRef = db.collection(FirestoreCollections.USERS).document(uid)
      val existing = docRef.get().await()
      if (existing.exists()) {
        val doc = existing.toObject(UserDocument::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          ?: UserDocument(uid = uid, email = user.email.orEmpty())

        val resolvedRole = RoleResolutionPolicy.resolveEffectiveUserRole(
          existingUserRole = doc.role,
          verifiedAdminRole = normalizedAdminRole,
        )

        // If an active admins/{uid} record exists, repair any stale user role/status (e.g. "customer" -> "owner").
        if (normalizedAdminRole != null &&
          (!doc.role.equals(resolvedRole, ignoreCase = true) ||
            !doc.accountStatus.equals("active", ignoreCase = true))
        ) {
          docRef.update(
            mapOf(
              "role" to resolvedRole,
              "accountStatus" to "active",
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          ).await()
          return Result.success(doc.copy(role = resolvedRole, accountStatus = "active"))
        }

        // Fail-closed: an editable users/{uid} doc claiming owner/admin without an active admins/{uid}
        // authorization record resolves to "customer" instead of granting privileged access.
        if (!doc.role.equals(resolvedRole, ignoreCase = true)) {
          return Result.success(doc.copy(role = resolvedRole))
        }

        return Result.success(doc)
      }

      val email = user.email?.trim().orEmpty().ifEmpty { "$uid@aquaflow.local" }
      val displayName = preferredName?.trim()?.take(100).takeUnless { it.isNullOrBlank() }
        ?: user.displayName?.trim()?.take(100).takeUnless { it.isNullOrBlank() }
        ?: email.substringBefore("@").ifBlank { "Water Shop User" }

      val role = normalizedAdminRole ?: "customer"

      if (!createIfMissing && normalizedAdminRole == null) {
        return Result.success(
          UserDocument(
            uid = uid,
            fullName = displayName,
            email = email,
            role = "customer",
            accountStatus = "active",
            profileImageUrl = user.photoUrl?.toString(),
          ),
        )
      }

      val payload = mapOf(
        "uid" to uid,
        "fullName" to displayName,
        "email" to email,
        "role" to role,
        "accountStatus" to "active",
        "profileImageUrl" to user.photoUrl?.toString(),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
      ).filterValues { it != null }

      docRef.set(payload).await()
      Result.success(
        UserDocument(
          uid = uid,
          fullName = displayName,
          email = email,
          role = role,
          accountStatus = "active",
          profileImageUrl = user.photoUrl?.toString(),
        ),
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun updateOwnProfile(fullName: String, profileImageUrl: String? = null): Result<Unit> {
    var path = FirestoreCollections.USERS
    return try {
      val uid = requireUserId()
      val cleanName = fullName.trim()
      require(cleanName.length in 1..100) { "Full name must be between 1 and 100 characters." }
      path = "${FirestoreCollections.USERS}/$uid"
      val updates = mutableMapOf<String, Any>(
        "fullName" to cleanName,
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      if (profileImageUrl != null && profileImageUrl.length <= 500) {
        updates["profileImageUrl"] = profileImageUrl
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
}
