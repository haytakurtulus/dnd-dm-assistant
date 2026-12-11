package com.example.dnddmasistani.ui.tiles

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.dnddmasistani.data.model.ImageMap
import com.example.dnddmasistani.data.model.TileCell

/**
 * Bir hücreyi çizer: önce zemin karosu, sonra (varsa) üst katman karosu (ör. sandık).
 * Her katman kendi dönüşüyle (90°'lik adımlar) çizilir. Harita editörü ve oyun masası bunu ortak kullanır.
 *
 * @param image karo kimliğinden görsel (bulunamazsa null)
 * @param missing zemin görseli yoksa doldurulacak renk
 */
fun DrawScope.drawTileCell(
    cell: TileCell,
    left: Int,
    top: Int,
    size: Int,
    image: (String) -> ImageBitmap?,
    missing: Color,
    filter: FilterQuality = FilterQuality.Low
) {
    val base = cell.tileAssetId.takeIf { it.isNotBlank() && !ImageMap.isInvisible(it) }?.let(image)
    if (base != null) {
        drawRotated(base, left, top, size, cell.rotation, filter)
    } else if (!ImageMap.isInvisible(cell.tileAssetId)) {
        drawRect(missing, Offset(left.toFloat(), top.toFloat()), androidx.compose.ui.geometry.Size(size.toFloat(), size.toFloat()))
    }
    cell.overlayAssetId?.takeIf { it.isNotBlank() }?.let(image)?.let { overlay ->
        drawRotated(overlay, left, top, size, cell.overlayRotation, filter)
    }
}

/** Görseli kare içine çizer; [quarterTurns] kadar saat yönünde 90° döndürür. */
fun DrawScope.drawRotated(
    img: ImageBitmap,
    left: Int,
    top: Int,
    size: Int,
    quarterTurns: Int,
    filter: FilterQuality = FilterQuality.Low
) {
    val q = ((quarterTurns % 4) + 4) % 4
    val draw: DrawScope.() -> Unit = {
        drawImage(img, dstOffset = IntOffset(left, top), dstSize = IntSize(size, size), filterQuality = filter)
    }
    if (q == 0) draw() else rotate(90f * q, pivot = Offset(left + size / 2f, top + size / 2f)) { draw() }
}

/** Geçiş noktası işareti: mavi halka + sağa ok (editör ve DM masası). [cell] kare boyutu. */
fun DrawScope.drawExitMarker(center: Offset, cell: Float) {
    val r = cell * 0.3f
    drawCircle(Color(0xCC2F80ED), r, center)
    drawCircle(Color.White, r, center, style = androidx.compose.ui.graphics.drawscope.Stroke(cell * 0.05f))
    val w = cell * 0.05f
    drawLine(Color.White, center + Offset(-r * 0.5f, 0f), center + Offset(r * 0.5f, 0f), w)
    drawLine(Color.White, center + Offset(r * 0.5f, 0f), center + Offset(r * 0.1f, -r * 0.4f), w)
    drawLine(Color.White, center + Offset(r * 0.5f, 0f), center + Offset(r * 0.1f, r * 0.4f), w)
}
