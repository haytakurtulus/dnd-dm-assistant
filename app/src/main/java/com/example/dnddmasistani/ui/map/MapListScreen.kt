package com.example.dnddmasistani.ui.map

import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.Icons
import com.example.dnddmasistani.ui.common.EmptyState
import com.example.dnddmasistani.ui.common.TavernAlertDialog
import com.example.dnddmasistani.ui.common.tavernPanel
import com.example.dnddmasistani.ui.common.TavernButton
import com.example.dnddmasistani.ui.common.TavernOutlinedButton
import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.dnddmasistani.data.model.GameMap
import com.example.dnddmasistani.data.repository.LocalMapRepository
import com.example.dnddmasistani.data.repository.SampleAdventure
import com.example.dnddmasistani.data.repository.TutorialMaps
import com.example.dnddmasistani.ui.common.AppScaffold
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

// M2 Harita listesi

/** M2 — Harita listesinin durumu. Veriyi LocalMapRepository (Room) sağlar. */
class MapListViewModel(app: Application) : AndroidViewModel(app) {

    private val repository = LocalMapRepository(app)

    /** Kayıtlı haritalar; veritabanı değişince liste kendiliğinden yenilenir. */
    val maps: StateFlow<List<GameMap>> = repository.observeMaps()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Boş bir harita oluşturup kaydeder, id'sini [onCreated] ile döndürür. */
    fun createMap(title: String, width: Int, height: Int, onCreated: (String) -> Unit) {
        viewModelScope.launch {
            val id = repository.saveMap(GameMap(title = title.trim(), width = width, height = height))
            onCreated(id)
        }
    }

    fun copyMap(id: String) { viewModelScope.launch { repository.copyMap(id) } }

    fun deleteMap(id: String) { viewModelScope.launch { repository.deleteMap(id) } }

    /** Örnek Macera'nın iki haritasını kütüphaneye ekler (varsa ilk hâline döndürür). */
    fun addSampleAdventure() {
        viewModelScope.launch { SampleAdventure.maps().forEach { repository.saveMap(it) } }
    }

    /** İki eğitim haritasını kütüphaneye ekler (varsa ilk hâline döndürür). */
    fun addTutorialMaps() {
        viewModelScope.launch { TutorialMaps.maps().forEach { repository.saveMap(it) } }
    }
}

/** M2 — Harita listesi: oluştur, aç, kopyala, sil. */
@Composable
fun MapListScreen(
    onBack: () -> Unit,
    onOpenMap: (mapId: String) -> Unit,
    onImportImage: () -> Unit,
    viewModel: MapListViewModel = viewModel()
) {
    val maps by viewModel.maps.collectAsStateWithLifecycle()
    var showNewDialog by remember { mutableStateOf(false) }
    var mapToDelete by remember { mutableStateOf<GameMap?>(null) }

    AppScaffold(title = "Haritalarım", onBack = onBack) { modifier ->
        Column(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            TavernButton(onClick = { showNewDialog = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Yeni Harita")
            }
            TavernOutlinedButton(onClick = onImportImage, modifier = Modifier.fillMaxWidth()) {
                Text("Görselden Harita")
            }
            TavernOutlinedButton(onClick = viewModel::addSampleAdventure, modifier = Modifier.fillMaxWidth()) {
                Text("Örnek Macerayı Ekle (2 harita)")
            }
            TavernOutlinedButton(onClick = viewModel::addTutorialMaps, modifier = Modifier.fillMaxWidth()) {
                Text("Eğitim Haritalarını Ekle (2 harita)")
            }

            if (maps.isEmpty()) {
                EmptyState(
                    Icons.Filled.Place, "Henüz harita yok",
                    "\"Yeni Harita\" ile ilk haritanı çiz ya da örnek macerayı ekle."
                )
            }

            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(maps, key = { it.id }) { map ->
                    Column(Modifier.fillMaxWidth().tavernPanel()) {
                        Column(Modifier.padding(12.dp)) {
                            Text(map.title.ifBlank { "(İsimsiz)" }, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${map.width} x ${map.height} ızgara, " + if (map.imageId != null) "görselden" else "${map.tiles.size} karo",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                TextButton(onClick = { onOpenMap(map.id) }) { Text("Aç") }
                                TextButton(onClick = { viewModel.copyMap(map.id) }) { Text("Kopyala") }
                                TextButton(onClick = { mapToDelete = map }) { Text("Sil") }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewDialog) {
        NewMapDialog(
            onDismiss = { showNewDialog = false },
            onCreate = { title, w, h ->
                showNewDialog = false
                viewModel.createMap(title, w, h, onCreated = onOpenMap)
            }
        )
    }

    mapToDelete?.let { map ->
        TavernAlertDialog(
            onDismissRequest = { mapToDelete = null },
            title = { Text("Harita silinsin mi?") },
            text = { Text("\"${map.title}\" haritası kalıcı olarak silinecek.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteMap(map.id)
                    mapToDelete = null
                }) { Text("Sil") }
            },
            dismissButton = { TextButton(onClick = { mapToDelete = null }) { Text("Vazgeç") } }
        )
    }
}

/** Yeni harita için başlık + genişlik/yükseklik (MIN_SIZE..MAX_SIZE) seçtiren pencere. */
@Composable
private fun NewMapDialog(onDismiss: () -> Unit, onCreate: (title: String, width: Int, height: Int) -> Unit) {
    var title by remember { mutableStateOf("") }
    var width by remember { mutableFloatStateOf(GameMap.MIN_SIZE.toFloat()) }
    var height by remember { mutableFloatStateOf(GameMap.MIN_SIZE.toFloat()) }
    val range = GameMap.MIN_SIZE.toFloat()..GameMap.MAX_SIZE.toFloat()
    val steps = GameMap.MAX_SIZE - GameMap.MIN_SIZE - 1

    TavernAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Yeni Harita") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(40) },
                    label = { Text("Harita adı") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Genişlik: ${width.roundToInt()}")
                Slider(value = width, onValueChange = { width = it }, valueRange = range, steps = steps)
                Text("Yükseklik: ${height.roundToInt()}")
                Slider(value = height, onValueChange = { height = it }, valueRange = range, steps = steps)
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onCreate(title.ifBlank { "Yeni Harita" }, width.roundToInt(), height.roundToInt()) }
            ) { Text("Oluştur") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } }
    )
}
