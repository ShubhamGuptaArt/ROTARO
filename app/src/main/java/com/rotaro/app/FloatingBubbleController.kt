package com.rotaro.app

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Insets
import android.graphics.PixelFormat
import android.os.Build
import android.os.SystemClock
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowInsets
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.ImageView
import android.widget.TextView
import kotlin.math.abs
import kotlin.math.roundToInt

class FloatingBubbleController(
    private val context: Context,
    private val windowManager: WindowManager,
    private val prefs: RotaroPrefs,
    private val onSelectMode: (RotationMode) -> Unit,
) {
    private var bubbleView: View? = null
    private var bubbleParams: WindowManager.LayoutParams? = null
    private var menuView: View? = null
    private var menuParams: WindowManager.LayoutParams? = null
    private var snapAnimator: ValueAnimator? = null
    private var currentMode: RotationMode = prefs.activeMode
    private var lastMenuChangeMs: Long = 0L

    private val density: Float = context.resources.displayMetrics.density
    private val bubbleSizePx: Int = (46f * density).roundToInt()
    private val edgeMarginPx: Int = (10f * density).roundToInt()
    private val menuGapPx: Int = (8f * density).roundToInt()
    private val touchSlop: Int = ViewConfiguration.get(context).scaledTouchSlop

    fun show(mode: RotationMode) {
        currentMode = mode
        if (!PermissionHelper.canDrawOverlays(context)) {
            hide()
            return
        }
        if (bubbleView == null) {
            createBubbleView()
        }
        updateVisuals(mode)
        if (menuView != null) {
            updateMenuSelection(mode)
        }
    }

    fun updateMode(mode: RotationMode) {
        currentMode = mode
        if (bubbleView != null) {
            updateVisuals(mode)
        }
        if (menuView != null) {
            updateMenuSelection(mode)
        }
    }

    fun onConfigurationChanged() {
        val view = bubbleView ?: return
        val params = bubbleParams ?: return
        collapseMenu()
        val bounds = safeBounds()
        params.x = if (prefs.floatingEdgeRight) {
            bounds.maxX - bubbleSizePx
        } else {
            bounds.minX
        }
        params.y = yFromFraction(bounds, prefs.floatingYFraction)
        try {
            windowManager.updateViewLayout(view, params)
        } catch (_: IllegalArgumentException) {
            // View detached.
        }
    }

    fun hide() {
        snapAnimator?.cancel()
        snapAnimator = null
        collapseMenu()
        bubbleView?.let { view ->
            try {
                windowManager.removeViewImmediate(view)
            } catch (_: IllegalArgumentException) {
                // Already removed.
            }
        }
        bubbleView = null
        bubbleParams = null
    }

    @SuppressLint("InflateParams", "ClickableViewAccessibility")
    private fun createBubbleView() {
        val view = LayoutInflater.from(context).inflate(R.layout.overlay_bubble, null)
        val bounds = safeBounds()
        val startX = if (prefs.floatingEdgeRight) {
            bounds.maxX - bubbleSizePx
        } else {
            bounds.minX
        }
        val startY = yFromFraction(bounds, prefs.floatingYFraction)

        val params = WindowManager.LayoutParams(
            bubbleSizePx,
            bubbleSizePx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = startX
            y = startY
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        var downRawX = 0f
        var downRawY = 0f
        var startParamX = 0
        var startParamY = 0
        var isDragging = false

        view.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    snapAnimator?.cancel()
                    downRawX = event.rawX
                    downRawY = event.rawY
                    startParamX = params.x
                    startParamY = params.y
                    isDragging = false
                    v.animate().scaleX(0.92f).scaleY(0.92f).alpha(1f).setDuration(90).start()
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downRawX
                    val dy = event.rawY - downRawY
                    if (!isDragging && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                        isDragging = true
                        collapseMenu()
                    }
                    if (isDragging) {
                        val b = safeBounds()
                        params.x = (startParamX + dx.roundToInt())
                            .coerceIn(b.minX, (b.maxX - bubbleSizePx).coerceAtLeast(b.minX))
                        params.y = (startParamY + dy.roundToInt())
                            .coerceIn(b.minY, (b.maxY - bubbleSizePx).coerceAtLeast(b.minY))
                        try {
                            windowManager.updateViewLayout(v, params)
                        } catch (_: IllegalArgumentException) {
                            // Ignored.
                        }
                    }
                    true
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.animate().scaleX(1f).scaleY(1f).setDuration(120).start()
                    if (isDragging) {
                        snapToNearestEdge(v, params)
                    } else if (event.actionMasked == MotionEvent.ACTION_UP) {
                        v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        val now = SystemClock.uptimeMillis()
                        if (now - lastMenuChangeMs > 180L) {
                            toggleMenu()
                        }
                    }
                    true
                }

                else -> false
            }
        }

        try {
            windowManager.addView(view, params)
            bubbleView = view
            bubbleParams = params
        } catch (_: Exception) {
            bubbleView = null
            bubbleParams = null
        }
    }

    private fun snapToNearestEdge(view: View, params: WindowManager.LayoutParams) {
        val bounds = safeBounds()
        val centerX = params.x + bubbleSizePx / 2
        val screenMidX = (bounds.minX + bounds.maxX) / 2
        val snapRight = centerX >= screenMidX
        val targetX = if (snapRight) {
            (bounds.maxX - bubbleSizePx).coerceAtLeast(bounds.minX)
        } else {
            bounds.minX
        }
        val usableHeight = (bounds.maxY - bounds.minY - bubbleSizePx).coerceAtLeast(1)
        val fraction = ((params.y - bounds.minY).toFloat() / usableHeight.toFloat()).coerceIn(0.12f, 0.88f)
        prefs.floatingEdgeRight = snapRight
        prefs.floatingYFraction = fraction

        snapAnimator?.cancel()
        val fromX = params.x
        snapAnimator = ValueAnimator.ofInt(fromX, targetX).apply {
            duration = 190L
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                params.x = anim.animatedValue as Int
                try {
                    if (bubbleView != null) {
                        windowManager.updateViewLayout(view, params)
                    }
                } catch (_: IllegalArgumentException) {
                    cancel()
                }
            }
            start()
        }
    }

    private fun updateVisuals(mode: RotationMode) {
        val view = bubbleView ?: return
        val icon = view.findViewById<ImageView>(R.id.bubble_icon)
        val dot = view.findViewById<View>(R.id.bubble_status_dot)
        val label = view.findViewById<TextView>(R.id.bubble_angle_label)

        if (mode.isForced) {
            dot.visibility = View.VISIBLE
            label.visibility = View.VISIBLE
            icon.visibility = View.GONE
            label.text = when (mode) {
                RotationMode.PORTRAIT -> "0°"
                RotationMode.LANDSCAPE -> "90°"
                RotationMode.REVERSE_PORTRAIT -> "180°"
                RotationMode.REVERSE_LANDSCAPE -> "270°"
                else -> "A"
            }
        } else {
            dot.visibility = View.GONE
            label.visibility = View.GONE
            icon.visibility = View.VISIBLE
        }
        view.alpha = if (menuView != null || mode.isForced) 0.96f else 0.78f
    }

    private fun toggleMenu() {
        lastMenuChangeMs = SystemClock.uptimeMillis()
        if (menuView != null) {
            collapseMenu()
        } else {
            expandMenu()
        }
    }

    @SuppressLint("InflateParams", "ClickableViewAccessibility")
    private fun expandMenu() {
        val bParams = bubbleParams ?: return
        if (!PermissionHelper.canDrawOverlays(context)) return

        val view = LayoutInflater.from(context).inflate(R.layout.overlay_menu, null)
        bindMenuItem(view, R.id.menu_portrait, RotationMode.PORTRAIT)
        bindMenuItem(view, R.id.menu_landscape, RotationMode.LANDSCAPE)
        bindMenuItem(view, R.id.menu_upside_down, RotationMode.REVERSE_PORTRAIT)
        bindMenuItem(view, R.id.menu_rev_landscape, RotationMode.REVERSE_LANDSCAPE)
        bindMenuItem(view, R.id.menu_auto, RotationMode.FULL_SENSOR)
        bindMenuItem(view, R.id.menu_off, RotationMode.SYSTEM)

        updateMenuSelectionOn(view, currentMode)

        view.measure(
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        val menuW = view.measuredWidth
        val menuH = view.measuredHeight
        val bounds = safeBounds()

        val posX = if (prefs.floatingEdgeRight) {
            (bParams.x - menuW - menuGapPx).coerceAtLeast(bounds.minX)
        } else {
            (bParams.x + bubbleSizePx + menuGapPx).coerceAtMost((bounds.maxX - menuW).coerceAtLeast(bounds.minX))
        }
        val posY = (bParams.y + bubbleSizePx / 2 - menuH / 2)
            .coerceIn(bounds.minY, (bounds.maxY - menuH).coerceAtLeast(bounds.minY))

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = posX
            y = posY
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        view.setOnTouchListener { _, event ->
            if (event.actionMasked == MotionEvent.ACTION_OUTSIDE) {
                val now = SystemClock.uptimeMillis()
                if (now - lastMenuChangeMs > 180L) {
                    lastMenuChangeMs = now
                    collapseMenu()
                }
                true
            } else {
                false
            }
        }

        view.alpha = 0f
        view.scaleX = 0.92f
        view.scaleY = 0.92f

        try {
            windowManager.addView(view, params)
            menuView = view
            menuParams = params
            bubbleView?.alpha = 1f
            view.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(140L).start()
        } catch (_: Exception) {
            menuView = null
            menuParams = null
        }
    }

    private fun bindMenuItem(root: View, id: Int, mode: RotationMode) {
        root.findViewById<View>(id).setOnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            collapseMenu()
            onSelectMode(mode)
        }
    }

    private fun updateMenuSelection(mode: RotationMode) {
        menuView?.let { updateMenuSelectionOn(it, mode) }
    }

    private fun updateMenuSelectionOn(root: View, mode: RotationMode) {
        val pairs = listOf(
            R.id.menu_portrait to (mode == RotationMode.PORTRAIT),
            R.id.menu_landscape to (mode == RotationMode.LANDSCAPE),
            R.id.menu_upside_down to (mode == RotationMode.REVERSE_PORTRAIT),
            R.id.menu_rev_landscape to (mode == RotationMode.REVERSE_LANDSCAPE),
            R.id.menu_auto to mode.isAutoSensor,
            R.id.menu_off to !mode.isForced,
        )
        for ((id, active) in pairs) {
            val view = root.findViewById<TextView>(id)
            view.setBackgroundResource(
                if (active) R.drawable.bg_mode_pill_active else R.drawable.bg_mode_pill_idle
            )
            view.setTextColor(
                context.getColor(if (active) R.color.ink_on_accent else R.color.text_primary)
            )
        }
    }

    private fun collapseMenu() {
        menuView?.let { view ->
            try {
                windowManager.removeViewImmediate(view)
            } catch (_: IllegalArgumentException) {
                // Already detached.
            }
        }
        menuView = null
        menuParams = null
        bubbleView?.let {
            it.alpha = if (currentMode.isForced) 0.96f else 0.78f
        }
    }

    private fun yFromFraction(bounds: Bounds, fraction: Float): Int {
        val usable = (bounds.maxY - bounds.minY - bubbleSizePx).coerceAtLeast(1)
        return bounds.minY + (usable * fraction).roundToInt()
    }

    private fun safeBounds(): Bounds {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val metrics = windowManager.currentWindowMetrics
            val rect = metrics.bounds
            val insets: Insets = metrics.windowInsets.getInsetsIgnoringVisibility(
                WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
            )
            Bounds(
                minX = insets.left + edgeMarginPx,
                minY = insets.top + edgeMarginPx,
                maxX = rect.width() - insets.right - edgeMarginPx,
                maxY = rect.height() - insets.bottom - edgeMarginPx,
            )
        } else {
            val dm = context.resources.displayMetrics
            val topSafe = (28f * density).roundToInt()
            val bottomSafe = (28f * density).roundToInt()
            Bounds(
                minX = edgeMarginPx,
                minY = topSafe + edgeMarginPx,
                maxX = dm.widthPixels - edgeMarginPx,
                maxY = dm.heightPixels - bottomSafe - edgeMarginPx,
            )
        }
    }

    private data class Bounds(
        val minX: Int,
        val minY: Int,
        val maxX: Int,
        val maxY: Int,
    )
}
