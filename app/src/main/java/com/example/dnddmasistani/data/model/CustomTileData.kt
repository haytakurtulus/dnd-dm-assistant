package com.example.dnddmasistani.data.model

import com.google.firebase.firestore.DocumentId

/**
 * Firestore: lobbies/{lobbyCode}/customTiles/{tileId}
 *
 * Veri modeli eki. Firebase Storage kullanamadığımız (Spark planı) için DM'in
 * içe aktardığı özel karolar oyunculara küçük (128x128 WEBP/PNG) Base64 metin
 * olarak bu koleksiyonla gönderilir. Belge kimliği, "custom/<uuid>" tileAssetId'sindeki
 * <uuid> kısmıdır. Oyuncu cihazı indirip yerel dosyaya yazar (bkz. TileImages).
 *
 * Firestore belge sınırı 1 MB; 128x128 görsel ~10-30 KB tutar.
 */
data class CustomTileData(
    @DocumentId var id: String = "",
    var name: String = "",
    var dataBase64: String = ""
)
