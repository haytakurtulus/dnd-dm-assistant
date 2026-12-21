package com.example.dnddmasistani.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Uygulamanın tek teması: koyu "Obsidyen Zindan & Ejderha Ateşi" görünümü (bkz. Color.kt).
 * Oyun masası karanlık olduğu için açık tema yok; her telefonda aynı renkler görünür.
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
    error = CrimsonError,
    onError = OnCrimsonError,
    errorContainer = CrimsonErrorContainer,
    onErrorContainer = OnCrimsonErrorContainer,
    background = Night,
    onBackground = Parchment,
    surface = Night,
    onSurface = Parchment,
    surfaceVariant = NightSurfaceHigh,
    onSurfaceVariant = ParchmentDim,
    surfaceTint = Color.Transparent,
    surfaceContainerLowest = Night,
    surfaceContainerLow = NightSurface,
    surfaceContainer = NightSurface,
    surfaceContainerHigh = NightSurfaceHigh,
    surfaceContainerHighest = NightSurfaceHighest,
    outline = Outline,
    outlineVariant = OutlineDim,
    scrim = Color(0xCC070303)
)

/** Köşeler: yuvarlak hap düğmeler yerine hafif yuvarlatılmış, "levha / grimoire sayfası" hissi veren köşeler. */
private val TavernShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(20.dp)
)

@Composable
fun DnDDMAsistaniTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = TavernColorScheme,
        typography = Typography,
        shapes = TavernShapes,
        content = content
    )
}
