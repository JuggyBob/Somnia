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
    val createdAt: Long,
    val tag: String = "GENERAL",
    val isPinned: Boolean = false
)

@Entity(tableName = "binaural_presets")
data class BinauralPresetEntity(
    @PrimaryKey val id: String,
    val name: String,
    val leftHz: Float,
    val rightHz: Float,
    val createdAt: Long
)

@Entity(tableName = "session_history")
data class SessionHistoryEntity(
    @PrimaryKey val id: String,
    val sessionType: String,
    val startedAtEpochMs: Long,
    val durationMinutes: Int,
    val mixLabel: String,
    val completedFully: Boolean
)

@Dao
interface PresetDao {
    @Query("SELECT * FROM user_presets ORDER BY isPinned DESC, createdAt DESC")
    fun observeAll(): Flow<List<PresetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: PresetEntity)

    @Query("UPDATE user_presets SET name = :newName WHERE id = :id")
    suspend fun rename(id: String, newName: String)

    @Query("UPDATE user_presets SET tag = :tag WHERE id = :id")
    suspend fun updateTag(id: String, tag: String)

    @Query("UPDATE user_presets SET isPinned = :isPinned WHERE id = :id")
    suspend fun updatePinned(id: String, isPinned: Boolean)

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

@Dao
interface SessionHistoryDao {
    @Query("SELECT * FROM session_history ORDER BY startedAtEpochMs DESC LIMIT 250")
    fun observeAll(): Flow<List<SessionHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: SessionHistoryEntity)

    @Query("DELETE FROM session_history")
    suspend fun clearAll()
}

@Database(
    entities = [PresetEntity::class, BinauralPresetEntity::class, SessionHistoryEntity::class],
    version = 4,
    exportSchema = false
)
abstract class SomniaDatabase : RoomDatabase() {
    abstract fun presetDao(): PresetDao
    abstract fun binauralPresetDao(): BinauralPresetDao
    abstract fun sessionHistoryDao(): SessionHistoryDao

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

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `user_presets` ADD COLUMN `tag` TEXT NOT NULL DEFAULT 'GENERAL'"
                )
                db.execSQL(
                    "ALTER TABLE `user_presets` ADD COLUMN `isPinned` INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `session_history` (
                        `id` TEXT NOT NULL,
                        `sessionType` TEXT NOT NULL,
                        `startedAtEpochMs` INTEGER NOT NULL,
                        `durationMinutes` INTEGER NOT NULL,
                        `mixLabel` TEXT NOT NULL,
                        `completedFully` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }
    }
}
