
package com.example.towerautoclicker

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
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

    private val captureRequestCode = 501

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
            }.also {
                layout.addView(it)
            }
        }

        fun addButton(text: String, action: () -> Unit) {
            layout.addView(Button(this).apply {
                this.text = text
                setOnClickListener { action() }
            }, matchParams())
        }

        layout.addView(TextView(this).apply {
            text = "Tower AutoClicker"
            textSize = 26f
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 18)
        })

        label("Начальный интервал (мс)")
        intervalInput = field(
            prefs.getInt("interval", 1200).toString(),
            "Например, 1200"
        )

        label("Коэффициент ускорения")
        factorInput = field(
            prefs.getString("factor", "1.00002") ?: "1.00002",
            "Например, 1.00002"
        )

        label("Максимум кликов (0 — без лимита)")
        countInput = field(
            prefs.getInt("maxClicks", 100).toString(),
            "Например, 100"
        )

        addButton("1. Включить специальные возможности") {
            startActivity(
                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            )
        }

        addButton("2. Разрешить отображение поверх окон") {
            if (!Settings.canDrawOverlays(this)) {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivity(intent)
            } else {
                Toast.makeText(
                    this,
                    "Разрешение уже выдано",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        addButton("СОХРАНИТЬ НАСТРОЙКИ") {
            saveSettings()
        }

        addButton("ОТКРЫТЬ ПЛАВАЮЩУЮ ПАНЕЛЬ") {
            if (!saveSettings()) return@addButton

            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(
                    this,
                    "Сначала разреши отображение поверх окон",
                    Toast.LENGTH_LONG
                ).show()
                return@addButton
            }

            startService(
                Intent(this, FloatingPanelService::class.java)
            )

            status.text = "Плавающая панель запущена"
        }

        addButton("НАЧАТЬ ЗАХВАТ ЭКРАНА") {
            requestScreenCapture()
        }

        addButton("ОСТАНОВИТЬ ЗАХВАТ ЭКРАНА") {
            stopScreenCapture()
        }

        addButton("СТАРТ (РУЧНОЙ АВТОКЛИКЕР)") {
            if (saveSettings()) {
                startClicking()
            }
        }

        addButton("СТОП АВТОКЛИКЕРА") {
            AutoClickAccessibilityService.instance?.stopLoop()
            status.text = "Автокликер остановлен"
        }

        status = TextView(this).apply {
            text = "Статус: ожидание"
            textSize = 16f
            setPadding(0, 18, 0, 0)
        }

        layout.addView(status)

        layout.addView(TextView(this).apply {
            text = "Новый режим пока только получает кадры экрана. " +
                "Распознавание пластины и автоматические клики " +
                "будут добавлены следующим этапом."
            textSize = 13f
            setPadding(0, 20, 0, 0)
        })

        setContentView(layout)
    }

    private fun requestScreenCapture() {
        val manager = getSystemService(
            Context.MEDIA_PROJECTION_SERVICE
        ) as MediaProjectionManager

        startActivityForResult(
            manager.createScreenCaptureIntent(),
            captureRequestCode
        )
    }

    @Deprecated("Using onActivityResult for MediaProjection consent")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode != captureRequestCode) return

        if (resultCode != RESULT_OK || data == null) {
            status.text = "Захват экрана не разрешён"
            return
        }

        val serviceIntent = Intent(
            this,
            ScreenCaptureService::class.java
        ).apply {
            putExtra(
                ScreenCaptureService.EXTRA_RESULT_CODE,
                resultCode
            )
            putExtra(
                ScreenCaptureService.EXTRA_RESULT_DATA,
                data
            )
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent)
        } else {
            startService(serviceIntent)
        }

        status.text = "Запускается захват экрана..."
    }

    private fun stopScreenCapture() {
        val intent = Intent(
            this,
            ScreenCaptureService::class.java
        ).apply {
            action = ScreenCaptureService.ACTION_STOP
        }

        startService(intent)
        status.text = "Захват экрана остановлен"
    }

    private fun matchParams() = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
    )

    private fun saveSettings(): Boolean {
        val interval = intervalInput.text.toString().toLongOrNull()
        val factor = factorInput.text.toString().toDoubleOrNull()
        val maxClicks = countInput.text.toString().toIntOrNull()

        if (
            interval == null ||
            interval < 150 ||
            factor == null ||
            factor < 1.0 ||
            factor > 1.2 ||
            maxClicks == null ||
            maxClicks < 0
        ) {
            Toast.makeText(
                this,
                "Проверь значения настроек",
                Toast.LENGTH_LONG
            ).show()
            return false
        }

        getSharedPreferences("settings", MODE_PRIVATE).edit()
            .putInt("interval", interval.toInt())
            .putString("factor", factor.toString())
            .putInt("maxClicks", maxClicks)
            .apply()

        return true
    }

    private fun startClicking() {
        val interval = intervalInput.text.toString().toLong()
        val factor = factorInput.text.toString().toDouble()
        val limit = countInput.text.toString().toInt()

        val service = AutoClickAccessibilityService.instance

        if (service == null) {
            Toast.makeText(
                this,
                "Сначала включи Tower AutoClicker в специальных возможностях",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        service.startLoop(interval, factor, limit)
        status.text = "Ручной автокликер запущен"
    }
}
