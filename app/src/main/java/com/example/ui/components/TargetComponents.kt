package com.example.ui.components

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.TargetEntity
import com.example.ui.theme.CutLarge
import com.example.ui.theme.CutSmall
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.MintEmerald
import kotlin.math.roundToInt

@Composable
fun TargetPreviewWithCrosshair(
    bitmap: Bitmap?,
    tapAnchorX: Float,
    tapAnchorY: Float,
    cropLeft: Float = 0f,
    cropTop: Float = 0f,
    cropRight: Float = 1f,
    cropBottom: Float = 1f,
    modifier: Modifier = Modifier,
    editable: Boolean = false,
    onAnchorChanged: ((Float, Float) -> Unit)? = null
) {
    val aspect = remember(bitmap) {
        if (bitmap != null && bitmap.height > 0) {
            (bitmap.width.toFloat() / bitmap.height.toFloat()).coerceIn(0.6f, 2.8f)
        } else 1.6f
    }

    Box(
        modifier = modifier
            .clip(CutSmall)
            .background(Color(0xFF0E0C09))
            .border(1.dp, MaterialTheme.colorScheme.outline, CutSmall)
            .aspectRatio(aspect)
            .then(
                if (editable && onAnchorChanged != null) {
                    Modifier.pointerInput(Unit) {
                        detectTapGestures { offset ->
                            val nx = (offset.x / size.width).coerceIn(0.05f, 0.95f)
                            val ny = (offset.y / size.height).coerceIn(0.05f, 0.95f)
                            onAnchorChanged(nx, ny)
                        }
                    }
                } else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "Target template preview",
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Default.CenterFocusStrong,
                contentDescription = "Missing target image",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(32.dp)
            )
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            if (cropLeft > 0.01f || cropTop > 0.01f || cropRight < 0.99f || cropBottom < 0.99f) {
                val cl = cropLeft * size.width
                val ct = cropTop * size.height
                val cw = (cropRight - cropLeft) * size.width
                val ch = (cropBottom - cropTop) * size.height
                drawRect(
                    color = GoldPrimary.copy(alpha = 0.5f),
                    topLeft = Offset(cl, ct),
                    size = Size(cw, ch),
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }

            val cx = tapAnchorX * size.width
            val cy = tapAnchorY * size.height
            val arm = 10.dp.toPx()

            drawCircle(
                color = Color.Black.copy(alpha = 0.7f),
                radius = 9.dp.toPx(),
                center = Offset(cx, cy),
                style = Stroke(width = 3.dp.toPx())
            )
            drawCircle(
                color = MintEmerald,
                radius = 9.dp.toPx(),
                center = Offset(cx, cy),
                style = Stroke(width = 1.8.dp.toPx())
            )
            drawLine(
                color = MintEmerald,
                start = Offset(cx - arm, cy),
                end = Offset(cx + arm, cy),
                strokeWidth = 1.6.dp.toPx()
            )
            drawLine(
                color = MintEmerald,
                start = Offset(cx, cy - arm),
                end = Offset(cx, cy + arm),
                strokeWidth = 1.6.dp.toPx()
            )
            drawCircle(
                color = GoldPrimary,
                radius = 3.dp.toPx(),
                center = Offset(cx, cy)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TargetConfigBottomSheet(
    target: TargetEntity,
    previewBitmap: Bitmap?,
    onDismiss: () -> Unit,
    onSave: (TargetEntity) -> Unit,
    onDelete: ((TargetEntity) -> Unit)? = null
) {
    var name by remember(target.id) { mutableStateOf(target.name) }
    var anchorX by remember(target.id) { mutableFloatStateOf(target.tapAnchorX) }
    var anchorY by remember(target.id) { mutableFloatStateOf(target.tapAnchorY) }
    var threshold by remember(target.id) { mutableFloatStateOf(target.confidenceThreshold) }
    var cooldownMs by remember(target.id) { mutableFloatStateOf(target.cooldownMs.toFloat()) }
    var priority by remember(target.id) { mutableIntStateOf(target.priority) }
    var foregroundWeighted by remember(target.id) { mutableStateOf(target.foregroundWeighted) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = CutLarge,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Tune,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Calibrate Tap Target",
                    style = MaterialTheme.typography.titleLarge
                )
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Target Label") },
                singleLine = true,
                shape = CutSmall,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("target_name_input")
            )

            Text(
                text = "Tap on the preview to set exact tap point:",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                TargetPreviewWithCrosshair(
                    bitmap = previewBitmap,
                    tapAnchorX = anchorX,
                    tapAnchorY = anchorY,
                    cropLeft = target.matchCropLeft,
                    cropTop = target.matchCropTop,
                    cropRight = target.matchCropRight,
                    cropBottom = target.matchCropBottom,
                    editable = true,
                    onAnchorChanged = { x, y ->
                        anchorX = x
                        anchorY = y
                    },
                    modifier = Modifier
                        .fillMaxWidth(0.75f)
                        .testTag("editable_crosshair_preview")
                )
            }

            Text(
                text = "Anchor: (${(anchorX * 100).roundToInt()}%, ${(anchorY * 100).roundToInt()}%) • Gold frame = match region",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Match Confidence", style = MaterialTheme.typography.labelLarge)
                    Text(
                        text = "${(threshold * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                Slider(
                    value = threshold,
                    onValueChange = { threshold = it },
                    valueRange = 0.60f..0.95f
                )
            }

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Re-tap Cooldown", style = MaterialTheme.typography.labelLarge)
                    Text(
                        text = "${String.format("%.1f", cooldownMs / 1000f)}s",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = cooldownMs,
                    onValueChange = { cooldownMs = it },
                    valueRange = 500f..8000f
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Priority Order", style = MaterialTheme.typography.labelLarge)
                    Text(
                        "Lower number taps first if multiple buttons appear",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { priority = (priority - 1).coerceAtLeast(1) },
                        shape = CutSmall,
                        modifier = Modifier.size(48.dp),
                        contentPadding = PaddingValues(0.dp)
                    ) { Text("-") }
                    Text(
                        text = "#$priority",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedButton(
                        onClick = { priority = (priority + 1).coerceAtMost(10) },
                        shape = CutSmall,
                        modifier = Modifier.size(48.dp),
                        contentPadding = PaddingValues(0.dp)
                    ) { Text("+") }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Foreground Icon Focus", style = MaterialTheme.typography.labelLarge)
                    Text(
                        "Best for transparent X / Skip icons over changing backgrounds",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(12.dp))
                Switch(
                    checked = foregroundWeighted,
                    onCheckedChange = { foregroundWeighted = it }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!target.isPreset && onDelete != null) {
                    OutlinedButton(
                        onClick = { onDelete(target) },
                        shape = CutSmall,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete target")
                    }
                }
                OutlinedButton(
                    onClick = onDismiss,
                    shape = CutSmall,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        onSave(
                            target.copy(
                                name = name.ifBlank { target.name },
                                tapAnchorX = anchorX,
                                tapAnchorY = anchorY,
                                confidenceThreshold = threshold,
                                cooldownMs = cooldownMs.roundToInt().toLong(),
                                priority = priority,
                                foregroundWeighted = foregroundWeighted
                            )
                        )
                    },
                    shape = CutSmall,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("save_target_button")
                ) {
                    Text("Save Target")
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
fun AddCustomTargetDialog(
    imageUri: Uri,
    onDismiss: () -> Unit,
    onConfirm: (name: String, foregroundWeighted: Boolean) -> Unit
) {
    var name by remember(imageUri) { mutableStateOf("Custom Button") }
    var foregroundWeighted by remember(imageUri) { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = CutLarge,
        title = { Text("Add Coin Farm Target") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Name this button screenshot so Coin Auto Farm can detect and tap it automatically.",
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Target Name") },
                    singleLine = true,
                    shape = CutSmall,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Icon / Transparent Mode", style = MaterialTheme.typography.labelLarge)
                        Text(
                            "Enable for white X or skip icons over changing backgrounds",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = foregroundWeighted,
                        onCheckedChange = { foregroundWeighted = it }
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(name, foregroundWeighted) }, shape = CutSmall) {
                Text("Import Target")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
