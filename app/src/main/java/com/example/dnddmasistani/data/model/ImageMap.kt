package com.example.dnddmasistani.data.model

/**
 * Görselden harita: zemin hazır bir görseldir, kareler ise GÖRÜNMEZ karolardır.
 * Kimlikler bilerek "zemin/", "duvar/", "kapi/" ile başlar: duvar engeli, otomatik görüş, sis ve
 * geçişler normal karolarla aynı koddan geçer; ayrı kural yazmaya gerek kalmaz.
 */
object ImageMap {
    const val FLOOR = "zemin/_gorsel"
    const val WALL = "duvar/_gorsel"
    const val DOOR = "kapi/_gorsel"

    /** Bu karo çizilmez mi? (altındaki harita görseli görünür) */
    fun isInvisible(tileAssetId: String?): Boolean =
        tileAssetId == FLOOR || tileAssetId == WALL || tileAssetId == DOOR
}

/**
 * Firestore: lobbies/{lobbyCode}/mapImages/{imageId}
 * Harita görselinin JPEG'i (Base64). Harita belgesinden AYRI tutulur: yoksa her token hareketinde
 * bütün görsel yeniden inerdi. Oyuncu cihazı bir kez indirip dosyaya yazar (bkz. MapImages).
 */
data class MapImageData(
    var dataBase64: String = ""
)
