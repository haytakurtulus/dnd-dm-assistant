package com.example.dnddmasistani.ui.dice

import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.Icons
import com.example.dnddmasistani.ui.common.EmptyState
import com.example.dnddmasistani.ui.common.TavernButton
import com.example.dnddmasistani.ui.common.TavernOutlinedButton
import android.app.Application
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.example.dnddmasistani.ui.theme.GoldBright
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.dnddmasistani.data.model.DiceRequestStatus
import com.example.dnddmasistani.data.model.DiceType
import com.example.dnddmasistani.data.model.StatKeys
import com.example.dnddmasistani.data.repository.formatSeconds
import com.example.dnddmasistani.data.repository.remainingSeconds
import com.example.dnddmasistani.ui.common.AppScaffold

// HATIRLATMA: DiceRequest.hiddenDc oyuncu arayüzünde ASLA gösterilmez.
// Bu dosyada hiddenDc yalnızca DM sekmesinde (isDm == true) kullanılır.

/** M8 — Sanal zar, sallayarak zar atma, elle sonuç girme, DM zar istekleri. */
@Composable
fun DiceScreen(lobbyCode: String, onBack: () -> Unit) {
    val vm: DiceViewModel = viewModel(
        key = "dice_$lobbyCode",
        factory = viewModelFactory {
            initializer { DiceViewModel(this[APPLICATION_KEY] as Application, lobbyCode) }
        }
    )
    val state by vm.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }

    // Sallama: yalnızca zar atma ekranı açıkken dinlenir.
    val shakeActive = !state.loading && !(state.isDm && tab == 1)
    ShakeEffect(enabled = shakeActive) { vm.roll(DiceSource.SHAKE) }

    AppScaffold(title = "Zarlar", onBack = onBack) { modifier ->
        Column(modifier = modifier.fillMaxSize()) {
            if (state.isDm) {
                PrimaryTabRow(selectedTabIndex = tab) {
                    Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Zar At") })
                    Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Zar İstekleri") })
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                state.info?.let {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                        Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(it, modifier = Modifier.weight(1f))
                            TextButton(onClick = vm::clearInfo) { Text("Tamam") }
                        }
                    }
                }

                when {
                    state.loading -> CircularProgressIndicator()
                    state.isDm && tab == 1 -> DmRequestsTab(state, vm)
                    else -> {
                        if (!state.isDm) PlayerRequestBanner(state, vm)
                        RollPanel(state, vm)
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Oyuncu: bekleyen zar isteği kartı
// ---------------------------------------------------------------------------

@Composable
private fun PlayerRequestBanner(state: DiceUiState, vm: DiceViewModel) {
    val req = state.activeRequest ?: return
    val left = req.remainingSeconds(state.nowMs)
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("DM senden zar istiyor!", style = MaterialTheme.typography.titleMedium)
            Text(req.reason, style = MaterialTheme.typography.bodyLarge)
            Text("Zar: ${req.diceType}")
            if (left != null) Text("Kalan süre: ${formatSeconds(left)}", style = MaterialTheme.typography.titleLarge)
            Text("Aşağıdan at, salla ya da fiziksel zarının sonucunu gir. Sonuç DM'e otomatik gider.")
            TextButton(onClick = vm::skipActiveRequest) { Text("Şimdilik atla") }
        }
    }
}

// ---------------------------------------------------------------------------
// Zar atma paneli (DM ve oyuncu ortak)
// ---------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RollPanel(state: DiceUiState, vm: DiceViewModel) {
    val locked = state.activeRequest != null // istek varsa zar tipi isteğe göre sabit
    val dice = state.effectiveDice

    // Zar tipi seçimi
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        DiceType.all.forEach { type ->
            FilterChip(
                selected = type == dice,
                onClick = { vm.selectDice(type) },
                enabled = !locked,
                label = { Text(type) }
            )
        }
    }

    // Zar sayısı (bonus elle girilmez; her şey karakter kâğıdından gelir)
    Stepper(
        label = "Zar sayısı",
        value = "${state.effectiveCount}",
        enabled = !locked,
        onMinus = { vm.changeCount(-1) },
        onPlus = { vm.changeCount(1) },
        modifier = Modifier.fillMaxWidth()
    )

    // Avantaj / dezavantaj (yalnızca tek d20)
    if (dice == DiceType.D20 && state.effectiveCount == 1) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            FilterChip(
                selected = state.rollMode == RollMode.ADVANTAGE,
                onClick = { vm.selectMode(RollMode.ADVANTAGE) },
                label = { Text("Avantaj") }
            )
            FilterChip(
                selected = state.rollMode == RollMode.DISADVANTAGE,
                onClick = { vm.selectMode(RollMode.DISADVANTAGE) },
                label = { Text("Dezavantaj") }
            )
            Text("2 zar: yüksek / düşük alınır", style = MaterialTheme.typography.bodySmall)
        }
    }

    // DM: kimin yetenek puanı kullanılacak?
    if (state.isDm && state.characters.isNotEmpty()) {
        Text("Kimin için?", style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            state.characters.forEach { c ->
                FilterChip(
                    selected = c.id == state.characterId,
                    onClick = { vm.selectCharacter(c.id) },
                    label = { Text(c.name.ifBlank { "Karakter" }) }
                )
            }
        }
    }

    // Yetenek seçimi: seçilen yeteneğin değiştiricisi sonuca eklenir
    val character = state.character
    Text("Yetenek (isteğe bağlı)", style = MaterialTheme.typography.titleSmall)
    if (character == null) {
        Text(
            if (state.isDm) "Yetenek eklemek için yukarıdan bir karakter seç."
            else "Yetenek eklemek için önce sana bir karakter atanmalı.",
            style = MaterialTheme.typography.bodySmall
        )
    } else {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatKeys.all.forEach { key ->
                val mod = abilityModifier(character.stats[key] ?: 10)
                FilterChip(
                    selected = state.statKey == key,
                    onClick = { vm.selectStat(key) },
                    label = { Text("${StatKeys.turkishNames[key] ?: key} ${signed(mod)}") }
                )
            }
        }
        // Yetkinlik: değeri seviyeden hesaplanır, kullanıcı yalnızca açar/kapatır
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FilterChip(
                selected = state.proficient,
                onClick = vm::toggleProficient,
                label = { Text("Yetkin ${signed(proficiencyBonus(character.level))}") }
            )
            Text(
                "Karakter bu işte eğitimliyse aç (seviye ${character.level})",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f)
            )
        }
    }

    // Büyük sonuç kutusu + kısa animasyon (atılırken küçülüp büyür)
    val scale by animateFloatAsState(if (state.rolling) 0.85f else 1f, label = "diceScale")
    // Doğal 20 / doğal 1: kutu altın parlar ya da kırmızı sarsılır, telefon titrer.
    val last = state.lastBreakdown?.takeIf { !state.rolling }
    val nat20 = last?.isNat20 == true
    val nat1 = last?.isNat1 == true
    val context = LocalContext.current
    val pulse = remember { Animatable(1f) }
    val shake = remember { Animatable(0f) }
    LaunchedEffect(last) {
        if (last == null) return@LaunchedEffect
        if (last.isNat20) {
            vibrateCritical(context, success = true)
            pulse.snapTo(1f)
            pulse.animateTo(1.12f, tween(140))
            pulse.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = 300f))
        } else if (last.isNat1) {
            vibrateCritical(context, success = false)
            for (x in listOf(-18f, 16f, -12f, 9f, -5f, 0f)) shake.animateTo(x, tween(45))
        }
    }
    val boxColor = when {
        nat20 -> Color(0xFF4A3412)
        nat1 -> Color(0xFF4E1E22)
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val borderColor = when {
        nat20 -> GoldBright
        nat1 -> Color(0xFFD57B78)
        else -> Color.Transparent
    }
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = boxColor,
        border = BorderStroke(if (nat20 || nat1) 2.dp else 0.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .height(180.dp)
            .graphicsLayer {
                scaleX = scale * pulse.value
                scaleY = scale * pulse.value
                translationX = shake.value * density
            }
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (nat20 || nat1) {
                Text(
                    if (nat20) "KRİTİK BAŞARI · DOĞAL 20" else "KRİTİK BAŞARISIZLIK · DOĞAL 1",
                    style = MaterialTheme.typography.labelLarge,
                    color = borderColor,
                    textAlign = TextAlign.Center
                )
            }
            Text(
                text = state.displayValue?.toString() ?: "?",
                fontSize = 96.sp,
                style = MaterialTheme.typography.displayLarge,
                color = if (nat20) GoldBright else LocalContentColor.current,
                textAlign = TextAlign.Center
            )
            val detail = state.lastBreakdown?.takeIf { !state.rolling }?.detail
            if (detail != null && detail != state.displayValue?.toString()) {
                Text(
                    detail,
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }
        }
    }

    val notation = RollBreakdown(
        state.effectiveCount, dice, emptyList(), statMod = state.statMod, profBonus = state.profBonus,
        mode = state.effectiveMode
    ).notation
    TavernButton(
        onClick = { vm.roll(DiceSource.VIRTUAL) },
        enabled = !state.rolling,
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
    ) {
        Text("$notation At", style = MaterialTheme.typography.titleMedium)
    }
    Text(
        "Telefonu sallayarak da zar atabilirsin.",
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier.fillMaxWidth(),
        textAlign = TextAlign.Center
    )

    // Fiziksel zar: sonucu elle gir
    var manual by rememberSaveable { mutableStateOf("") }
    Text("Fiziksel zar sonucu", style = MaterialTheme.typography.titleMedium)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
        OutlinedTextField(
            value = manual,
            onValueChange = { manual = it.filter(Char::isDigit) },
            label = { Text(if (state.effectiveCount == 1) "$dice sonucu" else "${state.effectiveCount}$dice toplamı") },
            isError = state.manualError != null,
            supportingText = { state.manualError?.let { Text(it) } },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f)
        )
        TavernOutlinedButton(
            onClick = { if (vm.submitManual(manual)) manual = "" },
            modifier = Modifier
                .padding(top = 8.dp)
                .height(56.dp)
        ) { Text("Kaydet") }
    }

    // Geçmiş (Room'dan)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Geçmiş", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        if (state.history.isNotEmpty()) TextButton(onClick = vm::clearHistory) { Text("Temizle") }
    }
    if (state.history.isEmpty()) {
        EmptyState(Icons.Filled.Star, "Henüz zar atılmadı", "Düğmeye bas ya da telefonu salla.")
    } else {
        state.history.take(15).forEach { roll ->
            val sourceText = when (roll.source) {
                DiceSource.SHAKE -> "sallama"
                DiceSource.MANUAL -> "elle"
                else -> "sanal"
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column(Modifier.weight(1f)) {
                    Text("${roll.diceType}  →  ${roll.result}")
                    if (roll.detail.isNotBlank() && roll.detail != roll.result.toString()) {
                        Text(roll.detail, style = MaterialTheme.typography.bodySmall)
                    }
                }
                Text(sourceText, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/** Küçük artı/eksi seçici (zar sayısı). */
@Composable
private fun Stepper(
    label: String,
    value: String,
    enabled: Boolean,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Row(verticalAlignment = Alignment.CenterVertically) {
            TavernOutlinedButton(onClick = onMinus, enabled = enabled, modifier = Modifier.size(44.dp),
                contentPadding = PaddingValues(0.dp)) { Text("−", fontSize = 20.sp) }
            Text(
                value,
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(52.dp)
            )
            TavernOutlinedButton(onClick = onPlus, enabled = enabled, modifier = Modifier.size(44.dp),
                contentPadding = PaddingValues(0.dp)) { Text("+", fontSize = 20.sp) }
        }
    }
}

// ---------------------------------------------------------------------------
// DM: zar isteği gönder + gönderilenleri izle
// ---------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DmRequestsTab(state: DiceUiState, vm: DiceViewModel) {
    var playerId by rememberSaveable { mutableStateOf<String?>(null) }
    var dice by rememberSaveable { mutableStateOf(DiceType.D20) }
    var reason by rememberSaveable { mutableStateOf("") }
    var dc by rememberSaveable { mutableStateOf("") }
    var timeout by rememberSaveable { mutableStateOf("") }
    var formError by rememberSaveable { mutableStateOf<String?>(null) }
    val number = KeyboardOptions(keyboardType = KeyboardType.Number)

    Text("Oyuncudan zar iste", style = MaterialTheme.typography.titleMedium)

    if (state.players.isEmpty()) {
        Text("Lobide henüz oyuncu yok.")
    } else {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            state.players.forEach { p ->
                FilterChip(
                    selected = playerId == p.id,
                    onClick = { playerId = p.id },
                    label = { Text(p.displayName.ifBlank { "Oyuncu" }) }
                )
            }
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        DiceType.all.forEach { type ->
            FilterChip(selected = type == dice, onClick = { dice = type }, label = { Text(type) })
        }
    }
    OutlinedTextField(
        value = reason,
        onValueChange = { reason = it },
        label = { Text("Açıklama (örn. Algı kontrolü)") },
        modifier = Modifier.fillMaxWidth()
    )
    // Zorluk rehberi (5e): DC'yi kafadan uydurmak yerine bir çipe dokun
    Text("Zorluk", style = MaterialTheme.typography.titleSmall)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("Çok kolay" to 5, "Kolay" to 10, "Orta" to 15, "Zor" to 20, "Çok zor" to 25).forEach { (label, value) ->
            FilterChip(
                selected = dc == value.toString(),
                onClick = { dc = if (dc == value.toString()) "" else value.toString() },
                label = { Text("$label $value") }
            )
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = dc,
            onValueChange = { dc = it.filter(Char::isDigit) },
            label = { Text("Gizli DC (isteğe bağlı)") },
            supportingText = { Text("Oyuncu görmez") },
            keyboardOptions = number,
            singleLine = true,
            modifier = Modifier.weight(1f)
        )
        OutlinedTextField(
            value = timeout,
            onValueChange = { timeout = it.filter(Char::isDigit) },
            label = { Text("Süre (sn, isteğe bağlı)") },
            supportingText = { Text("Boşsa süresiz") },
            keyboardOptions = number,
            singleLine = true,
            modifier = Modifier.weight(1f)
        )
    }
    formError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    TavernButton(
        onClick = {
            val error = vm.sendRequest(playerId, dice, reason, dc, timeout)
            formError = error
            if (error == null) {
                reason = ""; dc = ""; timeout = ""
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
    ) { Text("İsteği Gönder") }

    Text("Gönderilen istekler", style = MaterialTheme.typography.titleMedium)
    if (state.requests.isEmpty()) {
        EmptyState(Icons.Filled.Send, "Henüz istek gönderilmedi", "Bir oyuncu ve zar seç; sonuç burada görünür.")
    }
    state.requests.forEach { req ->
        val playerName = state.players.firstOrNull { it.id == req.targetPlayerId }?.displayName
            ?.ifBlank { null } ?: "Oyuncu"
        val success = req.status == DiceRequestStatus.COMPLETED &&
            req.hiddenDc != null && (req.resultValue ?: 0) >= req.hiddenDc!!
        val failure = req.status == DiceRequestStatus.COMPLETED &&
            req.hiddenDc != null && !success
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = when {
                    success -> MaterialTheme.colorScheme.primaryContainer
                    failure -> MaterialTheme.colorScheme.errorContainer
                    else -> MaterialTheme.colorScheme.surfaceVariant
                }
            )
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("$playerName • ${req.diceType}", style = MaterialTheme.typography.titleSmall)
                Text(req.reason)
                // DM'e DC gösterilebilir; oyuncu arayüzünde bu satır hiç çizilmez.
                Text(describeRequest(req, state.nowMs), style = MaterialTheme.typography.bodyMedium)
                req.resultDetail?.takeIf { req.status == DiceRequestStatus.COMPLETED }?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
    Box(Modifier.size(8.dp))
}
