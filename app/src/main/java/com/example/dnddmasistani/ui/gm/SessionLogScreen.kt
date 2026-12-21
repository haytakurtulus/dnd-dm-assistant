package com.example.dnddmasistani.ui.gm

import com.example.dnddmasistani.ui.common.TavernButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.dnddmasistani.data.model.DiceRequest
import com.example.dnddmasistani.data.model.DiceRequestStatus
import com.example.dnddmasistani.data.model.LogEntry
import com.example.dnddmasistani.data.model.LogKind
import com.example.dnddmasistani.data.model.Player
import com.example.dnddmasistani.data.repository.DiceRequestRepository
import com.example.dnddmasistani.data.repository.SessionLogRepository
import com.example.dnddmasistani.ui.common.AppScaffold
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Ekranda gösterilen tek satır (günlük kaydı ya da tamamlanmış zar isteği). */
data class LogLine(val timeMs: Long, val text: String, val kind: String, val detail: String? = null)

data class SessionLogUiState(
    val entries: List<LogEntry> = emptyList(),
    val requests: List<DiceRequest> = emptyList(),
    val players: List<Player> = emptyList(),
    val error: String? = null
) {
    /** Günlük + tamamlanmış zar istekleri, yeniden eskiye. */
    val lines: List<LogLine>
        get() {
            val log = entries.map {
                LogLine(it.createdAt?.toDate()?.time ?: System.currentTimeMillis(), it.text, it.kind)
            }
            val dice = requests.filter { it.status == DiceRequestStatus.COMPLETED }.map { r ->
                val who = players.firstOrNull { it.id == r.targetPlayerId }?.displayName?.ifBlank { null } ?: "Oyuncu"
                val result = r.resultValue
                val dc = r.hiddenDc
                val verdict = when {
                    result == null || dc == null -> ""
                    result >= dc -> " (DC $dc) - Başarılı"
                    else -> " (DC $dc) - Başarısız"
                }
                LogLine(
                    r.createdAt?.toDate()?.time ?: 0L,
                    "$who • ${r.reason}: ${result ?: "?"}$verdict",
                    LogKind.DICE,
                    r.resultDetail
                )
            }
            return (log + dice).sortedByDescending { it.timeMs }
        }
}

/** Oturum günlüğü ViewModel'i (yalnızca DM). */
class SessionLogViewModel(private val code: String) : ViewModel() {
    private val logRepo = SessionLogRepository()
    private val diceRepo = DiceRequestRepository()

    private val _state = MutableStateFlow(SessionLogUiState())
    val state: StateFlow<SessionLogUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            logRepo.observe(code)
                .catch {
                    _state.update {
                        it.copy(error = "Günlük okunamadı. Firestore kurallarını konsolda yeniden yayınladın mı?")
                    }
                }
                .collect { list -> _state.update { it.copy(entries = list, error = null) } }
        }
        viewModelScope.launch {
            diceRepo.observeRequestsForDm(code).catch { }.collect { list -> _state.update { it.copy(requests = list) } }
        }
        viewModelScope.launch {
            diceRepo.observePlayers(code).catch { }.collect { list -> _state.update { it.copy(players = list) } }
        }
    }

    /** DM'in elle yazdığı not. */
    fun addNote(text: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            if (!logRepo.add(code, text.trim(), LogKind.NOTE)) {
                _state.update { it.copy(error = "Not kaydedilemedi.") }
            }
        }
    }
}

/** DM: oturumda olanların kaydı (olaylar + zar sonuçları + kendi notları). */
@Composable
fun SessionLogScreen(lobbyCode: String, onBack: () -> Unit) {
    val vm: SessionLogViewModel = viewModel(
        key = "log_$lobbyCode",
        factory = viewModelFactory { initializer { SessionLogViewModel(lobbyCode) } }
    )
    val state by vm.state.collectAsStateWithLifecycle()
    var note by rememberSaveable { mutableStateOf("") }
    val timeFormat = SimpleDateFormat("HH:mm", Locale("tr"))

    AppScaffold(title = "Oturum Günlüğü", onBack = onBack) { modifier ->
        Column(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(300) },
                    label = { Text("Not ekle (ör. Hancı ejderhadan bahsetti)") },
                    modifier = Modifier.weight(1f)
                )
                TavernButton(onClick = { vm.addNote(note); note = "" }, enabled = note.isNotBlank()) { Text("Ekle") }
            }
            state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            val lines = state.lines
            if (lines.isEmpty()) {
                Text(
                    "Henüz kayıt yok. Savaş, sıra, tetikleyiciler, NPC olayları, zar sonuçları ve notların burada birikir.",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(lines) { line ->
                    Row(Modifier.fillMaxWidth()) {
                        Text(
                            timeFormat.format(Date(line.timeMs)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(48.dp)
                        )
                        Column(Modifier.weight(1f)) {
                            Text(
                                kindLabel(line.kind) + line.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = kindColor(line.kind) ?: MaterialTheme.colorScheme.onSurface
                            )
                            line.detail?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                        }
                    }
                    HorizontalDivider(Modifier.padding(top = 6.dp))
                }
            }
        }
    }
}

private fun kindLabel(kind: String) = when (kind) {
    LogKind.COMBAT -> "⚔ "
    LogKind.DICE -> "🎲 "
    LogKind.NOTE -> "✎ "
    else -> "• "
}

private fun kindColor(kind: String): Color? = when (kind) {
    LogKind.NOTE -> Color(0xFFE0B65A)
    else -> null
}
