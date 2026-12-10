package com.wirefinder.fivecm

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.view.View

class GraphView(context: Context) : View(context) {

    private val cap = 120
    private val data = FloatArray(cap)
    private var count = 0
    private var head = 0

    private val barPaint = Paint()
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val gridPaint = Paint()

    init {
        setBackgroundColor(0xFF161B21.toInt())
        gridPaint.color = 0xFF2A323C.toInt()
        gridPaint.strokeWidth = 2f
        linePaint.color = 0xFFF2A200.toInt()
        linePaint.strokeWidth = 3f
        linePaint.style = Paint.Style.STROKE
        linePaint.pathEffect = DashPathEffect(floatArrayOf(14f, 10f), 0f)
    }

    fun push(v: Float) {
        data[head] = v
        head = (head + 1) % cap
        if (count < cap) {
            count++
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val w = width.toFloat()
        val h = height.toFloat()

        for (i in 1..3) {
            val y = h - h * i / 4f
            canvas.drawLine(0f, y, w, y, gridPaint)
        }

        val bw = w / cap
        val start = if (count < cap) 0 else head

        for (k in 0 until count) {
            val idx = (start + k) % cap
            val v = data[idx].coerceIn(0f, 100f)

            barPaint.color = if (v < 17f) {
                0xFF1E9BD7.toInt()
            } else if (v < 50f) {
                0xFFF2A200.toInt()
            } else {
                0xFFE53935.toInt()
            }

            val bh = h * v / 100f
            canvas.drawRect(k * bw, h - bh, (k + 1) * bw - 1f, h, barPaint)
        }

        val ty = h - h * Detector.THRESH_VALUE / 100f
        canvas.drawLine(0f, ty, w, ty, linePaint)
    }
}

// конец файла
