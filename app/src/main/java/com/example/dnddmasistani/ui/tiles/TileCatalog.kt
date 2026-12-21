package com.example.dnddmasistani.ui.tiles

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.platform.LocalContext
import com.example.dnddmasistani.data.local.AppDatabase
import com.example.dnddmasistani.data.tiles.TileImages
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

/*
 * M1 — Karo kataloğu.
 *
 * Hazır karolar assets/tiles/<tür>/<varyant>.png klasör yapısından OTOMATİK okunur.
 * Yani yeni karo eklemek için kod yazmaya gerek yok: PNG'yi doğru klasöre koymak yeter.
 * Özel karolar (M3) Room'dan okunur ve "Özel" türü altında listelenir.
 */

/** Bir karo çeşidi. assetId: haritaya yazılan kimlik ("zemin/tas_01" veya "custom/<uuid>"). */
data class TileVariant(val assetId: String, val label: String)

/** Bir karo türü ve altındaki varyantlar. */
data class TileCategory(val id: String, val label: String, val variants: List<TileVariant>)

object TileCatalog {

    const val CUSTOM_CATEGORY_ID = "custom"

    /** Klasör adı -> arayüzde gösterilen Türkçe ad. Listede olmayan klasörler baş harfi büyütülerek gösterilir. */
    private val categoryLabels = linkedMapOf(
        "zemin" to "Zemin",
        "duvar" to "Duvar",
        "su" to "Su",
        "orman" to "Orman",
        "kapi" to "Kapı",
        "esya" to "Eşya"
    )

    /** Hazır karoları + özel karoları birlikte yayınlar (özel karo eklenince liste kendiliğinden güncellenir). */
    fun observe(context: Context): Flow<List<TileCategory>> {
        val appContext = context.applicationContext
        return AppDatabase.get(appContext).customTileDao().observeAll()
            .map { customs ->
                val list = loadBuiltIn(appContext).toMutableList()
                if (customs.isNotEmpty()) {
                    list += TileCategory(
                        id = CUSTOM_CATEGORY_ID,
                        label = "Özel",
                        variants = customs.map { TileVariant(TileImages.customTileAssetId(it.id), it.name) }
                    )
                }
                list
            }
            .flowOn(Dispatchers.IO)
    }

    /** assets/tiles altındaki klasörleri ve .png dosyalarını okur. */
    private fun loadBuiltIn(context: Context): List<TileCategory> {
        val folders = context.assets.list("tiles")?.toList().orEmpty()
        // Bilinen türler önce (sabit sırayla), bilinmeyenler sonra alfabetik
        val ordered = categoryLabels.keys.filter { it in folders } + folders.filter { it !in categoryLabels }.sorted()

        return ordered.mapNotNull { folder ->
            val files = context.assets.list("tiles/$folder")?.filter { it.endsWith(".png") }?.sorted().orEmpty()
            if (files.isEmpty()) null
            else TileCategory(
                id = folder,
                label = categoryLabels[folder] ?: prettify(folder),
                variants = files.map { file ->
                    val name = file.removeSuffix(".png")
                    TileVariant(assetId = "$folder/$name", label = prettify(name))
                }
            )
        }
    }

    /** Dosya adları ASCII; ekranda doğru Türkçe yazılsın diye bilinen kelimeler düzeltilir. */
    private val turkishWords = mapOf(
        "tas" to "taş", "agac" to "ağaç", "calilik" to "çalılık", "sig" to "sığ",
        "tugla" to "tuğla", "ahsap" to "ahşap", "cift" to "çift", "fiski" to "fıçı",
        "mesale" to "meşale", "sandik" to "sandık", "kalin" to "kalın", "esya" to "eşya", "kapi" to "kapı",
        "kok" to "kök", "kafatasi" to "kafatası", "parmaklik" to "parmaklık", "run" to "rün",
        "bataklik" to "bataklık", "kul" to "kül", "curuk" to "çürük", "olu" to "ölü",
        "orumcek" to "örümcek", "agi" to "ağı", "tasi" to "taşı"
    )

    /** "tas_01" -> "Taş 01" */
    private fun prettify(name: String): String =
        name.split('_').joinToString(" ") { turkishWords[it] ?: it }
            .replaceFirstChar { it.titlecase(java.util.Locale.forLanguageTag("tr")) }
}

/** Bir karonun küçük resmini çizer (bulunamazsa gri kare). Pikselli görünüm için filtre kapalı. */
@Composable
fun TileThumb(tileAssetId: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val bitmap = remember(tileAssetId) { TileImages.load(context, tileAssetId) }
    if (bitmap != null) {
        Image(bitmap = bitmap, contentDescription = null, modifier = modifier, filterQuality = FilterQuality.None)
    } else {
        Box(modifier.background(Color.Gray))
    }
}
