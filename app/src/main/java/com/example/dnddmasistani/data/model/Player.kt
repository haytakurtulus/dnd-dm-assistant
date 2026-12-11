package com.example.dnddmasistani.data.model

import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.PropertyName

/**
 * Firestore: lobbies/{lobbyCode}/players/{playerId}
 *
 * KURAL: playerId == oyuncunun anonim Firebase Auth uid'si.
 * Güvenlik kuralları "lobi üyesi mi?" kontrolünü bu belgenin varlığıyla yapar.
 */
data class Player(
    @DocumentId var id: String = "",
    var displayName: String = "",
    var assignedCharacterId: String? = null,
    // "is" ile başlayan Boolean alanlarda Firestore alan adını sabitliyoruz,
    // aksi halde Firestore bunu "online" olarak kaydeder.
    @get:PropertyName("isOnline") @set:PropertyName("isOnline")
    var isOnline: Boolean = false
)
