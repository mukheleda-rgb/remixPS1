package com.mokhalad.ps1engineer

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "local_records")
data class LocalRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String,
    val title: String,
    val notes: String,
    val completed: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Dao
interface RecordDao {
    @Query("SELECT * FROM local_records WHERE category = :category ORDER BY updatedAt DESC, id DESC")
    fun observe(category: String): Flow<List<LocalRecord>>
    @Insert suspend fun insert(record: LocalRecord): Long
    @Update suspend fun update(record: LocalRecord)
    @Delete suspend fun delete(record: LocalRecord)
}

@Database(entities = [LocalRecord::class], version = 1, exportSchema = false)
abstract class EngineerDatabase : RoomDatabase() {
    abstract fun records(): RecordDao
    companion object {
        @Volatile private var instance: EngineerDatabase? = null
        fun get(context: Context): EngineerDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, EngineerDatabase::class.java, "ps1_local.db").build().also { instance = it }
        }
    }
}
