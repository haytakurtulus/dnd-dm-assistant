package com.example.dnddmasistani.ui.home

import com.example.dnddmasistani.R
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.TextButton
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.dnddmasistani.ui.common.AppScaffold
import com.example.dnddmasistani.ui.common.HeroHeader
import com.example.dnddmasistani.ui.common.MenuCard
import com.example.dnddmasistani.ui.common.RoleCard
import com.example.dnddmasistani.ui.common.SectionTitle
import com.example.dnddmasistani.ui.common.MenuAction
import com.example.dnddmasistani.ui.common.PlaceholderScreen

/** Açılış ekranı: kullanıcı DM mi, oyuncu mu? */
@Composable
fun HomeScreen(
    onDmClick: () -> Unit,
    onPlayerClick: () -> Unit,
    onHelpClick: () -> Unit
) {
    AppScaffold(title = "D&D DM Asistanı") { modifier ->
        Column(
            modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            HeroHeader(
                title = "Masaya hoş geldin!",
                subtitle = "Aynı odada oynayan gruplar için harita, sis, zar ve sıra yardımcısı.",
                image = R.drawable.hero_d20
            )
            SectionTitle("Rolünü seç")
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                RoleCard(
                    "Zindan Efendisi", "Harita hazırla, oyunu yönet", Icons.Filled.Star, onDmClick,
                    Modifier.weight(1f), highlight = true
                )
                RoleCard("Oyuncu", "Lobi koduyla katıl", Icons.Filled.Person, onPlayerClick, Modifier.weight(1f))
            }
            MenuCard(
                MenuAction(
                    "Ne Yapabilirim?", onHelpClick,
                    subtitle = "D&D'ye yeni başlayanlar için kısa rehber", icon = Icons.Filled.Info
                )
            )
        }
    }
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
        ),
        // Çıkış ana işlerle aynı büyüklükte olmasın: altta küçük, sönük bir düğme
        footer = {
            TextButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Çıkış Yap", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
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
