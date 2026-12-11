package com.wirefinder.fivecm

import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

class Mover {

    companion object {
        const val PAUSE_S = 1.5f
    }

    var recording = false
    var startMs = 0L
    var ok = false
    var totalCm = 0f
    var peakCm = -1f
    var msg = ""
    var info = ""
    var useRot = false
    var count = 0
    var liveDev = 0f

    private val cap = 4000
    private val ts = LongArray(cap)
    private val ax = FloatArray(cap)
    private val ay = FloatArray(cap)
    private val az = FloatArray(cap)
    private var n = 0

    private val rot = FloatArray(9)
    private var hasRot = false
    private var lastRotMs = 0L
    private var peakVal = 0f
    private var peakTs = 0L

    private var baseReady = false
    private var baseTried = false
    private var bx = 0f
    private var by = 0f
    private var bz = 0f
    private var sigma = 0.05f

    fun setRotation(r: FloatArray, nowMs: Long) {
        for (i in 0 until 9) {
            rot[i] = r[i]
        }
        hasRot = true
        lastRotMs = nowMs
    }

    fun start(nowMs: Long) {
        recording = true
        startMs = nowMs
        n = 0
        count = 0
        peakVal = 0f
        peakTs = 0L
        ok = false
        msg = ""
        info = ""
        baseReady = false
        baseTried = false
        liveDev = 0f
        useRot = hasRot && nowMs - lastRotMs < 500
    }

    fun phase(nowMs: Long): Int {
        if (!recording) {
            return 0
        }
        val pauseMs = (PAUSE_S * 1000f).toLong()
        return if (nowMs - startMs < pauseMs) 1 else 2
    }

    private fun findQuiet() {
        baseTried = true

        var i0 = -1
        var i1 = -1

        for (i in 0 until n) {
            val t = (ts[i] - ts[0]) / 1.0e9f
            if (t >= 0.3f && i0 < 0) {
                i0 = i
            }
            if (t <= PAUSE_S) {
                i1 = i
            }
        }

        val win = 25
        if (i0 < 0 || i1 - i0 + 1 < win) {
            return
        }

        var bestVar = Float.MAX_VALUE
        var mx0 = 0f
        var my0 = 0f
        var mz0 = 0f

        var s = i0
        while (s + win - 1 <= i1) {
            var mx = 0f
            var my = 0f
            var mz = 0f

            for (k in s until s + win) {
                mx += ax[k]
                my += ay[k]
                mz += az[k]
            }
            mx /= win
            my /= win
            mz /= win

            var v = 0f
            for (k in s until s + win) {
                val dx = ax[k] - mx
                val dy = ay[k] - my
                val dz = az[k] - mz
                v += dx * dx + dy * dy + (if (useRot) 0f else dz * dz)
            }
            v /= win

            if (v < bestVar) {
                bestVar = v
                mx0 = mx
                my0 = my
                mz0 = mz
            }

            s += 4
        }

        bx = mx0
        by = my0
        bz = mz0
        sigma = sqrt(bestVar)
        baseReady = true
    }

    fun onAccel(tsNs: Long, x: Float, y: Float, z: Float) {
        if (!recording || n >= cap) {
            return
        }

        var vx = x
        var vy = y
        var vz = z

        if (useRot) {
            vx = rot[0] * x + rot[1] * y + rot[2] * z
            vy = rot[3] * x + rot[4] * y + rot[5] * z
            vz = rot[6] * x + rot[7] * y + rot[8] * z
        }

        ts[n] = tsNs
        ax[n] = vx
        ay[n] = vy
        az[n] = vz
        n++
        count = n

        val t = (tsNs - ts[0]) / 1.0e9f

        if (!baseTried && t >= PAUSE_S) {
            findQuiet()
        }

        if (baseReady) {
            val dx = vx - bx
            val dy = vy - by
            val dz = if (useRot) 0f else vz - bz
            val d = sqrt(dx * dx + dy * dy + dz * dz)
            liveDev += (d - liveDev) * 0.2f
        }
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

    private fun smoothMag(m: Int, useZ: Boolean): FloatArray {
        val mag = FloatArray(m)

        for (i in 0 until m) {
            var sx = 0f
            var sy = 0f
            var sz = 0f
            var c = 0

            for (j in max(0, i - 3)..min(m - 1, i + 3)) {
                sx += ax[j] - bx
                sy += ay[j] - by
                sz += az[j] - bz
                c++
            }

            sx /= c
            sy /= c
            sz /= c

            mag[i] = if (useZ) {
                sqrt(sx * sx + sy * sy + sz * sz)
            } else {
                sqrt(sx * sx + sy * sy)
            }
        }

        return mag
    }

    fun stop() {
        recording = false
        ok = false
        peakCm = -1f
        info = ""

        if (n < 60) {
            fail(
                String.format(
                    Locale.US,
                    "Мало данных от акселерометра (%d отсчётов). Замер слишком короткий.",
                    n
                )
            )
            return
        }

        val t0 = ts[0]
        val dur = (ts[n - 1] - t0) / 1.0e9f
        val rate = if (dur > 0f) n / dur else 0f
        val useZ = !useRot

        info = String.format(Locale.US, "Отсчётов %d, ~%.0f Гц.", n, rate)

        if (!baseTried) {
            findQuiet()
        }

        if (!baseReady) {
            fail("Не было паузы в начале. Замри до сигнала и не трогай экран.")
            return
        }

        if (sigma > 0.5f) {
            fail(
                String.format(
                    Locale.US,
                    "Телефон двигался во время паузы (шум %.2f м/с²). Замри до сигнала и не трогай экран.",
                    sigma
                )
            )
            return
        }

        val thr = max(0.12f, sigma * 4f)

        var m = n
        while (m > 1 && (ts[n - 1] - ts[m - 1]) / 1.0e9f < 0.6f) {
            m--
        }

        if (m < 40) {
            fail("Слишком короткий замер.")
            return
        }

        val mag = smoothMag(m, useZ)

        var first = -1
        var last = -1
        var maxMag = 0f

        for (i in 0 until m) {
            val t = (ts[i] - t0) / 1.0e9f
            if (t >= 1.2f) {
                if (mag[i] > maxMag) {
                    maxMag = mag[i]
                }
                if (mag[i] > thr) {
                    if (first < 0) {
                        first = i
                    }
                    last = i
                }
            }
        }

        if (first < 0) {
            fail(
                String.format(
                    Locale.US,
                    "Движение не обнаружено: макс. ускорение %.2f, порог %.2f. Двигай энергичнее после сигнала.",
                    maxMag, thr
                )
            )
            return
        }

        var s = first
        while (s > 0 && (ts[first] - ts[s]) / 1.0e9f < 0.25f) {
            s--
        }

        var e = last
        while (e < m - 1 && (ts[e] - ts[last]) / 1.0e9f < 0.25f) {
            e++
        }

        val total = (ts[e] - ts[s]) / 1.0e9f
        if (e - s < 10 || total < 0.2f) {
            fail("Слишком короткое движение.")
            return
        }

        var sumVx = 0f
        var sumVy = 0f
        var sumVz = 0f

        for (i in s + 1..e) {
            val dt = (ts[i] - ts[i - 1]) / 1.0e9f
            if (dt > 0f) {
                sumVx += (ax[i] - bx) * dt
                sumVy += (ay[i] - by) * dt
                if (useZ) {
                    sumVz += (az[i] - bz) * dt
                }
            }
        }

        val cx = sumVx / total
        val cy = sumVy / total
        val cz = sumVz / total

        val px = FloatArray(m)
        val py = FloatArray(m)
        val pz = FloatArray(m)

        var wx = 0f
        var wy = 0f
        var wz = 0f
        var x = 0f
        var y = 0f
        var z = 0f

        for (i in s + 1..e) {
            val dt = (ts[i] - ts[i - 1]) / 1.0e9f

            if (dt > 0f) {
                wx += (ax[i] - bx - cx) * dt
                wy += (ay[i] - by - cy) * dt
                if (useZ) {
                    wz += (az[i] - bz - cz) * dt
                }
                x += wx * dt
                y += wy * dt
                z += wz * dt
            }

            px[i] = x
            py[i] = y
            pz[i] = z
        }

        totalCm = sqrt(x * x + y * y + z * z) * 100f

        if (totalCm < 2f) {
            fail(
                String.format(
                    Locale.US,
                    "Перемещение слишком маленькое (%.1f см). Макс. ускорение %.2f, порог %.2f. Веди телефон дальше и энергичнее.",
                    totalCm, maxMag, thr
                )
            )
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
                peakCm = sqrt(
                    px[best] * px[best] +
                    py[best] * py[best] +
                    pz[best] * pz[best]
                ) * 100f
            }
        }

        ok = true
        msg = ""
    }
}

// конец файла
