package com.example.dnddmasistani.ui.character

import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.Icons
import com.example.dnddmasistani.ui.common.EmptyState
import com.example.dnddmasistani.ui.common.TavernAlertDialog
import com.example.dnddmasistani.ui.common.tavernPanel
import com.example.dnddmasistani.ui.common.TavernButton
import com.example.dnddmasistani.ui.common.TavernOutlinedButton
import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.dnddmasistani.data.avatar.AvatarImages
import com.example.dnddmasistani.data.model.CombatRules
import com.example.dnddmasistani.data.model.StatKeys
import com.example.dnddmasistani.ui.common.AppScaffold
import java.io.File

/**
 * M7 — Türkçe karakter kâğıdı ekranı.
 *
 * characterId: "benim" (oyuncunun kendi karakteri), "yeni" (DM yeni karakter açar)
 * ya da gerçek bir karakter belge id'si.
 */
@Composable
fun CharacterSheetScreen(lobbyCode: String, characterId: String, onBack: () -> Unit) {
    val vm: CharacterSheetViewModel = viewModel(
        key = "character_${lobbyCode}_$characterId",
        factory = viewModelFactory {
            initializer {
                CharacterSheetViewModel(this[APPLICATION_KEY] as Application, lobbyCode, characterId)
            }
        }
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // Kamera: TakePicturePreview küçük bir Bitmap döndürür (FileProvider gerekmez).
    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicturePreview()
    ) { bitmap -> if (bitmap != null) vm.savePhoto(bitmap) }

    // Kamera izni verilirse hemen kamerayı aç.
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) cameraLauncher.launch(null) else vm.showMessage("Kamera izni verilmedi.")
    }

    fun takePhoto() {
        val hasPermission = ContextCompat.checkSelfPermission(
            context, Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPermission) cameraLauncher.launch(null)
        else permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    // Avatar: sistem fotoğraf seçicisi (izin gerektirmez)
    val avatarLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) vm.saveAvatar(uri) }

    AppScaffold(title = "Karakter Kâğıdı", onBack = onBack) { modifier ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Bilgi / hata mesajı
            state.message?.let { msg ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(msg, modifier = Modifier.weight(1f))
                        TextButton(onClick = vm::clearMessage) { Text("Tamam") }
                    }
                }
            }

            when {
                state.loading -> CircularProgressIndicator()

                state.noCharacter -> {
                    EmptyState(
                        Icons.Filled.Face, "Henüz karakterin yok",
                        "DM sana bir karakter atayabilir ya da kendi karakterini şimdi oluşturabilirsin."
                    )
                    TavernButton(onClick = vm::startCreating, modifier = Modifier.fillMaxWidth()) {
                        Text("Karakter Oluştur")
                    }
                }

                state.character != null || state.creating -> {
                    val character = state.character
                    if (character != null) {
                        SummaryCard(state)
                        if (state.isDm) HpControls(onChange = vm::changeHp)
                        ConditionsSection(
                            current = character.conditions,
                            isDm = state.isDm,
                            onToggle = vm::toggleCondition
                        )
                    } else {
                        Text("Yeni karakter", style = MaterialTheme.typography.titleLarge)
                    }

                    SheetFormSection(state, onChange = vm::onFormChange)

                    TavernButton(
                        onClick = vm::save,
                        enabled = !state.saving,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        Text(if (character == null) "Karakteri Oluştur" else "Kaydet")
                    }

                    if (character != null) {
                        AvatarSection(
                            base64 = character.avatarBase64,
                            onPickBuiltIn = vm::saveBuiltInAvatar,
                            onPick = {
                                avatarLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                        )
                        PhotoSection(
                            path = character.localPhotoUri,
                            version = state.photoVersion,
                            onTake = ::takePhoto
                        )
                    }
                }
            }
        }
    }
}

/** Üstteki özet: isim, sınıf, seviye, AC ve HP çubuğu. */
@Composable
private fun SummaryCard(state: CharacterUiState) {
    val c = state.character ?: return
    Column(Modifier.fillMaxWidth().tavernPanel()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(c.name, style = MaterialTheme.typography.headlineSmall)
            Text("${c.charClass.ifBlank { "Sınıf yok" }} • Seviye ${c.level} • Zırh Sınıfı (AC): ${c.ac}")
            Text("HP: ${c.hpCurrent} / ${c.hpMax}", style = MaterialTheme.typography.titleLarge)
            // R2/R3: etkin hız (durumlar hızı 0 yapabilir)
            val reason = CombatRules.immobileReason(c)
            val slow = CombatRules.slowReason(c)
            Text(
                when {
                    reason != null -> "Hız: 0 kare ($reason — hareket edemez)"
                    slow != null -> "Hız: ${CombatRules.speedSquares(c)} kare / tur ($slow)"
                    else -> "Hız: ${c.speed} fit → masada ${CombatRules.speedSquares(c)} kare / tur"
                }
            )
            LinearProgressIndicator(
                progress = { if (c.hpMax > 0) c.hpCurrent.toFloat() / c.hpMax else 0f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
            )
        }
    }
}

/** Yalnızca DM'de görünen büyük HP düğmeleri. */
@Composable
private fun HpControls(onChange: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("HP Değiştir", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(-5, -1, 1, 5).forEach { delta ->
                FilledTonalButton(
                    onClick = { onChange(delta) },
                    modifier = Modifier
                        .weight(1f)
                        .height(64.dp)
                ) {
                    Text(if (delta > 0) "+$delta" else "$delta", style = MaterialTheme.typography.titleLarge)
                }
            }
        }
    }
}

/** Durum etiketleri: DM seçer/kaldırır, oyuncu sadece görür. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ConditionsSection(current: List<String>, isDm: Boolean, onToggle: (String) -> Unit) {
    var showAll by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Durumlar", style = MaterialTheme.typography.titleMedium)
        if (isDm) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ALL_CONDITIONS.forEach { name ->
                    FilterChip(
                        selected = name in current,
                        onClick = { onToggle(name) },
                        label = { Text(name) }
                    )
                }
            }
        } else if (current.isEmpty()) {
            Text("Üzerinde bir durum yok.")
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                current.forEach { name ->
                    FilterChip(selected = true, onClick = {}, label = { Text(name) })
                }
            }
        }
        // Etkin durumların anlamı (başlangıç seviyesi oyuncular ve DM için hızlı başvuru)
        current.forEach { name ->
            CONDITION_INFO[name]?.let { info ->
                Text(
                    "$name: $info",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        TextButton(onClick = { showAll = true }) { Text("Tüm durumlar ne demek?") }
    }
    if (showAll) {
        TavernAlertDialog(
            onDismissRequest = { showAll = false },
            title = { Text("Durumlar") },
            text = {
                Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CONDITION_INFO.forEach { (name, info) ->
                        Text(name, style = MaterialTheme.typography.titleSmall)
                        Text(info, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAll = false }) { Text("Tamam") } }
        )
    }
}

/** Tek tip Türkçe form: isim, sınıf, seviye, AC, maks. HP ve 6 nitelik (+ değiştirici). */
@Composable
private fun SheetFormSection(state: CharacterUiState, onChange: (SheetForm) -> Unit) {
    val form = state.form
    val number = KeyboardOptions(keyboardType = KeyboardType.Number)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Karakter Bilgileri", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            value = form.name,
            onValueChange = { onChange(form.copy(name = it)) },
            label = { Text("İsim") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = form.charClass,
            onValueChange = { onChange(form.copy(charClass = it)) },
            label = { Text("Sınıf") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = form.level,
                onValueChange = { onChange(form.copy(level = it.filter(Char::isDigit))) },
                label = { Text("Seviye") },
                keyboardOptions = number,
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = form.ac,
                onValueChange = { onChange(form.copy(ac = it.filter(Char::isDigit))) },
                label = { Text("Zırh Sınıfı (AC)") },
                keyboardOptions = number,
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        OutlinedTextField(
            value = form.speed,
            onValueChange = { onChange(form.copy(speed = it.filter(Char::isDigit))) },
            label = { Text("Hız (fit)") },
            supportingText = { Text("Ev kuralı: masada hızın 2/3'ü kullanılır (30 fit → 4 kare). Çapraz adımların her ikincisi 2 kare sayılır.") },
            keyboardOptions = number,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = form.hpMax,
            onValueChange = { onChange(form.copy(hpMax = it.filter(Char::isDigit))) },
            label = { Text("Maks. HP") },
            supportingText = {
                state.character?.let { Text("Mevcut HP: ${it.hpCurrent} (HP'yi DM değiştirir)") }
            },
            keyboardOptions = number,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Text("Nitelikler", style = MaterialTheme.typography.titleMedium)
        StatKeys.all.forEach { key ->
            val text = form.stats[key] ?: ""
            val score = text.toIntOrNull()
            OutlinedTextField(
                value = text,
                onValueChange = { v ->
                    onChange(form.copy(stats = form.stats + (key to v.filter(Char::isDigit))))
                },
                label = { Text(StatKeys.turkishNames[key] ?: key) },
                // Değiştirici = (değer - 10) / 2, aşağı yuvarlanır
                supportingText = { Text("Değiştirici: ${if (score != null) formatModifier(score) else "-"}") },
                keyboardOptions = number,
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/** Karakter avatarı: masada token olarak kare görünür. PNG'nin şeffaf kısımları şeffaf kalır. */
@Composable
private fun AvatarSection(base64: String?, onPickBuiltIn: (String) -> Unit, onPick: () -> Unit) {
    val context = LocalContext.current
    val image = remember(base64) { AvatarImages.decode(base64) }
    // Hazır avatarlar (assets/avatars): galeride resim aramadan tek dokunuşla seçilir
    val builtIn = remember { AvatarImages.listBuiltIn(context).map { it to AvatarImages.loadBuiltIn(context, it) } }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Avatar", style = MaterialTheme.typography.titleMedium)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (image != null) {
                Image(
                    bitmap = image,
                    contentDescription = "Karakter avatarı",
                    modifier = Modifier.size(96.dp)
                )
            } else {
                Text("Avatar yok. Masada baş harfli daire görünür.", modifier = Modifier.weight(1f))
            }
            TavernOutlinedButton(onClick = onPick) {
                Text(if (image == null) "Galeriden Seç" else "Değiştir")
            }
        }
        if (builtIn.isNotEmpty()) {
            Text("Hazır avatarlar:", style = MaterialTheme.typography.bodyMedium)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                builtIn.forEach { (name, thumb) ->
                    if (thumb != null) {
                        Image(
                            bitmap = thumb,
                            contentDescription = name.removeSuffix(".png"),
                            modifier = Modifier
                                .size(64.dp)
                                .clickable { onPickBuiltIn(name) }
                        )
                    }
                }
            }
        }
        Text(
            "Kendi resmini de galeriden seçebilirsin. Kare olmayan resimler ortadan kare kırpılır; şeffaf arka planlı PNG en iyi sonucu verir.",
            style = MaterialTheme.typography.bodySmall
        )
    }
}

/** Fiziksel kâğıdın fotoğrafı: bu cihazdaki dosyadan okunur. */
@Composable
private fun PhotoSection(path: String?, version: Long, onTake: () -> Unit) {
    val file = path?.let { File(it) }
    val exists = file?.exists() == true
    val stamp = if (exists) file!!.lastModified() else 0L
    // Dosya değişince (stamp / version) resmi yeniden oku
    val image = remember(path, stamp, version) {
        if (exists) BitmapFactory.decodeFile(file!!.path)?.asImageBitmap() else null
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Fiziksel Kâğıt Fotoğrafı", style = MaterialTheme.typography.titleMedium)
        when {
            path == null -> Text("Henüz fotoğraf çekilmedi.")
            image == null -> Text("Fotoğraf bu cihazda yok")
            else -> Image(
                bitmap = image,
                contentDescription = "Karakter kâğıdı fotoğrafı",
                modifier = Modifier.fillMaxWidth()
            )
        }
        TavernOutlinedButton(onClick = onTake, modifier = Modifier.fillMaxWidth()) {
            Text(if (path == null) "Kâğıdın Fotoğrafını Çek" else "Fotoğrafı Yenile")
        }
    }
}
