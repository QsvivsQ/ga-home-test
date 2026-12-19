
package com.example.towerautoclicker

import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class FloatingPanelService : Service() {

    private lateinit var windowManager: WindowManager
    private var panel: View? = null
    private var collapsed = false

    private lateinit var content: LinearLayout
    private lateinit var collapseButton: Button

    private var initialX = 0
    private var initialY = 0
    private var initialTouchX = 0f
    private var initialTouchY = 0f

    private lateinit var params: WindowManager.LayoutParams

    override fun onCreate() {
        super.onCreate()

        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(
                this,
                "Нет разрешения на отображение поверх окон",
                Toast.LENGTH_LONG
            ).show()
            stopSelf()
            return
        }

        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        createPanel()
    }

    private fun createPanel() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(12))
            setBackgroundColor(Color.rgb(35, 38, 48))
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val title = TextView(this).apply {
            text = "Tower AutoClicker"
            textSize = 16f
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(
                0,
                dp(42),
                1f
            )
            gravity = Gravity.CENTER_VERTICAL
        }

        collapseButton = Button(this).apply {
            text = "−"
            textSize = 18f
            setOnClickListener {
                togglePanel()
            }
        }

        header.addView(title)
        header.addView(collapseButton)

        root.addView(header)

        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        val prefs = getSharedPreferences("settings", MODE_PRIVATE)

        val info = TextView(this).apply {
            text = "Интервал: ${prefs.getInt("interval", 1200)} мс\n" +
                    "Ускорение: ${prefs.getString("factor", "1.0145")}\n" +
                    "Лимит: ${prefs.getInt("maxClicks", 100)}"
            textSize = 13f
            setTextColor(Color.LTGRAY)
            setPadding(0, dp(8), 0, dp(8))
        }

        val startButton = Button(this).apply {
            text = "СТАРТ"
            setOnClickListener {
                startClicking()
            }
        }

        val stopButton = Button(this).apply {
            text = "СТОП"
            setOnClickListener {
                AutoClickAccessibilityService.instance?.stopLoop()

                Toast.makeText(
                    this@FloatingPanelService,
                    "Автокликер остановлен",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        val closeButton = Button(this).apply {
            text = "ЗАКРЫТЬ ПАНЕЛЬ"
            setOnClickListener {
                stopSelf()
            }
        }

        content.addView(info)
        content.addView(startButton)
        content.addView(stopButton)
        content.addView(closeButton)

        root.addView(content)

        params = WindowManager.LayoutParams(
            dp(230),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(20)
            y = dp(120)
        }

        header.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    params.x = initialX + (event.rawX - initialTouchX).toInt()
                    params.y = initialY + (event.rawY - initialTouchY).toInt()

                    try {
                        windowManager.updateViewLayout(root, params)
                    } catch (_: Exception) {
                    }

                    true
                }

                else -> false
            }
        }

        panel = root

        try {
            windowManager.addView(root, params)
        } catch (e: Exception) {
            Toast.makeText(
                this,
                "Не удалось открыть плавающую панель",
                Toast.LENGTH_LONG
            ).show()
            stopSelf()
        }
    }

    private fun startClicking() {
        val prefs = getSharedPreferences("settings", MODE_PRIVATE)

        val interval = prefs.getInt("interval", 1200).toLong()
        val factor = prefs.getString("factor", "1.0145")
            ?.toDoubleOrNull() ?: 1.0145
        val limit = prefs.getInt("maxClicks", 100)

        val service = AutoClickAccessibilityService.instance

        if (service == null) {
            Toast.makeText(
                this,
                "Сначала включи службу в настройках специальных возможностей",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        service.startLoop(interval, factor, limit)

        Toast.makeText(
            this,
            "Автокликер запущен",
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun togglePanel() {
        collapsed = !collapsed

        content.visibility = if (collapsed) {
            View.GONE
        } else {
            View.VISIBLE
        }

        collapseButton.text = if (collapsed) "+" else "−"

        panel?.let {
            windowManager.updateViewLayout(it, params)
        }
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    override fun onDestroy() {
        AutoClickAccessibilityService.instance?.stopLoop()

        panel?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {
            }
        }

        panel = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
