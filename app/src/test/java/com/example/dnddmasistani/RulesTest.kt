package com.example.dnddmasistani

import com.example.dnddmasistani.data.model.CombatRules
import com.example.dnddmasistani.data.model.GameCharacter
import com.example.dnddmasistani.data.model.GameMap
import com.example.dnddmasistani.data.model.ImageMap
import com.example.dnddmasistani.data.model.TileCell
import com.example.dnddmasistani.data.model.Vision
import com.example.dnddmasistani.data.model.cellKey
import com.example.dnddmasistani.ui.tiles.WallShading
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Hareket ve görüş kurallarının birim testleri (cihaz gerekmez: ./gradlew test). */
class RulesTest {

    @Test
    fun diagonalsCountFiveTenFive() {
        assertEquals(1, CombatRules.distance(0, 0, 1, 0)) // 1 ileri
        assertEquals(1, CombatRules.distance(0, 0, 1, 1)) // 1. çapraz = 1
        assertEquals(3, CombatRules.distance(0, 0, 2, 2)) // 2 çapraz = 1 + 2
        assertEquals(4, CombatRules.distance(0, 0, 3, 3)) // 3 çapraz = 1 + 2 + 1
        assertEquals(3, CombatRules.distance(0, 0, 3, 1)) // 3 ileri 1 sağ = 2 düz + 1 çapraz
        assertEquals(6, CombatRules.distance(0, 0, 4, 4))
    }

    @Test
    fun houseRuleSpeedIsTwoThirds() {
        assertEquals(4, CombatRules.speedSquares(GameCharacter(speed = 30)))
        assertEquals(5, CombatRules.speedSquares(GameCharacter(speed = 40)))
        assertEquals(2, CombatRules.speedSquares(GameCharacter(speed = 30, conditions = listOf(CombatRules.PRONE))))
    }

    /** 10x5 zemin, x=5 sütununda duvar (y=2'de kapı). */
    private fun roomWithWall(): GameMap {
        val tiles = mutableMapOf<String, TileCell>()
        for (y in 0 until 5) for (x in 0 until 10) {
            tiles[cellKey(x, y)] = TileCell(
                when {
                    x == 5 && y == 2 -> "kapi/ahsap_01"
                    x == 5 -> "duvar/kale_01"
                    else -> "zemin/tas_01"
                }
            )
        }
        return GameMap(width = 10, height = 5, tiles = tiles)
    }

    @Test
    fun wallBlocksSightButWallFaceIsVisible() {
        val map = roomWithWall()
        val seen = Vision.visibleCells(map, 2, 2)
        assertTrue(cellKey(4, 2) in seen)   // duvarın önü
        assertTrue(cellKey(5, 0) in seen)   // duvarın yüzü görünür
        assertFalse(cellKey(6, 2) in seen)  // kapının arkası (kapı kapalı sayılır)
        assertFalse(cellKey(7, 0) in seen)  // duvarın arkası
    }

    @Test
    fun standingInDoorwaySeesBothRooms() {
        val seen = Vision.visibleCells(roomWithWall(), 5, 2)
        assertTrue(cellKey(3, 2) in seen)
        assertTrue(cellKey(8, 2) in seen)
    }

    @Test
    fun radiusIsLimited() {
        val tiles = (0 until 20).associate { cellKey(it, 0) to TileCell("zemin/tas_01") }
        val seen = Vision.visibleCells(GameMap(width = 20, height = 1, tiles = tiles), 0, 0)
        assertTrue(cellKey(Vision.RADIUS, 0) in seen)
        assertFalse(cellKey(Vision.RADIUS + 1, 0) in seen)
    }

    /** Görselden harita: görünmez duvar da görüşü keser ve duvar sayılır, ama çizilmez / görseli aranmaz. */
    @Test
    fun invisibleWallsBlockLikeRealOnes() {
        val tiles = mutableMapOf<String, TileCell>()
        for (x in 0 until 10) tiles[cellKey(x, 0)] = TileCell(if (x == 3) ImageMap.WALL else ImageMap.FLOOR)
        val map = GameMap(width = 10, height = 1, tiles = tiles, imageId = "a")
        val seen = Vision.visibleCells(map, 1, 0)
        assertTrue(cellKey(3, 0) in seen)
        assertFalse(cellKey(4, 0) in seen)
        assertTrue(WallShading.isWall(ImageMap.WALL))
        assertFalse(WallShading.isDrawnWall(ImageMap.WALL))
        assertTrue(WallShading.isDrawnWall("duvar/kale_01"))
        assertTrue(map.allTileIds().isEmpty())
    }
}
