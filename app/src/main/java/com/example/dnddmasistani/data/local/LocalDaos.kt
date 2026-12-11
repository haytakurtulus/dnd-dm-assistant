package com.example.dnddmasistani.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** M2 — Harita kütüphanesi sorguları. Sahibi: map-tile-agent. */
@Dao
interface LocalMapDao {
    @Query("SELECT * FROM local_maps ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<LocalMapEntity>>

    @Query("SELECT * FROM local_maps WHERE id = :id")
    suspend fun getById(id: String): LocalMapEntity?

    @Upsert
    suspend fun upsert(map: LocalMapEntity)

    @Query("SELECT COUNT(*) FROM local_maps WHERE imageId = :imageId")
    suspend fun countWithImage(imageId: String): Int

    @Query("DELETE FROM local_maps WHERE id = :id")
    suspend fun deleteById(id: String)
}

/** M3 — Özel karolar. Sahibi: map-tile-agent. */
@Dao
interface CustomTileDao {
    @Query("SELECT * FROM custom_tiles ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<CustomTileEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(tile: CustomTileEntity)

    @Query("DELETE FROM custom_tiles WHERE id = :id")
    suspend fun deleteById(id: String)
}

/** M8 — Zar geçmişi. Sahibi: player-dice-agent. */
@Dao
interface DiceRollDao {
    @Query("SELECT * FROM dice_rolls ORDER BY createdAt DESC LIMIT 50")
    fun observeRecent(): Flow<List<DiceRollEntity>>

    @Insert
    suspend fun insert(roll: DiceRollEntity)

    @Query("DELETE FROM dice_rolls")
    suspend fun clear()
}
