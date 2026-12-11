package com.example.dnddmasistani.data.tiles

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File

/**
 * ORTAK (M0) — tileAssetId -> görsel çözücü. Harita editörü (M2) ve oyun masası (M5)
 * karoları buradan çizer.
 *
 * tileAssetId biçimi:
 *  - Hazır karo:  "<tür>/<varyant>"  -> app/src/main/assets/tiles/<tür>/<varyant>.png
 *                 örn. "zemin/tas_01" -> assets/tiles/zemin/tas_01.png
 *  - Özel karo:   "custom/<uuid>"    -> filesDir/custom_tiles/<uuid>.png
 *
 * Görseller bellekte önbelleklenir; Compose çizimi sırasında tekrar tekrar diskten okunmaz.
 */
object TileImages {

    const val CUSTOM_PREFIX = "custom/"
    private const val ASSET_ROOT = "tiles"
    private const val CUSTOM_DIR = "custom_tiles"

    private val cache = LruCache<String, ImageBitmap>(200)

    fun isCustom(tileAssetId: String) = tileAssetId.startsWith(CUSTOM_PREFIX)

    fun customId(tileAssetId: String) = tileAssetId.removePrefix(CUSTOM_PREFIX)

    fun customTileAssetId(customId: String) = CUSTOM_PREFIX + customId

    /** Özel karonun cihazdaki dosyası (var olmayabilir). */
    fun customTileFile(context: Context, customId: String): File =
        File(File(context.filesDir, CUSTOM_DIR).apply { mkdirs() }, "$customId.png")

    /** Özel karo görselini (PNG/WEBP bayt dizisi) diske yazar. M3 içe aktarma ve M5 indirme kullanır. */
    fun saveCustomTileBytes(context: Context, customId: String, bytes: ByteArray) {
        customTileFile(context, customId).writeBytes(bytes)
        cache.remove(customTileAssetId(customId))
    }

    /**
     * Görseli yükler. Bulunamazsa null döner (çağıran taraf gri bir kare çizebilir).
     * Diskten okuduğu için çağrıyı ana iş parçacığı dışında (Dispatchers.IO) yapmak
     * en iyisidir; küçük görsellerde ana iş parçacığında da kabul edilebilir.
     */
    fun load(context: Context, tileAssetId: String): ImageBitmap? {
        if (tileAssetId.isBlank()) return null
        cache.get(tileAssetId)?.let { return it }

        val bitmap = try {
            if (isCustom(tileAssetId)) {
                val file = customTileFile(context, customId(tileAssetId))
                if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
            } else {
                context.assets.open("$ASSET_ROOT/$tileAssetId.png").use { BitmapFactory.decodeStream(it) }
            }
        } catch (e: Exception) {
            null
        }

        return bitmap?.asImageBitmap()?.also { cache.put(tileAssetId, it) }
    }
}
