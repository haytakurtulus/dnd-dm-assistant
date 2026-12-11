package com.example.dnddmasistani.data.model

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max

/**
 * Otomatik görüş (paylaşılan sis): bir oyuncu tokenının çevresinde [RADIUS] kare içindeki, arada duvar
 * ya da kapı olmayan kareler görünür olur. Açılan kareler açık kalır ve TÜM oyunculara görünür
 * (grup ortak görür; kişisel görüş alanı yok).
 *
 * Hesap DM cihazında yapılır (tetikleyiciler gibi istemci taraflı, sunucu yok) ve yalnızca yeni açılan
 * kareler tek bir Firestore güncellemesiyle yazılır.
 *
 * Yöntem (görüş hattı): token karesinin ortasından hedef karenin ortasına bir çizgi çekilir; çizgi
 * üzerindeki ara karelerden biri görüşü kesiyorsa (duvar/kapı) hedef görünmez. Hedefin kendisi duvar
 * olabilir: duvarın yüzü görünür.
 */
object Vision {

    /** Görüş yarıçapı (kare). */
    const val RADIUS = 6

    /** Görüşü kesen karolar: duvarlar ve (kapalı sayılan) kapılar. Kapıdan bakmak için kapının üstüne gelinir. */
    fun blocksSight(cell: TileCell?): Boolean {
        val id = cell?.tileAssetId ?: return false
        return id.startsWith("duvar/") || id.startsWith("kapi/")
    }

    /** (fx, fy) karesinden görünen, haritada karosu olan karelerin anahtarları ("x_y"). */
    fun visibleCells(map: GameMap, fx: Int, fy: Int, radius: Int = RADIUS): Set<String> {
        val result = mutableSetOf<String>()
        val r2 = (radius + 0.5) * (radius + 0.5)
        for (ty in (fy - radius)..(fy + radius)) for (tx in (fx - radius)..(fx + radius)) {
            if (tx !in 0 until map.width || ty !in 0 until map.height) continue
            val dx = tx - fx
            val dy = ty - fy
            if (dx * dx + dy * dy > r2) continue // yuvarlak görüş alanı
            val key = cellKey(tx, ty)
            if (map.tiles[key] == null) continue // karo yok: açılacak bir şey yok
            if (hasLineOfSight(map, fx, fy, tx, ty)) result += key
        }
        return result
    }

    /** İki karenin ortaları arasındaki çizgi, aradaki bir duvar/kapı tarafından kesiliyor mu? */
    fun hasLineOfSight(map: GameMap, fx: Int, fy: Int, tx: Int, ty: Int): Boolean {
        val steps = ceil(max(abs(tx - fx), abs(ty - fy)) * 4.0).toInt()
        if (steps == 0) return true
        for (i in 1 until steps) {
            val t = i.toDouble() / steps
            val cx = floor(fx + 0.5 + (tx - fx) * t).toInt()
            val cy = floor(fy + 0.5 + (ty - fy) * t).toInt()
            if ((cx == fx && cy == fy) || (cx == tx && cy == ty)) continue
            if (blocksSight(map.tiles[cellKey(cx, cy)])) return false
        }
        return true
    }
}
