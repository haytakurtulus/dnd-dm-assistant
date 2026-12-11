package com.example.dnddmasistani.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavBackStackEntry
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.dnddmasistani.data.repository.AuthRepository
import com.example.dnddmasistani.ui.auth.DmLoginScreen
import com.example.dnddmasistani.ui.board.BoardScreen
import com.example.dnddmasistani.ui.character.CharacterSheetScreen
import com.example.dnddmasistani.ui.dice.DiceRequestAlert
import com.example.dnddmasistani.ui.dice.DiceScreen
import com.example.dnddmasistani.ui.gm.GmPanelScreen
import com.example.dnddmasistani.ui.gm.SessionLogScreen
import com.example.dnddmasistani.ui.help.HelpScreen
import com.example.dnddmasistani.ui.help.InitiativeScreen
import com.example.dnddmasistani.ui.help.TurnAlert
import com.example.dnddmasistani.ui.home.DmHomeScreen
import com.example.dnddmasistani.ui.home.HomeScreen
import com.example.dnddmasistani.ui.home.PlayerHomeScreen
import com.example.dnddmasistani.ui.lobby.LobbyHostScreen
import com.example.dnddmasistani.ui.lobby.LobbyJoinScreen
import com.example.dnddmasistani.ui.map.MapEditorScreen
import com.example.dnddmasistani.ui.map.MapImageImportScreen
import com.example.dnddmasistani.ui.map.MapListScreen
import com.example.dnddmasistani.ui.tiles.TileImportScreen
import com.example.dnddmasistani.ui.tiles.TileLibraryScreen

/** Adres içindeki "{lobbyCode}" gibi parametreleri okur. */
private fun NavBackStackEntry.arg(name: String): String =
    arguments?.getString(name).orEmpty()

/**
 * Uygulamanın tüm ekranlarını birbirine bağlayan harita.
 * Ekranlar NavController'ı görmez; yalnızca "şuna tıklandı" lambda'ları alır.
 */
@Composable
fun AppNavHost() {
    val navController = rememberNavController()
    val back: () -> Unit = { navController.popBackStack() }

    NavHost(navController = navController, startDestination = Routes.HOME) {

        // ---------- M0: Giriş ve ana menüler ----------
        composable(Routes.HOME) {
            HomeScreen(
                onDmClick = {
                    // DM daha önce giriş yaptıysa (Firebase oturumu hatırlar) giriş ekranını atla
                    val signedIn = runCatching { AuthRepository().isDmSignedIn }.getOrDefault(false)
                    navController.navigate(if (signedIn) Routes.DM_HOME else Routes.DM_LOGIN)
                },
                onPlayerClick = { navController.navigate(Routes.LOBBY_JOIN) },
                onHelpClick = { navController.navigate(Routes.HELP) }
            )
        }
        composable(Routes.DM_LOGIN) {
            DmLoginScreen(
                onBack = back,
                onSignedIn = {
                    navController.navigate(Routes.DM_HOME) {
                        popUpTo(Routes.HOME) // Geri tuşu giriş ekranına dönmesin
                    }
                }
            )
        }
        composable(Routes.DM_HOME) {
            DmHomeScreen(
                onTileLibrary = { navController.navigate(Routes.TILE_LIBRARY) },
                onMapList = { navController.navigate(Routes.MAP_LIST) },
                onHostLobby = { navController.navigate(Routes.LOBBY_HOST) },
                onSignOut = {
                    AuthRepository().signOut()
                    navController.popBackStack(Routes.HOME, inclusive = false)
                }
            )
        }
        composable(Routes.PLAYER_HOME) { entry ->
            val code = entry.arg(Routes.ARG_LOBBY_CODE)
            // M8: oyuncu menüdeyken DM zar isterse titreşim + uyarı penceresi
            DiceRequestAlert(lobbyCode = code, onOpenDice = { navController.navigate(Routes.dice(code)) })
            TurnAlert(lobbyCode = code, onOpenBoard = { navController.navigate(Routes.board(code)) })
            PlayerHomeScreen(
                lobbyCode = code,
                onBoard = { navController.navigate(Routes.board(code)) },
                onCharacter = { navController.navigate(Routes.character(code, Routes.CHARACTER_MINE)) },
                onDice = { navController.navigate(Routes.dice(code)) },
                onInitiative = { navController.navigate(Routes.initiative(code)) },
                onHelp = { navController.navigate(Routes.HELP) },
                onLeave = { navController.popBackStack(Routes.HOME, inclusive = false) }
            )
        }

        // ---------- M1 / M3: Karolar ----------
        composable(Routes.TILE_LIBRARY) {
            TileLibraryScreen(onBack = back, onImportTile = { navController.navigate(Routes.TILE_IMPORT) })
        }
        composable(Routes.TILE_IMPORT) {
            TileImportScreen(onBack = back)
        }

        // ---------- M2: Harita editörü ----------
        composable(Routes.MAP_LIST) {
            MapListScreen(
                onBack = back,
                onOpenMap = { id -> navController.navigate(Routes.mapEditor(id)) },
                onImportImage = { navController.navigate(Routes.MAP_IMAGE_IMPORT) }
            )
        }
        composable(Routes.MAP_IMAGE_IMPORT) {
            MapImageImportScreen(
                onBack = back,
                // Görsel ekranı geri yığınından çıkar: editörden geri = harita listesi
                onCreated = { id ->
                    navController.navigate(Routes.mapEditor(id)) { popUpTo(Routes.MAP_LIST) }
                }
            )
        }
        composable(Routes.MAP_EDITOR) { entry ->
            MapEditorScreen(mapId = entry.arg(Routes.ARG_MAP_ID), onBack = back)
        }

        // ---------- M4: Lobi ----------
        composable(Routes.LOBBY_HOST) {
            LobbyHostScreen(
                onBack = back,
                onOpenBoard = { code -> navController.navigate(Routes.board(code)) },
                onOpenGmPanel = { code -> navController.navigate(Routes.gmPanel(code)) },
                onOpenCharacter = { code, id -> navController.navigate(Routes.character(code, id)) },
                onOpenDice = { code -> navController.navigate(Routes.dice(code)) },
                onOpenInitiative = { code -> navController.navigate(Routes.initiative(code)) },
                onOpenLog = { code -> navController.navigate(Routes.sessionLog(code)) }
            )
        }
        composable(Routes.LOBBY_JOIN) {
            LobbyJoinScreen(
                onBack = back,
                onJoined = { code ->
                    navController.navigate(Routes.playerHome(code)) {
                        popUpTo(Routes.HOME)
                    }
                }
            )
        }

        // ---------- M5 / M6: Masa ve DM paneli ----------
        composable(Routes.BOARD) { entry ->
            val code = entry.arg(Routes.ARG_LOBBY_CODE)
            // M8: oyuncu masadayken DM zar isterse uyarı (DM'de sorgu boş döner, bir şey göstermez)
            DiceRequestAlert(lobbyCode = code, onOpenDice = { navController.navigate(Routes.dice(code)) })
            TurnAlert(lobbyCode = code, onOpenBoard = null) // zaten masadayız
            BoardScreen(
                lobbyCode = code,
                onBack = back,
                onOpenGmPanel = { navController.navigate(Routes.gmPanel(it)) }
            )
        }
        composable(Routes.GM_PANEL) { entry ->
            GmPanelScreen(lobbyCode = entry.arg(Routes.ARG_LOBBY_CODE), onBack = back)
        }

        // ---------- M7 - M10: Oyuncu araçları ----------
        composable(Routes.CHARACTER) { entry ->
            val code = entry.arg(Routes.ARG_LOBBY_CODE)
            // Oyuncu karakter kâğıdındayken de zar isteği gelirse titreşim + uyarı çıksın (DM'de liste boş döner)
            DiceRequestAlert(lobbyCode = code, onOpenDice = { navController.navigate(Routes.dice(code)) })
            TurnAlert(lobbyCode = code, onOpenBoard = { navController.navigate(Routes.board(code)) })
            CharacterSheetScreen(
                lobbyCode = code,
                characterId = entry.arg(Routes.ARG_CHARACTER_ID),
                onBack = back
            )
        }
        composable(Routes.DICE) { entry ->
            DiceScreen(lobbyCode = entry.arg(Routes.ARG_LOBBY_CODE), onBack = back)
        }
        composable(Routes.INITIATIVE) { entry ->
            val code = entry.arg(Routes.ARG_LOBBY_CODE)
            DiceRequestAlert(lobbyCode = code, onOpenDice = { navController.navigate(Routes.dice(code)) })
            TurnAlert(lobbyCode = code, onOpenBoard = { navController.navigate(Routes.board(code)) })
            InitiativeScreen(lobbyCode = code, onBack = back)
        }
        composable(Routes.SESSION_LOG) { entry ->
            SessionLogScreen(lobbyCode = entry.arg(Routes.ARG_LOBBY_CODE), onBack = back)
        }
        composable(Routes.HELP) {
            HelpScreen(onBack = back)
        }
    }
}
