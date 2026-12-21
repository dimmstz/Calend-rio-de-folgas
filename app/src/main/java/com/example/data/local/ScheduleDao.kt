package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ScheduleDao {
    @Query("SELECT * FROM day_marks")
    fun observeAllMarks(): Flow<List<DayMarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMark(mark: DayMarkEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMarks(marks: List<DayMarkEntity>)

    @Query("DELETE FROM day_marks WHERE dateKey = :dateKey")
    suspend fun deleteMark(dateKey: String)

    @Query("DELETE FROM day_marks WHERE dateKey LIKE :prefix || '%'")
    suspend fun deleteMarksByPrefix(prefix: String)

    @Query("DELETE FROM day_marks WHERE dateKey LIKE :prefix || '%' AND markType = :markType")
    suspend fun deleteMarksByPrefixAndType(prefix: String, markType: String)

    @Query("SELECT * FROM app_settings")
    fun observeSettings(): Flow<List<AppSettingEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSetting(setting: AppSettingEntity)
}
