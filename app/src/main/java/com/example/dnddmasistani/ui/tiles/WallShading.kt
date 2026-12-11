package com.example.dnddmasistani.ui.tiles

import androidx.compose.ui.geometry.Offset
import com.example.dnddmasistani.data.model.ImageMap
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope

/**
 * Duvarları "yükseltilmiş" gösterme.
 *
 * Kuşbakışı haritada her karo aynı düzlemde çizildiği için duvar resmi ne kadar iyi olursa olsun
 * zemin gibi görünür. Gözü "bu yüksek" diye ikna eden şey gölge ve ışıktır. Bu yüzden duvar karolarının
 * üstüne, resimden bağımsız olarak (yer tutucu karolar da, SD ile üretilecek karolar da) şunlar çizilir:
 *  1) Düşen gölge: ışık sol üstten gelir; duvarın sağındaki ve altındaki zemin karelerine yumuşak gölge.
 *  2) Kenar ışığı: duvarın zemine bakan üst/sol kenarı açık, alt/sağ kenarı koyu çizgi (kabartma etkisi).
 *  3) Bitişik duvarlar arasında çizgi yok: yan yana duvarlar tek parça duvar hattı gibi görünür.
 *
 * Yalnızca çizimdir; oyuncunun duvara çıkamaması BoardViewModel.onTokenDropped'da denetlenir.
 */
object WallShading {
    /** Karo kataloğunda duvarlar `duvar/` klasöründedir (ör. "duvar/kale_01"). */
    fun isWall(tileAssetId: String?): Boolean = tileAssetId?.startsWith("duvar/") == true

    /** Gölgeli çizilen duvar mı? Görselden haritanın görünmez duvarları çizilmez (görselde zaten duvar var). */
    fun isDrawnWall(tileAssetId: String?): Boolean = isWall(tileAssetId) && !ImageMap.isInvisible(tileAssetId)
}

private val Shadow = Color.Black
private val Light = Color(0xFFFFF3D6)

/**
 * [width] x [height] ızgaradaki duvarları gölgeler. [cell] bir karenin piksel/dünya boyutu.
 * [isWall] o karede duvar var mı; [isVisible] o kare çizilecek mi (oyuncu sisindeki duvarlar
 * gölge düşürmez, yoksa sisin arkasında duvar olduğu belli olurdu).
 */
fun DrawScope.drawRaisedWalls(
    width: Int,
    height: Int,
    cell: Float,
    isWall: (Int, Int) -> Boolean,
    isVisible: (Int, Int) -> Boolean = { _, _ -> true }
) {
    fun inside(x: Int, y: Int) = x in 0 until width && y in 0 until height
    fun wallAt(x: Int, y: Int) = inside(x, y) && isWall(x, y)

    val shadowLen = cell * 0.38f
    val shadowColors = listOf(Shadow.copy(alpha = 0.6f), Color.Transparent)

    // 1) Düşen gölge (önce çizilir ki kenar ışıkları üstte kalsın)
    for (y in 0 until height) for (x in 0 until width) {
        if (!isWall(x, y) || !isVisible(x, y)) continue
        val left = x * cell
        val top = y * cell
        val right = left + cell
        val bottom = top + cell
        val noRight = inside(x + 1, y) && !wallAt(x + 1, y)
        val noBelow = inside(x, y + 1) && !wallAt(x, y + 1)
        if (noRight) {
            drawRect(
                Brush.horizontalGradient(shadowColors, startX = right, endX = right + shadowLen),
                Offset(right, top + cell * 0.12f), Size(shadowLen, cell * 0.88f)
            )
        }
        if (noBelow) {
            drawRect(
                Brush.verticalGradient(shadowColors, startY = bottom, endY = bottom + shadowLen),
                Offset(left + cell * 0.12f, bottom), Size(cell * 0.88f, shadowLen)
            )
        }
        // Sağ alt köşe: iki gölge birleşsin, köşede boşluk kalmasın
        if (inside(x + 1, y + 1) && !wallAt(x + 1, y + 1) && (noRight || noBelow)) {
            drawRect(
                Brush.radialGradient(shadowColors, center = Offset(right, bottom), radius = shadowLen),
                Offset(right, bottom), Size(shadowLen, shadowLen)
            )
        }
    }

    // 2) Duvarın üst yüzeyi: hafif ışık (üst) -> gölge (alt) geçişi + zemine bakan kenarlarda kabartma
    val edge = cell * 0.07f
    for (y in 0 until height) for (x in 0 until width) {
        if (!isWall(x, y) || !isVisible(x, y)) continue
        val left = x * cell
        val top = y * cell
        drawRect(
            Brush.verticalGradient(
                listOf(Light.copy(alpha = 0.10f), Color.Transparent, Shadow.copy(alpha = 0.18f)),
                startY = top, endY = top + cell
            ),
            Offset(left, top), Size(cell, cell)
        )
        if (!wallAt(x, y - 1)) drawRect(Light.copy(alpha = 0.45f), Offset(left, top), Size(cell, edge))
        if (!wallAt(x - 1, y)) drawRect(Light.copy(alpha = 0.30f), Offset(left, top), Size(edge, cell))
        if (!wallAt(x, y + 1)) drawRect(Shadow.copy(alpha = 0.65f), Offset(left, top + cell - edge), Size(cell, edge))
        if (!wallAt(x + 1, y)) drawRect(Shadow.copy(alpha = 0.55f), Offset(left + cell - edge, top), Size(edge, cell))
    }
}
