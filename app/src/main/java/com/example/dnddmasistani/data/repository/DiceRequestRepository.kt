package com.example.dnddmasistani.data.repository

import com.example.dnddmasistani.data.model.DiceRequest
import com.example.dnddmasistani.data.model.DiceRequestStatus
import com.example.dnddmasistani.data.model.FirestorePaths
import com.example.dnddmasistani.data.model.Lobby
import com.example.dnddmasistani.data.model.Player
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * M8 — zar isteği belgeleriyle konuşan sınıf.
 * Firestore yolu: lobbies/{code}/diceRequests/{requestId}
 */
class DiceRequestRepository {

    private val db: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }

    private fun lobbyDoc(code: String) = db.collection(FirestorePaths.LOBBIES).document(code)
    private fun requests(code: String) = lobbyDoc(code).collection(FirestorePaths.DICE_REQUESTS)

    suspend fun getLobby(code: String): Lobby? =
        lobbyDoc(code).get().await().toObject(Lobby::class.java)

    /** Lobideki oyuncular (DM'in zar isteği göndereceği kişiler). */
    fun observePlayers(code: String): Flow<List<Player>> = callbackFlow {
        val registration = lobbyDoc(code).collection(FirestorePaths.PLAYERS)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                trySend(snap?.toObjects(Player::class.java) ?: emptyList())
            }
        awaitClose { registration.remove() }
    }

    /** DM: lobideki tüm zar isteklerini görür. */
    fun observeRequestsForDm(code: String): Flow<List<DiceRequest>> = callbackFlow {
        val registration = requests(code).addSnapshotListener { snap, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            trySend((snap?.toObjects(DiceRequest::class.java) ?: emptyList()).newestFirst())
        }
        awaitClose { registration.remove() }
    }

    /**
     * Oyuncu: yalnızca kendine gelen istekler.
     * whereEqualTo("targetPlayerId", uid) güvenlik kuralı gereği ZORUNLUDUR.
     * (Sıralamayı sunucuda değil, aşağıda cihazda yapıyoruz; böylece ekstra indeks gerekmez.)
     */
    fun observeRequestsForPlayer(code: String, uid: String): Flow<List<DiceRequest>> = callbackFlow {
        val registration = requests(code).whereEqualTo("targetPlayerId", uid)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                trySend((snap?.toObjects(DiceRequest::class.java) ?: emptyList()).newestFirst())
            }
        awaitClose { registration.remove() }
    }

    /** DM yeni bir zar isteği oluşturur. */
    suspend fun sendRequest(code: String, request: DiceRequest) {
        requests(code).add(request).await()
    }

    /** Oyuncu ham zar sonucunu yazar (bonus EKLENMEZ). */
    suspend fun complete(code: String, requestId: String, value: Int, detail: String? = null) {
        val doc = requests(code).document(requestId)
        val base = mapOf("status" to DiceRequestStatus.COMPLETED, "resultValue" to value)
        if (detail == null) {
            doc.update(base).await()
            return
        }
        try {
            doc.update(base + ("resultDetail" to detail)).await()
        } catch (e: FirebaseFirestoreException) {
            // Konsoldaki kurallar henüz resultDetail'e izin vermiyorsa yalnızca sonucu gönder.
            if (e.code != FirebaseFirestoreException.Code.PERMISSION_DENIED) throw e
            doc.update(base).await()
        }
    }

    /** Süresi dolan isteği EXPIRED yapar. */
    suspend fun expire(code: String, requestId: String) {
        requests(code).document(requestId).update("status", DiceRequestStatus.EXPIRED).await()
    }

    private fun List<DiceRequest>.newestFirst(): List<DiceRequest> =
        sortedByDescending { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
}

/** Bu cihazın her isteği ilk gördüğü an (cihaz saatiyle). Saat farkına karşı kullanılır. */
private val firstSeenMs = java.util.concurrent.ConcurrentHashMap<String, Long>()

/**
 * İsteğin kalan süresi (saniye). Süre yoksa null. Sunucu zamanı henüz gelmediyse tam süre sayılır.
 *
 * Cihaz saati sunucudan ilerideyse sunucunun `createdAt`'i geçmişte görünür ve istek gelir gelmez
 * süresi dolmuş sayılabilirdi. Bu yüzden başlangıç = max(sunucu zamanı, bu cihazın isteği ilk gördüğü an).
 * Sonuç hiçbir zaman toplam süreden büyük olmaz (cihaz saati geride kalırsa).
 */
fun DiceRequest.remainingSeconds(nowMs: Long): Long? {
    val timeout = timeoutSeconds ?: return null
    val created = createdAt?.toDate()?.time ?: return timeout.toLong()
    val seen = if (id.isBlank()) nowMs else firstSeenMs.getOrPut(id) { nowMs }
    val start = maxOf(created, seen)
    return (timeout - (nowMs - start) / 1000).coerceAtMost(timeout.toLong())
}

/** Bekleyen ve süresi dolmuş mu? */
fun DiceRequest.isTimedOut(nowMs: Long): Boolean =
    status == DiceRequestStatus.PENDING && (remainingSeconds(nowMs) ?: 1L) <= 0L

/** 75 -> "1:15" */
fun formatSeconds(totalSeconds: Long): String {
    val s = totalSeconds.coerceAtLeast(0)
    return "${s / 60}:${(s % 60).toString().padStart(2, '0')}"
}