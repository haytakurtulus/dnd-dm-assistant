package com.example.dnddmasistani.ui.lobby

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.dnddmasistani.data.model.GameCharacter
import com.example.dnddmasistani.data.model.GameMap
import com.example.dnddmasistani.data.model.Lobby
import com.example.dnddmasistani.data.model.Player
import com.example.dnddmasistani.data.repository.AuthRepository
import com.example.dnddmasistani.data.repository.CharacterRepository
import com.example.dnddmasistani.data.repository.LobbyRepository
import com.example.dnddmasistani.data.repository.LocalMapRepository
import com.example.dnddmasistani.data.repository.SessionLogRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LobbyHostUiState(
    /** DM'in önceki lobileri (en yeni önce). */
    val myLobbies: List<Lobby> = emptyList(),
    /** Seçili (devam edilen) lobi kodu; null ise lobi listesi görünür. */
    val selectedCode: String? = null,
    val lobby: Lobby? = null,
    val players: List<Player> = emptyList(),
    val characters: List<GameCharacter> = emptyList(),
    /** DM cihazındaki yerel haritalar (Room). */
    val localMaps: List<GameMap> = emptyList(),
    val busy: Boolean = false,
    val message: String? = null
)

/** M4 — DM lobi ekranının ViewModel'i. */
class LobbyHostViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = LobbyRepository()
    private val characterRepo = CharacterRepository()
    private val localMaps = LocalMapRepository(app)
    private val auth = AuthRepository()
    private val logRepo = SessionLogRepository()

    private val _state = MutableStateFlow(LobbyHostUiState())
    val state: StateFlow<LobbyHostUiState> = _state.asStateFlow()

    private var lobbyJobs = mutableListOf<Job>()

    init {
        val uid = auth.currentUserId
        if (uid == null) {
            _state.update { it.copy(message = "Önce DM olarak giriş yapmalısınız.") }
        } else {
            // DM'in önceki lobileri
            viewModelScope.launch {
                repo.observeMyLobbies(uid).catch { e -> showError(e) }
                    .collect { list -> _state.update { it.copy(myLobbies = list) } }
            }
        }
        // Yerel harita kütüphanesi
        viewModelScope.launch {
            localMaps.observeMaps().catch { }.collect { maps -> _state.update { it.copy(localMaps = maps) } }
        }
    }

    // ---------------- Lobi seçimi ----------------

    fun createLobby() {
        val uid = auth.currentUserId ?: return showMessage("Önce DM olarak giriş yapmalısınız.")
        runBusy {
            val code = repo.createLobby(uid)
            selectLobby(code)
        }
    }

    /** "Devam Et": seçilen lobinin lobi/oyuncu/karakter dinleyicilerini başlatır. */
    fun selectLobby(code: String) {
        lobbyJobs.forEach { it.cancel() }
        lobbyJobs.clear()
        _state.update { it.copy(selectedCode = code, lobby = null, players = emptyList(), characters = emptyList()) }
        lobbyJobs += viewModelScope.launch {
            repo.observeLobby(code).catch { e -> showError(e) }
                .collect { l -> _state.update { it.copy(lobby = l) } }
        }
        lobbyJobs += viewModelScope.launch {
            repo.observePlayers(code).catch { e -> showError(e) }
                .collect { p -> _state.update { it.copy(players = p) } }
        }
        lobbyJobs += viewModelScope.launch {
            repo.observeCharacters(code).catch { e -> showError(e) }
                .collect { c -> _state.update { it.copy(characters = c) } }
        }
    }

    /** Lobi listesine dön (lobi açık kalır). */
    fun backToList() {
        lobbyJobs.forEach { it.cancel() }
        lobbyJobs.clear()
        _state.update { it.copy(selectedCode = null, lobby = null, players = emptyList(), characters = emptyList()) }
    }

    fun closeLobby() {
        val code = _state.value.selectedCode ?: return
        runBusy { repo.closeLobby(code) }
    }

    // ---------------- Harita yükleme ve karakter atama ----------------

    fun uploadMap(mapId: String) {
        val s = _state.value
        val code = s.selectedCode ?: return
        runBusy {
            val map = localMaps.getMap(mapId) ?: error("Harita bulunamadı.")
            repo.uploadMapToLobby(getApplication(), code, map, s.players, s.characters)
            showMessage("Harita lobiye yüklendi: ${map.title}")
            logRepo.add(code, "Harita masaya kondu: ${map.title}")
        }
    }

    fun assignCharacter(player: Player, character: GameCharacter) {
        val s = _state.value
        val code = s.selectedCode ?: return
        runBusy {
            repo.assignCharacter(code, player, character, s.lobby?.activeMapId.orEmpty())
            showMessage("${character.name.ifBlank { "Karakter" }} → ${player.displayName}")
        }
    }

    /** Paket A: Uzun Dinlenme — tüm karakterlerin canı dolar. */
    fun longRest() {
        val s = _state.value
        val code = s.selectedCode ?: return
        runBusy {
            characterRepo.longRest(code, s.characters)
            showMessage("Uzun dinlenme: herkesin canı doldu.")
            logRepo.add(code, "Uzun dinlenme (herkesin canı doldu)")
        }
    }

    fun dismissMessage() = _state.update { it.copy(message = null) }

    // ---------------- Yardımcılar ----------------

    private fun runBusy(block: suspend () -> Unit) {
        _state.update { it.copy(busy = true, message = null) }
        viewModelScope.launch {
            runCatching { block() }.onFailure { showError(it) }
            _state.update { it.copy(busy = false) }
        }
    }

    private fun showMessage(text: String) = _state.update { it.copy(message = text) }

    private fun showError(e: Throwable) {
        val text = e.message.orEmpty()
        showMessage(
            when {
                text.contains("PERMISSION_DENIED") -> "Bu işlem için yetkiniz yok (DM olarak giriş yaptınız mı?)."
                text.contains("UNAVAILABLE") || text.contains("network", true) -> "İnternet bağlantısı yok."
                text.contains("FirebaseApp") -> "Firebase yapılandırılmamış (google-services.json eksik)."
                else -> "Hata: ${e.localizedMessage ?: "bilinmeyen hata"}"
            }
        )
    }
}
