package com.example.dnddmasistani.ui.dice

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.dnddmasistani.data.local.AppDatabase
import com.example.dnddmasistani.data.local.DiceRollEntity
import com.example.dnddmasistani.data.model.DiceRequest
import com.example.dnddmasistani.data.model.DiceRequestStatus
import com.example.dnddmasistani.data.model.DiceType
import com.example.dnddmasistani.data.model.GameCharacter
import com.example.dnddmasistani.data.model.Player
import com.example.dnddmasistani.data.model.StatKeys
import com.example.dnddmasistani.data.repository.AuthRepository
import com.example.dnddmasistani.data.repository.CharacterRepository
import com.example.dnddmasistani.data.repository.DiceRequestRepository
import com.example.dnddmasistani.data.repository.isTimedOut
import com.example.dnddmasistani.data.repository.remainingSeconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

data class DiceUiState(
    val loading: Boolean = true,
    val error: String? = null,
    val info: String? = null,
    val isDm: Boolean = false,
    val selectedDice: String = DiceType.D20,
    /** Aynı anda atılan zar sayısı (1-10). Zar isteği yanıtlanırken 1'e sabitlenir. */
    val diceCount: Int = 1,
    /** Seçili yetenek (StatKeys.STR ...) ya da null = yetenek yok. */
    val statKey: String? = null,
    /** Avantaj / dezavantaj (yalnızca tek d20 atışında geçerli). */
    val rollMode: RollMode = RollMode.NORMAL,
    /** Karakter bu işte yetkin mi? Değer seviyeden hesaplanır (elle bonus girilmez). */
    val proficient: Boolean = false,
    /** Lobideki karakterler (yetenek puanları buradan okunur). */
    val characters: List<GameCharacter> = emptyList(),
    /** Değiştiricisi kullanılacak karakter. Oyuncuda kendi karakteri, DM'de seçtiği karakter. */
    val characterId: String? = null,
    /** Son atışın dökümü (büyük sayının altında gösterilir). */
    val lastBreakdown: RollBreakdown? = null,
    val rolling: Boolean = false,
    /** Büyük kutuda görünen sayı (animasyon sırasında hızlı değişir). */
    val displayValue: Int? = null,
    val manualError: String? = null,
    val history: List<DiceRollEntity> = emptyList(),
    val players: List<Player> = emptyList(),
    /** DM: tüm istekler. Oyuncu: yalnızca kendine gelenler (hiddenDc temizlenmiş halde). */
    val requests: List<DiceRequest> = emptyList(),
    val nowMs: Long = System.currentTimeMillis(),
    /** Oyuncunun "şimdilik atla" dediği istekler. */
    val skippedIds: Set<String> = emptySet()
) {
    /** Oyuncunun şu an yanıtlayacağı istek: süresi dolmamış en eski bekleyen istek. */
    val activeRequest: DiceRequest?
        get() = if (isDm) null else requests
            .filter { it.status == DiceRequestStatus.PENDING && !it.isTimedOut(nowMs) && it.id !in skippedIds }
            .lastOrNull() // liste "en yeni önce" sıralı, sondaki en eskisidir

    /** İstek varsa onun zar tipi, yoksa seçili zar. */
    val effectiveDice: String
        get() = activeRequest?.diceType ?: selectedDice

    /** Zar isteğinde tek zar atılır (DC tek atışla karşılaştırılır). */
    val effectiveCount: Int
        get() = if (activeRequest != null) 1 else diceCount

    val character: GameCharacter?
        get() = characters.firstOrNull { it.id == characterId }

    /** Avantaj/dezavantaj yalnızca tek d20'de anlamlı; diğer atışlarda normal sayılır. */
    val effectiveMode: RollMode
        get() = if (effectiveDice == DiceType.D20 && effectiveCount == 1) rollMode else RollMode.NORMAL

    /** Seçili yeteneğin değiştiricisi; karakter ya da yetenek yoksa 0. */
    val statMod: Int
        get() {
            val key = statKey ?: return 0
            val score = character?.stats?.get(key) ?: return 0
            return abilityModifier(score)
        }

    /** Yetkinlik açıksa karakterin seviyesine göre bonus; değilse 0. */
    val profBonus: Int
        get() {
            val c = character ?: return 0
            return if (proficient) proficiencyBonus(c.level) else 0
        }
}

/**
 * M8 — Zar ekranı ViewModel'i. Hem DM hem oyuncu bunu kullanır; rol lobi.dmId ile belirlenir.
 */
class DiceViewModel(app: Application, private val lobbyCode: String) : AndroidViewModel(app) {

    private val repo = DiceRequestRepository()
    private val auth = AuthRepository()
    private val rollDao = AppDatabase.get(app).diceRollDao()
    private val characterRepo = CharacterRepository()

    private val _state = MutableStateFlow(DiceUiState())
    val state: StateFlow<DiceUiState> = _state.asStateFlow()

    private var uid: String? = null
    private val expireSent = mutableSetOf<String>()

    init {
        // Zar geçmişi (Room) — yerel, cihazda tutulur
        viewModelScope.launch {
            rollDao.observeRecent().collect { list -> _state.update { it.copy(history = list) } }
        }
        startRoleBasedListeners()
        startTicker()
    }

    private fun startRoleBasedListeners() = viewModelScope.launch {
        uid = auth.currentUserId
        val me = uid
        if (me == null) {
            _state.update { it.copy(loading = false, error = "Giriş yapılmamış.") }
            return@launch
        }
        val lobby = try {
            repo.getLobby(lobbyCode)
        } catch (e: Exception) {
            _state.update { it.copy(loading = false, error = "Lobi okunamadı: ${e.message}") }
            return@launch
        }
        if (lobby == null) {
            _state.update { it.copy(loading = false, error = "Lobi bulunamadı.") }
            return@launch
        }
        val isDm = lobby.dmId == me
        _state.update { it.copy(loading = false, isDm = isDm) }

        // Yetenek değiştiricisi için karakterler (her iki rol)
        launch {
            characterRepo.observeCharacters(lobbyCode)
                .catch { /* karakter yoksa değiştirici 0 kalır */ }
                .collect { list -> _state.update { it.copy(characters = list) } }
        }
        if (!isDm) {
            val mine = try { characterRepo.findMyCharacterId(lobbyCode, me) } catch (_: Exception) { null }
            _state.update { it.copy(characterId = mine) }
        }

        if (isDm) {
            launch {
                repo.observePlayers(lobbyCode)
                    .catch { e -> _state.update { it.copy(error = "Oyuncular okunamadı: ${e.message}") } }
                    .collect { list -> _state.update { it.copy(players = list) } }
            }
            launch {
                repo.observeRequestsForDm(lobbyCode)
                    .catch { e -> _state.update { it.copy(error = "İstekler okunamadı: ${e.message}") } }
                    .collect { list -> _state.update { it.copy(requests = list) } }
            }
        } else {
            launch {
                var firstSnapshot = true
                val known = mutableSetOf<String>()
                repo.observeRequestsForPlayer(lobbyCode, me)
                    .catch { e -> _state.update { it.copy(error = "İstekler okunamadı: ${e.message}") } }
                    .collect { list ->
                        // Güvenlik: hiddenDc oyuncu tarafında hiç tutulmasın
                        val safe = list.map { it.copy(hiddenDc = null) }
                        val newPending = safe.filter {
                            it.status == DiceRequestStatus.PENDING && it.id !in known
                        }
                        known += safe.map { it.id }
                        // İlk yüklemede titreşim yok; sonradan gelen yeni isteklerde titreşim var
                        if (!firstSnapshot && newPending.isNotEmpty()) vibrateAlert(getApplication())
                        firstSnapshot = false
                        _state.update { it.copy(requests = safe) }
                    }
            }
        }
    }

    /** Her saniye: geri sayım için zamanı yeniler, süresi dolan istekleri EXPIRED yapar. */
    private fun startTicker() = viewModelScope.launch {
        while (true) {
            delay(1000)
            val now = System.currentTimeMillis()
            val pendingTimed = _state.value.requests.filter {
                it.status == DiceRequestStatus.PENDING && it.timeoutSeconds != null
            }
            if (pendingTimed.isEmpty()) continue
            _state.update { it.copy(nowMs = now) }
            pendingTimed.filter { it.isTimedOut(now) && it.id !in expireSent }.forEach { req ->
                expireSent += req.id
                try {
                    repo.expire(lobbyCode, req.id)
                } catch (_: Exception) {
                    // Ağ hatası: bir sonraki açılışta tekrar denenir
                    expireSent -= req.id
                }
            }
        }
    }

    // ---------- Zar atma ----------

    fun selectDice(type: String) = _state.update { it.copy(selectedDice = type, manualError = null) }

    fun changeCount(delta: Int) =
        _state.update { it.copy(diceCount = (it.diceCount + delta).coerceIn(1, 10), manualError = null) }

    /** Aynı yeteneğe tekrar basınca seçim kalkar. */
    fun selectStat(key: String) = _state.update { it.copy(statKey = if (it.statKey == key) null else key) }

    /** Aynı moda tekrar basınca normale döner. */
    fun selectMode(mode: RollMode) =
        _state.update { it.copy(rollMode = if (it.rollMode == mode) RollMode.NORMAL else mode) }

    fun toggleProficient() = _state.update { it.copy(proficient = !it.proficient) }

    /** DM: değiştiricisi kullanılacak karakteri seçer (aynısına basınca kalkar). */
    fun selectCharacter(id: String) =
        _state.update { it.copy(characterId = if (it.characterId == id) null else id) }

    private fun breakdown(s: DiceUiState, type: String, faces: List<Int>) = RollBreakdown(
        count = faces.size,
        diceType = type,
        faces = faces,
        statName = s.statKey?.takeIf { s.character != null }?.let { StatKeys.turkishNames[it] ?: it },
        statMod = s.statMod,
        profBonus = s.profBonus
    )

    fun skipActiveRequest() {
        val id = _state.value.activeRequest?.id ?: return
        _state.update { it.copy(skippedIds = it.skippedIds + id) }
    }

    fun clearInfo() = _state.update { it.copy(info = null) }

    /** Sanal veya sallama ile zar at. Kısa bir "karışan sayılar" animasyonu vardır. */
    fun roll(source: String) {
        val s = _state.value
        if (s.rolling || s.loading) return
        val type = s.effectiveDice
        val count = s.effectiveCount
        val request = s.activeRequest
        val sides = DiceType.sides(type)
        viewModelScope.launch {
            _state.update { it.copy(rolling = true, manualError = null, lastBreakdown = null) }
            repeat(8) {
                _state.update { it.copy(displayValue = (1..count).sumOf { Random.nextInt(1, sides + 1) }) }
                delay(60)
            }
            val st = _state.value
            val roll = when (val mode = st.effectiveMode) {
                RollMode.NORMAL -> breakdown(st, type, List(count) { Random.nextInt(1, sides + 1) })
                else -> {
                    // İki d20 at; avantajda yüksek, dezavantajda düşük olan sayılır
                    val pair = List(2) { Random.nextInt(1, sides + 1) }
                    val kept = if (mode == RollMode.ADVANTAGE) pair.max() else pair.min()
                    breakdown(st, type, listOf(kept)).copy(pair = pair, mode = mode)
                }
            }
            _state.update { it.copy(rolling = false, displayValue = roll.total, lastBreakdown = roll) }
            finishRoll(roll, source, request)
        }
    }

    /** Fiziksel zarın sonucunu elle gir. 1..N aralığı doğrulanır. */
    fun submitManual(text: String): Boolean {
        val s = _state.value
        val type = s.effectiveDice
        val count = s.effectiveCount
        val sides = DiceType.sides(type)
        val value = text.trim().toIntOrNull()
        if (value == null || value !in count..count * sides) {
            val label = if (count == 1) type else "$count$type toplamı"
            _state.update { it.copy(manualError = "$label için $count ile ${count * sides} arasında bir sayı gir.") }
            return false
        }
        // Fiziksel zarlarda yüzleri tek tek bilmiyoruz: toplam tek parça olarak yazılır.
        val roll = breakdown(s, type, listOf(value)).copy(count = count)
        _state.update { it.copy(manualError = null, displayValue = roll.total, lastBreakdown = roll) }
        viewModelScope.launch { finishRoll(roll, DiceSource.MANUAL, s.activeRequest) }
        return true
    }

    /**
     * Sonucu geçmişe yazar; bir istek yanıtlanıyorsa TOPLAMI (zar + yetenek + yetkinlik) ve dökümü
     * Firestore'a gönderir. 5e'de DC toplamla karşılaştırılır; DM dökümden neyin eklendiğini görür.
     */
    private suspend fun finishRoll(roll: RollBreakdown, source: String, request: DiceRequest?) {
        rollDao.insert(
            DiceRollEntity(
                diceType = roll.notation,
                result = roll.total,
                source = source,
                createdAt = System.currentTimeMillis(),
                detail = roll.detail
            )
        )
        if (request != null) {
            try {
                repo.complete(lobbyCode, request.id, roll.total, "${roll.diceType}: ${roll.detail}")
                _state.update { it.copy(info = "Sonuç DM'e gönderildi: ${roll.total}") }
            } catch (e: Exception) {
                _state.update { it.copy(error = "Sonuç gönderilemedi: ${e.message}") }
            }
        }
    }

    fun clearHistory() {
        viewModelScope.launch { rollDao.clear() }
    }

    // ---------- DM: zar isteği gönder ----------

    /** Hata varsa Türkçe mesaj döner; sorun yoksa isteği gönderir ve null döner. */
    fun sendRequest(
        playerId: String?,
        diceType: String,
        reason: String,
        dcText: String,
        timeoutText: String
    ): String? {
        if (playerId == null) return "Önce bir oyuncu seç."
        if (reason.isBlank()) return "Bir açıklama yaz (örn. Algı kontrolü)."
        val dc = if (dcText.isBlank()) null else dcText.toIntOrNull()?.takeIf { it in 1..40 }
            ?: return "Gizli DC 1 ile 40 arasında olmalı."
        val timeout = if (timeoutText.isBlank()) null else timeoutText.toIntOrNull()?.takeIf { it in 5..3600 }
            ?: return "Süre 5 ile 3600 saniye arasında olmalı."

        val request = DiceRequest(
            targetPlayerId = playerId,
            diceType = diceType,
            reason = reason.trim(),
            hiddenDc = dc,
            timeoutSeconds = timeout,
            status = DiceRequestStatus.PENDING
        )
        viewModelScope.launch {
            try {
                repo.sendRequest(lobbyCode, request)
                _state.update { it.copy(info = "Zar isteği gönderildi.") }
            } catch (e: Exception) {
                _state.update { it.copy(error = "İstek gönderilemedi: ${e.message}") }
            }
        }
        return null
    }
}

/** DM listesinde gösterilecek durum yazısı. */
fun describeRequest(req: DiceRequest, nowMs: Long): String = when {
    req.status == DiceRequestStatus.COMPLETED -> {
        val r = req.resultValue
        val dc = req.hiddenDc
        when {
            r == null -> "Yanıtlandı"
            dc == null -> "Sonuç: $r"
            r >= dc -> "Sonuç: $r (DC $dc) - Başarılı"
            else -> "Sonuç: $r (DC $dc) - Başarısız"
        }
    }
    req.status == DiceRequestStatus.EXPIRED || req.isTimedOut(nowMs) -> "Süre doldu"
    else -> {
        val left = req.remainingSeconds(nowMs)
        if (left == null) "Yanıt bekleniyor" else "Yanıt bekleniyor (${left.coerceAtLeast(0)} sn kaldı)"
    }
}
