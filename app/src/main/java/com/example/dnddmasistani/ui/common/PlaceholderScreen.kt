package com.example.dnddmasistani.ui.common

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.annotation.DrawableRes
import java.util.Locale
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.dnddmasistani.ui.theme.Cinzel
import com.example.dnddmasistani.ui.theme.Gold
import com.example.dnddmasistani.ui.theme.GoldBright
import com.example.dnddmasistani.ui.theme.Night

/**
 * Bir menü kartı: başlık + (isteğe bağlı) kısa açıklama ve ikon.
 * [primary] true ise kart bronz zeminle vurgulanır (ekrandaki asıl iş).
 */
data class MenuAction(
    val label: String,
    val onClick: () -> Unit,
    val subtitle: String? = null,
    val icon: ImageVector? = null,
    val primary: Boolean = false
)

/**
 * Ortak üst çubuklu ekran çerçevesi. [onBack] null değilse geri oku gösterilir.
 * Zemin: mum ışıklı koyu masa ([tavernBackground]); üst çubuk saydam, başlık Cinzel yazı tipiyle.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppScaffold(
    title: String,
    onBack: (() -> Unit)? = null,
    content: @Composable (Modifier) -> Unit
) {
    Box(Modifier.fillMaxSize().tavernBackground()) {
        Scaffold(
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground,
            topBar = {
                Column {
                    TopAppBar(
                        title = {
                            Text(
                                title,
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = Color.Transparent,
                            titleContentColor = GoldBright,
                            navigationIconContentColor = Gold
                        ),
                        navigationIcon = {
                            if (onBack != null) {
                                IconButton(onClick = onBack) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri")
                                }
                            }
                        }
                    )
                    OrnamentDivider(Modifier.padding(horizontal = 24.dp), color = Gold.copy(alpha = 0.75f))
                }
            }
        ) { innerPadding ->
            content(Modifier.padding(innerPadding))
        }
    }
}

/**
 * Menü ekranı: üstte karşılama başlığı, altında kart kart seçenekler.
 * (Ana sayfa, DM menüsü ve oyuncu menüsü bunu kullanır.)
 */
@Composable
fun PlaceholderScreen(
    title: String,
    moduleLabel: String,
    onBack: (() -> Unit)? = null,
    actions: List<MenuAction> = emptyList(),
    header: (@Composable () -> Unit)? = null,
    footer: (@Composable () -> Unit)? = null
) {
    AppScaffold(title = title, onBack = onBack) { modifier ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            header?.invoke()
            SectionTitle(moduleLabel)
            actions.forEach { MenuCard(it) }
            footer?.let {
                Spacer(Modifier.height(12.dp))
                it()
            }
        }
    }
}

/** Bölüm başlığı: küçük, aralıklı eskitilmiş altın Cinzel harfler. */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(Locale.forLanguageTag("tr")),
        style = MaterialTheme.typography.labelLarge,
        fontFamily = Cinzel,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = MaterialTheme.typography.labelLarge.letterSpacing * 3,
        color = Gold.copy(alpha = 0.80f),
        modifier = modifier.padding(top = 4.dp)
    )
}

/** Tek bir menü kartı: solda madalyon içinde ikon, ortada başlık/açıklama, sağda ok. */
@Composable
fun MenuCard(action: MenuAction, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .tavernPanel(highlight = action.primary, shape = shape)
            .clickable(onClick = action.onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        action.icon?.let { icon ->
            Medallion(highlight = action.primary) {
                Icon(icon, contentDescription = null, tint = if (action.primary) GoldBright else Gold)
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                action.label,
                style = MaterialTheme.typography.titleMedium,
                fontFamily = Cinzel,
                fontWeight = FontWeight.SemiBold,
                color = if (action.primary) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
            )
            action.subtitle?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (action.primary) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f)
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = if (action.primary) GoldBright.copy(alpha = 0.90f) else Gold.copy(alpha = 0.72f)
        )
    }
}

/**
 * Ana sayfadaki büyük karşılama kutusu. [image] verilirse resmin üstünde, altta koyulaşan geçişle yazılır.
 */
@Composable
fun HeroHeader(title: String, subtitle: String, @DrawableRes image: Int? = null) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .tavernPanel(shape = shape)
    ) {
        if (image != null) {
            Image(
                painterResource(image),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)
            )
            Box(
                Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.45f to Color(0x38000000),
                            1f to Night.copy(alpha = 0.94f)
                        )
                    )
            )
        }
        Column(
            Modifier
                .align(Alignment.BottomStart)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                title,
                style = MaterialTheme.typography.headlineMedium,
                color = GoldBright
            )
            if (image == null) {
                Box(
                    Modifier
                        .width(56.dp)
                        .height(2.dp)
                        .background(
                            Brush.horizontalGradient(
                                0f to GoldBright,
                                0.65f to Gold.copy(alpha = 0.45f),
                                1f to Color.Transparent
                            )
                        )
                )
            }
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

/**
 * Büyük seçim kartı (ana sayfada DM / Oyuncu). [image] varsa resmin alt kısmı koyulaşır ve yazı onun üstüne gelir;
 * yoksa pirinç çerçeveli panelde büyük madalyon içinde [icon] çizilir.
 */
@Composable
fun RoleCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes image: Int? = null,
    highlight: Boolean = false
) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier
            .clip(shape)
            .tavernPanel(highlight = highlight, shape = shape)
            .clickable(onClick = onClick)
    ) {
        if (image != null) {
            Image(
                painterResource(image),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().aspectRatio(4f / 3f)
            )
        } else {
            Box(Modifier.fillMaxWidth().aspectRatio(4f / 3f), contentAlignment = Alignment.TopCenter) {
                Box(Modifier.padding(top = 18.dp)) {
                    Medallion(size = 64.dp, highlight = highlight) {
                        Icon(
                            icon,
                            contentDescription = null,
                            tint = if (highlight) GoldBright else Gold,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
            }
        }
        val scrim = if (image != null) {
            Brush.verticalGradient(
                0f to Color.Transparent,
                0.48f to Color(0x28000000),
                1f to Night.copy(alpha = 0.94f)
            )
        } else {
            // Görsel yokken yakut kadife ve obsidyen taş geçişi altta kaybolmasın diye hafif gölge
            Brush.verticalGradient(
                0f to Color.Transparent,
                0.55f to Color.Transparent,
                1f to Night.copy(alpha = 0.56f)
            )
        }
        Box(
            Modifier
                .matchParentSize()
                .background(scrim)
        )
        Column(Modifier.align(Alignment.BottomStart).padding(12.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontFamily = Cinzel,
                fontWeight = FontWeight.Bold,
                color = if (highlight) GoldBright else Gold
            )
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}
