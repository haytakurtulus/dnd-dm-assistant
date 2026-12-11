package com.example.dnddmasistani.data.model

import com.google.firebase.firestore.DocumentId

/**
 * Firestore: lobbies/{lobbyCode}/characters/{characterId}
 *
 * Kotlin'in kendi `Char`/`Character` tipleriyle karışmaması için sınıf adı
 * `GameCharacter`. Firestore'daki koleksiyon adı yine "characters".
 */
data class GameCharacter(
    @DocumentId var id: String = "",
    var ownerPlayerId: String? = null,
    var name: String = "",
    var charClass: String = "",
    var level: Int = 1,
    var ac: Int = 10,
    var hpCurrent: Int = 10,
    var hpMax: Int = 10,
    /** Anahtarlar: [StatKeys] içindeki STR, DEX, CON, INT, WIS, CHA. */
    var stats: Map<String, Int> = StatKeys.defaultStats(),
    /** Durum etiketleri, örn. "Zehirli", "Sersem". */
    var conditions: List<String> = emptyList(),
    /** Fiziksel karakter kâğıdı fotoğrafının cihazdaki yolu (yalnızca o cihazda geçerli). */
    var localPhotoUri: String? = null,
    /** Karakter avatarı: 128x128 PNG'nin Base64'ü (bkz. AvatarImages). Masada token olarak kare çizilir. */
    var avatarBase64: String? = null,
    /** R2: yürüme hızı (fit, 5e değeri). Masada ev kuralıyla 2/3'ü kullanılır: 30 fit -> 4 kare (bkz. CombatRules). */
    var speed: Int = CombatRules.DEFAULT_SPEED_FEET
)

/** Temel nitelik anahtarları ve Türkçe karşılıkları. */
object StatKeys {
    const val STR = "STR"
    const val DEX = "DEX"
    const val CON = "CON"
    const val INT = "INT"
    const val WIS = "WIS"
    const val CHA = "CHA"

    val all = listOf(STR, DEX, CON, INT, WIS, CHA)

    val turkishNames = mapOf(
        STR to "Güç",
        DEX to "Çeviklik",
        CON to "Dayanıklılık",
        INT to "Zekâ",
        WIS to "Bilgelik",
        CHA to "Karizma"
    )

    fun defaultStats(): Map<String, Int> = all.associateWith { 10 }
}
