package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.TargetEntity
import com.example.ui.components.TargetPreviewWithCrosshair
import com.example.ui.theme.CutLarge
import com.example.ui.theme.CutSmall

@Composable
fun TargetsScreen(
    targets: List<TargetEntity>,
    loadBitmap: (TargetEntity) -> Bitmap?,
    onToggleTarget: (TargetEntity, Boolean) -> Unit,
    onEditTarget: (TargetEntity) -> Unit,
    onResetPresets: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Visual Match Templates",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = "Crosshair marks the exact screen pixel tapped when matched.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(
                    onClick = onResetPresets,
                    modifier = Modifier.testTag("reset_presets_button")
                ) {
                    Icon(Icons.Default.RestartAlt, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Reset")
                }
            }
        }

        items(targets, key = { it.id }) { target ->
            val bitmap = remember(target.id, target.customImagePath, target.drawableName) {
                loadBitmap(target)
            }
            TargetDetailCard(
                target = target,
                bitmap = bitmap,
                onToggle = { enabled -> onToggleTarget(target, enabled) },
                onEdit = { onEditTarget(target) }
            )
        }
    }
}

@Composable
private fun TargetDetailCard(
    target: TargetEntity,
    bitmap: Bitmap?,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit
) {
    Card(
        shape = CutLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (target.isEnabled) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.outline
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(CutLarge)
            .clickable(onClick = onEdit)
            .testTag("target_card_${target.id}")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            TargetPreviewWithCrosshair(
                bitmap = bitmap,
                tapAnchorX = target.tapAnchorX,
                tapAnchorY = target.tapAnchorY,
                cropLeft = target.matchCropLeft,
                cropTop = target.matchCropTop,
                cropRight = target.matchCropRight,
                cropBottom = target.matchCropBottom,
                modifier = Modifier.width(120.dp)
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Surface(
                        shape = CutSmall,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "#${target.priority} • ${target.category}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    Switch(
                        checked = target.isEnabled,
                        onCheckedChange = onToggle
                    )
                }

                Text(
                    text = target.name,
                    style = MaterialTheme.typography.titleMedium
                )

                Text(
                    text = "Confidence ${(target.confidenceThreshold * 100).toInt()}% • " +
                        "Cooldown ${String.format("%.1f", target.cooldownMs / 1000f)}s",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "${target.tapCount} taps",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    OutlinedButton(
                        onClick = onEdit,
                        shape = CutSmall,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.height(36.dp)
                    ) {
                        Icon(
                            Icons.Default.Tune,
                            contentDescription = null,
                            modifier = Modifier.padding(end = 4.dp)
                        )
                        Text("Calibrate")
                    }
                }
            }
        }
    }
}
