package com.wirefinder.fivecm

import java.util.Locale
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
    private var bx = 0f
    private var by = 0f
    private var bz = 0f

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
        liveDev = 0f
        useRot = hasRot && nowMs - lastRotMs < 500
    }

    fun phase(nowMs: Long): Int {
        if (!recording) {
            return 0
        }
        return if (nowMs - startMs < 1000) 1 else 2
    }

    private fun computeBase() {
        var sx = 0f
        var sy = 0f
        var sz = 0f
        var c = 0

        for (i in 0 until n) {
            val t = (ts[i] - ts[0]) / 1.0e9f
            if (t >= 0.2f && t <= 0.8f) {
                sx += ax[i]
                sy += ay[i]
                sz += az[i]
                c++
            }
        }

        if (c >= 5) {
            bx = sx / c
            by = sy / c
            bz = sz / c
            baseReady = true
        }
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

        if (!baseReady && t >= 0.8f) {
            computeBase()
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

    private fun noiseSigma(useZ: Boolean): Float {
        var sum = 0f
        var c = 0

        for (i in 0 until n) {
            val t = (ts[i] - ts[0]) / 1.0e9f
            if (t >= 0.2f && t <= 0.8f) {
                val dx = ax[i] - bx
                val dy = ay[i] - by
                val dz = az[i] - bz
                sum += dx * dx + dy * dy + (if (useZ) dz * dz else 0f)
                c++
            }
        }

        return if (c > 0) sqrt(sum / c) else 0.05f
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

        if (n < 40) {
            fail(
                String.format(
                    Locale.US,
                    "Мало данных от акселерометра (%d отсчётов). Замер слишком короткий или датчик не отдаёт данные.",
                    n
                )
            )
            return
        }

        val t0 = ts[0]
        val dur = (ts[n - 1] - t0) / 1.0e9f
        val rate = if (dur > 0f) n / dur else 0f
        val useZ = !useRot
        val modeText = if (useRot) "с поворотом" else "без поворота"

        info = String.format(
            Locale.US,
            "Отсчётов %d, ~%.0f Гц, режим: %s.",
            n, rate, modeText
        )

        if (!baseReady) {
            computeBase()
        }

        if (!baseReady) {
            fail("Не было паузы в начале. Замри на 1 секунду после нажатия.")
            return
        }

        val sigma = noiseSigma(useZ)
        val thr = max(0.06f, sigma * 3f)

        var m = n
        while (m > 1 && (ts[n - 1] - ts[m - 1]) / 1.0e9f < 0.3f) {
            m--
        }

        if (m < 30) {
            fail("Слишком короткий замер.")
            return
        }

        val mag = smoothMag(m, useZ)

        var first = -1
        var last = -1
        var maxMag = 0f

        for (i in 0 until m) {
            val t = (ts[i] - t0) / 1.0e9f
            if (t >= 0.8f) {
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
                    "Движение не обнаружено: макс. ускорение %.2f м/с², порог %.2f. Двигай энергичнее после паузы.",
                    maxMag, thr
                )
            )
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
                    "Перемещение слишком маленькое (%.1f см). Веди телефон дальше и энергичнее.",
                    totalCm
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
