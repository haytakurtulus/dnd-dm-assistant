package com.example.dnddmasistani.data.repository

import android.content.Context
import android.util.Base64
import com.example.dnddmasistani.data.model.CustomTileData
import com.example.dnddmasistani.data.model.FirestorePaths
import com.example.dnddmasistani.data.model.GameCharacter
import com.example.dnddmasistani.data.model.GameMap
import com.example.dnddmasistani.data.model.MapImageData
import com.example.dnddmasistani.data.model.Player
import com.example.dnddmasistani.data.model.Token
import com.example.dnddmasistani.data.model.TokenType
import com.example.dnddmasistani.data.model.cellKey
import com.example.dnddmasistani.data.tiles.MapImages
import com.example.dnddmasistani.data.tiles.TileImages
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * M5 — Oyun masası işlemleri: harita/oyuncu dinleme, token taşıma, sis açma, NPC ekleme.
 *
 * KOTA KURALI: moveToken() yalnızca parmak kalkınca (onDragEnd) çağrılır;
 * sürükleme sırasında Firestore'a hiç yazılmaz.
 */
class BoardRepository {

    private val db: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }

    private fun lobbyRef(code: String): DocumentReference =
        db.collection(FirestorePaths.LOBBIES).document(code)

    private fun mapRef(code: String, mapId: String): DocumentReference =
        lobbyRef(code).collection(FirestorePaths.MAPS).document(mapId)

    // ---------------- Dinleyiciler ----------------

    fun observeMap(code: String, mapId: String): Flow<GameMap?> = callbackFlow {
        val reg = mapRef(code, mapId).addSnapshotListener { snap, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            trySend(snap?.toObject(GameMap::class.java))
        }
        awaitClose { reg.remove() }
    }

    fun observePlayer(code: String, uid: String): Flow<Player?> = callbackFlow {
        val reg = lobbyRef(code).collection(FirestorePaths.PLAYERS).document(uid)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                trySend(snap?.toObject(Player::class.java))
            }
        awaitClose { reg.remove() }
    }

    // ---------------- Tokenlar ----------------

    /** Token bırakıldığında TEK yazma. Alan yolu: tokens.<tokenId> */
    suspend fun moveToken(code: String, mapId: String, tokenId: String, token: Token) {
        mapRef(code, mapId).update(FieldPath.of("tokens", tokenId), token).await()
    }

    /** DM yeni NPC tokenı ekler. Anahtar: npc_<uuid>. */
    suspend fun addNpc(
        code: String, mapId: String, name: String, hidden: Boolean, x: Int, y: Int,
        hp: Int? = null, ac: Int? = null, templateId: String? = null
    ) {
        val id = "npc_" + java.util.UUID.randomUUID().toString()
        val token = Token(
            name = name, type = TokenType.NPC, x = x, y = y, isHidden = hidden,
            hpMax = hp, hpCurrent = hp, ac = ac, templateId = templateId
        )
        mapRef(code, mapId).update(FieldPath.of("tokens", id), token).await()
    }

    /** DM: NPC'nin mevcut canı (tek alan yazılır). */
    suspend fun setNpcHp(code: String, mapId: String, tokenId: String, hp: Int) {
        mapRef(code, mapId).update(FieldPath.of("tokens", tokenId, "hpCurrent"), hp).await()
    }

    /** DM: NPC'nin maks. canı ve AC'si (can girilince mevcut can da dolar). */
    suspend fun setNpcStats(code: String, mapId: String, tokenId: String, hp: Int?, ac: Int?) {
        mapRef(code, mapId).update(
            FieldPath.of("tokens", tokenId, "hpMax"), hp,
            FieldPath.of("tokens", tokenId, "hpCurrent"), hp,
            FieldPath.of("tokens", tokenId, "ac"), ac
        ).await()
    }

    suspend fun deleteToken(code: String, mapId: String, tokenId: String) {
        mapRef(code, mapId).update(FieldPath.of("tokens", tokenId), FieldValue.delete()).await()
    }

    suspend fun setTokenHidden(code: String, mapId: String, tokenId: String, hidden: Boolean) {
        mapRef(code, mapId).update(FieldPath.of("tokens", tokenId, "isHidden"), hidden).await()
    }

    /**
     * Oyuncunun atanmış karakteri var ama haritada tokenı yoksa (harita sonradan yüklendiyse)
     * kendi tokenını oluşturur. Kurallar: oyuncu yalnızca tokens.<kendi uid> yazabilir.
     */
    suspend fun createOwnTokenIfMissing(code: String, mapId: String, uid: String, player: Player) {
        val characterId = player.assignedCharacterId ?: return
        val ch = lobbyRef(code).collection(FirestorePaths.CHARACTERS).document(characterId)
            .get().await().toObject(GameCharacter::class.java)
        val token = Token(
            name = ch?.name?.ifBlank { player.displayName } ?: player.displayName,
            type = TokenType.PC, refId = characterId
        )
        // Transaction: sunucudan okur; token zaten varsa (konumu bozulmasın) hiçbir şey yazmaz.
        // Yeni token haritanın başlangıç noktasına konur.
        val ref = mapRef(code, mapId)
        db.runTransaction<Boolean> { tr ->
            val map = tr.get(ref).toObject(GameMap::class.java)
            if (map != null && !map.tokens.containsKey(uid)) {
                val (sx, sy) = map.startXY()
                tr.update(ref, FieldPath.of("tokens", uid), token.copy(x = sx, y = sy))
            }
            true
        }.await()
    }

    // ---------------- Sis ----------------

    /** Otomatik görüş: yeni açılan kareler TEK güncellemede yazılır (her kare için ayrı yazma yok). */
    suspend fun revealCells(code: String, mapId: String, keys: Collection<String>) {
        if (keys.isEmpty()) return
        val pairs = keys.map { FieldPath.of("tiles", it, "isRevealed") to true }
        val (firstPath, firstValue) = pairs.first()
        val rest = pairs.drop(1).flatMap { listOf(it.first, it.second) }.toTypedArray()
        mapRef(code, mapId).update(firstPath, firstValue, *rest).await()
    }

    /** DM karoya dokununca: tiles.x_y.isRevealed güncellenir. */
    suspend fun setRevealed(code: String, mapId: String, x: Int, y: Int, revealed: Boolean) {
        mapRef(code, mapId).update(FieldPath.of("tiles", cellKey(x, y), "isRevealed"), revealed).await()
    }

    // ---------------- Özel karo indirme (oyuncu cihazı) ----------------

    /** Haritadaki custom/<uuid> karolarından yerelde olmayanları customTiles'tan indirip kaydeder. */
    suspend fun downloadMissingCustomTiles(context: Context, code: String, customIds: Set<String>): Boolean {
        var downloadedAny = false
        for (id in customIds) {
            if (TileImages.customTileFile(context, id).exists()) continue
            try {
                val data = lobbyRef(code).collection(FirestorePaths.CUSTOM_TILES).document(id)
                    .get().await().toObject(CustomTileData::class.java) ?: continue
                val bytes = Base64.decode(data.dataBase64, Base64.DEFAULT)
                TileImages.saveCustomTileBytes(context, id, bytes)
                downloadedAny = true
            } catch (e: Exception) {
                // Bir karo inemezse diğerlerine devam et; o hücre gri çizilir.
            }
        }
        return downloadedAny
    }

    /** Harita görselini indirip dosyaya yazar. Zaten varsa true döner, indirme yapmaz. */
    suspend fun downloadMapImage(context: Context, code: String, imageId: String): Boolean {
        if (MapImages.file(context, imageId).exists()) return true
        val data = lobbyRef(code).collection(FirestorePaths.MAP_IMAGES).document(imageId)
            .get().await().toObject(MapImageData::class.java) ?: return false
        MapImages.save(context, imageId, Base64.decode(data.dataBase64, Base64.DEFAULT))
        return true
    }
}
