package com.example.dnddmasistani.ui.tiles

import com.example.dnddmasistani.ui.common.TavernAlertDialog
import com.example.dnddmasistani.ui.common.TavernButton
import android.app.Application
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.dnddmasistani.data.local.AppDatabase
import com.example.dnddmasistani.data.tiles.TileImages
import com.example.dnddmasistani.ui.common.AppScaffold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// M1 Karo Kütüphanesi; M3 için bkz. TileImportScreen.kt

/** M1 — ekranın durumunu tutar: karo türleri ve varyantları. */
class TileLibraryViewModel(app: Application) : AndroidViewModel(app) {

    /** Hazır + özel karolar (TileCatalog birleştirir). */
    val categories: StateFlow<List<TileCategory>> = TileCatalog.observe(app)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Özel karoyu hem veritabanından hem dosyadan siler. */
    fun deleteCustomTile(assetId: String) {
        val id = TileImages.customId(assetId)
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                AppDatabase.get(getApplication()).customTileDao().deleteById(id)
                TileImages.customTileFile(getApplication(), id).delete()
            }
        }
    }
}

/** M1 — Karo Kütüphanesi: tür başlığı + altında o türün varyant ızgarası. */
@Composable
fun TileLibraryScreen(
    onBack: () -> Unit,
    onImportTile: () -> Unit,
    viewModel: TileLibraryViewModel = viewModel()
) {
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    // Silme onayı için seçilen özel karo
    var tileToDelete by remember { mutableStateOf<TileVariant?>(null) }

    AppScaffold(title = "Karo Kütüphanesi", onBack = onBack) { modifier ->
        Column(modifier.fillMaxSize()) {
            TavernButton(
                onClick = onImportTile,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
            ) { Text("Özel Karo İçe Aktar") }

            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 88.dp),
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                categories.forEach { category ->
                    // Başlık tüm satırı kaplasın diye span kullanılır
                    item(key = "baslik_${category.id}", span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            text = "${category.label} (${category.variants.size})",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                    items(category.variants, key = { it.assetId }) { variant ->
                        val isCustom = category.id == TileCatalog.CUSTOM_CATEGORY_ID
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = if (isCustom) Modifier.clickable { tileToDelete = variant } else Modifier
                        ) {
                            TileThumb(
                                tileAssetId = variant.assetId,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                                    .border(1.dp, MaterialTheme.colorScheme.outline)
                            )
                            Text(
                                variant.label,
                                style = MaterialTheme.typography.labelSmall,
                                textAlign = TextAlign.Center,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }

    tileToDelete?.let { tile ->
        TavernAlertDialog(
            onDismissRequest = { tileToDelete = null },
            title = { Text("Özel karo silinsin mi?") },
            text = { Text("\"${tile.label}\" karosu cihazdan silinecek. Haritalarda kullanılıyorsa gri kare görünür.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteCustomTile(tile.assetId)
                    tileToDelete = null
                }) { Text("Sil") }
            },
            dismissButton = { TextButton(onClick = { tileToDelete = null }) { Text("Vazgeç") } }
        )
    }
}
