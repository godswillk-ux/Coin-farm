package com.example.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.util.Log
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.TapSightApplication
import com.example.data.TargetEntity
import com.example.vision.BitmapUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

class AutoTapAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var visionLoopJob: Job? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        val app = application as? TapSightApplication
        app?.coordinator?.onAccessibilityConnectedChanged(true)
        Log.d("TapSight", "AutoTapAccessibilityService connected")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Frame-driven visual matching + on-demand node fallback handles UI changes cleanly.
    }

    override fun onInterrupt() {
        stopAccessibilityVisionLoop()
    }

    override fun onUnbind(intent: Intent?): Boolean {
        stopAccessibilityVisionLoop()
        instance = null
        val app = application as? TapSightApplication
        app?.coordinator?.onAccessibilityConnectedChanged(false)
        app?.coordinator?.hideFloatingOverlay()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        stopAccessibilityVisionLoop()
        serviceScope.cancel()
        if (instance === this) instance = null
        super.onDestroy()
    }

    fun performTap(x: Int, y: Int, durationMs: Long = 65L) {
        val path = Path().apply {
            moveTo(x.toFloat(), y.toFloat())
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        dispatchGesture(gesture, object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) {
                super.onCompleted(gestureDescription)
            }

            override fun onCancelled(gestureDescription: GestureDescription?) {
                Log.w("TapSight", "Gesture cancelled at ($x, $y)")
            }
        }, null)
    }

    fun startAccessibilityVisionLoop() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        if (visionLoopJob?.isActive == true) return

        val app = application as? TapSightApplication ?: return
        val coordinator = app.coordinator

        visionLoopJob = serviceScope.launch {
            while (isActive && coordinator.runtimeState.value.isScanning &&
                !coordinator.runtimeState.value.isProjectionActive
            ) {
                val interval = coordinator.getCurrentSettings().scanIntervalMs.coerceAtLeast(1050L)
                val bitmap = captureViaAccessibility()
                if (bitmap != null) {
                    val frame = BitmapUtils.bitmapToPixelBuffer(bitmap)
                    bitmap.recycle()
                    coordinator.processScreenFrame(frame)
                }
                delay(interval)
            }
        }
    }

    fun stopAccessibilityVisionLoop() {
        visionLoopJob?.cancel()
        visionLoopJob = null
    }

    private suspend fun captureViaAccessibility(): Bitmap? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        return suspendCancellableCoroutine { cont ->
            takeScreenshot(
                Display.DEFAULT_DISPLAY,
                mainExecutor,
                object : TakeScreenshotCallback {
                    override fun onSuccess(screenshot: ScreenshotResult) {
                        try {
                            val hwBitmap = Bitmap.wrapHardwareBuffer(
                                screenshot.hardwareBuffer,
                                screenshot.colorSpace
                            )
                            val swBitmap = hwBitmap?.copy(Bitmap.Config.ARGB_8888, false)
                            hwBitmap?.recycle()
                            screenshot.hardwareBuffer.close()
                            if (cont.isActive) cont.resume(swBitmap)
                        } catch (_: Exception) {
                            runCatching { screenshot.hardwareBuffer.close() }
                            if (cont.isActive) cont.resume(null)
                        }
                    }

                    override fun onFailure(errorCode: Int) {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            )
        }
    }

    fun findMatchingNodeTapPoint(targets: List<TargetEntity>): Triple<TargetEntity, Int, Int>? {
        val root = rootInActiveWindow ?: return null
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        val rect = Rect()

        try {
            while (queue.isNotEmpty()) {
                val node = queue.removeFirst()
                val text = node.text?.toString()?.trim().orEmpty()
                val desc = node.contentDescription?.toString()?.trim().orEmpty()

                if (node.isVisibleToUser && (text.isNotEmpty() || desc.isNotEmpty())) {
                    for (target in targets) {
                        val hint = target.accessibilityLabelHint?.trim().orEmpty()
                        if (hint.isNotEmpty() &&
                            (text.equals(hint, ignoreCase = true) ||
                                desc.equals(hint, ignoreCase = true) ||
                                text.contains(hint, ignoreCase = true))
                        ) {
                            node.getBoundsInScreen(rect)
                            if (rect.width() > 8 && rect.height() > 8 && rect.centerX() > 0 && rect.centerY() > 0) {
                                return Triple(target, rect.centerX(), rect.centerY())
                            }
                        }
                    }
                }

                for (i in 0 until node.childCount) {
                    node.getChild(i)?.let { queue.addLast(it) }
                }
            }
        } catch (_: Exception) {
            // Accessibility window hierarchy changed mid-traversal
        }
        return null
    }

    companion object {
        @Volatile
        var instance: AutoTapAccessibilityService? = null
            private set

        fun isConnected(): Boolean = instance != null
    }
}
