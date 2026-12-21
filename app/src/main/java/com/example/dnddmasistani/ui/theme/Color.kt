package com.example.dnddmasistani.ui.theme

import androidx.compose.ui.graphics.Color

// "Ejderha" paleti (karışım): D&D'nin kırmızı-siyah-altın dili + katman/kontrast ayarları.
//  - zemin ve normal kartlar kırmızıya çalan koyu taş (saf siyah ya da lacivert değil),
//  - asıl düğmeler kan kırmızısı, öne çıkan paneller yakut/öküz kanı kadife (köşelerde pirinç perçin),
//  - altın yalnızca başlık, ince çerçeve ve küçük parıltılarda; açık araç düğmeleri dövme bronz,
//  - zemine üstten meşale ışığı, kenarlara vinyet, üstüne çok silik parşömen dokusu ve pusula çizgileri.
// Tüm cihazlarda aynı görünsün diye Android 12'nin duvar kâğıdı renkleri (dynamic color) kullanılmaz.

// Eskitilmiş altın / pirinç: başlıklar, metalik çerçeveler, madalyon halkaları
val Gold = Color(0xFFDAB266)
val GoldBright = Color(0xFFF3D590)
val GoldDeep = Color(0xFF8C6629)
val OnGold = Color(0xFF1F1403)

// Kan kırmızısı: asıl düğmeler
val Crimson = Color(0xFF9E1F26)
val CrimsonBright = Color(0xFFC23A3C)
val CrimsonDeep = Color(0xFF5E0D13)
val CrimsonEdge = Color(0xFF3E0A0D)

// Sıcak taş vurgu yüzeyi (zar kutusu, aktif tur): kırmızı panellerden ve doğal 1 kutusundan ayrı dursun
val GoldContainer = Color(0xFF3A2620)
val OnGoldContainer = Color(0xFFF6E6C8)

// Yakut / öküz kanı kadife: öne çıkan paneller (Zindan Efendisi, Lobi Kodu, Oyun Masası)
val OxbloodTop = Color(0xFF5E1F24)
val OxbloodMid = Color(0xFF3A1216)
val OxbloodBottom = Color(0xFF1E0A0C)

// Dövme bronz: açık (seçili) araç düğmesi
val BronzeTop = Color(0xFF4C381C)
val BronzeBottom = Color(0xFF261B0D)

// Şarap: ikincil vurgu, seçili çipler (d20, Avantaj)
val Burgundy = Color(0xFFE08883)
val OnBurgundy = Color(0xFF3E090C)
val BurgundyContainer = Color(0xFF4E1C22)
val OnBurgundyContainer = Color(0xFFFFDFE1)

// Büyülü yeşim: masadaki "şu an masada" etiketi, bilgi vurguları
val Teal = Color(0xFF6CCDB3)
val OnTeal = Color(0xFF042E25)
val TealContainer = Color(0xFF173F38)
val OnTealContainer = Color(0xFFC9F7EA)

// Zemin katmanları: kırmızıya çalan koyu taş, yukarıdan aşağı hafif koyulaşır
val Night = Color(0xFF120B0B)
val NightTop = Color(0xFF1B1111)
val NightBottom = Color(0xFF0A0606)
val NightSurface = Color(0xFF1D1413)
val NightSurfaceHigh = Color(0xFF2A1D1B)
val NightSurfaceHighest = Color(0xFF382724)

// Yazı ve çizgiler
val Parchment = Color(0xFFF3E7D2)
val ParchmentDim = Color(0xFFC4B29C)
val Outline = Color(0xFF8E7A6A)
val OutlineDim = Color(0xFF4A3330)

// Hata tonları (temayla uyumlu)
val CrimsonError = Color(0xFFFF8882)
val OnCrimsonError = Color(0xFF4A070B)
val CrimsonErrorContainer = Color(0xFF541820)
val OnCrimsonErrorContainer = Color(0xFFFFDAD8)

// Ortam ışıkları
val EmberGlow = Color(0x40B8402A)     // üstten düşen kızıl meşale ışığı
val TorchHalo = Color(0x22E89B42)     // başlık arkasında dar mum parıltısı
val ArcaneMist = Color(0x10394E7A)    // altta çok hafif soğuk taş/ay ışığı (sıcak-soğuk dengesi)
val VignetteEdge = Color(0xB8050303)  // kenar karartması
