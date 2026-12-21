package com.example.dnddmasistani.ui.map

import com.example.dnddmasistani.ui.common.TavernButton
import com.example.dnddmasistani.ui.common.TavernOutlinedButton
import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.dnddmasistani.data.model.GameMap
import com.example.dnddmasistani.data.model.ImageMap
import com.example.dnddmasistani.data.model.TileCell
import com.example.dnddmasistani.data.model.cellKey
import com.example.dnddmasistani.data.repository.LocalMapRepository
import com.example.dnddmasistani.data.tiles.MapImages
import com.example.dnddmasistani.ui.common.AppScaffold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt

// M2 Görselden harita

/** Izgaranın görsel üzerindeki yeri; [originX], [originY] ve [cell] görselin kendi pikselidir. */
data class MapImageImportState(
    val bitmap: Bitmap? = null,
    val title: String = "",
    val cols: Int = 20,
    val rows: Int = 20,
    val originX: Float = 0f,
    val originY: Float = 0f,
    val cell: Float = 1f,
    val busy: Boolean = false,
    val error: String? = null
)

class MapImageImportViewModel(app: Application) : AndroidViewModel(app) {

    private val repository = LocalMapRepository(app)
    private val _state = MutableStateFlow(MapImageImportState())
    val state: StateFlow<MapImageImportState> = _state

    fun loadFromUri(uri: Uri) {
        _state.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            val bmp = withContext(Dispatchers.IO) { MapImages.decodeUri(getApplication(), uri, 3200) }
            _state.update {
                if (bmp == null) it.copy(busy = false, error = "Görsel okunamadı.")
                else fit(it.copy(bitmap = bmp, busy = false), it.cols)
            }
        }
    }

    /** Görseli enine [cols] kareye böler; satır sayısı görselin oranından çıkar. */
    private fun fit(s: MapImageImportState, cols: Int): MapImageImportState {
        val bmp = s.bitmap ?: return s
        val cell = bmp.width.toFloat() / cols
        val rows = ceil(bmp.height / cell - 0.1f).toInt().coerceIn(GameMap.MIN_SIZE, GameMap.MAX_SIZE)
        return s.copy(cols = cols, rows = rows, cell = cell, originX = 0f, originY = 0f)
    }

    fun setCols(cols: Int) = _state.update { if (cols == it.cols) it else fit(it, cols) }

    fun setRows(rows: Int) = _state.update { it.copy(rows = rows) }

    fun refit() = _state.update { fit(it, it.cols) }

    fun setTitle(title: String) = _state.update { it.copy(title = title.take(40)) }

    /** Görseli ızgaranın altında kaydırır (dx, dy görsel pikseli). */
    fun move(dx: Float, dy: Float) = _state.update { clamp(it.copy(originX = it.originX - dx, originY = it.originY - dy)) }

    /** Görseli büyütür (factor > 1) ya da küçültür; ızgaranın ortası sabit kalır. */
    fun zoom(factor: Float) = _state.update { s ->
        val bmp = s.bitmap ?: return@update s
        val minCell = maxOf(4f, bmp.width / 80f)
        val cell = (s.cell / factor).coerceIn(minCell, maxOf(minCell, maxOf(bmp.width, bmp.height) / 8f))
        val shrink = s.cell - cell
        clamp(s.copy(cell = cell, originX = s.originX + shrink * s.cols / 2f, originY = s.originY + shrink * s.rows / 2f))
    }

    /** Izgaranın ortası hep görselin üstünde kalsın. */
    private fun clamp(s: MapImageImportState): MapImageImportState {
        val bmp = s.bitmap ?: return s
        val halfW = s.cell * s.cols / 2f
        val halfH = s.cell * s.rows / 2f
        return s.copy(
            originX = s.originX.coerceIn(-halfW, bmp.width - halfW),
            originY = s.originY.coerceIn(-halfH, bmp.height - halfH)
        )
    }

    /** Izgara altındaki alanı kesip kaydeder; bütün kareler yürünebilir zemin olarak başlar. */
    fun save(onDone: (mapId: String) -> Unit) {
        val s = _state.value
        val bmp = s.bitmap ?: return
        if (s.busy) return
        _state.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            try {
                val imageId = UUID.randomUUID().toString()
                withContext(Dispatchers.IO) {
                    val cropped = MapImages.crop(bmp, s.originX, s.originY, s.cell, s.cols, s.rows)
                    MapImages.save(getApplication(), imageId, MapImages.compress(cropped))
                }
                val tiles = buildMap {
                    for (y in 0 until s.rows) for (x in 0 until s.cols) put(cellKey(x, y), TileCell(ImageMap.FLOOR))
                }
                val mapId = repository.saveMap(
                    GameMap(
                        title = s.title.trim().ifBlank { "Görsel Harita" },
                        width = s.cols, height = s.rows, tiles = tiles, imageId = imageId
                    )
                )
                onDone(mapId)
            } catch (e: Exception) {
                _state.update { it.copy(busy = false, error = "Harita kaydedilemedi: ${e.message}") }
            }
        }
    }
}

/** M2 — Hazır bir harita görselinden harita: görsel seç, ızgarayı oturt, devamında editörde duvarları boya. */
@Composable
fun MapImageImportScreen(
    onBack: () -> Unit,
    onCreated: (mapId: String) -> Unit,
    viewModel: MapImageImportViewModel = viewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.loadFromUri(uri)
    }
    val pick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }

    AppScaffold(title = "Görselden Harita", onBack = onBack) { modifier ->
        Column(modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (state.bitmap == null) {
                Text("Kuşbakışı bir harita görseli seç. Üstüne ızgara gelir; sonraki adımda duvarları işaretlersin.")
                TavernButton(onClick = { pick() }, enabled = !state.busy, modifier = Modifier.fillMaxWidth()) {
                    Text(if (state.busy) "Yükleniyor..." else "Galeriden Seç")
                }
            } else {
                Text(
                    "Görseli sürükle, iki parmakla büyüt/küçült; kareler ızgaraya otursun. Çerçevenin dışı kesilir.",
                    style = MaterialTheme.typography.bodySmall
                )
                GridAlignView(state, viewModel::move, viewModel::zoom, Modifier.weight(1f).fillMaxWidth())

                val range = GameMap.MIN_SIZE.toFloat()..GameMap.MAX_SIZE.toFloat()
                val steps = GameMap.MAX_SIZE - GameMap.MIN_SIZE - 1
                Text("Genişlik: ${state.cols} kare", style = MaterialTheme.typography.labelLarge)
                Slider(state.cols.toFloat(), { viewModel.setCols(it.roundToInt()) }, valueRange = range, steps = steps)
                Text("Yükseklik: ${state.rows} kare", style = MaterialTheme.typography.labelLarge)
                Slider(state.rows.toFloat(), { viewModel.setRows(it.roundToInt()) }, valueRange = range, steps = steps)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TavernOutlinedButton(onClick = { viewModel.zoom(0.99f) }) { Text("−") }
                    TavernOutlinedButton(onClick = { viewModel.zoom(1.01f) }) { Text("+") }
                    TavernOutlinedButton(onClick = { viewModel.refit() }) { Text("Sığdır") }
                    TavernOutlinedButton(onClick = { pick() }) { Text("Değiştir") }
                }
                OutlinedTextField(
                    value = state.title,
                    onValueChange = viewModel::setTitle,
                    label = { Text("Harita adı") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                TavernButton(onClick = { viewModel.save(onCreated) }, enabled = !state.busy, modifier = Modifier.fillMaxWidth()) {
                    Text(if (state.busy) "Kaydediliyor..." else "Devam: Duvarları İşaretle")
                }
            }
            state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }
}

/** Sabit ızgara çerçevesi; görsel altında kayar ve büyür. */
@Composable
private fun GridAlignView(
    state: MapImageImportState,
    onMove: (dx: Float, dy: Float) -> Unit,
    onZoom: (Float) -> Unit,
    modifier: Modifier
) {
    val bitmap = state.bitmap ?: return
    val image = remember(bitmap) { bitmap.asImageBitmap() }
    val current by rememberUpdatedState(state)

    Canvas(
        modifier
            .clipToBounds()
            .pointerInput(bitmap) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val s = current
                    val view = min(size.width.toFloat() / s.cols, size.height.toFloat() / s.rows) // karenin ekran boyu
                    val k = s.cell / view
                    onMove(pan.x * k, pan.y * k)
                    if (zoom != 1f) onZoom(zoom)
                }
            }
    ) {
        val view = min(size.width / state.cols, size.height / state.rows)
        val gridW = view * state.cols
        val gridH = view * state.rows
        val left = (size.width - gridW) / 2f
        val top = (size.height - gridH) / 2f
        val k = view / state.cell

        drawRect(Color(0xFF1B1B22))
        drawImage(
            image,
            dstOffset = IntOffset((left - state.originX * k).roundToInt(), (top - state.originY * k).roundToInt()),
            dstSize = IntSize((bitmap.width * k).roundToInt(), (bitmap.height * k).roundToInt())
        )
        // Çerçevenin dışını karart
        val dim = Color.Black.copy(alpha = 0.6f)
        drawRect(dim, Offset.Zero, Size(size.width, top))
        drawRect(dim, Offset(0f, top + gridH), Size(size.width, size.height - top - gridH))
        drawRect(dim, Offset(0f, top), Size(left, gridH))
        drawRect(dim, Offset(left + gridW, top), Size(size.width - left - gridW, gridH))
        // Açık ve koyu görselde de seçilsin: koyu + açık çift çizgi
        fun line(a: Offset, b: Offset) {
            drawLine(Color.Black.copy(alpha = 0.5f), a, b, 3f)
            drawLine(Color.White.copy(alpha = 0.7f), a, b, 1f)
        }
        for (i in 0..state.cols) line(Offset(left + i * view, top), Offset(left + i * view, top + gridH))
        for (j in 0..state.rows) line(Offset(left, top + j * view), Offset(left + gridW, top + j * view))
        drawRect(Color.White, Offset(left, top), Size(gridW, gridH), style = Stroke(3f))
    }
}
