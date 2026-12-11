package com.example.dnddmasistani.ui.character

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import com.example.dnddmasistani.data.avatar.AvatarImages
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.dnddmasistani.data.model.CombatRules
import com.example.dnddmasistani.data.model.GameCharacter
import com.example.dnddmasistani.data.model.StatKeys
import com.example.dnddmasistani.data.repository.AuthRepository
import com.example.dnddmasistani.data.repository.CharacterRepository
import com.example.dnddmasistani.navigation.Routes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Durum etiketleri (DM bunları karaktere ekleyip çıkarır). */
val ALL_CONDITIONS = listOf(
    "Zehirli", "Sersem", "Kör", "Sağır", "Korkmuş", "Yakalanmış", "Felçli",
    "Yere Düşmüş", "Bilinçsiz", "Büyülenmiş", "Taşlaşmış", "Görünmez", "Bitkin"
)

/**
 * Durumların kısa Türkçe açıklaması (5e kurallarının özeti; masada hızlı başvuru için).
 * Uygulama bunlardan yalnızca hız kurallarını uygular (bkz. CombatRules); gerisini DM yorumlar.
 */
val CONDITION_INFO = mapOf(
    "Zehirli" to "Saldırı atışlarında ve yetenek kontrollerinde dezavantaj.",
    "Sersem" to "Hareket edemez, eylem ve tepki yapamaz, ancak kekeleyerek konuşur. Güç ve Çeviklik kurtarma atışlarında otomatik başarısız; ona yapılan saldırılar avantajlı.",
    "Kör" to "Göremez; görmeye dayalı kontrollerde otomatik başarısız. Kendi saldırıları dezavantajlı, ona yapılan saldırılar avantajlı.",
    "Sağır" to "Duyamaz; duymaya dayalı kontrollerde otomatik başarısız.",
    "Korkmuş" to "Korku kaynağı görüş alanındayken saldırı ve kontrollerde dezavantaj; kaynağa kendi isteğiyle yaklaşamaz.",
    "Yakalanmış" to "Hızı 0 olur. Kurtulmak için eylemini kullanıp Güç (Atletizm) ya da Çeviklik (Akrobasi) kontrolü yapar.",
    "Felçli" to "Hareket edemez, eylem ve tepki yapamaz, konuşamaz. Güç ve Çeviklik kurtarma atışlarında otomatik başarısız. Ona yapılan saldırılar avantajlı; 1,5 m içinden isabet kritik vuruş sayılır.",
    "Yere Düşmüş" to "Yerde emekler: hızı yarıya iner, ayağa kalkmak hızının yarısını harcar. Kendi saldırıları dezavantajlı; yakından ona yapılan saldırılar avantajlı, uzaktan yapılanlar dezavantajlı.",
    "Bilinçsiz" to "Hareket edemez, eylem yapamaz, çevresinin farkında değildir; elindekini düşürür ve yere yığılır. Güç ve Çeviklik kurtarma atışlarında otomatik başarısız; yakından isabet kritik vuruş sayılır.",
    "Büyülenmiş" to "Kendisini büyüleyene saldıramaz ve ona zarar verecek büyü hedefleyemez. Büyüleyen, onunla sosyal kontrollerde avantajlı.",
    "Taşlaşmış" to "Taşa dönmüştür: hareket edemez, eylem yapamaz, çevresinin farkında değildir. Hasarların çoğuna dirençlidir; zehir ve hastalık ona işlemez.",
    "Görünmez" to "Büyü ya da özel duyu olmadan görülemez. Kendi saldırıları avantajlı, ona yapılan saldırılar dezavantajlı.",
    "Bitkin" to "Kademeli bir durumdur (1-6). 1. kademede yetenek kontrollerinde dezavantaj; kademe arttıkça hız yarıya iner, saldırılar dezavantajlı olur. Uzun dinlenme bir kademe azaltır."
)

/** Form alanları ekranda yazı (String) olarak tutulur; Kaydet'e basınca sayıya çevrilir. */
data class SheetForm(
    val name: String = "",
    val charClass: String = "",
    val level: String = "1",
    val ac: String = "10",
    val hpMax: String = "10",
    val speed: String = CombatRules.DEFAULT_SPEED_FEET.toString(),
    val stats: Map<String, String> = StatKeys.all.associateWith { "10" }
)

data class CharacterUiState(
    val loading: Boolean = true,
    val isDm: Boolean = false,
    /** Oyuncunun henüz karakteri yok ("Henüz karakterin yok" mesajı gösterilir). */
    val noCharacter: Boolean = false,
    /** true ise form "yeni karakter oluştur" modundadır. */
    val creating: Boolean = false,
    val character: GameCharacter? = null,
    val form: SheetForm = SheetForm(),
    val saving: Boolean = false,
    val message: String? = null,
    /** Fotoğraf yenilenince ekranın resmi tekrar okuması için artar. */
    val photoVersion: Long = 0
)

/** (değer - 10) / 2, aşağı yuvarlanır. Örn: 8 -> -1, 15 -> +2. */
fun abilityModifier(score: Int): Int = Math.floorDiv(score - 10, 2)

fun formatModifier(score: Int): String {
    val m = abilityModifier(score)
    return if (m >= 0) "+$m" else "$m"
}

/**
 * M7 — Karakter kâğıdı ViewModel'i.
 * Akış: Firestore dinleyicisi -> state (StateFlow) -> ekran. Ekran sadece state'i çizer.
 */
class CharacterSheetViewModel(
    app: Application,
    private val lobbyCode: String,
    private val characterId: String
) : AndroidViewModel(app) {

    private val repo = CharacterRepository()
    private val auth = AuthRepository()

    private val _state = MutableStateFlow(CharacterUiState())
    val state: StateFlow<CharacterUiState> = _state.asStateFlow()

    private var uid: String? = null
    /** Gerçek Firestore belge kimliği ("benim" / "yeni" değerleri çözüldükten sonra dolar). */
    private var currentId: String? = null
    /** Kullanıcı formda değişiklik yaptıysa canlı güncelleme formu ezmesin. */
    private var formDirty = false
    private var observeJob: Job? = null

    init {
        viewModelScope.launch {
            uid = auth.currentUserId
            if (uid == null) {
                _state.update { it.copy(loading = false, message = "Giriş yapılmamış.") }
                return@launch
            }
            try {
                val lobby = repo.getLobby(lobbyCode)
                if (lobby == null) {
                    _state.update { it.copy(loading = false, message = "Lobi bulunamadı.") }
                    return@launch
                }
                val isDm = lobby.dmId == uid
                _state.update { it.copy(isDm = isDm) }

                when (characterId) {
                    Routes.CHARACTER_NEW ->
                        _state.update { it.copy(loading = false, creating = true) }
                    Routes.CHARACTER_MINE -> {
                        val myId = repo.findMyCharacterId(lobbyCode, uid!!)
                        if (myId == null) {
                            _state.update { it.copy(loading = false, noCharacter = true) }
                        } else {
                            observe(myId)
                        }
                    }
                    else -> observe(characterId)
                }
            } catch (e: Exception) {
                _state.update { it.copy(loading = false, message = "Karakter yüklenemedi: ${e.message}") }
            }
        }
    }

    /** Karakter belgesini canlı izle. Oyuncu kendi kâğıdını canlı görür. */
    private fun observe(id: String) {
        currentId = id
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            repo.observeCharacter(lobbyCode, id)
                .catch { e ->
                    _state.update { it.copy(loading = false, message = "Bağlantı hatası: ${e.message}") }
                }
                .collect { c ->
                    _state.update { old ->
                        when {
                            c == null -> old.copy(
                                loading = false, character = null, creating = false,
                                noCharacter = characterId == Routes.CHARACTER_MINE,
                                message = if (characterId == Routes.CHARACTER_MINE) null else "Karakter bulunamadı."
                            )
                            else -> old.copy(
                                loading = false, character = c, creating = false, noCharacter = false,
                                form = if (formDirty) old.form else c.toForm()
                            )
                        }
                    }
                }
        }
    }

    private fun GameCharacter.toForm() = SheetForm(
        name = name,
        charClass = charClass,
        level = level.toString(),
        ac = ac.toString(),
        hpMax = hpMax.toString(),
        speed = speed.toString(),
        stats = StatKeys.all.associateWith { (stats[it] ?: 10).toString() }
    )

    // ---------- Form ----------

    fun onFormChange(form: SheetForm) {
        formDirty = true
        _state.update { it.copy(form = form) }
    }

    fun startCreating() {
        _state.update { it.copy(noCharacter = false, creating = true, form = SheetForm()) }
    }

    fun clearMessage() = _state.update { it.copy(message = null) }

    fun showMessage(text: String) = _state.update { it.copy(message = text) }

    /** Formu doğrular; hata varsa Türkçe mesaj yazar ve null döner. */
    private fun parseForm(): GameCharacter? {
        val f = _state.value.form
        fun fail(msg: String): GameCharacter? {
            _state.update { it.copy(message = msg) }
            return null
        }
        if (f.name.isBlank()) return fail("İsim boş olamaz.")
        val level = f.level.toIntOrNull()?.takeIf { it in 1..20 } ?: return fail("Seviye 1 ile 20 arasında olmalı.")
        val ac = f.ac.toIntOrNull()?.takeIf { it in 1..40 } ?: return fail("Zırh sınıfı 1 ile 40 arasında olmalı.")
        val hpMax = f.hpMax.toIntOrNull()?.takeIf { it in 1..999 } ?: return fail("Maks. HP 1 ile 999 arasında olmalı.")
        val speed = f.speed.toIntOrNull()?.takeIf { it in 0..120 && it % CombatRules.FEET_PER_SQUARE == 0 }
            ?: return fail("Hız 0 ile 120 arasında ve 5'in katı olmalı (5 fit = 1 kare).")
        val stats = mutableMapOf<String, Int>()
        for (key in StatKeys.all) {
            val v = f.stats[key]?.toIntOrNull()?.takeIf { it in 1..30 }
                ?: return fail("${StatKeys.turkishNames[key]} 1 ile 30 arasında olmalı.")
            stats[key] = v
        }
        val old = _state.value.character
        return GameCharacter(
            name = f.name.trim(),
            charClass = f.charClass.trim(),
            level = level,
            ac = ac,
            hpMax = hpMax,
            speed = speed,
            // Mevcut HP maksimumu geçemez. Yeni karakterde tam can ile başlar.
            hpCurrent = if (old == null) hpMax else old.hpCurrent.coerceAtMost(hpMax),
            stats = stats
        )
    }

    fun save() {
        val parsed = parseForm() ?: return
        val me = uid ?: return
        viewModelScope.launch {
            _state.update { it.copy(saving = true) }
            try {
                val id = currentId
                if (id == null) {
                    // Yeni karakter: DM -> sahipsiz, oyuncu -> kendi uid'si sahibi
                    val owner = if (_state.value.isDm) null else me
                    parsed.ownerPlayerId = owner
                    val newId = repo.createCharacter(lobbyCode, parsed, owner)
                    formDirty = false
                    observe(newId)
                    _state.update { it.copy(saving = false, message = "Karakter oluşturuldu.") }
                } else {
                    repo.updateSheet(lobbyCode, id, parsed)
                    formDirty = false
                    _state.update { it.copy(saving = false, message = "Kaydedildi.") }
                }
            } catch (e: Exception) {
                _state.update { it.copy(saving = false, message = "Kaydedilemedi: ${e.message}") }
            }
        }
    }

    // ---------- DM: HP ve durum etiketleri ----------

    fun changeHp(delta: Int) {
        val c = _state.value.character ?: return
        val id = currentId ?: return
        val newHp = (c.hpCurrent + delta).coerceIn(0, c.hpMax)
        viewModelScope.launch {
            try {
                repo.updateHp(lobbyCode, id, newHp)
            } catch (e: Exception) {
                showMessage("HP güncellenemedi: ${e.message}")
            }
        }
    }

    fun toggleCondition(name: String) {
        val c = _state.value.character ?: return
        val id = currentId ?: return
        val list = if (name in c.conditions) c.conditions - name else c.conditions + name
        viewModelScope.launch {
            try {
                repo.updateConditions(lobbyCode, id, list)
            } catch (e: Exception) {
                showMessage("Durum güncellenemedi: ${e.message}")
            }
        }
    }

    // ---------- Avatar (galeriden) ----------

    /** Seçilen görseli kare kırpıp 128x128 PNG'ye çevirir ve karaktere yazar. */
    fun saveAvatar(uri: Uri) {
        val id = currentId ?: return
        viewModelScope.launch {
            try {
                val base64 = withContext(Dispatchers.IO) {
                    AvatarImages.encodeFromUri(getApplication(), uri)
                }
                repo.updateAvatar(lobbyCode, id, base64)
                showMessage("Avatar kaydedildi.")
            } catch (e: Exception) {
                showMessage("Avatar kaydedilemedi: ${e.message}")
            }
        }
    }

    /** Uygulamayla gelen hazır avatarlardan birini karaktere yazar. */
    fun saveBuiltInAvatar(fileName: String) {
        val id = currentId ?: return
        viewModelScope.launch {
            try {
                val base64 = withContext(Dispatchers.IO) {
                    AvatarImages.encodeFromAsset(getApplication(), fileName)
                }
                repo.updateAvatar(lobbyCode, id, base64)
                showMessage("Avatar kaydedildi.")
            } catch (e: Exception) {
                showMessage("Avatar kaydedilemedi: ${e.message}")
            }
        }
    }

    // ---------- Fiziksel kâğıt fotoğrafı ----------

    /** Fotoğrafı filesDir/character_photos/<id>.jpg olarak kaydeder, yolunu Firestore'a yazar. */
    fun savePhoto(bitmap: Bitmap) {
        val id = currentId ?: return
        viewModelScope.launch {
            try {
                val path = withContext(Dispatchers.IO) {
                    val dir = File(getApplication<Application>().filesDir, "character_photos")
                    dir.mkdirs()
                    val file = File(dir, "$id.jpg")
                    file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
                    file.absolutePath
                }
                repo.updatePhotoPath(lobbyCode, id, path)
                _state.update { it.copy(photoVersion = it.photoVersion + 1, message = "Fotoğraf kaydedildi.") }
            } catch (e: Exception) {
                showMessage("Fotoğraf kaydedilemedi: ${e.message}")
            }
        }
    }
}