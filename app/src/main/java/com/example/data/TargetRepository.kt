package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class TargetRepository(
    private val context: Context,
    private val dao: TapSightDao
) {
    val allTargets: Flow<List<TargetEntity>> = dao.observeAllTargets()
    val recentLogs: Flow<List<TapLogEntity>> = dao.observeRecentLogs()
    val totalTaps: Flow<Int> = dao.observeTotalTaps()

    suspend fun ensurePresetsSeeded() {
        val existingCount = dao.getTargetCount()
        if (existingCount == 0) {
            dao.insertTargetsIgnore(defaultPresets())
        }
    }

    suspend fun resetPresetsToDefault() {
        dao.insertTargetsIgnore(defaultPresets())
        defaultPresets().forEach { preset ->
            val current = dao.getTargetById(preset.id)
            if (current != null) {
                dao.updateTarget(
                    preset.copy(
                        tapCount = current.tapCount,
                        lastTappedAt = current.lastTappedAt
                    )
                )
            }
        }
    }

    suspend fun getEnabledTargets(): List<TargetEntity> = dao.getEnabledTargetsOnce()

    suspend fun setTargetEnabled(id: String, enabled: Boolean) {
        dao.setTargetEnabled(id, enabled)
    }

    suspend fun updateTargetConfig(target: TargetEntity) {
        dao.updateTarget(target)
    }

    suspend fun recordTap(
        targetId: String,
        targetName: String,
        confidence: Float,
        tapX: Int,
        tapY: Int,
        matchMethod: String
    ) {
        val now = System.currentTimeMillis()
        dao.incrementTapCount(targetId, now)
        dao.insertLog(
            TapLogEntity(
                targetId = targetId,
                targetName = targetName,
                confidence = confidence,
                tapX = tapX,
                tapY = tapY,
                matchMethod = matchMethod,
                timestamp = now
            )
        )
    }

    suspend fun clearLogs() {
        dao.clearLogs()
    }

    suspend fun addCustomTargetFromUri(
        uri: Uri,
        name: String,
        threshold: Float = 0.78f,
        foregroundWeighted: Boolean = false
    ): TargetEntity? = withContext(Dispatchers.IO) {
        val bitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream)
        } ?: return@withContext null

        val dir = File(context.filesDir, "custom_targets").apply { mkdirs() }
        val id = "custom_${UUID.randomUUID().toString().take(8)}"
        val outFile = File(dir, "$id.png")
        FileOutputStream(outFile).use { fos ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
        }
        bitmap.recycle()

        val entity = TargetEntity(
            id = id,
            name = name.ifBlank { "Custom Target" },
            category = "CUSTOM",
            isPreset = false,
            customImagePath = outFile.absolutePath,
            isEnabled = true,
            confidenceThreshold = threshold,
            tapAnchorX = 0.5f,
            tapAnchorY = 0.5f,
            matchCropLeft = 0f,
            matchCropTop = 0f,
            matchCropRight = 1f,
            matchCropBottom = 1f,
            cooldownMs = 2500L,
            priority = 10,
            foregroundWeighted = foregroundWeighted
        )
        dao.insertTarget(entity)
        entity
    }

    suspend fun deleteCustomTarget(target: TargetEntity) = withContext(Dispatchers.IO) {
        if (!target.isPreset) {
            target.customImagePath?.let { path ->
                runCatching { File(path).delete() }
            }
            dao.deleteCustomTarget(target.id)
        }
    }

    fun loadTargetBitmap(target: TargetEntity): Bitmap? {
        return try {
            if (target.drawableName != null) {
                val resId = context.resources.getIdentifier(
                    target.drawableName,
                    "drawable",
                    context.packageName
                )
                if (resId != 0) {
                    val opts = BitmapFactory.Options().apply { inScaled = false }
                    BitmapFactory.decodeResource(context.resources, resId, opts)
                } else null
            } else if (target.customImagePath != null) {
                BitmapFactory.decodeFile(target.customImagePath)
            } else null
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        fun defaultPresets(): List<TargetEntity> = listOf(
            TargetEntity(
                id = "preset_close_x",
                name = "Close Ad (X)",
                category = "DISMISS",
                isPreset = true,
                drawableName = "target_close_x",
                isEnabled = true,
                confidenceThreshold = 0.76f,
                // Exact measured intersection of the white X in 98x64 image
                tapAnchorX = 0.393f,
                tapAnchorY = 0.445f,
                // Focus crop around the X glyph while keeping context
                matchCropLeft = 0.16f,
                matchCropTop = 0.12f,
                matchCropRight = 0.62f,
                matchCropBottom = 0.74f,
                cooldownMs = 2200L,
                priority = 1,
                accessibilityLabelHint = "Close",
                foregroundWeighted = true
            ),
            TargetEntity(
                id = "preset_skip_play",
                name = "Skip / Next (Play)",
                category = "SKIP",
                isPreset = true,
                drawableName = "target_skip_play",
                isEnabled = true,
                confidenceThreshold = 0.75f,
                // Exact measured center of the white >| icon in 121x128 image
                tapAnchorX = 0.645f,
                tapAnchorY = 0.398f,
                matchCropLeft = 0.33f,
                matchCropTop = 0.12f,
                matchCropRight = 0.96f,
                matchCropBottom = 0.70f,
                cooldownMs = 2200L,
                priority = 2,
                accessibilityLabelHint = "Skip",
                foregroundWeighted = true
            ),
            TargetEntity(
                id = "preset_watch_ad",
                name = "Watch ad",
                category = "REWARD",
                isPreset = true,
                drawableName = "target_watch_ad",
                isEnabled = true,
                confidenceThreshold = 0.79f,
                // Exact measured center of the yellow Watch ad pill in 319x171 image
                tapAnchorX = 0.403f,
                tapAnchorY = 0.412f,
                matchCropLeft = 0.04f,
                matchCropTop = 0.10f,
                matchCropRight = 0.78f,
                matchCropBottom = 0.76f,
                cooldownMs = 3000L,
                priority = 3,
                accessibilityLabelHint = "Watch ad",
                foregroundWeighted = false
            ),
            TargetEntity(
                id = "preset_open_store",
                name = "Open Store",
                category = "STORE",
                isPreset = true,
                drawableName = "target_open_store",
                isEnabled = true,
                confidenceThreshold = 0.79f,
                // Exact measured center of Open Store >| in 233x111 image
                tapAnchorX = 0.519f,
                tapAnchorY = 0.482f,
                matchCropLeft = 0.08f,
                matchCropTop = 0.18f,
                matchCropRight = 0.94f,
                matchCropBottom = 0.80f,
                cooldownMs = 3000L,
                priority = 4,
                accessibilityLabelHint = "Open Store",
                foregroundWeighted = false
            )
        )
    }
}
