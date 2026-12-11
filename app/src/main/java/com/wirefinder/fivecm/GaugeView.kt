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

        val m = 12f * d
        val rw = w / 2f - m
        val rh = (h - 2f * m) / 1.707f
        val r = if (rw < rh) rw else rh
        val extra = h - 2f * m - 1.707f * r

        val cx = w / 2f
        val cy = m + extra / 2f + r

        var stroke = r * 0.09f
        if (stroke < 8f * d) {
            stroke = 8f * d
        }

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
        val ro = r - stroke - 0.03f * r
        for (i in 0..50) {
            val deg = 135f + 270f * i / 50f
            val len = if (i % 5 == 0) 0.07f * r else 0.035f * r
            canvas.drawLine(
                px(cx, ro, deg), py(cy, ro, deg),
                px(cx, ro - len, deg), py(cy, ro - len, deg),
                tickPaint
            )
        }

        var ts = r * 0.085f
        if (ts < 11f * d) {
            ts = 11f * d
        }
        textPaint.textSize = ts
        val rt = r * 0.66f
        for (i in 0..10) {
            val deg = 135f + 270f * i / 10f
            canvas.drawText(
                (i * 10).toString(),
                px(cx, rt, deg),
                py(cy, rt, deg) + ts * 0.35f,
                textPaint
            )
        }

        val bs = r * 0.55f
        bigPaint.textSize = bs
        canvas.drawText(v.toInt().toString(), cx, cy + bs * 0.36f, bigPaint)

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
