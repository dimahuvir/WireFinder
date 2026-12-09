package com.wirefinder.fivecm

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.WindowManager
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.util.Locale
import kotlin.math.sqrt

class MainActivity : Activity(), SensorEventListener {

    private lateinit var sensorManager: SensorManager
    private var magSensor: Sensor? = null
    private var gyroSensor: Sensor? = null
    private lateinit var ui: Ui

    private val det = Detector()
    private val beeper = Beeper()

    private var ready = false
    private var soundEnabled = true
    private var vibEnabled = false
    private var lastUiMs = 0L
    private var lastBeepMs = 0L
    private var lastVibMs = 0L
    private var magCount = 0
    private var gyroCount = 0
    private var lastError = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        installCrashHandler()

        try {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

            sensorManager =
                getSystemService(Context.SENSOR_SERVICE) as SensorManager

            magSensor =
                sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
            gyroSensor =
                sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)

            ui = Ui(this)
            setContentView(ui.build())
            setupButtons()

            if (magSensor == null) {
                ui.statusText.text = "Магнитометр не найден"
            }

            ready = true
        } catch (e: Throwable) {
            showFatal(e)
            return
        }

        showPreviousCrash()
    }

    private fun traceOf(e: Throwable): String {
        val sw = StringWriter()
        e.printStackTrace(PrintWriter(sw))
        return sw.toString()
    }

    private fun installCrashHandler() {
        val old = Thread.getDefaultUncaughtExceptionHandler()

        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            try {
                File(filesDir, "crash.txt").writeText(traceOf(e))
            } catch (x: Exception) {
                // не получилось сохранить
            }
            old?.uncaughtException(t, e)
        }
    }

    private fun showPreviousCrash() {
        try {
            val f = File(filesDir, "crash.txt")
            if (f.exists()) {
                val text = f.readText()
                f.delete()
                AlertDialog.Builder(this)
                    .setTitle("Прошлый сбой приложения")
                    .setMessage(text.take(3500))
                    .setPositiveButton("Ок", null)
                    .show()
            }
        } catch (e: Exception) {
            // ничего
        }
    }

    private fun showFatal(e: Throwable) {
        val tv = TextView(this)
        tv.text = "Ошибка запуска:\n\n" + traceOf(e)
        tv.textSize = 12f
        tv.setTextIsSelectable(true)
        tv.setPadding(24, 24, 24, 24)

        val sv = ScrollView(this)
        sv.addView(tv)
        setContentView(sv)
    }

    private fun setupButtons() {

        ui.analogButton.setOnClickListener { ui.showMode(0) }
        ui.digitalButton.setOnClickListener { ui.showMode(1) }
        ui.graphButton.setOnClickListener { ui.showMode(2) }

        ui.seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(
                seekBar: SeekBar?,
                progress: Int,
                fromUser: Boolean
            ) {
                det.sens = progress + 1
                ui.sensLabel.text = "Чувствительность: ${det.sens} из 10"
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {
                // не используется
            }

            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                // не используется
            }
        })

        ui.calibrateButton.setOnClickListener {
            det.calibrate(SystemClock.elapsedRealtime())
        }

        ui.soundButton.setOnClickListener {
            soundEnabled = !soundEnabled
            ui.soundButton.text = if (soundEnabled) {
                "Звук: включён"
            } else {
                "Звук: выключен"
            }
        }

        ui.vibButton.setOnClickListener {
            vibEnabled = !vibEnabled
            ui.vibButton.text = if (vibEnabled) {
                "Вибрация: включена"
            } else {
                "Вибрация: выключена"
            }
        }

        ui.testButton.setOnClickListener {
            beeper.beep(880, 400)
        }
    }

    override fun onResume() {
        super.onResume()

        if (!ready) {
            return
        }

        det.restart()

        magSensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        }

        gyroSensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        }

        val before = magCount
        ui.statusText.postDelayed({
            if (magCount == before && magSensor != null) {
                ui.statusText.text =
                    "Датчик не отдаёт данные. Закрой приложение и открой снова."
            }
        }, 2500)
    }

    override fun onPause() {
        if (ready) {
            sensorManager.unregisterListener(this)
        }
        super.onPause()
    }

    override fun onDestroy() {
        beeper.shutdown()
        super.onDestroy()
    }

    override fun onSensorChanged(event: SensorEvent) {

        if (!ready) {
            return
        }

        try {
            handleEvent(event)
        } catch (e: Throwable) {
            lastError = e.javaClass.simpleName + ": " + e.message
        }
    }

    private fun handleEvent(event: SensorEvent) {

        val nowMs = SystemClock.elapsedRealtime()
        val v = event.values

        if (event.sensor.type == Sensor.TYPE_MAGNETIC_FIELD) {

            magCount++
            det.onSample(v[0], v[1], v[2], event.timestamp, nowMs)
            feedback(nowMs)

            if (nowMs - lastUiMs >= 50) {
                lastUiMs = nowMs
                refreshUi()
            }

        } else if (event.sensor.type == Sensor.TYPE_GYROSCOPE) {

            gyroCount++
            val g = sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2])
            det.onGyro(g, nowMs)
        }
    }

    private fun feedback(nowMs: Long) {

        if (!det.detected || det.warming || det.rotating) {
            return
        }

        val lvl = det.level

        if (soundEnabled) {
            val interval = (650f - 500f * lvl).toLong()
            if (nowMs - lastBeepMs >= interval) {
                lastBeepMs = nowMs
                beeper.beep((400f + 1400f * lvl).toInt(), 70)
            }
        }

        if (vibEnabled && nowMs - lastVibMs >= 700) {
            lastVibMs = nowMs
            vibrateOnce()
        }
    }

    private fun vibrateOnce() {

        try {
            val vibrator =
                getSystemService(Context.VIBRATOR_SERVICE) as Vibrator

            if (Build.VERSION.SDK_INT >= 26) {
                vibrator.vibrate(
                    VibrationEffect.createOneShot(
                        80,
                        VibrationEffect.DEFAULT_AMPLITUDE
                    )
                )
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(80)
            }
        } catch (e: Exception) {
            // вибрация недоступна
        }
    }

    private fun refreshUi() {

        ui.gauge.value = det.value
        ui.gauge.invalidate()

        ui.digitalText.text = det.value.toInt().toString()

        ui.graph.push(det.value)
        ui.graph.invalidate()

        val err = if (lastError.isEmpty()) "нет" else lastError

        ui.totalText.text = String.format(
            Locale.US,
            "Поле: %.1f µT. Отсчётов: %d, гиро: %d. Ошибка: %s",
            det.total, magCount, gyroCount, err
        )

        if (det.warming) {
            ui.statusText.text = "Калибровка... держи неподвижно"
            ui.statusText.setTextColor(0xFF9AA7B5.toInt())
        } else if (det.rotating) {
            ui.statusText.text = "Не крути телефон"
            ui.statusText.setTextColor(0xFFF2A200.toInt())
        } else if (det.detected) {
            ui.statusText.text = "МЕТАЛЛ НАЙДЕН"
            ui.statusText.setTextColor(0xFFE53935.toInt())
        } else {
            ui.statusText.text = "Металла нет"
            ui.statusText.setTextColor(0xFF4CAF50.toInt())
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // не используется
    }
}

// конец файла
