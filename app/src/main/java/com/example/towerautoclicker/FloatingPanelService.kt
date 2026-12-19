
package com.example.towerautoclicker

import android.app.Service
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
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
    private var aimView: View? = null

    private lateinit var panelParams: WindowManager.LayoutParams
    private lateinit var aimParams: WindowManager.LayoutParams

    private lateinit var statusText: TextView
    private lateinit var aimButton: Button

    private var aimEditable = false

    private var initialX = 0
    private var initialY = 0
    private var initialTouchX = 0f
    private var initialTouchY = 0f

    private val aimSize by lazy { dp(56) }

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
        createAim()
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {
        return START_NOT_STICKY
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

        // Отдельная область для перетаскивания панели.
        val dragHandle = TextView(this).apply {
            text = "Tower AutoClicker  ⋮⋮"
            textSize = 15f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                0,
                dp(44),
                1f
            )
        }

        val collapseButton = Button(this).apply {
            text = "−"
            setOnClickListener {
                val content = root.findViewWithTag<View>("panel_content")
                content?.let {
                    val hide = it.visibility == View.VISIBLE
                    it.visibility = if (hide) View.GONE else View.VISIBLE
                    text = if (hide) "+" else "−"
                }
            }
        }

        header.addView(dragHandle)
        header.addView(collapseButton)
        root.addView(header)

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            tag = "panel_content"
        }

        val info = TextView(this).apply {
            text = "Нажатия выполняются в точке прицела"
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
                statusText.text = "Статус: остановлено"
            }
        }

        aimButton = Button(this).apply {
            text = "ПЕРЕМЕСТИТЬ ПРИЦЕЛ"
            setOnClickListener {
                setAimEditable(!aimEditable)
            }
        }

        val closeButton = Button(this).apply {
            text = "ЗАКРЫТЬ ПАНЕЛЬ"
            setOnClickListener {
                stopSelf()
            }
        }

        statusText = TextView(this).apply {
            text = "Статус: ожидание"
            textSize = 13f
            setTextColor(Color.WHITE)
            setPadding(0, dp(8), 0, dp(4))
        }

        content.addView(info)
        content.addView(aimButton)
        content.addView(startButton)
        content.addView(stopButton)
        content.addView(closeButton)
        content.addView(statusText)

        root.addView(content)

        panelParams = WindowManager.LayoutParams(
            dp(250),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(20)
            y = dp(100)
        }

        // Перетаскивается только надпись, кнопка сворачивания не блокируется.
        dragHandle.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = panelParams.x
                    initialY = panelParams.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    panelParams.x =
                        initialX + (event.rawX - initialTouchX).toInt()
                    panelParams.y =
                        initialY + (event.rawY - initialTouchY).toInt()

                    try {
                        windowManager.updateViewLayout(root, panelParams)
                    } catch (_: Exception) {
                    }
                    true
                }

                else -> true
            }
        }

        panel = root

        try {
            windowManager.addView(root, panelParams)
        } catch (e: Exception) {
            Toast.makeText(
                this,
                "Не удалось открыть панель: ${e.message}",
                Toast.LENGTH_LONG
            ).show()
            stopSelf()
        }
    }

    private fun createAim() {
        val prefs = getSharedPreferences("settings", MODE_PRIVATE)

        val screenWidth = resources.displayMetrics.widthPixels
        val screenHeight = resources.displayMetrics.heightPixels

        val savedX = prefs.getInt("tap_x", screenWidth / 2)
        val savedY = prefs.getInt("tap_y", screenHeight / 2)

        aimView = AimView()

        aimParams = WindowManager.LayoutParams(
            aimSize,
            aimSize,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (savedX - aimSize / 2).coerceIn(0, screenWidth - aimSize)
            y = (savedY - aimSize / 2).coerceIn(0, screenHeight - aimSize)
        }

        aimView?.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = aimParams.x
                    initialY = aimParams.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    aimParams.x = (
                        initialX + event.rawX - initialTouchX
                    ).toInt().coerceIn(0, screenWidth - aimSize)

                    aimParams.y = (
                        initialY + event.rawY - initialTouchY
                    ).toInt().coerceIn(0, screenHeight - aimSize)

                    try {
                        aimView?.let {
                            windowManager.updateViewLayout(it, aimParams)
                        }
                    } catch (_: Exception) {
                    }

                    saveAimPosition()
                    true
                }

                MotionEvent.ACTION_UP -> {
                    saveAimPosition()
                    true
                }

                else -> true
            }
        }

        try {
            aimView?.let {
                windowManager.addView(it, aimParams)
            }
        } catch (e: Exception) {
            Toast.makeText(
                this,
                "Не удалось показать прицел",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private inner class AimView : View(this@FloatingPanelService) {

        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.RED
            strokeWidth = dp(2).toFloat()
            style = Paint.Style.STROKE
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)

            val c = width / 2f
            val d = height / 2f
            val r = dp(12).toFloat()

            canvas.drawCircle(c, d, r, paint)

            canvas.drawLine(c, 0f, c, d - r, paint)
            canvas.drawLine(c, d + r, c, height.toFloat(), paint)

            canvas.drawLine(0f, d, c - r, d, paint)
            canvas.drawLine(c + r, d, width.toFloat(), d, paint)
        }
    }

    private fun setAimEditable(editable: Boolean) {
        aimEditable = editable

        // В режиме настройки прицел принимает касания.
        // В рабочем режиме пропускает касания сквозь себя в игру.
        aimParams.flags =
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL

        if (!editable) {
            aimParams.flags =
                aimParams.flags or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        }

        try {
            aimView?.let {
                windowManager.updateViewLayout(it, aimParams)
            }
        } catch (_: Exception) {
        }

        aimButton.text = if (editable) {
            "ЗАФИКСИРОВАТЬ ПРИЦЕЛ"
        } else {
            "ПЕРЕМЕСТИТЬ ПРИЦЕЛ"
        }

        statusText.text = if (editable) {
            "Статус: перемести прицел пальцем"
        } else {
            "Статус: прицел зафиксирован"
        }
    }

    private fun saveAimPosition() {
        getSharedPreferences("settings", MODE_PRIVATE).edit()
            .putInt("tap_x", aimParams.x + aimSize / 2)
            .putInt("tap_y", aimParams.y + aimSize / 2)
            .apply()
    }

    private fun startClicking() {
        if (aimEditable) {
            setAimEditable(false)
        }

        val prefs = getSharedPreferences("settings", MODE_PRIVATE)

        val interval = prefs.getInt("interval", 1200).toLong()
        val factor = prefs.getString("factor", "1.0145")
            ?.toDoubleOrNull() ?: 1.0145
        val limit = prefs.getInt("maxClicks", 100)

        val service = AutoClickAccessibilityService.instance

        if (service == null) {
            statusText.text = "Служба специальных возможностей не включена"
            Toast.makeText(
                this,
                "Включи Tower AutoClicker в настройках специальных возможностей",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        saveAimPosition()
        service.startLoop(interval, factor, limit)

        statusText.text = "Статус: автокликер запущен"
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    override fun onDestroy() {
        AutoClickAccessibilityService.instance?.stopLoop()

        if (::windowManager.isInitialized) {
            panel?.let {
                try {
                    windowManager.removeView(it)
                } catch (_: Exception) {
                }
            }

            aimView?.let {
                try {
                    windowManager.removeView(it)
                } catch (_: Exception) {
                }
            }
        }

        panel = null
        aimView = null

        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
