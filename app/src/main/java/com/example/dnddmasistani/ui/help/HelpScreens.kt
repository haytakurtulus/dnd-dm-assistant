package com.example.dnddmasistani.ui.help

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import com.example.dnddmasistani.ui.common.tavernPanel
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.dnddmasistani.ui.common.AppScaffold

// M9 (İnisiyatif) ekranı InitiativeScreen.kt dosyasındadır; bu dosya yalnızca M10 Yardım ekranıdır.

/** Bir yardım kartı: başlık, tek satırlık özet ve dokununca açılan ayrıntı. */
private data class HelpCard(val title: String, val summary: String, val detail: String)

/** Kartları kategoriye göre gruplayan basit liste. */
private data class HelpCategory(val title: String, val cards: List<HelpCard>)

private val helpCategories = listOf(
    HelpCategory(
        "Sıranda Neler Yapabilirsin?",
        listOf(
            HelpCard(
                "Hareket", "Sırada her zaman yürüyebilirsin.",
                "Sıran gelince hızın kadar yol yürüyebilirsin (çoğu karakter için yaklaşık 9 metre). " +
                    "Hareketi parçalara bölebilirsin: biraz yürü, saldır, kalan yolu yürü. Hareket bir eylem harcamaz."
            ),
            HelpCard(
                "Eylem", "Her turda bir ana eylemin var.",
                "Aşağıdaki 'Eylemler' bölümündeki seçeneklerden birini seçersin. " +
                    "Ne yapacağını bilmiyorsan Saldır en güvenli başlangıçtır."
            ),
            HelpCard(
                "Bonus Eylem", "Sadece bazı yetenekler verir.",
                "Bazı sınıf yetenekleri ve büyüler 'bonus eylem' ister. Karakter kâğıdında böyle bir şey yazmıyorsa " +
                    "bonus eylemin yoktur. Turda en fazla bir bonus eylem kullanabilirsin ve eylemden ayrı sayılır."
            ),
            HelpCard(
                "Tepki", "Başkasının sırasında yapılan hızlı karşılık.",
                "Tepki, belirli bir olay olunca verdiğin anlık karşılıktır; örneğin yanından kaçan düşmana fırsat saldırısı. " +
                    "Turda bir tepki hakkın var ve yeni turun başında yenilenir."
            )
        )
    ),
    HelpCategory(
        "Eylemler: Savaş",
        listOf(
            HelpCard(
                "Saldır", "Silahınla ya da eliyle vur.",
                "Bir hedef seç, saldırı zarı için d20 at ve saldırı bonusunu ekle. " +
                    "Sonuç hedefin Zırh Sınıfı'na (AC) eşit ya da büyükse isabet eder; ardından hasar zarını atarsın."
            ),
            HelpCard(
                "Büyü Yap", "Büyü kitabından bir büyü kullan.",
                "Büyünün ne kadar sürede yapıldığına bak. Çoğu büyü bir eylem ister. " +
                    "Büyü seviyesi kadar büyü hücresi harcarsın; sıfırıncı seviye büyüler (hile büyüleri) hücre harcamaz."
            ),
            HelpCard(
                "Savun / Kaçın (Dodge)", "Bu turu savunmaya ayır.",
                "Bir sonraki sıranın başına kadar sana saldıranlar zorlanır, " +
                    "Çeviklik kurtarma zarların da avantajlı olur. Kendini korumak istediğinde iyi seçimdir."
            ),
            HelpCard(
                "Yardım Et", "Bir dostunun işini kolaylaştır.",
                "Yakınındaki bir müttefikin bir işi yaparken ya da bir düşmana saldırırken avantaj kazanmasını sağlarsın. " +
                    "Avantaj: iki d20 atıp yüksek olanı alırsın."
            ),
            HelpCard(
                "Hazırlan (Ready)", "Bir olaya karşı eylemini beklet.",
                "'Düşman kapıdan girerse ona ok atacağım' gibi bir durum ve bir eylem söylersin. " +
                    "Durum gerçekleşince tepkini harcayarak o eylemi yaparsın."
            )
        )
    ),
    HelpCategory(
        "Eylemler: Hareket ve Keşif",
        listOf(
            HelpCard(
                "Koş (Dash)", "Bu tur iki kat yol git.",
                "Eylemini harcayıp hareket mesafeni bu tur için bir kez daha kazanırsın. " +
                    "Kaçmak ya da hızla bir yere yetişmek için kullanılır."
            ),
            HelpCard(
                "Geri Çekil (Disengage)", "Fırsat saldırısı yemeden uzaklaş.",
                "Bu tur hareket ettiğinde, yanından ayrıldığın düşmanlar sana fırsat saldırısı yapamaz. " +
                    "Yakın dövüşten güvenle çıkmanın yoludur."
            ),
            HelpCard(
                "Saklan", "Gözden kaybolmaya çalış.",
                "DM senden Çeviklik (Gizlilik) kontrolü ister. Sonuç, düşmanların fark etme becerilerinden yüksekse " +
                    "gizlenmişsindir. Saklanabileceğin bir köşe ya da engel gerekir."
            ),
            HelpCard(
                "Ara", "Etrafı dikkatle incele.",
                "Gizli bir şey, tuzak ya da ipucu aradığını DM'e söyle. " +
                    "Genelde Algı ya da Araştırma kontrolü istenir; ne arayacağını açık söylemek işe yarar."
            ),
            HelpCard(
                "Eşya Kullan", "Bir eşyayı eline al ve kullan.",
                "İksir içmek, bir kolu çekmek ya da bir aleti kullanmak gibi işler bu eyleme girer. " +
                    "Basit bir eşya etkileşimini DM bazen hareketinin parçası sayabilir; sormaktan çekinme."
            )
        )
    )
)

/** M10 — "Ne Yapabilirim?" Türkçe hızlı eylem kartları. */
@Composable
fun HelpScreen(onBack: () -> Unit) {
    AppScaffold(title = "Ne Yapabilirim?", onBack = onBack) { modifier ->
        LazyColumn(
            modifier = modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Text(
                    "Sıran geldiğinde: hareket edebilir, bir eylem yapabilir ve varsa bir bonus eylem kullanabilirsin. " +
                        "Ayrıntı için bir karta dokun.",
                    style = MaterialTheme.typography.bodyLarge
                )
            }
            helpCategories.forEach { category ->
                item(key = category.title) {
                    Text(
                        category.title,
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }
                items(category.cards, key = { category.title + it.title }) { card ->
                    ExpandableHelpCard(card)
                }
            }
            item(key = "kaynaklar") {
                Text(
                    "Kaynaklar: " + com.example.dnddmasistani.data.model.NpcTemplates.ATTRIBUTION,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 24.dp)
                )
            }
        }
    }
}

/** Dokununca genişleyen kart. Açık/kapalı bilgisi rememberSaveable ile saklanır. */
@Composable
private fun ExpandableHelpCard(card: HelpCard) {
    var expanded by rememberSaveable(card.title) { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .tavernPanel()
            .clickable { expanded = !expanded }
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(card.title, style = MaterialTheme.typography.titleMedium)
            Text(card.summary, style = MaterialTheme.typography.bodyMedium)
            if (expanded) {
                Text(card.detail, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
