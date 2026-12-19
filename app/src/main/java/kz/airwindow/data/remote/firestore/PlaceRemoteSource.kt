package kz.airwindow.data.remote.firestore

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await
import kz.airwindow.domain.model.AppError
import kz.airwindow.domain.model.AppException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PlaceRemoteSource @Inject constructor(
    private val firebase: FirebaseHolder,
) {
    private fun collection(uid: String) =
        firebase.firestore?.collection("users")?.document(uid)?.collection("places")

    suspend fun fetchAll(uid: String): List<Pair<String, PlaceDoc>> {
        val col = collection(uid) ?: throw AppException(AppError.FirebaseNotConfigured)
        val snapshot = col.get().await()
        return snapshot.documents.mapNotNull { doc ->
            doc.toObject(PlaceDoc::class.java)?.let { doc.id to it }
        }
    }

    suspend fun set(uid: String, placeId: String, doc: PlaceDoc) {
        val col = collection(uid) ?: throw AppException(AppError.FirebaseNotConfigured)
        col.document(placeId).set(doc, SetOptions.merge()).await()
    }

    suspend fun delete(uid: String, placeId: String) {
        val col = collection(uid) ?: throw AppException(AppError.FirebaseNotConfigured)
        col.document(placeId).delete().await()
    }

    suspend fun saveFcmToken(uid: String, token: String) {
        val db = firebase.firestore ?: return
        db.collection("users").document(uid)
            .collection("tokens").document(token)
            .set(mapOf("updatedAt" to com.google.firebase.Timestamp.now()))
            .await()
    }
}
