package com.example.dnddmasistani.data.tiles

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.media.ExifInterface
import android.net.Uri
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * Görselden harita: seçilen görseli okuma, ızgaraya göre kırpma, sıkıştırma ve cihazda saklama.
 * Dosya: filesDir/map_images/<imageId>.jpg. Kaydedilen görsel ızgarayla birebir aynı alanı kaplar,
 * bu yüzden çizerken hizalama hesabı gerekmez.
 */
object MapImages {

    /** Base64 hâli ~700 KB tutar; Firestore'un 1 MB belge sınırının ve kuraldaki sınırın altında kalır. */
    const val MAX_BYTES = 520_000
    private const val MAX_SIDE = 1800

    private val cache = LruCache<String, ImageBitmap>(2)

    fun file(context: Context, imageId: String): File =
        File(File(context.filesDir, "map_images").apply { mkdirs() }, "$imageId.jpg")

    /** Önce geçici dosyaya yazılır: yarım kalan indirme bozuk görsel bırakmasın. */
    fun save(context: Context, imageId: String, bytes: ByteArray) {
        val target = file(context, imageId)
        val temp = File(target.path + ".tmp")
        temp.writeBytes(bytes)
        target.delete()
        check(temp.renameTo(target)) { "Harita görseli kaydedilemedi." }
        cache.remove(imageId)
    }

    fun delete(context: Context, imageId: String) {
        file(context, imageId).delete()
        cache.remove(imageId)
    }

    /** Diskten okur (Dispatchers.IO'da çağır). Dosya yoksa null. */
    fun load(context: Context, imageId: String): ImageBitmap? {
        cache.get(imageId)?.let { return it }
        val f = file(context, imageId)
        if (!f.exists()) return null
        return BitmapFactory.decodeFile(f.path)?.asImageBitmap()?.also { cache.put(imageId, it) }
    }

    /**
     * Görselin ızgara altında kalan kısmını keser. [originX]/[originY]: ızgaranın sol üst köşesi,
     * [cell]: bir karenin kenarı (ikisi de kaynak görselin pikseli). Görselin dışında kalan yer koyu kalır.
     */
    fun crop(src: Bitmap, originX: Float, originY: Float, cell: Float, cols: Int, rows: Int): Bitmap {
        val cellPx = minOf(cell, MAX_SIDE.toFloat() / maxOf(cols, rows)).coerceAtLeast(16f).toInt()
        val out = Bitmap.createBitmap(cols * cellPx, rows * cellPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(0xFF1B1B22.toInt())
        val s = cellPx / cell
        val dst = RectF(-originX * s, -originY * s, (src.width - originX) * s, (src.height - originY) * s)
        canvas.drawBitmap(src, null, dst, Paint(Paint.FILTER_BITMAP_FLAG))
        return out
    }

    /** JPEG'e çevirir; sınırı aşıyorsa önce kaliteyi, yetmezse boyutu düşürür. */
    fun compress(bitmap: Bitmap): ByteArray {
        var current = bitmap
        while (true) {
            for (quality in listOf(90, 80, 70, 60)) {
                val out = ByteArrayOutputStream()
                current.compress(Bitmap.CompressFormat.JPEG, quality, out)
                if (out.size() <= MAX_BYTES) return out.toByteArray()
            }
            current = Bitmap.createScaledBitmap(
                current, (current.width * 0.8f).toInt(), (current.height * 0.8f).toInt(), true
            )
        }
    }

    /** Galeriden seçilen görseli okur: uzun kenarı [maxSide]'ı aşmayacak şekilde küçültür, EXIF'e göre döndürür. */
    fun decodeUri(context: Context, uri: Uri, maxSide: Int): Bitmap? = try {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > maxSide) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val raw = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }

        // Telefon fotoğrafları yan kaydedilebilir
        val orientation = resolver.openInputStream(uri)?.use {
            ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        } ?: ExifInterface.ORIENTATION_NORMAL
        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (raw != null && degrees != 0f) {
            Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, Matrix().apply { postRotate(degrees) }, true)
        } else raw
    } catch (e: Exception) {
        null
    }
}
