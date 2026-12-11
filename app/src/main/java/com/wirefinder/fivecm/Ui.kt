package com.wirefinder.fivecm

import android.content.Context
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView

class Ui(private val ctx: Context) {

    lateinit var statusText: TextView
    lateinit var totalText: TextView
    lateinit var gauge: GaugeView
    lateinit var digitalText: TextView
    lateinit var graph: GraphView

    lateinit var analogButton: Button
    lateinit var digitalButton: Button
    lateinit var graphButton: Button
    lateinit var sensLabel: TextView
    lateinit var seek: SeekBar

    lateinit var calibrateButton: Button
    lateinit var soundButton: Button
    lateinit var vibButton: Button
    lateinit var testButton: Button

    lateinit var distText: TextView
    lateinit var measureButton: Button
    lateinit var savedText: TextView
    lateinit var clearSavedButton: Button

    fun showMode(m: Int) {
        gauge.visibility = if (m == 0) View.VISIBLE else View.GONE
        digitalText.visibility = if (m == 1) View.VISIBLE else View.GONE
        graph.visibility = if (m == 2) View.VISIBLE else View.GONE
    }

    fun build(): View {

        val root = LinearLayout(ctx)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(dp(16), dp(16), dp(16), dp(16))
        root.setBackgroundColor(0xFF101418.toInt())

        val scroll = ScrollView(ctx)

        val content = LinearLayout(ctx)
        content.orientation = LinearLayout.VERTICAL

        addTop(content)
        addFrame(content)
        addMeasure(content)
        addControls(content)
        addInfo(content)

        scroll.addView(content)
        root.addView(scroll)

        showMode(0)

        return root
    }

    private fun addTop(content: LinearLayout) {

        val title = label("МЕТАЛЛОИСКАТЕЛЬ", 16, true, 0xFF9AA7B5.toInt())
        title.gravity = Gravity.CENTER
        content.addView(title)

        statusText = label("Калибровка...", 26, true, 0xFFFFFFFF.toInt())
        statusText.gravity = Gravity.CENTER
        content.addView(statusText)

        totalText = label("Общее поле: -- µT", 14, false, 0xFF9AA7B5.toInt())
        totalText.gravity = Gravity.CENTER
        content.addView(totalText)
    }

    private fun addFrame(content: LinearLayout) {

        val frame = FrameLayout(ctx)
        frame.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(330)
        )

        gauge = GaugeView(ctx)
        frame.addView(
            gauge,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )

        digitalText = label("0", 120, true, 0xFFFFFFFF.toInt())
        digitalText.gravity = Gravity.CENTER
        frame.addView(
            digitalText,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )

        graph = GraphView(ctx)
        frame.addView(
            graph,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )

        content.addView(frame)
    }

    private fun modeButton(text: String): Button {
        val b = button(text)
        b.layoutParams = LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
        )
        return b
    }

    private fun addMeasure(content: LinearLayout) {

        content.addView(gap(8))

        content.addView(label("Измерение расстояния", 17, true, 0xFFFFFFFF.toInt()))

        distText = label(
            "Нажми «Измерить», замри на 1 секунду, затем веди телефон влево или вправо.",
            15, true, 0xFF4FC3F7.toInt()
        )
        content.addView(distText)

        measureButton = button("Измерить расстояние (старт)")
        content.addView(measureButton)

        savedText = label("", 14, false, 0xFFFFFFFF.toInt())
        content.addView(savedText)

        clearSavedButton = button("Очистить список замеров")
        content.addView(clearSavedButton)

        content.addView(gap(14))
    }

    private fun addControls(content: LinearLayout) {

        val row = LinearLayout(ctx)
        row.orientation = LinearLayout.HORIZONTAL

        analogButton = modeButton("Стрелка")
        digitalButton = modeButton("Цифры")
        graphButton = modeButton("График")

        row.addView(analogButton)
        row.addView(digitalButton)
        row.addView(graphButton)
        content.addView(row)

        sensLabel = label("Чувствительность: 5 из 10", 14, true, 0xFFFFFFFF.toInt())
        content.addView(sensLabel)

        seek = SeekBar(ctx)
        seek.max = 9
        seek.progress = 4
        seek.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        content.addView(seek)

        calibrateButton = button("Калибровка (держи неподвижно)")
        content.addView(calibrateButton)

        soundButton = button("Звук: включён")
        content.addView(soundButton)

        vibButton = button("Вибрация: выключена")
        content.addView(vibButton)

        testButton = button("Тест звука")
        content.addView(testButton)

        content.addView(gap(14))
    }

    private fun addInfo(content: LinearLayout) {

        content.addView(label("Как пользоваться", 17, true, 0xFFFFFFFF.toInt()))

        content.addView(
            label(
                "1. Дай приложению 1–2 секунды на калибровку вдали от металла.\n" +
                "2. Прижми телефон к стене и веди медленно, не крутя его. Датчик обычно в верхней части телефона.\n" +
                "3. Чем выше число и чаще писк, тем ближе металл. Максимум показывает, где он находится.\n" +
                "4. Ложные срабатывания: уменьши чувствительность. Металл не находит: увеличь её или нажми «Калибровка» на чистом месте.\n" +
                "5. Находит только железо, сталь и магниты. Медь, алюминий и провода не находит.\n" +
                "6. Расстояние считается по акселерометру, точность примерно 15–30%. Веди одним плавным движением, без возврата, и проверь рулеткой.",
                13, false, 0xFF9AA7B5.toInt()
            )
        )

        content.addView(gap(12))

        content.addView(
            label(
                "Не сверли стену только по показаниям приложения: глубину оно не измеряет, а арматура, трубы и провода могут оказаться рядом.",
                13, false, 0xFFE0A070.toInt()
            )
        )
    }

    private fun button(text: String): Button {
        val b = Button(ctx)
        b.text = text
        b.isAllCaps = false
        return b
    }

    private fun label(
        value: String,
        size: Int,
        bold: Boolean,
        color: Int
    ): TextView {
        val tv = TextView(ctx)
        tv.text = value
        tv.textSize = size.toFloat()
        tv.setTextColor(color)

        if (bold) {
            tv.setTypeface(tv.typeface, Typeface.BOLD)
        }

        tv.setPadding(0, dp(4), 0, dp(4))
        return tv
    }

    private fun gap(height: Int): View {
        val v = View(ctx)
        v.layoutParams = LinearLayout.LayoutParams(1, dp(height))
        return v
    }

    private fun dp(value: Int): Int {
        return (value * ctx.resources.displayMetrics.density).toInt()
    }
}

// конец файла
