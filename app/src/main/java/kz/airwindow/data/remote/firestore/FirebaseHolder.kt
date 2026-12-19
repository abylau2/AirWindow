package kz.airwindow.data.remote.firestore

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class FirebaseHolder(private val context: Context) {
    private fun isConfigured(): Boolean = FirebaseApp.getApps(context).isNotEmpty()

    val auth: FirebaseAuth?
        get() = if (isConfigured()) runCatching { FirebaseAuth.getInstance() }.getOrNull() else null

    val firestore: FirebaseFirestore?
        get() = if (isConfigured()) runCatching { FirebaseFirestore.getInstance() }.getOrNull() else null
}
