package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import com.example.BuildConfig
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "settings")
data class Setting(
    @PrimaryKey val key: String,
    val value: String
)

@Entity(tableName = "favorites")
data class AffirmationFavorite(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val text: String,
    val category: String,
    val collectionName: String = "All Favorites",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "reflections")
data class Reflection(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val text: String,
    val category: String,
    val note: String,
    val collectionName: String? = null,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "streak_days")
data class StreakDay(
    @PrimaryKey val dateStr: String, // "YYYY-MM-DD"
    val text: String?,
    val category: String?
)

@Entity(tableName = "reminders")
data class Reminder(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val hour: Int,
    val minute: Int,
    val enabled: Boolean = true,
    val category: String = "Any"
)

@Dao
interface AuraDao {
    @Query("SELECT * FROM settings")
    fun getAllSettings(): Flow<List<Setting>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSetting(setting: Setting)

    @Query("SELECT value FROM settings WHERE `key` = :key LIMIT 1")
    suspend fun getSettingValue(key: String): String?

    @Query("SELECT * FROM favorites ORDER BY timestamp DESC")
    fun getFavorites(): Flow<List<AffirmationFavorite>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFavorite(favorite: AffirmationFavorite)

    @Query("DELETE FROM favorites WHERE text = :text")
    suspend fun deleteFavoriteByText(text: String)

    @Query("DELETE FROM favorites WHERE id = :id")
    suspend fun deleteFavoriteById(id: Int)

    @Query("UPDATE favorites SET collectionName = :newCollection WHERE id = :id")
    suspend fun updateFavoriteCollection(id: Int, newCollection: String)

    @Query("SELECT * FROM reflections ORDER BY timestamp DESC")
    fun getReflections(): Flow<List<Reflection>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReflection(reflection: Reflection)

    @Query("DELETE FROM reflections WHERE id = :id")
    suspend fun deleteReflectionById(id: Int)

    @Query("SELECT * FROM streak_days ORDER BY dateStr DESC")
    fun getStreakDays(): Flow<List<StreakDay>>

    @Query("SELECT * FROM streak_days WHERE dateStr = :dateStr LIMIT 1")
    suspend fun getStreakDay(dateStr: String): StreakDay?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStreakDay(streakDay: StreakDay)

    @Query("SELECT * FROM reminders ORDER BY hour ASC, minute ASC")
    fun getReminders(): Flow<List<Reminder>>

    @Query("SELECT * FROM reminders WHERE id = :id LIMIT 1")
    suspend fun getReminderById(id: Int): Reminder?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReminder(reminder: Reminder): Long

    @Query("DELETE FROM reminders WHERE id = :id")
    suspend fun deleteReminderById(id: Int)

    @Query("UPDATE reminders SET enabled = :enabled WHERE id = :id")
    suspend fun updateReminderStatus(id: Int, enabled: Boolean)

    @Query("UPDATE reminders SET hour = :hour, minute = :minute, category = :category WHERE id = :id")
    suspend fun updateReminderFields(id: Int, hour: Int, minute: Int, category: String)

    // Full wipe — used by Reset Profile
    @Query("DELETE FROM settings") suspend fun clearSettings()
    @Query("DELETE FROM favorites") suspend fun clearFavorites()
    @Query("DELETE FROM reflections") suspend fun clearReflections()
    @Query("DELETE FROM streak_days") suspend fun clearStreakDays()
    @Query("DELETE FROM reminders") suspend fun clearReminders()
}

@Database(
    entities = [
        Setting::class,
        AffirmationFavorite::class,
        Reflection::class,
        StreakDay::class,
        Reminder::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AuraDatabase : RoomDatabase() {
    abstract val dao: AuraDao

    companion object {
        @Volatile
        private var INSTANCE: AuraDatabase? = null

        // Add Migration(N, N+1) entries here every time @Database version bumps.
        private val ALL_MIGRATIONS: Array<Migration> = arrayOf(
            // Example future migration:
            // object : Migration(1, 2) {
            //     override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
            //         db.execSQL("ALTER TABLE favorites ADD COLUMN note TEXT")
            //     }
            // }
        )

        fun getDatabase(context: Context): AuraDatabase {
            return INSTANCE ?: synchronized(this) {
                val builder = Room.databaseBuilder(
                    context.applicationContext,
                    AuraDatabase::class.java,
                    "aura_database"
                ).addMigrations(*ALL_MIGRATIONS)

                // Debug: keep destructive fallback for fast iteration on entity changes.
                // Release: strict — crash loudly so missing migrations are caught pre-ship.
                if (BuildConfig.DEBUG) {
                    @Suppress("DEPRECATION")
                    builder.fallbackToDestructiveMigration()
                }

                val instance = builder.build()
                INSTANCE = instance
                instance
            }
        }
    }
}
