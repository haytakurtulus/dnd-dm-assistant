package com.example.dnddmasistani.ui.board

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.dnddmasistani.data.model.CombatRules
import com.example.dnddmasistani.data.model.GameCharacter
import com.example.dnddmasistani.data.model.GameMap
import com.example.dnddmasistani.data.model.Lobby
import com.example.dnddmasistani.data.model.LogKind
import com.example.dnddmasistani.data.model.Player
import com.example.dnddmasistani.data.model.TokenType
import com.example.dnddmasistani.data.model.TriggerAction
import com.example.dnddmasistani.data.model.Vision
import com.example.dnddmasistani.data.repository.AuthRepository
import com.example.dnddmasistani.data.repository.BoardRepository
import com.example.dnddmasistani.data.repository.CharacterRepository
import com.example.dnddmasistani.data.repository.InitiativeRepository
import com.example.dnddmasistani.data.repository.LobbyRepository
import com.example.dnddmasistani.data.repository.LocalMapRepository
import com.example.dnddmasistani.data.model.cellKey
import kotlinx.coroutines.flow.first
import com.example.dnddmasistani.data.repository.SessionLogRepository
import com.example.dnddmasistani.data.tiles.TileImages
import com.example.dnddmasistani.ui.tiles.WallShading
import com.example.dnddmasistani.ui.gm.PendingTrigger
import com.example.dnddmasistani.ui.gm.TriggerWatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Bir oyuncu geçiş karesine girdi: DM onaylarsa masa [targetMapId] haritasına geçer. */
data class PendingExit(val tokenName: String, val targetMapId: String, val targetTitle: String)

/** Ekranın okuduğu tek durum nesnesi. */
data class BoardUiState(
    val lobby: Lobby? = null,
    val map: GameMap? = null,
    val isDm: Boolean = false,
    val myUid: String? = null,
    val loading: Boolean = true,
    val errorMessage: String? = null,
    /** DM "Sis Aç/Kapat" modunda mı? */
    val fogMode: Boolean = false,
    /** Özel karo indirilince artar; canvas görselleri yeniden yükler. */
    val imageVersion: Int = 0,
    /** Oyuncuya gösterilecek DM mesajı (null ise dialog yok). */
    val broadcast: String? = null,
    /** characterId -> avatar (Base64 PNG). PC tokenları refId ile buradan resmini bulur. */
    val avatars: Map<String, String> = emptyMap(),
    /** characterId -> karakter (hız, HP, durumlar: R2/R3 kuralları için). */
    val characters: Map<String, GameCharacter> = emptyMap(),
    /** Oyuncunun kendi karakteri (yoksa null). */
    val myCharacterId: String? = null,
    /** Kısa uyarı (ör. "Sıra sende değil"). */
    val notice: String? = null,
    /** DM: açık NPC kartının token kimliği. */
    val openNpcId: String? = null,
    /** DM: onay bekleyen harita geçişi. */
    val pendingExit: PendingExit? = null,
    /** DM: otomatik görüş açık mı? (oyuncu tokenlarının çevresi, duvar arkası hariç, kendiliğinden açılır) */
    val autoVision: Boolean = true
) {
    private val combat get() = lobby?.combatActive == true

    /** Oyuncu şu an tokenını oynatabilir mi? (DM her zaman) */
    val canMove: Boolean
        get() = isDm || !combat || (lobby?.let { CombatRules.isTurnOf(it, myCharacterId) } == true)

    /** Savaşta oyuncunun bu turda kalan hareketi (kare). Savaş dışında / DM için null = sınırsız. */
    val moveLimit: Int?
        get() {
            if (isDm || !combat) return null
            val uid = myUid ?: return null
            val ch = myCharacterId?.let { characters[it] } ?: return null
            val token = map?.tokens?.get(uid) ?: return null
            return CombatRules.remainingSquares(ch, token, lobby?.turnSerial ?: 0)
        }

    /** HP 0 / Bilinçsiz karakterlerin id'leri (token gri çizilir). */
    val downCharacterIds: Set<String>
        get() = characters.values.filter { CombatRules.isDown(it) }.map { it.id }.toSet()

    /** Paket D: token üstündeki mini can çubuğu ve durum rozeti için karakter özetleri. */
    val tokenStatuses: Map<String, TokenStatus>
        get() = characters.values.associate { c ->
            c.id to TokenStatus(
                hpFraction = if (c.hpMax > 0) (c.hpCurrent.toFloat() / c.hpMax).coerceIn(0f, 1f) else 0f,
                conditionCount = c.conditions.size
            )
        }

    /** Masanın üstündeki savaş şeridi (savaş yoksa null). */
    val combatBanner: String?
        get() {
            val l = lobby ?: return null
            if (!l.combatActive) return null
            val current = CombatRules.currentEntry(l)?.name ?: "?"
            if (isDm) return "Savaş • Sıra: $current"
            if (!canMove) return "Savaş • Sıra: $current — bekle"
            val left = moveLimit
            return if (left == null) "Sıra sende!" else "Sıra sende! Kalan hareket: $left kare"
        }
}

/**
 * M5 — Oyun masası ViewModel'i.
 * Lobi + aktif harita Firestore'dan canlı dinlenir; rol `lobby.dmId == uid` ile belirlenir.
 * DM ise ayrıca [TriggerWatcher] (M6) çalıştırılır.
 */
class BoardViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = BoardRepository()
    private val lobbyRepo = LobbyRepository()
    private val initiativeRepo = InitiativeRepository()
    private val characterRepo = CharacterRepository()
    private val auth = AuthRepository()
    private val watcher = TriggerWatcher()
    private val logRepo = SessionLogRepository()
    private val localMaps = LocalMapRepository(app)

    private val _state = MutableStateFlow(BoardUiState())
    val state: StateFlow<BoardUiState> = _state.asStateFlow()

    /** DM onayı bekleyen tetikleyiciler (ekran dialog gösterir). */
    val pendingTriggers: StateFlow<List<PendingTrigger>> = watcher.pending

    private var lobbyCode = ""
    private var currentMapId = ""
    private var mapJob: Job? = null
    private var playerJob: Job? = null
    private var lastBroadcastId: String? = null
    private var myPlayer: Player? = null
    private var ownTokenRequested = false
    private val requestedTiles = mutableSetOf<String>()

    /** Ekran açılınca bir kez çağrılır (tekrar çağrılırsa bir şey yapmaz). */
    fun start(code: String) {
        if (lobbyCode == code) return
        lobbyCode = code
        val uid = auth.currentUserId
        _state.update { it.copy(myUid = uid) }

        viewModelScope.launch {
            lobbyRepo.observeLobby(code)
                .catch { e -> fail(e) }
                .collect { lobby -> onLobby(lobby, uid) }
        }
        // Karakter avatarları ayrı dinlenir: token sürüklerken resim tekrar tekrar yazılmasın (kota)
        viewModelScope.launch {
            characterRepo.observeCharacters(code)
                .catch { } // avatar yoksa masa yine çalışır
                .collect { list ->
                    val avatars = list.mapNotNull { c -> c.avatarBase64?.takeIf { it.isNotBlank() }?.let { c.id to it } }.toMap()
                    _state.update { it.copy(avatars = avatars, characters = list.associateBy { c -> c.id }) }
                }
        }
    }

    // ---------------- Dinleyiciler ----------------

    private fun onLobby(lobby: Lobby?, uid: String?) {
        if (lobby == null) {
            _state.update { it.copy(loading = false, errorMessage = "Lobi bulunamadı.") }
            return
        }
        val isDm = uid != null && lobby.dmId == uid

        // Aynı mesaj iki kez gösterilmesin: yalnızca broadcastId DEĞİŞİRSE göster.
        val previous = lastBroadcastId
        lastBroadcastId = lobby.broadcastId
        val newBroadcast = if (previous != null && previous != lobby.broadcastId &&
            lobby.broadcastId.isNotBlank() && !isDm
        ) lobby.broadcastMessage else null

        _state.update {
            it.copy(
                lobby = lobby, isDm = isDm, loading = false,
                broadcast = newBroadcast ?: it.broadcast
            )
        }

        // Oyuncu: kendi Player belgesini dinle (atanmış karakter için)
        if (!isDm && uid != null && playerJob == null) {
            playerJob = viewModelScope.launch {
                repo.observePlayer(lobbyCode, uid).catch { }.collect { p ->
                    myPlayer = p
                    _state.update { it.copy(myCharacterId = p?.assignedCharacterId) }
                    maybeCreateOwnToken()
                }
            }
        }

        // Aktif harita değiştiyse dinleyiciyi yenile
        if (lobby.activeMapId != currentMapId) {
            currentMapId = lobby.activeMapId
            mapJob?.cancel()
            watcher.stop()
            ownTokenRequested = false
            if (currentMapId.isBlank()) {
                _state.update { it.copy(map = null) }
            } else {
                val mapId = currentMapId
                if (isDm) watcher.start(viewModelScope, lobbyCode, mapId)
                mapJob = viewModelScope.launch {
                    repo.observeMap(lobbyCode, mapId)
                        .catch { e -> fail(e) }
                        .collect { map -> onMap(map, isDm) }
                }
            }
        }
    }

    private fun onMap(map: GameMap?, isDm: Boolean) {
        _state.update { it.copy(map = map) }
        if (map == null) return
        if (isDm) {
            watcher.onTokensChanged(map.tokens)
            checkExits(map)
            applyAutoVision(map)
        }
        downloadMissingTiles(map)
        map.imageId?.let { downloadMapImage(it) }
        maybeCreateOwnToken()
    }

    // ---------------- Otomatik görüş (DM cihazında, istemci tarafı) ----------------

    /** Yazılması istenmiş ama henüz Firestore'dan geri gelmemiş kareler (aynı kare iki kez yazılmasın). */
    private val revealRequested = mutableSetOf<String>()
    private var revealMapId: String? = null

    /** Oyuncu tokenlarının görebildiği, henüz kapalı kareleri açar (tüm oyuncular ortak görür). */
    private fun applyAutoVision(map: GameMap) {
        if (!_state.value.autoVision) return
        if (revealMapId != map.id) {
            revealMapId = map.id
            revealRequested.clear()
        }
        val visible = map.tokens.values
            .filter { it.type == TokenType.PC && !it.isHidden }
            .flatMap { Vision.visibleCells(map, it.x, it.y) }
            .toSet()
        val toReveal = visible.filter { map.tiles[it]?.isRevealed == false && it !in revealRequested }
        if (toReveal.isEmpty()) return
        revealRequested += toReveal
        val mapId = map.id
        viewModelScope.launch {
            runCatching { repo.revealCells(lobbyCode, mapId, toReveal) }
                .onFailure { revealRequested -= toReveal.toSet(); fail(it) }
        }
    }

    /** DM: otomatik görüşü aç/kapat. Açılınca mevcut konumlara göre hemen hesaplanır. */
    fun toggleAutoVision() {
        _state.update { it.copy(autoVision = !it.autoVision) }
        _state.value.map?.let { if (_state.value.autoVision) applyAutoVision(it) }
    }

    // ---------------- Harita geçişi (DM cihazında, istemci tarafı) ----------------

    private val exitLastCells = mutableMapOf<String, String>() // tokenId -> "x_y"
    private var exitMapId: String? = null

    /** Bir PC tokenı geçiş karesine YENİ girdiyse DM'e sor (ilk gözlemde tetiklenmez, TriggerWatcher gibi). */
    private fun checkExits(map: GameMap) {
        if (exitMapId != map.id) {
            exitMapId = map.id
            exitLastCells.clear()
        }
        for ((id, token) in map.tokens) {
            if (token.type != TokenType.PC) continue
            val now = cellKey(token.x, token.y)
            val before = exitLastCells.put(id, now)
            if (before == null || before == now) continue
            val target = map.exits[now] ?: continue
            if (_state.value.pendingExit != null) continue
            viewModelScope.launch {
                val title = localMaps.getMap(target)?.title
                    ?: return@launch _state.update { it.copy(notice = "Geçiş haritası bu cihazda bulunamadı.") }
                _state.update { it.copy(pendingExit = PendingExit(token.name, target, title)) }
            }
        }
    }

    /** DM onayladı: hedef haritayı (DM'in yerel kütüphanesinden) masaya koy, oyuncular başlangıç noktasına. */
    fun applyExit() {
        val exit = _state.value.pendingExit ?: return
        val fromTitle = _state.value.map?.title.orEmpty()
        _state.update { it.copy(pendingExit = null) }
        write {
            val target = localMaps.getMap(exit.targetMapId) ?: error("Hedef harita bulunamadı.")
            val players = lobbyRepo.observePlayers(lobbyCode).first()
            val characters = _state.value.characters.values.toList()
            lobbyRepo.uploadMapToLobby(getApplication(), lobbyCode, target, players, characters, movePlayersToStart = true)
            logRepo.add(lobbyCode, "Harita geçişi: $fromTitle → ${target.title} (${exit.tokenName} geçti)")
        }
    }

    fun dismissExit() = _state.update { it.copy(pendingExit = null) }

    /** Oyuncu cihazı: haritadaki custom/<uuid> karolarından yerelde olmayanları indir. */
    private fun downloadMissingTiles(map: GameMap) {
        val ids = map.allTileIds()
            .filter { TileImages.isCustom(it) }
            .map { TileImages.customId(it) }
            .toSet() - requestedTiles
        if (ids.isEmpty()) return
        requestedTiles += ids
        viewModelScope.launch(Dispatchers.IO) {
            val any = repo.downloadMissingCustomTiles(getApplication(), lobbyCode, ids)
            if (any) _state.update { it.copy(imageVersion = it.imageVersion + 1) }
        }
    }

    private var mapImageRequested: String? = null

    /** Görselden harita: görsel bu cihazda yoksa bir kez indir. Başarısız olursa sonraki harita güncellemesinde yeniden dener. */
    private fun downloadMapImage(imageId: String) {
        if (mapImageRequested == imageId) return
        mapImageRequested = imageId
        viewModelScope.launch(Dispatchers.IO) {
            val ok = runCatching { repo.downloadMapImage(getApplication(), lobbyCode, imageId) }.getOrDefault(false)
            if (ok) _state.update { it.copy(imageVersion = it.imageVersion + 1) }
            else if (mapImageRequested == imageId) mapImageRequested = null
        }
    }

    /** Karakteri atanmış ama haritada tokenı olmayan oyuncu için token oluştur. */
    private fun maybeCreateOwnToken() {
        val s = _state.value
        val map = s.map ?: return
        val uid = s.myUid ?: return
        val player = myPlayer ?: return
        if (s.isDm || ownTokenRequested) return
        if (player.assignedCharacterId == null || map.tokens.containsKey(uid)) return
        ownTokenRequested = true
        viewModelScope.launch {
            runCatching { repo.createOwnTokenIfMissing(lobbyCode, currentMapId, uid, player) }
                .onFailure { ownTokenRequested = false }
        }
    }

    // ---------------- Ekran olayları ----------------

    fun toggleFogMode() = _state.update { it.copy(fogMode = !it.fogMode) }

    /** Karoya dokunuldu: DM sis modundaysa karonun açık/kapalı durumunu değiştirir. */
    fun onCellTap(x: Int, y: Int) {
        val s = _state.value
        val map = s.map ?: return
        if (!s.isDm || !s.fogMode) return
        val cell = map.tileAt(x, y) ?: return
        write { repo.setRevealed(lobbyCode, currentMapId, x, y, !cell.isRevealed) }
    }

    /** Parmak kalktı (onDragEnd): tokenın yeni konumu TEK yazmayla kaydedilir. */
    fun onTokenDropped(tokenId: String, x: Int, y: Int) {
        val s = _state.value
        val map = s.map ?: return
        val token = map.tokens[tokenId] ?: return
        // Boş kareye (karo yok = haritanın dışı) kimse bırakamaz; duvarın üstüne oyuncu bırakamaz (DM hakemdir).
        val cell = map.tileAt(x, y)
        if (cell == null || cell.tileAssetId.isBlank()) {
            _state.update { it.copy(notice = "Oraya bırakılamaz: o karede zemin yok.") }
            return
        }
        if (!s.isDm && WallShading.isWall(cell.tileAssetId)) {
            _state.update { it.copy(notice = "Duvarın üstüne çıkılamaz.") }
            return
        }
        val limit = s.moveLimit
        if (s.isDm || limit == null) {
            // DM ya da savaş dışı: serbest hareket
            write { repo.moveToken(lobbyCode, currentMapId, tokenId, token.copy(x = x, y = y)) }
            return
        }
        // R1/R2: savaşta oyuncu — sıra ve hız kontrolü (ekran zaten engelliyor, burada son kontrol)
        if (!s.canMove) {
            _state.update { it.copy(notice = "Sıra sende değil.") }
            return
        }
        val steps = CombatRules.distance(token.x, token.y, x, y)
        if (steps > limit) {
            _state.update { it.copy(notice = "Bu tur en fazla $limit kare daha gidebilirsin.") }
            return
        }
        val turn = s.lobby?.turnSerial ?: 0
        val used = (if (token.movedTurn == turn) token.movedSquares else 0) + steps
        // Konum + harcanan hareket TEK yazımla gider (onDragEnd kuralı)
        write { repo.moveToken(lobbyCode, currentMapId, tokenId, token.copy(x = x, y = y, movedSquares = used, movedTurn = turn)) }
    }

    fun dismissNotice() = _state.update { it.copy(notice = null) }

    /** DM: savaşta sırayı bir sonraki kişiye geçirir (sonuncudan sonra başa döner). */
    fun nextTurn() {
        val lobby = _state.value.lobby ?: return
        if (!_state.value.isDm || lobby.initiativeOrder.isEmpty()) return
        val next = (lobby.currentTurn + 1) % lobby.initiativeOrder.size
        viewModelScope.launch {
            try {
                initiativeRepo.advanceTurn(lobbyCode, next)
                logRepo.add(lobbyCode, "Sıra: ${lobby.initiativeOrder[next].name}", LogKind.COMBAT)
            } catch (e: Exception) {
                _state.update { it.copy(notice = "Sıra ilerletilemedi: ${e.message}") }
            }
        }
    }

    /** Yeni NPC haritanın başlangıç noktasına konur; DM sonra sürükler. Can/AC isteğe bağlı. */
    fun addNpc(name: String, hidden: Boolean, hp: Int?, ac: Int?, templateId: String? = null) {
        if (name.isBlank()) return
        val map = _state.value.map
        val (sx, sy) = map?.startXY() ?: (0 to 0)
        val finalName = uniqueName(name.trim(), map?.tokens?.values?.map { it.name }.orEmpty())
        write { repo.addNpc(lobbyCode, currentMapId, finalName, hidden, sx, sy, hp, ac, templateId) }
        log("NPC eklendi: $finalName" + if (hidden) " (gizli)" else "")
    }

    /** Aynı adlı NPC varsa sonuna numara ekler: Goblin, Goblin 2, Goblin 3 ... (DM hangisinin hangisi olduğunu bilsin) */
    private fun uniqueName(base: String, existing: List<String>): String {
        if (base !in existing) return base
        var n = 2
        while ("$base $n" in existing) n++
        return "$base $n"
    }

    /** DM: NPC canını değiştirir (0..maks). 0'a düşünce günlüğe yazılır. */
    fun changeNpcHp(tokenId: String, delta: Int) {
        val token = _state.value.map?.tokens?.get(tokenId) ?: return
        val max = token.hpMax ?: return
        val old = token.hpCurrent ?: max
        val new = (old + delta).coerceIn(0, max)
        if (new == old) return
        write { repo.setNpcHp(lobbyCode, currentMapId, tokenId, new) }
        if (new == 0) log("${token.name} yere serildi (can 0)")
    }

    /** DM: NPC'ye can / AC girer (sonradan da girilebilir). */
    fun setNpcStats(tokenId: String, hp: Int?, ac: Int?) =
        write { repo.setNpcStats(lobbyCode, currentMapId, tokenId, hp, ac) }

    /** DM masada NPC tokenına dokununca kartı açılır (sis modunda değilse). */
    fun onTokenTap(tokenId: String): Boolean {
        val s = _state.value
        val token = s.map?.tokens?.get(tokenId) ?: return false
        if (!s.isDm || s.fogMode || token.type != TokenType.NPC) return false
        _state.update { it.copy(openNpcId = tokenId) }
        return true
    }

    fun closeNpc() = _state.update { it.copy(openNpcId = null) }

    fun deleteToken(tokenId: String) = write { repo.deleteToken(lobbyCode, currentMapId, tokenId) }

    fun setTokenHidden(tokenId: String, hidden: Boolean) {
        write { repo.setTokenHidden(lobbyCode, currentMapId, tokenId, hidden) }
        val name = _state.value.map?.tokens?.get(tokenId)?.name
        if (!hidden && name != null) log("$name görünür oldu")
    }

    fun dismissBroadcast() = _state.update { it.copy(broadcast = null) }

    fun dismissError() = _state.update { it.copy(errorMessage = null) }

    fun applyTrigger(trigger: PendingTrigger) {
        write { watcher.apply(trigger) }
        val action = when (trigger.secret.triggerAction) {
            TriggerAction.REVEAL_NPC ->
                "gizli NPC göründü: " + (_state.value.map?.tokens?.get(trigger.secret.triggerPayload.orEmpty())?.name ?: "?")
            TriggerAction.SHOW_MESSAGE -> "mesaj: " + trigger.secret.triggerPayload.orEmpty()
            else -> "eylem yok"
        }
        log("Tetikleyici: ${trigger.playerName} (sütun ${trigger.x + 1}, satır ${trigger.y + 1}) → $action")
    }

    fun dismissTrigger(trigger: PendingTrigger) = watcher.dismiss(trigger)

    // ---------------- Yardımcılar ----------------

    /** Oturum günlüğüne yaz (yalnızca DM; hata olursa oyunu bozmasın diye sessizce geçilir). */
    private fun log(text: String) {
        if (!_state.value.isDm) return
        viewModelScope.launch { logRepo.add(lobbyCode, text) }
    }

    private fun write(block: suspend () -> Unit) {
        viewModelScope.launch { runCatching { block() }.onFailure { fail(it) } }
    }

    private fun fail(e: Throwable) {
        val text = e.message.orEmpty()
        val message = when {
            text.contains("PERMISSION_DENIED") -> "Bu işlem için yetkiniz yok."
            text.contains("UNAVAILABLE") || text.contains("network", true) -> "İnternet bağlantısı yok."
            else -> "Bir hata oluştu: ${e.localizedMessage ?: "bilinmeyen hata"}"
        }
        _state.update { it.copy(loading = false, errorMessage = message) }
    }

    override fun onCleared() {
        watcher.stop() // Firestore dinleyicileri callbackFlow.awaitClose ile viewModelScope iptalinde kapanır
        super.onCleared()
    }
}
