package com.example.dnddmasistani.data.repository

import android.content.Context
import com.example.dnddmasistani.data.local.AppDatabase
import com.example.dnddmasistani.data.local.LocalMapEntity
import com.example.dnddmasistani.data.model.GameMap
import com.example.dnddmasistani.data.model.TileCell
import com.example.dnddmasistani.data.tiles.MapImages
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import java.util.UUID

/**
 * M2 — DM'in cihazındaki harita kütüphanesi (Room).
 *
 * SÖZLEŞME: M4 (lobi) bu sınıfın observeMaps() ve getMap() fonksiyonlarını kullanarak
 * DM'in seçtiği haritayı Firestore'daki lobiye kopyalar. Bu iki fonksiyonun imzası
 * değiştirilmemeli. Sahibi: map-tile-agent (yeni fonksiyon ekleyebilir).
 */
class LocalMapRepository(private val context: Context) {

    private val dao = AppDatabase.get(context).localMapDao()
    private val json = Json { ignoreUnknownKeys = true }

    fun observeMaps(): Flow<List<GameMap>> =
        dao.observeAll().map { list -> list.map { it.toGameMap() } }

    suspend fun getMap(id: String): GameMap? = dao.getById(id)?.toGameMap()

    /** Kaydeder ve haritanın id'sini döndürür (id boşsa yeni id üretir). */
    suspend fun saveMap(map: GameMap): String {
        val id = map.id.ifBlank { UUID.randomUUID().toString() }
        dao.upsert(
            LocalMapEntity(
                id = id,
                title = map.title,
                width = map.width,
                height = map.height,
                tilesJson = json.encodeToString(map.tiles),
                updatedAt = System.currentTimeMillis(),
                startCell = map.startCell,
                exitsJson = if (map.exits.isEmpty()) null else json.encodeToString(map.exits),
                imageId = map.imageId
            )
        )
        return id
    }

    suspend fun copyMap(id: String): String? {
        val original = getMap(id) ?: return null
        return saveMap(original.copy(id = "", title = "${original.title} (Kopya)"))
    }

    /** Haritayı siler; görselini başka harita (kopyası) kullanmıyorsa dosyasını da siler. */
    suspend fun deleteMap(id: String) {
        val imageId = dao.getById(id)?.imageId
        dao.deleteById(id)
        if (imageId != null && dao.countWithImage(imageId) == 0) MapImages.delete(context, imageId)
    }

    private fun LocalMapEntity.toGameMap() = GameMap(
        id = id,
        title = title,
        width = width,
        height = height,
        tiles = json.decodeFromString<Map<String, TileCell>>(tilesJson),
        startCell = startCell,
        exits = exitsJson?.let { json.decodeFromString<Map<String, String>>(it) } ?: emptyMap(),
        imageId = imageId
    )
}
