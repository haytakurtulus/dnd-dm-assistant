package com.example.dnddmasistani.data.model

import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.PropertyName
import kotlinx.serialization.Serializable

/**
 * Firestore: lobbies/{lobbyCode}/maps/{mapId}
 *
 * tiles  -> anahtar "x_y" (bkz. [cellKey]), değer [TileCell]
 * tokens -> anahtar tokenId, değer [Token]
 */
data class GameMap(
    @DocumentId var id: String = "",
    var title: String = "",
    var width: Int = 10,
    var height: Int = 10,
    var tiles: Map<String, TileCell> = emptyMap(),
    var tokens: Map<String, Token> = emptyMap(),
    /** Başlangıç noktası ("x_y"): yeni oyuncu ve NPC tokenları buraya konur. null = sol üst köşe. */
    var startCell: String? = null,
    /**
     * Geçiş noktaları: "x_y" -> hedef haritanın id'si. Bir oyuncu tokenı bu kareye girince DM cihazı
     * "sonraki haritaya geçilsin mi?" diye sorar; onaylanırsa masa hedef haritaya geçer ve
     * oyuncu tokenları hedefin başlangıç noktasına konur.
     */
    var exits: Map<String, String> = emptyMap(),
    /** Görselden harita: zemin görselinin kimliği (bkz. ImageMap, MapImages). null = karolardan harita. */
    var imageId: String? = null
) {
    @Exclude
    fun tileAt(x: Int, y: Int): TileCell? = tiles[cellKey(x, y)]

    /** Başlangıç noktası (yoksa ya da harita dışındaysa 0,0). */
    @Exclude
    fun startXY(): Pair<Int, Int> {
        val parts = startCell?.split("_")?.mapNotNull { it.toIntOrNull() }
        if (parts == null || parts.size != 2) return 0 to 0
        val (x, y) = parts
        return if (x in 0 until width && y in 0 until height) x to y else 0 to 0
    }

    /** Haritada kullanılan tüm karo kimlikleri (zemin + üst katman). */
    @Exclude
    fun allTileIds(): Set<String> =
        tiles.values.flatMap { listOfNotNull(it.tileAssetId, it.overlayAssetId) }.filter { it.isNotBlank() && !ImageMap.isInvisible(it) }.toSet()

    companion object {
        const val MIN_SIZE = 10
        const val MAX_SIZE = 25
    }
}

/** Bir ızgara hücresi. (@Serializable: Room'da JSON olarak saklanabilsin diye.) */
@Serializable
data class TileCell(
    /** Karo varlık kimliği, örn. "floor/stone_01" veya özel karo için "custom/<uuid>". */
    var tileAssetId: String = "",
    /** false ise karo oyunculara sisli (kapalı) görünür. */
    @get:PropertyName("isRevealed") @set:PropertyName("isRevealed")
    var isRevealed: Boolean = false,
    /** Zemin karosunun dönüşü: 90°'lik adım sayısı (0-3, saat yönünde). */
    var rotation: Int = 0,
    /** Üst katman karosu (ör. tahta zemin üstünde sandık). Şeffaf arka planlı olmalı. null = yok. */
    var overlayAssetId: String? = null,
    /** Üst katman karosunun dönüşü (0-3). */
    var overlayRotation: Int = 0
)

/**
 * Haritadaki bir token (oyuncu karakteri veya NPC).
 *
 * KURAL (güvenlik kuralları buna dayanır): PC tokenlarının anahtarı
 * (tokenId) o tokenı yöneten oyuncunun uid'sidir. Böylece oyuncu yalnızca
 * kendi tokenını taşıyabilir. NPC tokenları için anahtar serbesttir (örn. "npc_<uuid>").
 */
data class Token(
    var name: String = "",
    var type: String = TokenType.PC,
    var x: Int = 0,
    var y: Int = 0,
    /** true ise yalnızca DM görür (gizli NPC). */
    @get:PropertyName("isHidden") @set:PropertyName("isHidden")
    var isHidden: Boolean = false,
    /** PC için characterId, NPC için isteğe bağlı referans. */
    var refId: String? = null,
    /** R2: [movedTurn] numaralı turda harcanan hareket (kare). Aynı onDragEnd yazımıyla gider. */
    var movedSquares: Int = 0,
    var movedTurn: Int = -1,
    /** Yalnızca NPC: can ve zırh sınıfı (DM takip eder; oyuncu ekranında can çubuğu gösterilmez). null = girilmedi. */
    var hpMax: Int? = null,
    var hpCurrent: Int? = null,
    var ac: Int? = null,
    /** Hazır şablondan eklendiyse şablon kimliği (bkz. NpcTemplates); token görseli assets/npc/<id>.png. */
    var templateId: String? = null
) {
    /** NPC'nin canı girilmiş ve 0'a düşmüş mü? */
    @Exclude
    fun isNpcDown(): Boolean = type == TokenType.NPC && hpMax != null && (hpCurrent ?: 0) <= 0
}

object TokenType {
    const val PC = "PC"
    const val NPC = "NPC"
}

/** Izgara hücresi anahtarı: (3, 5) -> "3_5". tiles map'i ve dmSecrets belge kimliği bunu kullanır. */
fun cellKey(x: Int, y: Int): String = "${x}_${y}"
