package com.wirefinder.fivecm

import kotlin.math.abs
import kotlin.math.sqrt

class Detector {

    companion object {
        const val THRESH_VALUE = 16.7f
    }

    var sens = 5
    var total = 0f
    var dev = 0f
    var value = 0f
    var level = 0f
    var detected = false
    var rotating = false
    var warming = true

    private var started = false
    private var lastTsNs = 0L
    private var smooth = 0f
    private var base = 0f
    private var noise = 0.2f
    private var warmUntilMs = 0L
    private var rotUntilMs = 0L

    fun restart() {
        started = false
        lastTsNs = 0L
    }

    fun calibrate(nowMs: Long) {
        warmUntilMs = nowMs + 1000
        warming = true
        base = smooth
        noise = 0.2f
        detected = false
    }

    fun onGyro(g: Float, nowMs: Long) {
        if (g > 1.0f) {
            rotUntilMs = nowMs + 250
        }
    }

    private fun threshold(): Float {
        val minThr = 3.2f - 0.3f * sens
        val k = 5f - 0.3f * sens
        val byNoise = k * noise
        return if (minThr > byNoise) minThr else byNoise
    }

    fun onSample(x: Float, y: Float, z: Float, tsNs: Long, nowMs: Long) {

        var dt = 0.02f
        if (lastTsNs != 0L) {
            val d = (tsNs - lastTsNs) / 1.0e9f
            if (d > 0.0005f && d < 0.2f) {
                dt = d
            }
        }
        lastTsNs = tsNs

        val mag = sqrt(x * x + y * y + z * z)

        if (!started) {
            started = true
            smooth = mag
            base = mag
            warmUntilMs = nowMs + 1200
        }

        smooth += (mag - smooth) * (dt / (0.05f + dt))
        total = smooth

        warming = nowMs < warmUntilMs
        rotating = nowMs < rotUntilMs

        val tau = when {
            warming -> 0.3f
            rotating -> 0.2f
            else -> 2.5f
        }
        base += (smooth - base) * (dt / (tau + dt))

        if (warming || rotating) {
            dev = 0f
            level = 0f
            detected = false
            value += (0f - value) * (dt / (0.08f + dt))
            return
        }

        dev = abs(smooth - base)

        val thr = threshold()

        if (dev < thr) {
            noise += (dev - noise) * (dt / (15f + dt))
            if (noise < 0.08f) {
                noise = 0.08f
            }
            if (noise > 2f) {
                noise = 2f
            }
        }

        val target = (dev / (thr * 6f) * 100f).coerceIn(0f, 100f)
        value += (target - value) * (dt / (0.08f + dt))

        detected = if (detected) {
            dev >= thr * 0.7f
        } else {
            dev >= thr
        }

        level = if (detected) {
            ((dev - thr * 0.6f) / (thr * 4f)).coerceIn(0.05f, 1f)
        } else {
            0f
        }
    }
}

// конец файла
