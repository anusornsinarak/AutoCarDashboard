package com.maru.autocardashboard.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.core.content.ContextCompat
import com.maru.autocardashboard.R
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

class SpeedGaugeView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var maxDisplaySpeed: Float = 180f
    private var animatedSpeed: Float = 0f
    private var currentAnimator: ValueAnimator? = null

    private val arcRect = RectF()
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        color = ContextCompat.getColor(context, R.color.car_surface_elevated)
    }

    private val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        color = ContextCompat.getColor(context, R.color.car_accent_cyan)
    }

    private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        color = ContextCompat.getColor(context, R.color.car_border)
    }

    private val startAngle = 140f
    private val sweepAngle = 260f

    fun setSpeed(speedValue: Float, isMph: Boolean) {
        val targetMax = if (isMph) 120f else 180f
        maxDisplaySpeed = targetMax
        val clamped = speedValue.coerceIn(0f, targetMax)

        // Dynamic color based on km/h equivalent threshold
        val kmhEquivalent = if (isMph) speedValue * 1.60934f else speedValue
        val colorRes = when {
            kmhEquivalent >= 120f -> R.color.car_accent_red
            kmhEquivalent >= 85f -> R.color.car_accent_amber
            else -> R.color.car_accent_cyan
        }
        progressPaint.color = ContextCompat.getColor(context, colorRes)

        currentAnimator?.cancel()
        currentAnimator = ValueAnimator.ofFloat(animatedSpeed, clamped).apply {
            duration = 280L
            interpolator = DecelerateInterpolator()
            addUpdateListener { animator ->
                animatedSpeed = animator.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val size = min(width, height).toFloat()
        val strokeWidth = size * 0.075f
        val padding = strokeWidth * 1.1f

        trackPaint.strokeWidth = strokeWidth
        progressPaint.strokeWidth = strokeWidth
        tickPaint.strokeWidth = strokeWidth * 0.2f

        val cx = width / 2f
        val cy = height / 2f
        val radius = (size / 2f) - padding

        arcRect.set(cx - radius, cy - radius, cx + radius, cy + radius)

        // Draw subtle outer tick marks
        val tickCount = 18
        val innerTick = radius - strokeWidth * 0.9f
        val outerTick = radius - strokeWidth * 0.55f
        for (i in 0..tickCount) {
            val angleDeg = startAngle + (sweepAngle * i / tickCount)
            val rad = Math.toRadians(angleDeg.toDouble())
            val sx = (cx + cos(rad) * innerTick).toFloat()
            val sy = (cy + sin(rad) * innerTick).toFloat()
            val ex = (cx + cos(rad) * outerTick).toFloat()
            val ey = (cy + sin(rad) * outerTick).toFloat()
            canvas.drawLine(sx, sy, ex, ey, tickPaint)
        }

        // Background track arc
        canvas.drawArc(arcRect, startAngle, sweepAngle, false, trackPaint)

        // Active speed arc
        val progressSweep = (animatedSpeed / maxDisplaySpeed).coerceIn(0f, 1f) * sweepAngle
        if (progressSweep > 0.5f) {
            canvas.drawArc(arcRect, startAngle, progressSweep, false, progressPaint)
        }
    }

    override fun onDetachedFromWindow() {
        currentAnimator?.cancel()
        super.onDetachedFromWindow()
    }
}
