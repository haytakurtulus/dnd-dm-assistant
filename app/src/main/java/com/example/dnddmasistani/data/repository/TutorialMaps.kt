package com.example.dnddmasistani.data.repository

import com.example.dnddmasistani.data.model.GameMap
import com.example.dnddmasistani.data.model.TileCell
import com.example.dnddmasistani.data.model.cellKey

/**
 * Eğitim haritaları: yeni başlayan bir grubun ilk oturumu için iki bağlı harita.
 * Haritalar metin olarak çizilir: her satır bir ızgara satırı, her harf bir karo (aşağıdaki lejant).
 * Böylece harita kodu okuyarak görülebilir ve kolayca değiştirilebilir.
 *
 *  1) "Eğitim 1 – Orman Yolu": sol kenardan başlayan patika, ormanla çevrili açıklık, nehir ve sığ geçit,
 *     sağda kulübe (kapı, sandık). Öğrettikleri: hareket ve hız, orman/su kareleri, kapıdan girme,
 *     otomatik görüşte duvar/kapı arkasının görünmemesi. Kulübenin arka kapısı → 2. harita.
 *  2) "Eğitim 2 – Unutulmuş Mahzen": taş zindan; giriş odası, ortada su birikintili salon,
 *     gizli kapının ardında hazine odası, aşağıda iki oda. Öğrettikleri: kapılar, sis, gizli kapı,
 *     tetikleyici ve gizli NPC (DM masada Gizli Panel'den ekler), savaş sırası.
 * Sabit kimlikler kullanılır: tekrar eklemek kopya üretmez, haritaları ilk hâline döndürür.
 */
object TutorialMaps {
    const val FOREST_ID = "egitim_orman"
    const val CRYPT_ID = "egitim_mahzen"

    fun maps(): List<GameMap> = listOf(forest(), crypt())

    /** Harf → karo. Boşluk yok; her satır haritanın genişliği kadar harf içerir. */
    private val FOREST_LEGEND = mapOf(
        'T' to "orman/kalin",   // sık orman
        'a' to "orman/agac",    // tek ağaç
        'c' to "orman/calilik", // çalılık
        '.' to "zemin/toprak",
        ':' to "zemin/kum",     // patika
        'S' to "zemin/toprak",  // başlangıç
        '~' to "su/derin",
        '-' to "su/sig",        // sığ geçit
        '#' to "duvar/ahsap",
        '=' to "zemin/tahta",
        'D' to "kapi/ahsap",
        'M' to "kapi/demir"     // kulübenin arka kapısı: mahzene geçiş
    )

    private val FOREST = listOf(
        "TTTTTTTTT~~TTTTT",
        "Tc..a....~~TTTTT",
        "T..c.....~~#####",
        "T.......c~~#===#",
        "S::::....~~#===M",
        ":...::::.--D===#",
        "T.c...a::--#===#",
        "Tc......:~~#####",
        "T..a....:~~.cTTT",
        "TT.c....:~~...cT",
        "TTTTTTTTT~~TTTTT"
    )

    private val CRYPT_LEGEND = mapOf(
        '#' to "duvar/obsidyen", // kara taş duvar
        '.' to "zemin/kripta",
        'k' to "zemin/kemik",   // kemik saçılmış toprak
        'y' to "zemin/yosun",   // suyun kıyısındaki yosunlu taş
        '-' to "su/kara",
        'D' to "kapi/demir",
        'P' to "kapi/parmaklik",
        'R' to "kapi/run",      // rünlü mühürlü kapı: mezar odası
        'G' to "kapi/gizli_kara" // gizli kapı: obsidyen duvara çok benzer
    )

    private val CRYPT = listOf(
        "################",
        "#....#.....#...#",
        "#....#.....#...#",
        "#....P.....G...#",
        "#....#.....#...#",
        "D....#--y..#####",
        "#....#--y......#",
        "##D###.........#",
        "#....#....##R###",
        "#kk..#....#....#",
        "#k........#....#",
        "################"
    )

    private fun forest(): GameMap {
        val tiles = build(FOREST, FOREST_LEGEND)
        // Kapılar dikey duvarda: 90° döndürülür
        rotate(tiles, 11, 5); rotate(tiles, 15, 4)
        put(tiles, 13, 3, "esya/sandik_01")
        put(tiles, 13, 5, "esya/masa_01")
        put(tiles, 14, 6, "esya/fiski_01")
        put(tiles, 12, 6, "esya/mesale_01")
        return GameMap(
            id = FOREST_ID, title = "Eğitim 1 – Orman Yolu",
            width = FOREST[0].length, height = FOREST.size, tiles = tiles,
            startCell = cellKey(0, 4),
            exits = mapOf(cellKey(15, 4) to CRYPT_ID)
        )
    }

    private fun crypt(): GameMap {
        val tiles = build(CRYPT, CRYPT_LEGEND)
        rotate(tiles, 0, 5); rotate(tiles, 5, 3); rotate(tiles, 11, 3)
        put(tiles, 1, 1, "esya/mesale_01")
        put(tiles, 6, 1, "esya/mesale_01")
        put(tiles, 14, 1, "esya/sandik_01")      // gizli kapının ardındaki hazine
        put(tiles, 3, 9, "esya/fiski_01"); put(tiles, 4, 9, "esya/fiski_01")
        put(tiles, 1, 8, "esya/mesale_01")
        put(tiles, 8, 9, "esya/masa_01")
        put(tiles, 2, 9, "esya/kafatasi_01")     // kemik yığını
        put(tiles, 8, 2, "esya/sunak_01")        // orta salonda sunak
        put(tiles, 9, 6, "esya/kazan_01")        // kaynayan kazan
        put(tiles, 12, 9, "esya/tabut_01")       // rünlü kapının ardındaki mezar odası
        put(tiles, 14, 9, "esya/mesale_01")
        put(tiles, 14, 10, "esya/tabut_01")
        put(tiles, 13, 10, "esya/sandik_01", rot = 2)
        return GameMap(
            id = CRYPT_ID, title = "Eğitim 2 – Unutulmuş Mahzen",
            width = CRYPT[0].length, height = CRYPT.size, tiles = tiles,
            startCell = cellKey(1, 5),
            exits = mapOf(cellKey(0, 5) to FOREST_ID)
        )
    }

    private fun build(rows: List<String>, legend: Map<Char, String>): MutableMap<String, TileCell> {
        val tiles = mutableMapOf<String, TileCell>()
        rows.forEachIndexed { y, row ->
            require(row.length == rows[0].length) { "Eğitim haritası satır $y genişliği farklı" }
            row.forEachIndexed { x, ch ->
                val base = legend[ch] ?: error("Eğitim haritası: bilinmeyen harf '$ch'")
                tiles[cellKey(x, y)] = TileCell("${base}_01")
            }
        }
        return tiles
    }

    private fun rotate(tiles: MutableMap<String, TileCell>, x: Int, y: Int) {
        tiles[cellKey(x, y)] = tiles.getValue(cellKey(x, y)).copy(rotation = 1)
    }

    private fun put(tiles: MutableMap<String, TileCell>, x: Int, y: Int, id: String, rot: Int = 0) {
        tiles[cellKey(x, y)] = tiles.getValue(cellKey(x, y)).copy(overlayAssetId = id, overlayRotation = rot)
    }
}
