package com.mokhalad.ps1engineer

import android.content.Context
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "local_records")
data class LocalRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String,
    val title: String,
    val notes: String,
    val completed: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "0") val priority: Int = 0,
    @ColumnInfo(defaultValue = "''") val workDate: String = ""
)

@Dao
interface RecordDao {
    @Query("SELECT * FROM local_records WHERE category = :category ORDER BY updatedAt DESC, id DESC")
    fun observe(category: String): Flow<List<LocalRecord>>
    @Query("SELECT * FROM local_records WHERE category = 'Tasks' AND completed = 0 AND workDate != ''")
    suspend fun pendingDatedTasks(): List<LocalRecord>
    @Insert suspend fun insert(record: LocalRecord): Long
    @Update suspend fun update(record: LocalRecord)
    @Delete suspend fun delete(record: LocalRecord)
}

@Database(entities = [LocalRecord::class, TankRecord::class, TankReading::class, ReportSnapshot::class], version = 4, exportSchema = false)
abstract class EngineerDatabase : RoomDatabase() {
    abstract fun records(): RecordDao
    abstract fun tanks(): TankDao
    abstract fun reports(): ReportSnapshotDao
    companion object {
        private val migration1to2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS tanks (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, code TEXT NOT NULL, status TEXT NOT NULL, notes TEXT NOT NULL)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_tanks_code ON tanks(code)")
                db.execSQL("CREATE TABLE IF NOT EXISTS tank_readings (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, tankId INTEGER NOT NULL, levelCm REAL NOT NULL, recordedAt INTEGER NOT NULL, notes TEXT NOT NULL, FOREIGN KEY(tankId) REFERENCES tanks(id) ON UPDATE NO ACTION ON DELETE RESTRICT)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_tank_readings_tankId ON tank_readings(tankId)")
            }
        }
        private val migration2to3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS report_snapshots (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, reportDate TEXT NOT NULL, createdAt INTEGER NOT NULL, tanksJson TEXT, flowsJson TEXT, branchesJson TEXT)")
            }
        }
        private val migration3to4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE local_records ADD COLUMN priority INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE local_records ADD COLUMN workDate TEXT NOT NULL DEFAULT ''")
            }
        }
        @Volatile private var instance: EngineerDatabase? = null
        fun get(context: Context): EngineerDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, EngineerDatabase::class.java, "ps1_local.db").addMigrations(migration1to2,migration2to3,migration3to4).build().also { instance = it }
        }
    }
}
