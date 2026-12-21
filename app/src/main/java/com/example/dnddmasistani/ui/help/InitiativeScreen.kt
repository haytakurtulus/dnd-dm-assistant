package com.example.dnddmasistani.ui.help

import com.example.dnddmasistani.ui.common.TavernAlertDialog
import com.example.dnddmasistani.ui.common.TavernButton
import com.example.dnddmasistani.ui.common.TavernOutlinedButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.dnddmasistani.ui.common.AppScaffold

/** M9 — Basit inisiyatif sıra listesi. DM düzenler, oyuncu canlı ve salt okunur görür. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InitiativeScreen(lobbyCode: String, onBack: () -> Unit) {
    val vm: InitiativeViewModel = viewModel(
        key = "initiative_$lobbyCode",
        factory = viewModelFactory { initializer { InitiativeViewModel(lobbyCode) } }
    )
    val state by vm.state.collectAsStateWithLifecycle()

    AppScaffold(title = "İnisiyatif Sırası", onBack = onBack) { modifier ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

            if (state.loading) {
                CircularProgressIndicator()
                return@Column
            }

            if (!state.isDm && state.combatActive) {
                Text("Savaş sürüyor: yalnızca sıran geldiğinde hareket edebilirsin.", style = MaterialTheme.typography.bodyMedium)
            }

            if (state.order.isEmpty()) {
                Text(
                    if (state.isDm) "Liste boş. Aşağıdan satır ekle." else "DM henüz sıra oluşturmadı.",
                    style = MaterialTheme.typography.bodyLarge
                )
            }

            // Sıra listesi: sırası gelen satır vurgulanır
            state.order.forEachIndexed { index, entry ->
                val isCurrent = index == state.currentTurn
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isCurrent) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(start = 16.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "${entry.value}",
                            style = MaterialTheme.typography.headlineSmall,
                            modifier = Modifier.padding(end = 16.dp)
                        )
                        Column(Modifier.weight(1f)) {
                            Text(
                                entry.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal
                            )
                            if (isCurrent) Text("Sırası geldi", style = MaterialTheme.typography.bodySmall)
                        }
                        if (state.isDm) {
                            TextButton(onClick = { vm.removeEntry(index) }) { Text("Sil") }
                        }
                    }
                }
            }

            // ---- Yalnızca DM ----
            if (state.isDm) {
                var confirmRoll by remember { mutableStateOf(false) }
                TavernButton(
                    onClick = { if (state.order.isEmpty()) vm.rollAll() else confirmRoll = true },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Herkes İçin İnisiyatif At") }
                Text(
                    "Karakterler: d20 + Çeviklik değiştiricisi. Haritadaki görünür NPC'ler: d20.",
                    style = MaterialTheme.typography.bodySmall
                )
                if (confirmRoll) {
                    TavernAlertDialog(
                        onDismissRequest = { confirmRoll = false },
                        title = { Text("Yeni inisiyatif") },
                        text = { Text("Mevcut sıra silinip herkes için yeniden atılacak. Devam edilsin mi?") },
                        confirmButton = {
                            TavernButton(onClick = { confirmRoll = false; vm.rollAll() }) { Text("At") }
                        },
                        dismissButton = { TextButton(onClick = { confirmRoll = false }) { Text("Vazgeç") } }
                    )
                }
                // R1: savaş modu anahtarı
                if (state.combatActive) {
                    Text(
                        "Savaş sürüyor: oyuncular yalnızca kendi sıralarında, hızları kadar hareket edebilir.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    TavernOutlinedButton(onClick = vm::toggleCombat, modifier = Modifier.fillMaxWidth()) {
                        Text("Savaşı Bitir")
                    }
                } else if (state.order.isNotEmpty()) {
                    TavernButton(onClick = vm::toggleCombat, modifier = Modifier.fillMaxWidth()) {
                        Text("Savaşı Başlat")
                    }
                }
                if (state.order.isNotEmpty()) {
                    TavernButton(
                        onClick = vm::nextTurn,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                    ) { Text("Sonraki Tur") }
                    TavernOutlinedButton(onClick = vm::clearAll, modifier = Modifier.fillMaxWidth()) {
                        Text("Listeyi Temizle")
                    }
                }

                Text("Satır Ekle", style = MaterialTheme.typography.titleMedium)

                if (state.characters.isNotEmpty()) {
                    Text("Karakterlerden hızlı ekle:", style = MaterialTheme.typography.bodySmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.characters.forEach { c ->
                            AssistChip(onClick = { vm.pickCharacter(c) }, label = { Text(c.name) })
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = state.nameInput,
                        onValueChange = vm::onNameChange,
                        label = { Text("İsim") },
                        singleLine = true,
                        modifier = Modifier.weight(2f)
                    )
                    OutlinedTextField(
                        value = state.valueInput,
                        onValueChange = vm::onValueChange,
                        label = { Text("Değer") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                TavernButton(onClick = vm::addEntry, modifier = Modifier.fillMaxWidth()) { Text("Ekle") }
            }
        }
    }
}
