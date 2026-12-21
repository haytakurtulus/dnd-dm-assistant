package com.example.dnddmasistani.ui.lobby

import androidx.compose.material.icons.filled.Home
import com.example.dnddmasistani.ui.common.EmptyState
import com.example.dnddmasistani.ui.common.TavernAlertDialog
import com.example.dnddmasistani.ui.common.TavernButton
import com.example.dnddmasistani.ui.common.TavernOutlinedButton
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import com.example.dnddmasistani.ui.common.tavernPanel
import com.example.dnddmasistani.ui.theme.Cinzel
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.dnddmasistani.data.model.GameCharacter
import com.example.dnddmasistani.data.model.Lobby
import com.example.dnddmasistani.data.model.LobbyStatus
import com.example.dnddmasistani.data.model.Player
import com.example.dnddmasistani.navigation.Routes
import com.example.dnddmasistani.ui.common.AppScaffold

private fun statusText(status: String) = when (status) {
    LobbyStatus.WAITING -> "Bekliyor"
    LobbyStatus.ACTIVE -> "Aktif"
    LobbyStatus.CLOSED -> "Kapalı"
    else -> status
}

// =====================================================================
// M4 — DM: lobi yönetimi
// =====================================================================

@Composable
fun LobbyHostScreen(
    onBack: () -> Unit,
    onOpenBoard: (lobbyCode: String) -> Unit,
    onOpenGmPanel: (lobbyCode: String) -> Unit,
    onOpenCharacter: (lobbyCode: String, characterId: String) -> Unit,
    onOpenDice: (lobbyCode: String) -> Unit,
    onOpenInitiative: (lobbyCode: String) -> Unit,
    onOpenLog: (lobbyCode: String) -> Unit = {}
) {
    val vm: LobbyHostViewModel = viewModel()
    val state by vm.state.collectAsStateWithLifecycle()
    val code = state.selectedCode
    var assignFor by remember { mutableStateOf<Player?>(null) }
    var confirmRest by remember { mutableStateOf(false) }
    var showQr by remember { mutableStateOf(false) }

    // DM: lobi QR kodu (oyuncular kamerayla okutarak katılır)
    val qrCode = state.selectedCode
    if (showQr && qrCode != null) LobbyQrDialog(qrCode, onDismiss = { showQr = false })

    AppScaffold(title = "Lobi Yönetimi", onBack = if (code == null) onBack else vm::backToList) { modifier ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            state.message?.let { msg ->
                Column(Modifier.fillMaxWidth().tavernPanel()) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(msg, Modifier.weight(1f))
                        TextButton(onClick = vm::dismissMessage) { Text("Tamam") }
                    }
                }
            }

            if (code == null) {
                // ---------- Lobi listesi ----------
                TavernButton(onClick = vm::createLobby, enabled = !state.busy, modifier = Modifier.fillMaxWidth()) {
                    Text("Yeni Lobi Oluştur")
                }
                Text("Önceki Lobilerim", style = MaterialTheme.typography.titleMedium)
                if (state.myLobbies.isEmpty()) EmptyState(
                    Icons.Filled.Home, "Henüz lobi yok",
                    "Yukarıdaki \"Yeni Lobi Oluştur\" ile masanı kur; oyuncular 6 haneli kodla katılır."
                )
                state.myLobbies.forEach { lobby ->
                    LobbyListItem(lobby, onContinue = { vm.selectLobby(lobby.code) })
                }
            } else {
                // ---------- Seçili lobi ----------
                val lobby = state.lobby
                val closed = lobby?.status == LobbyStatus.CLOSED

                // Lobi kodu kartı: oyuncuların gireceği kod büyük ve altın renkte
                Box(Modifier.fillMaxWidth().tavernPanel(highlight = true, shape = RoundedCornerShape(16.dp))) {
                    Column(
                        Modifier.fillMaxWidth().padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("LOBİ KODU", style = MaterialTheme.typography.labelLarge, letterSpacing = 3.sp)
                        Text(
                            code,
                            style = MaterialTheme.typography.displayMedium,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 6.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            "${statusText(lobby?.status.orEmpty())} • ${state.players.size} oyuncu",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text("Oyuncular bu kodu girerek ya da QR'ı okutarak katılır.", style = MaterialTheme.typography.bodySmall)
                        if (!closed) {
                            TextButton(onClick = { showQr = true }) { Text("QR Kodu Göster") }
                            TextButton(onClick = vm::closeLobby, enabled = !state.busy) {
                                Text("Lobiyi Kapat", color = MaterialTheme.colorScheme.secondary)
                            }
                        }
                    }
                }

                // Masa kısayolları: en sık kullanılan 4 ekran 2x2 ızgarada
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    QuickTile("Oyun Masası", Icons.Filled.PlayArrow, Modifier.weight(1f), primary = true) {
                        onOpenBoard(code)
                    }
                    QuickTile("Gizli Panel", Icons.Filled.Lock, Modifier.weight(1f)) { onOpenGmPanel(code) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    QuickTile("Zar İsteği", Icons.Filled.Notifications, Modifier.weight(1f)) { onOpenDice(code) }
                    QuickTile("İnisiyatif", Icons.AutoMirrored.Filled.List, Modifier.weight(1f)) {
                        onOpenInitiative(code)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    QuickTile("Oturum Günlüğü", Icons.Filled.Edit, Modifier.weight(1f)) { onOpenLog(code) }
                }

                // Harita yükleme
                SectionCard("Haritalarım", Icons.Filled.LocationOn) {
                    if (state.localMaps.isEmpty()) {
                        Text("Önce DM menüsünden bir harita oluşturun.", style = MaterialTheme.typography.bodyMedium)
                    }
                    state.localMaps.forEach { map ->
                        val onTable = lobby?.activeMapId == map.id
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(map.title.ifBlank { "(adsız harita)" }, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${map.width}x${map.height} kare" + if (onTable) " • şu an masada" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (onTable) MaterialTheme.colorScheme.tertiary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (onTable) {
                                TavernOutlinedButton(onClick = { vm.uploadMap(map.id) }, enabled = !state.busy && !closed) {
                                    Text("Yeniden Yükle")
                                }
                            } else {
                                // Liste içinde ikincil düğme: alt alta çok sayıda parlak düğme göz yormasın
                                TavernOutlinedButton(onClick = { vm.uploadMap(map.id) }, enabled = !state.busy && !closed) {
                                    Text("Masaya Koy")
                                }
                            }
                        }
                    }
                }

                // Oyuncular
                SectionCard("Oyuncular (${state.players.size})", Icons.Filled.Person) {
                    if (state.players.isEmpty()) {
                        EmptyState(Icons.Filled.Person, "Henüz kimse katılmadı", "Kodu oyunculara söyle ya da QR kodu okut.")
                    }
                    state.players.forEach { player ->
                        val ch = state.characters.firstOrNull { it.id == player.assignedCharacterId }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            InitialBadge(player.displayName)
                            Column(Modifier.weight(1f)) {
                                Text(player.displayName.ifBlank { "(adsız)" }, fontWeight = FontWeight.SemiBold)
                                Text(
                                    ch?.let { "Karakter: ${it.name.ifBlank { "(adsız)" }}" } ?: "Karakter atanmadı",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (ch == null) MaterialTheme.colorScheme.secondary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(onClick = { assignFor = player }, enabled = !closed) {
                                Text(if (ch == null) "Ata" else "Değiştir")
                            }
                        }
                    }
                }

                // Karakterler
                SectionCard("Karakterler (${state.characters.size})", Icons.Filled.Face) {
                    state.characters.forEach { c ->
                        val owner = state.players.firstOrNull { it.id == c.ownerPlayerId }
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { onOpenCharacter(code, c.id) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            InitialBadge(c.name)
                            Column(Modifier.weight(1f)) {
                                Text(c.name.ifBlank { "(adsız)" }, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "Can ${c.hpCurrent}/${c.hpMax} • sahibi: ${owner?.displayName ?: "yok"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                        }
                    }
                    TavernOutlinedButton(
                        onClick = { onOpenCharacter(code, Routes.CHARACTER_NEW) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Text("Yeni Karakter", Modifier.padding(start = 6.dp))
                    }
                    if (state.characters.isNotEmpty()) {
                        TextButton(
                            onClick = { confirmRest = true },
                            enabled = !state.busy && !closed,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Uzun Dinlenme (herkesin canı dolar)") }
                    }
                }
            }
        }
    }

    // Uzun dinlenme onayı (yanlışlıkla basılıp savaş ortasında canlar dolmasın)
    if (confirmRest) {
        TavernAlertDialog(
            onDismissRequest = { confirmRest = false },
            title = { Text("Uzun Dinlenme") },
            text = { Text("Tüm karakterlerin canı en yüksek değere çıkacak ve \"Bilinçsiz\" durumu kalkacak. Devam edilsin mi?") },
            confirmButton = {
                TextButton(onClick = { confirmRest = false; vm.longRest() }) { Text("Dinlen") }
            },
            dismissButton = { TextButton(onClick = { confirmRest = false }) { Text("Vazgeç") } }
        )
    }

    // Karakter atama penceresi
    assignFor?.let { player ->
        val free = state.characters.filter { it.ownerPlayerId == null || it.ownerPlayerId == player.id }
        TavernAlertDialog(
            onDismissRequest = { assignFor = null },
            title = { Text("${player.displayName} için karakter seç") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (free.isEmpty()) Text("Atanabilecek boş karakter yok. Önce 'Yeni Karakter' oluşturun.")
                    free.forEach { c ->
                        TextButton(
                            onClick = {
                                vm.assignCharacter(player, c)
                                assignFor = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(c.name.ifBlank { "(adsız)" }, modifier = Modifier.fillMaxWidth()) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { assignFor = null }) { Text("Vazgeç") } }
        )
    }
}

/** Lobi ekranındaki büyük kısayol kutusu (ikon + yazı). */
@Composable
private fun QuickTile(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier
            .height(88.dp)
            .clip(shape)
            .tavernPanel(highlight = primary, shape = shape)
            .clickable(onClick = onClick)
    ) {
        Column(
            Modifier.fillMaxSize().padding(12.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(
                label,
                style = MaterialTheme.typography.titleSmall,
                fontFamily = Cinzel,
                fontWeight = FontWeight.SemiBold,
                color = if (primary) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

/** Başlıklı bölüm kartı (Haritalar, Oyuncular, Karakterler). */
@Composable
private fun SectionCard(title: String, icon: ImageVector, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth().tavernPanel()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            content()
        }
    }
}

/** İsmin baş harfini gösteren küçük yuvarlak rozet. */
@Composable
private fun InitialBadge(name: String) {
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface, modifier = Modifier.size(36.dp)) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                name.trim().take(1).uppercase().ifEmpty { "?" },
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun LobbyListItem(lobby: Lobby, onContinue: () -> Unit) {
    Column(Modifier.fillMaxWidth().tavernPanel()) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Kod: ${lobby.code}", style = MaterialTheme.typography.titleMedium)
                Text("Durum: ${statusText(lobby.status)}", style = MaterialTheme.typography.bodySmall)
            }
            TavernOutlinedButton(onClick = onContinue) { Text("Devam Et") }
        }
    }
}

// =====================================================================
// M4 — Oyuncu: kodla katılma ve karakter seçme
// =====================================================================

@Composable
fun LobbyJoinScreen(onBack: () -> Unit, onJoined: (lobbyCode: String) -> Unit) {
    val vm: LobbyJoinViewModel = viewModel()
    val state by vm.state.collectAsStateWithLifecycle()
    // Kamera ile QR okuma: uygulama içi tarayıcı penceresi (CameraX + ML Kit)
    var scanning by remember { mutableStateOf(false) }
    if (scanning) {
        QrScannerDialog(
            onResult = { text -> scanning = false; vm.onQrScanned(text) },
            onDismiss = { scanning = false }
        )
    }

    AppScaffold(title = "Lobiye Katıl", onBack = onBack) { modifier ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!state.joined) {
                // ---------- 1. adım: kod + ad ----------
                TavernOutlinedButton(
                    onClick = { scanning = true },
                    modifier = Modifier.fillMaxWidth().height(56.dp)
                ) { Text("QR Okut (kamera)") }
                Text(
                    "DM'in lobi ekranındaki QR kodu okut ya da 6 haneli kodu yaz.",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = state.code,
                    onValueChange = vm::onCodeChange,
                    label = { Text("6 haneli lobi kodu") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = state.displayName,
                    onValueChange = vm::onNameChange,
                    label = { Text("Görünen ad") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                state.errorMessage?.let {
                    Text(it, color = MaterialTheme.colorScheme.error)
                }
                TavernButton(onClick = vm::join, enabled = !state.busy, modifier = Modifier.fillMaxWidth()) {
                    Text(if (state.busy) "Katılınıyor..." else "Katıl")
                }
            } else {
                // ---------- 2. adım: karakter seçimi ----------
                Text("Lobiye katıldınız!", style = MaterialTheme.typography.titleMedium)
                Text("Oynayacağınız karakteri seçin:")
                val mine = state.characters.firstOrNull { it.id == state.myCharacterId }
                if (mine != null) {
                    Text("Seçilen karakter: ${mine.name.ifBlank { "(adsız)" }}", style = MaterialTheme.typography.titleMedium)
                }
                val free = state.characters.filter { it.ownerPlayerId == null }
                if (mine == null && free.isEmpty()) {
                    Text("Şu an seçilebilecek karakter yok. DM'in karakter oluşturmasını bekleyin veya karakter seçmeden devam edin.")
                }
                if (mine == null) {
                    free.forEach { c ->
                        TavernOutlinedButton(
                            onClick = { vm.claim(c) },
                            enabled = !state.busy,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("${c.name.ifBlank { "(adsız)" }} ${c.charClass}".trim()) }
                    }
                }
                state.errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                TavernButton(onClick = { onJoined(state.code) }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (mine != null) "Devam Et" else "Karakter Seçmeden Devam Et")
                }
            }
        }
    }
}
