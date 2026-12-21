package com.example.dnddmasistani.ui.board

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector2D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.example.dnddmasistani.data.avatar.AvatarImages
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.sp
import com.example.dnddmasistani.ui.tiles.WallShading
import com.example.dnddmasistani.ui.tiles.drawRaisedWalls
import com.example.dnddmasistani.ui.tiles.drawTileCell
import com.example.dnddmasistani.ui.tiles.drawExitMarker
import com.example.dnddmasistani.data.model.CombatRules
import com.example.dnddmasistani.data.tiles.NpcImages
import com.example.dnddmasistani.data.model.GameMap
import com.example.dnddmasistani.data.model.Token
import com.example.dnddmasistani.data.model.TokenType
import com.example.dnddmasistani.data.model.cellKey
import com.example.dnddmasistani.data.tiles.TileImages
import com.example.dnddmasistani.data.tiles.MapImages
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/** Haritada bir karonun "dünya birimi" boyutu. Ekrandaki gerçek boyut = CELL * zoom. */
private const val CELL = 64

/**
 * M5 — Izgara, sis ve tokenları çizen, pan/zoom + token sürükleme destekleyen harita bileşeni.
 * Hem oyun masasında (BoardScreen) hem DM panelinde (GmPanelScreen) kullanılır.
 *
 * Dokunma mantığı (tek bir `pointerInput` içinde, lineer):
 *  - Parmak bir sürüklenebilir tokenın üzerine indiyse -> token sürüklenir.
 *      * Sürükleme sırasında YALNIZCA yerel state (dragId / dragPos) değişir. Firestore'a YAZMA YOK.
 *      * Parmak kalkınca (onDragEnd) konum ızgaraya oturtulur ve [onTokenDropped] TEK sefer çağrılır.
 *  - Aksi halde -> iki parmakla zoom, bir parmakla pan; kımıldamadan kalkarsa [onCellTap].
 *
 * @param isDm  true ise sis örtülü görünür ve gizli tokenlar soluk çizilir; tüm tokenlar sürüklenebilir.
 * @param myUid oyuncu yalnızca anahtarı kendi uid'si olan tokenı sürükleyebilir.
 */
@Composable
fun BoardCanvas(
    map: GameMap,
    isDm: Boolean,
    myUid: String?,
    modifier: Modifier = Modifier,
    imageVersion: Int = 0,
    selectedCell: Pair<Int, Int>? = null,
    markedCells: Set<String> = emptySet(),
    canDragTokens: Boolean = true,
    /** characterId -> avatar Base64 (PC tokenının refId'si ile eşleşir). */
    avatars: Map<String, String> = emptyMap(),
    /** R2: oyuncunun bu turda kalan hareketi (kare); null = sınırsız. Sürüklerken menzil yeşil gösterilir. */
    moveLimit: Int? = null,
    /** R3: HP 0 / Bilinçsiz karakterler (token gri çizilir). */
    downCharacterIds: Set<String> = emptySet(),
    /** Paket D: characterId -> can oranı + durum sayısı (PC tokenlarının üstünde çizilir). */
    tokenStatuses: Map<String, TokenStatus> = emptyMap(),
    onCellTap: (x: Int, y: Int) -> Unit = { _, _ -> },
    /** Tokena dokunuldu (sürüklemeden). true dönerse dokunma tükenir, karoya iletilmez. */
    onTokenTap: (tokenId: String) -> Boolean = { false },
    onTokenDropped: (tokenId: String, x: Int, y: Int) -> Unit = { _, _, _ -> }
) {
    val context = LocalContext.current
    val textMeasurer = rememberTextMeasurer()

    // ---- Yerel (Firestore'a gitmeyen) görünüm durumu ----
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var dragId by remember { mutableStateOf<String?>(null) }   // şu an sürüklenen token
    var dragPos by remember { mutableStateOf(Offset.Zero) }    // sürüklenen tokenın dünya konumu (merkez)

    // Haritanın en az yarısı (ya da ekranın yarısı kadarı) her zaman görünür kalsın
    fun clampOffset(o: Offset, sc: Float): Offset {
        val mapW = map.width * CELL * sc
        val mapH = map.height * CELL * sc
        val keepX = min(mapW, canvasSize.width.toFloat()) / 2f
        val keepY = min(mapH, canvasSize.height.toFloat()) / 2f
        return Offset(
            o.x.coerceIn(keepX - mapW, canvasSize.width - keepX),
            o.y.coerceIn(keepY - mapH, canvasSize.height - keepY)
        )
    }

    // Başlangıç görünümü: kareler okunabilir büyüklükte olsun (en fazla 8 sütun sığdır);
    // oyuncunun kendi tokenı varsa ona, yoksa haritanın ortasına odaklan.
    val ownToken = myUid?.let { map.tokens[it] }
    // Kendi tokenına odaklanma oturum başına bir kez: DM tokenı silip yeniden eklerse oyuncunun görünümü bozulmasın
    var focusedAt by remember(map.id) { mutableStateOf<Long?>(null) } // harita değişince (geçiş) yeniden odaklan
    // Firestore önce cihazdaki ESKİ kopyayı, hemen ardından günceli verebilir: token ilk 3 saniyede yer değiştirirse
    // (geçişte başlangıç noktasına konması gibi) odak da yenilenir.
    LaunchedEffect(canvasSize, map.id, map.width, map.height, ownToken?.x, ownToken?.y) {
        val since = focusedAt
        if (ownToken != null && since != null && SystemClock.elapsedRealtime() - since > 3000) return@LaunchedEffect
        if (canvasSize.width > 0 && canvasSize.height > 0) {
            if (ownToken != null && since == null) focusedAt = SystemClock.elapsedRealtime()
            // Kenarlarda boşluk bırak: Android'in kenardan "geri" hareketi en dıştaki tokenı sürüklemeyi bozmasın
            val margin = 48f
            val fitAll = min(
                (canvasSize.width - 2 * margin) / (map.width * CELL).toFloat(),
                (canvasSize.height - 2 * margin) / (map.height * CELL).toFloat()
            )
            val fitColumns = (canvasSize.width - 2 * margin) / (min(map.width, MAX_VISIBLE_COLUMNS) * CELL).toFloat()
            val start = max(fitAll, fitColumns)
            val focus = ownToken?.let { Offset((it.x + 0.5f) * CELL, (it.y + 0.5f) * CELL) }
                ?: Offset(map.width * CELL / 2f, map.height * CELL / 2f)
            scale = start
            offset = clampOffset(Offset(canvasSize.width / 2f, canvasSize.height / 2f) - focus * start, start)
        }
    }

    // Hangi tokenlar görünür ve aynı karedekiler nasıl yan yana dizilir (çizim + dokunma aynı yerleşimi kullanır)
    val slots = remember(map.tokens, isDm, map.tiles) {
        layoutTokens(map.tokens) { _, t ->
            if (t.isHidden && !isDm) false // gizli token oyuncuya hiç çizilmez
            else !(!isDm && t.type == TokenType.NPC && map.tiles[cellKey(t.x, t.y)]?.isRevealed != true) // sisteki NPC
        }
    }
    // Token kayması: konum değişince token yeni yerine ~0,2 sn'de kayar (yalnızca çizim; Firestore'a dokunmaz).
    val slideAnims = remember { mutableStateMapOf<String, Animatable<Offset, AnimationVector2D>>() }
    val animScope = rememberCoroutineScope()
    LaunchedEffect(slots) {
        slideAnims.keys.retainAll(slots.keys)
        for ((id, slot) in slots) {
            val a = slideAnims[id]
            if (a == null) {
                slideAnims[id] = Animatable(slot.center, Offset.VectorConverter)
            } else if (a.targetValue != slot.center) {
                launch { a.animateTo(slot.center, tween(220, easing = FastOutSlowInEasing)) }
            }
        }
    }
    val avatarImages = remember(avatars) { avatars.mapValues { AvatarImages.decode(it.value) } }
    // Hazır şablondan eklenen NPC'lerin isteğe bağlı görselleri (assets/npc/<id>.png; yoksa baş harf)
    val npcImages = remember(map.tokens) {
        map.tokens.values.mapNotNull { it.templateId }.toSet()
            .associateWith { NpcImages.load(context, it) }
    }

    // Karo görselleri (TileImages kendi önbelleğini tutar). imageVersion artınca yeniden yüklenir.
    val tileIds = remember(map.tiles) { map.allTileIds() }
    val images = remember(tileIds, imageVersion) {
        tileIds.associateWith { TileImages.load(context, it) }
    }

    // Görselden harita: zemin görseli (dosyadan, arka planda okunur; indirilince imageVersion artar)
    var mapImage by remember(map.imageId) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(map.imageId, imageVersion) {
        val id = map.imageId ?: return@LaunchedEffect
        mapImage = withContext(Dispatchers.IO) { MapImages.load(context, id) }
    }

    // pointerInput(Unit) bir kez kurulur; güncel değerleri bu "State" kutularından okur.
    val curMap by rememberUpdatedState(map)
    val curIsDm by rememberUpdatedState(isDm)
    val curUid by rememberUpdatedState(myUid)
    val curCanDrag by rememberUpdatedState(canDragTokens)
    val curOnTap by rememberUpdatedState(onCellTap)
    val curOnDrop by rememberUpdatedState(onTokenDropped)
    val curOnTokenTap by rememberUpdatedState(onTokenTap)
    val curSlots by rememberUpdatedState(slots)
    val curLimit by rememberUpdatedState(moveLimit)

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .systemGestureExclusion() // Harita üstünde kenar kaydırması "geri" sayılmasın
            .onSizeChanged { canvasSize = it }
            .pointerInput(Unit) {
                // Ekran noktası -> dünya noktası
                fun toWorld(p: Offset) = (p - offset) / scale

                // Bu noktadaki sürüklenebilir token (yoksa null). Aynı karede birden fazla token varsa
                // parmağın düştüğü küçük yuvadaki token seçilir.
                fun tokenAt(p: Offset): String? {
                    if (!curCanDrag) return null
                    val w = toWorld(p)
                    return curSlots.entries
                        .filter { (id, _) ->
                            val t = curMap.tokens[id]
                            t != null && (curIsDm || (id == curUid && !t.isHidden))
                        }
                        .filter { (_, slot) ->
                            val half = slot.size / 2f + CELL * 0.08f // parmak için biraz pay
                            abs(w.x - slot.center.x) <= half && abs(w.y - slot.center.y) <= half
                        }
                        .minByOrNull { (_, slot) -> (w - slot.center).getDistance() }
                        ?.key
                }

                fun tap(p: Offset) {
                    val w = toWorld(p)
                    val cx = floor(w.x / CELL).toInt()
                    val cy = floor(w.y / CELL).toInt()
                    if (cx in 0 until curMap.width && cy in 0 until curMap.height) curOnTap(cx, cy)
                }

                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val tokenId = tokenAt(down.position)

                    if (tokenId != null) {
                        // ---------- TOKEN SÜRÜKLEME ----------
                        val token = curMap.tokens[tokenId]!!
                        val tokenCenter = curSlots[tokenId]?.center
                            ?: Offset((token.x + 0.5f) * CELL, (token.y + 0.5f) * CELL)
                        val grab = tokenCenter - toWorld(down.position) // parmak tokenın neresini tuttu

                        val moved = awaitTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
                        if (moved == null) {
                            // kımıldamadan kalktı: önce tokena dokunma (DM: NPC kartı), değilse karoya
                            if (!curOnTokenTap(tokenId)) tap(down.position)
                        } else {
                            dragId = tokenId
                            dragPos = toWorld(moved.position) + grab
                            // onDrag: SADECE yerel state güncellenir (Firestore'a yazma yok)
                            val finished = drag(moved.id) { change ->
                                change.consume()
                                dragPos = toWorld(change.position) + grab
                            }
                            // onDragEnd: parmak kalktı -> ızgaraya oturt ve TEK sefer bildir
                            if (finished) {
                                val nx = floor(dragPos.x / CELL).toInt().coerceIn(0, curMap.width - 1)
                                val ny = floor(dragPos.y / CELL).toInt().coerceIn(0, curMap.height - 1)
                                // Menzil / duvar / boş kare kontrolünü ViewModel yapar ve sebebini söyler;
                                // geçersizse token eski yerinde kalır (Firestore'a yazılmaz).
                                if (nx != token.x || ny != token.y) curOnDrop(tokenId, nx, ny)
                            }
                            // Bırakılan token parmağın olduğu yerden kareye kayar (geçersizse eski karesine döner).
                            val dropFrom = dragPos
                            slideAnims[tokenId]?.let { a ->
                                animScope.launch {
                                    a.snapTo(dropFrom)
                                    curSlots[tokenId]?.let { a.animateTo(it.center, tween(220, easing = FastOutSlowInEasing)) }
                                }
                            }
                            dragId = null
                        }
                    } else {
                        // ---------- PAN / ZOOM ----------
                        var pastSlop = false
                        var totalZoom = 1f
                        var totalPan = Offset.Zero
                        var maxPointers = 1
                        val slop = viewConfiguration.touchSlop
                        var canceled = false
                        do {
                            val event = awaitPointerEvent()
                            canceled = event.changes.any { it.isConsumed }
                            if (!canceled) {
                                maxPointers = max(maxPointers, event.changes.count { it.pressed })
                                val zoomChange = event.calculateZoom()
                                val panChange = event.calculatePan()
                                if (!pastSlop) {
                                    totalZoom *= zoomChange
                                    totalPan += panChange
                                    val zoomMotion = abs(1 - totalZoom) * event.calculateCentroidSize(false)
                                    if (zoomMotion > slop || totalPan.getDistance() > slop) pastSlop = true
                                }
                                // Parmak kalktığı son olayda basılı parmak kalmaz; o zaman merkez "Unspecified" (NaN)
                                // döner ve offset NaN olup harita ekrandan siliniyordu (simsiyah masa hatası).
                                val centroid = event.calculateCentroid(false)
                                if (pastSlop && centroid.isSpecified) {
                                    val newScale = (scale * zoomChange).coerceIn(0.2f, 6f)
                                    val wanted = centroid - (centroid - offset) * (newScale / scale) + panChange
                                    scale = newScale
                                    // Harita ekrandan tamamen kaçmasın
                                    offset = clampOffset(wanted, newScale)
                                    event.changes.forEach { if (it.positionChanged()) it.consume() }
                                }
                            }
                        } while (!canceled && event.changes.any { it.pressed })

                        if (!pastSlop && !canceled && maxPointers == 1) tap(down.position)
                    }
                }
            }
    ) {
        withTransform({
            translate(offset.x, offset.y)
            scale(scale, scale, Offset.Zero)
        }) {
            // ---------- Görselden harita: zemin görseli (oyuncuda kapalı kareler aşağıda sisle örtülür) ----------
            if (map.imageId != null) {
                val mapSize = IntSize(map.width * CELL, map.height * CELL)
                val img = mapImage
                if (img != null) drawImage(img, dstSize = mapSize)
                else drawRect(Color(0xFF4A4A55), Offset.Zero, Size(mapSize.width.toFloat(), mapSize.height.toFloat()))
            }

            // ---------- Karolar ve sis ----------
            val fogPath = Path() // oyuncunun göremediği karelerin birleşimi
            for (y in 0 until map.height) {
                for (x in 0 until map.width) {
                    val cell = map.tiles[cellKey(x, y)]
                    val topLeft = Offset((x * CELL).toFloat(), (y * CELL).toFloat())
                    val cellSize = Size(CELL.toFloat(), CELL.toFloat())
                    val revealed = cell?.isRevealed == true

                    if (!isDm && !revealed) {
                        // Oyuncu: açılmamış karo kapalı. Hepsi aşağıda tek parça sis olarak çizilir;
                        // ızgara çizgisi de çizilmez, boş bir masa gibi görünmesin.
                        fogPath.addRect(Rect(topLeft, cellSize))
                        continue
                    } else {
                        if (cell != null) {
                            // Zemin + üst katman (sandık vb.), her biri kendi dönüşüyle
                            drawTileCell(cell, x * CELL, y * CELL, CELL, image = { images[it] }, missing = Color(0xFF4A4A55))
                        } else if (map.imageId == null) {
                            drawRect(Color(0xFF4A4A55), topLeft, cellSize) // görsel yok: gri kare
                        }
                        // DM: kapalı karoların üstünde yarı saydam örtü
                        if (isDm && !revealed) drawRect(Color.Black.copy(alpha = 0.55f), topLeft, cellSize)
                    }
                    // Izgara çizgisi; duvarlarda çizilmez (yan yana duvarlar tek parça görünsün)
                    if (!WallShading.isDrawnWall(cell?.tileAssetId)) {
                        drawRect(Color.White.copy(alpha = 0.15f), topLeft, cellSize, style = Stroke(1f))
                    }

                    if (cellKey(x, y) in markedCells) {
                        drawCircle(Color(0xFFFFC107), 6f, Offset(topLeft.x + CELL - 9f, topLeft.y + 9f))
                    }
                }
            }

            // ---------- Duvarlar: düşen gölge + kenar ışığı (yükseltilmiş görünüm) ----------
            drawRaisedWalls(
                map.width, map.height, CELL.toFloat(),
                isWall = { x, y -> WallShading.isDrawnWall(map.tiles[cellKey(x, y)]?.tileAssetId) },
                isVisible = { x, y -> isDm || map.tiles[cellKey(x, y)]?.isRevealed == true }
            )

            // ---------- Sis: koyu zemin + kareler arasında kesintisiz akan soluk bulutlar ----------
            if (!isDm && !fogPath.isEmpty) {
                clipPath(fogPath) {
                    drawRect(FogDark, Offset.Zero, Size((map.width * CELL).toFloat(), (map.height * CELL).toFloat()))
                    for (y in 0 until map.height) for (x in 0 until map.width) {
                        if (map.tiles[cellKey(x, y)]?.isRevealed == true) continue
                        drawFogClouds(x, y)
                    }
                }
            }

            // ---------- Sis kenarı: açık karelerin sise komşu kenarlarına yumuşak gölge ----------
            if (!isDm) {
                for (y in 0 until map.height) for (x in 0 until map.width) {
                    if (map.tiles[cellKey(x, y)]?.isRevealed != true) continue
                    drawFogEdges(x, y) { nx, ny ->
                        nx in 0 until map.width && ny in 0 until map.height &&
                            map.tiles[cellKey(nx, ny)]?.isRevealed != true
                    }
                }
            }

            // ---------- Geçiş noktaları (yalnızca DM görür) ----------
            if (isDm) {
                map.exits.keys.forEach { key ->
                    key.split("_").mapNotNull { it.toIntOrNull() }.takeIf { it.size == 2 }?.let { (ex, ey) ->
                        drawExitMarker(Offset((ex + 0.5f) * CELL, (ey + 0.5f) * CELL), CELL.toFloat())
                    }
                }
            }

            // ---------- R2: sürüklerken gidilebilen kareler ----------
            val draggingToken = dragId?.let { map.tokens[it] }
            if (draggingToken != null && moveLimit != null) {
                for (y in 0 until map.height) for (x in 0 until map.width) {
                    val d = CombatRules.distance(draggingToken.x, draggingToken.y, x, y)
                    val color = if (d <= moveLimit) Color(0xFF2ECC71) else Color(0xFFE53935)
                    drawRect(
                        color.copy(alpha = if (d <= moveLimit) 0.28f else 0.12f),
                        Offset((x * CELL).toFloat(), (y * CELL).toFloat()),
                        Size(CELL.toFloat(), CELL.toFloat())
                    )
                }
            }

            // ---------- Seçili hücre ----------
            selectedCell?.let { (sx, sy) ->
                drawRect(
                    Color(0xFFFFEB3B),
                    Offset((sx * CELL).toFloat(), (sy * CELL).toFloat()),
                    Size(CELL.toFloat(), CELL.toFloat()),
                    style = Stroke(4f)
                )
            }

            // ---------- Tokenlar ----------
            for ((id, slot) in slots) {
                if (id == dragId) continue // sürüklenen token en üstte ayrıca çizilir
                val token = map.tokens[id] ?: continue
                drawToken(
                    textMeasurer, token, slideAnims[id]?.value ?: slot.center, slot.size,
                    avatar = token.refId?.let { avatarImages[it] } ?: token.templateId?.let { npcImages[it] },
                    mine = id == myUid, faded = token.isHidden, showLabel = slot.alone,
                    down = (token.refId != null && token.refId in downCharacterIds) || token.isNpcDown(),
                    status = statusOf(token, isDm, tokenStatuses)
                )
            }
            dragId?.let { id ->
                val token = map.tokens[id] ?: return@let
                drawToken(
                    textMeasurer, token, dragPos, CELL * SINGLE_SIZE,
                    avatar = token.refId?.let { avatarImages[it] } ?: token.templateId?.let { npcImages[it] },
                    mine = id == myUid, faded = token.isHidden, showLabel = true,
                    status = statusOf(token, isDm, tokenStatuses)
                )
            }
        }
    }
}

/**
 * Token üstündeki can çubuğu / durum rozeti. PC: karakter kâğıdından (herkes görür).
 * NPC: tokendaki can (yalnızca DM görür; oyuncular canavarın canını bilmez).
 */
private fun statusOf(token: Token, isDm: Boolean, characterStatuses: Map<String, TokenStatus>): TokenStatus? {
    if (token.type == TokenType.NPC) {
        val max = token.hpMax ?: return null
        if (!isDm || max <= 0) return null
        return TokenStatus(((token.hpCurrent ?: 0).toFloat() / max).coerceIn(0f, 1f), 0)
    }
    return token.refId?.let { characterStatuses[it] }
}

private val FogDark = Color(0xFF0E0C14)
private val FogLight = Color(0xFF2B2738)

/** Kareye göre sabit "rastgele" sayı (0..1): her cihazda ve her çizimde aynı desen çıksın. */
private fun cellNoise(x: Int, y: Int, salt: Int): Float {
    var h = x * 374761393 + y * 668265263 + salt * 982451653
    h = (h xor (h ushr 13)) * 1274126177
    return ((h xor (h ushr 16)) and 0xFFFF) / 65535f
}

/**
 * Sisli bir karenin iki soluk bulutu. Bulutlar kare sınırında kesilmez (komşu karelere taşar),
 * böylece sis kare kare değil tek parça görünür. Açık karelere taşma, çağıran yerdeki clipPath ile engellenir.
 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawFogClouds(x: Int, y: Int) {
    val c = CELL.toFloat()
    for (k in 0..1) {
        val center = Offset((x + cellNoise(x, y, k)) * c, (y + cellNoise(x, y, k + 7)) * c)
        val radius = c * (0.7f + cellNoise(x, y, k + 13) * 0.5f)
        drawCircle(
            Brush.radialGradient(listOf(FogLight.copy(alpha = 0.38f), Color.Transparent), center, radius),
            radius, center
        )
    }
}

/** Açık bir karenin sisli komşularına bakan kenarlarına içe doğru kararan bir şerit çizer. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawFogEdges(
    x: Int, y: Int, isFog: (Int, Int) -> Boolean
) {
    val c = CELL.toFloat()
    val band = c * 0.3f
    val left = x * c
    val top = y * c
    val shade = listOf(FogDark.copy(alpha = 0.85f), Color.Transparent)
    if (isFog(x - 1, y)) drawRect(
        Brush.horizontalGradient(shade, startX = left, endX = left + band), Offset(left, top), Size(band, c)
    )
    if (isFog(x + 1, y)) drawRect(
        Brush.horizontalGradient(shade, startX = left + c, endX = left + c - band), Offset(left + c - band, top), Size(band, c)
    )
    if (isFog(x, y - 1)) drawRect(
        Brush.verticalGradient(shade, startY = top, endY = top + band), Offset(left, top), Size(c, band)
    )
    if (isFog(x, y + 1)) drawRect(
        Brush.verticalGradient(shade, startY = top + c, endY = top + c - band), Offset(left, top + c - band), Size(c, band)
    )
}

/** Paket D: tokenın üstünde çizilen karakter özeti. */
data class TokenStatus(val hpFraction: Float, val conditionCount: Int)

/**
 * Tokenın üst kenarına ince can çubuğu (yeşil > %50, sarı > %25, kırmızı) ve
 * durum varsa sağ üst köşeye amber renkli sayı rozeti çizer. Ayrıntı karakter kâğıdındadır;
 * bu yalnızca masaya bakınca "kim yaralı, kimde durum var" görülsün diye.
 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawTokenStatus(
    center: Offset, size: Float, status: TokenStatus, alpha: Float
) {
    val half = size / 2f
    val barH = (size * 0.11f).coerceAtLeast(3f)
    val barTop = center.y - half - barH * 0.5f
    val left = center.x - half
    drawRect(Color.Black.copy(alpha = 0.7f * alpha), Offset(left, barTop), Size(size, barH))
    val fill = when {
        status.hpFraction > 0.5f -> Color(0xFF4CAF50)
        status.hpFraction > 0.25f -> Color(0xFFFFC107)
        else -> Color(0xFFE53935)
    }
    if (status.hpFraction > 0f) {
        drawRect(fill.copy(alpha = alpha), Offset(left, barTop), Size(size * status.hpFraction, barH))
    }
    if (status.conditionCount > 0) {
        val r = size * 0.17f
        val c = Offset(center.x + half - r * 0.4f, center.y - half + r * 0.9f)
        drawCircle(Color(0xFFFFB300).copy(alpha = alpha), r, c)
        drawCircle(Color.Black.copy(alpha = 0.6f * alpha), r, c, style = Stroke(1.5f))
        // Sayı yerine nokta işaretleri yazı ölçmeyi gerektirmez; 1-3 durum için 1-3 nokta, fazlası 3 nokta
        val dots = status.conditionCount.coerceAtMost(3)
        val gap = r * 0.55f
        for (i in 0 until dots) {
            val dx = (i - (dots - 1) / 2f) * gap
            drawCircle(Color.Black.copy(alpha = 0.85f * alpha), r * 0.16f, Offset(c.x + dx, c.y))
        }
    }
}

/** Harita açılışta en fazla bu kadar sütun gösterir (kareler küçük kalmasın). */
private const val MAX_VISIBLE_COLUMNS = 8
/** Karede tek token varken boyutu (kare kenarına oranı). */
private const val SINGLE_SIZE = 0.82f

/** Bir tokenın dünya koordinatındaki yeri: merkez + kenar uzunluğu. */
private data class TokenSlot(val center: Offset, val size: Float, val alone: Boolean)

/**
 * Aynı karede birden fazla token varsa onları küçültüp yan yana dizer:
 * 1 token -> tam boy, 2 -> yan yana, 3-4 -> 2x2, 5+ -> 3x3 ızgara.
 */
private fun layoutTokens(tokens: Map<String, Token>, visible: (String, Token) -> Boolean): Map<String, TokenSlot> {
    val result = mutableMapOf<String, TokenSlot>()
    tokens.filter { (id, t) -> visible(id, t) }
        .entries.groupBy { it.value.x to it.value.y }
        .forEach { (cell, entries) ->
            val (cx, cy) = cell
            val sorted = entries.sortedBy { it.key } // her cihazda aynı sıra
            val n = sorted.size
            val cols = when { n == 1 -> 1; n <= 4 -> 2; else -> 3 }
            val rows = if (n == 2) 1 else cols
            val cellW = CELL.toFloat() / cols
            val cellH = CELL.toFloat() / rows
            val size = if (n == 1) CELL * SINGLE_SIZE else min(cellW, cellH) * 0.9f
            sorted.forEachIndexed { i, e ->
                val k = min(i, cols * rows - 1) // 9'dan fazlası son yuvaya biner
                val center = Offset(cx * CELL + (k % cols + 0.5f) * cellW, cy * CELL + (k / cols + 0.5f) * cellH)
                result[e.key] = TokenSlot(center, size, alone = n == 1)
            }
        }
    return result
}

/** Tek bir tokenı çizer: avatar varsa kare resim + renkli çerçeve, yoksa baş harfli daire. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawToken(
    textMeasurer: androidx.compose.ui.text.TextMeasurer,
    token: Token,
    center: Offset,
    size: Float,
    avatar: ImageBitmap?,
    mine: Boolean,
    faded: Boolean,
    showLabel: Boolean,
    down: Boolean = false,
    status: TokenStatus? = null
) {
    val alpha = if (faded || down) 0.4f else 1f
    val color = when {
        down -> Color(0xFF8A8A8A) // R3: HP 0 / Bilinçsiz
        token.type == TokenType.NPC -> Color(0xFFD64545)
        mine -> Color(0xFF2ECC71)
        else -> Color(0xFF3F8EFC)
    }
    val half = size / 2f
    if (avatar != null) {
        // Kare avatar: PNG'nin şeffaf kısımları şeffaf kalır; ince renkli çerçeve kime ait olduğunu gösterir
        drawImage(
            avatar,
            dstOffset = IntOffset((center.x - half).toInt(), (center.y - half).toInt()),
            dstSize = IntSize(size.toInt(), size.toInt()),
            alpha = alpha
        )
        drawRect(color.copy(alpha = alpha), Offset(center.x - half, center.y - half), Size(size, size), style = Stroke(2.5f))
    } else {
        val radius = half * 0.9f
        drawCircle(color.copy(alpha = alpha), radius, center)
        drawCircle(Color.White.copy(alpha = alpha), radius, center, style = Stroke(3f))
        val initial = token.name.trim().take(1).uppercase()
        if (initial.isNotEmpty()) {
            val layout = textMeasurer.measure(
                initial,
                TextStyle(color = Color.White.copy(alpha = alpha), fontSize = (radius * 0.95f).toSp())
            )
            drawText(layout, topLeft = center - Offset(layout.size.width / 2f, layout.size.height / 2f))
        }
    }
    if (status != null) drawTokenStatus(center, size, status, alpha)
    if (showLabel && token.name.isNotBlank()) {
        // Yazı boyu "dünya biriminde" (kare kenarının ~%20'si): ekran yoğunluğundan bağımsız olarak
        // karoyla birlikte büyüyüp küçülür, böylece "Aragorn" gibi isimler "Ar..." diye kesilmez.
        val label = textMeasurer.measure(
            if (!down) token.name else if (token.type == TokenType.NPC) "${token.name} (Yere serildi)" else "${token.name} (Bilinçsiz)",
            TextStyle(color = Color.White.copy(alpha = alpha), fontSize = (CELL * 0.2f).toSp()),
            overflow = TextOverflow.Ellipsis,
            maxLines = 1,
            constraints = Constraints(maxWidth = CELL * 3) // uzun isim komşu karelere taşabilir
        )
        // İsim tokenın hemen altına, okunabilsin diye yarı saydam koyu bir zemin üzerine yazılır
        val topLeft = Offset(center.x - label.size.width / 2f, center.y + half + 1f)
        drawRect(
            Color.Black.copy(alpha = 0.55f * alpha),
            topLeft - Offset(2f, 0f),
            Size(label.size.width + 4f, label.size.height.toFloat())
        )
        drawText(label, topLeft = topLeft)
    }
}
