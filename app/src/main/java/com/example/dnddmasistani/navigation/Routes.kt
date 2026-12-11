package com.example.dnddmasistani.navigation

/**
 * Uygulamadaki tüm ekran adresleri (route). Parametreli ekranlar için
 * yardımcı fonksiyonlar gerçek adresi üretir: Routes.board("482913") -> "board/482913".
 *
 * Yeni ekran eklerken: buraya sabit ekle, sonra AppNavHost.kt'ye composable(...) ekle.
 */
object Routes {
    // M0 — ortak
    const val HOME = "home"
    const val DM_LOGIN = "dm_login"
    const val DM_HOME = "dm_home"
    const val PLAYER_HOME = "player_home/{lobbyCode}"
    fun playerHome(lobbyCode: String) = "player_home/$lobbyCode"

    // M1 / M3 — ui/tiles
    const val TILE_LIBRARY = "tiles"
    const val TILE_IMPORT = "tile_import"

    // M2 — ui/map
    const val MAP_LIST = "maps"
    const val MAP_IMAGE_IMPORT = "map_image_import"
    const val MAP_EDITOR = "map_editor/{mapId}"
    fun mapEditor(mapId: String) = "map_editor/$mapId"

    // M4 — ui/lobby
    const val LOBBY_HOST = "lobby_host"
    const val LOBBY_JOIN = "lobby_join"

    // M5 — ui/board
    const val BOARD = "board/{lobbyCode}"
    fun board(lobbyCode: String) = "board/$lobbyCode"

    // M6 — ui/gm
    const val GM_PANEL = "gm/{lobbyCode}"
    fun gmPanel(lobbyCode: String) = "gm/$lobbyCode"

    // M7 — ui/character
    const val CHARACTER = "character/{lobbyCode}/{characterId}"
    fun character(lobbyCode: String, characterId: String) = "character/$lobbyCode/$characterId"
    /** Özel characterId değerleri: oyuncunun kendi karakteri / DM'in yeni karakter oluşturması. */
    const val CHARACTER_MINE = "benim"
    const val CHARACTER_NEW = "yeni"

    // M8 — ui/dice
    const val DICE = "dice/{lobbyCode}"
    fun dice(lobbyCode: String) = "dice/$lobbyCode"

    // M9 / M10 — ui/help
    const val INITIATIVE = "initiative/{lobbyCode}"
    fun initiative(lobbyCode: String) = "initiative/$lobbyCode"
    const val HELP = "help"

    // Oturum günlüğü (DM)
    const val SESSION_LOG = "log/{lobbyCode}"
    fun sessionLog(lobbyCode: String) = "log/$lobbyCode"

    // Parametre adları
    const val ARG_LOBBY_CODE = "lobbyCode"
    const val ARG_MAP_ID = "mapId"
    const val ARG_CHARACTER_ID = "characterId"
}
