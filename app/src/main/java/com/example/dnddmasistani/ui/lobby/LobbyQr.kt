package com.example.dnddmasistani.ui.lobby

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

/**
 * QR ile lobiye katılma (kamera kullanımı).
 *  - DM'in lobi ekranında lobi kodu QR olarak gösterilir: içerik "DNDDM-LOBI:482913" (ZXing core ile üretilir).
 *  - Oyuncu "QR Okut" ile uygulama içi kamera ekranını açar ([QrScannerDialog]: CameraX + ML Kit),
 *    kod okununca lobi kodu alanı kendiliğinden dolar.
 * Her şey cihaz üstünde çalışır; internet ya da sunucu gerekmez.
 */
object LobbyQr {
    private const val PREFIX = "DNDDM-LOBI:"

    fun content(code: String) = PREFIX + code

    /** Okunan metinden 6 haneli lobi kodunu çıkarır; uygun değilse null. Düz 6 haneli sayı da kabul edilir. */
    fun parse(text: String?): String? {
        val raw = text?.trim() ?: return null
        val code = if (raw.startsWith(PREFIX)) raw.removePrefix(PREFIX) else raw
        return code.takeIf { it.length == 6 && it.all(Char::isDigit) }
    }

    /**
     * QR'ı siyah-beyaz bitmap'e çevirir: her QR karesi tam [modulePx] piksel (kesirli ölçekleme kareleri bozar).
     * M seviyesi bu uzunlukta L ile aynı kare sayısını (21) verir ama parlama/desen bozulmasına daha dayanıklıdır.
     * Kenarda standardın istediği 4 karelik beyaz boşluk var; DM ekranındaki beyaz zemin bunu genişletir.
     */
    fun bitmap(code: String, modulePx: Int = 16): Bitmap {
        val hints = mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M, EncodeHintType.MARGIN to 4)
        val matrix = QRCodeWriter().encode(content(code), BarcodeFormat.QR_CODE, 0, 0, hints)
        val w = matrix.width * modulePx
        val pixels = IntArray(w * w) { i ->
            if (matrix.get(i % w / modulePx, i / w / modulePx)) android.graphics.Color.BLACK else android.graphics.Color.WHITE
        }
        return Bitmap.createBitmap(pixels, w, w, Bitmap.Config.ARGB_8888)
    }
}

/** DM: lobi QR'ı, ekran genişliğini dolduran beyaz pencerede (uzaktan okunsun). Dokununca kapanır. */
@Composable
fun LobbyQrDialog(code: String, onDismiss: () -> Unit) {
    val bitmap = remember(code) { LobbyQr.bitmap(code).asImageBitmap() }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(color = Color.White, shape = RoundedCornerShape(16.dp), modifier = Modifier.padding(8.dp).clickable(onClick = onDismiss)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(bottom = 16.dp)) {
                Image(
                    bitmap = bitmap,
                    contentDescription = "Lobi $code QR kodu",
                    filterQuality = FilterQuality.None,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth().aspectRatio(1f)
                )
                Text("Lobi $code", color = Color.Black, style = MaterialTheme.typography.headlineMedium)
                Text("Oyuncu → QR Okut. Kapatmak için dokun.", color = Color.DarkGray, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
