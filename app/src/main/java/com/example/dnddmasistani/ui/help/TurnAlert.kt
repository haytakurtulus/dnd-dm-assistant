package com.example.dnddmasistani.ui.help

import com.example.dnddmasistani.ui.common.TavernAlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.example.dnddmasistani.data.model.CombatRules
import com.example.dnddmasistani.data.model.Lobby
import com.example.dnddmasistani.data.repository.AuthRepository
import com.example.dnddmasistani.data.repository.BoardRepository
import com.example.dnddmasistani.data.repository.LobbyRepository
import com.example.dnddmasistani.ui.dice.vibrateAlert
import kotlinx.coroutines.flow.catch

/**
 * R4 — Savaşta sıra oyuncuya geçince telefon titrer ve "Sıra sende!" penceresi çıkar.
 * Zar isteği uyarısı ([com.example.dnddmasistani.ui.dice.DiceRequestAlert]) ile aynı desende,
 * oyuncunun bulunabileceği ekranlara eklenir. DM cihazında karakter olmadığı için hiç tetiklenmez.
 *
 * @param onOpenBoard null ise (zaten masadaysa) yalnızca "Tamam" düğmesi gösterilir.
 */
@Composable
fun TurnAlert(lobbyCode: String, onOpenBoard: (() -> Unit)?) {
    val context = LocalContext.current
    val uid = remember { AuthRepository().currentUserId } ?: return

    var lobby by remember { mutableStateOf<Lobby?>(null) }
    var myCharacterId by remember { mutableStateOf<String?>(null) }
    var show by remember { mutableStateOf(false) }
    val memoryKey = "$lobbyCode/$uid"

    LaunchedEffect(lobbyCode) {
        LobbyRepository().observeLobby(lobbyCode).catch { }.collect { lobby = it }
    }
    LaunchedEffect(lobbyCode, uid) {
        BoardRepository().observePlayer(lobbyCode, uid).catch { }.collect { myCharacterId = it?.assignedCharacterId }
    }

    val l = lobby
    val myTurn = l != null && l.combatActive && CombatRules.isTurnOf(l, myCharacterId)
    LaunchedEffect(myTurn, l?.turnSerial) {
        // Aynı tur için iki kez uyarma. Hafıza ekranlar arasında ortak: menüdeki pencereden "Masaya Git"
        // denince masa ekranındaki TurnAlert aynı tur için yeniden çıkmaz.
        if (myTurn && l != null && !TurnAlertMemory.alreadyNotified(memoryKey, l.turnSerial)) {
            TurnAlertMemory.remember(memoryKey, l.turnSerial)
            vibrateAlert(context)
            show = true
        }
        if (!myTurn) show = false
    }

    if (!show) return
    TavernAlertDialog(
        onDismissRequest = { show = false },
        title = { Text("Sıra sende!") },
        text = { Text("Savaşta sıra sana geldi. Masada tokenını hızın kadar hareket ettirebilirsin.") },
        confirmButton = {
            if (onOpenBoard != null) {
                TextButton(onClick = { show = false; onOpenBoard() }) { Text("Masaya Git") }
            } else {
                TextButton(onClick = { show = false }) { Text("Tamam") }
            }
        },
        dismissButton = if (onOpenBoard != null) {
            { TextButton(onClick = { show = false }) { Text("Sonra") } }
        } else null
    )
}

/** Hangi lobide hangi tur için uyarı gösterildiği (uygulama açık kaldıkça). */
private object TurnAlertMemory {
    private val notified = mutableMapOf<String, Any?>()
    fun alreadyNotified(key: String, turn: Any?): Boolean = key in notified && notified[key] == turn
    fun remember(key: String, turn: Any?) { notified[key] = turn }
}
