package com.example.dnddmasistani

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.dnddmasistani.ui.lobby.LobbyQr
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.random.Random

/** Uygulamanın ürettiği QR'lar, uygulamanın kullandığı okuyucuyla (ML Kit) okunuyor mu? (eğik + küçük görüntü) */
@RunWith(AndroidJUnit4::class)
class QrMlKitTest {
    @Test
    fun everyLobbyCodeIsReadable() {
        val scanner = BarcodeScanning.getClient(
            BarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()
        )
        val rnd = Random(1)
        val codes = listOf("408399", "840694", "286813") + List(97) { rnd.nextInt(100000, 1000000).toString() }
        val failed = mutableListOf<String>()
        for (size in listOf(400, 220, 140)) for (code in codes) {
            val qr = LobbyQr.bitmap(code)
            val frame = Bitmap.createBitmap(960, 1280, Bitmap.Config.ARGB_8888)
            frame.eraseColor(Color.rgb(42, 36, 48))
            val m = Matrix().apply {
                setScale(size / qr.width.toFloat(), size / qr.height.toFloat())
                postRotate(8f)
                postTranslate(300f, 400f)
            }
            Canvas(frame).drawBitmap(qr, m, Paint(Paint.FILTER_BITMAP_FLAG))
            val text = Tasks.await(scanner.process(InputImage.fromBitmap(frame, 0))).firstOrNull()?.rawValue
            if (LobbyQr.parse(text) != code) failed += "$code@$size"
        }
        assertEquals("Okunamayan: $failed", 0, failed.size)
    }
}
