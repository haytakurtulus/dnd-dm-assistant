package com.example.dnddmasistani.data.repository

import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.tasks.await

/**
 * Giriş işlemleri (M0).
 *  - DM: e-posta + şifre
 *  - Oyuncu: anonim giriş (hesap gerekmez)
 *
 * `await()` Firebase'in Task nesnesini coroutine içinde beklememizi sağlar
 * (kotlinx-coroutines-play-services kütüphanesinden gelir).
 */
class AuthRepository {

    // `by lazy`: Firebase'e ilk ihtiyaç duyulduğunda bağlanır. google-services.json
    // henüz eklenmemişse uygulama açılışta çökmesin diye böyle yapıldı.
    private val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }

    val currentUserId: String?
        get() = auth.currentUser?.uid

    val isDmSignedIn: Boolean
        get() = auth.currentUser?.isAnonymous == false

    suspend fun signInDm(email: String, password: String): Result<String> = runCatching {
        auth.signInWithEmailAndPassword(email, password).await().user!!.uid
    }

    suspend fun registerDm(email: String, password: String): Result<String> = runCatching {
        auth.createUserWithEmailAndPassword(email, password).await().user!!.uid
    }

    suspend fun signInPlayerAnonymously(): Result<String> = runCatching {
        // Zaten anonim girişliyse aynı uid'yi kullan (lobiye yeniden bağlanabilsin).
        val existing = auth.currentUser
        if (existing != null && existing.isAnonymous) {
            existing.uid
        } else {
            auth.signInAnonymously().await().user!!.uid
        }
    }

    fun signOut() = auth.signOut()
}
