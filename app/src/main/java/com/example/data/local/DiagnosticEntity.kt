package com.example.data.local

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
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "diagnostic_history")
data class DiagnosticEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val timestampMs: Long,
    val ssid: String,
    val bandLabel: String,
    val channel: Int,
    val rssiDbm: Int,
    val downloadMbps: Float,
    val pingAvgMs: Int,
    val jitterMs: Int,
    val packetLossPercent: Int,
    val healthScore: Int
)

@Dao
interface DiagnosticDao {
    @Query("SELECT * FROM diagnostic_history ORDER BY timestampMs DESC LIMIT 30")
    fun observeHistory(): Flow<List<DiagnosticEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertResult(entry: DiagnosticEntity)

    @Query("DELETE FROM diagnostic_history WHERE id = :id")
    suspend fun deleteById(id: Int)

    @Query("DELETE FROM diagnostic_history")
    suspend fun clearAll()
}

@Database(entities = [DiagnosticEntity::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun diagnosticDao(): DiagnosticDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "wifi_optimizer_db"
                ).build().also { instance = it }
            }
        }
    }
}

class DiagnosticHistoryRepository(private val dao: DiagnosticDao) {
    val history: Flow<List<DiagnosticEntity>> = dao.observeHistory()

    suspend fun saveDiagnostic(entry: DiagnosticEntity) {
        dao.insertResult(entry)
    }

    suspend fun deleteEntry(id: Int) {
        dao.deleteById(id)
    }

    suspend fun clearHistory() {
        dao.clearAll()
    }
}
