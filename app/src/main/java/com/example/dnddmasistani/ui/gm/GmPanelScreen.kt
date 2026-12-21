package com.example.dnddmasistani.ui.gm

import com.example.dnddmasistani.ui.common.tavernPanel
import com.example.dnddmasistani.ui.common.TavernButton
import com.example.dnddmasistani.ui.common.TavernOutlinedButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.dnddmasistani.data.model.TokenType
import com.example.dnddmasistani.data.model.TriggerAction
import com.example.dnddmasistani.data.model.TriggerType
import com.example.dnddmasistani.ui.board.BoardCanvas
import com.example.dnddmasistani.ui.common.AppScaffold

/**
 * M6 — DM gizli paneli.
 * Üstte masa ızgarası (BoardCanvas yeniden kullanılır): bir hücreye dokun -> altta o hücrenin
 * gizli notu ve ON_ENTER tetikleyicisi düzenlenir. En altta gizli NPC listesi var.
 * Tetikleyicilerin DEĞERLENDİRİLMESİ burada değil, DM masadayken [TriggerWatcher] içinde yapılır.
 */
@Composable
fun GmPanelScreen(lobbyCode: String, onBack: () -> Unit) {
    val vm: GmPanelViewModel = viewModel(key = "gm_$lobbyCode")
    LaunchedEffect(lobbyCode) { vm.start(lobbyCode) }
    val state by vm.state.collectAsStateWithLifecycle()

    AppScaffold(title = "DM Gizli Paneli", onBack = onBack) { modifier ->
        Column(modifier = modifier.fillMaxSize()) {
            val map = state.map
            when {
                state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                !state.isDm -> Text("Bu panel yalnızca lobinin DM'i içindir.", Modifier.padding(24.dp))
                map == null -> Text(
                    "Önce lobiye bir harita yükleyin.",
                    Modifier.padding(24.dp)
                )
                else -> {
                    // ---------- Harita (hücre seçimi) ----------
                    Box(Modifier.fillMaxWidth().height(280.dp)) {
                        BoardCanvas(
                            map = map,
                            isDm = true,
                            myUid = null,
                            canDragTokens = false,
                            selectedCell = state.selected,
                            markedCells = state.secrets.keys,
                            onCellTap = vm::selectCell
                        )
                    }
                    HorizontalDivider()

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        state.message?.let { msg ->
                            Column(Modifier.fillMaxWidth().tavernPanel()) {
                                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(msg, Modifier.weight(1f))
                                    TextButton(onClick = vm::dismissMessage) { Text("Tamam") }
                                }
                            }
                        }

                        // ---------- Seçili hücrenin gizli notu ve tetikleyicisi ----------
                        val draft = state.draft
                        val sel = state.selected
                        if (draft == null || sel == null) {
                            Text("Düzenlemek için haritada bir hücreye dokunun. Sarı noktalı hücrelerde gizli not var.")
                        } else {
                            Text(
                                "Hücre: sütun ${sel.first + 1}, satır ${sel.second + 1}",
                                style = MaterialTheme.typography.titleMedium
                            )
                            OutlinedTextField(
                                value = draft.dmNote,
                                onValueChange = vm::onNoteChange,
                                label = { Text("DM planı / gizli not") },
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 2
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Switch(
                                    checked = draft.triggerType == TriggerType.ON_ENTER,
                                    onCheckedChange = vm::onTriggerEnabled
                                )
                                Text("  Oyuncu bu hücreye girince tetikle")
                            }

                            if (draft.triggerType == TriggerType.ON_ENTER) {
                                ActionPicker(
                                    action = draft.triggerAction,
                                    onChange = vm::onActionChange
                                )
                                if (draft.triggerAction == TriggerAction.REVEAL_NPC) {
                                    Text("Görünür olacak NPC:")
                                    val npcs = state.map?.tokens.orEmpty().filter { it.value.type == TokenType.NPC }
                                    if (npcs.isEmpty()) Text("Haritada NPC yok. Masadan 'NPC Ekle' ile ekleyin.")
                                    npcs.forEach { (id, token) ->
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            RadioButton(
                                                selected = draft.triggerPayload == id,
                                                onClick = { vm.onPayloadChange(id) }
                                            )
                                            Text(token.name + if (token.isHidden) " (gizli)" else "")
                                        }
                                    }
                                } else {
                                    OutlinedTextField(
                                        value = draft.triggerPayload.orEmpty(),
                                        onValueChange = vm::onPayloadChange,
                                        label = { Text("Oyunculara gösterilecek mesaj") },
                                        modifier = Modifier.fillMaxWidth(),
                                        minLines = 2
                                    )
                                }
                                Text(
                                    if (draft.isTriggered) "Durum: tetiklendi" else "Durum: henüz tetiklenmedi",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TavernButton(onClick = vm::save) { Text("Kaydet") }
                                if (draft.triggerType != null && draft.isTriggered) {
                                    TavernOutlinedButton(onClick = vm::resetTrigger) { Text("Tetikleyiciyi Sıfırla") }
                                }
                            }
                        }

                        HorizontalDivider()

                        // ---------- Gizli NPC listesi ----------
                        Text("Gizli NPC'ler", style = MaterialTheme.typography.titleMedium)
                        val hidden = map.tokens.filter { it.value.type == TokenType.NPC && it.value.isHidden }
                        if (hidden.isEmpty()) Text("Gizli NPC yok.")
                        hidden.forEach { (id, token) ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(token.name, Modifier.weight(1f))
                                TavernButton(onClick = { vm.revealNpc(id) }) { Text("Görünür yap") }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionPicker(action: String?, onChange: (String) -> Unit) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = action == TriggerAction.REVEAL_NPC, onClick = { onChange(TriggerAction.REVEAL_NPC) })
            Text("Gizli NPC'yi görünür yap")
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = action == TriggerAction.SHOW_MESSAGE, onClick = { onChange(TriggerAction.SHOW_MESSAGE) })
            Text("Oyunculara mesaj göster")
        }
    }
}
