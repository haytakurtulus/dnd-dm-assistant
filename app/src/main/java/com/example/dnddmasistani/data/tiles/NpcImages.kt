package com.example.dnddmasistani.data.tiles

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

/**
 * Hazır NPC şablonlarının isteğe bağlı token görselleri: `assets/npc/<şablon id>.png` (ör. npc/goblin.png).
 * Dosya yoksa null döner ve token baş harfle çizilir. Görseller `tools/make_npc_tokens.py` ile hazırlanır;
 * bu klasöre konunca kod değişikliği olmadan masada ve "Hazır yaratıklar" listesinde görünür.
 * (Resmi D&D görselleri telifli olduğu için kullanılmaz.)
 */
object NpcImages {
    private val cache = LruCache<String, ImageBitmap>(64)
    private val missing = mutableSetOf<String>()

    fun load(context: Context, templateId: String): ImageBitmap? {
        cache.get(templateId)?.let { return it }
        if (templateId in missing) return null
        val bitmap = try {
            context.assets.open("npc/$templateId.png").use { BitmapFactory.decodeStream(it) }
        } catch (e: Exception) {
            null
        }
        if (bitmap == null) {
            missing += templateId
            return null
        }
        return bitmap.asImageBitmap().also { cache.put(templateId, it) }
    }
}
