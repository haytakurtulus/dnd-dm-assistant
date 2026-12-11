package com.example.dnddmasistani.data.repository

import com.example.dnddmasistani.data.model.FirestorePaths
import com.example.dnddmasistani.data.model.GameCharacter
import com.example.dnddmasistani.data.model.Lobby
import com.example.dnddmasistani.data.model.Player
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * M7 (ve M9 hızlı ekleme) — karakter belgeleriyle konuşan sınıf.
 * Firestore yolu: lobbies/{code}/characters/{characterId}
 *
 * Ekranlar Firestore'u doğrudan çağırmaz; hep bu sınıf üzerinden çağırır.
 */
class CharacterRepository {

    // `lazy`: google-services.json yokken uygulama açılışta çökmesin.
    private val db: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }

    private fun lobbyDoc(code: String) = db.collection(FirestorePaths.LOBBIES).document(code)
    private fun characters(code: String) = lobbyDoc(code).collection(FirestorePaths.CHARACTERS)

    suspend fun getLobby(code: String): Lobby? =
        lobbyDoc(code).get().await().toObject(Lobby::class.java)

    suspend fun getPlayer(code: String, uid: String): Player? =
        lobbyDoc(code).collection(FirestorePaths.PLAYERS).document(uid)
            .get().await().toObject(Player::class.java)

    /**
     * Oyuncunun kendi karakterinin id'sini bulur:
     * önce players/{uid}.assignedCharacterId, yoksa ownerPlayerId == uid olan karakter.
     */
    suspend fun findMyCharacterId(code: String, uid: String): String? {
        val assigned = getPlayer(code, uid)?.assignedCharacterId
        if (!assigned.isNullOrBlank()) return assigned
        val snap = characters(code).whereEqualTo("ownerPlayerId", uid).limit(1).get().await()
        return snap.documents.firstOrNull()?.id
    }

    /** Tek karakteri canlı izler. Akış kapanınca dinleyici de kaldırılır (awaitClose). */
    fun observeCharacter(code: String, id: String): Flow<GameCharacter?> = callbackFlow {
        val registration = characters(code).document(id).addSnapshotListener { snap, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            trySend(snap?.toObject(GameCharacter::class.java))
        }
        awaitClose { registration.remove() }
    }

    /** Lobideki tüm karakterleri canlı izler (inisiyatif hızlı ekleme için). */
    fun observeCharacters(code: String): Flow<List<GameCharacter>> = callbackFlow {
        val registration = characters(code).addSnapshotListener { snap, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            trySend(snap?.toObjects(GameCharacter::class.java) ?: emptyList())
        }
        awaitClose { registration.remove() }
    }

    /**
     * Yeni karakter oluşturur ve yeni belgenin id'sini döndürür.
     * [assignToPlayerId] doluysa oyuncunun players belgesine assignedCharacterId yazılır.
     */
    suspend fun createCharacter(
        code: String,
        character: GameCharacter,
        assignToPlayerId: String?
    ): String {
        val ref = characters(code).document()
        ref.set(character).await()
        if (assignToPlayerId != null) {
            lobbyDoc(code).collection(FirestorePaths.PLAYERS).document(assignToPlayerId)
                .update("assignedCharacterId", ref.id).await()
        }
        return ref.id
    }

    /** Form alanlarını günceller (HP/durum/fotoğraf alanlarına dokunmaz, yalnızca hpCurrent'ı sınırlar). */
    suspend fun updateSheet(code: String, id: String, c: GameCharacter) {
        characters(code).document(id).update(
            mapOf(
                "name" to c.name,
                "charClass" to c.charClass,
                "level" to c.level,
                "ac" to c.ac,
                "hpMax" to c.hpMax,
                "speed" to c.speed,
                "hpCurrent" to c.hpCurrent,
                "stats" to c.stats
            )
        ).await()
    }

    suspend fun updateHp(code: String, id: String, hp: Int) {
        characters(code).document(id).update("hpCurrent", hp).await()
    }

    suspend fun updateConditions(code: String, id: String, conditions: List<String>) {
        characters(code).document(id).update("conditions", conditions).await()
    }

    /**
     * Paket A — Uzun Dinlenme (DM): lobideki tüm karakterlerin canı dolar, "Bilinçsiz" durumu kalkar.
     * Diğer durumlar (ör. Zehirlenmiş) DM'in kararıdır, otomatik silinmez. Tek toplu yazma (batch).
     */
    suspend fun longRest(code: String, list: List<GameCharacter>) {
        if (list.isEmpty()) return
        val batch = db.batch()
        list.forEach { c ->
            batch.update(
                characters(code).document(c.id),
                mapOf("hpCurrent" to c.hpMax, "conditions" to c.conditions.filter { it != "Bilinçsiz" })
            )
        }
        batch.commit().await()
    }

    suspend fun updateAvatar(code: String, id: String, base64: String) {
        characters(code).document(id).update("avatarBase64", base64).await()
    }

    suspend fun updatePhotoPath(code: String, id: String, path: String) {
        characters(code).document(id).update("localPhotoUri", path).await()
    }
}