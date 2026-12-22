package com.example.repositories

import android.content.Context
import com.example.firebase.FirebaseProvider
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.models.AdminProfileDoc
import com.example.models.FirestoreCollections
import com.example.models.RoleResolutionPolicy
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

interface AdminManagementRepository {
  fun observeAdmins(): Flow<List<AdminProfileDoc>>
  fun observeAdminProfile(uid: String): Flow<AdminProfileDoc?>
  suspend fun getAdminProfileOnce(uid: String): AdminProfileDoc?
  suspend fun ensurePrimaryOwnerRecord(user: FirebaseUser): Result<AdminProfileDoc?>
  suspend fun createAdminAccount(
    email: String,
    password: String,
    fullName: String,
    permissions: Map<String, Boolean>,
  ): Result<Unit>
  suspend fun updateAdminStatus(uid: String, newStatus: String): Result<Unit>
  suspend fun updateAdminPermissions(uid: String, permissions: Map<String, Boolean>): Result<Unit>
  suspend fun sendPasswordReset(email: String): Result<Unit>
}

class FirestoreAdminManagementRepository(
  private val context: Context,
  private val db: FirebaseFirestore = FirebaseProvider.firestore(context),
  private val auth: FirebaseAuth = FirebaseProvider.auth(),
) : AdminManagementRepository {

  private fun requireOwnerUid(): String =
    auth.currentUser?.uid ?: throw IllegalStateException("Owner authentication required.")

  private fun DocumentSnapshot.toNormalizedAdminDoc(): AdminProfileDoc? {
    if (!exists()) return null
    val doc = toObject(AdminProfileDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
      ?: return null
    return if (doc.uid.isBlank()) doc.copy(uid = id) else doc
  }

  override fun observeAdmins(): Flow<List<AdminProfileDoc>> = callbackFlow {
    val listener = db.collection(FirestoreCollections.ADMINS)
      .addSnapshotListener { snapshot, error ->
        if (error != null) {
          if (error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
            trySend(emptyList())
          } else {
            handleFirestoreError(error, OperationType.LIST, FirestoreCollections.ADMINS)
          }
          return@addSnapshotListener
        }
        val list = snapshot?.documents?.mapNotNull { it.toNormalizedAdminDoc() } ?: emptyList()
        trySend(list)
      }
    awaitClose { listener.remove() }
  }

  override fun observeAdminProfile(uid: String): Flow<AdminProfileDoc?> = callbackFlow {
    if (uid.isBlank()) {
      trySend(null)
      close()
      return@callbackFlow
    }
    val path = "${FirestoreCollections.ADMINS}/$uid"
    val listener = db.collection(FirestoreCollections.ADMINS).document(uid)
      .addSnapshotListener { snapshot, error ->
        if (error != null) {
          if (error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
            trySend(null)
          } else {
            handleFirestoreError(error, OperationType.GET, path)
          }
          return@addSnapshotListener
        }
        trySend(snapshot?.toNormalizedAdminDoc())
      }
    awaitClose { listener.remove() }
  }

  override suspend fun getAdminProfileOnce(uid: String): AdminProfileDoc? = try {
    if (uid.isBlank()) null
    else {
      db.collection(FirestoreCollections.ADMINS)
        .document(uid)
        .get()
        .await()
        .toNormalizedAdminDoc()
    }
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleFirestoreError(e, OperationType.GET, "${FirestoreCollections.ADMINS}/$uid")
    null
  }

  override suspend fun ensurePrimaryOwnerRecord(user: FirebaseUser): Result<AdminProfileDoc?> {
    val uid = user.uid
    val path = "${FirestoreCollections.ADMINS}/$uid"
    return try {
      val docRef = db.collection(FirestoreCollections.ADMINS).document(uid)
      val existing = docRef.get().await().toNormalizedAdminDoc()
      if (existing != null) {
        return Result.success(existing)
      }

      val normalizedEmail = user.email?.trim().orEmpty()
      val isPrimaryOwnerCandidate = RoleResolutionPolicy.isPrimaryOwnerBootstrapCandidate(
        uid = uid,
        email = normalizedEmail,
        isEmailVerified = user.isEmailVerified,
      )

      if (!isPrimaryOwnerCandidate) {
        return Result.success(null)
      }

      val displayName = user.displayName?.trim()?.take(100).takeUnless { it.isNullOrBlank() }
        ?: normalizedEmail.substringBefore("@").take(100).takeUnless { it.isBlank() }
        ?: "Plant Owner"

      val ownerAdminDoc = AdminProfileDoc(
        uid = uid,
        fullName = displayName,
        email = normalizedEmail,
        role = "owner",
        accountStatus = "active",
        permissions = RoleResolutionPolicy.FULL_OWNER_PERMISSIONS,
      )
      // Server-side firestore.rules enforces isPrimaryOwner()/isTrustedBootstrapOwner() on this write.
      docRef.set(ownerAdminDoc).await()
      val verifiedDoc = docRef.get().await().toNormalizedAdminDoc()
      Result.success(verifiedDoc)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  override suspend fun createAdminAccount(
    email: String,
    password: String,
    fullName: String,
    permissions: Map<String, Boolean>,
  ): Result<Unit> {
    var secondaryApp: FirebaseApp? = null
    return try {
      requireOwnerUid()
      require(email.isNotBlank() && password.length >= 6 && fullName.isNotBlank()) {
        "Valid email, password (min 6 chars), and full name are required."
      }

      val options = FirebaseApp.getInstance().options
      val secondaryAppName = "secondary_admin_creator_${System.currentTimeMillis()}"
      secondaryApp = try {
        FirebaseApp.initializeApp(context, options, secondaryAppName)
      } catch (_: Exception) {
        FirebaseApp.getInstance(secondaryAppName)
      }
      val secondaryAuth = FirebaseAuth.getInstance(secondaryApp)

      val authResult = secondaryAuth.createUserWithEmailAndPassword(email.trim(), password).await()
      val uid = authResult.user?.uid ?: throw IllegalStateException("Failed to generate admin UID.")
      secondaryAuth.signOut()

      val adminDoc = AdminProfileDoc(
        uid = uid,
        fullName = fullName.trim(),
        email = email.trim(),
        role = "admin",
        accountStatus = "active",
        permissions = permissions,
      )

      db.collection(FirestoreCollections.ADMINS).document(uid).set(adminDoc).await()
      db.collection(FirestoreCollections.USERS).document(uid).set(
        mapOf(
          "uid" to uid,
          "fullName" to fullName.trim(),
          "email" to email.trim(),
          "role" to "admin",
          "accountStatus" to "active",
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()

      Result.success(Unit)
    } catch (e: Exception) {
      if (e is CancellationException) throw e
      handleFirestoreError(e, OperationType.CREATE, FirestoreCollections.ADMINS)
      Result.failure(e)
    } finally {
      runCatching { secondaryApp?.delete() }
    }
  }

  override suspend fun updateAdminStatus(uid: String, newStatus: String): Result<Unit> = try {
    requireOwnerUid()
    db.collection(FirestoreCollections.ADMINS).document(uid)
      .update(mapOf("accountStatus" to newStatus, "updatedAt" to FieldValue.serverTimestamp()))
      .await()
    db.collection(FirestoreCollections.USERS).document(uid)
      .update(mapOf("accountStatus" to newStatus, "updatedAt" to FieldValue.serverTimestamp()))
      .await()
    Result.success(Unit)
  } catch (e: Exception) {
    if (e is CancellationException) throw e
    handleFirestoreError(e, OperationType.UPDATE, "${FirestoreCollections.ADMINS}/$uid")
    Result.failure(e)
  }

  override suspend fun updateAdminPermissions(uid: String, permissions: Map<String, Boolean>): Result<Unit> = try {
    requireOwnerUid()
    db.collection(FirestoreCollections.ADMINS).document(uid)
      .update(mapOf("permissions" to permissions, "updatedAt" to FieldValue.serverTimestamp()))
      .await()
    Result.success(Unit)
  } catch (e: Exception) {
    if (e is CancellationException) throw e
    handleFirestoreError(e, OperationType.UPDATE, "${FirestoreCollections.ADMINS}/$uid")
    Result.failure(e)
  }

  override suspend fun sendPasswordReset(email: String): Result<Unit> = try {
    requireOwnerUid()
    auth.sendPasswordResetEmail(email.trim()).await()
    Result.success(Unit)
  } catch (e: Exception) {
    if (e is CancellationException) throw e
    Result.failure(e)
  }
}
