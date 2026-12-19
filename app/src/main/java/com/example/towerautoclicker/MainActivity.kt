package com.example.towerautoclicker

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private lateinit var intervalInput: EditText
    private lateinit var factorInput: EditText
    private lateinit var countInput: EditText
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("settings", MODE_PRIVATE)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 32, 28, 24)
            gravity = Gravity.CENTER_HORIZONTAL
        }

        fun label(text: String) {
            layout.addView(TextView(this).apply {
                this.text = text
                textSize = 16f
                setPadding(0, 14, 0, 4)
            })
        }

        fun field(value: String, hint: String): EditText {
            return EditText(this).apply {
                setSingleLine(true)
                setText(value)
                this.hint = hint
                textSize = 18f
            }.also { layout.addView(it) }
        }

        layout.addView(TextView(this).apply {
            text = "Tower AutoClicker"
            textSize = 26f
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 18)
        })

        label("Начальный интервал (мс)")
        intervalInput = field(prefs.getInt("interval", 1200).toString(), "Например, 1200")
        label("Коэффициент ускорения")
        factorInput = field(prefs.getString("factor", "1.0145") ?: "1.0145", "Например, 1.0145")
        label("Максимум кликов (0 — без лимита)")
        countInput = field(prefs.getInt("maxClicks", 100).toString(), "Например, 100")

        val permissionButton = Button(this).apply {
            text = "Открыть настройки доступности"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }
        layout.addView(permissionButton, matchParams())

        val startButton = Button(this).apply {
            text = "СТАРТ"
            setOnClickListener { startClicking() }
        }
        layout.addView(startButton, matchParams())

        val stopButton = Button(this).apply {
            text = "СТОП"
            setOnClickListener {
                AutoClickAccessibilityService.instance?.stopLoop()
                status.text = "Остановлено"
            }
        }
        layout.addView(stopButton, matchParams())

        status = TextView(this).apply {
            text = "Статус: ожидание"
            textSize = 16f
            setPadding(0, 18, 0, 0)
        }
        layout.addView(status)

        val warning = TextView(this).apply {
            text = "ВНИМАНИЕ: тестовая версия нажимает в центр экрана по таймеру. Она не распознаёт пластину и не гарантирует попадание."
            textSize = 13f
            setPadding(0, 20, 0, 0)
        }
        layout.addView(warning)

        setContentView(layout)
    }

    private fun matchParams() = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
    )

    private fun startClicking() {
        val interval = intervalInput.text.toString().toLongOrNull()
        val factor = factorInput.text.toString().toDoubleOrNull()
        val maxClicks = countInput.text.toString().toIntOrNull()

        if (interval == null || interval < 150 || factor == null || factor < 1.0 ||
            factor > 1.2 || maxClicks == null || maxClicks < 0) {
            Toast.makeText(this, "Проверь значения. Интервал от 150 мс, коэффициент 1.0–1.2.", Toast.LENGTH_LONG).show()
            return
        }

        getSharedPreferences("settings", MODE_PRIVATE).edit()
            .putInt("interval", interval.toInt())
            .putString("factor", factor.toString())
            .putInt("maxClicks", maxClicks)
            .apply()

        val service = AutoClickAccessibilityService.instance
        if (service == null) {
            Toast.makeText(this, "Сначала включи Tower AutoClicker в настройках доступности, затем вернись сюда.", Toast.LENGTH_LONG).show()
            return
        }

        service.startLoop(interval, factor, maxClicks)
        status.text = "Автокликер запущен"
    }
}
