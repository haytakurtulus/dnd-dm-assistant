package com.example.dnddmasistani.ui.help

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.dnddmasistani.data.model.GameCharacter
import com.example.dnddmasistani.data.model.InitiativeEntry
import com.example.dnddmasistani.data.model.LogKind
import com.example.dnddmasistani.data.model.StatKeys
import com.example.dnddmasistani.data.model.TokenType
import com.example.dnddmasistani.data.repository.AuthRepository
import com.example.dnddmasistani.data.repository.BoardRepository
import com.example.dnddmasistani.ui.dice.abilityModifier
import kotlinx.coroutines.flow.first
import kotlin.random.Random
import com.example.dnddmasistani.data.repository.CharacterRepository
import com.example.dnddmasistani.data.repository.InitiativeRepository
import com.example.dnddmasistani.data.repository.SessionLogRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class InitiativeUiState(
    val loading: Boolean = true,
    val error: String? = null,
    val isDm: Boolean = false,
    val order: List<InitiativeEntry> = emptyList(),
    val currentTurn: Int = 0,
    val combatActive: Boolean = false,
    val characters: List<GameCharacter> = emptyList(),
    // DM'in ekleme formu
    val nameInput: String = "",
    val valueInput: String = "",
    val pendingRefId: String? = null
)

/**
 * M9 — İnisiyatif sırası ViewModel'i.
 * Sıra lobi belgesinde (initiativeOrder + currentTurn) tutulur; DM yazar, herkes canlı okur.
 */
class InitiativeViewModel(private val lobbyCode: String) : ViewModel() {

    private val repo = InitiativeRepository()
    private val characterRepo = CharacterRepository()
    private val logRepo = SessionLogRepository()
    private val boardRepo = BoardRepository()
    private val uid = AuthRepository().currentUserId

    private val _state = MutableStateFlow(InitiativeUiState())
    val state: StateFlow<InitiativeUiState> = _state.asStateFlow()

    init {
        // Lobi belgesini canlı izle (viewModelScope iptal olunca dinleyici de kapanır)
        viewModelScope.launch {
            repo.observeLobby(lobbyCode)
                .catch { e -> _state.update { it.copy(loading = false, error = "Sıra okunamadı: ${e.message}") } }
                .collect { lobby ->
                    if (lobby == null) {
                        _state.update { it.copy(loading = false, error = "Lobi bulunamadı.") }
                    } else {
                        _state.update {
                            it.copy(
                                loading = false,
                                error = null,
                                isDm = lobby.dmId == uid,
                                order = lobby.initiativeOrder,
                                currentTurn = lobby.currentTurn,
                                combatActive = lobby.combatActive
                            )
                        }
                    }
                }
        }
        // Hızlı ekleme için lobideki karakterler
        viewModelScope.launch {
            characterRepo.observeCharacters(lobbyCode)
                .catch { /* karakter listesi opsiyonel; hata olursa boş kalır */ }
                .collect { list -> _state.update { it.copy(characters = list) } }
        }
    }

    fun onNameChange(text: String) = _state.update { it.copy(nameInput = text, pendingRefId = null) }

    fun onValueChange(text: String) = _state.update { it.copy(valueInput = text.filter { c -> c.isDigit() || c == '-' }) }

    /** Karakter düğmesine basınca adını forma koyar. */
    fun pickCharacter(c: GameCharacter) =
        _state.update { it.copy(nameInput = c.name, pendingRefId = c.id) }

    /** Satır ekle; listeyi büyükten küçüğe sırala; sıradaki kişiyi koru. */
    fun addEntry() {
        val s = _state.value
        val value = s.valueInput.toIntOrNull()
        if (s.nameInput.isBlank() || value == null) {
            _state.update { it.copy(error = "İsim ve sayı gerekli.") }
            return
        }
        // Karakter düğmesi kullanılmadıysa ve yazılan isim tam olarak tek bir karakterle eşleşiyorsa
        // bağlantı (refId) burada, ekleme anında kurulur. Sıra kilidi ve "Sıra sende" uyarısı buna bakar.
        // (Çalışma anında isimle eşleştirme yapılmaz: aynı isimli bir NPC yanlışlıkla oyuncunun sırası sayılmasın.)
        val typed = s.nameInput.trim()
        val refId = s.pendingRefId ?: s.characters
            .filter { it.name.trim().equals(typed, ignoreCase = true) }
            .singleOrNull()?.id
        val entry = InitiativeEntry(name = typed, value = value, refId = refId)
        val currentEntry = s.order.getOrNull(s.currentTurn)
        val newOrder = (s.order + entry).sortedByDescending { it.value }
        // Sıradaki kişinin yeni yerini bul (aynı nesne olduğu için === ile)
        val newTurn = if (currentEntry == null) 0 else newOrder.indexOfFirst { it === currentEntry }.coerceAtLeast(0)
        _state.update { it.copy(nameInput = "", valueInput = "", pendingRefId = null, error = null) }
        save(newOrder, newTurn)
    }

    fun removeEntry(index: Int) {
        val s = _state.value
        if (index !in s.order.indices) return
        val newOrder = s.order.filterIndexed { i, _ -> i != index }
        val newTurn = when {
            newOrder.isEmpty() -> 0
            index < s.currentTurn -> s.currentTurn - 1
            else -> s.currentTurn.coerceAtMost(newOrder.size - 1)
        }
        save(newOrder, newTurn)
    }

    /** Sıradaki kişiye geç; sonuncudan sonra başa dön. */
    fun nextTurn() {
        val s = _state.value
        if (s.order.isEmpty()) return
        val next = (s.currentTurn + 1) % s.order.size
        viewModelScope.launch {
            try {
                repo.advanceTurn(lobbyCode, next)
                logRepo.add(lobbyCode, "Sıra: ${s.order[next].name}", LogKind.COMBAT)
            } catch (e: Exception) {
                _state.update { it.copy(error = "Kaydedilemedi: ${e.message}") }
            }
        }
    }

    /**
     * DM: "Herkes için at" — lobideki her karakter için d20 + Çeviklik değiştiricisi, aktif haritadaki
     * görünür NPC'ler için d20 (NPC'nin Çeviklik puanı tutulmuyor). Eşitlikte Çevikliği yüksek olan önde.
     * Mevcut liste değiştirilir; sıra baştan başlar.
     */
    fun rollAll() {
        val s = _state.value
        viewModelScope.launch {
            try {
                val pcs = s.characters.map { c ->
                    val dex = abilityModifier(c.stats[StatKeys.DEX] ?: 10)
                    Triple(InitiativeEntry(name = c.name, value = Random.nextInt(1, 21) + dex, refId = c.id), dex, c.name)
                }
                val mapId = repo.observeLobby(lobbyCode).first()?.activeMapId.orEmpty()
                val npcs = if (mapId.isBlank()) emptyList() else
                    boardRepo.observeMap(lobbyCode, mapId).first()?.tokens?.values
                        ?.filter { it.type == TokenType.NPC && !it.isHidden && !it.isNpcDown() }
                        ?.map { t -> Triple(InitiativeEntry(name = t.name, value = Random.nextInt(1, 21)), 0, t.name) }
                        .orEmpty()
                val all = (pcs + npcs).sortedWith(compareByDescending<Triple<InitiativeEntry, Int, String>> { it.first.value }
                    .thenByDescending { it.second })
                    .map { it.first }
                if (all.isEmpty()) {
                    _state.update { it.copy(error = "Lobide karakter ya da haritada NPC yok.") }
                    return@launch
                }
                repo.saveOrder(lobbyCode, all, 0)
                logRepo.add(lobbyCode, "İnisiyatif atıldı: " + all.joinToString(", ") { "${it.name} ${it.value}" }, LogKind.COMBAT)
            } catch (e: Exception) {
                _state.update { it.copy(error = "İnisiyatif atılamadı: ${e.message}") }
            }
        }
    }

    /** R1: Savaşı başlat / bitir. */
    fun toggleCombat() {
        val s = _state.value
        if (!s.combatActive && s.order.isEmpty()) {
            _state.update { it.copy(error = "Savaşı başlatmak için önce sıra listesini oluştur.") }
            return
        }
        viewModelScope.launch {
            try {
                repo.setCombat(lobbyCode, !s.combatActive)
                logRepo.add(lobbyCode, if (s.combatActive) "Savaş bitti" else "Savaş başladı", LogKind.COMBAT)
            } catch (e: Exception) {
                _state.update { it.copy(error = "Kaydedilemedi: ${e.message}") }
            }
        }
    }

    fun clearAll() = save(emptyList(), 0)

    private fun save(order: List<InitiativeEntry>, turn: Int) {
        viewModelScope.launch {
            try {
                repo.saveOrder(lobbyCode, order, turn)
            } catch (e: Exception) {
                _state.update { it.copy(error = "Kaydedilemedi: ${e.message}") }
            }
        }
    }
}
