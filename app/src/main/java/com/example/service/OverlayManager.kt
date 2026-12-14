package com.example.service

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import com.example.MainActivity
import com.example.R
import com.example.vision.ScreenRect
import kotlin.math.abs

class OverlayManager(
    private val context: Context,
    private val coordinator: AutomationCoordinator
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private var controllerView: View? = null
    private var controllerParams: WindowManager.LayoutParams? = null
    private var statusDotView: View? = null
    private var playPauseBtn: ImageButton? = null
    private var statusTextView: TextView? = null

    private var pulseView: TapPulseView? = null

    private fun overlayWindowType(): Int {
        return when {
            Settings.canDrawOverlays(context) -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                } else {
                    @Suppress("DEPRECATION")
                    WindowManager.LayoutParams.TYPE_PHONE
                }
            }
            AutoTapAccessibilityService.isConnected() -> {
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
            }
            else -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                } else {
                    @Suppress("DEPRECATION")
                    WindowManager.LayoutParams.TYPE_PHONE
                }
            }
        }
    }

    private fun canShowOverlay(): Boolean {
        return Settings.canDrawOverlays(context) || AutoTapAccessibilityService.isConnected()
    }

    @SuppressLint("ClickableViewAccessibility")
    fun showController(): Boolean {
        if (!canShowOverlay()) return false
        if (controllerView != null) return true

        val density = context.resources.displayMetrics.density
        fun dp(value: Int): Int = (value * density).toInt()

        // Vertical compact dock on the right edge with gold & warm charcoal styling
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(7), dp(10), dp(7), dp(8))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(10).toFloat()
                setColor(Color.parseColor("#EB1C1915"))
                setStroke(dp(1), Color.parseColor("#99F5B700"))
            }
            elevation = dp(10).toFloat()
        }

        val dot = View(context).apply {
            layoutParams = LinearLayout.LayoutParams(dp(10), dp(10)).apply {
                bottomMargin = dp(4)
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#F5B700"))
            }
        }
        statusDotView = dot

        val label = TextView(context).apply {
            text = "IDLE"
            setTextColor(Color.parseColor("#FAF5E8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            setPadding(0, 0, 0, dp(6))
            maxLines = 1
        }
        statusTextView = label

        val playBtn = ImageButton(context).apply {
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply {
                bottomMargin = dp(6)
            }
            setImageResource(android.R.drawable.ic_media_play)
            setColorFilter(Color.parseColor("#12100E"))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(8).toFloat()
                setColor(Color.parseColor("#F5B700"))
            }
            contentDescription = "Start or pause Coin Auto Farm"
            setOnClickListener {
                coordinator.toggleScanningFromOverlay()
            }
        }
        playPauseBtn = playBtn

        val openAppBtn = ImageButton(context).apply {
            layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply {
                bottomMargin = dp(2)
            }
            setImageResource(R.drawable.ic_launcher_foreground)
            setBackgroundColor(Color.TRANSPARENT)
            contentDescription = "Open Coin Auto Farm"
            setOnClickListener {
                val intent = Intent(context, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
                context.startActivity(intent)
            }
        }

        val closeBtn = ImageButton(context).apply {
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
            setImageResource(android.R.drawable.ic_menu_close_clear_cancel)
            setColorFilter(Color.parseColor("#B5AA96"))
            setBackgroundColor(Color.TRANSPARENT)
            contentDescription = "Hide floating dock"
            setOnClickListener {
                coordinator.hideFloatingOverlay()
            }
        }

        root.addView(dot)
        root.addView(label)
        root.addView(playBtn)
        root.addView(openAppBtn)
        root.addView(closeBtn)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = dp(10)
            y = dp(240)
        }

        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var isDragging = false

        val dragListener = View.OnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    isDragging = false
                    false
                }
                MotionEvent.ACTION_MOVE -> {
                    // Since gravity is TOP|END, moving finger left increases x offset from right edge
                    val dx = (initialTouchX - event.rawX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()
                    if (abs(dx) > 8 || abs(dy) > 8) {
                        isDragging = true
                        params.x = (initialX + dx).coerceAtLeast(0)
                        params.y = (initialY + dy).coerceAtLeast(0)
                        runCatching { windowManager.updateViewLayout(root, params) }
                    }
                    isDragging
                }
                MotionEvent.ACTION_UP -> isDragging
                else -> false
            }
        }
        root.setOnTouchListener(dragListener)
        label.setOnTouchListener(dragListener)

        return try {
            windowManager.addView(root, params)
            controllerView = root
            controllerParams = params
            true
        } catch (_: Exception) {
            controllerView = null
            controllerParams = null
            false
        }
    }

    fun hideController() {
        mainHandler.post {
            controllerView?.let { view ->
                runCatching { windowManager.removeView(view) }
            }
            controllerView = null
            controllerParams = null
            statusDotView = null
            playPauseBtn = null
            statusTextView = null
        }
    }

    fun updateOverlayState(state: AutomationRuntimeState) {
        mainHandler.post {
            val dotBg = statusDotView?.background as? GradientDrawable
            val btnBg = playPauseBtn?.background as? GradientDrawable
            if (state.isScanning) {
                dotBg?.setColor(Color.parseColor("#22C55E"))
                btnBg?.setColor(Color.parseColor("#22C55E"))
                playPauseBtn?.setImageResource(android.R.drawable.ic_media_pause)
                statusTextView?.text = if (state.sessionTapCount > 0) {
                    "ON•${state.sessionTapCount}"
                } else {
                    "FARM"
                }
            } else {
                dotBg?.setColor(Color.parseColor("#F5B700"))
                btnBg?.setColor(Color.parseColor("#F5B700"))
                playPauseBtn?.setImageResource(android.R.drawable.ic_media_play)
                statusTextView?.text = if (state.sessionTapCount > 0) {
                    "OFF•${state.sessionTapCount}"
                } else {
                    "IDLE"
                }
            }
        }
    }

    fun getExclusionRects(): List<ScreenRect> {
        val view = controllerView ?: return emptyList()
        val params = controllerParams ?: return emptyList()
        if (view.width == 0 || view.height == 0) return emptyList()
        val screenWidth = context.resources.displayMetrics.widthPixels
        val pad = 16
        // Since gravity is TOP|END, left edge is screenWidth - params.x - view.width
        val left = (screenWidth - params.x - view.width - pad).coerceAtLeast(0)
        val right = (screenWidth - params.x + pad).coerceAtMost(screenWidth)
        return listOf(
            ScreenRect(
                left = left,
                top = (params.y - pad).coerceAtLeast(0),
                right = right,
                bottom = params.y + view.height + pad
            )
        )
    }

    fun showTapPulse(tapX: Int, tapY: Int, label: String) {
        if (!canShowOverlay()) return
        mainHandler.post {
            pulseView?.let { old ->
                runCatching { windowManager.removeView(old) }
            }
            val sizePx = (96 * context.resources.displayMetrics.density).toInt()
            val pv = TapPulseView(context, label)
            val params = WindowManager.LayoutParams(
                sizePx,
                sizePx,
                overlayWindowType(),
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = (tapX - sizePx / 2).coerceAtLeast(0)
                y = (tapY - sizePx / 2).coerceAtLeast(0)
            }
            runCatching {
                windowManager.addView(pv, params)
                pulseView = pv
                pv.startPulse {
                    runCatching { windowManager.removeView(pv) }
                    if (pulseView === pv) pulseView = null
                }
            }
        }
    }

    private class TapPulseView(context: Context, private val label: String) : View(context) {
        private var progress = 0f

        private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 6f
            color = Color.parseColor("#22C55E")
        }

        private val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.parseColor("#F5B700")
        }

        private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 26f
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
            setShadowLayer(4f, 0f, 1f, Color.BLACK)
        }

        fun startPulse(onEnd: () -> Unit) {
            ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 650L
                interpolator = DecelerateInterpolator()
                addUpdateListener { anim ->
                    progress = anim.animatedValue as Float
                    invalidate()
                }
                addListener(object : android.animation.AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: android.animation.Animator) {
                        onEnd()
                    }
                })
                start()
            }
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cx = width / 2f
            val cy = height / 2f
            val maxR = (width.coerceAtMost(height) / 2f) - 10f
            val alpha = ((1f - progress) * 255).toInt().coerceIn(0, 255)

            ringPaint.alpha = alpha
            corePaint.alpha = alpha
            textPaint.alpha = alpha

            canvas.drawCircle(cx, cy, 8f + maxR * progress, ringPaint)
            canvas.drawCircle(cx, cy, 9f * (1f - progress * 0.4f), corePaint)
            canvas.drawText(label, cx, cy - 22f, textPaint)
        }
    }
}
