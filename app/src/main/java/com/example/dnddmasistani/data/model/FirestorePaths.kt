package com.example.dnddmasistani.data.model

/**
 * Firestore koleksiyon adları. Tüm repository'ler yolları buradan almalı,
 * böylece yazım hatası yüzünden "boş veri geliyor" sorunları yaşanmaz.
 *
 * Örnek kullanım:
 *   db.collection(FirestorePaths.LOBBIES).document(code)
 *     .collection(FirestorePaths.PLAYERS).document(uid)
 */
object FirestorePaths {
    const val LOBBIES = "lobbies"
    const val PLAYERS = "players"
    const val CHARACTERS = "characters"
    const val MAPS = "maps"
    const val DM_SECRETS = "dmSecrets"
    const val DICE_REQUESTS = "diceRequests"
    const val CUSTOM_TILES = "customTiles"
    /** Görselden haritaların görselleri. */
    const val MAP_IMAGES = "mapImages"
    /** Oturum günlüğü (yalnızca DM okur/yazar). */
    const val LOG = "log"
}
