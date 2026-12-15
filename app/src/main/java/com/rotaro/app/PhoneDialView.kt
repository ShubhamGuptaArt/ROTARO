package com.rotaro.app

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

class PhoneDialView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : View(context, attrs, defStyleAttr) {

    private val density = context.resources.displayMetrics.density
    private val accentColor = context.getColor(R.color.accent_vermilion)
    private val textPrimary = context.getColor(R.color.text_primary)
    private val textMuted = context.getColor(R.color.text_muted)
    private val surfaceCard = context.getColor(R.color.surface_card)
    private val surfaceStroke = context.getColor(R.color.surface_stroke)

    private var currentMode: RotationMode = RotationMode.SYSTEM
    private var animatedAngle: Float = 0f
    private var autoOscillation: Float = 0f
    private var rotateAnimator: ValueAnimator? = null
    private var autoAnimator: ValueAnimator? = null

    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.4f * density
        color = surfaceStroke
    }

    private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.6f * density
        strokeCap = Paint.Cap.ROUND
        color = accentColor
    }

    private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 10.5f * density
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }

    private val phoneFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = surfaceCard
    }

    private val phoneScreenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0xFF0E0E13.toInt()
    }

    private val phoneStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.0f * density
        color = textPrimary
    }

    private val detailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = accentColor
    }

    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0xFF6B6B78.toInt()
    }

    private val centerAnglePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 16f * density
        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        color = textPrimary
    }

    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0x1CFF4726
    }

    private val arcBounds = RectF()
    private val phoneRect = RectF()
    private val screenRect = RectF()
    private val barRect = RectF()
    private val arrowPath = Path()

    fun setMode(mode: RotationMode, animate: Boolean = true) {
        val changed = mode != currentMode
        currentMode = mode

        val targetAngle = mode.dialDegrees
        if (!animate) {
            rotateAnimator?.cancel()
            animatedAngle = targetAngle
        } else if (changed || animatedAngle != targetAngle) {
            rotateAnimator?.cancel()
            val start = animatedAngle
            val delta = shortestAngleDelta(start, targetAngle)
            rotateAnimator = ValueAnimator.ofFloat(start, start + delta).apply {
                duration = 380L
                interpolator = DecelerateInterpolator(2.1f)
                addUpdateListener { anim ->
                    animatedAngle = anim.animatedValue as Float
                    invalidate()
                }
                start()
            }
        }

        if (mode.isAutoSensor) {
            startAutoOscillation()
        } else {
            stopAutoOscillation()
        }
        invalidate()
    }

    private fun shortestAngleDelta(from: Float, to: Float): Float {
        var diff = (to - from) % 360f
        if (diff > 180f) diff -= 360f
        if (diff < -180f) diff += 360f
        return diff
    }

    private fun startAutoOscillation() {
        if (autoAnimator?.isRunning == true) return
        autoAnimator = ValueAnimator.ofFloat(0f, 360f).apply {
            duration = 3600L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener { anim ->
                val rad = Math.toRadians((anim.animatedValue as Float).toDouble())
                autoOscillation = (sin(rad) * 14.0).toFloat()
                invalidate()
            }
            start()
        }
    }

    private fun stopAutoOscillation() {
        autoAnimator?.cancel()
        autoAnimator = null
        autoOscillation = 0f
    }

    override fun onDetachedFromWindow() {
        rotateAnimator?.cancel()
        stopAutoOscillation()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val maxR = min(width, height) / 2f - 4f * density
        if (maxR <= 24f) return

        val outerRingR = maxR - 26f * density
        val tickInnerR = outerRingR - 5.5f * density
        val tickMajorInnerR = outerRingR - 9.5f * density
        val labelRY = outerRingR + 14.5f * density
        val labelRX = outerRingR + 18.5f * density

        // Subtle warm glow behind phone when active
        if (currentMode.isForced) {
            canvas.drawCircle(cx, cy, outerRingR * 0.72f, glowPaint)
        }

        // Base dial ring
        canvas.drawCircle(cx, cy, outerRingR, ringPaint)

        // Precision degree ticks (every 10°)
        for (deg in 0 until 360 step 10) {
            val isCardinal = deg % 90 == 0
            val isMid = deg % 30 == 0
            val rad = Math.toRadians((deg - 90).toDouble())
            val startR = when {
                isCardinal -> tickMajorInnerR
                isMid -> tickInnerR - 1.5f * density
                else -> tickInnerR
            }
            tickPaint.strokeWidth = if (isCardinal) 2.2f * density else 1.0f * density
            tickPaint.color = when {
                isCardinal && isCardinalHighlighted(deg) -> accentColor
                isCardinal -> textPrimary
                isMid -> 0xFF474753.toInt()
                else -> 0xFF2B2B34.toInt()
            }
            val x1 = cx + (startR * cos(rad)).toFloat()
            val y1 = cy + (startR * sin(rad)).toFloat()
            val x2 = cx + (outerRingR * cos(rad)).toFloat()
            val y2 = cy + (outerRingR * sin(rad)).toFloat()
            canvas.drawLine(x1, y1, x2, y2, tickPaint)
        }

        // Cardinal degree labels aligned with physical top-edge direction
        val cardinals = listOf(
            "0°" to Pair(0f, -1f),
            "90°" to Pair(-1f, 0f),
            "180°" to Pair(0f, 1f),
            "270°" to Pair(1f, 0f),
        )
        val fm = labelPaint.fontMetrics
        val labelOffsetY = -(fm.ascent + fm.descent) / 2f
        for ((text, vec) in cardinals) {
            val active = when (text) {
                "0°" -> currentMode == RotationMode.PORTRAIT ||
                    currentMode == RotationMode.FULL_SENSOR ||
                    currentMode == RotationMode.SENSOR_PORTRAIT
                "90°" -> currentMode == RotationMode.LANDSCAPE ||
                    currentMode == RotationMode.FULL_SENSOR ||
                    currentMode == RotationMode.SENSOR_LANDSCAPE
                "180°" -> currentMode == RotationMode.REVERSE_PORTRAIT ||
                    currentMode == RotationMode.FULL_SENSOR ||
                    currentMode == RotationMode.SENSOR_PORTRAIT
                "270°" -> currentMode == RotationMode.REVERSE_LANDSCAPE ||
                    currentMode == RotationMode.FULL_SENSOR ||
                    currentMode == RotationMode.SENSOR_LANDSCAPE
                else -> false
            }
            labelPaint.color = if (active) accentColor else textMuted
            val lx = cx + vec.first * labelRX
            val ly = cy + vec.second * labelRY + labelOffsetY
            canvas.drawText(text, lx, ly, labelPaint)
        }

        // Active sweep arc for auto modes or angle arc for forced fixed modes
        arcBounds.set(cx - outerRingR, cy - outerRingR, cx + outerRingR, cy + outerRingR)
        when (currentMode) {
            RotationMode.FULL_SENSOR -> {
                arcPaint.color = accentColor
                canvas.drawArc(arcBounds, -90f + autoOscillation, 360f, false, arcPaint)
            }
            RotationMode.SENSOR_PORTRAIT -> {
                arcPaint.color = accentColor
                canvas.drawArc(arcBounds, -118f, 56f, false, arcPaint)
                canvas.drawArc(arcBounds, 62f, 56f, false, arcPaint)
            }
            RotationMode.SENSOR_LANDSCAPE -> {
                arcPaint.color = accentColor
                canvas.drawArc(arcBounds, 152f, 56f, false, arcPaint)
                canvas.drawArc(arcBounds, -28f, 56f, false, arcPaint)
            }
            RotationMode.PORTRAIT,
            RotationMode.LANDSCAPE,
            RotationMode.REVERSE_PORTRAIT,
            RotationMode.REVERSE_LANDSCAPE -> {
                arcPaint.color = accentColor
                val startAngle = animatedAngle - 90f - 28f
                canvas.drawArc(arcBounds, startAngle, 56f, false, arcPaint)
            }
            RotationMode.SYSTEM -> {
                // Keep clean minimal ring when inactive
            }
        }

        // Rotating phone silhouette
        val phoneW = outerRingR * 0.60f
        val phoneH = outerRingR * 1.12f
        val corner = 12f * density
        val inset = 4.5f * density
        val drawAngle = animatedAngle + if (currentMode.isAutoSensor) autoOscillation else 0f

        canvas.save()
        canvas.rotate(drawAngle, cx, cy)

        phoneRect.set(cx - phoneW / 2f, cy - phoneH / 2f, cx + phoneW / 2f, cy + phoneH / 2f)
        screenRect.set(
            phoneRect.left + inset,
            phoneRect.top + inset,
            phoneRect.right - inset,
            phoneRect.bottom - inset
        )

        phoneStrokePaint.color = if (currentMode.isForced) textPrimary else 0xFF7D7D89.toInt()
        canvas.drawRoundRect(phoneRect, corner, corner, phoneFillPaint)
        canvas.drawRoundRect(screenRect, corner - 3f * density, corner - 3f * density, phoneScreenPaint)
        canvas.drawRoundRect(phoneRect, corner, corner, phoneStrokePaint)

        // Camera punch-hole at physical top edge (shows upside-down flip unmistakably!)
        detailPaint.color = if (currentMode.isForced) accentColor else 0xFF7D7D89.toInt()
        canvas.drawCircle(cx, screenRect.top + 8.5f * density, 3.6f * density, detailPaint)

        // Small directional triangle pointing to the physical top edge
        val tipY = phoneRect.top - 9.5f * density
        arrowPath.reset()
        arrowPath.moveTo(cx, tipY)
        arrowPath.lineTo(cx - 4.5f * density, tipY + 6.5f * density)
        arrowPath.lineTo(cx + 4.5f * density, tipY + 6.5f * density)
        arrowPath.close()
        if (currentMode.isForced) {
            canvas.drawPath(arrowPath, detailPaint)
        }

        // Bottom home gesture pill
        val barW = phoneW * 0.36f
        val barH = 2.4f * density
        barRect.set(
            cx - barW / 2f,
            screenRect.bottom - 7.5f * density,
            cx + barW / 2f,
            screenRect.bottom - 7.5f * density + barH
        )
        canvas.drawRoundRect(barRect, barH, barH, barPaint)

        canvas.restore()

        // Upright angle badge in the middle of the phone
        val badgeText = when (currentMode) {
            RotationMode.SYSTEM -> "OFF"
            RotationMode.FULL_SENSOR -> "AUTO"
            RotationMode.SENSOR_PORTRAIT -> "0/180"
            RotationMode.SENSOR_LANDSCAPE -> "90/270"
            else -> currentMode.angleLabel
        }
        centerAnglePaint.color = if (currentMode.isForced) textPrimary else textMuted
        centerAnglePaint.textSize = if (badgeText.length > 4) 11.5f * density else 15.5f * density
        val cfm = centerAnglePaint.fontMetrics
        val cyText = cy - (cfm.ascent + cfm.descent) / 2f
        canvas.drawText(badgeText, cx, cyText, centerAnglePaint)
    }

    private fun isCardinalHighlighted(deg: Int): Boolean = when (deg) {
        0 -> currentMode == RotationMode.PORTRAIT ||
            currentMode == RotationMode.FULL_SENSOR ||
            currentMode == RotationMode.SENSOR_PORTRAIT
        270 -> currentMode == RotationMode.LANDSCAPE ||
            currentMode == RotationMode.FULL_SENSOR ||
            currentMode == RotationMode.SENSOR_LANDSCAPE
        180 -> currentMode == RotationMode.REVERSE_PORTRAIT ||
            currentMode == RotationMode.FULL_SENSOR ||
            currentMode == RotationMode.SENSOR_PORTRAIT
        90 -> currentMode == RotationMode.REVERSE_LANDSCAPE ||
            currentMode == RotationMode.FULL_SENSOR ||
            currentMode == RotationMode.SENSOR_LANDSCAPE
        else -> false
    }
}
