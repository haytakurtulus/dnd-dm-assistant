# D&D DM Asistanı

Aynı odada, yüz yüze **Dungeons & Dragons** oynayan yeni başlayan gruplar (1 Zindan Efendisi + 2-5 oyuncu) için
Türkçe bir Android yardımcı uygulaması.

Uygulama oyunu oynamaz, oyunu **yönetir**: harita, sis, sıra, zar ve temel kurallar telefonda takip edilir;
hikâye, kararlar ve rol yapma masada kalır. DM ile oyuncular farklı ekranlar görür (asimetrik tasarım):
DM her şeyi görür ve yönetir, oyuncu yalnızca keşfettiğini görür ve kendi karakterini oynar.

> Atatürk Üniversitesi Bilgisayar Mühendisliği — Mobil Programlama dersi projesi (2026-2027 Güz).

---

## Ekran görüntüleri

| Ana sayfa | Lobi yönetimi | QR ile katılma |
|:---:|:---:|:---:|
| <img src="docs/ekran/01_ana_sayfa.png" width="240"> | <img src="docs/ekran/02_lobi.png" width="240"> | <img src="docs/ekran/03_qr.png" width="240"> |

| Oyun masası (DM) | Hazır NPC şablonları | İnisiyatif sırası |
|:---:|:---:|:---:|
| <img src="docs/ekran/04_dm_masa.png" width="240"> | <img src="docs/ekran/06_npc_sablonlari.png" width="240"> | <img src="docs/ekran/07_inisiyatif.png" width="240"> |

**Görselden harita:** hazır bir harita görseli seçilir, ızgara oturtulur, duvarlar boyanır.

| Izgarayı oturtma | Görünmez duvarları boyama | Masada (otomatik görüş) |
|:---:|:---:|:---:|
| <img src="docs/ekran/05_gorsel_hizalama.png" width="240"> | <img src="docs/ekran/05b_duvar_boyama.png" width="240"> | <img src="docs/ekran/04b_gorsel_harita_masa.png" width="240"> |

| Tanınmış bir macera haritası* | Masada | Zarlar |
|:---:|:---:|:---:|
| <img src="docs/ekran/10_cragmaw_hizalama.png" width="240"> | <img src="docs/ekran/11_cragmaw_masa.png" width="240"> | <img src="docs/ekran/08_zar_istegi.png" width="240"> |

<sub>* Cragmaw Hideout haritası © Wizards of the Coast (çizim: Mike Schley). Yalnızca "hazır bir harita da
kullanılabilir" göstermek için denendi; görsel bu depoda ve uygulamada yer almaz.</sub>

---

## Özellikler

**Harita**
- Karo kütüphanesi (zemin, duvar, kapı, su, orman, eşya) ve galeriden özel karo içe aktarma.
- Harita editörü: karo koyma, karo üstüne eşya, döndürme, sürükleyerek boyama, başlangıç noktası.
- **Görselden harita:** hazır bir harita görselini ızgaraya oturt, görünmez duvar/kapı kareleri işaretle.
- Haritalar arası geçiş noktaları: oyuncu kapıya gelince DM onaylar, masa sonraki haritaya geçer.

**Oyun masası**
- Gerçek zamanlı senkron (Firestore): tokenlar sürüklenir, herkes aynı anda görür.
- Sis: DM kareleri dokunarak açar; ya da **otomatik görüş** (6 kare, duvar ve kapı arkası görünmez, grup ortak görür).
- DM'e özel gizli katman: gizli notlar, görünmez NPC'ler, "oyuncu şu kareye girince" tetikleyicileri.
- Hazır NPC şablonları (SRD 5.1): can ve AC otomatik gelir; can çubuğu yalnızca DM'de görünür.

**Kurallar (yönlendirmeden)**
- Savaş modu ve sıra kilidi: savaşta oyuncu yalnızca kendi sırasında hareket eder; sırası gelenin portresi herkesin ekranında.
- Hız sınırı (5-10-5 çapraz kuralı), duvara bırakmama, durum etkileri (Yere Düşmüş, Bilinçsiz ...).
- İnisiyatif: herkes için tek tuşla atış ve sıralama.

**Zar ve karakter**
- Sanal zar (d4-d20, çoklu zar, avantaj/dezavantaj), karakter kâğıdından yetenek değiştiricisi ve yetkinlik bonusu.
- **Telefonu sallayarak zar atma** (ivmeölçer), fiziksel zar sonucunu elle girme.
- DM'den oyuncuya **zar isteği**: gizli zorluk (DC), süre, **titreşimli** uyarı.
- Türkçe karakter kâğıdı, avatar, durum etiketleri ve açıklamaları; oturum günlüğü.

**Lobi**
- 6 haneli kodla ya da **QR kodu kamerayla okutarak** katılma (CameraX + ML Kit, cihaz üstünde).

---

## Teknoloji

| Katman | Seçim |
|---|---|
| Dil / arayüz | Kotlin, Jetpack Compose, Material 3 |
| Mimari | Düz MVVM: `Screen` + `ViewModel` + `StateFlow` + `Repository` |
| Bulut | Firebase Authentication (DM: e-posta/şifre, oyuncu: anonim), Cloud Firestore (ücretsiz Spark planı) |
| Yerel | Room (harita kütüphanesi, zar geçmişi), dosya sistemi (karo ve harita görselleri) |
| Donanım | Kamera (QR, galeri), ivmeölçer (sallayarak zar), titreşim (zar isteği, sıra) |

Tasarım kararları:
- **Kota koruması:** token sürüklenirken Firestore'a yazılmaz; yalnızca parmak kalkınca tek yazma yapılır.
- **Sunucu kodu yok:** tetikleyiciler, harita geçişleri ve otomatik görüş DM cihazında hesaplanır
  (Cloud Functions ve Firebase Storage kullanılmaz; görseller Base64 olarak küçük Firestore belgelerinde taşınır).
- Erişim `firestore.rules` ile sınırlanır: gizli notları yalnızca DM okur, oyuncu yalnızca kendi tokenını taşır.

---

## Derleme ve çalıştırma

Gerekenler: Android Studio (güncel sürüm), JDK 17+, Android 7.0 (API 24) ve üstü bir cihaz ya da emülatör.

1. Firebase konsolunda bir proje oluştur, Android uygulaması ekle (paket adı: `com.example.dnddmasistani`).
2. **Authentication:** "E-posta/Şifre" ve "Anonim" giriş yöntemlerini aç.
3. **Firestore** veritabanını oluştur; `firestore.rules` dosyasının içeriğini "Kurallar" sekmesine yapıştırıp yayınla.
4. İndirdiğin `google-services.json` dosyasını `app/` klasörüne koy (bu dosya depoya eklenmez).
5. Projeyi Android Studio'da aç ve çalıştır, ya da:
   ```
   ./gradlew assembleDebug
   ./gradlew testDebugUnitTest
   ```

Hızlı deneme: DM olarak kayıt ol → **Haritalarım → Örnek Macerayı Ekle** → **Lobi Oluştur** → haritayı
masaya koy → ikinci cihazda **Oyuncu** → kodu yaz ya da QR'ı okut.

---

## Proje yapısı

```
app/src/main/java/com/example/dnddmasistani/
├── data/
│   ├── model/        Ortak veri sınıfları ve kurallar (CombatRules, Vision, NpcTemplates ...)
│   ├── repository/   Firestore ve Room erişimi
│   ├── local/        Room veritabanı
│   └── tiles/        Karo ve harita görseli yükleme
├── navigation/       Ekran adresleri ve gezinme
└── ui/
    ├── map/, tiles/  Karo kütüphanesi, harita editörü, görselden harita
    ├── lobby/        Lobi, QR
    ├── board/, gm/   Oyun masası, sis, DM gizli paneli, tetikleyiciler
    ├── character/    Karakter kâğıdı
    ├── dice/         Zar ve zar istekleri
    └── help/         İnisiyatif ve yardım
firestore.rules       Firestore güvenlik kuralları
tools/                Karo üretme/aktarma ve yük testi betikleri (Python)
```

---

## Lisanslar

Yaratık değerleri SRD 5.1'den alınmıştır (CC BY 4.0). Ayrıntılar ve kullanılan kütüphaneler:
[`docs/LISANSLAR.md`](docs/LISANSLAR.md).

Bu depo özeldir (private); kod ders projesi kapsamında geliştirilmektedir.
