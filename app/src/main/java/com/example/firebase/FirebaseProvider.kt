package com.example.firebase

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

/**
 * Centralized Firebase dependency boundary.
 * Always connects to the provisioned named Firestore database ID from firebase_applet_config.xml
 * rather than the unprovisioned (default) database.
 */
object FirebaseProvider {

  fun auth(): FirebaseAuth = Firebase.auth

  fun firestore(context: Context): FirebaseFirestore {
    val dbId = context.applicationContext.getString(R.string.firestore_database_id)
    return FirebaseFirestore.getInstance(dbId)
  }
}
