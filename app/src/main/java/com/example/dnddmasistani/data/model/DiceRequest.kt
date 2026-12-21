package com.example.dnddmasistani.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.ServerTimestamp

/**
 * Firestore: lobbies/{lobbyCode}/diceRequests/{requestId}
 *
 * DİKKAT: [hiddenDc] oyuncu arayüzünde ASLA gösterilmemelidir.
 * Oyuncu tarafı sorgusu mutlaka `whereEqualTo("targetPlayerId", uid)` filtresi
 * içermelidir; aksi halde güvenlik kuralları sorguyu reddeder.
 */
data class DiceRequest(
    @DocumentId var id: String = "",
    var targetPlayerId: String = "",
    var diceType: String = DiceType.D20,
    var reason: String = "",
    var hiddenDc: Int? = null,
    var timeoutSeconds: Int? = null,
    var status: String = DiceRequestStatus.PENDING,
    var resultValue: Int? = null,
    /** Sonucun dökümü, ör. "d20: 13 + Bilgelik +2 = 15" (oyuncu yazar, DM görür). */
    var resultDetail: String? = null,
    /** Veri modeli eki: sıralama ve süre hesabı için oluşturulma zamanı. */
    @ServerTimestamp var createdAt: Timestamp? = null
)

object DiceRequestStatus {
    const val PENDING = "PENDING"
    const val COMPLETED = "COMPLETED"
    const val EXPIRED = "EXPIRED"
}

object DiceType {
    const val D4 = "d4"
    const val D6 = "d6"
    const val D8 = "d8"
    const val D10 = "d10"
    const val D12 = "d12"
    const val D20 = "d20"

    val all = listOf(D4, D6, D8, D10, D12, D20)

    /** "d20" -> 20 */
    fun sides(diceType: String): Int = diceType.removePrefix("d").toIntOrNull() ?: 20
}
