package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

/**
 * Guards Firebase access when google-services.json is absent (e.g. clean GitHub CI builds),
 * preventing IllegalStateException crashes on app launch while keeping full cloud sync
 * whenever FirebaseApp is initialized.
 */
fun isFirebaseInitialized(context: Context? = null): Boolean = try {
    if (context != null) {
        FirebaseApp.getApps(context.applicationContext).isNotEmpty()
    } else {
        FirebaseApp.getInstance()
        true
    }
} catch (_: Throwable) {
    false
}

fun safeFirebaseAuth(context: Context? = null): FirebaseAuth? {
    if (!isFirebaseInitialized(context)) return null
    return try {
        Firebase.auth
    } catch (_: Throwable) {
        null
    }
}

fun safeFirestore(context: Context): FirebaseFirestore? {
    if (!isFirebaseInitialized(context)) return null
    return try {
        val dbId = context.applicationContext.getString(R.string.firestore_database_id)
        if (dbId.isNotBlank()) {
            FirebaseFirestore.getInstance(dbId)
        } else {
            FirebaseFirestore.getInstance()
        }
    } catch (_: Throwable) {
        null
    }
}
