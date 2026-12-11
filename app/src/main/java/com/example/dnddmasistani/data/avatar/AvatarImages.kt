package com.example.dnddmasistani.data.avatar

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.ByteArrayOutputStream

/**
 * Karakter avatarları (kullanıcı isteğiyle eklendi, 2026-11-25).
 *
 * Firebase Storage kullanmıyoruz (Spark planı). Bu yüzden avatar 128x128 PNG'ye küçültülüp
 * Base64 metin olarak `characters/{id}.avatarBase64` alanında tutulur (~20-80 KB).
 * PNG olduğu için şeffaf arka planlı avatarlar masada düzgün görünür.
 */
object AvatarImages {

    const val SIZE = 128

    /** Base64 -> çizilebilir resim. Aynı metin tekrar tekrar çözülmesin diye önbellekli. */
    private val cache = LruCache<Int, ImageBitmap>(32)

    /** Galeriden seçilen görseli: ortadan kare kırp -> 128x128 ölçekle -> PNG -> Base64. */
    fun encodeFromUri(context: Context, uri: Uri): String {
        // Önce yalnızca boyutu oku, büyük fotoğrafları bellekte küçültülmüş aç
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (minOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= SIZE) sample *= 2
        val source = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: error("Görsel açılamadı.")

        return encodeBitmap(source)
    }

    /** Uygulamayla gelen hazır avatarlar: assets/avatars klasöründeki PNG dosya adları. */
    fun listBuiltIn(context: Context): List<String> =
        context.assets.list("avatars").orEmpty().filter { it.endsWith(".png") }.sorted()

    /** Hazır avatarı küçük resim olarak açar (seçim listesinde göstermek için). */
    fun loadBuiltIn(context: Context, fileName: String): ImageBitmap? = runCatching {
        context.assets.open("avatars/$fileName").use { BitmapFactory.decodeStream(it) }?.asImageBitmap()
    }.getOrNull()

    /** Hazır avatarı karaktere yazılacak Base64'e çevirir (galeriden seçilenle aynı biçim). */
    fun encodeFromAsset(context: Context, fileName: String): String {
        val source = context.assets.open("avatars/$fileName").use { BitmapFactory.decodeStream(it) }
            ?: error("Avatar açılamadı.")
        return encodeBitmap(source)
    }

    /** Ortadan kare kırp -> 128x128 -> PNG -> Base64. */
    private fun encodeBitmap(source: Bitmap): String {
        val side = minOf(source.width, source.height)
        val square = Bitmap.createBitmap(source, (source.width - side) / 2, (source.height - side) / 2, side, side)
        val scaled = Bitmap.createScaledBitmap(square, SIZE, SIZE, true)
        val bytes = ByteArrayOutputStream().use { out ->
            scaled.compress(Bitmap.CompressFormat.PNG, 100, out)
            out.toByteArray()
        }
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    /** Base64 metni resme çevirir; bozuksa null. */
    fun decode(base64: String?): ImageBitmap? {
        if (base64.isNullOrBlank()) return null
        val key = base64.hashCode()
        cache.get(key)?.let { return it }
        return runCatching {
            val bytes = Base64.decode(base64, Base64.NO_WRAP)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }.getOrNull()?.also { cache.put(key, it) }
    }
}
