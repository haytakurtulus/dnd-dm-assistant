package com.example.dnddmasistani.ui.theme

import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.dnddmasistani.R

/**
 * Başlık yazı tipi: Cinzel (SIL Open Font License 1.1, res/font/cinzel.ttf).
 * Roma yazıtı harfleri, masa başı fantastik oyun havası verir; yalnızca başlıklarda kullanılır.
 * Uzun metinler okunaklı kalsın diye gövde yazıları sistem yazı tipiyle kalır.
 * Değişken yazı tipi: kalınlık Android 8+ (API 26) cihazlarda uygulanır, daha eskide normal kalınlık görünür.
 */
@OptIn(ExperimentalTextApi::class)
private fun cinzel(weight: FontWeight) =
    Font(R.font.cinzel, weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))

val Cinzel = FontFamily(
    cinzel(FontWeight.Normal),
    cinzel(FontWeight.SemiBold),
    cinzel(FontWeight.Bold)
)

private val base = Typography()

/** Cinzel'in Türkçe ayarı ("locl" TRK): küçük "i" noktalı İ olarak çizilir. Gövde yazılarına da zararsız. */
private val Turkish = LocaleList("tr-TR")

private val CinzelTypography = Typography(
    displayMedium = base.displayMedium.copy(fontFamily = Cinzel, fontWeight = FontWeight.Bold),
    displaySmall = base.displaySmall.copy(fontFamily = Cinzel, fontWeight = FontWeight.Bold),
    headlineLarge = base.headlineLarge.copy(fontFamily = Cinzel, fontWeight = FontWeight.Bold),
    headlineMedium = base.headlineMedium.copy(fontFamily = Cinzel, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp),
    headlineSmall = base.headlineSmall.copy(fontFamily = Cinzel, fontWeight = FontWeight.SemiBold),
    titleLarge = base.titleLarge.copy(fontFamily = Cinzel, fontWeight = FontWeight.SemiBold, letterSpacing = 0.5.sp),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.5.sp
    )
)

val Typography = with(CinzelTypography) {
    Typography(
        displayLarge = displayLarge.copy(localeList = Turkish),
        displayMedium = displayMedium.copy(localeList = Turkish),
        displaySmall = displaySmall.copy(localeList = Turkish),
        headlineLarge = headlineLarge.copy(localeList = Turkish),
        headlineMedium = headlineMedium.copy(localeList = Turkish),
        headlineSmall = headlineSmall.copy(localeList = Turkish),
        titleLarge = titleLarge.copy(localeList = Turkish),
        titleMedium = titleMedium.copy(localeList = Turkish),
        titleSmall = titleSmall.copy(localeList = Turkish),
        bodyLarge = bodyLarge.copy(localeList = Turkish),
        bodyMedium = bodyMedium.copy(localeList = Turkish),
        bodySmall = bodySmall.copy(localeList = Turkish),
        labelLarge = labelLarge.copy(localeList = Turkish),
        labelMedium = labelMedium.copy(localeList = Turkish),
        labelSmall = labelSmall.copy(localeList = Turkish)
    )
}
