package com.example.dnddmasistani.data.model

import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.PropertyName

/**
 * Firestore: lobbies/{lobbyCode}/maps/{mapId}/dmSecrets/{cellKey}
 *
 * GÜVENLİK: Bu alt koleksiyonu yalnızca lobinin DM'i okuyup yazabilir (firestore.rules).
 * Belge kimliği hücre anahtarıdır ("x_y", bkz. cellKey()).
 *
 * Tetikleyiciler sunucuda değil, DM cihazındaki Firestore dinleyicisinde değerlendirilir.
 */
data class DmSecret(
    @DocumentId var cellKey: String = "",
    var dmNote: String = "",
    /** Şimdilik yalnızca [TriggerType.ON_ENTER]; null ise tetikleyici yok. */
    var triggerType: String? = null,
    /** [TriggerAction.REVEAL_NPC] veya [TriggerAction.SHOW_MESSAGE]. */
    var triggerAction: String? = null,
    /** REVEAL_NPC için npcTokenId, SHOW_MESSAGE için mesaj metni. */
    var triggerPayload: String? = null,
    @get:PropertyName("isTriggered") @set:PropertyName("isTriggered")
    var isTriggered: Boolean = false
)

object TriggerType {
    const val ON_ENTER = "ON_ENTER"
}

object TriggerAction {
    const val REVEAL_NPC = "REVEAL_NPC"
    const val SHOW_MESSAGE = "SHOW_MESSAGE"
}
