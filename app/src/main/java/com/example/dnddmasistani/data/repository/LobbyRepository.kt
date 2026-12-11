package com.example.dnddmasistani.data.repository

import android.content.Context
import android.util.Base64
import com.example.dnddmasistani.data.model.CustomTileData
import com.example.dnddmasistani.data.model.FirestorePaths
import com.example.dnddmasistani.data.model.GameCharacter
import com.example.dnddmasistani.data.model.GameMap
import com.example.dnddmasistani.data.model.Lobby
import com.example.dnddmasistani.data.model.LobbyStatus
import com.example.dnddmasistani.data.model.MapImageData
import com.example.dnddmasistani.data.model.Player
import com.example.dnddmasistani.data.model.Token
import com.example.dnddmasistani.data.model.TokenType
import com.example.dnddmasistani.data.tiles.MapImages
import com.example.dnddmasistani.data.tiles.TileImages
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * M4 — Lobi işlemleri (Firestore).
 *
 * Hem DM ekranı (LobbyHostScreen) hem oyuncu ekranı (LobbyJoinScreen) bu sınıfı kullanır.
 * Canlı dinleyiciler `callbackFlow` ile yazıldı: Flow toplanmayı bırakınca
 * `awaitClose` içinde Firestore dinleyicisi otomatik kapanır.
 */
class LobbyRepository {

    private val db: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }

    private fun lobbyRef(code: String): DocumentReference =
        db.collection(FirestorePaths.LOBBIES).document(code)

    // ------------------------------------------------------------------
    // DM: lobi oluşturma / listeleme / kapatma
    // ------------------------------------------------------------------

    /** 6 haneli rastgele kodla lobi oluşturur. Kod doluysa yenisini dener. Kodu döndürür. */
    suspend fun createLobby(dmId: String): String {
        repeat(10) {
            val code = (100000..999999).random().toString()
            val exists = lobbyRef(code).get().await().exists()
            if (!exists) {
                lobbyRef(code).set(Lobby(dmId = dmId, status = LobbyStatus.WAITING)).await()
                return code
            }
        }
        error("Benzersiz lobi kodu üretilemedi, tekrar deneyin.")
    }

    /** DM'in kendi lobileri (kurallar gereği dmId filtresi şart). En yeni önce. */
    fun observeMyLobbies(dmId: String): Flow<List<Lobby>> = callbackFlow {
        val reg = db.collection(FirestorePaths.LOBBIES)
            .whereEqualTo("dmId", dmId)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val list = snap?.toObjects(Lobby::class.java).orEmpty()
                trySend(list.sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE })
            }
        awaitClose { reg.remove() }
    }

    suspend fun closeLobby(code: String) {
        lobbyRef(code).update("status", LobbyStatus.CLOSED).await()
    }

    // ------------------------------------------------------------------
    // Canlı dinleyiciler (DM ve oyuncu)
    // ------------------------------------------------------------------

    fun observeLobby(code: String): Flow<Lobby?> = callbackFlow {
        val reg = lobbyRef(code).addSnapshotListener { snap, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            trySend(snap?.toObject(Lobby::class.java))
        }
        awaitClose { reg.remove() }
    }

    fun observePlayers(code: String): Flow<List<Player>> = callbackFlow {
        val reg = lobbyRef(code).collection(FirestorePaths.PLAYERS)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                trySend(snap?.toObjects(Player::class.java).orEmpty())
            }
        awaitClose { reg.remove() }
    }

    fun observeCharacters(code: String): Flow<List<GameCharacter>> = callbackFlow {
        val reg = lobbyRef(code).collection(FirestorePaths.CHARACTERS)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                trySend(snap?.toObjects(GameCharacter::class.java).orEmpty())
            }
        awaitClose { reg.remove() }
    }

    // ------------------------------------------------------------------
    // DM: haritayı lobiye yükleme
    // ------------------------------------------------------------------

    /**
     * Yerel haritayı `lobbies/{code}/maps/{mapId}` altına kopyalar, kullanılan özel karoları
     * `customTiles` belgelerine Base64 olarak yükler ve lobiyi ACTIVE yapar.
     * Harita zaten lobideyse mevcut tokenlar korunur (sadece karolar yenilenir).
     */
    suspend fun uploadMapToLobby(
        context: Context,
        code: String,
        map: GameMap,
        players: List<Player>,
        characters: List<GameCharacter>,
        /** true: harita geçişi — oyuncu tokenları (önceden bu haritada olsalar bile) başlangıç noktasına konur. */
        movePlayersToStart: Boolean = false
    ) {
        val mapRef = lobbyRef(code).collection(FirestorePaths.MAPS).document(map.id)

        // 1) Özel karoları yükle (her biri 128x128 olduğu için küçük belgeler)
        val customIds = map.allTileIds()
            .filter { TileImages.isCustom(it) }
            .map { TileImages.customId(it) }
            .distinct()
        for (id in customIds) {
            val file = TileImages.customTileFile(context, id)
            if (!file.exists()) continue
            val base64 = Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)
            lobbyRef(code).collection(FirestorePaths.CUSTOM_TILES).document(id)
                .set(CustomTileData(name = id, dataBase64 = base64)).await()
        }

        val existing = mapRef.get().await().toObject(GameMap::class.java)

        // Görselden harita: görsel bu lobiye daha önce yüklenmediyse bir kez yükle (harita belgesinden önce)
        map.imageId?.takeIf { it != existing?.imageId }?.let { imageId ->
            val file = MapImages.file(context, imageId)
            check(file.exists()) { "Haritanın görseli bu cihazda bulunamadı." }
            val base64 = Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)
            lobbyRef(code).collection(FirestorePaths.MAP_IMAGES).document(imageId)
                .set(MapImageData(base64)).await()
        }

        // 2) Tokenlar: haritada zaten varsa koru, yoksa karakteri atanmış oyuncular için PC tokenı üret
        val freshPcs: Map<String, Token> = players
            .filter { it.assignedCharacterId != null }
            .associate { player ->
                val ch = characters.firstOrNull { it.id == player.assignedCharacterId }
                val (sx, sy) = map.startXY() // haritanın başlangıç noktası
                player.id to Token(
                    name = ch?.name?.ifBlank { player.displayName } ?: player.displayName,
                    type = TokenType.PC,
                    x = sx,
                    y = sy,
                    refId = player.assignedCharacterId
                )
            }
        val tokens: Map<String, Token> = when {
            existing == null -> freshPcs
            // Geçiş: haritadaki NPC'ler kalır, oyuncu tokenları başlangıç noktasından yeniden başlar
            movePlayersToStart -> existing.tokens.filterValues { it.type != TokenType.PC } + freshPcs
            else -> existing.tokens
        }

        // 3) Sis: harita zaten masadaysa DM'in açtığı kareler açık kalsın (yeniden yükleme sisi sıfırlamasın).
        //    Yerel editörde karo silinmiş bir hücre açık bırakılmışsa da korunur.
        val tiles = if (existing == null) map.tiles else {
            val revealed = existing.tiles.filterValues { it.isRevealed }.keys
            val merged = map.tiles.mapValues { (key, cell) ->
                if (key in revealed) cell.copy(isRevealed = true) else cell
            }
            merged + existing.tiles.filter { (key, cell) -> cell.isRevealed && key !in merged }
        }

        mapRef.set(map.copy(tokens = tokens, tiles = tiles)).await()

        // 4) Lobiyi aktif haritayla ACTIVE yap
        lobbyRef(code).update(
            mapOf("activeMapId" to map.id, "status" to LobbyStatus.ACTIVE)
        ).await()
    }

    // ------------------------------------------------------------------
    // DM: karakteri oyuncuya atama
    // ------------------------------------------------------------------

    /**
     * Karakteri oyuncuya atar. Tek bir batch: ya hepsi yazılır ya hiçbiri.
     *  - karakter.ownerPlayerId = oyuncu
     *  - oyuncu.assignedCharacterId = karakter
     *  - (varsa) oyuncunun eski karakteri serbest bırakılır
     *  - aktif haritaya anahtarı oyuncu uid'si olan PC tokenı eklenir
     */
    suspend fun assignCharacter(code: String, player: Player, character: GameCharacter, activeMapId: String) {
        val lobby = lobbyRef(code)
        val batch = db.batch()

        player.assignedCharacterId?.takeIf { it != character.id }?.let { oldId ->
            batch.update(lobby.collection(FirestorePaths.CHARACTERS).document(oldId), "ownerPlayerId", null)
        }
        batch.update(lobby.collection(FirestorePaths.CHARACTERS).document(character.id), "ownerPlayerId", player.id)
        batch.update(lobby.collection(FirestorePaths.PLAYERS).document(player.id), "assignedCharacterId", character.id)

        if (activeMapId.isNotBlank()) {
            val mapRef = lobby.collection(FirestorePaths.MAPS).document(activeMapId)
            val mapSnap = mapRef.get().await()
            if (mapSnap.exists()) {
                val hasToken = mapSnap.toObject(GameMap::class.java)?.tokens?.containsKey(player.id) == true
                val name = character.name.ifBlank { player.displayName }
                if (hasToken) {
                    // Konumu bozmadan sadece ad ve karakter bağlantısını güncelle
                    batch.update(mapRef, FieldPath.of("tokens", player.id, "name"), name)
                    batch.update(mapRef, FieldPath.of("tokens", player.id, "refId"), character.id)
                } else {
                    // Yeni token haritanın başlangıç noktasına konur
                    val (sx, sy) = mapSnap.toObject(GameMap::class.java)?.startXY() ?: (0 to 0)
                    batch.update(
                        mapRef, FieldPath.of("tokens", player.id),
                        Token(name = name, type = TokenType.PC, x = sx, y = sy, refId = character.id)
                    )
                }
            }
        }
        batch.commit().await()
    }

    // ------------------------------------------------------------------
    // Oyuncu: katılma ve karakter seçme
    // ------------------------------------------------------------------

    /** Lobi var mı ve kapalı değil mi kontrol eder; sonra `players/{uid}` belgesini oluşturur. */
    suspend fun joinLobby(code: String, uid: String, displayName: String) {
        val snap = lobbyRef(code).get().await()
        if (!snap.exists()) error("LOBBY_NOT_FOUND")
        val lobby = snap.toObject(Lobby::class.java)
        if (lobby?.status == LobbyStatus.CLOSED) error("LOBBY_CLOSED")

        // merge: oyuncu daha önce katıldıysa atanmış karakteri silinmesin
        lobbyRef(code).collection(FirestorePaths.PLAYERS).document(uid)
            .set(mapOf("displayName" to displayName, "isOnline" to true), SetOptions.merge())
            .await()
    }

    /** Oyuncu sahipsiz bir karakteri kendine atar (kurallar buna izin veriyor). */
    suspend fun claimCharacter(code: String, uid: String, character: GameCharacter, displayName: String) {
        val lobby = lobbyRef(code)
        val batch = db.batch()
        batch.update(lobby.collection(FirestorePaths.CHARACTERS).document(character.id), "ownerPlayerId", uid)
        batch.update(lobby.collection(FirestorePaths.PLAYERS).document(uid), "assignedCharacterId", character.id)
        batch.commit().await()

        // Kendi PC tokenını oluştur (harita henüz yoksa BoardScreen sonradan oluşturur)
        val activeMapId = lobby.get().await().toObject(Lobby::class.java)?.activeMapId.orEmpty()
        if (activeMapId.isNotBlank()) {
            val mapRef = lobby.collection(FirestorePaths.MAPS).document(activeMapId)
            val map = mapRef.get().await().toObject(GameMap::class.java)
            if (map != null && !map.tokens.containsKey(uid)) {
                val (sx, sy) = map.startXY()
                mapRef.update(
                    FieldPath.of("tokens", uid),
                    Token(
                        name = character.name.ifBlank { displayName },
                        type = TokenType.PC, x = sx, y = sy, refId = character.id
                    )
                ).await()
            }
        }
    }
}
