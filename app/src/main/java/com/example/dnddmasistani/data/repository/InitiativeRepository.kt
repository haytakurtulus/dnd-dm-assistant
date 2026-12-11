package com.example.dnddmasistani.data.repository

import com.example.dnddmasistani.data.model.FirestorePaths
import com.example.dnddmasistani.data.model.InitiativeEntry
import com.example.dnddmasistani.data.model.Lobby
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FieldValue
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * M9 — inisiyatif sırası lobi belgesinin içinde durur (initiativeOrder + currentTurn).
 * Lobi belgesini yalnızca DM yazabilir; herkes okuyabilir.
 */
class InitiativeRepository {

    private val db: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }

    private fun lobbyDoc(code: String) = db.collection(FirestorePaths.LOBBIES).document(code)

    /** Lobi belgesini canlı izler. */
    fun observeLobby(code: String): Flow<Lobby?> = callbackFlow {
        val registration = lobbyDoc(code).addSnapshotListener { snap, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            trySend(snap?.toObject(Lobby::class.java))
        }
        awaitClose { registration.remove() }
    }

    /** Sırayı ve sıradaki kişiyi birlikte yazar (yalnızca DM çağırır). */
    suspend fun saveOrder(code: String, order: List<InitiativeEntry>, currentTurn: Int) {
        lobbyDoc(code).update(
            mapOf("initiativeOrder" to order, "currentTurn" to currentTurn)
        ).await()
    }

    /** "Sonraki Tur": sıradaki kişi + tur sayacı birlikte (hareket hakları yenilenir). */
    suspend fun advanceTurn(code: String, currentTurn: Int) {
        lobbyDoc(code).update(
            mapOf("currentTurn" to currentTurn, "turnSerial" to FieldValue.increment(1))
        ).await()
    }

    /** R1: savaşı başlat/bitir. Başlarken sıra en baştan başlar ve herkesin hareketi yenilenir. */
    suspend fun setCombat(code: String, active: Boolean) {
        val fields = mutableMapOf<String, Any>("combatActive" to active, "turnSerial" to FieldValue.increment(1))
        if (active) fields["currentTurn"] = 0
        lobbyDoc(code).update(fields).await()
    }
}