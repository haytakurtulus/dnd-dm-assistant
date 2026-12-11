package com.example.dnddmasistani.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/*
 * Room tabloları (yalnızca bu cihazda saklanan veriler).
 * Firestore'a gitmeyen her şey burada: DM'in harita kütüphanesi, özel karolar, zar geçmişi.
 */

/**
 * M2 — DM'in harita kütüphanesindeki bir harita.
 * tilesJson: Map<String, TileCell> nesnesinin JSON hali (LocalMapRepository çevirir).
 * Tokenlar yerelde tutulmaz; tokenlar yalnızca lobideki canlı haritada vardır.
 */
@Entity(tableName = "local_maps")
data class LocalMapEntity(
    @PrimaryKey val id: String,
    val title: String,
    val width: Int,
    val height: Int,
    val tilesJson: String,
    val updatedAt: Long,
    /** Başlangıç noktası ("x_y"), yoksa null. */
    val startCell: String? = null,
    /** Geçiş noktaları JSON ("x_y" -> hedef harita id), yoksa null. */
    val exitsJson: String? = null,
    /** Görselden harita: görselin kimliği, yoksa null. */
    val imageId: String? = null
)

/**
 * M3 — İçe aktarılmış özel karo. Görsel dosyası: filesDir/custom_tiles/<id>.png
 * (bkz. TileImages.customTileFile). tileAssetId = "custom/<id>".
 */
@Entity(tableName = "custom_tiles")
data class CustomTileEntity(
    @PrimaryKey val id: String,
    val name: String,
    val createdAt: Long
)

/** M8 — Zar geçmişi. source: "SANAL", "SALLAMA" veya "ELLE". */
@Entity(tableName = "dice_rolls")
data class DiceRollEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val diceType: String,
    val result: Int,
    val source: String,
    val createdAt: Long,
    /** Döküm, ör. "[4, 5] + Güç +2 = 11". Eski kayıtlarda boş. */
    val detail: String = ""
)
