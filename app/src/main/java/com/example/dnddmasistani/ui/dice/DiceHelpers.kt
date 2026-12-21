package com.example.dnddmasistani.ui.dice

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import com.example.dnddmasistani.data.model.DiceType
import kotlin.math.sqrt

/** Zar kaynağı değerleri (Room'daki DiceRollEntity.source). */
object DiceSource {
    const val VIRTUAL = "SANAL"
    const val SHAKE = "SALLAMA"
    const val MANUAL = "ELLE"
}

/** Zar isteği geldiğinde kısa-kısa titreşim. API 31+ için VibratorManager kullanılır. */
fun vibrateAlert(context: Context) = vibratePattern(context, longArrayOf(0, 300, 150, 300)) // bekle, titre, bekle, titre

/** Doğal 20: uzayan "zafer" titreşimi. Doğal 1: iki sert, kısa darbe. */
fun vibrateCritical(context: Context, success: Boolean) = vibratePattern(
    context,
    if (success) longArrayOf(0, 60, 60, 60, 60, 350) else longArrayOf(0, 250, 120, 250)
)

private fun vibratePattern(context: Context, pattern: LongArray) {
    val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }
    if (vibrator == null || !vibrator.hasVibrator()) return

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
    } else {
        @Suppress("DEPRECATION")
        vibrator.vibrate(pattern, -1)
    }
}

/**
 * Telefon sallanınca [onShake] çağrılır.
 *
 * Nasıl çalışır:
 *  1. İvmeölçerden x, y, z ivmesi gelir. Bu değerin içinde yer çekimi (~9.8 m/s²) de vardır.
 *  2. Yer çekimini alçak geçiren filtreyle kestirip ham değerden çıkarırız.
 *  3. Kalan ivme büyüklüğü eşiği (12 m/s²) geçerse "salladı" sayarız.
 *  4. Üst üste tetiklenmesin diye 1 saniye bekleme (debounce) uygularız.
 *
 * DisposableEffect: ekran açılınca dinleyici kaydedilir, ekrandan çıkınca kaldırılır.
 */
@Composable
fun ShakeEffect(enabled: Boolean, onShake: () -> Unit) {
    val context = LocalContext.current
    val currentOnShake by rememberUpdatedState(onShake)

    DisposableEffect(enabled) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        if (!enabled || sensorManager == null || accelerometer == null) {
            onDispose { }
        } else {
            val listener = object : SensorEventListener {
                private val gravity = FloatArray(3)
                private var lastShakeTime = 0L

                override fun onSensorChanged(event: SensorEvent) {
                    // Yer çekimi tahmini (alçak geçiren filtre)
                    val alpha = 0.8f
                    for (i in 0..2) {
                        gravity[i] = alpha * gravity[i] + (1 - alpha) * event.values[i]
                    }
                    // Yer çekimi çıkarılmış ivme
                    val x = event.values[0] - gravity[0]
                    val y = event.values[1] - gravity[1]
                    val z = event.values[2] - gravity[2]
                    val force = sqrt(x * x + y * y + z * z)

                    val now = System.currentTimeMillis()
                    if (force > SHAKE_THRESHOLD && now - lastShakeTime > DEBOUNCE_MS) {
                        lastShakeTime = now
                        currentOnShake()
                    }
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
            }
            sensorManager.registerListener(listener, accelerometer, SensorManager.SENSOR_DELAY_UI)
            onDispose { sensorManager.unregisterListener(listener) }
        }
    }
}

private const val SHAKE_THRESHOLD = 12f // m/s²
private const val DEBOUNCE_MS = 1000L

// ---------------------------------------------------------------------------
// Çoklu zar + yetenek değiştiricisi + yetkinlik bonusu (hepsi karakter kâğıdından)
// ---------------------------------------------------------------------------

/** 5e yetenek değiştiricisi: (puan - 10) / 2, aşağı yuvarlanır. 10-11 → 0, 12 → +1, 14 → +2, 8 → -1. */
fun abilityModifier(score: Int): Int = Math.floorDiv(score - 10, 2)

/** 5e yetkinlik bonusu seviyeden: 1-4 → +2, 5-8 → +3, 9-12 → +4, 13-16 → +5, 17-20 → +6. */
fun proficiencyBonus(level: Int): Int = 2 + (level.coerceIn(1, 20) - 1) / 4

/** +2 / -1 / +0 biçiminde yazar. */
fun signed(n: Int): String = if (n >= 0) "+$n" else "$n"

/** 5e avantaj: iki d20 at, yüksek olanı al; dezavantaj: düşük olanı al. */
enum class RollMode(val label: String) { NORMAL("Normal"), ADVANTAGE("Avantaj"), DISADVANTAGE("Dezavantaj") }

/** Bir atışın tüm parçaları. [statName] null ise yetenek seçilmemiştir. */
data class RollBreakdown(
    val count: Int,
    val diceType: String,
    val faces: List<Int>,
    val statName: String? = null,
    val statMod: Int = 0,
    /** Yetkinlik bonusu; karakter yetkin değilse 0. */
    val profBonus: Int = 0,
    /** Avantaj/dezavantajda atılan iki d20 (faces yalnızca seçileni içerir). */
    val pair: List<Int>? = null,
    val mode: RollMode = RollMode.NORMAL
) {
    val total: Int get() = faces.sum() + statMod + profBonus

    /** Tek d20 atışında zarın kendi yüzü (değiştiriciler hariç); diğer atışlarda null. */
    val natural: Int?
        get() = if (diceType == DiceType.D20 && count == 1 && faces.size == 1) faces[0] else null

    /** Doğal 20 (kritik başarı) / doğal 1 (kritik başarısızlık). */
    val isNat20: Boolean get() = natural == 20
    val isNat1: Boolean get() = natural == 1

    /** Kısa gösterim: "1d20+3" (değiştirici + yetkinlik birlikte). */
    val notation: String
        get() {
            val mod = statMod + profBonus
            val tag = if (mode == RollMode.NORMAL) "" else " (${mode.label})"
            return "$count$diceType" + (if (mod != 0) signed(mod) else "") + tag
        }

    /** Döküm: "13 + Güç +1 + Yetkinlik +2 = 16". Tek zar ve ek yoksa yalnızca sayı. */
    val detail: String
        get() {
            val first = when {
                pair != null -> "${mode.label} ${pair.joinToString(", ", "[", "]")} → ${faces[0]}"
                faces.size == 1 -> "${faces[0]}"
                else -> faces.joinToString(", ", "[", "]")
            }
            val parts = mutableListOf(first)
            if (statName != null) parts += "$statName ${signed(statMod)}"
            if (profBonus != 0) parts += "Yetkinlik ${signed(profBonus)}"
            return if (parts.size == 1 && faces.size == 1 && pair == null) "$total" else parts.joinToString(" + ") + " = $total"
        }
}
