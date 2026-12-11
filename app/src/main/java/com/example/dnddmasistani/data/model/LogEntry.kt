package com.example.dnddmasistani.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.ServerTimestamp

/**
 * Firestore: lobbies/{lobbyCode}/log/{id} — oturum günlüğü satırı.
 * Yalnızca DM cihazı yazar ve okur (güvenlik kuralı). Olaylar DM cihazında olduğu anda yazılır
 * (savaş başladı, tetikleyici, NPC yere serildi, uzun dinlenme, DM notu ...).
 * Zar sonuçları ayrıca yazılmaz: günlük ekranı tamamlanmış zar isteklerini de araya karıştırır.
 */
data class LogEntry(
    @DocumentId var id: String = "",
    var text: String = "",
    /** Satırın simgesini seçmek için tür (bkz. [LogKind]). */
    var kind: String = LogKind.EVENT,
    @ServerTimestamp var createdAt: Timestamp? = null
)

object LogKind {
    const val EVENT = "EVENT"    // genel olay
    const val COMBAT = "COMBAT"  // savaş / sıra
    const val NOTE = "NOTE"      // DM'in elle yazdığı not
    const val DICE = "DICE"      // zar isteği sonucu (ekranda birleştirilir, belge olarak yazılmaz)
}
