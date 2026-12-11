package com.example.dnddmasistani.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.dnddmasistani.data.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Ekranın o anki durumu. Ekran yalnızca bunu okur, değiştirmez. */
data class DmLoginUiState(
    val email: String = "",
    val password: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val isSignedIn: Boolean = false
)

class DmLoginViewModel(
    private val authRepository: AuthRepository = AuthRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(DmLoginUiState())
    val uiState: StateFlow<DmLoginUiState> = _uiState.asStateFlow()

    fun onEmailChange(value: String) = _uiState.update { it.copy(email = value.trim(), errorMessage = null) }

    fun onPasswordChange(value: String) = _uiState.update { it.copy(password = value, errorMessage = null) }

    fun signIn() = submit(isRegister = false)

    fun register() = submit(isRegister = true)

    private fun submit(isRegister: Boolean) {
        val state = _uiState.value
        if (state.email.isBlank() || state.password.length < 6) {
            _uiState.update { it.copy(errorMessage = "Geçerli bir e-posta ve en az 6 karakterli şifre girin.") }
            return
        }
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        viewModelScope.launch {
            val result = if (isRegister) {
                authRepository.registerDm(state.email, state.password)
            } else {
                authRepository.signInDm(state.email, state.password)
            }
            result
                .onSuccess { _uiState.update { it.copy(isLoading = false, isSignedIn = true) } }
                .onFailure { error ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = toTurkishMessage(error)) }
                }
        }
    }

    private fun toTurkishMessage(error: Throwable): String = when {
        error is IllegalStateException && error.message?.contains("FirebaseApp") == true ->
            "Firebase yapılandırılmamış (google-services.json eksik)."
        error.message?.contains("password", ignoreCase = true) == true ->
            "E-posta veya şifre hatalı."
        error.message?.contains("network", ignoreCase = true) == true ->
            "İnternet bağlantısı yok."
        error.message?.contains("already in use", ignoreCase = true) == true ->
            "Bu e-posta zaten kayıtlı. Giriş yapmayı deneyin."
        else -> "Giriş başarısız: ${error.localizedMessage ?: "bilinmeyen hata"}"
    }
}
