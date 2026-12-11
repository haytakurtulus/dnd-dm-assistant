package com.example.dnddmasistani.ui.gm

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.dnddmasistani.data.model.DmSecret
import com.example.dnddmasistani.data.model.GameMap
import com.example.dnddmasistani.data.model.TriggerAction
import com.example.dnddmasistani.data.model.TriggerType
import com.example.dnddmasistani.data.model.cellKey
import com.example.dnddmasistani.data.repository.AuthRepository
import com.example.dnddmasistani.data.repository.BoardRepository
import com.example.dnddmasistani.data.repository.GmRepository
import com.example.dnddmasistani.data.repository.LobbyRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class GmUiState(
    val loading: Boolean = true,
    val isDm: Boolean = false,
    val mapId: String = "",
    val map: GameMap? = null,
    /** Hücre anahtarı ("x_y") -> o hücrenin DM sırrı. */
    val secrets: Map<String, DmSecret> = emptyMap(),
    val selected: Pair<Int, Int>? = null,
    /** Düzenlenmekte olan taslak (seçili hücre için). */
    val draft: DmSecret? = null,
    val message: String? = null
)

/** M6 — DM gizli panelinin ViewModel'i. */
class GmPanelViewModel : ViewModel() {

    private val lobbyRepo = LobbyRepository()
    private val boardRepo = BoardRepository()
    private val gmRepo = GmRepository()
    private val auth = AuthRepository()

    private val _state = MutableStateFlow(GmUiState())
    val state: StateFlow<GmUiState> = _state.asStateFlow()

    private var lobbyCode = ""
    private var mapJob: Job? = null
    private var dirty = false // taslak elle değiştirildi mi? (canlı güncelleme ezmesin)

    fun start(code: String) {
        if (lobbyCode == code) return
        lobbyCode = code
        viewModelScope.launch {
            lobbyRepo.observeLobby(code).catch { e -> showError(e) }.collect { lobby ->
                val isDm = lobby != null && lobby.dmId == auth.currentUserId
                _state.update { it.copy(loading = false, isDm = isDm) }
                if (lobby != null && isDm && lobby.activeMapId != _state.value.mapId) {
                    listenMap(lobby.activeMapId)
                }
            }
        }
    }

    private fun listenMap(mapId: String) {
        mapJob?.cancel()
        _state.update { it.copy(mapId = mapId, map = null, secrets = emptyMap(), selected = null, draft = null) }
        if (mapId.isBlank()) return
        // Aynı iş parçacığında iki dinleyici: harita (tokenlar) ve gizli notlar
        mapJob = viewModelScope.launch {
            launch {
                boardRepo.observeMap(lobbyCode, mapId).catch { e -> showError(e) }
                    .collect { map -> _state.update { it.copy(map = map) } }
            }
            gmRepo.observeSecrets(lobbyCode, mapId).catch { e -> showError(e) }.collect { list ->
                val byKey = list.associateBy { it.cellKey }
                _state.update { s ->
                    val key = s.selected?.let { cellKey(it.first, it.second) }
                    // Düzenleme yoksa taslağı canlı veriyle tazele
                    val refreshed = if (key != null && !dirty) (byKey[key]?.copy() ?: DmSecret(cellKey = key)) else s.draft
                    s.copy(secrets = byKey, draft = refreshed)
                }
            }
        }
    }

    // ---------------- Hücre seçimi ve taslak düzenleme ----------------

    fun selectCell(x: Int, y: Int) {
        val key = cellKey(x, y)
        dirty = false
        _state.update { it.copy(selected = x to y, draft = it.secrets[key]?.copy() ?: DmSecret(cellKey = key)) }
    }

    private fun edit(change: (DmSecret) -> DmSecret) {
        dirty = true
        _state.update { s -> s.copy(draft = s.draft?.let(change)) }
    }

    fun onNoteChange(text: String) = edit { it.copy(dmNote = text) }

    fun onTriggerEnabled(enabled: Boolean) = edit {
        if (enabled) it.copy(triggerType = TriggerType.ON_ENTER, triggerAction = it.triggerAction ?: TriggerAction.REVEAL_NPC)
        else it.copy(triggerType = null, triggerAction = null, triggerPayload = null)
    }

    fun onActionChange(action: String) = edit { it.copy(triggerAction = action, triggerPayload = null) }

    fun onPayloadChange(text: String) = edit { it.copy(triggerPayload = text) }

    // ---------------- Firestore yazmaları ----------------

    fun save() {
        val draft = _state.value.draft ?: return
        val mapId = _state.value.mapId
        val empty = draft.dmNote.isBlank() && draft.triggerType == null
        write("Kaydedildi.") {
            if (empty) gmRepo.deleteSecret(lobbyCode, mapId, draft.cellKey)
            else gmRepo.saveSecret(lobbyCode, mapId, draft)
            dirty = false
        }
    }

    fun resetTrigger() {
        val draft = _state.value.draft ?: return
        edit { it.copy(isTriggered = false) }
        // Kayıtlı belge varsa hemen sıfırla
        if (_state.value.secrets.containsKey(draft.cellKey)) {
            write("Tetikleyici sıfırlandı.") {
                gmRepo.setTriggered(lobbyCode, _state.value.mapId, draft.cellKey, false)
                dirty = false
            }
        }
    }

    /** Gizli NPC'yi oyunculara görünür yap. */
    fun revealNpc(tokenId: String) =
        write("NPC görünür yapıldı.") { gmRepo.revealNpc(lobbyCode, _state.value.mapId, tokenId) }

    fun dismissMessage() = _state.update { it.copy(message = null) }

    private fun write(okMessage: String, block: suspend () -> Unit) {
        viewModelScope.launch {
            runCatching { block() }
                .onSuccess { _state.update { it.copy(message = okMessage) } }
                .onFailure { showError(it) }
        }
    }

    private fun showError(e: Throwable) {
        val text = e.message.orEmpty()
        val msg = when {
            text.contains("PERMISSION_DENIED") -> "Bu işlem için yetkiniz yok."
            text.contains("UNAVAILABLE") -> "İnternet bağlantısı yok."
            else -> "Hata: ${e.localizedMessage ?: "bilinmeyen hata"}"
        }
        _state.update { it.copy(loading = false, message = msg) }
    }
}
