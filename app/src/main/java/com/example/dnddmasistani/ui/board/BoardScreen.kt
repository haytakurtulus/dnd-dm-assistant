package com.example.dnddmasistani.ui.board

import androidx.compose.foundation.layout.height
import com.example.dnddmasistani.ui.theme.Night
import androidx.compose.ui.graphics.Brush
import com.example.dnddmasistani.ui.common.TavernToggleButton
import com.example.dnddmasistani.ui.common.TavernAlertDialog
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.border
import androidx.compose.ui.platform.LocalContext
import com.example.dnddmasistani.data.tiles.NpcImages
import com.example.dnddmasistani.ui.common.TavernButton
import com.example.dnddmasistani.ui.common.TavernOutlinedButton
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import com.example.dnddmasistani.data.avatar.AvatarImages
import com.example.dnddmasistani.data.model.CombatRules
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import com.example.dnddmasistani.data.model.NpcTemplate
import com.example.dnddmasistani.data.model.NpcTemplates
import com.example.dnddmasistani.data.model.Token
import com.example.dnddmasistani.data.model.TokenType
import com.example.dnddmasistani.data.model.TriggerAction
import com.example.dnddmasistani.ui.common.AppScaffold
import com.example.dnddmasistani.ui.gm.PendingTrigger

/**
 * M5 — Oyun masası. DM ve oyuncu AYNI ekranı kullanır; fark `state.isDm` ile belirlenir.
 *
 * Diğer modüller için yer bırakıldı:
 *  - [overlayContent]: harita üstüne (Box içine) çizilen serbest alan. Örn. M8 zar isteği
 *    uyarısı buraya `BoardScreen(..., overlayContent = { DiceRequestBanner(...) })` ile konabilir.
 *  - [onOpenGmPanel]: verilirse DM araç çubuğunda "Gizli Panel" düğmesi çıkar
 *    (AppNavHost'ta `onOpenGmPanel = { navController.navigate(Routes.gmPanel(it)) }` bağlanmalı).
 */
@Composable
fun BoardScreen(
    lobbyCode: String,
    onBack: () -> Unit,
    onOpenGmPanel: ((lobbyCode: String) -> Unit)? = null,
    overlayContent: @Composable BoxScope.() -> Unit = {}
) {
    val vm: BoardViewModel = viewModel(key = "board_$lobbyCode")
    LaunchedEffect(lobbyCode) { vm.start(lobbyCode) }
    val state by vm.state.collectAsStateWithLifecycle()
    val pending by vm.pendingTriggers.collectAsStateWithLifecycle()

    var showNpcDialog by remember { mutableStateOf(false) }
    var showTokenList by remember { mutableStateOf(false) }

    AppScaffold(title = if (state.isDm) "Oyun Masası (DM)" else "Oyun Masası", onBack = onBack) { modifier ->
        Column(modifier = modifier.fillMaxSize()) {

            // ---------- DM araç çubuğu ----------
            if (state.isDm && state.map != null) {
                // Hepsi aynı yükseklikte; sağ kenardaki solma "kaydırınca devamı var" ipucu verir
                val toolMod = Modifier.height(38.dp)
                val toolPad = PaddingValues(horizontal = 12.dp)
                Box {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(start = 8.dp, end = 24.dp, top = 4.dp, bottom = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TavernToggleButton(state.fogMode, vm::toggleFogMode, toolMod, toolPad) { Text("Sis Aç/Kapat") }
                        TavernToggleButton(state.autoVision, vm::toggleAutoVision, toolMod, toolPad) { Text("Oto Görüş") }
                        TavernOutlinedButton({ showNpcDialog = true }, toolMod, contentPadding = toolPad) { Text("NPC Ekle") }
                        TavernOutlinedButton({ showTokenList = true }, toolMod, contentPadding = toolPad) { Text("Tokenlar") }
                        if (onOpenGmPanel != null) {
                            TavernOutlinedButton({ onOpenGmPanel(lobbyCode) }, toolMod, contentPadding = toolPad) {
                                Text("Gizli Panel")
                            }
                        }
                    }
                    Box(
                        Modifier
                            .align(Alignment.CenterEnd)
                            .width(28.dp)
                            .height(46.dp)
                            .background(Brush.horizontalGradient(listOf(Color.Transparent, Night)))
                    )
                }
                if (state.fogMode) {
                    Text(
                        "Sis modu açık: bir karoya dokunarak açın veya kapatın.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }

            // ---------- R1/R2: savaş şeridi ----------
            state.combatBanner?.let { banner ->
                Surface(
                    color = if (state.canMove && !state.isDm) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            banner,
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f).padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                        // DM sırayı masadan ayrılmadan ilerletebilir (İnisiyatif ekranına gitmeye gerek yok)
                        if (state.isDm) {
                            TavernOutlinedButton(
                                onClick = vm::nextTurn,
                                modifier = Modifier.padding(end = 8.dp).height(36.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp)
                            ) { Text("Sonraki Tur") }
                        }
                    }
                }
            }
            state.notice?.let { n ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(n, color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f))
                    TextButton(onClick = vm::dismissNotice) { Text("Tamam") }
                }
            }

            // ---------- Harita ----------
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val map = state.map
                when {
                    state.loading ->
                        CircularProgressIndicator(Modifier.align(Alignment.Center))
                    state.lobby != null && state.lobby?.activeMapId.isNullOrBlank() ->
                        Text(
                            "DM henüz bir harita yüklemedi.",
                            modifier = Modifier.align(Alignment.Center).padding(24.dp)
                        )
                    map == null && state.errorMessage == null ->
                        CircularProgressIndicator(Modifier.align(Alignment.Center))
                    map != null ->
                        BoardCanvas(
                            map = map,
                            isDm = state.isDm,
                            myUid = state.myUid,
                            imageVersion = state.imageVersion,
                            avatars = state.avatars,
                            canDragTokens = state.canMove,
                            moveLimit = state.moveLimit,
                            downCharacterIds = state.downCharacterIds,
                            tokenStatuses = state.tokenStatuses,
                            onCellTap = vm::onCellTap,
                            onTokenTap = vm::onTokenTap,
                            onTokenDropped = vm::onTokenDropped
                        )
                    // Harita yüklenemediyse boş ekran yerine sebebi göster (uyarı penceresi kapatılsa bile)
                    else ->
                        Text(
                            "Harita yüklenemedi. Geri çıkıp masayı yeniden açın.",
                            modifier = Modifier.align(Alignment.Center).padding(24.dp)
                        )
                }
                // Savaşta sırası gelenin portresi: herkesin ekranında sağ altta
                state.lobby?.takeIf { it.combatActive }?.let { lobby ->
                    CombatRules.currentEntry(lobby)?.let { entry ->
                        TurnPortrait(
                            name = entry.name,
                            avatarBase64 = entry.refId?.let { state.avatars[it] },
                            isNpc = entry.refId == null,
                            modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp)
                        )
                    }
                }
                overlayContent()
            }
        }
    }

    // ---------- Dialoglar ----------

    if (showNpcDialog) {
        AddNpcDialog(
            onDismiss = { showNpcDialog = false },
            onAdd = { name, hidden, hp, ac, templateId ->
                vm.addNpc(name, hidden, hp, ac, templateId)
                showNpcDialog = false
            }
        )
    }

    if (showTokenList) {
        val tokens = state.map?.tokens.orEmpty()
        TavernAlertDialog(
            onDismissRequest = { showTokenList = false },
            title = { Text("Tokenlar") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (tokens.isEmpty()) Text("Haritada token yok.")
                    tokens.forEach { (id, token) ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(
                                Modifier
                                    .weight(1f)
                                    .then(
                                        if (token.type == TokenType.NPC) Modifier.clickable {
                                            showTokenList = false
                                            vm.onTokenTap(id)
                                        } else Modifier
                                    )
                            ) {
                                Text(token.name.ifBlank { "(adsız)" })
                                Text(
                                    if (token.type == TokenType.PC) "Oyuncu karakteri" else npcSummary(token),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            if (token.type == TokenType.NPC) {
                                Switch(
                                    checked = token.isHidden,
                                    onCheckedChange = { vm.setTokenHidden(id, it) }
                                )
                                Text(" Gizli", style = MaterialTheme.typography.bodySmall)
                                TextButton(onClick = { vm.deleteToken(id) }) { Text("Sil") }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showTokenList = false }) { Text("Kapat") } }
        )
    }

    // DM: NPC kartı (tokena dokununca)
    state.openNpcId?.let { id ->
        val token = state.map?.tokens?.get(id)
        if (token == null) vm.closeNpc() else NpcCardDialog(
            token = token,
            onHp = { vm.changeNpcHp(id, it) },
            onStats = { hp, ac -> vm.setNpcStats(id, hp, ac) },
            onHidden = { vm.setTokenHidden(id, it) },
            onDelete = { vm.deleteToken(id); vm.closeNpc() },
            onClose = vm::closeNpc
        )
    }

    // DM: harita geçişi onayı
    state.pendingExit?.let { exit ->
        TavernAlertDialog(
            onDismissRequest = vm::dismissExit,
            title = { Text("Harita geçişi") },
            text = {
                Text(
                    "${exit.tokenName} geçiş noktasına ulaştı.\n\n" +
                        "Masa \"${exit.targetTitle}\" haritasına geçsin mi? Tüm oyuncular o haritanın " +
                        "başlangıç noktasında başlar."
                )
            },
            confirmButton = { TavernButton(onClick = vm::applyExit) { Text("Geç") } },
            dismissButton = { TextButton(onClick = vm::dismissExit) { Text("Şimdi değil") } }
        )
    }

    // DM'e tetikleyici onayı (sıradaki ilk bekleyen)
    pending.firstOrNull()?.let { trigger ->
        TriggerConfirmDialog(
            trigger = trigger,
            npcName = state.map?.tokens?.get(trigger.secret.triggerPayload.orEmpty())?.name,
            onApply = { vm.applyTrigger(trigger) },
            onDismiss = { vm.dismissTrigger(trigger) }
        )
    }

    // Oyuncuya DM mesajı
    state.broadcast?.let { message ->
        TavernAlertDialog(
            onDismissRequest = vm::dismissBroadcast,
            title = { Text("DM'den Mesaj") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = vm::dismissBroadcast) { Text("Tamam") } }
        )
    }

    state.errorMessage?.let { message ->
        TavernAlertDialog(
            onDismissRequest = vm::dismissError,
            title = { Text("Uyarı") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = vm::dismissError) { Text("Tamam") } }
        )
    }
}

/**
 * Sırası gelen karakterin portresi (orta boy kart). Oyuncu kendi avatarını yüklediyse o gösterilir,
 * yoksa adının baş harfi (oyuncu: mavi, NPC: kırmızı). Yalnızca savaş açıkken görünür.
 */
@Composable
private fun TurnPortrait(name: String, avatarBase64: String?, isNpc: Boolean, modifier: Modifier = Modifier) {
    val avatar = remember(avatarBase64) { AvatarImages.decode(avatarBase64) }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f),
        border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
        shadowElevation = 6.dp,
        modifier = modifier
    ) {
        // Yatay, küçük kart: haritayı az kapatsın. Solda yuvarlak portre, sağda "SIRA" + ad.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(start = 8.dp, end = 14.dp, top = 8.dp, bottom = 8.dp).widthIn(max = 200.dp)
        ) {
            val ring = Modifier.size(48.dp).clip(CircleShape).border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape)
            if (avatar != null) {
                Image(bitmap = avatar, contentDescription = name, contentScale = ContentScale.Crop, modifier = ring)
            } else {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = ring.background(if (isNpc) Color(0xFF8E2A2A) else Color(0xFF1E3A5F))
                ) {
                    Text(
                        name.trim().take(1).uppercase(),
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White
                    )
                }
            }
            Column {
                Text("SIRA", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                Text(
                    name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** "Can 5/7 • AC 13" (girilmediyse "NPC"). */
private fun npcSummary(token: Token): String {
    val parts = mutableListOf<String>()
    token.hpMax?.let { parts += "Can ${token.hpCurrent ?: it}/$it" }
    token.ac?.let { parts += "AC $it" }
    return if (parts.isEmpty()) "NPC" else "NPC • " + parts.joinToString(" • ")
}

@Composable
private fun AddNpcDialog(
    onDismiss: () -> Unit,
    onAdd: (name: String, hidden: Boolean, hp: Int?, ac: Int?, templateId: String?) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var hidden by remember { mutableStateOf(false) }
    var hp by remember { mutableStateOf("") }
    var ac by remember { mutableStateOf("") }
    var template by remember { mutableStateOf<NpcTemplate?>(null) }
    var showPicker by remember { mutableStateOf(false) }
    if (showPicker) {
        TemplatePickerDialog(
            onPick = { t ->
                template = t
                name = t.name
                hp = t.hp.toString()
                ac = t.ac.toString()
                showPicker = false
            },
            onDismiss = { showPicker = false }
        )
    }
    TavernAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("NPC Ekle") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TavernOutlinedButton(onClick = { showPicker = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Hazır listeden seç (Goblin, Kurt…)")
                }
                template?.let {
                    Text(
                        "Zorluk ${it.cr} • Hız ${it.speedFeet} fit",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; if (it != template?.name) template = null },
                    label = { Text("NPC adı") },
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberField(hp, { hp = it }, "Can", Modifier.weight(1f))
                    NumberField(ac, { ac = it }, "AC", Modifier.weight(1f))
                }
                Text(
                    "Can ve AC isteğe bağlı. Can girersen tokenın üstünde yalnızca sana görünen bir can çubuğu çıkar.",
                    style = MaterialTheme.typography.bodySmall
                )
                // Kutucuğun 48dp dokunma alanı yüzünden içeride durmasın diye sola kaydırılır
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.offset(x = (-12).dp)) {
                    Checkbox(checked = hidden, onCheckedChange = { hidden = it })
                    Text("Gizli (oyunculara görünmez)")
                }
            }
        },
        confirmButton = {
            TavernButton(
                onClick = {
                    onAdd(name, hidden, hp.toIntOrNull()?.takeIf { it > 0 }, ac.toIntOrNull()?.takeIf { it > 0 }, template?.id)
                },
                enabled = name.isNotBlank()
            ) { Text("Ekle") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } }
    )
}

/** Hazır yaratık listesi (SRD 5.1, zorluk derecesine göre sıralı). */
@Composable
private fun TemplatePickerDialog(onPick: (NpcTemplate) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    TavernAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Hazır yaratıklar") },
        text = {
            LazyColumn(Modifier.heightIn(max = 420.dp), contentPadding = PaddingValues(bottom = 8.dp)) {
                items(NpcTemplates.all, key = { it.id }) { t ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPick(t) }
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Token görseli varsa küçük resmi, yoksa baş harfi
                        val img = remember(t.id) { NpcImages.load(context, t.id) }
                        if (img != null) {
                            Image(img, contentDescription = null, modifier = Modifier.size(44.dp))
                        } else {
                            Box(
                                Modifier.size(44.dp).background(MaterialTheme.colorScheme.surfaceVariant, CircleShape),
                                contentAlignment = Alignment.Center
                            ) { Text(t.name.take(1), color = MaterialTheme.colorScheme.primary) }
                        }
                        Column(Modifier.weight(1f)) {
                            Text(t.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Zorluk ${t.cr} • Hız ${t.speedFeet} fit",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Column(Modifier.width(56.dp), horizontalAlignment = Alignment.End) {
                            Text("Can ${t.hp}", style = MaterialTheme.typography.bodySmall)
                            Text("AC ${t.ac}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } }
    )
}

@Composable
private fun NumberField(value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.filter(Char::isDigit).take(3)) },
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = modifier
    )
}

/**
 * DM'in NPC kartı: can −/+ (savaşta hızlı), AC, gizli anahtarı, sil.
 * Can girilmemiş NPC'ye burada can/AC verilebilir.
 */
@Composable
private fun NpcCardDialog(
    token: Token,
    onHp: (delta: Int) -> Unit,
    onStats: (hp: Int?, ac: Int?) -> Unit,
    onHidden: (Boolean) -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit
) {
    var hpText by remember(token.hpMax) { mutableStateOf(token.hpMax?.toString().orEmpty()) }
    var acText by remember(token.ac) { mutableStateOf(token.ac?.toString().orEmpty()) }
    var editing by remember { mutableStateOf(token.hpMax == null) }
    TavernAlertDialog(
        onDismissRequest = onClose,
        title = { Text(token.name.ifBlank { "NPC" }) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                NpcTemplates.byId(token.templateId)?.let { t ->
                    Text("${t.name} • Zorluk ${t.cr} • Hız ${t.speedFeet} fit", style = MaterialTheme.typography.bodySmall)
                }
                val max = token.hpMax
                if (max != null && !editing) {
                    val cur = token.hpCurrent ?: max
                    Text(
                        "Can: $cur / $max" + (token.ac?.let { "   •   AC $it" } ?: ""),
                        style = MaterialTheme.typography.titleMedium
                    )
                    if (cur <= 0) Text("Yere serildi", color = MaterialTheme.colorScheme.error)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(-5, -1, 1, 5).forEach { d ->
                            TavernOutlinedButton(
                                onClick = { onHp(d) },
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier.weight(1f)
                            ) { Text(if (d > 0) "+$d" else "$d") }
                        }
                    }
                    TextButton(onClick = { editing = true }) { Text("Can / AC değiştir") }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumberField(hpText, { hpText = it }, "Maks. can", Modifier.weight(1f))
                        NumberField(acText, { acText = it }, "AC", Modifier.weight(1f))
                    }
                    TavernButton(onClick = {
                        onStats(hpText.toIntOrNull()?.takeIf { it > 0 }, acText.toIntOrNull()?.takeIf { it > 0 })
                        editing = false
                    }) { Text("Kaydet (can dolar)") }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = token.isHidden, onCheckedChange = onHidden)
                    Text("  Gizli (oyunculara görünmez)")
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Kapat") } },
        dismissButton = { TextButton(onClick = onDelete) { Text("Sil", color = MaterialTheme.colorScheme.error) } }
    )
}

/** "<Oyuncu> şu karoya girdi: ..." onay penceresi (yalnızca DM cihazında görünür). */
@Composable
private fun TriggerConfirmDialog(
    trigger: PendingTrigger,
    npcName: String?,
    onApply: () -> Unit,
    onDismiss: () -> Unit
) {
    val action = when (trigger.secret.triggerAction) {
        TriggerAction.REVEAL_NPC -> "Gizli NPC görünür olacak: ${npcName ?: trigger.secret.triggerPayload.orEmpty()}"
        TriggerAction.SHOW_MESSAGE -> "Oyunculara mesaj gösterilecek: ${trigger.secret.triggerPayload.orEmpty()}"
        else -> "Tanımlı eylem yok."
    }
    TavernAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tetikleyici") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("${trigger.playerName} şu karoya girdi: sütun ${trigger.x + 1}, satır ${trigger.y + 1}")
                if (trigger.secret.dmNote.isNotBlank()) Text("Not: ${trigger.secret.dmNote}")
                Text(action)
            }
        },
        confirmButton = { TavernButton(onClick = onApply) { Text("Uygula") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Yoksay") } }
    )
}
