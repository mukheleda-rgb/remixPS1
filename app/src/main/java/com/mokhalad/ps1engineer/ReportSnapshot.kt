package com.mokhalad.ps1engineer

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName="report_snapshots")
data class ReportSnapshot(
    @PrimaryKey val id:String,
    val name:String,
    val reportDate:String,
    val createdAt:Long,
    val tanksJson:String?,
    val flowsJson:String?,
    val branchesJson:String?
)
@Dao
interface ReportSnapshotDao {
    @Query("SELECT * FROM report_snapshots ORDER BY createdAt DESC, id DESC")
    fun observe():Flow<List<ReportSnapshot>>
    @Insert suspend fun insert(snapshot:ReportSnapshot)
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertImported(snapshots: List<ReportSnapshot>): List<Long>
    @Delete suspend fun delete(snapshot:ReportSnapshot)
}
internal fun ReportSnapshot.matches(query:String):Boolean =
    name.contains(query.trim(),ignoreCase=true)||reportDate.contains(query.trim())
internal fun ReportSnapshot.preview()=dashboardSnapshot(decodeTable(tanksJson),loadFlow(flowsJson))
