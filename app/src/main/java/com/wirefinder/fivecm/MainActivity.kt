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
import kotlin.math.min
import kotlin.math.sqrt

class MainActivity : Activity(), SensorEventListener {

    private lateinit var sensorManager: SensorManager
    private var magSensor: Sensor? = null
    private var gyroSensor: Sensor? = null
    private var linSensor: Sensor? = null
    private var accSensor: Sensor? = null
    private var rotSensor: Sensor? = null
    private lateinit var ui: Ui

    private val det = Detector()
    private val beeper = Beeper()
    private val mover = Mover()
    private val saved = ArrayList<String>()
    private val rotBuf = FloatArray(9)

    private var ready = false
    private var soundEnabled = true
    private var vibEnabled = false
    private var lastUiMs = 0L
    private var lastBeepMs = 0L
    private var lastVibMs = 0L
    private var lastPhase = 0
    private var magCount = 0
    private var gyroCount = 0
    private var lastError = ""
    private var lastDistText =
        "Нажми «Измерить», замри на 1 секунду, затем веди телефон влево или вправо."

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
            linSensor =
                sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
            accSensor =
                sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

            var rs = sensorManager.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
            if (rs == null) {
                rs = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
            }
            rotSensor = rs

            ui = Ui(this)
            setContentView(ui.build())
            setupButtons()
            loadSaved()

            if (magSensor == null) {
                ui.statusText.text = "Магнитометр не найден"
            }

            if (rotSensor == null || (linSensor == null && accSensor == null)) {
                ui.measureButton.isEnabled = false
                lastDistText = "Нет нужных датчиков для измерения расстояния."
                ui.distText.text = lastDistText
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

    private fun loadSaved() {
        val prefs = getSharedPreferences("wf", Context.MODE_PRIVATE)
        val s = prefs.getString("saved", "") ?: ""

        saved.clear()
        if (s.isNotEmpty()) {
            for (line in s.split("\n")) {
                if (line.isNotEmpty()) {
                    saved.add(line)
                }
            }
        }
        showSaved()
    }

    private fun storeSaved() {
        getSharedPreferences("wf", Context.MODE_PRIVATE)
            .edit()
            .putString("saved", saved.joinToString("\n"))
            .apply()
    }

    private fun showSaved() {
        ui.savedText.text = if (saved.isEmpty()) {
            "Сохранённых замеров пока нет."
        } else {
            saved.reversed().joinToString("\n") { "• " + it }
        }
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

        ui.measureButton.setOnClickListener {
            onMeasureClick()
        }

        ui.clearSavedButton.setOnClickListener {
            saved.clear()
            storeSaved()
            showSaved()
        }
    }

    private fun onMeasureClick() {

        val now = SystemClock.elapsedRealtime()

        if (!mover.recording) {
            mover.start(now)
            lastPhase = 1
            return
        }

        if (mover.phase(now) == 1) {
            mover.recording = false
            lastDistText = "Замер отменён."
            ui.distText.text = lastDistText
            ui.measureButton.text = "Измерить расстояние (старт)"
            return
        }

        finishMeasure()
    }

    private fun finishMeasure() {

        mover.stop()

        if (mover.ok) {
            var text = String.format(
                Locale.US, "Пройдено ≈ %.0f см", mover.totalCm
            )
            var entry = String.format(Locale.US, "%.0f см", mover.totalCm)

            if (mover.peakCm >= 0f) {
                text += String.format(
                    Locale.US,
                    "\nМеталл (максимум) ≈ %.0f см от начала",
                    mover.peakCm
                )
                entry += String.format(
                    Locale.US,
                    ", металл на %.0f см от начала",
                    mover.peakCm
                )
            }

            lastDistText = text + "\nЗамер сохранён."
            saved.add(entry)
            while (saved.size > 12) {
                saved.removeAt(0)
            }
            storeSaved()
            showSaved()
        } else {
            lastDistText = mover.msg
        }

        ui.distText.text = lastDistText
        ui.measureButton.text = "Измерить расстояние (старт)"
        lastPhase = 0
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

        val lin = linSensor
        if (lin != null) {
            sensorManager.registerListener(this, lin, 10000)
        } else {
            accSensor?.let {
                sensorManager.registerListener(this, it, 10000)
            }
        }

        rotSensor?.let {
            sensorManager.registerListener(this, it, 10000)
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
            if (mover.recording) {
                mover.recording = false
                lastDistText = "Замер прерван."
            }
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

        when (event.sensor.type) {

            Sensor.TYPE_MAGNETIC_FIELD -> {
                magCount++
                det.onSample(v[0], v[1], v[2], event.timestamp, nowMs)
                mover.onSignal(det.value, event.timestamp)
                feedback(nowMs)

                if (nowMs - lastUiMs >= 50) {
                    lastUiMs = nowMs
                    refreshUi(nowMs)
                }
            }

            Sensor.TYPE_GYROSCOPE -> {
                gyroCount++
                val g = sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2])
                det.onGyro(g, nowMs)
            }

            Sensor.TYPE_LINEAR_ACCELERATION,
            Sensor.TYPE_ACCELEROMETER -> {
                mover.onAccel(event.timestamp, v[0], v[1], v[2])
            }

            Sensor.TYPE_GAME_ROTATION_VECTOR,
            Sensor.TYPE_ROTATION_VECTOR -> {
                val q = v.copyOf(min(4, v.size))
                SensorManager.getRotationMatrixFromVector(rotBuf, q)
                mover.setRotation(rotBuf)
            }
        }
    }

    private fun feedback(nowMs: Long) {

        if (!det.detected || det.warming || det.rotating) {
            return
        }

        if (mover.recording) {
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

    private fun updateMeasureUi(nowMs: Long) {

        val ph = mover.phase(nowMs)

        if (ph == 1) {
            ui.distText.text = "Замри на 1 секунду..."
            ui.measureButton.text = "Отмена"
        } else if (ph == 2) {
            ui.distText.text =
                "ДВИГАЙ плавно одним движением. Потом остановись, подожди 1 секунду и нажми СТОП."
            ui.measureButton.text = "СТОП"

            if (lastPhase == 1 && soundEnabled) {
                beeper.beep(1200, 120)
            }
        }

        lastPhase = ph
    }

    private fun refreshUi(nowMs: Long) {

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

        if (mover.recording) {
            updateMeasureUi(nowMs)
        } else if (ui.distText.text != lastDistText) {
            ui.distText.text = lastDistText
            ui.measureButton.text = "Измерить расстояние (старт)"
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // не используется
    }
}

// конец файла
