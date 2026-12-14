package com.example.service

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.util.Log
import com.example.data.AutomationSettings
import com.example.data.SettingsRepository
import com.example.data.TargetEntity
import com.example.data.TargetRepository
import com.example.vision.BitmapUtils
import com.example.vision.MatchResult
import com.example.vision.PixelBuffer
import com.example.vision.PreparedTemplate
import com.example.vision.ScreenRect
import com.example.vision.TemplateSpec
import com.example.vision.VisualTemplateMatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

enum class VisionMode {
    IDLE,
    MEDIA_PROJECTION,
    ACCESSIBILITY_VISION
}

data class AutomationRuntimeState(
    val isAccessibilityConnected: Boolean = false,
    val isOverlayPermissionGranted: Boolean = false,
    val isOverlayVisible: Boolean = false,
    val isProjectionActive: Boolean = false,
    val isScanning: Boolean = false,
    val visionMode: VisionMode = VisionMode.IDLE,
    val activeTargetCount: Int = 0,
    val sessionTapCount: Int = 0,
    val lastMatchedName: String? = null,
    val lastMatchConfidence: Float? = null,
    val lastTapX: Int? = null,
    val lastTapY: Int? = null,
    val lastScanDurationMs: Long = 0L,
    val statusMessage: String = "Ready to configure"
)

class AutomationCoordinator(
    private val context: Context,
    private val targetRepository: TargetRepository,
    private val settingsRepository: SettingsRepository,
    private val scope: CoroutineScope
) {
    private val matcher = VisualTemplateMatcher()
    private val matchMutex = Mutex()

    private val _runtimeState = MutableStateFlow(AutomationRuntimeState())
    val runtimeState: StateFlow<AutomationRuntimeState> = _runtimeState.asStateFlow()

    val overlayManager: OverlayManager by lazy { OverlayManager(context, this) }

    @Volatile
    private var preparedTemplates: List<PreparedTemplate> = emptyList()

    @Volatile
    private var cachedTargets: List<TargetEntity> = emptyList()

    @Volatile
    private var currentSettings: AutomationSettings = AutomationSettings()

    @Volatile
    private var lastGlobalTapTime = 0L

    private val perTargetLastTap = HashMap<String, Long>()

    init {
        scope.launch {
            combine(
                targetRepository.allTargets,
                settingsRepository.settingsFlow
            ) { targets, settings ->
                targets to settings
            }.collect { (targets, settings) ->
                currentSettings = settings
                val enabled = targets.filter { it.isEnabled }
                cachedTargets = enabled
                val compiled = withContext(Dispatchers.Default) {
                    compileTemplates(enabled, settings.multiScaleMatching)
                }
                preparedTemplates = compiled
                _runtimeState.update { it.copy(activeTargetCount = enabled.size) }
                overlayManager.updateOverlayState(_runtimeState.value)
            }
        }
    }

    private fun compileTemplates(
        targets: List<TargetEntity>,
        multiScale: Boolean
    ): List<PreparedTemplate> {
        return targets.mapNotNull { entity ->
            val bmp = targetRepository.loadTargetBitmap(entity) ?: return@mapNotNull null
            val buffer = BitmapUtils.bitmapToPixelBuffer(bmp)
            bmp.recycle()
            val spec = TemplateSpec(
                id = entity.id,
                name = entity.name,
                buffer = buffer,
                threshold = entity.confidenceThreshold,
                tapAnchorX = entity.tapAnchorX,
                tapAnchorY = entity.tapAnchorY,
                cropLeft = entity.matchCropLeft,
                cropTop = entity.matchCropTop,
                cropRight = entity.matchCropRight,
                cropBottom = entity.matchCropBottom,
                foregroundWeighted = entity.foregroundWeighted,
                priority = entity.priority
            )
            matcher.prepareTemplate(spec, multiScale)
        }
    }

    fun getCurrentSettings(): AutomationSettings = currentSettings

    fun refreshSystemStates() {
        val overlayGranted = Settings.canDrawOverlays(context)
        val a11yConnected = AutoTapAccessibilityService.isConnected()
        _runtimeState.update { state ->
            val mode = when {
                state.isScanning && state.isProjectionActive -> VisionMode.MEDIA_PROJECTION
                state.isScanning && a11yConnected && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R ->
                    VisionMode.ACCESSIBILITY_VISION
                else -> VisionMode.IDLE
            }
            val msg = when {
                !a11yConnected -> "Enable Accessibility Service to allow tapping"
                !overlayGranted -> "Grant Display Over Apps for floating controls"
                state.isScanning -> "Scanning ${state.activeTargetCount} visual targets"
                else -> "Ready — tap Start or open overlay"
            }
            state.copy(
                isAccessibilityConnected = a11yConnected,
                isOverlayPermissionGranted = overlayGranted,
                visionMode = mode,
                statusMessage = msg
            )
        }
        overlayManager.updateOverlayState(_runtimeState.value)
    }

    fun onAccessibilityConnectedChanged(connected: Boolean) {
        _runtimeState.update { state ->
            val scanning = if (!connected) false else state.isScanning
            state.copy(
                isAccessibilityConnected = connected,
                isScanning = scanning,
                visionMode = if (!connected) VisionMode.IDLE else state.visionMode,
                statusMessage = if (connected) "Accessibility Service active" else "Accessibility Service disconnected"
            )
        }
        refreshSystemStates()
    }

    fun onProjectionStateChanged(active: Boolean) {
        _runtimeState.update { state ->
            state.copy(
                isProjectionActive = active,
                isScanning = if (active) true else state.isScanning &&
                    (state.isAccessibilityConnected && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R),
                visionMode = if (active) VisionMode.MEDIA_PROJECTION else VisionMode.IDLE,
                statusMessage = if (active) "Live screen vision active" else "Screen capture stopped"
            )
        }
        overlayManager.updateOverlayState(_runtimeState.value)
    }

    fun showFloatingOverlay(): Boolean {
        refreshSystemStates()
        val shown = overlayManager.showController()
        _runtimeState.update { it.copy(isOverlayVisible = shown) }
        overlayManager.updateOverlayState(_runtimeState.value)
        return shown
    }

    fun hideFloatingOverlay() {
        overlayManager.hideController()
        _runtimeState.update { it.copy(isOverlayVisible = false) }
    }

    fun toggleScanningFromOverlay() {
        val state = _runtimeState.value
        if (state.isScanning) {
            stopScanning()
        } else {
            startScanningWithBestAvailableVision()
        }
    }

    fun startScanningWithBestAvailableVision() {
        refreshSystemStates()
        val state = _runtimeState.value
        if (!state.isAccessibilityConnected) {
            _runtimeState.update {
                it.copy(statusMessage = "Enable Accessibility Service first")
            }
            overlayManager.updateOverlayState(_runtimeState.value)
            return
        }

        if (state.isProjectionActive) {
            _runtimeState.update {
                it.copy(
                    isScanning = true,
                    visionMode = VisionMode.MEDIA_PROJECTION,
                    statusMessage = "Scanning via MediaProjection"
                )
            }
            overlayManager.updateOverlayState(_runtimeState.value)
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            _runtimeState.update {
                it.copy(
                    isScanning = true,
                    visionMode = VisionMode.ACCESSIBILITY_VISION,
                    statusMessage = "Scanning via Accessibility Vision"
                )
            }
            overlayManager.updateOverlayState(_runtimeState.value)
            AutoTapAccessibilityService.instance?.startAccessibilityVisionLoop()
        } else {
            // Request MediaProjection via transparent activity
            val intent = Intent(context, ProjectionPermissionActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun stopScanning() {
        AutoTapAccessibilityService.instance?.stopAccessibilityVisionLoop()
        if (_runtimeState.value.isProjectionActive) {
            val stopIntent = Intent(context, ScreenCaptureService::class.java).apply {
                action = ScreenCaptureService.ACTION_STOP
            }
            context.startService(stopIntent)
        }
        _runtimeState.update {
            it.copy(
                isScanning = false,
                visionMode = VisionMode.IDLE,
                statusMessage = "Paused"
            )
        }
        overlayManager.updateOverlayState(_runtimeState.value)
    }

    suspend fun processScreenFrame(frame: PixelBuffer) {
        if (!_runtimeState.value.isScanning) return
        val templates = preparedTemplates
        if (templates.isEmpty()) return

        val now = System.currentTimeMillis()
        if (now - lastGlobalTapTime < currentSettings.globalCooldownMs) return

        matchMutex.withLock {
            if (!_runtimeState.value.isScanning) return
            val startTime = System.currentTimeMillis()
            val exclusions: List<ScreenRect> = overlayManager.getExclusionRects()

            val eligibleTemplates = templates.filter { tpl ->
                val targetEntity = cachedTargets.find { it.id == tpl.spec.id }
                val targetCooldown = targetEntity?.cooldownMs ?: 2500L
                val lastTap = perTargetLastTap[tpl.spec.id] ?: 0L
                (now - lastTap) >= targetCooldown
            }

            val match: MatchResult? = if (eligibleTemplates.isNotEmpty()) {
                withContext(Dispatchers.Default) {
                    matcher.findBestMatch(frame, eligibleTemplates, exclusions)
                }
            } else null

            val elapsed = System.currentTimeMillis() - startTime
            _runtimeState.update { it.copy(lastScanDurationMs = elapsed) }

            if (match != null) {
                executeTap(
                    targetId = match.targetId,
                    targetName = match.targetName,
                    confidence = match.confidence,
                    tapX = match.tapX,
                    tapY = match.tapY,
                    method = if (currentSettings.multiScaleMatching) "VISUAL_MULTI" else "VISUAL"
                )
            } else if (currentSettings.hybridAccessibilityAssist) {
                tryHybridAccessibilityMatch(now)
            }
        }
    }

    private suspend fun tryHybridAccessibilityMatch(now: Long) {
        val service = AutoTapAccessibilityService.instance ?: return
        val eligible = cachedTargets.filter { target ->
            !target.accessibilityLabelHint.isNullOrBlank() &&
                (now - (perTargetLastTap[target.id] ?: 0L)) >= target.cooldownMs
        }
        val nodeHit = service.findMatchingNodeTapPoint(eligible) ?: return
        executeTap(
            targetId = nodeHit.first.id,
            targetName = nodeHit.first.name,
            confidence = 0.85f,
            tapX = nodeHit.second,
            tapY = nodeHit.third,
            method = "NODE_HYBRID"
        )
    }

    private suspend fun executeTap(
        targetId: String,
        targetName: String,
        confidence: Float,
        tapX: Int,
        tapY: Int,
        method: String
    ) {
        val service = AutoTapAccessibilityService.instance ?: return
        val now = System.currentTimeMillis()
        lastGlobalTapTime = now
        perTargetLastTap[targetId] = now

        withContext(Dispatchers.Main) {
            if (currentSettings.showTapPulse) {
                overlayManager.showTapPulse(tapX, tapY, targetName)
            }
            service.performTap(tapX, tapY)
        }

        targetRepository.recordTap(
            targetId = targetId,
            targetName = targetName,
            confidence = confidence,
            tapX = tapX,
            tapY = tapY,
            matchMethod = method
        )

        val shouldPause = currentSettings.autoPauseOnTap
        _runtimeState.update { state ->
            state.copy(
                sessionTapCount = state.sessionTapCount + 1,
                lastMatchedName = targetName,
                lastMatchConfidence = confidence,
                lastTapX = tapX,
                lastTapY = tapY,
                isScanning = if (shouldPause) false else state.isScanning,
                statusMessage = "Tapped $targetName (${(confidence * 100).toInt()}%)"
            )
        }
        overlayManager.updateOverlayState(_runtimeState.value)
        if (shouldPause) {
            stopScanning()
        }
        Log.d("TapSight", "Tapped $targetName at ($tapX,$tapY) conf=$confidence via $method")
    }
}
