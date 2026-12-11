package com.example.dnddmasistani.data.repository

import com.example.dnddmasistani.data.model.FirestorePaths
import com.example.dnddmasistani.data.model.LogEntry
import com.example.dnddmasistani.data.model.LogKind
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * Oturum günlüğü: lobbies/{code}/log. Yalnızca DM cihazı yazar/okur (güvenlik kuralı).
 * Günlük yardımcı bir özellik: yazma başarısız olursa (ör. kurallar yayınlanmamış) oyun etkilenmez.
 */
class SessionLogRepository {

    private val db: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }

    private fun log(code: String) =
        db.collection(FirestorePaths.LOBBIES).document(code).collection(FirestorePaths.LOG)

    /** Satır ekler; hata olursa false döner (çağıran oyunu durdurmaz). */
    suspend fun add(code: String, text: String, kind: String = LogKind.EVENT): Boolean =
        runCatching { log(code).add(LogEntry(text = text, kind = kind)).await() }.isSuccess

    /** En yeni 200 satır, yeniden eskiye. */
    fun observe(code: String): Flow<List<LogEntry>> = callbackFlow {
        val reg = log(code).orderBy("createdAt", Query.Direction.DESCENDING).limit(200)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                trySend(snap?.toObjects(LogEntry::class.java).orEmpty())
            }
        awaitClose { reg.remove() }
    }

    suspend fun delete(code: String, id: String) {
        log(code).document(id).delete().await()
    }
}
