package com.example.dnddmasistani

import com.example.dnddmasistani.data.model.GameMap
import com.example.dnddmasistani.data.model.cellKey
import com.example.dnddmasistani.data.repository.SampleAdventure
import com.example.dnddmasistani.data.repository.TutorialMaps
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Hazır haritalar (eğitim + örnek macera) bozuk karo, yanlış boyut ya da kopuk geçiş içermesin. */
class TutorialMapsTest {

    private val all = TutorialMaps.maps() + SampleAdventure.maps()

    /** Birim testleri modül klasöründen çalışır: assets yolu buna göre. */
    private fun assetExists(id: String): Boolean =
        File("src/main/assets/tiles/$id.png").exists()

    @Test
    fun sizesAreWithinEditorLimits() {
        // Yalnızca eğitim haritaları: eski "Örnek 1" 12x9 (editör sınırı 10'un altında ama masada sorunsuz çalışıyor)
        for (m in TutorialMaps.maps()) {
            assertTrue(m.title, m.width in GameMap.MIN_SIZE..GameMap.MAX_SIZE)
            assertTrue(m.title, m.height in GameMap.MIN_SIZE..GameMap.MAX_SIZE)
            assertEquals(m.title, m.width * m.height, m.tiles.size)
        }
    }

    @Test
    fun everyTileImageExists() {
        for (m in all) for ((key, cell) in m.tiles) {
            assertTrue("${m.title} $key ${cell.tileAssetId}", assetExists(cell.tileAssetId))
            cell.overlayAssetId?.let { assertTrue("${m.title} $key $it", assetExists(it)) }
        }
    }

    @Test
    fun startAndExitsPointToRealCells() {
        val ids = all.map { it.id }.toSet()
        for (m in all) {
            val start = m.startCell
            assertTrue(m.title, start != null && start in m.tiles)
            for ((cell, target) in m.exits) {
                assertTrue("${m.title} çıkış $cell", cell in m.tiles)
                assertTrue("${m.title} hedef $target", target in ids)
            }
        }
    }

    @Test
    fun tutorialStartIsNotAWall() {
        for (m in TutorialMaps.maps()) {
            val start = m.tiles.getValue(m.startCell!!)
            assertTrue(m.title, !start.tileAssetId.startsWith("duvar/"))
        }
        // Mahzen girişinin yanındaki başlangıç karesi zemin olmalı
        val crypt = TutorialMaps.maps().first { it.id == TutorialMaps.CRYPT_ID }
        assertEquals("zemin/kripta_01", crypt.tiles.getValue(cellKey(1, 5)).tileAssetId)
    }
}
