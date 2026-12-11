package com.wirefinder.fivecm

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

class Mover {

    var recording = false
    var startMs = 0L
    var ok = false
    var totalCm = 0f
    var peakCm = -1f
    var msg = ""

    private val cap = 4000
    private val ts = LongArray(cap)
    private val ax = FloatArray(cap)
    private val ay = FloatArray(cap)
    private var n = 0

    private val rot = FloatArray(9)
    private var hasRot = false
    private var peakVal = 0f
    private var peakTs = 0L

    fun setRotation(r: FloatArray) {
        for (i in 0 until 9) {
            rot[i] = r[i]
        }
        hasRot = true
    }

    fun start(nowMs: Long) {
        recording = true
        startMs = nowMs
        n = 0
        peakVal = 0f
        peakTs = 0L
        ok = false
        msg = ""
    }

    fun phase(nowMs: Long): Int {
        if (!recording) {
            return 0
        }
        return if (nowMs - startMs < 1200) 1 else 2
    }

    fun onAccel(tsNs: Long, x: Float, y: Float, z: Float) {
        if (!recording || !hasRot || n >= cap) {
            return
        }
        ts[n] = tsNs
        ax[n] = rot[0] * x + rot[1] * y + rot[2] * z
        ay[n] = rot[3] * x + rot[4] * y + rot[5] * z
        n++
    }

    fun onSignal(v: Float, tsNs: Long) {
        if (recording && v > peakVal) {
            peakVal = v
            peakTs = tsNs
        }
    }

    private fun fail(text: String) {
        ok = false
        msg = text
    }

    fun stop() {
        recording = false
        ok = false
        peakCm = -1f

        if (n < 60) {
            fail("Слишком короткий замер. После старта замри, потом двигай.")
            return
        }

        val t0 = ts[0]

        var bx = 0f
        var by = 0f
        var cnt = 0
        for (i in 0 until n) {
            val t = (ts[i] - t0) / 1.0e9f
            if (t >= 0.3f && t <= 1.0f) {
                bx += ax[i]
                by += ay[i]
                cnt++
            }
        }

        if (cnt < 8) {
            fail("Не было паузы в начале. Замри на 1 секунду после нажатия.")
            return
        }

        bx /= cnt
        by /= cnt

        var nv = 0f
        for (i in 0 until n) {
            val t = (ts[i] - t0) / 1.0e9f
            if (t >= 0.3f && t <= 1.0f) {
                val dx = ax[i] - bx
                val dy = ay[i] - by
                nv += dx * dx + dy * dy
            }
        }
        val sigma = sqrt(nv / cnt)
        val thr = max(0.08f, sigma * 3f)

        var m = n
        while (m > 1 && (ts[n - 1] - ts[m - 1]) / 1.0e9f < 0.3f) {
            m--
        }

        if (m < 40) {
            fail("Слишком короткий замер.")
            return
        }

        val mag = FloatArray(m)
        for (i in 0 until m) {
            var sx = 0f
            var sy = 0f
            var c = 0
            for (j in max(0, i - 3)..min(m - 1, i + 3)) {
                sx += ax[j] - bx
                sy += ay[j] - by
                c++
            }
            sx /= c
            sy /= c
            mag[i] = sqrt(sx * sx + sy * sy)
        }

        var first = -1
        var last = -1
        for (i in 0 until m) {
            val t = (ts[i] - t0) / 1.0e9f
            if (t >= 1.0f && mag[i] > thr) {
                if (first < 0) {
                    first = i
                }
                last = i
            }
        }

        if (first < 0) {
            fail("Движение не обнаружено. Двигай плавнее и дальше, после паузы в 1 секунду.")
            return
        }

        val s = max(0, first - 5)
        val e = min(m - 1, last + 5)

        if (e - s < 10) {
            fail("Слишком короткое движение.")
            return
        }

        val total = (ts[e] - ts[s]) / 1.0e9f
        if (total < 0.2f) {
            fail("Слишком короткое движение.")
            return
        }

        var vx = 0f
        var vy = 0f
        for (i in s + 1..e) {
            val dt = (ts[i] - ts[i - 1]) / 1.0e9f
            if (dt <= 0f) {
                continue
            }
            vx += (ax[i] - bx) * dt
            vy += (ay[i] - by) * dt
        }
        val cx = vx / total
        val cy = vy / total

        val px = FloatArray(m)
        val py = FloatArray(m)
        var vx2 = 0f
        var vy2 = 0f
        var x = 0f
        var y = 0f

        for (i in s + 1..e) {
            val dt = (ts[i] - ts[i - 1]) / 1.0e9f
            if (dt <= 0f) {
                px[i] = x
                py[i] = y
                continue
            }
            vx2 += (ax[i] - bx - cx) * dt
            vy2 += (ay[i] - by - cy) * dt
            x += vx2 * dt
            y += vy2 * dt
            px[i] = x
            py[i] = y
        }

        totalCm = sqrt(px[e] * px[e] + py[e] * py[e]) * 100f

        if (totalCm < 3f) {
            fail("Слишком маленькое перемещение. Веди телефон дальше.")
            return
        }

        if (totalCm > 400f) {
            fail("Нереальное значение. Повтори, двигая плавнее.")
            return
        }

        if (peakVal >= Detector.THRESH_VALUE && peakTs != 0L) {
            var best = -1
            var bd = Long.MAX_VALUE
            for (i in s..e) {
                val d = abs(ts[i] - peakTs)
                if (d < bd) {
                    bd = d
                    best = i
                }
            }
            if (best >= 0 && bd < 300000000L) {
                peakCm = sqrt(px[best] * px[best] + py[best] * py[best]) * 100f
            }
        }

        ok = true
        msg = ""
    }
}

// конец файла
