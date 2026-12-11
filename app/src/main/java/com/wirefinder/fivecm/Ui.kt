package com.wirefinder.fivecm

import android.app.AlertDialog
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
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
    lateinit var minusButton: Button
    lateinit var plusButton: Button

    lateinit var calibrateButton: Button
    lateinit var soundButton: Button
    lateinit var vibButton: Button
    lateinit var testButton: Button
    lateinit var helpButton: Button

    lateinit var distText: TextView
    lateinit var measureButton: Button
    lateinit var savedText: TextView
    lateinit var clearSavedButton: Button

    private var measureState = -1

    private val cBg = 0xFF0D1117.toInt()
    private val cCard = 0xFF161B22.toInt()
    private val cDark = 0xFF263040.toInt()
    private val cOff = 0xFF3A4350.toInt()
    private val cAccent = 0xFF1E88E5.toInt()
    private val cWhite = 0xFFFFFFFF.toInt()
    private val cGray = 0xFF8B98A5.toInt()

    private val help =
        "1. Дай приложению 1–2 секунды на калибровку вдали от металла.\n\n" +
        "2. Прижми телефон к стене и веди непрерывно, не крутя его, примерно 10–20 см в секунду. Датчик обычно в верхней части телефона.\n\n" +
        "3. Чем выше число и чаще писк, тем ближе металл. Максимум показывает, где он находится.\n\n" +
        "4. Ложные срабатывания: уменьши чувствительность. Металл не находит: увеличь её или нажми «Калибровка» на чистом месте.\n\n" +
        "5. Находит только железо, сталь и магниты. Медь, алюминий и провода не находит.\n\n" +
        "6. Расстояние: нажми «Измерить», замри до сигнала (писка) и не трогай экран. После сигнала проведи телефоном одним движением за 1–2 секунды, остановись на секунду и нажми «СТОП». Точность примерно 15–30%, проверь рулеткой.\n\n" +
        "Не сверли стену только по показаниям приложения: глубину оно не измеряет, а арматура, трубы и провода могут оказаться рядом."

    fun showMode(m: Int) {
        gauge.visibility = if (m == 0) View.VISIBLE else View.GONE
        digitalText.visibility = if (m == 1) View.VISIBLE else View.GONE
        graph.visibility = if (m == 2) View.VISIBLE else View.GONE

        analogButton.background = bg(if (m == 0) cAccent else cDark, 12)
        digitalButton.background = bg(if (m == 1) cAccent else cDark, 12)
        graphButton.background = bg(if (m == 2) cAccent else cDark, 12)
    }

    fun setSound(on: Boolean) {
        soundButton.text = if (on) "Звук\nВКЛ" else "Звук\nВЫКЛ"
        soundButton.background = bg(if (on) 0xFF2E7D32.toInt() else cOff, 14)
    }

    fun setVib(on: Boolean) {
        vibButton.text = if (on) "Вибро\nВКЛ" else "Вибро\nВЫКЛ"
        vibButton.background = bg(if (on) 0xFF7B1FA2.toInt() else cOff, 14)
    }

    fun setMeasureState(s: Int) {
        if (s == measureState) {
            return
        }
        measureState = s

        if (s == 1) {
            measureButton.text = "ОТМЕНА"
            measureButton.background = bg(0xFF8D6E00.toInt(), 16)
        } else if (s == 2) {
            measureButton.text = "СТОП"
            measureButton.background = bg(0xFFC62828.toInt(), 16)
        } else {
            measureButton.text = "ИЗМЕРИТЬ РАССТОЯНИЕ"
            measureButton.background = bg(0xFF1565C0.toInt(), 16)
        }
    }

    @Suppress("DEPRECATION")
    fun build(): View {

        val outer = FrameLayout(ctx)
        outer.setBackgroundColor(cBg)
        outer.setOnApplyWindowInsetsListener { v, insets ->
            v.setPadding(
                insets.systemWindowInsetLeft,
                insets.systemWindowInsetTop,
                insets.systemWindowInsetRight,
                insets.systemWindowInsetBottom
            )
            insets
        }

        val scroll = ScrollView(ctx)
        scroll.isFillViewport = true

        val content = LinearLayout(ctx)
        content.orientation = LinearLayout.VERTICAL
        content.setPadding(dp(12), dp(8), dp(12), dp(10))

        addHeader(content)
        addStatus(content)
        addFrame(content)
        addModes(content)
        addSens(content)
        addDistance(content)
        addBottom(content)

        scroll.addView(content)
        outer.addView(
            scroll,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )

        showMode(0)
        setSound(true)
        setVib(false)
        setMeasureState(0)

        return outer
    }

    private fun addHeader(content: LinearLayout) {

        val row = LinearLayout(ctx)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL

        val title = label("МЕТАЛЛОИСКАТЕЛЬ", 14, true, cGray)
        title.layoutParams = LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
        )
        row.addView(title)

        helpButton = styled("?", cDark, 18)
        helpButton.layoutParams = LinearLayout.LayoutParams(dp(42), dp(42))
        helpButton.setOnClickListener {
            AlertDialog.Builder(ctx)
                .setTitle("Как пользоваться")
                .setMessage(help)
                .setPositiveButton("Понятно", null)
                .show()
        }
        row.addView(helpButton)

        content.addView(row)
    }

    private fun addStatus(content: LinearLayout) {

        statusText = label("Калибровка...", 24, true, cWhite)
        statusText.gravity = Gravity.CENTER
        content.addView(statusText)

        totalText = label("Поле: -- µT", 11, false, cGray)
        totalText.gravity = Gravity.CENTER
        totalText.maxLines = 2
        content.addView(totalText)
    }

    private fun addFrame(content: LinearLayout) {

        val frame = FrameLayout(ctx)
        frame.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(300)
        )

        gauge = GaugeView(ctx)
        frame.addView(
            gauge,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )

        digitalText = label("0", 100, true, cWhite)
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

    private fun addModes(content: LinearLayout) {

        val row = LinearLayout(ctx)
        row.orientation = LinearLayout.HORIZONTAL

        analogButton = styled("Стрелка", cDark, 14)
        digitalButton = styled("Цифры", cDark, 14)
        graphButton = styled("График", cDark, 14)

        analogButton.layoutParams = rowParams(1f, 44, 3)
        digitalButton.layoutParams = rowParams(1f, 44, 3)
        graphButton.layoutParams = rowParams(1f, 44, 3)

        row.addView(analogButton)
        row.addView(digitalButton)
        row.addView(graphButton)

        content.addView(row)
    }

    private fun addSens(content: LinearLayout) {

        sensLabel = label("Чувствительность: 5 из 10", 13, true, cWhite)
        content.addView(sensLabel)

        val row = LinearLayout(ctx)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL

        minusButton = styled("−", cDark, 22)
        minusButton.layoutParams = LinearLayout.LayoutParams(dp(52), dp(44))

        seek = SeekBar(ctx)
        seek.max = 9
        seek.progress = 4
        seek.layoutParams = LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
        )

        plusButton = styled("+", cDark, 22)
        plusButton.layoutParams = LinearLayout.LayoutParams(dp(52), dp(44))

        minusButton.setOnClickListener {
            if (seek.progress > 0) {
                seek.progress = seek.progress - 1
            }
        }
        plusButton.setOnClickListener {
            if (seek.progress < seek.max) {
                seek.progress = seek.progress + 1
            }
        }

        row.addView(minusButton)
        row.addView(seek)
        row.addView(plusButton)

        content.addView(row)
    }

    private fun addDistance(content: LinearLayout) {

        content.addView(gap(8))

        val card = LinearLayout(ctx)
        card.orientation = LinearLayout.VERTICAL
        card.setPadding(dp(12), dp(8), dp(12), dp(10))
        card.background = cardBg()

        distText = label(
            "Нажми «Измерить», замри до сигнала, затем веди телефон влево или вправо.",
            13, true, 0xFF4FC3F7.toInt()
        )
        distText.minLines = 2
        card.addView(distText)

        measureButton = styled("ИЗМЕРИТЬ РАССТОЯНИЕ", 0xFF1565C0.toInt(), 17)
        val mp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(60)
        )
        mp.setMargins(0, dp(6), 0, dp(6))
        measureButton.layoutParams = mp
        card.addView(measureButton)

        val row = LinearLayout(ctx)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL

        savedText = label("", 12, false, 0xFFD0D7DE.toInt())
        savedText.maxLines = 3
        savedText.layoutParams = LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
        )
        row.addView(savedText)

        clearSavedButton = styled("Очистить", 0xFF8E2C2C.toInt(), 12)
        clearSavedButton.layoutParams = LinearLayout.LayoutParams(dp(92), dp(38))
        row.addView(clearSavedButton)

        card.addView(row)
        content.addView(card)
    }

    private fun addBottom(content: LinearLayout) {

        content.addView(gap(10))

        val row = LinearLayout(ctx)
        row.orientation = LinearLayout.HORIZONTAL

        calibrateButton = styled("Калибровка", 0xFFEF6C00.toInt(), 11)
        soundButton = styled("Звук", cOff, 11)
        vibButton = styled("Вибро", cOff, 11)
        testButton = styled("Тест\nзвука", 0xFF00838F.toInt(), 11)

        calibrateButton.layoutParams = rowParams(1f, 58, 3)
        soundButton.layoutParams = rowParams(1f, 58, 3)
        vibButton.layoutParams = rowParams(1f, 58, 3)
        testButton.layoutParams = rowParams(1f, 58, 3)

        row.addView(calibrateButton)
        row.addView(soundButton)
        row.addView(vibButton)
        row.addView(testButton)

        content.addView(row)

        content.addView(
            label(
                "Не сверли стену только по показаниям приложения.",
                11, false, cGray
            )
        )
    }

    private fun rowParams(weight: Float, hDp: Int, mDp: Int): LinearLayout.LayoutParams {
        val p = LinearLayout.LayoutParams(0, dp(hDp), weight)
        p.setMargins(dp(mDp), 0, dp(mDp), 0)
        return p
    }

    private fun cardBg(): Drawable {
        val gd = GradientDrawable()
        gd.setColor(cCard)
        gd.cornerRadius = dp(16).toFloat()
        return gd
    }

    private fun bg(color: Int, radiusDp: Int): Drawable {
        val gd = GradientDrawable()
        gd.setColor(color)
        gd.cornerRadius = dp(radiusDp).toFloat()
        return RippleDrawable(ColorStateList.valueOf(0x55FFFFFF), gd, null)
    }

    private fun styled(text: String, color: Int, size: Int): Button {
        val b = Button(ctx)
        b.text = text
        b.isAllCaps = false
        b.textSize = size.toFloat()
        b.setTextColor(cWhite)
        b.setTypeface(b.typeface, Typeface.BOLD)
        b.minWidth = 0
        b.minHeight = 0
        b.minimumWidth = 0
        b.minimumHeight = 0
        b.setPadding(dp(4), dp(4), dp(4), dp(4))
        b.stateListAnimator = null
        b.background = bg(color, 14)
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

        tv.setPadding(0, dp(3), 0, dp(3))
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
