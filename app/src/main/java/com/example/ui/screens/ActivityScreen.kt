package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.AutomationSettings
import com.example.data.TapLogEntity
import com.example.ui.theme.CutLarge
import com.example.ui.theme.CutMedium
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun ActivityScreen(
    settings: AutomationSettings,
    logs: List<TapLogEntity>,
    onUpdateScanInterval: (Long) -> Unit,
    onUpdateGlobalCooldown: (Long) -> Unit,
    onSetTapPulse: (Boolean) -> Unit,
    onSetMultiScale: (Boolean) -> Unit,
    onSetHybridAssist: (Boolean) -> Unit,
    onSetAutoPause: (Boolean) -> Unit,
    onClearLogs: () -> Unit
) {
    val timeFormat = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Farm Speed & Tap Logs",
                style = MaterialTheme.typography.headlineMedium
            )
        }

        item {
            Card(
                shape = CutLarge,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Detection & Timing",
                        style = MaterialTheme.typography.titleMedium
                    )

                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Screen Scan Interval", style = MaterialTheme.typography.labelLarge)
                            Text(
                                text = "${settings.scanIntervalMs} ms",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = settings.scanIntervalMs.toFloat(),
                            onValueChange = { onUpdateScanInterval(it.roundToInt().toLong()) },
                            valueRange = 350f..2500f
                        )
                    }

                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Global Tap Cooldown", style = MaterialTheme.typography.labelLarge)
                            Text(
                                text = "${String.format("%.1f", settings.globalCooldownMs / 1000f)} s",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        Slider(
                            value = settings.globalCooldownMs.toFloat(),
                            onValueChange = { onUpdateGlobalCooldown(it.roundToInt().toLong()) },
                            valueRange = 500f..5000f
                        )
                    }

                    SettingToggleRow(
                        title = "Multi-Scale Screen Matching",
                        subtitle = "Matches button templates across different DPIs & screen sizes",
                        checked = settings.multiScaleMatching,
                        onCheckedChange = onSetMultiScale
                    )

                    SettingToggleRow(
                        title = "Visual Tap Reticle Pulse",
                        subtitle = "Draws a brief emerald ring where Coin Auto Farm taps",
                        checked = settings.showTapPulse,
                        onCheckedChange = onSetTapPulse
                    )

                    SettingToggleRow(
                        title = "Auto-Pause After Tap",
                        subtitle = "Stops scanning after completing 1 matched tap",
                        checked = settings.autoPauseOnTap,
                        onCheckedChange = onSetAutoPause
                    )

                    SettingToggleRow(
                        title = "Accessibility Text Assist",
                        subtitle = "Secondary UI-tree fallback for labeled buttons (Watch ad, Open Store)",
                        checked = settings.hybridAccessibilityAssist,
                        onCheckedChange = onSetHybridAssist
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Recent Automated Taps",
                    style = MaterialTheme.typography.titleLarge
                )
                if (logs.isNotEmpty()) {
                    TextButton(
                        onClick = onClearLogs,
                        modifier = Modifier.testTag("clear_logs_button")
                    ) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = null)
                        Text("Clear")
                    }
                }
            }
        }

        if (logs.isEmpty()) {
            item {
                Card(
                    shape = CutMedium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.History,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "No automated taps recorded yet",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Tap Start Farm or press Play on the right-edge floating dock to begin farming.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(logs, key = { it.id }) { log ->
                Surface(
                    shape = CutMedium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.TouchApp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = log.targetName,
                                style = MaterialTheme.typography.labelLarge
                            )
                            Text(
                                text = "(${log.tapX}, ${log.tapY}) • ${(log.confidence * 100).toInt()}% • ${log.matchMethod}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = timeFormat.format(Date(log.timestamp)),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}
