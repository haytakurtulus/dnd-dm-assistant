package com.example.dnddmasistani.ui.gm

import com.example.dnddmasistani.data.model.DmSecret
import com.example.dnddmasistani.data.model.Token
import com.example.dnddmasistani.data.model.TokenType
import com.example.dnddmasistani.data.model.TriggerAction
import com.example.dnddmasistani.data.model.TriggerType
import com.example.dnddmasistani.data.model.cellKey
import com.example.dnddmasistani.data.repository.GmRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** DM onayı bekleyen bir tetikleyici: "<oyuncu> şu karoya girdi". */
data class PendingTrigger(
    val tokenId: String,
    val playerName: String,
    val x: Int,
    val y: Int,
    val secret: DmSecret
)

/**
 * M6 — Tetikleyici değerlendirici. SUNUCUDA DEĞİL, yalnızca DM cihazında çalışır.
 *
 * Mantık (lineer):
 *  1. dmSecrets canlı dinlenir (hangi hücrede hangi tetikleyici var?).
 *  2. Token konumları değiştikçe [onTokensChanged] çağrılır.
 *  3. Bir PC tokenı bir önceki hücreden FARKLI bir hücreye geçtiyse ve o hücrede
 *     ON_ENTER tetikleyicisi olup henüz tetiklenmemişse -> [pending] listesine eklenir.
 *  4. Ekran DM'e onay dialogu gösterir; [apply] veya [dismiss] çağrılır.
 */
class TriggerWatcher(private val repo: GmRepository = GmRepository()) {

    private val _pending = MutableStateFlow<List<PendingTrigger>>(emptyList())
    val pending: StateFlow<List<PendingTrigger>> = _pending.asStateFlow()

    private var secrets: Map<String, DmSecret> = emptyMap()
    private val lastCells = mutableMapOf<String, String>() // tokenId -> "x_y"
    private var job: Job? = null
    private var lobbyCode = ""
    private var mapId = ""

    fun start(scope: CoroutineScope, code: String, activeMapId: String) {
        if (code == lobbyCode && activeMapId == mapId && job?.isActive == true) return
        stop()
        lobbyCode = code
        mapId = activeMapId
        job = scope.launch {
            repo.observeSecrets(code, activeMapId)
                .catch { /* DM değilse veya bağlantı koptuysa sessizce dur */ }
                .collect { list -> secrets = list.associateBy { it.cellKey } }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        secrets = emptyMap()
        lastCells.clear()
        lobbyCode = ""
        mapId = ""
        _pending.value = emptyList()
    }

    /** Haritadaki token listesi her değiştiğinde çağrılır. */
    fun onTokensChanged(tokens: Map<String, Token>) {
        for ((id, token) in tokens) {
            if (token.type != TokenType.PC) continue
            val now = cellKey(token.x, token.y)
            val before = lastCells.put(id, now)
            // before == null: ilk gözlem (zaten orada duruyordu), tetikleme.
            if (before == null || before == now) continue

            val secret = secrets[now] ?: continue
            if (secret.triggerType != TriggerType.ON_ENTER || secret.isTriggered) continue
            val alreadyQueued = _pending.value.any { it.tokenId == id && it.secret.cellKey == now }
            if (!alreadyQueued) {
                _pending.update { it + PendingTrigger(id, token.name, token.x, token.y, secret) }
            }
        }
    }

    /** DM "Uygula" dedi: eylemi yap ve hücreyi tetiklenmiş işaretle. */
    suspend fun apply(trigger: PendingTrigger) {
        removeFromQueue(trigger)
        val s = trigger.secret
        when (s.triggerAction) {
            TriggerAction.REVEAL_NPC ->
                s.triggerPayload?.takeIf { it.isNotBlank() }?.let { repo.revealNpc(lobbyCode, mapId, it) }
            TriggerAction.SHOW_MESSAGE ->
                s.triggerPayload?.takeIf { it.isNotBlank() }?.let { repo.broadcastMessage(lobbyCode, it) }
        }
        repo.setTriggered(lobbyCode, mapId, s.cellKey, true)
    }

    /** DM "Yoksay" dedi: hiçbir şey yapılmaz (hücre tekrar girilirse yine sorulur). */
    fun dismiss(trigger: PendingTrigger) = removeFromQueue(trigger)

    private fun removeFromQueue(trigger: PendingTrigger) {
        _pending.update { list -> list.filterNot { it === trigger } }
    }
}
