package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "day_marks")
data class DayMarkEntity(
    @PrimaryKey val dateKey: String,
    val markType: String,
)
