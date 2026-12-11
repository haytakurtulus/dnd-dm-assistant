package com.example.dnddmasistani.ui.lobby

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.dnddmasistani.data.model.GameCharacter
import com.example.dnddmasistani.data.repository.AuthRepository
import com.example.dnddmasistani.data.repository.LobbyRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LobbyJoinUiState(
    val code: String = "",
    val displayName: String = "",
    val busy: Boolean = false,
    val errorMessage: String? = null,
    /** Lobiye katıldıktan sonra true: ekran karakter seçimini gösterir. */
    val joined: Boolean = false,
    val uid: String? = null,
    val characters: List<GameCharacter> = emptyList(),
    /** Bu oyuncunun seçtiği karakter (varsa). */
    val myCharacterId: String? = null
)

/** M4 — Oyuncunun lobiye katılma ve karakter seçme ViewModel'i. */
class LobbyJoinViewModel(app: Application) : AndroidViewModel(app) {

    private val auth = AuthRepository()
    private val repo = LobbyRepository()

    /** Son katılınan lobi kodu ve ad: uygulama kapanıp açılınca tekrar yazmak gerekmesin. */
    private val prefs = app.getSharedPreferences("oyuncu", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(
        LobbyJoinUiState(
            code = prefs.getString(KEY_LAST_CODE, "").orEmpty(),
            displayName = prefs.getString(KEY_LAST_NAME, "").orEmpty()
        )
    )
    val state: StateFlow<LobbyJoinUiState> = _state.asStateFlow()

    /** QR okundu: lobi kodu alanını doldurur; ad da yazılıysa hemen katılır. */
    fun onQrScanned(text: String?) {
        if (text == null) return // kullanıcı tarayıcıdan geri çıktı
        val code = LobbyQr.parse(text)
        if (code == null) {
            _state.update { it.copy(errorMessage = "Bu QR kod bir lobi kodu değil.") }
            return
        }
        _state.update { it.copy(code = code, errorMessage = null) }
        if (_state.value.displayName.isNotBlank()) join()
    }

    fun onCodeChange(value: String) =
        _state.update { it.copy(code = value.filter(Char::isDigit).take(6), errorMessage = null) }

    fun onNameChange(value: String) =
        _state.update { it.copy(displayName = value.take(20), errorMessage = null) }

    /** Anonim giriş -> lobi kontrolü -> players/{uid} oluştur. */
    fun join() {
        val s = _state.value
        if (s.code.length != 6) return setError("Lobi kodu 6 haneli olmalıdır.")
        if (s.displayName.isBlank()) return setError("Lütfen görünen adınızı girin.")

        _state.update { it.copy(busy = true, errorMessage = null) }
        viewModelScope.launch {
            val uid = auth.signInPlayerAnonymously().getOrElse { e ->
                _state.update { it.copy(busy = false, errorMessage = toTurkish(e)) }
                return@launch
            }
            runCatching { repo.joinLobby(s.code, uid, s.displayName.trim()) }
                .onSuccess {
                    prefs.edit().putString(KEY_LAST_CODE, s.code).putString(KEY_LAST_NAME, s.displayName.trim()).apply()
                    _state.update { it.copy(busy = false, joined = true, uid = uid) }
                    observeCharacters(s.code, uid)
                }
                .onFailure { e -> _state.update { it.copy(busy = false, errorMessage = toTurkish(e)) } }
        }
    }

    /** Katıldıktan sonra karakterleri ve kendi seçimimizi canlı izle. */
    private fun observeCharacters(code: String, uid: String) {
        viewModelScope.launch {
            repo.observeCharacters(code)
                .catch { e -> _state.update { it.copy(errorMessage = toTurkish(e)) } }
                .collect { list ->
                    _state.update { s ->
                        s.copy(
                            characters = list,
                            myCharacterId = list.firstOrNull { it.ownerPlayerId == uid }?.id
                        )
                    }
                }
        }
    }

    /** Sahipsiz karakteri kendine ata. */
    fun claim(character: GameCharacter) {
        val s = _state.value
        val uid = s.uid ?: return
        _state.update { it.copy(busy = true, errorMessage = null) }
        viewModelScope.launch {
            runCatching { repo.claimCharacter(s.code, uid, character, s.displayName) }
                .onFailure { e -> _state.update { it.copy(errorMessage = toTurkish(e)) } }
            _state.update { it.copy(busy = false) }
        }
    }

    private fun setError(text: String) = _state.update { it.copy(errorMessage = text) }

    private fun toTurkish(e: Throwable): String {
        val text = e.message.orEmpty()
        return when {
            text.contains("LOBBY_NOT_FOUND") -> "Bu kodla bir lobi bulunamadı."
            text.contains("LOBBY_CLOSED") -> "Bu lobi kapatılmış."
            text.contains("PERMISSION_DENIED") -> "Bu işlem için yetkiniz yok (lobi kapalı olabilir)."
            text.contains("FirebaseApp") -> "Firebase yapılandırılmamış (google-services.json eksik)."
            text.contains("network", ignoreCase = true) || text.contains("UNAVAILABLE") ->
                "İnternet bağlantısı yok."
            else -> "Katılım başarısız: ${e.localizedMessage ?: "bilinmeyen hata"}"
        }
    }
}

private const val KEY_LAST_CODE = "son_lobi_kodu"
private const val KEY_LAST_NAME = "son_gorunen_ad"
