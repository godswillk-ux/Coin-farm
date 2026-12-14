package com.example

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.TargetEntity
import com.example.service.ScreenCaptureService
import com.example.ui.TapSightViewModel
import com.example.ui.components.AddCustomTargetDialog
import com.example.ui.components.TargetConfigBottomSheet
import com.example.ui.screens.ActivityScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.TargetsScreen
import com.example.ui.theme.CutLarge
import com.example.ui.theme.CutSmall
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.MintEmerald
import com.example.ui.theme.TapSightTheme

enum class AppTab(val label: String) {
    DASHBOARD("Farm Hub"),
    TARGETS("Targets"),
    ACTIVITY("Tuning")
}

class MainActivity : ComponentActivity() {
    private val viewModel: TapSightViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val darkTheme by viewModel.darkTheme.collectAsStateWithLifecycle()
            TapSightTheme(darkTheme = darkTheme) {
                CoinAutoFarmShell(
                    viewModel = viewModel,
                    darkTheme = darkTheme,
                    onToggleTheme = { viewModel.toggleTheme() }
                )
            }
        }
    }
}

@Composable
fun CoinAutoFarmShell(
    viewModel: TapSightViewModel,
    darkTheme: Boolean,
    onToggleTheme: () -> Unit
) {
    val context = LocalContext.current
    val runtimeState by viewModel.runtimeState.collectAsStateWithLifecycle()
    val targets by viewModel.targets.collectAsStateWithLifecycle()
    val logs by viewModel.recentLogs.collectAsStateWithLifecycle()
    val totalTaps by viewModel.totalTaps.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(AppTab.DASHBOARD) }
    var editingTarget by remember { mutableStateOf<TargetEntity?>(null) }
    var pendingCustomImageUri by remember { mutableStateOf<Uri?>(null) }
    var showAccessibilityDisclosure by remember { mutableStateOf(false) }

    var notificationsGranted by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else true
        )
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshPermissions()
        notificationsGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else true
    }

    if (currentTab != AppTab.DASHBOARD) {
        BackHandler {
            currentTab = AppTab.DASHBOARD
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationsGranted = granted
    }

    val projectionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            val intent = Intent(context, ScreenCaptureService::class.java).apply {
                action = ScreenCaptureService.ACTION_START
                putExtra(ScreenCaptureService.EXTRA_RESULT_CODE, result.resultCode)
                putExtra(ScreenCaptureService.EXTRA_RESULT_DATA, result.data)
            }
            ContextCompat.startForegroundService(context, intent)
        } else {
            Toast.makeText(context, "Screen capture permission cancelled", Toast.LENGTH_SHORT).show()
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pendingCustomImageUri = uri
        }
    }

    val openOverlaySettings: () -> Unit = {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        )
        context.startActivity(intent)
    }

    val openAccessibilitySettings: () -> Unit = {
        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }

    val launchMediaProjection: () -> Unit = {
        if (!runtimeState.isAccessibilityConnected) {
            showAccessibilityDisclosure = true
        } else {
            val manager = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            projectionLauncher.launch(manager.createScreenCaptureIntent())
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.background)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(if (runtimeState.isScanning) MintEmerald else GoldPrimary)
                            )
                            Text(
                                text = "Coin Auto Farm",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        IconButton(
                            onClick = onToggleTheme,
                            modifier = Modifier.testTag("theme_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (darkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                                contentDescription = "Toggle theme"
                            )
                        }
                    }

                    if (!useRail) {
                        TopSegmentedNavStrip(
                            currentTab = currentTab,
                            onSelectTab = { currentTab = it }
                        )
                    }
                }
            },
            floatingActionButton = {
                if (currentTab == AppTab.TARGETS) {
                    FloatingActionButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        shape = CutSmall,
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("add_custom_target_fab")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AddPhotoAlternate,
                            contentDescription = "Add custom target image"
                        )
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        AppTab.entries.forEach { tab ->
                            NavigationRailItem(
                                selected = currentTab == tab,
                                onClick = { currentTab = tab },
                                icon = { Text(tab.label.take(1)) },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 760.dp)
                    ) {
                        when (currentTab) {
                            AppTab.DASHBOARD -> DashboardScreen(
                                runtimeState = runtimeState,
                                targets = targets,
                                totalTaps = totalTaps,
                                notificationsGranted = notificationsGranted,
                                loadBitmap = { viewModel.loadPreviewBitmap(it) },
                                onRequestAccessibility = { showAccessibilityDisclosure = true },
                                onRequestOverlay = openOverlaySettings,
                                onRequestNotifications = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                },
                                onStartLiveProjection = launchMediaProjection,
                                onStopScanning = { viewModel.stopScanning() },
                                onToggleOverlay = {
                                    if (runtimeState.isOverlayVisible) {
                                        viewModel.hideOverlay()
                                    } else {
                                        val ok = viewModel.showOverlay()
                                        if (!ok) {
                                            openOverlaySettings()
                                        }
                                    }
                                },
                                onToggleTarget = { target, enabled ->
                                    viewModel.toggleTargetEnabled(target, enabled)
                                },
                                onEditTarget = { editingTarget = it },
                                onOpenTargetsTab = { currentTab = AppTab.TARGETS }
                            )

                            AppTab.TARGETS -> TargetsScreen(
                                targets = targets,
                                loadBitmap = { viewModel.loadPreviewBitmap(it) },
                                onToggleTarget = { target, enabled ->
                                    viewModel.toggleTargetEnabled(target, enabled)
                                },
                                onEditTarget = { editingTarget = it },
                                onResetPresets = { viewModel.resetPresets() }
                            )

                            AppTab.ACTIVITY -> ActivityScreen(
                                settings = settings,
                                logs = logs,
                                onUpdateScanInterval = { viewModel.updateScanInterval(it) },
                                onUpdateGlobalCooldown = { viewModel.updateGlobalCooldown(it) },
                                onSetTapPulse = { viewModel.setShowTapPulse(it) },
                                onSetMultiScale = { viewModel.setMultiScale(it) },
                                onSetHybridAssist = { viewModel.setHybridAssist(it) },
                                onSetAutoPause = { viewModel.setAutoPauseOnTap(it) },
                                onClearLogs = { viewModel.clearLogs() }
                            )
                        }
                    }
                }
            }
        }
    }

    editingTarget?.let { target ->
        val bmp = remember(target.id, target.customImagePath, target.drawableName) {
            viewModel.loadPreviewBitmap(target)
        }
        TargetConfigBottomSheet(
            target = target,
            previewBitmap = bmp,
            onDismiss = { editingTarget = null },
            onSave = { updated ->
                viewModel.updateTarget(updated)
                editingTarget = null
            },
            onDelete = if (!target.isPreset) {
                { toDelete ->
                    viewModel.deleteCustomTarget(toDelete)
                    editingTarget = null
                }
            } else null
        )
    }

    pendingCustomImageUri?.let { uri ->
        AddCustomTargetDialog(
            imageUri = uri,
            onDismiss = { pendingCustomImageUri = null },
            onConfirm = { name, fgWeighted ->
                viewModel.addCustomTarget(uri, name, fgWeighted)
                pendingCustomImageUri = null
            }
        )
    }

    if (showAccessibilityDisclosure) {
        AlertDialog(
            onDismissRequest = { showAccessibilityDisclosure = false },
            shape = CutLarge,
            title = { Text("Enable Accessibility Service") },
            text = {
                Text(
                    "Coin Auto Farm uses Android Accessibility Services strictly to tap exact coordinates where your target button images appear on screen, and optionally check screen frames when active. No personal data is collected or transmitted."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showAccessibilityDisclosure = false
                        openAccessibilitySettings()
                    },
                    shape = CutSmall,
                    modifier = Modifier.testTag("confirm_accessibility_settings")
                ) {
                    Text("Open Settings")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAccessibilityDisclosure = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun TopSegmentedNavStrip(
    currentTab: AppTab,
    onSelectTab: (AppTab) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AppTab.entries.forEach { tab ->
            val selected = currentTab == tab
            Surface(
                shape = CutSmall,
                color = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surface
                },
                border = BorderStroke(
                    1.dp,
                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier
                    .weight(1f)
                    .clip(CutSmall)
                    .clickable { onSelectTab(tab) }
                    .testTag("nav_tab_${tab.name.lowercase()}")
            ) {
                Box(
                    modifier = Modifier.padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }
        }
    }
}
