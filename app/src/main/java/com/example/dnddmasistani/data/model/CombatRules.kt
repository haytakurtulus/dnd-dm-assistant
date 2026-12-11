package com.example.dnddmasistani.data.model

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Ek Kapsam R1-R3 (2026-11-25): D&D 5e hareket kuralları — tek yerde, sade fonksiyonlar.
 *
 *  - 1 kare = 5 fit. Çapraz adımlar "5-10-5" sayılır (5e DMG isteğe bağlı kuralı): 1. çapraz 1 kare,
 *    2. çapraz 2 kare, 3. çapraz 1 kare ... Böylece çapraz yürümek düz yürümekten kârlı olmaz.
 *  - Ev kuralı (küçük masa haritaları): karakter kâğıdındaki hız fit olarak kalır, masada 2/3'ü kullanılır
 *    (30 fit -> 4 kare). Değiştirmek için yalnızca [HOUSE_SPEED_NUM]/[HOUSE_SPEED_DEN] değişir.
 *  - Savaş (combatActive) açıkken oyuncu yalnızca kendi sırasında ve hızı kadar kare gidebilir.
 *  - Bazı durumlar (Yakalanmış, Felçli, Bilinçsiz, Taşlaşmış) ve HP <= 0 hızı 0 yapar.
 *  - Yere Düşmüş: hız yarıya iner (Paket A).
 *
 * Otomatik savaş motoru YOK: saldırı/hasar hesaplanmaz, duvar/engel kontrolü yapılmaz (DM hakemdir).
 */
object CombatRules {

    const val FEET_PER_SQUARE = 5
    const val DEFAULT_SPEED_FEET = 30

    /** Ev kuralı: masada hızın 2/3'ü kullanılır (30 fit = 6 kare yerine 4 kare). */
    const val HOUSE_SPEED_NUM = 2
    const val HOUSE_SPEED_DEN = 3

    /** Bu durumlardaki karakter yerinden kımıldayamaz (5e: hız 0). */
    val IMMOBILIZING_CONDITIONS = setOf("Yakalanmış", "Felçli", "Bilinçsiz", "Taşlaşmış")

    /**
     * İki kare arasındaki hareket maliyeti (kare). 5-10-5 kuralı: çapraz adımların her ikincisi 2 kare.
     * Örnek: 1 ileri + 1 sağ = 1, 2 çapraz = 3, 3 çapraz = 4, 3 ileri + 1 sağ = 3.
     */
    fun distance(ax: Int, ay: Int, bx: Int, by: Int): Int {
        val dx = abs(ax - bx)
        val dy = abs(ay - by)
        val diagonal = min(dx, dy)
        val straight = max(dx, dy) - diagonal
        return straight + diagonal + diagonal / 2
    }

    /** HP 0 veya "Bilinçsiz" etiketi: token gri çizilir. */
    fun isDown(c: GameCharacter): Boolean = c.hpCurrent <= 0 || "Bilinçsiz" in c.conditions

    /** Hızı 0 yapan sebep (yoksa null). Ekranda "Etkin hız: 0 (Yakalanmış)" gibi gösterilir. */
    fun immobileReason(c: GameCharacter): String? = when {
        c.hpCurrent <= 0 -> "HP 0"
        else -> c.conditions.firstOrNull { it in IMMOBILIZING_CONDITIONS }
    }

    /**
     * Yere düşmüş karakter ayağa kalkmak için hızının yarısını harcar (5e). Basitleştirme:
     * o tur hızı yarıya iner. DM durumu karakter kâğıdından kaldırınca normale döner.
     */
    const val PRONE = "Yere Düşmüş"

    /** Bir turda gidilebilecek kare sayısı (durumlar dahil). */
    fun speedSquares(c: GameCharacter): Int {
        if (immobileReason(c) != null) return 0
        val squares = c.speed / FEET_PER_SQUARE * HOUSE_SPEED_NUM / HOUSE_SPEED_DEN
        return if (PRONE in c.conditions) squares / 2 else squares
    }

    /** Hızı düşüren ama sıfırlamayan durum için kısa açıklama (yoksa null). */
    fun slowReason(c: GameCharacter): String? =
        if (immobileReason(c) == null && PRONE in c.conditions) "$PRONE: yarı hız" else null

    /** Bu turda kalan hareket (kare). Token başka bir turda hareket ettiyse harcama sayılmaz. */
    fun remainingSquares(c: GameCharacter, token: Token, turnSerial: Int): Int {
        val used = if (token.movedTurn == turnSerial) token.movedSquares else 0
        return (speedSquares(c) - used).coerceAtLeast(0)
    }

    /** Savaşta sıranın kimde olduğu (liste boşsa null). */
    fun currentEntry(lobby: Lobby): InitiativeEntry? = lobby.initiativeOrder.getOrNull(lobby.currentTurn)

    /** Sıra bu karakterde mi? */
    fun isTurnOf(lobby: Lobby, characterId: String?): Boolean =
        characterId != null && currentEntry(lobby)?.refId == characterId
}
