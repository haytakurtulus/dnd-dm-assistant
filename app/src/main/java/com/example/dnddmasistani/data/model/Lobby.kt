package com.example.dnddmasistani.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.ServerTimestamp

/**
 * Firestore: lobbies/{lobbyCode}
 *
 * Belge kimliği (id) 6 haneli lobi kodudur. Örn: "482913".
 *
 * NOT (tüm modeller için geçerli): Firestore'un `toObject()` ile belgeyi Kotlin
 * nesnesine çevirebilmesi için her alanın `var` ve varsayılan değerli olması gerekir.
 */
data class Lobby(
    @DocumentId var code: String = "",
    var dmId: String = "",
    var status: String = LobbyStatus.WAITING,
    var activeMapId: String = "",
    @ServerTimestamp var createdAt: Timestamp? = null,

    // ---- Veri modeli ekleri ----
    /** M6 SHOW_MESSAGE: DM'in oyuncu ekranlarında gösterdiği mesaj. */
    var broadcastMessage: String = "",
    /** Her yeni mesajda değişen kimlik; oyuncu aynı mesajı iki kez göstermesin diye. */
    var broadcastId: String = "",
    /** M9: inisiyatif sırası (büyükten küçüğe sıralı tutulur). Yalnızca DM yazar. */
    var initiativeOrder: List<InitiativeEntry> = emptyList(),
    /** M9: sırası gelen kişinin initiativeOrder içindeki indeksi. */
    var currentTurn: Int = 0,
    /** R1: savaş modu. Açıkken oyuncular yalnızca kendi sıralarında hareket eder. Yalnızca DM yazar. */
    var combatActive: Boolean = false,
    /** R2: her tur geçişinde artar; tokenların "bu turda harcanan hareketi" buna göre sıfırlanmış sayılır. */
    var turnSerial: Int = 0
)

/** İnisiyatif listesindeki bir satır. */
data class InitiativeEntry(
    var name: String = "",
    var value: Int = 0,
    /** İsteğe bağlı: characterId veya NPC tokenId. */
    var refId: String? = null
)

/** Lobi durumları. Firestore'da düz String olarak saklanır. */
object LobbyStatus {
    const val WAITING = "WAITING"
    const val ACTIVE = "ACTIVE"
    const val CLOSED = "CLOSED"
}
