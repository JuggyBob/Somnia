package com.example.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "user_presets")
data class PresetEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val layersJson: String,
    val createdAt: Long
)

@Entity(tableName = "binaural_presets")
data class BinauralPresetEntity(
    @PrimaryKey val id: String,
    val name: String,
    val leftHz: Float,
    val rightHz: Float,
    val createdAt: Long
)

@Dao
interface PresetDao {
    @Query("SELECT * FROM user_presets ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<PresetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: PresetEntity)

    @Query("UPDATE user_presets SET name = :newName WHERE id = :id")
    suspend fun rename(id: String, newName: String)

    @Query("DELETE FROM user_presets WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface BinauralPresetDao {
    @Query("SELECT * FROM binaural_presets ORDER BY createdAt ASC")
    fun observeAll(): Flow<List<BinauralPresetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: BinauralPresetEntity)

    @Query("DELETE FROM binaural_presets WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Database(
    entities = [PresetEntity::class, BinauralPresetEntity::class],
    version = 2,
    exportSchema = false
)
abstract class SomniaDatabase : RoomDatabase() {
    abstract fun presetDao(): PresetDao
    abstract fun binauralPresetDao(): BinauralPresetDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `binaural_presets` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `leftHz` REAL NOT NULL,
                        `rightHz` REAL NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }
    }
}
