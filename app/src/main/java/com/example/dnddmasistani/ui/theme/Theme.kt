package com.example.dnddmasistani.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

/**
 * Uygulamanın tek teması: koyu "meyhane" görünümü (bkz. Color.kt).
 * Oyun masası zaten karanlık olduğu için açık tema yok; her telefonda aynı renkler görünür.
 */
private val TavernColorScheme = darkColorScheme(
    primary = Gold,
    onPrimary = OnGold,
    primaryContainer = GoldContainer,
    onPrimaryContainer = OnGoldContainer,
    secondary = Burgundy,
    onSecondary = OnBurgundy,
    secondaryContainer = BurgundyContainer,
    onSecondaryContainer = OnBurgundyContainer,
    tertiary = Teal,
    onTertiary = OnTeal,
    tertiaryContainer = TealContainer,
    onTertiaryContainer = OnTealContainer,
    background = Night,
    onBackground = Parchment,
    surface = Night,
    onSurface = Parchment,
    surfaceVariant = NightSurfaceHigh,
    onSurfaceVariant = ParchmentDim,
    surfaceContainerLowest = Night,
    surfaceContainerLow = NightSurface,
    surfaceContainer = NightSurface,
    surfaceContainerHigh = NightSurfaceHigh,
    surfaceContainerHighest = NightSurfaceHigh,
    outline = Outline,
    outlineVariant = OutlineDim
)

@Composable
fun DnDDMAsistaniTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = TavernColorScheme,
        typography = Typography,
        content = content
    )
}
