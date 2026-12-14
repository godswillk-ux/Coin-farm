package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "tap_logs")
data class TapLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val targetId: String,
    val targetName: String,
    val confidence: Float,
    val tapX: Int,
    val tapY: Int,
    val matchMethod: String,
    val timestamp: Long = System.currentTimeMillis()
)
