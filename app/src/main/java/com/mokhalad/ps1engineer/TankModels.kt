package com.mokhalad.ps1engineer

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName="tanks", indices=[Index(value=["code"], unique=true)])
data class TankRecord(@PrimaryKey(autoGenerate=true) val id:Long=0, val code:String, val status:String, val notes:String)

@Entity(tableName="tank_readings", foreignKeys=[ForeignKey(entity=TankRecord::class,parentColumns=["id"],childColumns=["tankId"],onDelete=ForeignKey.RESTRICT)],indices=[Index("tankId")])
data class TankReading(@PrimaryKey(autoGenerate=true) val id:Long=0, val tankId:Long, val levelCm:Double, val recordedAt:Long, val notes:String)

@Dao interface TankDao {
    @Query("SELECT * FROM tanks ORDER BY code") fun tanks():Flow<List<TankRecord>>
    @Query("SELECT * FROM tank_readings WHERE tankId=:tankId ORDER BY recordedAt DESC,id DESC") fun readings(tankId:Long):Flow<List<TankReading>>
    @Insert suspend fun insertTank(tank:TankRecord):Long
    @Update suspend fun updateTank(tank:TankRecord)
    @Insert suspend fun insertReading(reading:TankReading):Long
    @Update suspend fun updateReading(reading:TankReading)
    @Delete suspend fun deleteReading(reading:TankReading)
}
