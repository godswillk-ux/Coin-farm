package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "targets")
data class TargetEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: String,
    val isPreset: Boolean,
    val drawableName: String? = null,
    val customImagePath: String? = null,
    val isEnabled: Boolean = true,
    val confidenceThreshold: Float = 0.78f,
    val tapAnchorX: Float = 0.5f,
    val tapAnchorY: Float = 0.5f,
    val matchCropLeft: Float = 0f,
    val matchCropTop: Float = 0f,
    val matchCropRight: Float = 1f,
    val matchCropBottom: Float = 1f,
    val cooldownMs: Long = 2500L,
    val priority: Int = 5,
    val accessibilityLabelHint: String? = null,
    val foregroundWeighted: Boolean = false,
    val tapCount: Int = 0,
    val lastTappedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)
