# D&D DM Asistanı

Aynı odada, yüz yüze **Dungeons & Dragons** oynayan yeni başlayan gruplar (1 Zindan Efendisi + 2-5 oyuncu) için
Türkçe bir Android yardımcı uygulaması. Kotlin + Jetpack Compose ile yazılmış bir mobil programlama dersi projesidir.

Uygulama oyunu oynamaz, oyunu **yönetir**: harita, sis, sıra, zar ve temel kurallar telefonda takip edilir;
hikâye, kararlar ve rol yapma masada kalır. DM her şeyi görür ve yönetir, oyuncu yalnızca keşfettiğini görür.

> **Bu depoda Firebase yapılandırması yoktur.** Derlemek için kendi ücretsiz Firebase projeni bağlaman gerekir:
> [Kurulum](#kurulum) (yaklaşık 10 dakika).

## Ekran görüntüleri

| Ana sayfa | Lobi yönetimi | QR ile katılma |
|:---:|:---:|:---:|
| <img src="docs/ekran/01_ana_sayfa.png" width="240"> | <img src="docs/ekran/02_lobi.png" width="240"> | <img src="docs/ekran/03_qr.png" width="240"> |

| Oyun masası (DM) | Hazır NPC şablonları | Harita editörü |
|:---:|:---:|:---:|
| <img src="docs/ekran/04_dm_masa.png" width="240"> | <img src="docs/ekran/06_npc_sablonlari.png" width="240"> | <img src="docs/ekran/05_mahzen_editor.png" width="240"> |

| Duvar boyama | İnisiyatif sırası | Zarlar |
|:---:|:---:|:---:|
| <img src="docs/ekran/05b_duvar_boyama.png" width="240"> | <img src="docs/ekran/07_inisiyatif.png" width="240"> | <img src="docs/ekran/08_zar_istegi.png" width="240"> |

## Özellikler

**Harita**
- Hazır karo kütüphanesi (zemin, duvar, kapı, su, orman, eşya) ve galeriden özel karo.
- Harita editörü: karo koyma, üstüne eşya, döndürme, sürükleyerek boyama, başlangıç noktası.
- Görselden harita: hazır bir harita görselini ızgaraya oturt, görünmez duvar ve kapıları işaretle.
- Haritalar arası geçiş ve iki hazır eğitim haritası.

**Oyun masası**
- Gerçek zamanlı token senkronu.
- Sis: DM elle açar ya da otomatik görüş kullanılır (6 kare; duvar ve kapı arkası görünmez).
- DM'e özel gizli notlar, gizli NPC'ler ve "oyuncu bu kareye girince" tetikleyicileri.
- Hazır NPC şablonları (SRD 5.1).
- Savaş modu, sıra kilidi, inisiyatif ve hız sınırı (5-10-5 çapraz kuralı).

**Zar ve karakter**
- d4-d20, çoklu zar, avantaj/dezavantaj; **telefonu sallayarak zar atma**.
- DM'den oyuncuya gizli zorluklu (DC), titreşimli zar isteği.
- Türkçe karakter kâğıdı, hazır avatarlar, durum etiketleri.

**Lobi:** 6 haneli kodla ya da QR kodunu kamerayla okutarak katılma.

## Teknoloji

| Katman | Seçim |
|---|---|
| Dil / arayüz | Kotlin, Jetpack Compose, Material 3 |
| Mimari | MVVM: `Screen` + `ViewModel` + `StateFlow` + `Repository` |
| Bulut | Firebase Authentication, Cloud Firestore (ücretsiz Spark planı) |
| Yerel | Room, dosya sistemi |
| Donanım | Kamera (CameraX + ML Kit), ivmeölçer, titreşim |

- **Kota koruması:** token sürüklenirken Firestore'a yazılmaz; parmak kalkınca tek yazma yapılır.
- **Sunucu kodu yok:** tetikleyiciler ve otomatik görüş DM cihazında hesaplanır. Cloud Functions ve Firebase Storage
  kullanılmaz; görseller küçük Firestore belgelerinde Base64 olarak taşınır.
- Erişim [`firestore.rules`](firestore.rules) ile sınırlanır.

## Kurulum

Gerekenler: güncel Android Studio, internet bağlantısı, Android 7.0 (API 24) ve üstü bir cihaz ya da emülatör.
JDK'yı ayrıca kurman gerekmez; Gradle gereken sürümü (25) indirir.

### 1. Firebase projesini hazırla

1. [Firebase konsolu](https://console.firebase.google.com) → **Proje ekle** (Google Analytics gerekmez).
2. Proje sayfasında Android simgesi → paket adı **`com.example.dnddmasistani`** → uygulamayı kaydet.
3. İndirilen `google-services.json` dosyasını **`app/`** klasörüne koy.
4. **Authentication → Sign-in method:** "E-posta/Şifre" ve "Anonim" girişlerini aç.
5. **Firestore Database → Veritabanı oluştur** (üretim modu, sana yakın bir bölge).
6. **Firestore → Kurallar:** `firestore.rules` dosyasının tamamını yapıştır → **Yayınla**.

Ücretsiz Spark planı yeterlidir, kredi kartı gerekmez.

> `google-services.json` dosyasını depoya **ekleme**; `.gitignore` onu zaten dışarıda tutar. Herkese açık durursa
> başkaları senin kotanı kullanabilir.

### 2. Derle ve çalıştır

Projeyi Android Studio'da aç, Gradle eşitlemesi bitince ▶ **Run** de. Komut satırından:

```
./gradlew assembleDebug        # Windows: gradlew.bat assembleDebug
./gradlew testDebugUnitTest
```

APK: `app/build/outputs/apk/debug/app-debug.apk`

### 3. İlk oyun

1. **DM:** Zindan Efendisi → e-posta ve şifre yaz → **Yeni DM Hesabı Oluştur**.
2. **Haritalarım → Eğitim Haritalarını Ekle (2 harita)**.
3. **Lobi Oluştur / Devam Et → Yeni Lobi Oluştur** → listeden bir haritada **Masaya Koy**.
4. **Oyuncu** (ikinci cihaz): Oyuncu → kodu yaz ya da **QR Okut** → karakterini oluştur → **Oyun Masası**.

### Sık karşılaşılan sorunlar

| Belirti | Çözüm |
|---|---|
| `File google-services.json is missing` | Dosya `app/` klasöründe değil (1. bölüm, 3. adım) |
| Hesap açılmıyor ya da oyuncu katılamıyor | E-posta/Şifre ve Anonim girişleri kapalı (4. adım) |
| `PERMISSION_DENIED` ya da veriler gelmiyor | Firestore kuralları yayınlanmamış (6. adım) |

## Proje yapısı

```
app/src/main/java/com/example/dnddmasistani/
├── data/
│   ├── model/        Veri sınıfları ve kurallar (CombatRules, Vision, NpcTemplates ...)
│   ├── repository/   Firestore ve Room erişimi
│   ├── local/        Room veritabanı
│   ├── avatar/       Avatar görselleri
│   └── tiles/        Karo ve harita görselleri
├── navigation/       Ekranlar arası gezinme
└── ui/               Ekranlar ve ViewModel'ler (lobby, board, gm, map, tiles, dice, character, help ...)
app/src/main/assets/  Karo, NPC ve avatar görselleri
firestore.rules       Firestore güvenlik kuralları
tools/                Görsel hazırlama betikleri (Python)
```

## Lisanslar

Yaratık değerleri SRD 5.1'den alınmıştır (CC BY 4.0). Yazı tipi, görseller ve kütüphaneler:
[`docs/LISANSLAR.md`](docs/LISANSLAR.md). Wizards of the Coast ile bağlantılı değildir.
