package com.example.dnddmasistani.data.repository

import com.example.dnddmasistani.data.model.DmSecret
import com.example.dnddmasistani.data.model.FirestorePaths
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID

/**
 * M6 — DM'e özel gizli katman (dmSecrets) ve tetikleyici sonuçları.
 * Güvenlik kuralı: dmSecrets'ı yalnızca DM okuyup yazabilir.
 */
class GmRepository {

    private val db: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }

    private fun lobbyRef(code: String): DocumentReference =
        db.collection(FirestorePaths.LOBBIES).document(code)

    private fun mapRef(code: String, mapId: String): DocumentReference =
        lobbyRef(code).collection(FirestorePaths.MAPS).document(mapId)

    private fun secretsRef(code: String, mapId: String) =
        mapRef(code, mapId).collection(FirestorePaths.DM_SECRETS)

    fun observeSecrets(code: String, mapId: String): Flow<List<DmSecret>> = callbackFlow {
        val reg = secretsRef(code, mapId).addSnapshotListener { snap, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            trySend(snap?.toObjects(DmSecret::class.java).orEmpty())
        }
        awaitClose { reg.remove() }
    }

    /** Hücre notu + tetikleyiciyi kaydeder (belge kimliği "x_y"). */
    suspend fun saveSecret(code: String, mapId: String, secret: DmSecret) {
        secretsRef(code, mapId).document(secret.cellKey).set(secret).await()
    }

    suspend fun deleteSecret(code: String, mapId: String, cellKey: String) {
        secretsRef(code, mapId).document(cellKey).delete().await()
    }

    suspend fun setTriggered(code: String, mapId: String, cellKey: String, triggered: Boolean) {
        secretsRef(code, mapId).document(cellKey).update("isTriggered", triggered).await()
    }

    /** REVEAL_NPC: gizli NPC'yi oyunculara görünür yapar. */
    suspend fun revealNpc(code: String, mapId: String, npcTokenId: String) {
        mapRef(code, mapId).update(FieldPath.of("tokens", npcTokenId, "isHidden"), false).await()
    }

    /** SHOW_MESSAGE: yeni broadcastId ile mesaj yazılır; oyuncu cihazları dialog açar. */
    suspend fun broadcastMessage(code: String, message: String) {
        lobbyRef(code).update(
            mapOf(
                "broadcastMessage" to message,
                "broadcastId" to UUID.randomUUID().toString()
            )
        ).await()
    }
}
