# Lisanslar ve Kaynaklar

## Yaratık değerleri — SRD 5.1 (CC BY 4.0)
Hazır NPC şablonlarındaki can, AC, hız ve zorluk değerleri (`data/model/NpcTemplates.kt`):

> This work includes material taken from the System Reference Document 5.1 ("SRD 5.1") by Wizards of the Coast LLC
> and available at https://dnd.wizards.com/resources/systems-reference-document. The SRD 5.1 is licensed under the
> Creative Commons Attribution 4.0 International License available at https://creativecommons.org/licenses/by/4.0/legalcode.

Türkçe adlar ve uyarlama bu projeye aittir. Aynı kaynak gösterimi uygulamada "Ne Yapabilirim?" ekranının sonunda yer alır.

## Görseller
- Resmi D&D görselleri (Monster Manual, D&D Beyond vb.) **kullanılmaz** (telifli).
- Karolar ve NPC görselleri ekibin kendi ürettiği görsellerdir (Stable Diffusion / kendi LoRA'mız).
- README'deki iki ekran görüntüsünde görülen **Cragmaw Hideout** haritası © Wizards of the Coast'a aittir
  (çizim: Mike Schley). "Görselden harita" özelliğini göstermek için yalnızca deneme cihazında kullanıldı;
  görsel dosyası bu depoda ve uygulamada **yoktur**.

## Yazılım kütüphaneleri
- ZXing core (Apache 2.0): lobi QR kodunu üretme.
- CameraX (Apache 2.0) + Google ML Kit Barcode Scanning (Google API Hizmet Şartları): QR okuma, cihaz üstünde.
- Firebase (Auth, Firestore), AndroidX / Jetpack Compose, Room, kotlinx-serialization (Apache 2.0).
