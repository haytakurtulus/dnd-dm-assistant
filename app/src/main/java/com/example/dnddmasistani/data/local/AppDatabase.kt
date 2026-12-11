package com.example.dnddmasistani.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Uygulamanın tek yerel veritabanı (Room).
 *
 * Kullanım: AppDatabase.get(context).localMapDao()
 *
 * Şema değişince: version'u 1 artır ve aşağıya bir Migration ekle.
 * DM'in harita kütüphanesi bu veritabanında; migration yazılmazsa güncellemede HARİTALAR SİLİNİR.
 * (fallbackToDestructiveMigration yalnızca migration'ı olmayan eski/bozuk sürümler için son çaredir.)
 */
@Database(
    entities = [LocalMapEntity::class, CustomTileEntity::class, DiceRollEntity::class],
    version = 5,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun localMapDao(): LocalMapDao
    abstract fun customTileDao(): CustomTileDao
    abstract fun diceRollDao(): DiceRollDao

    companion object {
        /** v2: zar geçmişine döküm sütunu. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE dice_rolls ADD COLUMN detail TEXT NOT NULL DEFAULT ''")
            }
        }

        /** v4: haritalar arası geçiş noktaları. */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE local_maps ADD COLUMN exitsJson TEXT")
            }
        }

        /** v5: görselden harita. */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE local_maps ADD COLUMN imageId TEXT")
            }
        }

        /** v3: haritaya başlangıç noktası. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE local_maps ADD COLUMN startCell TEXT")
            }
        }

        @Volatile
        private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "dnd_dm_asistani.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
    }
}
