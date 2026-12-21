package com.example.dnddmasistani.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.dnddmasistani.ui.theme.BronzeBottom
import com.example.dnddmasistani.ui.theme.BronzeTop
import com.example.dnddmasistani.ui.theme.Crimson
import com.example.dnddmasistani.ui.theme.CrimsonBright
import com.example.dnddmasistani.ui.theme.CrimsonDeep
import com.example.dnddmasistani.ui.theme.Gold
import com.example.dnddmasistani.ui.theme.GoldBright
import com.example.dnddmasistani.ui.theme.GoldContainer
import com.example.dnddmasistani.ui.theme.GoldDeep
import com.example.dnddmasistani.ui.theme.Night
import com.example.dnddmasistani.ui.theme.NightSurface
import com.example.dnddmasistani.ui.theme.NightSurfaceHigh
import com.example.dnddmasistani.ui.theme.NightSurfaceHighest
import com.example.dnddmasistani.ui.theme.Outline
import com.example.dnddmasistani.ui.theme.OutlineDim
import com.example.dnddmasistani.ui.theme.Parchment
import com.example.dnddmasistani.ui.theme.ParchmentDim

/*
 * Uygulamanın düğmeleri. Material'in düz hap düğmesi yerine:
 * - TavernButton: ejderha kanı kırmızısı mühür yüzeyi + altın kenar (asıl iş için)
 * - TavernOutlinedButton: yontulmuş obsidyen plaka + eskitilmiş pirinç çerçeve (ikincil iş için)
 * - TavernToggleButton: kapalıyken soğuk obsidyen, açıkken sıcak bronz parıltısı ve altın nokta
 * Parametreleri Material düğmesiyle aynı, ekranlarda yalnızca adı değişti.
 */

private val ButtonShape = RoundedCornerShape(10.dp)

@Composable
fun TavernButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit
) {
    val fill = if (enabled) {
        Brush.verticalGradient(listOf(CrimsonBright, Crimson, CrimsonDeep))
    } else {
        Brush.verticalGradient(listOf(NightSurfaceHigh, NightSurface))
    }
    val sheen = Brush.verticalGradient(
        0f to Color.White.copy(alpha = if (enabled) 0.16f else 0.04f),
        0.38f to Color.Transparent
    )
    val rim = if (enabled) {
        Brush.verticalGradient(listOf(GoldBright.copy(alpha = 0.90f), GoldDeep.copy(alpha = 0.75f)))
    } else {
        Brush.verticalGradient(listOf(OutlineDim, OutlineDim.copy(alpha = 0.6f)))
    }
    Button(
        onClick = onClick,
        modifier = modifier
            .background(fill, ButtonShape)
            .background(sheen, ButtonShape)
            .border(1.25.dp, rim, ButtonShape),
        enabled = enabled,
        shape = ButtonShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            contentColor = Parchment,
            disabledContainerColor = Color.Transparent,
            disabledContentColor = ParchmentDim.copy(alpha = 0.42f)
        ),
        contentPadding = contentPadding,
        content = content
    )
}

@Composable
fun TavernOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit
) {
    val fill = if (enabled) {
        Brush.verticalGradient(listOf(NightSurfaceHighest.copy(alpha = 0.92f), NightSurface.copy(alpha = 0.95f)))
    } else {
        Brush.verticalGradient(listOf(NightSurface.copy(alpha = 0.65f), Night.copy(alpha = 0.65f)))
    }
    val rim = if (enabled) {
        Brush.verticalGradient(listOf(Gold.copy(alpha = 0.78f), GoldDeep.copy(alpha = 0.46f)))
    } else {
        Brush.verticalGradient(listOf(OutlineDim.copy(alpha = 0.5f), OutlineDim.copy(alpha = 0.3f)))
    }
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.background(fill, ButtonShape),
        enabled = enabled,
        shape = ButtonShape,
        border = BorderStroke(1.dp, rim),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = Color.Transparent,
            contentColor = GoldBright,
            disabledContainerColor = Color.Transparent,
            disabledContentColor = ParchmentDim.copy(alpha = 0.4f)
        ),
        contentPadding = contentPadding,
        content = content
    )
}

/**
 * Açılıp kapanan araç düğmesi (ör. masadaki "Sis Aç/Kapat", "Oto Görüş").
 * Açıkken sıcak dövme bronz zemin + parlak altın kenar + ışıldayan nokta;
 * kapalıyken sakin obsidyen plaka ile açık/kapalı farkı tek bakışta seçilir.
 */
@Composable
fun TavernToggleButton(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit
) {
    val fill = if (selected) {
        Brush.verticalGradient(listOf(BronzeTop, GoldContainer, BronzeBottom))
    } else {
        Brush.verticalGradient(listOf(NightSurfaceHigh.copy(alpha = 0.90f), NightSurface.copy(alpha = 0.94f)))
    }
    val rim = if (selected) {
        Brush.verticalGradient(listOf(GoldBright, Gold))
    } else {
        Brush.verticalGradient(listOf(Outline.copy(alpha = 0.55f), OutlineDim.copy(alpha = 0.75f)))
    }
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.background(fill, ButtonShape),
        shape = ButtonShape,
        border = BorderStroke(if (selected) 1.25.dp else 1.dp, rim),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = Color.Transparent,
            contentColor = if (selected) GoldBright else ParchmentDim
        ),
        contentPadding = contentPadding
    ) {
        if (selected) {
            Box(
                Modifier
                    .size(8.dp)
                    .background(GoldBright.copy(alpha = 0.30f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Box(Modifier.size(4.5.dp).background(GoldBright, CircleShape))
            }
            Spacer(Modifier.width(6.dp))
        }
        content()
    }
}
