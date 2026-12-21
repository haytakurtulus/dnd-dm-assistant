package com.example.dnddmasistani.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.runtime.remember
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.imageResource
import com.example.dnddmasistani.R
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.dnddmasistani.ui.theme.ArcaneMist
import com.example.dnddmasistani.ui.theme.EmberGlow
import com.example.dnddmasistani.ui.theme.Gold
import com.example.dnddmasistani.ui.theme.GoldBright
import com.example.dnddmasistani.ui.theme.GoldDeep
import com.example.dnddmasistani.ui.theme.Night
import com.example.dnddmasistani.ui.theme.NightBottom
import com.example.dnddmasistani.ui.theme.NightSurface
import com.example.dnddmasistani.ui.theme.NightSurfaceHigh
import com.example.dnddmasistani.ui.theme.NightSurfaceHighest
import com.example.dnddmasistani.ui.theme.NightTop
import com.example.dnddmasistani.ui.theme.OutlineDim
import com.example.dnddmasistani.ui.theme.OxbloodBottom
import com.example.dnddmasistani.ui.theme.OxbloodMid
import com.example.dnddmasistani.ui.theme.OxbloodTop
import com.example.dnddmasistani.ui.theme.TorchHalo
import com.example.dnddmasistani.ui.theme.VignetteEdge

/*
 * Ortak süslemeler: düz koyu kutular yerine üstten sıcak meşale ışığı düşen
 * obsidyen zindan zemini, eskitilmiş altın çerçeveli taş/kadife paneller,
 * çift halkalı madalyonlar ve el yazması (grimoire) ayraçları.
 * Hepsi yalnızca çizimdir (görsel dosyası gerekmez), her ekran aynı dili konuşsun diye burada toplandı.
 */

private fun DrawScope.drawDiamond(cx: Float, cy: Float, radius: Float, color: Color) {
    val path = Path().apply {
        moveTo(cx, cy - radius)
        lineTo(cx + radius, cy)
        lineTo(cx, cy + radius)
        lineTo(cx - radius, cy)
        close()
    }
    drawPath(path, color)
}

/**
 * Ekran zemini: soğuk obsidyen taş gradyanı + üst ortadan düşen iki katmanlı sıcak meşale ışığı
 * + altta derin zindan sisi ve kenar karartması (vinyet).
 */
fun Modifier.tavernBackground(): Modifier = composed {
    // Silik parşömen dokusu (tools/make_backdrops.py), ekran boyunca tekrar eder
    val doku = ImageBitmap.imageResource(R.drawable.zemin_doku)
    val dokuFirca = remember(doku) { ShaderBrush(ImageShader(doku, TileMode.Repeated, TileMode.Repeated)) }
    drawBehind { tavernBackdrop(dokuFirca) }
}

/** Zemin katmanları: taş degrade, meşale ışığı, doku, pusula/portolan çizgileri, vinyet. */
private fun DrawScope.tavernBackdrop(doku: Brush) {
    // Temel dikey obsidyen derinliği
    drawRect(Brush.verticalGradient(listOf(NightTop, Night, NightBottom)))
    // Üst ortadan yayılan sıcak meşale/ocak ışığı
    drawRect(
        Brush.radialGradient(
            listOf(EmberGlow, Color.Transparent),
            center = Offset(size.width * 0.5f, -size.height * 0.05f),
            radius = size.maxDimension * 0.70f
        )
    )
    // Üst başlık arkasında dar, sıcak mum parıltısı çekirdeği
    drawRect(
        Brush.radialGradient(
            listOf(TorchHalo, Color.Transparent),
            center = Offset(size.width * 0.5f, size.height * 0.02f),
            radius = size.maxDimension * 0.36f
        )
    )
    // Alt kısımda soğuk taş / ay ışığı derinliği (sıcak-soğuk dengesi)
    drawRect(
        Brush.radialGradient(
            listOf(ArcaneMist, Color.Transparent),
            center = Offset(size.width * 0.5f, size.height * 1.04f),
            radius = size.maxDimension * 0.65f
        )
    )
    // Parşömen dokusu (kendi alfası ~%5)
    drawRect(doku)
    // Çok silik pusula gülü + eski deniz haritası (portolan) yön çizgileri, sağ altta
    drawCompass(Offset(size.width * 0.80f, size.height * 0.80f), size.width * 0.36f)
    // Kenar karartması (vinyet)
    drawRect(
        Brush.radialGradient(
            listOf(Color.Transparent, VignetteEdge),
            center = Offset(size.width * 0.5f, size.height * 0.45f),
            radius = size.maxDimension * 0.88f
        )
    )
}

/**
 * Pirinç/altın çerçeveli panel: soğuk obsidyen taş yüzey + üst kenarda hafif ışık parıltısı.
 * [highlight] true ise ekrandaki asıl iş: yakut-bordo kadife zemin, parlak metalik altın kenar
 * ve büyük kartlarda köşelere işlenmiş zarif pirinç perçin noktaları.
 */
fun Modifier.tavernPanel(highlight: Boolean = false, shape: Shape = RoundedCornerShape(14.dp)): Modifier {
    val fill = if (highlight) {
        Brush.verticalGradient(listOf(OxbloodTop, OxbloodMid, OxbloodBottom))
    } else {
        Brush.verticalGradient(listOf(NightSurfaceHighest, NightSurfaceHigh, NightSurface))
    }
    val topSheen = if (highlight) {
        Brush.verticalGradient(0f to GoldBright.copy(alpha = 0.13f), 0.34f to Color.Transparent)
    } else {
        Brush.verticalGradient(0f to Color.White.copy(alpha = 0.055f), 0.24f to Color.Transparent)
    }
    val edge = if (highlight) {
        Brush.verticalGradient(listOf(GoldBright, Gold, GoldDeep))
    } else {
        Brush.verticalGradient(
            0f to Gold.copy(alpha = 0.48f),
            0.45f to OutlineDim.copy(alpha = 0.90f),
            1f to GoldDeep.copy(alpha = 0.26f)
        )
    }
    val base = this
        .background(fill, shape)
        .background(topSheen, shape)
        .border(if (highlight) 1.5.dp else 1.dp, edge, shape)

    return if (highlight) {
        base.drawWithContent {
            drawContent()
            // Yalnızca yeterince büyük vurgu kartlarının köşelerine pirinç perçin süsü çizilir
            if (size.width >= 80.dp.toPx() && size.height >= 64.dp.toPx()) {
                val inset = 8.dp.toPx()
                val r = 2.dp.toPx()
                val topStud = GoldBright.copy(alpha = 0.48f)
                val bottomStud = Gold.copy(alpha = 0.28f)
                drawDiamond(inset, inset, r, topStud)
                drawDiamond(size.width - inset, inset, r, topStud)
                drawDiamond(inset, size.height - inset, r, bottomStud)
                drawDiamond(size.width - inset, size.height - inset, r, bottomStud)
            }
        }
    } else {
        base
    }
}

/** Yuvarlak madalyon: ikon ya da baş harf için çift halkalı pirinç çerçeveli koyu amblem. */
@Composable
fun Medallion(size: Dp = 46.dp, highlight: Boolean = false, content: @Composable () -> Unit) {
    val fill = if (highlight) {
        Brush.radialGradient(listOf(Color(0xFF8A2A2C), Color(0xFF4A1416), OxbloodBottom))
    } else {
        Brush.radialGradient(listOf(Color(0xFF443029), NightSurfaceHigh, Night))
    }
    val outerRim = if (highlight) {
        Brush.verticalGradient(listOf(GoldBright, Gold, GoldDeep))
    } else {
        Brush.verticalGradient(listOf(Gold.copy(alpha = 0.85f), GoldDeep.copy(alpha = 0.48f)))
    }
    Box(
        Modifier
            .size(size)
            .background(fill, CircleShape)
            .border(1.5.dp, outerRim, CircleShape)
            .padding(3.dp)
            .border(
                0.75.dp,
                Gold.copy(alpha = if (highlight) 0.42f else 0.20f),
                CircleShape
            ),
        contentAlignment = Alignment.Center
    ) { content() }
}

/** Süslü ayraç: iki yanda incelen altın çizgi, ortada üçlü elmas motifli el yazması ayracı. */
@Composable
fun OrnamentDivider(modifier: Modifier = Modifier, color: Color = Gold) {
    Row(
        modifier.fillMaxWidth().height(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            Modifier
                .weight(1f)
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        0f to Color.Transparent,
                        0.55f to color.copy(alpha = 0.35f),
                        1f to color.copy(alpha = 0.85f)
                    )
                )
        )
        Canvas(Modifier.width(36.dp).height(12.dp)) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val sideOffset = 11.dp.toPx()
            val sideRadius = 2.dp.toPx()
            val mainRadius = 5.dp.toPx()
            val coreRadius = 2.dp.toPx()

            drawDiamond(cx - sideOffset, cy, sideRadius, color.copy(alpha = 0.72f))
            drawDiamond(cx + sideOffset, cy, sideRadius, color.copy(alpha = 0.72f))
            drawDiamond(cx, cy, mainRadius, color)
            drawDiamond(cx, cy, coreRadius, GoldBright.copy(alpha = 0.78f))
        }
        Box(
            Modifier
                .weight(1f)
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        0f to color.copy(alpha = 0.85f),
                        0.45f to color.copy(alpha = 0.35f),
                        1f to Color.Transparent
                    )
                )
        )
    }
}

/** Tam ekran zemin kutusu (Scaffold kullanmayan ekranlar için). */
@Composable
fun TavernBackground(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier.fillMaxSize().tavernBackground()) { content() }
}

/** Pusula gülü: iki halka, 16 portolan çizgisi (ekran dışına uzanır) ve 8 köşeli yıldız; hepsi çok silik altın. */
private fun DrawScope.drawCompass(c: Offset, r: Float) {
    val renk = Gold
    val uzun = size.maxDimension * 1.5f
    for (i in 0 until 16) {
        val a = Math.toRadians(i * 22.5).toFloat()
        drawLine(
            renk.copy(alpha = if (i % 2 == 0) 0.045f else 0.025f), c,
            Offset(c.x + cos(a) * uzun, c.y + sin(a) * uzun), strokeWidth = 1.2f
        )
    }
    drawCircle(renk.copy(alpha = 0.06f), r, c, style = Stroke(1.5f))
    drawCircle(renk.copy(alpha = 0.045f), r * 0.9f, c, style = Stroke(1f))
    drawCircle(renk.copy(alpha = 0.05f), r * 0.32f, c, style = Stroke(1f))
    // 8 köşeli yıldız (ana yönler uzun, ara yönler kısa)
    val yildiz = Path()
    for (i in 0 until 16) {
        val a = Math.toRadians(i * 22.5 - 90).toFloat()
        val rr = when {
            i % 4 == 0 -> r * 0.82f
            i % 2 == 0 -> r * 0.5f
            else -> r * 0.14f
        }
        val p = Offset(c.x + cos(a) * rr, c.y + sin(a) * rr)
        if (i == 0) yildiz.moveTo(p.x, p.y) else yildiz.lineTo(p.x, p.y)
    }
    yildiz.close()
    drawPath(yildiz, renk.copy(alpha = 0.035f))
    drawPath(yildiz, renk.copy(alpha = 0.07f), style = Stroke(1.2f))
}
