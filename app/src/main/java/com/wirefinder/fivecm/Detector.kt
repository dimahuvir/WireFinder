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
    private var onSince = 0L
    private var lastHighMs = 0L
    private var detSince = 0L
    private var cooldownUntilMs = 0L

    fun restart() {
        started = false
        lastTsNs = 0L
    }

    fun calibrate(nowMs: Long) {
        warmUntilMs = nowMs + 1200
        warming = true
        base = smooth
        noise = 0.2f
        detected = false
        onSince = 0L
        detSince = 0L
        cooldownUntilMs = 0L
    }

    fun onGyro(g: Float, nowMs: Long) {
        if (g > 0.8f) {
            rotUntilMs = nowMs + 400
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
            warmUntilMs = nowMs + 1500
        }

        smooth += (mag - smooth) * (dt / (0.08f + dt))
        total = smooth

        warming = nowMs < warmUntilMs
        rotating = nowMs < rotUntilMs

        val tau = when {
            warming -> 0.3f
            rotating -> 0.2f
            detected -> 600f
            else -> 3f
        }
        base += (smooth - base) * (dt / (tau + dt))

        if (warming || rotating) {
            dev = 0f
            level = 0f
            detected = false
            onSince = 0L
            detSince = 0L
            value += (0f - value) * (dt / (0.15f + dt))
            return
        }

        dev = abs(smooth - base)

        if (!detected) {
            val cap = noise * 3f
            val d = if (dev > cap) cap else dev
            noise += (d - noise) * (dt / (15f + dt))
            if (noise < 0.08f) {
                noise = 0.08f
            }
        }

        val thr = threshold()

        val target = (dev / (thr * 6f) * 100f).coerceIn(0f, 100f)
        value += (target - value) * (dt / (0.12f + dt))

        if (!detected) {
            if (nowMs >= cooldownUntilMs && dev >= thr) {
                if (onSince == 0L) {
                    onSince = nowMs
                }
                if (nowMs - onSince >= 120) {
                    detected = true
                    lastHighMs = nowMs
                    detSince = nowMs
                }
            } else {
                onSince = 0L
            }
        } else {
            if (dev >= thr * 0.6f) {
                lastHighMs = nowMs
            } else if (nowMs - lastHighMs >= 400) {
                detected = false
                onSince = 0L
            }

            if (detected && nowMs - detSince >= 4000) {
                base = smooth
                detected = false
                onSince = 0L
                cooldownUntilMs = nowMs + 1000
            }
        }

        level = if (detected) {
            ((dev - thr * 0.6f) / (thr * 4f)).coerceIn(0.05f, 1f)
        } else {
            0f
        }
    }
}

// конец файла
