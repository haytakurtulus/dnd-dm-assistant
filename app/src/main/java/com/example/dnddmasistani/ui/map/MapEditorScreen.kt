package com.example.dnddmasistani.ui.map

import com.example.dnddmasistani.ui.common.TavernAlertDialog
import com.example.dnddmasistani.ui.common.TavernOutlinedButton
import android.app.Application
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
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
import com.example.dnddmasistani.data.tiles.TileImages
import com.example.dnddmasistani.ui.tiles.TileCatalog
import com.example.dnddmasistani.ui.tiles.TileCategory
import com.example.dnddmasistani.ui.tiles.TileThumb
import com.example.dnddmasistani.ui.tiles.WallShading
import com.example.dnddmasistani.ui.tiles.drawRaisedWalls
import com.example.dnddmasistani.ui.tiles.drawTileCell
import com.example.dnddmasistani.ui.tiles.drawExitMarker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.ceil
import kotlin.math.floor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// M2 Harita editörü

/** Izgaraya dokununca ne olacağı. */
enum class EditorTool { KARO, SILGI, DONDUR, BASLANGIC, GECIS }

/** Bu türlerin karoları varsayılan olarak "üst katman" olur (zeminin üstüne konur). */
private val OVERLAY_CATEGORIES = setOf("esya")

private val WALL_MARK = Color(0x99E53935)
private val DOOR_MARK = Color(0x99FFB300)

/** Editörün tüm durumu tek yerde. */
data class MapEditorState(
    val loaded: Boolean = false,
    val id: String = "",
    val title: String = "",
    val width: Int = GameMap.MIN_SIZE,
    val height: Int = GameMap.MIN_SIZE,
    val tiles: Map<String, TileCell> = emptyMap(),
    val selectedTileId: String? = null,   // paletten seçilen karo
    val tool: EditorTool = EditorTool.KARO,
    /** true ise seçili karo mevcut zeminin ÜSTÜNE konur (sandık, fıçı ...). */
    val overlay: Boolean = false,
    /** Başlangıç noktası ("x_y"): yeni tokenlar buraya konur. */
    val startCell: String? = null,
    /** Geçiş noktaları: "x_y" -> hedef harita id. */
    val exits: Map<String, String> = emptyMap(),
    /** Geçiş aracıyla dokunulan kare: hedef harita seçme penceresi açık. */
    val pickExitFor: String? = null,
    /** Görselden harita: zemin görseli (null = normal harita). */
    val imageId: String? = null,
    /** true: parmağı sürüklemek boyar; false: haritayı kaydırır. */
    val dragPaint: Boolean = false,
    val dirty: Boolean = false,           // kaydedilmemiş değişiklik var mı
    val message: String? = null           // kullanıcıya bir kerelik bildirim
)

class MapEditorViewModel(app: Application) : AndroidViewModel(app) {

    private val repository = LocalMapRepository(app)

    private val _state = MutableStateFlow(MapEditorState())
    val state: StateFlow<MapEditorState> = _state

    /** Palet için karo kataloğu (M1). */
    val categories: StateFlow<List<TileCategory>> = TileCatalog.observe(app)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Haritayı yükler. "yeni" ya da bulunamayan id için boş bir harita açılır. */
    fun load(mapId: String) {
        if (_state.value.loaded) return
        viewModelScope.launch {
            val map = if (mapId == "yeni") null else repository.getMap(mapId)
            _state.update {
                if (map != null) it.copy(
                    loaded = true, id = map.id, title = map.title,
                    width = map.width, height = map.height, tiles = map.tiles, startCell = map.startCell,
                    exits = map.exits, imageId = map.imageId,
                    selectedTileId = if (map.imageId != null) ImageMap.WALL else it.selectedTileId
                ) else it.copy(loaded = true, title = "Yeni Harita")
            }
        }
    }

    fun setTitle(title: String) = _state.update { it.copy(title = title.take(40), dirty = true) }

    /** Paletten karo seçildi: araç "Karo" olur; eşya türündeyse otomatik "Üste Koy". */
    fun selectTile(assetId: String) = _state.update {
        it.copy(
            selectedTileId = assetId,
            tool = EditorTool.KARO,
            overlay = assetId.substringBefore("/") in OVERLAY_CATEGORIES
        )
    }

    /** Aynı araca tekrar basınca "Karo" aracına dönülür. */
    fun setTool(tool: EditorTool) = _state.update {
        it.copy(tool = if (it.tool == tool) EditorTool.KARO else tool)
    }

    /** Geçiş penceresi: hedef seçildi (null = bu karedeki geçişi kaldır). */
    fun setExit(targetMapId: String?) = _state.update { s ->
        val key = s.pickExitFor ?: return@update s
        val exits = if (targetMapId == null) s.exits - key else s.exits + (key to targetMapId)
        s.copy(exits = exits, pickExitFor = null, dirty = true)
    }

    fun closeExitPicker() = _state.update { it.copy(pickExitFor = null) }

    /** Geçiş hedefi olarak seçilebilecek haritalar (bu harita hariç). */
    val otherMaps: StateFlow<List<GameMap>> = repository.observeMaps()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun toggleDragPaint() = _state.update { it.copy(dragPaint = !it.dragPaint) }

    fun toggleOverlay() = _state.update { it.copy(overlay = !it.overlay, tool = EditorTool.KARO) }

    /** Hücreye dokunuldu: seçili araca göre karo koy / sil / döndür / başlangıç yap. */
    fun tapCell(x: Int, y: Int) = _state.update { s ->
        if (x !in 0 until s.width || y !in 0 until s.height) return@update s
        val key = cellKey(x, y)
        val cell = s.tiles[key]
        when (s.tool) {
            // Silgi: önce üst katmanı, o yoksa hücrenin tamamını siler
            EditorTool.SILGI -> when {
                cell == null -> s
                cell.overlayAssetId != null ->
                    s.copy(tiles = s.tiles + (key to cell.copy(overlayAssetId = null, overlayRotation = 0)), dirty = true)
                // Görselden haritada kare boşaltılmaz, yürünebilir zemine döner
                s.imageId != null ->
                    s.copy(tiles = s.tiles + (key to cell.copy(tileAssetId = ImageMap.FLOOR, rotation = 0)), dirty = true)
                else -> s.copy(tiles = s.tiles - key, dirty = true)
            }
            // Döndür: üstteki katman (eşya varsa o, yoksa zemin) 90° saat yönünde döner
            EditorTool.DONDUR -> when {
                cell == null -> s.copy(message = "Bu karede döndürülecek karo yok.")
                cell.overlayAssetId != null ->
                    s.copy(tiles = s.tiles + (key to cell.copy(overlayRotation = (cell.overlayRotation + 1) % 4)), dirty = true)
                else -> s.copy(tiles = s.tiles + (key to cell.copy(rotation = (cell.rotation + 1) % 4)), dirty = true)
            }
            EditorTool.BASLANGIC ->
                s.copy(startCell = if (s.startCell == key) null else key, dirty = true)
            // Geçiş: hedef haritayı seçme penceresi (zaten geçişse kaldırma seçeneği de orada)
            EditorTool.GECIS -> s.copy(pickExitFor = key)
            EditorTool.KARO -> {
                val selected = s.selectedTileId ?: return@update s.copy(message = "Önce aşağıdan bir karo seç.")
                when {
                    s.overlay && cell == null ->
                        s.copy(message = "Üst katman için önce bu kareye bir zemin karosu koy.")
                    s.overlay ->
                        s.copy(tiles = s.tiles + (key to cell!!.copy(overlayAssetId = selected, overlayRotation = 0)), dirty = true)
                    // Zemin değişir; üstteki eşya ve sis durumu korunur. Yeni karolar sisli başlar.
                    cell != null ->
                        s.copy(tiles = s.tiles + (key to cell.copy(tileAssetId = selected, rotation = 0)), dirty = true)
                    else -> s.copy(tiles = s.tiles + (key to TileCell(selected, false)), dirty = true)
                }
            }
        }
    }

    /** Kaydeder; bitince [onDone] çağrılır (ekrandan çıkmadan önce kaydın bitmesini beklemek için). */
    fun save(onDone: () -> Unit = {}) {
        val s = _state.value
        viewModelScope.launch {
            val newId = repository.saveMap(
                GameMap(
                    id = s.id, title = s.title.ifBlank { "Yeni Harita" }, width = s.width, height = s.height,
                    tiles = s.tiles, startCell = s.startCell, exits = s.exits,
                    imageId = s.imageId
                )
            )
            _state.update { it.copy(id = newId, dirty = false, message = "Harita kaydedildi.") }
            onDone()
        }
    }

    fun clearMessage() = _state.update { it.copy(message = null) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapEditorScreen(mapId: String, onBack: () -> Unit, viewModel: MapEditorViewModel = viewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var confirmExit by remember { mutableStateOf(false) }

    LaunchedEffect(mapId) { viewModel.load(mapId) }
    // Bildirimleri kısa mesaj (Toast) olarak göster
    LaunchedEffect(state.message) {
        state.message?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.clearMessage()
        }
    }

    // Geri tuşu / ok: kaydedilmemiş değişiklik varsa önce sor
    val tryExit = { if (state.dirty) confirmExit = true else onBack() }
    BackHandler(enabled = state.dirty) { confirmExit = true }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Harita Editörü") },
                navigationIcon = {
                    IconButton(onClick = tryExit) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri")
                    }
                },
                actions = { TextButton(onClick = { viewModel.save() }) { Text("Kaydet") } }
            )
        }
    ) { padding ->
        if (!state.loaded) {
            Box(Modifier.padding(padding).fillMaxSize())
            return@Scaffold
        }
        Column(Modifier.padding(padding).fillMaxSize()) {
            OutlinedTextField(
                value = state.title,
                onValueChange = viewModel::setTitle,
                label = { Text("Harita adı (${state.width} x ${state.height})") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
            )

            // Yakınlaştırma: hücre boyutu (dp). Izgara büyüyünce iki yöne kaydırılabilir.
            var cellDp by remember { mutableIntStateOf(48) }
            Row(
                Modifier.padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TavernOutlinedButton(onClick = { cellDp = (cellDp - 8).coerceAtLeast(16) }) { Text("Uzaklaş (-)") }
                TavernOutlinedButton(onClick = { cellDp = (cellDp + 8).coerceAtMost(96) }) { Text("Yakınlaş (+)") }
            }

            // Izgara alanı: kalan yüksekliği doldurur
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .background(Color(0xFF202020))
                    .systemGestureExclusion()
                    .horizontalScroll(rememberScrollState(), enabled = !state.dragPaint)
                    .verticalScroll(rememberScrollState(), enabled = !state.dragPaint)
                    // Kenar boşluğu: en soldaki/sağdaki kareden boyamaya başlamak Android'in "geri" hareketi sayılmasın
                    .padding(horizontal = 36.dp, vertical = 8.dp)
            ) {
                MapGrid(
                    state = state,
                    cellDp = cellDp,
                    onTapCell = viewModel::tapCell
                )
            }

            TilePalette(
                categories = categories,
                state = state,
                onSelectTile = viewModel::selectTile,
                onTool = viewModel::setTool,
                onToggleOverlay = viewModel::toggleOverlay,
                onToggleDragPaint = viewModel::toggleDragPaint
            )
        }
    }

    val maps by viewModel.otherMaps.collectAsStateWithLifecycle()
    state.pickExitFor?.let { key ->
        val targets = maps.filter { it.id != state.id }
        TavernAlertDialog(
            onDismissRequest = viewModel::closeExitPicker,
            title = { Text("Geçiş: hangi haritaya?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "Bir oyuncu bu kareye girince, onaylarsan masa seçtiğin haritaya geçer ve " +
                            "oyuncular o haritanın başlangıç noktasında başlar.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (targets.isEmpty()) Text("Önce başka bir harita oluştur ve kaydet.")
                    targets.forEach { m ->
                        TextButton(onClick = { viewModel.setExit(m.id) }) {
                            Text((if (state.exits[key] == m.id) "✓ " else "") + m.title.ifBlank { "Adsız harita" })
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = viewModel::closeExitPicker) { Text("Vazgeç") } },
            dismissButton = {
                if (key in state.exits) TextButton(onClick = { viewModel.setExit(null) }) { Text("Geçişi kaldır") }
            }
        )
    }

    if (confirmExit) {
        TavernAlertDialog(
            onDismissRequest = { confirmExit = false },
            title = { Text("Kaydedilmemiş değişiklikler var") },
            text = { Text("Çıkmadan önce haritayı kaydetmek ister misin?") },
            confirmButton = {
                TextButton(onClick = { confirmExit = false; viewModel.save(onDone = onBack) }) { Text("Kaydet ve Çık") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { confirmExit = false; onBack() }) { Text("Kaydetmeden Çık") }
                    TextButton(onClick = { confirmExit = false }) { Text("Vazgeç") }
                }
            }
        )
    }
}

/** Izgarayı Canvas ile çizer; dokunulan hücreyi bulup [onTapCell] çağırır. */
@Composable
private fun MapGrid(state: MapEditorState, cellDp: Int, onTapCell: (Int, Int) -> Unit) {
    val density = LocalDensity.current
    val cellPx = with(density) { cellDp.dp.toPx() }
    val context = LocalContext.current
    val emptyColor = Color(0xFF3A3A3A)
    val lineColor = Color.White.copy(alpha = 0.25f)
    var mapImage by remember(state.imageId) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(state.imageId) {
        mapImage = state.imageId?.let { id -> withContext(Dispatchers.IO) { MapImages.load(context, id) } }
    }
    // Sürükleyerek boyama yalnızca karo ve silgi araçlarında (döndürme/başlangıç/geçiş tek dokunuştur)
    val canDragPaint = state.dragPaint && (state.tool == EditorTool.KARO || state.tool == EditorTool.SILGI)

    Canvas(
        modifier = Modifier
            .size((cellDp * state.width).dp, (cellDp * state.height).dp)
            .pointerInput(cellPx, state.width, state.height) {
                detectTapGestures { offset ->
                    // Piksel konumunu hücre numarasına çevir
                    onTapCell((offset.x / cellPx).toInt(), (offset.y / cellPx).toInt())
                }
            }
            .pointerInput(cellPx, state.width, state.height, canDragPaint) {
                if (!canDragPaint) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val first = awaitTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
                        ?: return@awaitEachGesture
                    var last = down.position
                    var lastCell: Pair<Int, Int>? = null
                    // Hızlı sürüklemede kare atlanmasın: iki nokta arasındaki kareler de boyanır
                    fun paintTo(p: Offset) {
                        val n = ceil((p - last).getDistance() / (cellPx / 3f)).toInt().coerceAtLeast(1)
                        for (i in 0..n) {
                            val q = last + (p - last) * (i / n.toFloat())
                            val cell = floor(q.x / cellPx).toInt() to floor(q.y / cellPx).toInt()
                            if (cell != lastCell) {
                                lastCell = cell
                                onTapCell(cell.first, cell.second)
                            }
                        }
                        last = p
                    }
                    paintTo(first.position)
                    drag(first.id) { change ->
                        change.consume()
                        paintTo(change.position)
                    }
                }
            }
    ) {
        val cellSize = IntSize(cellPx.toInt() + 1, cellPx.toInt() + 1)
        mapImage?.let {
            drawImage(it, dstSize = IntSize((state.width * cellPx).toInt(), (state.height * cellPx).toInt()))
        }
        for (y in 0 until state.height) {
            for (x in 0 until state.width) {
                val left = (x * cellPx).toInt()
                val top = (y * cellPx).toInt()
                val cell = state.tiles[cellKey(x, y)]
                if (cell != null) {
                    // Zemin + (varsa) üst katman, her biri kendi dönüşüyle
                    drawTileCell(
                        cell, left, top, cellSize.width,
                        image = { TileImages.load(context, it) },
                        missing = emptyColor,
                        filter = FilterQuality.None
                    )
                    // Görünmez duvar/kapı yalnızca editörde renkli gösterilir
                    val mark = when (cell.tileAssetId) {
                        ImageMap.WALL -> WALL_MARK
                        ImageMap.DOOR -> DOOR_MARK
                        else -> null
                    }
                    if (mark != null) drawRect(mark, Offset(x * cellPx, y * cellPx), Size(cellPx, cellPx))
                } else if (state.imageId == null) {
                    drawRect(emptyColor, Offset(left.toFloat(), top.toFloat()), Size(cellPx, cellPx))
                }
            }
        }
        // Duvarlar yükseltilmiş görünsün (masadakiyle aynı gölge/kenar ışığı)
        drawRaisedWalls(
            state.width, state.height, cellPx,
            isWall = { x, y -> WallShading.isDrawnWall(state.tiles[cellKey(x, y)]?.tileAssetId) }
        )
        // Izgara çizgileri
        for (i in 0..state.width) drawLine(lineColor, Offset(i * cellPx, 0f), Offset(i * cellPx, state.height * cellPx))
        for (j in 0..state.height) drawLine(lineColor, Offset(0f, j * cellPx), Offset(state.width * cellPx, j * cellPx))
        // Geçiş noktaları: mavi halka + ok
        state.exits.keys.forEach { key ->
            key.split("_").mapNotNull { it.toIntOrNull() }.takeIf { it.size == 2 }?.let { (ex, ey) ->
                drawExitMarker(Offset((ex + 0.5f) * cellPx, (ey + 0.5f) * cellPx), cellPx)
            }
        }
        // Başlangıç noktası: yeşil halka (yeni tokenlar buraya konur)
        state.startCell?.split("_")?.mapNotNull { it.toIntOrNull() }?.takeIf { it.size == 2 }?.let { (sx, sy) ->
            val center = Offset((sx + 0.5f) * cellPx, (sy + 0.5f) * cellPx)
            drawCircle(Color(0xCC2ECC71), cellPx * 0.32f, center)
            drawCircle(Color.White, cellPx * 0.32f, center, style = Stroke(cellPx * 0.06f))
            drawCircle(Color.White, cellPx * 0.1f, center)
        }
    }
}

/** Alttaki palet: araçlar + tür seçici + seçili türün karoları. */
@Composable
private fun TilePalette(
    categories: List<TileCategory>,
    state: MapEditorState,
    onSelectTile: (String) -> Unit,
    onTool: (EditorTool) -> Unit,
    onToggleOverlay: () -> Unit,
    onToggleDragPaint: () -> Unit
) {
    // Görsel haritada asıl iş duvar boyamak: normal karolar istenirse açılır, ızgaraya yer kalsın
    var showTiles by remember { mutableStateOf(state.imageId == null) }
    var selectedCategoryId by remember { mutableStateOf<String?>(null) }
    val category = categories.firstOrNull { it.id == selectedCategoryId } ?: categories.firstOrNull()
    val hint = when (state.tool) {
        EditorTool.SILGI -> if (state.imageId != null) "Silgi: dokunduğun karede önce eşya, sonra duvar/kapı işareti kalkar."
        else "Silgi: dokunduğun karede önce eşya, sonra zemin silinir."
        EditorTool.DONDUR -> "Döndür: dokunduğun karo 90° döner (üstte eşya varsa eşya döner)."
        EditorTool.BASLANGIC -> "Başlangıç: oyuncuların ilk duracağı kareye dokun (yeşil halka)."
        EditorTool.GECIS -> "Geçiş: bir kareye dokun ve hangi haritaya açılacağını seç (mavi ok)."
        EditorTool.KARO -> if (ImageMap.isInvisible(state.selectedTileId)) "Duvar kırmızı, kapı sarı işaretlenir (masada görünmez). Duvara çıkılamaz; ikisi de görüşü keser."
        else if (state.overlay) "Üste Koy: seçili karo mevcut zeminin üstüne konur."
        else "Karo: dokunduğun kareye seçili zemin konur."
    }

    Surface(tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // Görselden harita: görünmez duvar / kapı / zemin fırçaları
            if (state.imageId != null) {
                Row(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for ((id, label) in listOf(ImageMap.WALL to "Duvar", ImageMap.DOOR to "Kapı", ImageMap.FLOOR to "Zemin")) {
                        FilterChip(
                            selected = state.tool == EditorTool.KARO && state.selectedTileId == id,
                            onClick = { onSelectTile(id) },
                            label = { Text(label) }
                        )
                    }
                    FilterChip(selected = showTiles, onClick = { showTiles = !showTiles }, label = { Text("Karolar") })
                }
            }
            // Araçlar
            LazyRow(
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = state.dragPaint,
                        onClick = onToggleDragPaint,
                        label = { Text("Sürükleyerek Boya") }
                    )
                }
                item {
                    FilterChip(
                        selected = state.tool == EditorTool.KARO && state.overlay,
                        onClick = onToggleOverlay,
                        label = { Text("Üste Koy") }
                    )
                }
                item {
                    FilterChip(
                        selected = state.tool == EditorTool.DONDUR,
                        onClick = { onTool(EditorTool.DONDUR) },
                        label = { Text("Döndür") }
                    )
                }
                item {
                    FilterChip(
                        selected = state.tool == EditorTool.SILGI,
                        onClick = { onTool(EditorTool.SILGI) },
                        label = { Text("Silgi") }
                    )
                }
                item {
                    FilterChip(
                        selected = state.tool == EditorTool.GECIS,
                        onClick = { onTool(EditorTool.GECIS) },
                        label = { Text("Geçiş") }
                    )
                }
                item {
                    FilterChip(
                        selected = state.tool == EditorTool.BASLANGIC,
                        onClick = { onTool(EditorTool.BASLANGIC) },
                        label = { Text("Başlangıç") }
                    )
                }
            }
            Text(
                hint,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 12.dp)
            )
            if (showTiles) {
                // Türler
                LazyRow(
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(categories, key = { it.id }) { c ->
                        FilterChip(
                            selected = c.id == category?.id,
                            onClick = { selectedCategoryId = c.id },
                            label = { Text(c.label) }
                        )
                    }
                }
                LazyRow(
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(category?.variants.orEmpty(), key = { it.assetId }) { v ->
                        val selected = state.tool == EditorTool.KARO && v.assetId == state.selectedTileId
                        TileThumb(
                            tileAssetId = v.assetId,
                            modifier = Modifier
                                .size(56.dp)
                                .background(Color(0xFF3A3A3A)) // şeffaf eşya karoları görünsün
                                .border(
                                    width = if (selected) 3.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                )
                                .clickable { onSelectTile(v.assetId) }
                        )
                    }
                }
            }
        }
    }
}
