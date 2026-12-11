package com.example.dnddmasistani.data.repository

import com.example.dnddmasistani.data.model.GameMap
import com.example.dnddmasistani.data.model.TileCell
import com.example.dnddmasistani.data.model.cellKey

/**
 * Örnek Macera: iki küçük, birbirine bağlı harita (demo ve ilk deneme için).
 *  1) "Örnek 1 – Kırık Kupa Hanı": tahta zeminli han salonu, masalar, fıçılar, meşaleler.
 *     Sağ duvardaki mahzen kapısı → 2. haritaya geçiş.
 *  2) "Örnek 2 – Han Mahzeni": taş zindan, sığ su birikintisi, köşede sandık.
 * Sabit kimlikler kullanılır: tekrar eklemek kopya üretmez, haritaları ilk hâline döndürür.
 * Gizli NPC ve tetikleyici lobiye özel olduğu için (dmSecrets) masada Gizli Panel'den eklenir.
 */
object SampleAdventure {
    const val TAVERN_ID = "ornek_han"
    const val CELLAR_ID = "ornek_mahzen"

    fun maps(): List<GameMap> = listOf(tavern(), cellar())

    private fun tavern(): GameMap {
        val w = 12
        val h = 9
        val tiles = mutableMapOf<String, TileCell>()
        for (y in 0 until h) for (x in 0 until w) {
            val border = x == 0 || y == 0 || x == w - 1 || y == h - 1
            tiles[cellKey(x, y)] = TileCell(if (border) "duvar/ahsap_01" else "zemin/tahta_01")
        }
        // Ön kapı (sol) ve mahzen kapısı (sağ)
        tiles[cellKey(0, 4)] = TileCell("kapi/ahsap_01", rotation = 1)
        tiles[cellKey(w - 1, 6)] = TileCell("kapi/demir_01", rotation = 1)
        // Masalar, fıçılar, meşaleler (üst katman)
        fun put(x: Int, y: Int, id: String, rot: Int = 0) {
            tiles[cellKey(x, y)] = tiles.getValue(cellKey(x, y)).copy(overlayAssetId = id, overlayRotation = rot)
        }
        put(3, 2, "esya/masa_01"); put(6, 2, "esya/masa_01"); put(3, 6, "esya/masa_01", 1); put(6, 6, "esya/masa_01", 1)
        put(9, 1, "esya/fiski_01"); put(10, 1, "esya/fiski_01"); put(10, 2, "esya/fiski_01")
        put(1, 1, "esya/mesale_01"); put(1, 7, "esya/mesale_01"); put(9, 7, "esya/mesale_01")
        return GameMap(
            id = TAVERN_ID, title = "Örnek 1 – Kırık Kupa Hanı", width = w, height = h, tiles = tiles,
            startCell = cellKey(1, 4),
            exits = mapOf(cellKey(w - 1, 6) to CELLAR_ID)
        )
    }

    private fun cellar(): GameMap {
        val w = 12
        val h = 10
        val tiles = mutableMapOf<String, TileCell>()
        for (y in 0 until h) for (x in 0 until w) {
            val border = x == 0 || y == 0 || x == w - 1 || y == h - 1
            tiles[cellKey(x, y)] = TileCell(if (border) "duvar/kale_01" else "zemin/tas_01")
        }
        // İç duvar: odayı ikiye böler, ortada geçit
        for (y in 1 until h - 1) if (y != 5) tiles[cellKey(6, y)] = TileCell("duvar/tugla_01")
        // Sığ su birikintisi ve köşede sandık
        for ((x, y) in listOf(8 to 2, 9 to 2, 8 to 3, 9 to 3, 10 to 3)) tiles[cellKey(x, y)] = TileCell("su/sig_01")
        tiles[cellKey(10, 8)] = tiles.getValue(cellKey(10, 8)).copy(overlayAssetId = "esya/sandik_01", overlayRotation = 3)
        tiles[cellKey(1, 1)] = tiles.getValue(cellKey(1, 1)).copy(overlayAssetId = "esya/mesale_01")
        // Merdiven yerine giriş kapısı
        tiles[cellKey(0, 5)] = TileCell("kapi/demir_01", rotation = 1)
        return GameMap(
            id = CELLAR_ID, title = "Örnek 2 – Han Mahzeni", width = w, height = h, tiles = tiles,
            startCell = cellKey(1, 5)
        )
    }
}
