package com.example.dnddmasistani.ui.dice

import com.example.dnddmasistani.ui.common.TavernAlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.example.dnddmasistani.data.model.DiceRequest
import com.example.dnddmasistani.data.model.DiceRequestStatus
import com.example.dnddmasistani.data.repository.AuthRepository
import com.example.dnddmasistani.data.repository.DiceRequestRepository
import com.example.dnddmasistani.data.repository.formatSeconds
import com.example.dnddmasistani.data.repository.isTimedOut
import com.example.dnddmasistani.data.repository.remainingSeconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch

/**
 * M8 — Yeniden kullanılabilir zar isteği uyarısı.
 *
 * Oyuncu başka bir ekrandayken (oyuncu menüsü, oyun masası) DM zar isteği gönderirse:
 *  - telefon titrer,
 *  - "Zar İsteği" penceresi açılır (açıklama + geri sayım; gizli DC ASLA gösterilmez),
 *  - "Zara Git" düğmesi [onOpenDice] ile zar ekranına götürür.
 *
 * Kullanım: ekranın içine `DiceRequestAlert(lobbyCode) { navController.navigate(Routes.dice(lobbyCode)) }`
 * satırını eklemek yeterlidir; kendi dinleyicisini kendisi açıp kapatır.
 */
@Composable
fun DiceRequestAlert(lobbyCode: String, onOpenDice: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { DiceRequestRepository() }
    val uid = remember { AuthRepository().currentUserId }

    var pending by remember { mutableStateOf<List<DiceRequest>>(emptyList()) }
    var dismissed by remember { mutableStateOf(setOf<String>()) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    // 1) Firestore'u dinle. Yalnızca bu oyuncuya gelen istekler (kural gereği uid filtreli).
    LaunchedEffect(lobbyCode, uid) {
        if (uid == null) return@LaunchedEffect
        var firstSnapshot = true
        val known = mutableSetOf<String>()
        repo.observeRequestsForPlayer(lobbyCode, uid)
            .catch { /* DM ya da bağlantı sorunu: sessizce geç */ }
            .collect { list ->
                // hiddenDc oyuncu tarafında hiç saklanmaz
                val waiting = list
                    .filter { it.status == DiceRequestStatus.PENDING }
                    .map { it.copy(hiddenDc = null) }
                val fresh = waiting.filter { it.id !in known }
                known += waiting.map { it.id }
                // İlk yüklemede titreşim yok; sonradan gelen yeni istekte titreşim var.
                if (!firstSnapshot && fresh.isNotEmpty()) vibrateAlert(context)
                firstSnapshot = false
                pending = waiting
            }
    }

    // 2) Her saniye zamanı yenile ve süresi dolanları EXPIRED yap.
    LaunchedEffect(lobbyCode) {
        val expireSent = mutableSetOf<String>()
        while (true) {
            delay(1000)
            nowMs = System.currentTimeMillis()
            pending.filter { it.isTimedOut(nowMs) && it.id !in expireSent }.forEach { req ->
                expireSent += req.id
                try {
                    repo.expire(lobbyCode, req.id)
                } catch (_: Exception) {
                    expireSent -= req.id
                }
            }
        }
    }

    // En eski, süresi dolmamış ve "Sonra" denmemiş istek
    val current = pending
        .filter { it.id !in dismissed && !it.isTimedOut(nowMs) }
        .lastOrNull() ?: return

    val left = current.remainingSeconds(nowMs)
    TavernAlertDialog(
        onDismissRequest = { dismissed = dismissed + current.id },
        title = { Text("Zar İsteği!") },
        text = {
            Text(
                buildString {
                    append("DM senden zar istiyor: ${current.reason}\n")
                    append("Zar: ${current.diceType}")
                    if (left != null) append("\nKalan süre: ${formatSeconds(left)}")
                }
            )
        },
        confirmButton = {
            TextButton(onClick = {
                dismissed = dismissed + current.id
                onOpenDice()
            }) { Text("Zara Git") }
        },
        dismissButton = {
            TextButton(onClick = { dismissed = dismissed + current.id }) { Text("Sonra") }
        }
    )
}
