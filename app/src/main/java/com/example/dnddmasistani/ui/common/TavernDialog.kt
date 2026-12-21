package com.example.dnddmasistani.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.dnddmasistani.ui.theme.Gold
import com.example.dnddmasistani.ui.theme.GoldBright
import com.example.dnddmasistani.ui.theme.GoldDeep
import com.example.dnddmasistani.ui.theme.NightSurface
import com.example.dnddmasistani.ui.theme.NightSurfaceHigh
import com.example.dnddmasistani.ui.theme.NightSurfaceHighest
import com.example.dnddmasistani.ui.theme.Parchment

/**
 * Uygulamanın onay/giriş pencereleri: yontulmuş obsidyen geçişli zemin,
 * metalik altın çerçeve ve başlık altında el yazması ayracı ile panellerle aynı dili konuşur.
 * Parametreler AlertDialog ile aynıdır.
 */
@Composable
fun TavernAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null
) {
    val shape = MaterialTheme.shapes.extraLarge
    val fill = Brush.verticalGradient(listOf(NightSurfaceHighest, NightSurfaceHigh, NightSurface))
    val sheen = Brush.verticalGradient(0f to GoldBright.copy(alpha = 0.07f), 0.25f to Color.Transparent)
    val rim = Brush.verticalGradient(
        listOf(GoldBright.copy(alpha = 0.72f), Gold.copy(alpha = 0.42f), GoldDeep.copy(alpha = 0.55f))
    )

    val decoratedTitle: (@Composable () -> Unit)? = if (title != null) {
        {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                title()
                OrnamentDivider(color = Gold.copy(alpha = 0.58f))
            }
        }
    } else {
        null
    }

    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = confirmButton,
        dismissButton = dismissButton,
        title = decoratedTitle,
        text = text,
        shape = shape,
        containerColor = Color.Transparent,
        tonalElevation = 0.dp,
        modifier = Modifier
            .clip(shape)
            .background(fill, shape)
            .background(sheen, shape)
            .border(1.5.dp, rim, shape),
        titleContentColor = GoldBright,
        textContentColor = Parchment
    )
}
