package com.example.dnddmasistani.ui.tiles

import com.example.dnddmasistani.ui.common.TavernButton
import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.dnddmasistani.data.local.AppDatabase
import com.example.dnddmasistani.data.local.CustomTileEntity
import com.example.dnddmasistani.data.tiles.MapImages
import com.example.dnddmasistani.data.tiles.TileImages
import com.example.dnddmasistani.ui.common.AppScaffold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.UUID

// M3 — Özel karo içe aktarma + 1:1 kare kırpma

/** Ekranın tüm durumu. Kırpma alanı (cropX, cropY, cropSize) görselin KENDİ piksel koordinatındadır. */
data class TileImportState(
    val bitmap: Bitmap? = null,
    val cropX: Float = 0f,
    val cropY: Float = 0f,
    val cropSize: Float = 0f,
    val name: String = "",
    val saving: Boolean = false,
    val error: String? = null
)

class TileImportViewModel(app: Application) : AndroidViewModel(app) {

    private val _state = MutableStateFlow(TileImportState())
    val state: StateFlow<TileImportState> = _state

    /** Galeriden seçilen görseli okur (büyük fotoğraflar belleği doldurmasın diye küçültülür). */
    fun loadFromUri(uri: Uri) {
        viewModelScope.launch {
            val bmp = withContext(Dispatchers.IO) { MapImages.decodeUri(getApplication(), uri, 1600) }
            if (bmp != null) setBitmap(bmp) else _state.update { it.copy(error = "Görsel okunamadı.") }
        }
    }

    /** Kameradan gelen küçük önizleme görselini kullanır. */
    fun setBitmap(bmp: Bitmap) {
        val side = minOf(bmp.width, bmp.height).toFloat()
        // Başlangıçta görselin ortasında, mümkün olan en büyük kare
        _state.update {
            it.copy(
                bitmap = bmp,
                cropSize = side,
                cropX = (bmp.width - side) / 2f,
                cropY = (bmp.height - side) / 2f,
                error = null
            )
        }
    }

    /** Kareyi kaydırır (dx, dy görsel pikseli cinsinden) ve görsel dışına çıkmasını engeller. */
    fun moveCrop(dx: Float, dy: Float) = _state.update {
        val bmp = it.bitmap ?: return@update it
        it.copy(
            cropX = (it.cropX + dx).coerceIn(0f, bmp.width - it.cropSize),
            cropY = (it.cropY + dy).coerceIn(0f, bmp.height - it.cropSize)
        )
    }

    /** Kare boyutunu değiştirir; merkez noktası mümkün olduğunca sabit kalır. */
    fun setCropSize(newSize: Float) = _state.update {
        val bmp = it.bitmap ?: return@update it
        val maxSize = minOf(bmp.width, bmp.height).toFloat()
        val size = newSize.coerceIn(minOf(32f, maxSize), maxSize)
        val cx = it.cropX + it.cropSize / 2f
        val cy = it.cropY + it.cropSize / 2f
        it.copy(
            cropSize = size,
            cropX = (cx - size / 2f).coerceIn(0f, bmp.width - size),
            cropY = (cy - size / 2f).coerceIn(0f, bmp.height - size)
        )
    }

    /** İki parmakla yakınlaştırma: parmaklar açılınca (factor > 1) kare küçülür. */
    fun zoomCrop(factor: Float) = setCropSize(_state.value.cropSize / factor)

    fun setName(name: String) = _state.update { it.copy(name = name.take(30)) }

    fun showError(message: String) = _state.update { it.copy(error = message) }

    fun reset() { _state.value = TileImportState() }

    /** Seçili kareyi 128x128 PNG yapıp kaydeder, sonra [onDone] çağırır. */
    fun save(onDone: () -> Unit) {
        val s = _state.value
        val bmp = s.bitmap ?: return
        if (s.name.isBlank()) {
            _state.update { it.copy(error = "Lütfen karoya bir isim ver.") }
            return
        }
        _state.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                // 1) Kareyi kes  2) 128x128'e ölçekle  3) PNG bayt dizisine çevir
                val cropped = Bitmap.createBitmap(bmp, s.cropX.toInt(), s.cropY.toInt(), s.cropSize.toInt(), s.cropSize.toInt())
                val scaled = Bitmap.createScaledBitmap(cropped, 128, 128, true)
                val out = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.PNG, 100, out)

                val id = UUID.randomUUID().toString()
                TileImages.saveCustomTileBytes(getApplication(), id, out.toByteArray())
                AppDatabase.get(getApplication()).customTileDao()
                    .insert(CustomTileEntity(id = id, name = s.name.trim(), createdAt = System.currentTimeMillis()))
            }
            _state.update { it.copy(saving = false) }
            onDone()
        }
    }
}

/** M3 — Galeriden görsel (ör. LoRA PNG'si) seç, merkezden 1:1 kırp, 128x128'e ölçekle, isim ver, kaydet. */
@Composable
fun TileImportScreen(onBack: () -> Unit, viewModel: TileImportViewModel = viewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // Galeri seçici (sistem fotoğraf seçicisi, izin gerektirmez)
    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.loadFromUri(uri)
    }
    AppScaffold(title = "Özel Karo İçe Aktar", onBack = onBack) { modifier ->
        Column(
            modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TavernButton(
                onClick = { galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Galeriden Seç") }

            val bitmap = state.bitmap
            if (bitmap == null) {
                Text(
                    "Galeriden bir karo görseli seç. Kare olmayan görseller ortadan kare kırpılır ve otomatik ölçeklenir; istersen kare alanı sürükleyip büyütebilirsin.",
                    style = MaterialTheme.typography.bodyMedium
                )
            } else {
                Text(
                    "Kareyi sürükleyerek kaydır, iki parmakla büyüt/küçült.",
                    style = MaterialTheme.typography.bodyMedium
                )
                CropView(
                    state = state,
                    onMove = viewModel::moveCrop,
                    onZoom = viewModel::zoomCrop
                )

                // Kaydırıcı: parmakla yapılamayan durumlar için boyut ayarı
                val maxSize = minOf(bitmap.width, bitmap.height).toFloat()
                Text("Kare boyutu", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = state.cropSize,
                    onValueChange = viewModel::setCropSize,
                    valueRange = minOf(32f, maxSize)..maxSize
                )

                OutlinedTextField(
                    value = state.name,
                    onValueChange = viewModel::setName,
                    label = { Text("Karo adı") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                TavernButton(
                    onClick = {
                        viewModel.save {
                            Toast.makeText(context, "Karo kaydedildi.", Toast.LENGTH_SHORT).show()
                            onBack()
                        }
                    },
                    enabled = !state.saving,
                    modifier = Modifier.fillMaxWidth()
                ) { Text(if (state.saving) "Kaydediliyor..." else "Karoyu Kaydet") }
            }

            state.error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/**
 * Görseli çizer, üstüne sürüklenebilir kare seçim alanı koyar.
 * Ekran pikseli -> görsel pikseli dönüşümü: görselGenişliği / ekranGenişliği.
 */
@Composable
private fun CropView(
    state: TileImportState,
    onMove: (dx: Float, dy: Float) -> Unit,
    onZoom: (factor: Float) -> Unit
) {
    val bitmap = state.bitmap ?: return
    val image = androidx.compose.runtime.remember(bitmap) { bitmap.asImageBitmap() }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(bitmap.width.toFloat() / bitmap.height)
            .pointerInput(bitmap) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val imagePerScreen = bitmap.width.toFloat() / size.width
                    onMove(pan.x * imagePerScreen, pan.y * imagePerScreen)
                    if (zoom != 1f) onZoom(zoom)
                }
            }
    ) {
        drawImage(image, dstSize = IntSize(size.width.toInt(), size.height.toInt()))

        val screenPerImage = size.width / bitmap.width
        val left = state.cropX * screenPerImage
        val top = state.cropY * screenPerImage
        val side = state.cropSize * screenPerImage
        val dim = Color.Black.copy(alpha = 0.55f)

        // Seçili karenin dışını karart (4 dikdörtgen)
        drawRect(dim, Offset(0f, 0f), Size(size.width, top))
        drawRect(dim, Offset(0f, top + side), Size(size.width, size.height - top - side))
        drawRect(dim, Offset(0f, top), Size(left, side))
        drawRect(dim, Offset(left + side, top), Size(size.width - left - side, side))
        drawRect(Color.White, Offset(left, top), Size(side, side), style = Stroke(width = 3.dp.toPx()))
    }
}
