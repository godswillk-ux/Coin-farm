package com.example.ui.screens

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.TargetEntity
import com.example.service.AutomationRuntimeState
import com.example.service.VisionMode
import com.example.ui.components.TargetPreviewWithCrosshair
import com.example.ui.theme.CutLarge
import com.example.ui.theme.CutMedium
import com.example.ui.theme.CutSmall
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.MintEmerald

@Composable
fun DashboardScreen(
    runtimeState: AutomationRuntimeState,
    targets: List<TargetEntity>,
    totalTaps: Int,
    notificationsGranted: Boolean,
    loadBitmap: (TargetEntity) -> Bitmap?,
    onRequestAccessibility: () -> Unit,
    onRequestOverlay: () -> Unit,
    onRequestNotifications: () -> Unit,
    onStartLiveProjection: () -> Unit,
    onStopScanning: () -> Unit,
    onToggleOverlay: () -> Unit,
    onToggleTarget: (TargetEntity, Boolean) -> Unit,
    onEditTarget: (TargetEntity) -> Unit,
    onOpenTargetsTab: () -> Unit
) {
    val allPermissionsReady = runtimeState.isAccessibilityConnected &&
        runtimeState.isOverlayPermissionGranted &&
        notificationsGranted

    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. If permissions aren't complete yet, surface checklist cleanly at top
            if (!allPermissionsReady) {
                item {
                    SetupChecklistBlock(
                        runtimeState = runtimeState,
                        notificationsGranted = notificationsGranted,
                        onRequestAccessibility = onRequestAccessibility,
                        onRequestOverlay = onRequestOverlay,
                        onRequestNotifications = onRequestNotifications
                    )
                }
            }

            // 2. Compact horizontal Farm Scoreboard strip
            item {
                FarmScoreboardStrip(
                    runtimeState = runtimeState,
                    totalTaps = totalTaps
                )
            }

            // 3. Target Queue list header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Farm Targets Queue",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "Tap any row to move its tap crosshair",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(
                        onClick = onOpenTargetsTab,
                        modifier = Modifier.testTag("manage_targets_button")
                    ) {
                        Text("Manage (${targets.size})")
                    }
                }
            }

            // 4. Horizontal row cards (new layout replacing old 2x2 grid)
            items(targets.take(4), key = { it.id }) { target ->
                val bmp = remember(target.id, target.customImagePath, target.drawableName) {
                    loadBitmap(target)
                }
                TargetQueueRowCard(
                    target = target,
                    bitmap = bmp,
                    onToggle = { enabled -> onToggleTarget(target, enabled) },
                    onClick = { onEditTarget(target) }
                )
            }

            // 5. Once permissions are granted, tuck status rows cleanly at bottom
            if (allPermissionsReady) {
                item {
                    SetupChecklistBlock(
                        runtimeState = runtimeState,
                        notificationsGranted = notificationsGranted,
                        onRequestAccessibility = onRequestAccessibility,
                        onRequestOverlay = onRequestOverlay,
                        onRequestNotifications = onRequestNotifications
                    )
                }
            }
        }

        // Bottom thumb-zone control dock
        BottomFarmControlDock(
            runtimeState = runtimeState,
            onStartLiveProjection = onStartLiveProjection,
            onStopScanning = onStopScanning,
            onToggleOverlay = onToggleOverlay
        )
    }
}

@Composable
private fun FarmScoreboardStrip(
    runtimeState: AutomationRuntimeState,
    totalTaps: Int
) {
    val accent by animateColorAsState(
        targetValue = if (runtimeState.isScanning) MintEmerald else GoldPrimary,
        label = "farmAccent"
    )

    Surface(
        shape = CutLarge,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.horizontalGradient(
                        listOf(accent.copy(alpha = 0.14f), Color.Transparent)
                    )
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = runtimeState.statusMessage,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = CutSmall,
                    color = accent.copy(alpha = 0.18f)
                ) {
                    Text(
                        text = when (runtimeState.visionMode) {
                            VisionMode.MEDIA_PROJECTION -> "STREAM"
                            VisionMode.ACCESSIBILITY_VISION -> "VISION"
                            VisionMode.IDLE -> "STANDBY"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ScoreMetricBox("SESSION", "${runtimeState.sessionTapCount}", Modifier.weight(1f))
                ScoreMetricBox("LIFETIME", "$totalTaps", Modifier.weight(1f))
                ScoreMetricBox("SCAN", "${runtimeState.lastScanDurationMs}ms", Modifier.weight(1f))
            }

            if (runtimeState.lastMatchedName != null && runtimeState.lastTapX != null) {
                Text(
                    text = "Last tap: ${runtimeState.lastMatchedName} " +
                        "(${((runtimeState.lastMatchConfidence ?: 0f) * 100).toInt()}%) " +
                        "@ (${runtimeState.lastTapX}, ${runtimeState.lastTapY})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun ScoreMetricBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = CutSmall,
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun TargetQueueRowCard(
    target: TargetEntity,
    bitmap: Bitmap?,
    onToggle: (Boolean) -> Unit,
    onClick: () -> Unit
) {
    Surface(
        shape = CutMedium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (target.isEnabled) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
            } else {
                MaterialTheme.colorScheme.outline
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(CutMedium)
            .clickable(onClick = onClick)
            .testTag("quick_target_${target.id}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TargetPreviewWithCrosshair(
                bitmap = bitmap,
                tapAnchorX = target.tapAnchorX,
                tapAnchorY = target.tapAnchorY,
                cropLeft = target.matchCropLeft,
                cropTop = target.matchCropTop,
                cropRight = target.matchCropRight,
                cropBottom = target.matchCropBottom,
                modifier = Modifier.width(84.dp)
            )

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = target.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Priority #${target.priority} • ${(target.confidenceThreshold * 100).toInt()}% match",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${target.tapCount} taps",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Switch(
                checked = target.isEnabled,
                onCheckedChange = onToggle
            )
        }
    }
}

@Composable
private fun SetupChecklistBlock(
    runtimeState: AutomationRuntimeState,
    notificationsGranted: Boolean,
    onRequestAccessibility: () -> Unit,
    onRequestOverlay: () -> Unit,
    onRequestNotifications: () -> Unit
) {
    Surface(
        shape = CutMedium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "System Permissions",
                style = MaterialTheme.typography.titleMedium
            )

            PermissionTile(
                icon = Icons.Default.AccessibilityNew,
                title = "Accessibility Service",
                subtitle = if (runtimeState.isAccessibilityConnected) "Connected" else "Tap to enable background taps",
                isGranted = runtimeState.isAccessibilityConnected,
                onClick = onRequestAccessibility,
                testTag = "perm_accessibility_row"
            )

            PermissionTile(
                icon = Icons.Default.Layers,
                title = "Display Over Other Apps",
                subtitle = if (runtimeState.isOverlayPermissionGranted) "Allowed" else "Needed for floating right-edge dock",
                isGranted = runtimeState.isOverlayPermissionGranted,
                onClick = onRequestOverlay,
                testTag = "perm_overlay_row"
            )

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                PermissionTile(
                    icon = Icons.Default.NotificationsActive,
                    title = "Background Notification",
                    subtitle = if (notificationsGranted) "Allowed" else "Needed on Android 13+",
                    isGranted = notificationsGranted,
                    onClick = onRequestNotifications,
                    testTag = "perm_notifications_row"
                )
            }
        }
    }
}

@Composable
private fun PermissionTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isGranted: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = CutSmall,
        color = if (isGranted) {
            MintEmerald.copy(alpha = 0.12f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
        border = BorderStroke(
            1.dp,
            if (isGranted) MintEmerald.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(CutSmall)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isGranted) MintEmerald else MaterialTheme.colorScheme.primary
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.labelLarge)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = if (isGranted) Icons.Default.CheckCircle else Icons.AutoMirrored.Filled.OpenInNew,
                contentDescription = if (isGranted) "Granted" else "Configure",
                tint = if (isGranted) MintEmerald else MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun BottomFarmControlDock(
    runtimeState: AutomationRuntimeState,
    onStartLiveProjection: () -> Unit,
    onStopScanning: () -> Unit,
    onToggleOverlay: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (runtimeState.isScanning) {
                Button(
                    onClick = onStopScanning,
                    shape = CutSmall,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier
                        .weight(1.3f)
                        .height(50.dp)
                        .testTag("stop_scanning_button")
                ) {
                    Icon(Icons.Default.Pause, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("STOP FARM")
                }
            } else {
                Button(
                    onClick = onStartLiveProjection,
                    enabled = runtimeState.isAccessibilityConnected,
                    shape = CutSmall,
                    modifier = Modifier
                        .weight(1.3f)
                        .height(50.dp)
                        .testTag("start_scanning_button")
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("START FARM")
                }
            }

            OutlinedButton(
                onClick = onToggleOverlay,
                enabled = runtimeState.isOverlayPermissionGranted || runtimeState.isAccessibilityConnected,
                shape = CutSmall,
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("toggle_overlay_button")
            ) {
                Icon(
                    imageVector = if (runtimeState.isOverlayVisible) {
                        Icons.Default.VisibilityOff
                    } else {
                        Icons.Default.Visibility
                    },
                    contentDescription = null
                )
                Spacer(Modifier.width(6.dp))
                Text(if (runtimeState.isOverlayVisible) "HIDE DOCK" else "FLOAT DOCK")
            }
        }
    }
}
