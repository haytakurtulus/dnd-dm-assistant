package com.example.dnddmasistani.ui.home

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.runtime.Composable
import com.example.dnddmasistani.ui.common.HeroHeader
import com.example.dnddmasistani.ui.common.MenuAction
import com.example.dnddmasistani.ui.common.PlaceholderScreen

/** Açılış ekranı: kullanıcı DM mi, oyuncu mu? */
@Composable
fun HomeScreen(
    onDmClick: () -> Unit,
    onPlayerClick: () -> Unit,
    onHelpClick: () -> Unit
) {
    PlaceholderScreen(
        title = "D&D DM Asistanı",
        moduleLabel = "Rolünü seç:",
        header = {
            HeroHeader(
                title = "Masaya hoş geldin!",
                subtitle = "Aynı odada oynayan gruplar için harita, sis, zar ve sıra yardımcısı."
            )
        },
        actions = listOf(
            MenuAction(
                "Zindan Efendisi (DM)", onDmClick,
                subtitle = "Harita hazırla, lobi aç, oyunu yönet", icon = Icons.Filled.Star, primary = true
            ),
            MenuAction(
                "Oyuncu", onPlayerClick,
                subtitle = "Lobi koduyla masaya katıl", icon = Icons.Filled.Person
            ),
            MenuAction(
                "Ne Yapabilirim?", onHelpClick,
                subtitle = "D&D'ye yeni başlayanlar için kısa rehber", icon = Icons.Filled.Info
            )
        )
    )
}

/** DM ana menüsü (giriş yaptıktan sonra). */
@Composable
fun DmHomeScreen(
    onTileLibrary: () -> Unit,
    onMapList: () -> Unit,
    onHostLobby: () -> Unit,
    onSignOut: () -> Unit
) {
    PlaceholderScreen(
        title = "DM Menüsü",
        moduleLabel = "Ne yapmak istersin?",
        actions = listOf(
            MenuAction(
                "Lobi Oluştur / Devam Et", onHostLobby,
                subtitle = "Oyuncuları topla, haritayı masaya koy", icon = Icons.Filled.PlayArrow, primary = true
            ),
            MenuAction(
                "Haritalarım", onMapList,
                subtitle = "Karolarla zindan haritası çiz", icon = Icons.Filled.LocationOn
            ),
            MenuAction(
                "Karo Kütüphanesi", onTileLibrary,
                subtitle = "Hazır karolar ve galeriden özel karo", icon = Icons.Filled.Build
            ),
            MenuAction("Çıkış Yap", onSignOut, icon = Icons.AutoMirrored.Filled.ExitToApp)
        )
    )
}

/** Oyuncu lobiye katıldıktan sonra gördüğü menü. */
@Composable
fun PlayerHomeScreen(
    lobbyCode: String,
    onBoard: () -> Unit,
    onCharacter: () -> Unit,
    onDice: () -> Unit,
    onInitiative: () -> Unit,
    onHelp: () -> Unit,
    onLeave: () -> Unit
) {
    PlaceholderScreen(
        title = "Lobi $lobbyCode",
        moduleLabel = "Oyuncu menüsü",
        onBack = onLeave,
        actions = listOf(
            MenuAction(
                "Oyun Masası", onBoard,
                subtitle = "Haritada karakterini yürüt", icon = Icons.Filled.PlayArrow, primary = true
            ),
            MenuAction(
                "Karakter Kâğıdım", onCharacter,
                subtitle = "Can, özellikler, avatar", icon = Icons.Filled.Face
            ),
            MenuAction("Zar At", onDice, subtitle = "Ekrana dokun ya da telefonu salla", icon = Icons.Filled.Star),
            MenuAction(
                "İnisiyatif Sırası", onInitiative,
                subtitle = "Savaşta kimin sırası?", icon = Icons.AutoMirrored.Filled.List
            ),
            MenuAction("Ne Yapabilirim?", onHelp, subtitle = "Kısa kurallar rehberi", icon = Icons.Filled.Info)
        )
    )
}
