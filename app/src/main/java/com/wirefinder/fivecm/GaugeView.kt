package com.wirefinder.fivecm

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import kotlin.math.cos
import kotlin.math.sin

class GaugeView(context: Context) : View(context) {

    var value = 0f

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bigPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()

    init {
        bgPaint.style = Paint.Style.STROKE
        bgPaint.color = 0xFF2A323C.toInt()
        arcPaint.style = Paint.Style.STROKE
        arcPaint.strokeCap = Paint.Cap.ROUND
        tickPaint.color = 0xFF7C8A99.toInt()
        textPaint.color = 0xFFFFFFFF.toInt()
        textPaint.textAlign = Paint.Align.CENTER
        bigPaint.color = 0xFFFFFFFF.toInt()
        bigPaint.textAlign = Paint.Align.CENTER
        bigPaint.isFakeBoldText = true
    }

    private fun colorFor(v: Float): Int {
        return if (v < 17f) {
            0xFF1E9BD7.toInt()
        } else if (v < 50f) {
            0xFFF2A200.toInt()
        } else {
            0xFFE53935.toInt()
        }
    }

    private fun px(cx: Float, r: Float, deg: Float): Float {
        return cx + r * cos(Math.toRadians(deg.toDouble())).toFloat()
    }

    private fun py(cy: Float, r: Float, deg: Float): Float {
        return cy + r * sin(Math.toRadians(deg.toDouble())).toFloat()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val d = resources.displayMetrics.density
        val w = width.toFloat()
        val h = height.toFloat()
        val cx = w / 2f
        val cy = h / 2f
        val half = if (w < h) w / 2f else h / 2f
        val r = half - 22f * d
        val stroke = 14f * d

        bgPaint.strokeWidth = stroke
        arcPaint.strokeWidth = stroke
        rect.set(cx - r, cy - r, cx + r, cy + r)

        canvas.drawArc(rect, 135f, 270f, false, bgPaint)

        val v = value.coerceIn(0f, 100f)
        val color = colorFor(v)
        arcPaint.color = color

        if (v > 0.5f) {
            canvas.drawArc(rect, 135f, 270f * v / 100f, false, arcPaint)
        }

        tickPaint.strokeWidth = 2f * d
        val r1 = r - stroke - 6f * d
        for (i in 0..50) {
            val deg = 135f + 270f * i / 50f
            val len = if (i % 5 == 0) 12f * d else 6f * d
            canvas.drawLine(
                px(cx, r1, deg), py(cy, r1, deg),
                px(cx, r1 - len, deg), py(cy, r1 - len, deg),
                tickPaint
            )
        }

        textPaint.textSize = 15f * d
        val rt = r - stroke - 36f * d
        for (i in 0..10) {
            val deg = 135f + 270f * i / 10f
            canvas.drawText(
                (i * 10).toString(),
                px(cx, rt, deg),
                py(cy, rt, deg) + 5f * d,
                textPaint
            )
        }

        bigPaint.textSize = 88f * d
        canvas.drawText(v.toInt().toString(), cx, cy + 30f * d, bigPaint)

        val endDeg = 135f + 270f * v / 100f
        val ex = px(cx, r, endDeg)
        val ey = py(cy, r, endDeg)
        dotPaint.color = 0xFFFFFFFF.toInt()
        canvas.drawCircle(ex, ey, stroke * 0.75f, dotPaint)
        dotPaint.color = color
        canvas.drawCircle(ex, ey, stroke * 0.45f, dotPaint)
    }
}

// конец файла
